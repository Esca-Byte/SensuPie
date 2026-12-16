package com.sensupie.app.overlay

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import com.sensupie.app.MainActivity
import com.sensupie.app.controls.PieActionExecutor
import com.sensupie.app.data.OpenMotionStyle
import com.sensupie.app.data.PieActionId
import com.sensupie.app.data.PieItemKind
import com.sensupie.app.data.PieSliceItem
import com.sensupie.app.data.PieStateRepository
import com.sensupie.app.data.PieThemePreset
import com.sensupie.app.data.SensuSettings
import com.sensupie.app.data.SingleHandleConfig
import com.sensupie.app.data.SliderBehavior
import com.sensupie.app.data.SmartModuleKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

class PieAccessibilityService : AccessibilityService() {

    private lateinit var windowManager: WindowManager
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val attachedHandles = mutableListOf<Pair<View, WindowManager.LayoutParams>>()
    private var activePieSessionView: InteractivePieSessionView? = null

    private var pendingForceStopPkg: String? = null
    private var pendingForceStopUntilMs: Long = 0L
    private val restoreHandlesRunnable = Runnable {
        PieStateRepository.clearTemporaryHandleHide()
        syncEdgeHandles()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        PieStateRepository.init(applicationContext)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val shouldBringAppBack = PieStateRepository.onServiceConnected()
        if (shouldBringAppBack) {
            runCatching {
                startActivity(
                    Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                )
            }
        }

        serviceScope.launch {
            PieStateRepository.settings.collectLatest {
                syncEdgeHandles()
            }
        }
        serviceScope.launch {
            PieStateRepository.runtime.collectLatest {
                syncEdgeHandles()
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                val pkg = event.packageName?.toString().orEmpty()
                if (pkg.isNotBlank()) {
                    PieStateRepository.onForegroundPackageChanged(pkg)
                    maybeRunAutomatedForceStop(pkg)
                }
                checkKeyboardHeight()
            }
            AccessibilityEvent.TYPE_WINDOWS_CHANGED -> {
                checkKeyboardHeight()
            }
        }
    }

    private fun checkKeyboardHeight() {
        runCatching {
            val screenBounds = windowManager.currentWindowMetrics.bounds
            var imeHeight = 0
            for (win in windows) {
                if (win.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD) {
                    val r = Rect()
                    win.getBoundsInScreen(r)
                    imeHeight = (screenBounds.bottom - r.top).coerceAtLeast(0)
                    break
                }
            }
            PieStateRepository.updateKeyboardHeight(imeHeight)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        dismissActivePie()
        syncEdgeHandles()
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        mainHandler.removeCallbacks(restoreHandlesRunnable)
        removeHandles()
        dismissActivePie()
        PieStateRepository.onServiceDisconnected()
        serviceScope.cancel()
        super.onDestroy()
    }

    fun requestAutoForceStop(pkg: String) {
        if (pkg.isBlank()) return
        pendingForceStopPkg = pkg
        pendingForceStopUntilMs = System.currentTimeMillis() + 5_000L
    }

    private fun maybeRunAutomatedForceStop(activePkg: String) {
        if (pendingForceStopPkg == null) return
        if (System.currentTimeMillis() > pendingForceStopUntilMs) {
            pendingForceStopPkg = null
            return
        }
        if (!activePkg.contains("settings", ignoreCase = true)) return
        mainHandler.postDelayed({
            val root = rootInActiveWindow ?: return@postDelayed
            val clickedForceStop = clickNodeByText(root, listOf("Force stop", "FORCE STOP"))
            if (clickedForceStop) {
                mainHandler.postDelayed({
                    val dialogRoot = rootInActiveWindow ?: return@postDelayed
                    clickNodeByText(dialogRoot, listOf("OK", "Force stop"))
                    pendingForceStopPkg = null
                }, 380L)
            }
        }, 350L)
    }

    private fun clickNodeByText(root: AccessibilityNodeInfo, labels: List<String>): Boolean {
        for (label in labels) {
            val nodes = root.findAccessibilityNodeInfosByText(label)
            for (node in nodes) {
                var cur: AccessibilityNodeInfo? = node
                while (cur != null) {
                    if (cur.isClickable && cur.isEnabled) {
                        cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                        return true
                    }
                    cur = cur.parent
                }
            }
        }
        return false
    }

    fun scrollActiveList(forward: Boolean, repeat: Int) {
        val root = rootInActiveWindow
        val scrollable = root?.let { findScrollableNode(it) }
        if (scrollable != null) {
            val action = if (forward) {
                AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD.id
            } else {
                AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD.id
            }
            repeat(repeat) { step ->
                mainHandler.postDelayed({
                    scrollable.performAction(action)
                }, step * 85L)
            }
        } else {
            val bounds = windowManager.currentWindowMetrics.bounds
            val cx = bounds.width() * 0.5f
            val startY = if (forward) bounds.height() * 0.72f else bounds.height() * 0.28f
            val endY = if (forward) bounds.height() * 0.28f else bounds.height() * 0.72f
            val path = Path().apply {
                moveTo(cx, startY)
                lineTo(cx, endY)
            }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0L, 180L))
                .build()
            dispatchGesture(gesture, null, null)
        }
    }

    fun performSwipeForward() {
        val bounds = windowManager.currentWindowMetrics.bounds
        val path = Path().apply {
            moveTo(bounds.width() * 0.78f, bounds.height() * 0.5f)
            lineTo(bounds.width() * 0.2f, bounds.height() * 0.5f)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 160L))
            .build()
        dispatchGesture(gesture, null, null)
    }

    private fun passThroughTap(rawX: Float, rawY: Float) {
        // Temporarily make handles non-touchable so replayed tap lands on underlying app
        attachedHandles.forEach { (view, lp) ->
            lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            runCatching { windowManager.updateViewLayout(view, lp) }
        }
        val path = Path().apply { moveTo(rawX, rawY) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 45L))
            .build()
        dispatchGesture(gesture, null, null)

        mainHandler.postDelayed({
            attachedHandles.forEach { (view, lp) ->
                lp.flags = lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                runCatching { windowManager.updateViewLayout(view, lp) }
            }
        }, 140L)
    }

    private fun findScrollableNode(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findScrollableNode(child)
            if (found != null) return found
        }
        return null
    }

    private fun shouldPauseHandles(settings: SensuSettings): Boolean {
        if (settings.isPaused) return true
        if (!settings.leftEdgeEnabled && !settings.rightEdgeEnabled) return true
        val rt = PieStateRepository.runtime.value
        if (System.currentTimeMillis() < rt.handlesHiddenUntilMs) return true
        if (!settings.worksOnLockScreen) {
            val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            if (km.isKeyguardLocked) return true
        }
        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (settings.pauseInLandscape && isLandscape) {
            return true
        }
        if (settings.pauseInFullscreenVideo && isLandscape) {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (am.isMusicActive) return true
        }
        val fg = rt.currentForegroundPackage
        if (fg.isNotBlank() && fg in settings.pausedPackages) return true
        if (settings.pauseInGames && fg.isNotBlank()) {
            val isGame = rt.installedApps.firstOrNull { it.packageName == fg }?.isGame == true
            if (isGame) return true
        }
        return false
    }

    private fun syncEdgeHandles() {
        if (!::windowManager.isInitialized) return
        val settings = PieStateRepository.settings.value
        removeHandles()
        mainHandler.removeCallbacks(restoreHandlesRunnable)
        val hiddenUntil = PieStateRepository.runtime.value.handlesHiddenUntilMs
        val remainingHideMs = hiddenUntil - System.currentTimeMillis()
        if (remainingHideMs > 0L) {
            mainHandler.postDelayed(restoreHandlesRunnable, remainingHideMs + 150L)
        }
        if (shouldPauseHandles(settings)) return

        val leftCfg = settings.leftHandle
        val rightCfg = if (settings.sameOnBothSides) settings.leftHandle else settings.rightHandle

        if (settings.leftEdgeEnabled) {
            attachSideHandle(isLeft = true, config = leftCfg, settings = settings)
            if (leftCfg.cornerHandleEnabled) {
                attachCornerHandle(isLeft = true, config = leftCfg, settings = settings)
            }
        }
        if (settings.rightEdgeEnabled) {
            attachSideHandle(isLeft = false, config = rightCfg, settings = settings)
            if (rightCfg.cornerHandleEnabled) {
                attachCornerHandle(isLeft = false, config = rightCfg, settings = settings)
            }
        }
    }

    private fun attachSideHandle(
        isLeft: Boolean,
        config: SingleHandleConfig,
        settings: SensuSettings,
    ) {
        runCatching {
            val bounds = windowManager.currentWindowMetrics.bounds
            val density = resources.displayMetrics.density
            // Generous 28dp invisible touch strip so phone cases & curved screens never miss swipes!
            val touchW = ((config.thicknessDp + 22) * density).toInt().coerceAtLeast((28 * density).toInt())
            val hPx = (config.lengthDp * density).toInt()

            val imeH = if (settings.stayAboveKeyboard) PieStateRepository.runtime.value.keyboardHeightPx else 0
            val maxBottom = (bounds.height() - imeH - hPx - (12 * density).toInt()).coerceAtLeast(0)
            val desiredY = ((bounds.height() - hPx) * config.verticalFraction).toInt()
            val yPos = desiredY.coerceIn(0, maxBottom)

            val params = WindowManager.LayoutParams(
                touchW,
                hPx,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or (if (isLeft) Gravity.LEFT else Gravity.RIGHT)
                x = 0
                y = yPos
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }

            val side = if (isLeft) PieAnchorSide.LEFT else PieAnchorSide.RIGHT
            val view = EdgeHandleOverlayView(
                context = this,
                isLeftEdge = isLeft,
                isCorner = false,
                config = config,
                settings = settings,
                onOpenPie = { rawX, rawY, initialEvent ->
                    openPieSession(side = side, rawAnchorX = rawX, rawAnchorY = rawY, initialEvent = initialEvent)
                },
                onForwardTouch = { ev -> activePieSessionView?.handleExternalTouch(ev) },
                onEndTouch = { ev -> activePieSessionView?.handleExternalTouch(ev) },
                onPassThroughTap = { rx, ry -> passThroughTap(rx, ry) },
            )
            windowManager.addView(view, params)
            attachedHandles.add(view to params)
        }
    }

    private fun attachCornerHandle(isLeft: Boolean, config: SingleHandleConfig, settings: SensuSettings) {
        runCatching {
            val density = resources.displayMetrics.density
            val sizePx = (44 * density).toInt()
            val params = WindowManager.LayoutParams(
                sizePx,
                sizePx,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.BOTTOM or (if (isLeft) Gravity.LEFT else Gravity.RIGHT)
                x = 0
                y = 0
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
            val side = if (isLeft) PieAnchorSide.BOTTOM_LEFT_CORNER else PieAnchorSide.BOTTOM_RIGHT_CORNER
            val view = EdgeHandleOverlayView(
                context = this,
                isLeftEdge = isLeft,
                isCorner = true,
                config = config,
                settings = settings,
                onOpenPie = { rawX, rawY, initialEvent ->
                    openPieSession(side = side, rawAnchorX = rawX, rawAnchorY = rawY, initialEvent = initialEvent)
                },
                onForwardTouch = { ev -> activePieSessionView?.handleExternalTouch(ev) },
                onEndTouch = { ev -> activePieSessionView?.handleExternalTouch(ev) },
                onPassThroughTap = { rx, ry -> passThroughTap(rx, ry) },
            )
            windowManager.addView(view, params)
            attachedHandles.add(view to params)
        }
    }

    private fun removeHandles() {
        attachedHandles.forEach { (view, _) ->
            runCatching { windowManager.removeView(view) }
        }
        attachedHandles.clear()
    }

    private fun openPieSession(
        side: PieAnchorSide,
        rawAnchorX: Float,
        rawAnchorY: Float,
        initialEvent: MotionEvent,
    ) {
        if (activePieSessionView != null) return
        val settings = PieStateRepository.settings.value
        val bounds = windowManager.currentWindowMetrics.bounds

        val useBlur = settings.backgroundBlur || settings.themePreset == PieThemePreset.GLASS
        val isGlass = settings.themePreset == PieThemePreset.GLASS
        var winFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        if (useBlur) {
            winFlags = winFlags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND or WindowManager.LayoutParams.FLAG_DIM_BEHIND
        }

        val density = resources.displayMetrics.density
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            winFlags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            if (useBlur) {
                blurBehindRadius = ((if (isGlass) 36 else 22) * density).toInt()
                dimAmount = if (isGlass) 0.12f else 0.04f
            }
        }

        val clampedRawX = when (side) {
            PieAnchorSide.LEFT, PieAnchorSide.BOTTOM_LEFT_CORNER -> 0f
            PieAnchorSide.RIGHT, PieAnchorSide.BOTTOM_RIGHT_CORNER -> bounds.width().toFloat()
            PieAnchorSide.BOTTOM_CENTER -> bounds.width() * 0.5f
        }
        val clampedRawY = when (side) {
            PieAnchorSide.BOTTOM_LEFT_CORNER, PieAnchorSide.BOTTOM_RIGHT_CORNER -> bounds.height().toFloat()
            else -> rawAnchorY.coerceIn(bounds.height() * 0.16f, bounds.height() * 0.84f)
        }

        val sessionView = InteractivePieSessionView(
            context = this,
            side = side,
            rawAnchorX = clampedRawX,
            rawAnchorY = clampedRawY,
            practiceSandbox = false,
            service = this,
            onPracticePicked = null,
            onFinished = { dismissActivePie() },
        )
        runCatching {
            windowManager.addView(sessionView, params)
            activePieSessionView = sessionView
            sessionView.handleExternalTouch(initialEvent)
        }
    }

    private fun dismissActivePie() {
        activePieSessionView?.let {
            it.cleanup()
            runCatching { windowManager.removeView(it) }
        }
        activePieSessionView = null
    }
}

@SuppressLint("ViewConstructor")
class EdgeHandleOverlayView(
    context: Context,
    private val isLeftEdge: Boolean,
    private val isCorner: Boolean,
    private val config: SingleHandleConfig,
    private val settings: SensuSettings,
    private val onOpenPie: (Float, Float, MotionEvent) -> Unit,
    private val onForwardTouch: (MotionEvent) -> Unit,
    private val onEndTouch: (MotionEvent) -> Unit,
    private val onPassThroughTap: (Float, Float) -> Unit,
) : View(context) {

    private var downRawX = 0f
    private var downRawY = 0f
    private var downTimeMs = 0L
    private var opened = false

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        // CRITICAL FIX: Prevent Android Gesture Navigation from stealing inward edge swipes!
        val maxExclPx = (200 * resources.displayMetrics.density).toInt()
        val exclH = height.coerceAtMost(maxExclPx)
        val topPad = (height - exclH) / 2
        systemGestureExclusionRects = listOf(Rect(0, topPad, width, topPad + exclH))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (isCorner) return
        val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        PieCanvasEngine.drawEdgeHandle(
            canvas = canvas,
            width = width.toFloat(),
            height = height.toFloat(),
            isLeftEdge = isLeftEdge,
            config = config,
            themePrimaryArgb = settings.appPalette.primaryArgb.toInt(),
            accentArgb = settings.customAccentArgb.toInt(),
            systemDark = isDark,
            density = resources.displayMetrics.density,
        )
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val density = resources.displayMetrics.density
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                downTimeMs = System.currentTimeMillis()
                opened = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = if (isLeftEdge) event.rawX - downRawX else downRawX - event.rawX
                val dy = abs(event.rawY - downRawY)
                val dist = hypot(event.rawX - downRawX, event.rawY - downRawY)
                val triggerPx = 8f * density

                if (!opened && (dx > triggerPx || (isCorner && dist > 10f * density && event.rawY < downRawY - 4f * density))) {
                    opened = true
                    onOpenPie(downRawX, downRawY, event)
                } else if (opened) {
                    onForwardTouch(event)
                } else if (dy > 28f * density && dx < 4f * density) {
                    // Pure vertical edge scroll without inward pull -> ignore pie
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (opened) {
                    onEndTouch(event)
                } else {
                    val elapsed = System.currentTimeMillis() - downTimeMs
                    val moved = hypot(event.rawX - downRawX, event.rawY - downRawY)
                    if (elapsed < 240L && moved < 8f * density) {
                        onPassThroughTap(downRawX, downRawY)
                    }
                }
                opened = false
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                if (opened) {
                    onEndTouch(event)
                }
                opened = false
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}

@SuppressLint("ViewConstructor")
class InteractivePieSessionView(
    context: Context,
    private val side: PieAnchorSide,
    private val rawAnchorX: Float,
    private val rawAnchorY: Float,
    private val practiceSandbox: Boolean,
    private val service: PieAccessibilityService?,
    private val onPracticePicked: ((String) -> Unit)?,
    private val onFinished: () -> Unit,
) : View(context) {

    private val settings = PieStateRepository.settings.value
    private val density = resources.displayMetrics.density
    private val handler = Handler(Looper.getMainLooper())
    private var velocityTracker: VelocityTracker? = null
    private val winLoc = IntArray(2)

    private var openProgress = 0f
    private var isClosing = false
    private var activeZone = ActiveZone.CENTER_CANCEL
    private var selectedIndex = -1
    private var holdStartMs = 0L
    private var holdProgress = 0f
    private var holdTriggered = false

    // 120Hz Spring physics state for liquid per-slice hover & sub-ring bloom
    private val sliceHover = FloatArray(settings.slices.size)
    private val sliceHoverVel = FloatArray(settings.slices.size)
    private var subRingProgress = 0f
    private var subRingVel = 0f
    private var lastFrameNanos = 0L
    private var springLoopActive = false

    // Multi-level Rings-in-Rings stack!
    private val ringStack = ArrayDeque<Pair<List<PieSliceItem>, Float>>()

    private val sliderKinds = PieCanvasEngine.activeSliders(settings)
    private val sliderLevels = MutableList(sliderKinds.size) { idx ->
        PieActionExecutor.getSliderNormalizedLevel(context, sliderKinds[idx])
    }
    private var sliderTouchStartNorm = 0f
    private var sliderInitialLevel = 0f

    private val openAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
        val baseDur = if (settings.motionStyle == OpenMotionStyle.INSTANT) 1L else 235L
        duration = (baseDur * (100f / settings.motionSpeedPercent.coerceAtLeast(40))).toLong()
        interpolator = OvershootInterpolator(0.82f)
        addUpdateListener {
            openProgress = it.animatedValue as Float
            invalidate()
        }
    }

    private val springCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!springLoopActive) return
            val dt = if (lastFrameNanos == 0L) 0.016f
            else ((frameTimeNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.032f)
            lastFrameNanos = frameTimeNanos

            var anyMoving = false
            val stiffness = 560f
            val damping = 33f

            for (i in sliceHover.indices) {
                val target = if (!isClosing && activeZone == ActiveZone.MAIN_SLICE && selectedIndex == i) 1f else 0f
                val disp = sliceHover[i] - target
                val accel = -stiffness * disp - damping * sliceHoverVel[i]
                sliceHoverVel[i] += accel * dt
                sliceHover[i] = (sliceHover[i] + sliceHoverVel[i] * dt).coerceIn(0f, 1.18f)
                if (abs(disp) > 0.003f || abs(sliceHoverVel[i]) > 0.01f) {
                    anyMoving = true
                } else {
                    sliceHover[i] = target
                    sliceHoverVel[i] = 0f
                }
            }

            val srTarget = if (!isClosing && ringStack.isNotEmpty()) 1f else 0f
            val srDisp = subRingProgress - srTarget
            val srAccel = -480f * srDisp - 32f * subRingVel
            subRingVel += srAccel * dt
            subRingProgress = (subRingProgress + subRingVel * dt).coerceIn(0f, 1.12f)
            if (abs(srDisp) > 0.003f || abs(subRingVel) > 0.01f) {
                anyMoving = true
            } else {
                subRingProgress = srTarget
                subRingVel = 0f
            }

            invalidate()
            if (anyMoving) {
                Choreographer.getInstance().postFrameCallback(this)
            } else {
                springLoopActive = false
                lastFrameNanos = 0L
            }
        }
    }

    private fun kickSpringLoop() {
        if (!springLoopActive) {
            springLoopActive = true
            lastFrameNanos = 0L
            Choreographer.getInstance().postFrameCallback(springCallback)
        }
    }

    private fun currentSelectedBaseItem(): PieSliceItem? = when (activeZone) {
        ActiveZone.MAIN_SLICE -> settings.slices.getOrNull(selectedIndex)
        ActiveZone.OUTER_RING -> settings.outerRingItems.getOrNull(selectedIndex)
        ActiveZone.SUB_RING -> ringStack.lastOrNull()?.first?.getOrNull(selectedIndex)
        else -> null
    }

    private val holdTicker = object : Runnable {
        override fun run() {
            val item = currentSelectedBaseItem()
            if (item?.holdItem != null && !holdTriggered) {
                val elapsed = System.currentTimeMillis() - holdStartMs
                holdProgress = (elapsed.toFloat() / settings.holdDelayMs.coerceAtLeast(150)).coerceIn(0f, 1f)
                if (holdProgress >= 1f) {
                    holdTriggered = true
                    PieActionExecutor.performHaptic(context, settings.effectiveHaptic(), heavy = true, view = this@InteractivePieSessionView)
                    PieActionExecutor.playFeedbackSound(settings.soundPack, 1.35f, context)
                }
                invalidate()
                if (!holdTriggered) handler.postDelayed(this, 16L)
            }
        }
    }

    init {
        PieActionExecutor.performHaptic(context, settings.effectiveHaptic(), view = this)
        PieActionExecutor.playFeedbackSound(settings.soundPack, 0.92f, context)
        openAnimator.start()
    }

    fun cleanup() {
        springLoopActive = false
        Choreographer.getInstance().removeFrameCallback(springCallback)
        openAnimator.cancel()
        handler.removeCallbacks(holdTicker)
        velocityTracker?.recycle()
        velocityTracker = null
    }

    private fun animateCloseAndFinish() {
        if (isClosing) return
        isClosing = true
        if (settings.motionStyle == OpenMotionStyle.INSTANT) {
            onFinished()
            return
        }
        openAnimator.cancel()
        val closeDur = (130L * (100f / settings.motionSpeedPercent.coerceAtLeast(40))).toLong().coerceAtLeast(45L)
        ValueAnimator.ofFloat(openProgress, 0f).apply {
            duration = closeDur
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                openProgress = it.animatedValue as Float
                invalidate()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    onFinished()
                }
            })
            start()
        }
    }

    private fun localAnchor(): Pair<Float, Float> {
        getLocationOnScreen(winLoc)
        val lx = when (side) {
            PieAnchorSide.LEFT, PieAnchorSide.BOTTOM_LEFT_CORNER -> 0f
            PieAnchorSide.RIGHT, PieAnchorSide.BOTTOM_RIGHT_CORNER -> width.toFloat()
            PieAnchorSide.BOTTOM_CENTER -> width * 0.5f
        }
        val ly = when (side) {
            PieAnchorSide.BOTTOM_LEFT_CORNER, PieAnchorSide.BOTTOM_RIGHT_CORNER -> height.toFloat()
            else -> (rawAnchorY - winLoc[1]).coerceIn(height * 0.14f, height * 0.86f)
        }
        return lx to ly
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val (ax, ay) = localAnchor()
        val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val activeRing = ringStack.lastOrNull()
        PieCanvasEngine.drawPie(
            canvas = canvas,
            context = context,
            anchorX = ax,
            anchorY = ay,
            side = side,
            density = density,
            settings = settings,
            systemDark = isDark,
            openProgress = openProgress,
            activeZone = activeZone,
            selectedIndex = selectedIndex,
            holdProgress = holdProgress,
            holdTriggered = holdTriggered,
            subRingItems = activeRing?.first,
            expandedParentAngleDeg = activeRing?.second,
            sliderLevels = sliderLevels,
            sliceHoverAmounts = sliceHover,
            subRingOpenProgress = subRingProgress,
        )
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        handleExternalTouch(event)
        return true
    }

    fun handleExternalTouch(event: MotionEvent) {
        if (isClosing) return
        if (velocityTracker == null) velocityTracker = VelocityTracker.obtain()
        velocityTracker?.addMovement(event)

        getLocationOnScreen(winLoc)
        val tx = event.rawX - winLoc[0]
        val ty = event.rawY - winLoc[1]
        val (ax, ay) = localAnchor()

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                val activeRing = ringStack.lastOrNull()
                val hit = PieCanvasEngine.hitTest(
                    anchorX = ax,
                    anchorY = ay,
                    touchX = tx,
                    touchY = ty,
                    side = side,
                    density = density,
                    settings = settings,
                    subRingItems = activeRing?.first,
                    expandedParentAngleDeg = activeRing?.second,
                )

                val dist = hypot(tx - ax, ty - ay)
                val outerR = settings.pieRadiusDp * density

                // Expand Ring/Module slice when pushing outward past 84% of slice radius
                if (ringStack.isEmpty() && hit.zone == ActiveZone.MAIN_SLICE && hit.index in settings.slices.indices) {
                    val slice = settings.slices[hit.index]
                    if (slice.isExpandable() && dist > outerR * 0.84f) {
                        val items = buildSubRingItems(slice)
                        if (items.isNotEmpty()) {
                            val (startDeg, sweepDeg) = PieCanvasEngine.computeArcSpanForSide(side, settings.slices.size, settings.fillTheEdge)
                            val rawSlot = if (side == PieAnchorSide.RIGHT) settings.slices.size - 1 - hit.index else hit.index
                            val midAngle = startDeg + (rawSlot + 0.5f) * (sweepDeg / settings.slices.size)
                            ringStack.addLast(items to midAngle)
                            kickSpringLoop()
                            PieActionExecutor.performHaptic(context, settings.effectiveHaptic())
                            PieActionExecutor.playFeedbackSound(settings.soundPack, 1.15f)
                        }
                    }
                } else if (ringStack.isNotEmpty() && hit.zone == ActiveZone.SUB_RING) {
                    // Rings-in-Rings: pushing even further outward on a nested Ring item!
                    val curRing = ringStack.last()
                    val nestedSlice = curRing.first.getOrNull(hit.index)
                    if (nestedSlice != null && nestedSlice.isExpandable() && dist > outerR + 62f * density && ringStack.size < 4) {
                        val nextItems = buildSubRingItems(nestedSlice)
                        if (nextItems.isNotEmpty()) {
                            ringStack.addLast(nextItems to curRing.second)
                            kickSpringLoop()
                            PieActionExecutor.performHaptic(context, settings.effectiveHaptic())
                            PieActionExecutor.playFeedbackSound(settings.soundPack, 1.25f)
                        }
                    }
                } else if (ringStack.isNotEmpty() && dist < outerR * 0.62f) {
                    ringStack.removeLast()
                    kickSpringLoop()
                }

                if (hit.zone != activeZone || hit.index != selectedIndex) {
                    val prevZone = activeZone
                    val prevIndex = selectedIndex
                    activeZone = hit.zone
                    selectedIndex = hit.index
                    kickSpringLoop()
                    holdStartMs = System.currentTimeMillis()
                    holdProgress = 0f
                    holdTriggered = false
                    handler.removeCallbacks(holdTicker)

                    if (hit.zone != ActiveZone.CENTER_CANCEL) {
                        PieActionExecutor.performHaptic(context, settings.effectiveHaptic(), view = this)
                        PieActionExecutor.playFeedbackSound(settings.soundPack, 1.0f + hit.index.coerceAtLeast(0) * 0.045f, context)
                    }
                    if (currentSelectedBaseItem()?.holdItem != null) {
                        handler.postDelayed(holdTicker, 16L)
                    }
                    if (hit.zone == ActiveZone.SLIDER_BAND && hit.index in sliderLevels.indices && (prevZone != ActiveZone.SLIDER_BAND || prevIndex != hit.index)) {
                        sliderTouchStartNorm = hit.angleNormalized
                        sliderInitialLevel = sliderLevels[hit.index]
                    }
                }

                if (activeZone == ActiveZone.SLIDER_BAND && selectedIndex in sliderLevels.indices) {
                    val newLevel = if (settings.sliderBehavior == SliderBehavior.TAP_TO_SET) {
                        hit.angleNormalized
                    } else {
                        (sliderInitialLevel + (hit.angleNormalized - sliderTouchStartNorm)).coerceIn(0f, 1f)
                    }
                    if (abs(newLevel - sliderLevels[selectedIndex]) > 0.045f) {
                        PieActionExecutor.performThrottledSliderTick(context, settings.effectiveHaptic(), view = this)
                        PieActionExecutor.playFeedbackSound(settings.soundPack, 0.85f + newLevel * 0.42f, context)
                    }
                    sliderLevels[selectedIndex] = newLevel
                    if (!practiceSandbox) {
                        PieActionExecutor.applySliderNormalizedLevel(context, sliderKinds[selectedIndex], newLevel)
                    }
                }
                invalidate()
            }

            MotionEvent.ACTION_UP -> {
                if (activeZone == ActiveZone.CENTER_CANCEL && settings.flickToSelect && settings.slices.isNotEmpty()) {
                    velocityTracker?.computeCurrentVelocity(1000)
                    val vx = velocityTracker?.xVelocity ?: 0f
                    val vy = velocityTracker?.yVelocity ?: 0f
                    if (hypot(vx, vy) > 500f * density) {
                        var deg = Math.toDegrees(atan2(vy.toDouble(), vx.toDouble())).toFloat()
                        if (side != PieAnchorSide.LEFT && side != PieAnchorSide.BOTTOM_LEFT_CORNER && deg < 0f) {
                            deg += 360f
                        }
                        val (startDeg, sweepDeg) = PieCanvasEngine.computeArcSpanForSide(side, settings.slices.size, settings.fillTheEdge)
                        if (deg in (startDeg - 26f)..(startDeg + sweepDeg + 26f)) {
                            val rawSlot = (((deg - startDeg) / (sweepDeg / settings.slices.size)).toInt())
                                .coerceIn(0, settings.slices.lastIndex)
                            activeZone = ActiveZone.MAIN_SLICE
                            selectedIndex = PieCanvasEngine.sliceVisualIndexOrder(side, rawSlot, settings.slices.size)
                        }
                    }
                }
                commitSelection()
                animateCloseAndFinish()
            }

            MotionEvent.ACTION_CANCEL -> {
                animateCloseAndFinish()
            }
        }
    }

    private fun buildSubRingItems(slice: PieSliceItem): List<PieSliceItem> {
        return when (slice.kind) {
            PieItemKind.RING -> {
                val ringItems = settings.customRings.firstOrNull { it.id == slice.ringId }?.items.orEmpty()
                ringItems.ifEmpty {
                    listOf(
                        PieSliceItem(
                            kind = PieItemKind.URL_SHORTCUT,
                            customLabel = "Add buttons in Sensu",
                            customIconKey = "donut_large",
                            url = "sensu://open_app",
                        )
                    )
                }
            }
            PieItemKind.MODULE -> {
                when (slice.moduleKind) {
                    SmartModuleKind.RECENT_APPS -> {
                        val recents = PieStateRepository.runtime.value.recentPackages
                        if (recents.isEmpty()) {
                            listOf(PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.RECENTS, customLabel = "Recents"))
                        } else {
                            recents.take(6).map { pkg ->
                                val label = PieStateRepository.runtime.value.installedApps
                                    .firstOrNull { it.packageName == pkg }?.label ?: pkg.substringAfterLast('.')
                                PieSliceItem(kind = PieItemKind.APP, packageName = pkg, customLabel = label)
                            }
                        }
                    }
                    SmartModuleKind.NOW_PLAYING -> listOf(
                        PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.PREVIOUS_TRACK),
                        PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.PLAY_PAUSE),
                        PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.NEXT_TRACK),
                        PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.MEDIA_OUTPUT),
                    )
                    SmartModuleKind.CURRENT_APP -> listOf(
                        PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.APP_INFO),
                        PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.FORCE_STOP),
                        PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.SPLIT_SCREEN),
                        PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.CLOSE_APP),
                    )
                    SmartModuleKind.CALENDAR -> {
                        val events = PieStateRepository.queryRemainingTodayEvents(context)
                        val eventSlices = events.take(4).map { ev ->
                            PieSliceItem(
                                kind = PieItemKind.URL_SHORTCUT,
                                customLabel = ev.title,
                                customIconKey = "calendar",
                                url = "content://com.android.calendar/events/${ev.id}",
                            )
                        }
                        eventSlices + PieSliceItem(
                            kind = PieItemKind.URL_SHORTCUT,
                            customLabel = "New event",
                            customIconKey = "calendar",
                            url = "sensu://new_calendar_event",
                        )
                    }
                }
            }
            else -> emptyList()
        }
    }

    private fun commitSelection() {
        val chosenItem: PieSliceItem? = when (activeZone) {
            ActiveZone.MAIN_SLICE -> {
                val base = settings.slices.getOrNull(selectedIndex)
                if (holdTriggered && base?.holdItem != null) base.holdItem else base
            }
            ActiveZone.SUB_RING -> {
                val base = ringStack.lastOrNull()?.first?.getOrNull(selectedIndex)
                if (holdTriggered && base?.holdItem != null) base.holdItem else base
            }
            ActiveZone.OUTER_RING -> {
                val base = settings.outerRingItems.getOrNull(selectedIndex)
                if (holdTriggered && base?.holdItem != null) base.holdItem else base
            }
            ActiveZone.SLIDER_BAND -> {
                val kind = sliderKinds.getOrNull(selectedIndex)
                val pct = ((sliderLevels.getOrElse(selectedIndex) { 0.5f }) * 100).toInt()
                if (practiceSandbox && kind != null) {
                    onPracticePicked?.invoke("${kind.label} $pct%")
                }
                null
            }
            ActiveZone.CENTER_CANCEL -> null
        }

        if (chosenItem != null) {
            PieActionExecutor.performHaptic(context, settings.effectiveHaptic(), view = this)
            PieActionExecutor.playFeedbackSound(settings.soundPack, 1.2f, context)
            if (practiceSandbox) {
                onPracticePicked?.invoke(chosenItem.displayLabel(settings.customRings))
            } else {
                PieStateRepository.recordSwipeAction(chosenItem.displayLabel(settings.customRings))
                when {
                    chosenItem.url == "sensu://open_app" -> {
                        runCatching {
                            context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
                        }
                    }
                    chosenItem.url == "sensu://new_calendar_event" -> {
                        PieActionExecutor.createNewCalendarEvent(context)
                    }
                    chosenItem.url.startsWith("content://com.android.calendar/events/") -> {
                        val id = chosenItem.url.substringAfterLast('/').toLongOrNull()
                        if (id != null) PieActionExecutor.openCalendarEvent(context, id)
                    }
                    else -> {
                        PieActionExecutor.executeSlice(context, chosenItem, service)
                    }
                }
            }
        }
    }
}

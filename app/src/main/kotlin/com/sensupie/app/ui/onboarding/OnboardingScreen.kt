package com.sensupie.app.ui.onboarding

import android.annotation.SuppressLint
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Rect
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sensupie.app.data.CenterWidgetKind
import com.sensupie.app.data.PieStateRepository
import com.sensupie.app.data.SensuSettings
import com.sensupie.app.overlay.ActiveZone
import com.sensupie.app.overlay.InteractivePieSessionView
import com.sensupie.app.overlay.PieAnchorSide
import com.sensupie.app.overlay.PieCanvasEngine

/**
 * Sensu 3-Step Onboarding.
 */
@Composable
fun OnboardingScreen(
    settings: SensuSettings,
    onFinish: () -> Unit,
) {
    val context = LocalContext.current
    var step by remember { mutableIntStateOf(0) }
    var accessibilityGranted by remember { mutableStateOf(PieStateRepository.isAccessibilityEnabled(context)) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val nowGranted = PieStateRepository.isAccessibilityEnabled(context)
        if (!accessibilityGranted && nowGranted && step == 1) {
            step = 2
        }
        accessibilityGranted = nowGranted
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    if (step > 0) {
                        IconButton(
                            onClick = { step-- },
                            modifier = Modifier.align(Alignment.CenterStart),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }

                    // 3 Horizontal Segmented Progress Pills
                    Row(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .width(235.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (i in 0..2) {
                            val active = i <= step
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                    ),
                            )
                        }
                    }
                }
            },
            bottomBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                ) {
                    val isContinueStep = step == 1
                    val containerCol = if (isContinueStep && !accessibilityGranted) {
                        Color(0xFF9DB5D2)
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                    Button(
                        onClick = { if (step < 2) step++ else onFinish() },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = containerCol,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                    ) {
                        Text(
                            text = when (step) {
                                0 -> "Get started"
                                1 -> "Continue"
                                else -> "Finish"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        ) { innerPadding ->
            when (step) {
                0 -> WelcomePieStep(
                    settings = settings,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 24.dp),
                )
                1 -> OnePermissionStep(
                    granted = accessibilityGranted,
                    onAllowClick = {
                        PieStateRepository.markAwaitingAccessibilityReturn(true)
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 24.dp),
                )
                2 -> PickEdgeHandleStep(
                    settings = settings,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 24.dp),
                )
            }
        }

        // Live Edge Drag Overlay active right on Step 3 ("Try it now: drag in from the handle on the edge of this screen")
        if (step == 2) {
            OnboardingEdgeTryOverlay(settings = settings)
        }
    }
}

@Composable
private fun WelcomePieStep(
    settings: SensuSettings,
    modifier: Modifier = Modifier,
) {
    var selectedIdx by remember { mutableIntStateOf((settings.slices.size - 1).coerceAtLeast(0)) }
    val hoverAnim = remember { Animatable(1f) }

    LaunchedEffect(selectedIdx) {
        hoverAnim.snapTo(0.2f)
        hoverAnim.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow))
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Large Frosted Right-Edge Pie Showcase Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 6.dp, bottom = 20.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF7B8694),
                            Color(0xFFAEB9C7),
                            Color(0xFFDCE6F2),
                        ),
                        center = Offset(920f, 520f),
                        radius = 860f,
                    )
                ),
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    object : View(ctx) {
                        override fun onDraw(canvas: android.graphics.Canvas) {
                            super.onDraw(canvas)
                            val dm = resources.displayMetrics
                            val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                                Configuration.UI_MODE_NIGHT_YES
                            val cur = PieStateRepository.settings.value
                            val hovers = FloatArray(cur.slices.size) { idx ->
                                if (idx == selectedIdx) hoverAnim.value else 0f
                            }
                            PieCanvasEngine.drawPie(
                                canvas = canvas,
                                context = ctx,
                                anchorX = width.toFloat(),
                                anchorY = height * 0.50f,
                                side = PieAnchorSide.RIGHT,
                                density = dm.density * 0.80f,
                                settings = cur.copy(centerWidget = CenterWidgetKind.NOTHING),
                                systemDark = isDark,
                                openProgress = 1f,
                                activeZone = ActiveZone.MAIN_SLICE,
                                selectedIndex = selectedIdx.coerceIn(0, (cur.slices.size - 1).coerceAtLeast(0)),
                                holdProgress = 0f,
                                holdTriggered = false,
                                subRingItems = null,
                                sliderLevels = listOf(0.58f, 0.54f),
                                drawBackdropDim = false,
                                sliceHoverAmounts = hovers,
                            )
                        }

                        override fun onTouchEvent(event: MotionEvent): Boolean {
                            if (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_MOVE) {
                                val dm = resources.displayMetrics
                                val cur = PieStateRepository.settings.value
                                val hit = PieCanvasEngine.hitTest(
                                    anchorX = width.toFloat(),
                                    anchorY = height * 0.50f,
                                    touchX = event.x,
                                    touchY = event.y,
                                    side = PieAnchorSide.RIGHT,
                                    density = dm.density * 0.80f,
                                    settings = cur,
                                    subRingItems = null,
                                )
                                if (hit.zone == ActiveZone.MAIN_SLICE && hit.index >= 0 && hit.index != selectedIdx) {
                                    selectedIdx = hit.index
                                }
                                return true
                            }
                            return super.onTouchEvent(event)
                        }
                    }
                },
                update = { view ->
                    settings.hashCode()
                    selectedIdx
                    hoverAnim.value
                    view.invalidate()
                },
            )
        }

        Column(
            modifier = Modifier.padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Your controls,\nunder your thumb.",
                fontSize = 31.sp,
                lineHeight = 37.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Swipe in from a small handle on the edge of any screen. A pie of buttons opens beneath your finger. Slide toward one and let go.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun OnePermissionStep(
    granted: Boolean,
    onAllowClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(top = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "One permission\nto get going",
            fontSize = 31.sp,
            lineHeight = 37.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "Sensu only uses it to press buttons for you and to draw itself over other apps.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(8.dp))

        // White Rounded Accessibility Card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(20.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(46.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (granted) Icons.Default.Check else Icons.Default.AccessibilityNew,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Accessibility", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Lets Sensu press Back, Home and Recents, lock the screen and take screenshots.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onAllowClick,
                        enabled = !granted,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            if (granted) Icons.Default.Check else Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (granted) "Allowed" else "Allow")
                    }
                }
            }
        }
    }
}

@Composable
private fun PickEdgeHandleStep(
    settings: SensuSettings,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(top = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Where should\nthe handle live?",
            fontSize = 31.sp,
            lineHeight = 37.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "Pick an edge. You can set its length, width and height later.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(6.dp))

        // 3 Phone-Bezel Illustration Cards (Left, Right, Both — matching Onboarding Screenshot 4!)
        val options = listOf(
            Triple("Left", true, false),
            Triple("Right", false, true),
            Triple("Both", true, true),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            options.forEach { (label, lOn, rOn) ->
                val selected = settings.leftEdgeEnabled == lOn && settings.rightEdgeEnabled == rOn
                Surface(
                    onClick = {
                        PieStateRepository.updateSettings {
                            it.copy(leftEdgeEnabled = lOn, rightEdgeEnabled = rOn)
                        }
                    },
                    shape = RoundedCornerShape(24.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .weight(1f)
                        .height(176.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        PhoneHandleDiagram(
                            showLeft = lOn,
                            showRight = rOn,
                            tint = if (selected) Color(0xFF0E294B) else Color(0xFF566372),
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // "Try it now" Hint Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(
                    Icons.Default.Swipe,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
                Text(
                    text = "Try it now: drag in from the handle on the edge of this screen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PhoneHandleDiagram(
    showLeft: Boolean,
    showRight: Boolean,
    tint: Color,
) {
    Canvas(modifier = Modifier.size(width = 58.dp, height = 96.dp)) {
        val strokePx = 2.2.dp.toPx()
        drawRoundRect(
            color = tint,
            topLeft = Offset(strokePx, strokePx),
            size = Size(size.width - strokePx * 2, size.height - strokePx * 2),
            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
            style = Stroke(width = strokePx),
        )
        val pillW = 4.2.dp.toPx()
        val pillH = size.height * 0.34f
        val pillTop = (size.height - pillH) * 0.5f
        if (showLeft) {
            drawRoundRect(
                color = tint,
                topLeft = Offset(strokePx * 2.6f, pillTop),
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(pillW, pillW),
            )
        }
        if (showRight) {
            drawRoundRect(
                color = tint,
                topLeft = Offset(size.width - strokePx * 2.6f - pillW, pillTop),
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(pillW, pillW),
            )
        }
    }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun OnboardingEdgeTryOverlay(settings: SensuSettings) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            object : FrameLayout(ctx) {
                private var sessionView: InteractivePieSessionView? = null
                private var downX = 0f
                private var draggingLeft: Boolean? = null

                init {
                    setWillNotDraw(false)
                }

                override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
                    super.onLayout(changed, left, top, right, bottom)
                    val dm = resources.displayMetrics
                    val ew = (42 * dm.density).toInt()
                    val maxH = (200 * dm.density).toInt().coerceAtMost(height)
                    val midY = (height - maxH) / 2
                    systemGestureExclusionRects = listOf(
                        Rect(0, midY, ew, midY + maxH),
                        Rect((width - ew).coerceAtLeast(0), midY, width, midY + maxH),
                    )
                }

                override fun onDraw(canvas: android.graphics.Canvas) {
                    super.onDraw(canvas)
                    val dm = resources.displayMetrics
                    val cur = PieStateRepository.settings.value
                    val hPx = cur.leftHandle.lengthDp * dm.density
                    val yTop = (height - hPx) * cur.leftHandle.verticalFraction
                    if (cur.leftEdgeEnabled) {
                        canvas.save()
                        canvas.translate(0f, yTop)
                        PieCanvasEngine.drawEdgeHandle(
                            canvas = canvas,
                            width = 20f * dm.density,
                            height = hPx,
                            isLeftEdge = true,
                            config = cur.leftHandle,
                            themePrimaryArgb = 0xFF6B7785.toInt(),
                            accentArgb = cur.customAccentArgb.toInt(),
                            systemDark = false,
                            density = dm.density,
                        )
                        canvas.restore()
                    }
                    if (cur.rightEdgeEnabled) {
                        canvas.save()
                        canvas.translate(width - 20f * dm.density, yTop)
                        PieCanvasEngine.drawEdgeHandle(
                            canvas = canvas,
                            width = 20f * dm.density,
                            height = hPx,
                            isLeftEdge = false,
                            config = cur.leftHandle,
                            themePrimaryArgb = 0xFF6B7785.toInt(),
                            accentArgb = cur.customAccentArgb.toInt(),
                            systemDark = false,
                            density = dm.density,
                        )
                        canvas.restore()
                    }
                }

                override fun onTouchEvent(event: MotionEvent): Boolean {
                    val dm = resources.displayMetrics
                    val cur = PieStateRepository.settings.value
                    val zone = 36f * dm.density
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            downX = event.x
                            draggingLeft = when {
                                cur.leftEdgeEnabled && event.x <= zone -> true
                                cur.rightEdgeEnabled && event.x >= width - zone -> false
                                else -> null
                            }
                            return draggingLeft != null
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val isLeft = draggingLeft ?: return false
                            val inward = if (isLeft) event.x - downX else downX - event.x
                            if (sessionView == null && inward > 8f * dm.density) {
                                val loc = IntArray(2)
                                getLocationOnScreen(loc)
                                val rawAx = if (isLeft) loc[0].toFloat() else (loc[0] + width).toFloat()
                                val sv = InteractivePieSessionView(
                                    context = ctx,
                                    side = if (isLeft) PieAnchorSide.LEFT else PieAnchorSide.RIGHT,
                                    rawAnchorX = rawAx,
                                    rawAnchorY = event.rawY,
                                    practiceSandbox = true,
                                    service = null,
                                    onPracticePicked = null,
                                    onFinished = {
                                        sessionView?.cleanup()
                                        sessionView?.let { removeView(it) }
                                        sessionView = null
                                    },
                                )
                                addView(sv, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
                                sessionView = sv
                            }
                            sessionView?.handleExternalTouch(event)
                            return true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            sessionView?.handleExternalTouch(event)
                            draggingLeft = null
                            return true
                        }
                    }
                    return false
                }
            }
        },
        update = { view ->
            settings.hashCode()
            view.invalidate()
        },
    )
}

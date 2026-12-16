package com.sensupie.app.ui.practice

import android.annotation.SuppressLint
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Bundle
import android.view.MotionEvent
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Swipe
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.sensupie.app.data.PieStateRepository
import com.sensupie.app.overlay.InteractivePieSessionView
import com.sensupie.app.overlay.PieAnchorSide
import com.sensupie.app.overlay.PieCanvasEngine
import com.sensupie.app.ui.theme.SensuPieTheme

class PracticeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by PieStateRepository.settings.collectAsState()
            SensuPieTheme(settings = settings) {
                Scaffold(
                    topBar = {
                        @OptIn(ExperimentalMaterial3Api::class)
                        TopAppBar(
                            title = { Text("Practice") },
                            navigationIcon = {
                                IconButton(onClick = { finish() }) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                                }
                            },
                            actions = {
                                TextButton(onClick = { finish() }) {
                                    Text("Done")
                                }
                            },
                        )
                    }
                ) { innerPadding ->
                    PracticeSandboxBox(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    )
                }
            }
        }
    }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
fun PracticeSandboxBox(
    modifier: Modifier = Modifier,
) {
    val settings by PieStateRepository.settings.collectAsState()
    var lastPicked by remember { mutableStateOf<String?>(null) }
    var pickCount by remember { mutableIntStateOf(0) }

    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(68.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Swipe,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }

            Text(
                text = if (lastPicked == null) "Swipe in from the edge" else "That was $lastPicked",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )

            val guidance = when {
                lastPicked == null ->
                    "Start on the handle on the left or right edge and drag toward the middle of the screen."
                pickCount == 1 ->
                    "On this page the pie only says what you picked. Anywhere else, it happens. Now open a ring: slide onto Apps and keep going outward!"
                else ->
                    "On this page the sliders only move. Anywhere else, they change the level for real. Swipe in and slide onto the outer Brightness or Volume arc!"
            }
            Text(
                text = guidance,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                object : FrameLayout(ctx) {
                    private var sessionView: InteractivePieSessionView? = null
                    private var downX = 0f
                    private var draggingEdge: Boolean? = null

                    init {
                        setWillNotDraw(false)
                    }

                    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
                        super.onLayout(changed, left, top, right, bottom)
                        val dm = resources.displayMetrics
                        val ew = (48 * dm.density).toInt()
                        val maxH = (200 * dm.density).toInt().coerceAtMost(height)
                        val midTop = (height - maxH) / 2
                        systemGestureExclusionRects = listOf(
                            Rect(0, midTop, ew, midTop + maxH),
                            Rect((width - ew).coerceAtLeast(0), midTop, width, midTop + maxH),
                        )
                    }

                    override fun onDraw(canvas: android.graphics.Canvas) {
                        super.onDraw(canvas)
                        val dm = resources.displayMetrics
                        val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                            Configuration.UI_MODE_NIGHT_YES
                        val cur = PieStateRepository.settings.value
                        val hPx = cur.leftHandle.lengthDp * dm.density
                        val yTop = (height - hPx) * cur.leftHandle.verticalFraction

                        canvas.save()
                        canvas.translate(0f, yTop)
                        PieCanvasEngine.drawEdgeHandle(
                            canvas = canvas,
                            width = 24f * dm.density,
                            height = hPx,
                            isLeftEdge = true,
                            config = cur.leftHandle.copy(visibilityPercent = cur.leftHandle.visibilityPercent.coerceAtLeast(65)),
                            themePrimaryArgb = cur.appPalette.primaryArgb.toInt(),
                            accentArgb = cur.customAccentArgb.toInt(),
                            systemDark = isDark,
                            density = dm.density,
                        )
                        canvas.restore()

                        val rCfg = if (cur.sameOnBothSides) cur.leftHandle else cur.rightHandle
                        val rhPx = rCfg.lengthDp * dm.density
                        val ryTop = (height - rhPx) * rCfg.verticalFraction
                        canvas.save()
                        canvas.translate(width - 24f * dm.density, ryTop)
                        PieCanvasEngine.drawEdgeHandle(
                            canvas = canvas,
                            width = 24f * dm.density,
                            height = rhPx,
                            isLeftEdge = false,
                            config = rCfg.copy(visibilityPercent = rCfg.visibilityPercent.coerceAtLeast(65)),
                            themePrimaryArgb = cur.appPalette.primaryArgb.toInt(),
                            accentArgb = cur.customAccentArgb.toInt(),
                            systemDark = isDark,
                            density = dm.density,
                        )
                        canvas.restore()
                    }

                    override fun onTouchEvent(event: MotionEvent): Boolean {
                        val dm = resources.displayMetrics
                        val edgeZone = 46f * dm.density
                        when (event.actionMasked) {
                            MotionEvent.ACTION_DOWN -> {
                                downX = event.x
                                draggingEdge = when {
                                    event.x <= edgeZone -> true
                                    event.x >= width - edgeZone -> false
                                    else -> null
                                }
                                if (draggingEdge != null) {
                                    parent?.requestDisallowInterceptTouchEvent(true)
                                }
                                return draggingEdge != null
                            }
                            MotionEvent.ACTION_MOVE -> {
                                val isLeft = draggingEdge ?: return false
                                val inward = if (isLeft) event.x - downX else downX - event.x
                                if (sessionView == null && inward > 8f * dm.density) {
                                    val loc = IntArray(2)
                                    getLocationOnScreen(loc)
                                    val rawAnchorX = if (isLeft) loc[0].toFloat() else (loc[0] + width).toFloat()
                                    val sv = InteractivePieSessionView(
                                        context = ctx,
                                        side = if (isLeft) PieAnchorSide.LEFT else PieAnchorSide.RIGHT,
                                        rawAnchorX = rawAnchorX,
                                        rawAnchorY = event.rawY,
                                        practiceSandbox = true,
                                        service = null,
                                        onPracticePicked = { picked ->
                                            lastPicked = picked
                                            pickCount++
                                        },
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
                                draggingEdge = null
                                return true
                            }
                        }
                        return super.onTouchEvent(event)
                    }
                }
            },
            update = { view ->
                settings.hashCode()
                view.invalidate()
            },
        )

        if (lastPicked != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(20.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Text(
                    text = "Picked: $lastPicked",
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}

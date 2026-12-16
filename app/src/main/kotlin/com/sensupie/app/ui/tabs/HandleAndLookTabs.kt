package com.sensupie.app.ui.tabs

import com.sensupie.app.data.withTheme

import android.content.res.Configuration
import android.view.MotionEvent
import android.view.View
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sensupie.app.controls.PieActionExecutor
import com.sensupie.app.data.*
import com.sensupie.app.overlay.ActiveZone
import com.sensupie.app.overlay.PieAnchorSide
import com.sensupie.app.overlay.PieCanvasEngine
import com.sensupie.app.ui.theme.SensuSectionHeader
import com.sensupie.app.ui.theme.SensuThickSlider
import com.sensupie.app.ui.theme.SensuTonalIconBadge
import com.sensupie.app.ui.theme.segmentedCardShape
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Sensu Look Screen.
 * Features a sticky top frosted bottom-center semicircle Pie preview + scrollable M3 Expressive sections.
 */
@Composable
fun LookTabScreen(settings: SensuSettings) {
    val context = LocalContext.current
    val localView = LocalView.current
    val densityVal = LocalDensity.current.density
    val systemDark = isSystemInDarkTheme()
    val scope = rememberCoroutineScope()
    val previewAnim = remember { Animatable(1f) }
    var previewSelectedIdx by remember { mutableIntStateOf(1) }
    var expandCenter by remember { mutableStateOf(true) }
    var expandSound by remember { mutableStateOf(true) }
    var expandShapeSurface by remember { mutableStateOf(false) }
    var showColorWheelDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Sticky Top Frosted Semicircle Pie Preview Card
        Surface(
            color = MaterialTheme.colorScheme.background,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .height(172.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF8894A4),
                                Color(0xFFB5C1D0),
                                Color(0xFFDDE7F3),
                            ),
                            center = Offset(520f, 450f),
                            radius = 600f,
                        )
                    ),
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(settings.slices.size) {
                            awaitEachGesture {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val ch = event.changes.firstOrNull() ?: break
                                    if (!ch.pressed) break
                                    val hit = PieCanvasEngine.hitTest(
                                        anchorX = size.width * 0.5f,
                                        anchorY = size.height.toFloat(),
                                        touchX = ch.position.x,
                                        touchY = ch.position.y,
                                        side = PieAnchorSide.BOTTOM_CENTER,
                                        density = densityVal * 0.68f,
                                        settings = settings,
                                        subRingItems = null,
                                    )
                                    if (hit.zone == ActiveZone.MAIN_SLICE && hit.index >= 0 && hit.index != previewSelectedIdx) {
                                        previewSelectedIdx = hit.index
                                        PieActionExecutor.performHaptic(context, settings.effectiveHaptic(), view = localView)
                                        PieActionExecutor.playFeedbackSound(settings.soundPack, 1.0f + hit.index * 0.04f, context)
                                    }
                                    ch.consume()
                                }
                            }
                        },
                ) {
                    PieCanvasEngine.drawPie(
                        canvas = drawContext.canvas.nativeCanvas,
                        context = context,
                        anchorX = size.width * 0.5f,
                        anchorY = size.height,
                        side = PieAnchorSide.BOTTOM_CENTER,
                        density = densityVal * 0.68f,
                        settings = settings,
                        systemDark = systemDark,
                        openProgress = previewAnim.value,
                        activeZone = ActiveZone.MAIN_SLICE,
                        selectedIndex = previewSelectedIdx.coerceIn(0, (settings.slices.size - 1).coerceAtLeast(0)),
                        holdProgress = 0f,
                        holdTriggered = false,
                        subRingItems = null,
                        sliderLevels = listOf(0.56f, 0.72f, 0.5f),
                        drawBackdropDim = false,
                    )
                }
            }
        }

        // Scrollable Look Controls
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. Visual Theme Cards Row
            item {
                SensuSectionHeader(title = "Theme", trailing = settings.themePreset.label)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(PieThemePreset.entries) { preset ->
                        val selected = settings.themePreset == preset
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            OutlinedCard(
                                onClick = { PieStateRepository.updateSettings { it.withTheme(preset) } },
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(
                                    if (selected) 2.5.dp else 1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier.size(108.dp),
                            ) {
                                ThemeMiniPiePreview(preset = preset)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                preset.label,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            // 2. Color Style & Custom Swatches
            item {
                Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Color", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ColorStylePreset.entries) { cs ->
                                FilterChip(
                                    selected = settings.colorStyle == cs,
                                    onClick = { PieStateRepository.updateSettings { it.copy(colorStyle = cs) } },
                                    label = { Text(cs.label) },
                                )
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            items(settings.savedCustomColors) { argb ->
                                val selected = settings.customAccentArgb == argb
                                Surface(
                                    onClick = {
                                        PieStateRepository.updateSettings {
                                            it.copy(colorStyle = ColorStylePreset.ACCENT, customAccentArgb = argb)
                                        }
                                    },
                                    shape = CircleShape,
                                    color = Color(argb),
                                    border = if (selected) BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface) else null,
                                    modifier = Modifier.size(38.dp),
                                ) {}
                            }
                            item {
                                FilledTonalIconButton(onClick = { showColorWheelDialog = true }) {
                                    Icon(Icons.Default.Add, contentDescription = "Custom color")
                                }
                            }
                        }
                    }
                }
            }

            // 3. Motion Card
            item {
                SensuSectionHeader(title = "Motion")
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Surface(
                        shape = segmentedCardShape(0, 2),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(modifier = Modifier.padding(18.dp)) {
                            SensuThickSlider(
                                label = "Speed",
                                valueText = "${settings.motionSpeedPercent}%",
                                value = settings.motionSpeedPercent.toFloat(),
                                range = 40f..200f,
                                onChange = { v -> PieStateRepository.updateSettings { it.copy(motionSpeedPercent = v.toInt()) } },
                            )
                        }
                    }

                    Surface(
                        shape = segmentedCardShape(1, 2),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Style", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(4.dp))
                            val styles = OpenMotionStyle.entries
                            styles.forEachIndexed { idx, ms ->
                                val sel = settings.motionStyle == ms
                                val icon = when (ms) {
                                    OpenMotionStyle.FAN -> Icons.Default.Flare
                                    OpenMotionStyle.RIPPLE -> Icons.Default.Sensors
                                    OpenMotionStyle.CASCADE -> Icons.Default.MoreHoriz
                                    OpenMotionStyle.FLIP -> Icons.Default.Flip
                                    OpenMotionStyle.GATHER -> Icons.Default.CloseFullscreen
                                    OpenMotionStyle.SWEEP -> Icons.Default.Timelapse
                                    OpenMotionStyle.INSTANT -> Icons.Default.Bolt
                                }
                                Surface(
                                    onClick = {
                                        PieStateRepository.updateSettings { it.copy(motionStyle = ms) }
                                        scope.launch {
                                            previewAnim.snapTo(0f)
                                            val dur = (260 * (100f / settings.motionSpeedPercent.coerceAtLeast(40))).toInt()
                                            previewAnim.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.62f, stiffness = 170f))
                                        }
                                    },
                                    shape = segmentedCardShape(idx, styles.size),
                                    color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.background.copy(alpha = 0.6f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        SensuTonalIconBadge(icon = icon, size = 38.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(ms.label, fontWeight = FontWeight.SemiBold)
                                            Text(ms.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (sel) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Shape & Surface Expandable Accordion + Reset Card
            item {
                Surface(
                    onClick = { expandShapeSurface = !expandShapeSurface },
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            SensuTonalIconBadge(icon = Icons.Default.RoundedCorner)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Shape, surface & icons", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${settings.pieRadiusDp} dp · ${settings.centerHolePercent}% hole · ${settings.cornerRoundnessDp} dp corners",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                if (expandShapeSurface) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                            )
                        }

                        AnimatedVisibility(visible = expandShapeSurface) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(top = 6.dp)) {
                                SensuThickSlider("Pie size", "${settings.pieRadiusDp} dp", settings.pieRadiusDp.toFloat(), 105f..210f) { v ->
                                    PieStateRepository.updateSettings { it.copy(pieRadiusDp = v.toInt()) }
                                }
                                SensuThickSlider("Center hole", "${settings.centerHolePercent}%", settings.centerHolePercent.toFloat(), 22f..60f) { v ->
                                    PieStateRepository.updateSettings { it.copy(centerHolePercent = v.toInt()) }
                                }
                                SensuThickSlider("Corner roundness", "${settings.cornerRoundnessDp} dp", settings.cornerRoundnessDp.toFloat(), 2f..26f) { v ->
                                    PieStateRepository.updateSettings { it.copy(cornerRoundnessDp = v.toInt()) }
                                }
                                SensuThickSlider("Slice gap", "${settings.sliceGapDp} dp", settings.sliceGapDp.toFloat(), 0f..10f) { v ->
                                    PieStateRepository.updateSettings { it.copy(sliceGapDp = v.toInt()) }
                                }
                                SensuThickSlider("Dim behind the pie", "${settings.dimBehindPercent}%", settings.dimBehindPercent.toFloat(), 0f..75f) { v ->
                                    PieStateRepository.updateSettings { it.copy(dimBehindPercent = v.toInt()) }
                                }
                                SensuThickSlider("Icon size", "${settings.iconSizeDp} dp", settings.iconSizeDp.toFloat(), 16f..34f) { v ->
                                    PieStateRepository.updateSettings { it.copy(iconSizeDp = v.toInt()) }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Background blur", fontWeight = FontWeight.Medium)
                                    Switch(
                                        checked = settings.backgroundBlur,
                                        onCheckedChange = { on -> PieStateRepository.updateSettings { it.copy(backgroundBlur = on) } },
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Bevel highlight", fontWeight = FontWeight.Medium)
                                    Switch(
                                        checked = settings.bevelEnabled,
                                        onCheckedChange = { on -> PieStateRepository.updateSettings { it.copy(bevelEnabled = on) } },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Reset Theme Row
            item {
                Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SensuTonalIconBadge(icon = Icons.Default.RestartAlt)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Reset ${settings.themePreset.label}", fontWeight = FontWeight.SemiBold)
                            Text("Undo every change to this theme", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        FilledTonalButton(
                            onClick = {
                                PieStateRepository.updateSettings {
                                    it.withTheme(it.themePreset).copy(
                                        pieRadiusDp = 154,
                                        centerHolePercent = 36,
                                        dimBehindPercent = 32,
                                        motionSpeedPercent = 100,
                                        motionStyle = OpenMotionStyle.FAN,
                                    )
                                }
                            },
                            shape = CircleShape,
                        ) { Text("Reset") }
                    }
                }
            }

            // 5. In every theme
            item {
                SensuSectionHeader(title = "In every theme")
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    // Fill the edge
                    Surface(shape = segmentedCardShape(0, 3), color = MaterialTheme.colorScheme.surface) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text("Fill the edge", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Slices spread along the whole edge, however many. The outer ring follows them.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = settings.fillTheEdge,
                                onCheckedChange = { on -> PieStateRepository.updateSettings { it.copy(fillTheEdge = on) } },
                            )
                        }
                    }

                    // Center of the pie accordion
                    Surface(
                        onClick = { expandCenter = !expandCenter },
                        shape = segmentedCardShape(1, 3),
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                SensuTonalIconBadge(icon = Icons.Default.Adjust)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Center of the pie", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text(settings.centerWidget.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(
                                    if (expandCenter) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                )
                            }

                            AnimatedVisibility(visible = expandCenter) {
                                val widgets = CenterWidgetKind.entries
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    widgets.forEachIndexed { idx, cw ->
                                        val sel = settings.centerWidget == cw
                                        val ic = when (cw) {
                                            CenterWidgetKind.NOTHING -> Icons.Default.Block
                                            CenterWidgetKind.CLOCK -> Icons.Default.Schedule
                                            CenterWidgetKind.BATTERY -> Icons.Default.BatteryFull
                                            CenterWidgetKind.DATE -> Icons.Default.CalendarToday
                                            CenterWidgetKind.ALERTS -> Icons.Default.Notifications
                                            CenterWidgetKind.NOW_PLAYING -> Icons.Default.MusicNote
                                        }
                                        Surface(
                                            onClick = { PieStateRepository.updateSettings { it.copy(centerWidget = cw) } },
                                            shape = segmentedCardShape(idx, widgets.size),
                                            color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.background.copy(alpha = 0.6f),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                SensuTonalIconBadge(icon = ic, size = 36.dp)
                                                Text(cw.label, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                                                if (sel) Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Sound accordion
                    Surface(
                        onClick = { expandSound = !expandSound },
                        shape = segmentedCardShape(2, 3),
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                SensuTonalIconBadge(icon = Icons.Default.VolumeUp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Sound", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text(settings.soundPack.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(
                                    if (expandSound) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                )
                            }

                            AnimatedVisibility(visible = expandSound) {
                                val packs = SoundPack.entries
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    packs.forEachIndexed { idx, sp ->
                                        val sel = settings.soundPack == sp
                                        Surface(
                                            onClick = {
                                                PieStateRepository.updateSettings { it.copy(soundPack = sp) }
                                                PieActionExecutor.playSoundPackPreview(context, sp)
                                                PieActionExecutor.performHaptic(context, settings.effectiveHaptic(), view = localView)
                                            },
                                            shape = segmentedCardShape(idx, packs.size),
                                            color = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.background.copy(alpha = 0.6f),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(sp.label, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                                                if (sel) Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showColorWheelDialog) {
        CircularColorWheelDialog(
            initialArgb = settings.customAccentArgb,
            onDismiss = { showColorWheelDialog = false },
            onApply = { newArgb ->
                PieStateRepository.updateSettings { cur ->
                    cur.copy(
                        colorStyle = ColorStylePreset.ACCENT,
                        customAccentArgb = newArgb,
                        savedCustomColors = (cur.savedCustomColors + newArgb).distinct(),
                    )
                }
                showColorWheelDialog = false
            },
        )
    }
}

/**
 * Sensu Handle Screen.
 */
@Composable
fun HandleTabScreen(settings: SensuSettings) {
    val context = LocalContext.current
    var editingRightSide by remember { mutableStateOf(!settings.leftEdgeEnabled && settings.rightEdgeEnabled) }
    var showHandleColorPicker by remember { mutableStateOf(false) }

    val activeConfig = if (!settings.sameOnBothSides && editingRightSide) settings.rightHandle else settings.leftHandle

    fun updateActiveHandle(transform: (SingleHandleConfig) -> SingleHandleConfig) {
        PieStateRepository.updateSettings { cur ->
            if (cur.sameOnBothSides) {
                val updated = transform(cur.leftHandle)
                cur.copy(leftHandle = updated, rightHandle = updated)
            } else if (editingRightSide) {
                cur.copy(rightHandle = transform(cur.rightHandle))
            } else {
                cur.copy(leftHandle = transform(cur.leftHandle))
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text("Handle", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(
                "Changes show up on this phone's edge right away",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // 1. Where to swipe from
        item {
            SensuSectionHeader(title = "Where to swipe from")
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Surface(shape = segmentedCardShape(0, 2), color = MaterialTheme.colorScheme.surface) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        SensuTonalIconBadge(icon = Icons.Default.Smartphone)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Left edge", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("Swipe in from the left side", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.leftEdgeEnabled,
                            onCheckedChange = { on ->
                                if (!on && !settings.rightEdgeEnabled) {
                                    Toast.makeText(context, "Keep at least one side handle", Toast.LENGTH_SHORT).show()
                                } else {
                                    PieStateRepository.updateSettings { it.copy(leftEdgeEnabled = on) }
                                }
                            },
                        )
                    }
                }

                Surface(shape = segmentedCardShape(1, 2), color = MaterialTheme.colorScheme.surface) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        SensuTonalIconBadge(icon = Icons.Default.Smartphone)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Right edge", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("Swipe in from the right side", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.rightEdgeEnabled,
                            onCheckedChange = { on ->
                                if (!on && !settings.leftEdgeEnabled) {
                                    Toast.makeText(context, "Keep at least one side handle", Toast.LENGTH_SHORT).show()
                                } else {
                                    PieStateRepository.updateSettings { it.copy(rightEdgeEnabled = on) }
                                }
                            },
                        )
                    }
                }
            }
        }

        // 2. Size and position
        item {
            SensuSectionHeader(title = "Size and position")
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Surface(shape = segmentedCardShape(0, 4), color = MaterialTheme.colorScheme.surface) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        SensuTonalIconBadge(icon = Icons.Default.Smartphone)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (editingRightSide && !settings.sameOnBothSides) "Right handle" else "Left handle",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "${activeConfig.lengthDp} dp long · ${activeConfig.thicknessDp} dp thick",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Surface(shape = segmentedCardShape(1, 4), color = MaterialTheme.colorScheme.surface) {
                    Box(modifier = Modifier.padding(18.dp)) {
                        SensuThickSlider(
                            label = "Length",
                            valueText = "${activeConfig.lengthDp} dp",
                            value = activeConfig.lengthDp.toFloat(),
                            range = 48f..220f,
                            onChange = { v -> updateActiveHandle { it.copy(lengthDp = v.toInt()) } },
                        )
                    }
                }

                Surface(shape = segmentedCardShape(2, 4), color = MaterialTheme.colorScheme.surface) {
                    Box(modifier = Modifier.padding(18.dp)) {
                        SensuThickSlider(
                            label = "Thickness",
                            valueText = "${activeConfig.thicknessDp} dp",
                            value = activeConfig.thicknessDp.toFloat(),
                            range = 3f..22f,
                            onChange = { v -> updateActiveHandle { it.copy(thicknessDp = v.toInt()) } },
                        )
                    }
                }

                Surface(shape = segmentedCardShape(3, 4), color = MaterialTheme.colorScheme.surface) {
                    Box(modifier = Modifier.padding(18.dp)) {
                        SensuThickSlider(
                            label = "Height on screen",
                            valueText = "${(activeConfig.verticalFraction * 100).toInt()}%",
                            value = activeConfig.verticalFraction,
                            range = 0.12f..0.88f,
                            onChange = { v -> updateActiveHandle { it.copy(verticalFraction = v) } },
                        )
                    }
                }
            }
        }

        // 3. Look: 2×4 Visual Shape Preview Grid + Color + Visibility
        item {
            SensuSectionHeader(title = "Look")
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Surface(shape = segmentedCardShape(0, 3), color = MaterialTheme.colorScheme.surface) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Shape", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(activeConfig.shape.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        val row1 = listOf(HandleShape.PILL, HandleShape.THREAD, HandleShape.GLOW, HandleShape.BEADS)
                        val row2 = listOf(HandleShape.DROP, HandleShape.MOON, HandleShape.TAB, HandleShape.AURORA)
                        for (rowShapes in listOf(row1, row2)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowShapes.forEach { shape ->
                                    val sel = activeConfig.shape == shape
                                    OutlinedCard(
                                        onClick = { updateActiveHandle { it.copy(shape = shape) } },
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(
                                            if (sel) 2.dp else 0.dp,
                                            if (sel) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        ),
                                        colors = CardDefaults.outlinedCardColors(
                                            containerColor = if (sel) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.background.copy(alpha = 0.7f),
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(92.dp),
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize()) {
                                            val handleDensity = LocalDensity.current.density
                                            val sampleConfig = remember(shape) {
                                                SingleHandleConfig(
                                                    shape = shape,
                                                    thicknessDp = 7,
                                                    visibilityPercent = 90,
                                                    colorMode = HandleColorMode.CONTRAST,
                                                )
                                            }
                                            Canvas(
                                                modifier = Modifier
                                                    .align(Alignment.CenterEnd)
                                                    .width(26.dp)
                                                    .height(54.dp),
                                            ) {
                                                PieCanvasEngine.drawEdgeHandle(
                                                    canvas = drawContext.canvas.nativeCanvas,
                                                    width = size.width,
                                                    height = size.height,
                                                    isLeftEdge = false,
                                                    config = sampleConfig,
                                                    themePrimaryArgb = 0xFF1F3858.toInt(),
                                                    accentArgb = 0xFF1F3858.toInt(),
                                                    systemDark = false,
                                                    density = handleDensity,
                                                )
                                            }
                                            Text(
                                                text = shape.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(10.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Color Row
                Surface(shape = segmentedCardShape(1, 3), color = MaterialTheme.colorScheme.surface) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Color", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            listOf(HandleColorMode.THEME, HandleColorMode.ACCENT, HandleColorMode.CONTRAST).forEach { cm ->
                                val sel = activeConfig.colorMode == cm
                                Surface(
                                    onClick = { updateActiveHandle { it.copy(colorMode = cm) } },
                                    shape = CircleShape,
                                    color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            cm.label,
                                            color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                }
                            }
                            FilledTonalIconButton(onClick = { showHandleColorPicker = true }) {
                                Icon(Icons.Default.Palette, contentDescription = "Custom handle color")
                            }
                        }
                    }
                }

                // Visibility Slider
                Surface(shape = segmentedCardShape(2, 3), color = MaterialTheme.colorScheme.surface) {
                    Box(modifier = Modifier.padding(18.dp)) {
                        SensuThickSlider(
                            label = "Visibility",
                            valueText = if (activeConfig.visibilityPercent == 0) "Hidden · still works" else "${activeConfig.visibilityPercent}%",
                            value = activeConfig.visibilityPercent.toFloat(),
                            range = 0f..100f,
                            onChange = { v -> updateActiveHandle { it.copy(visibilityPercent = v.toInt()) } },
                        )
                    }
                }
            }
        }

        // 4. Keyboard & Corner Handles
        item {
            SensuSectionHeader(title = "Keyboard & Corners")
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Surface(shape = segmentedCardShape(0, 2), color = MaterialTheme.colorScheme.surface) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Icon(Icons.Default.Keyboard, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Stay above the keyboard", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("Moves up while you type", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.stayAboveKeyboard,
                            onCheckedChange = { on -> PieStateRepository.updateSettings { it.copy(stayAboveKeyboard = on) } },
                        )
                    }
                }

                Surface(shape = segmentedCardShape(1, 2), color = MaterialTheme.colorScheme.surface) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Icon(Icons.Default.OpenInFull, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Bottom corner handles", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("Also open a quarter-pie from bottom corners", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = activeConfig.cornerHandleEnabled,
                            onCheckedChange = { on -> updateActiveHandle { it.copy(cornerHandleEnabled = on) } },
                        )
                    }
                }
            }
        }
    }

    if (showHandleColorPicker) {
        CircularColorWheelDialog(
            initialArgb = activeConfig.customColorArgb,
            onDismiss = { showHandleColorPicker = false },
            onApply = { argb ->
                updateActiveHandle { it.copy(colorMode = HandleColorMode.CUSTOM, customColorArgb = argb) }
                showHandleColorPicker = false
            },
        )
    }
}

@Composable
fun CircularColorWheelDialog(
    initialArgb: Long,
    onDismiss: () -> Unit,
    onApply: (Long) -> Unit,
) {
    val hsv = remember(initialArgb) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initialArgb.toInt(), it) }
    }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1].coerceAtLeast(0.4f)) }
    var bri by remember { mutableFloatStateOf(hsv[2].coerceAtLeast(0.45f)) }

    val pickedColor = remember(hue, sat, bri) { Color.hsv(hue, sat, bri) }
    var hexInput by remember(pickedColor) {
        mutableStateOf("%06X".format(0xFFFFFF and pickedColor.toArgb()))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom color") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Turn the ring to pick a hue", style = MaterialTheme.typography.bodySmall)
                Box(
                    modifier = Modifier.size(168.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    val dx = offset.x - size.width / 2f
                                    val dy = offset.y - size.height / 2f
                                    var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                                    if (deg < 0f) deg += 360f
                                    hue = deg
                                }
                            }
                            .pointerInput(Unit) {
                                detectDragGestures { change, _ ->
                                    val dx = change.position.x - size.width / 2f
                                    val dy = change.position.y - size.height / 2f
                                    var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                                    if (deg < 0f) deg += 360f
                                    hue = deg
                                }
                            }
                    ) {
                        val sweepColors = listOf(
                            Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                        )
                        val ringRadius = size.minDimension * 0.42f
                        drawCircle(
                            brush = Brush.sweepGradient(sweepColors),
                            radius = ringRadius,
                            style = Stroke(width = 22.dp.toPx(), cap = StrokeCap.Round),
                        )
                        val rad = Math.toRadians(hue.toDouble())
                        val thumb = Offset(
                            x = center.x + (cos(rad) * ringRadius).toFloat(),
                            y = center.y + (sin(rad) * ringRadius).toFloat(),
                        )
                        drawCircle(Color.White, radius = 12.dp.toPx(), center = thumb)
                        drawCircle(pickedColor, radius = 9.dp.toPx(), center = thumb)
                    }
                    Surface(shape = CircleShape, color = pickedColor, modifier = Modifier.size(62.dp)) {}
                }

                SensuThickSlider("Vividness", "${(sat * 100).toInt()}%", sat, 0f..1f) { sat = it }
                SensuThickSlider("Brightness", "${(bri * 100).toInt()}%", bri, 0.15f..1f) { bri = it }

                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { txt ->
                        hexInput = txt.take(6).uppercase()
                        if (hexInput.length == 6) {
                            runCatching {
                                val parsed = android.graphics.Color.parseColor("#$hexInput")
                                val out = FloatArray(3)
                                android.graphics.Color.colorToHSV(parsed, out)
                                hue = out[0]
                                sat = out[1]
                                bri = out[2]
                            }
                        }
                    },
                    label = { Text("Hex code (#RRGGBB)") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            Button(onClick = { onApply(pickedColor.toArgb().toLong() and 0xFFFFFFFFL) }, shape = CircleShape) {
                Text("Apply color")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

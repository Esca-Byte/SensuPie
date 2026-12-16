package com.sensupie.app.ui.tabs

import com.sensupie.app.data.withStarterProfile
import com.sensupie.app.data.withTheme

import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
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
import com.sensupie.app.ui.practice.PracticeActivity
import com.sensupie.app.ui.theme.PieIcons
import com.sensupie.app.ui.theme.SensuSectionHeader
import com.sensupie.app.ui.theme.SensuTonalIconBadge
import com.sensupie.app.ui.theme.segmentedCardShape

private data class AttentionNotice(
    val title: String,
    val subtitle: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val onAllow: () -> Unit,
)

/**
 * Sensu Home Screen with live pie preview, permission checks, quick tiles, stats, and starter profiles.
 */
@Composable
fun HomeTabScreen(
    settings: SensuSettings,
    runtime: RuntimeStatus,
    accessibilityOn: Boolean,
    onJumpToTab: (Int) -> Unit,
    onOpenSlicesSection: (String) -> Unit,
) {
    val context = LocalContext.current
    var permTick by remember { mutableIntStateOf(0) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        permTick++
    }

    val batteryUnrestricted = remember(runtime, permTick) { PieStateRepository.isIgnoringBatteryOptimizations(context) }
    val canWriteSys = remember(permTick) { PieStateRepository.canWriteSettings(context) }
    val hasNotifAccess = remember(permTick) { PieStateRepository.hasNotificationListenerAccess(context) }

    var expandAttention by remember { mutableStateOf(true) }
    var previewSelectedSlice by remember { mutableIntStateOf(0) }
    val previewHoverAnim = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(previewSelectedSlice) {
        previewHoverAnim.snapTo(0.25f)
        previewHoverAnim.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.68f))
    }

    val notices = remember(accessibilityOn, canWriteSys, batteryUnrestricted, hasNotifAccess, settings) {
        buildList {
            if (!accessibilityOn) {
                add(
                    AttentionNotice(
                        title = "Accessibility service",
                        subtitle = "Off · the pie can't open without it",
                        icon = Icons.Default.AccessibilityNew,
                        onAllow = {
                            PieStateRepository.markAwaitingAccessibilityReturn(true)
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        },
                    )
                )
            }
            val needsBrightness = listOf(settings.upperSlider, settings.middleSlider, settings.lowerSlider)
                .any { it == SliderKind.BRIGHTNESS }
            if (needsBrightness && !canWriteSys) {
                add(
                    AttentionNotice(
                        title = "Modify system settings",
                        subtitle = "Brightness needs it",
                        icon = Icons.Default.BrightnessMedium,
                        onAllow = {
                            context.startActivity(
                                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        },
                    )
                )
            }
            if (!batteryUnrestricted) {
                add(
                    AttentionNotice(
                        title = "Unrestricted battery",
                        subtitle = "Android may close Sensu to save battery",
                        icon = Icons.Default.BatterySaver,
                        onAllow = {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                        Uri.parse("package:${context.packageName}"),
                                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        },
                    )
                )
            }
            val usesNotif = settings.slices.any {
                (it.kind == PieItemKind.MODULE && it.moduleKind == SmartModuleKind.NOW_PLAYING) ||
                    (it.kind == PieItemKind.ACTION && it.actionId == PieActionId.CLEAR_NOTIFICATIONS)
            }
            if (usesNotif && !hasNotifAccess) {
                add(
                    AttentionNotice(
                        title = "Notification access",
                        subtitle = "Now playing and Clear notifications need it",
                        icon = Icons.Default.NotificationsActive,
                        onAllow = {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        },
                    )
                )
            }
        }
    }

    val previewOnRight = settings.rightEdgeEnabled
    val previewSide = if (previewOnRight) PieAnchorSide.RIGHT else PieAnchorSide.LEFT

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 0. Sensu Title Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Sensu",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Your controls, under your thumb",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 1. Master "Sensu is on" Toggle Card
        item {
            val active = accessibilityOn && !settings.isPaused
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = when {
                                !accessibilityOn -> "Sensu is off"
                                settings.isPaused -> "Sensu is paused"
                                else -> "Sensu is on"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = when {
                                !accessibilityOn -> "Its accessibility service is off"
                                settings.isPaused -> "The handles are hidden"
                                else -> settings.edgeSideMode.subtitle
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = active,
                        onCheckedChange = { wantOn ->
                            if (!accessibilityOn) {
                                PieStateRepository.markAwaitingAccessibilityReturn(true)
                                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            } else {
                                PieStateRepository.updateSettings { it.copy(isPaused = !wantOn) }
                            }
                        },
                    )
                }
            }
        }

        // 2. Expandable "X things need attention" Segmented Lavender Cards
        if (notices.isNotEmpty()) {
            item {
                val totalRows = if (expandAttention) notices.size + 1 else 1
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Surface(
                        onClick = { expandAttention = !expandAttention },
                        shape = segmentedCardShape(0, totalRows),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFF0DCF7),
                                modifier = Modifier.size(42.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Error, contentDescription = null, tint = Color(0xFF5D276E))
                                }
                            }
                            Text(
                                text = if (notices.size == 1) "1 thing needs attention" else "${notices.size} things need attention",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                if (expandAttention) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                            )
                        }
                    }

                    if (expandAttention) {
                        notices.forEachIndexed { idx, notice ->
                            Surface(
                                shape = segmentedCardShape(idx + 1, totalRows),
                                color = Color(0xFFF1DFF7),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFF7B578C),
                                        modifier = Modifier.size(42.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(notice.icon, contentDescription = null, tint = Color.White)
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(notice.title, fontWeight = FontWeight.SemiBold, color = Color(0xFF341842))
                                        Text(notice.subtitle, style = MaterialTheme.typography.bodySmall, color = Color(0xFF533364))
                                    }
                                    Button(
                                        onClick = notice.onAllow,
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF7B578C),
                                            contentColor = Color.White,
                                        ),
                                    ) {
                                        Text("Allow")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Hero Frosted Radial Pie Card + Full-Width Practice Pill Button
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(435.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF7E8998),
                                Color(0xFFB1BDCC),
                                Color(0xFFDCE6F2),
                            ),
                            center = Offset(if (previewOnRight) 920f else 90f, 450f),
                            radius = 840f,
                        )
                    ),
            ) {
                val systemDark = isSystemInDarkTheme()
                val densityVal = LocalDensity.current.density
                val localView = LocalView.current
                val sideNow = if (settings.rightEdgeEnabled) PieAnchorSide.RIGHT else PieAnchorSide.LEFT

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(362.dp)
                        .pointerInput(sideNow, settings.slices.size) {
                            awaitEachGesture {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val ch = event.changes.firstOrNull() ?: break
                                    if (!ch.pressed) break
                                    val ax = if (sideNow == PieAnchorSide.RIGHT) size.width.toFloat() else 0f
                                    val hit = PieCanvasEngine.hitTest(
                                        anchorX = ax,
                                        anchorY = size.height * 0.50f,
                                        touchX = ch.position.x,
                                        touchY = ch.position.y,
                                        side = sideNow,
                                        density = densityVal * 0.76f,
                                        settings = settings,
                                        subRingItems = null,
                                    )
                                    if (hit.zone == ActiveZone.MAIN_SLICE && hit.index >= 0 && hit.index != previewSelectedSlice) {
                                        previewSelectedSlice = hit.index
                                        PieActionExecutor.performHaptic(context, settings.effectiveHaptic(), view = localView)
                                        PieActionExecutor.playFeedbackSound(settings.soundPack, 1.0f + hit.index * 0.04f, context)
                                    }
                                    ch.consume()
                                }
                            }
                        },
                ) {
                    val ax = if (sideNow == PieAnchorSide.RIGHT) size.width else 0f
                    val hovers = FloatArray(settings.slices.size) { idx ->
                        if (idx == previewSelectedSlice) previewHoverAnim.value else 0f
                    }
                    PieCanvasEngine.drawPie(
                        canvas = drawContext.canvas.nativeCanvas,
                        context = context,
                        anchorX = ax,
                        anchorY = size.height * 0.50f,
                        side = sideNow,
                        density = densityVal * 0.76f,
                        settings = settings.copy(centerWidget = CenterWidgetKind.NOTHING),
                        systemDark = systemDark,
                        openProgress = 1f,
                        activeZone = ActiveZone.MAIN_SLICE,
                        selectedIndex = previewSelectedSlice.coerceIn(0, (settings.slices.size - 1).coerceAtLeast(0)),
                        holdProgress = 0f,
                        holdTriggered = false,
                        subRingItems = null,
                        sliderLevels = listOf(0.58f, 0.54f, 0.7f),
                        drawBackdropDim = false,
                        sliceHoverAmounts = hovers,
                    )
                }

                Button(
                    onClick = {
                        context.startActivity(Intent(context, PracticeActivity::class.java))
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                        .height(56.dp),
                ) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Practice", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // 3. 2×2 Summary Grid Cards (Slices, Rings, Sliders, Handle)
        item {
            val ringsInPie = settings.slices.count { it.kind == PieItemKind.RING || it.kind == PieItemKind.MODULE }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HomeGridTile(
                        title = "Slices",
                        subtitle = "${settings.slices.size} in the pie",
                        icon = Icons.Default.DonutLarge,
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 10.dp, bottomStart = 10.dp, bottomEnd = 6.dp),
                        modifier = Modifier.weight(1f),
                        onClick = { onJumpToTab(1) },
                    )
                    HomeGridTile(
                        title = "Rings",
                        subtitle = if (ringsInPie > 0) "$ringsInPie in the pie" else "${settings.customRings.size} saved",
                        icon = Icons.Default.PieChartOutline,
                        shape = RoundedCornerShape(topStart = 10.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 10.dp),
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenSlicesSection("rings") },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HomeGridTile(
                        title = "Sliders",
                        subtitle = settings.activeSliderSummary(),
                        icon = Icons.Default.LinearScale,
                        shape = RoundedCornerShape(topStart = 10.dp, topEnd = 6.dp, bottomStart = 24.dp, bottomEnd = 10.dp),
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenSlicesSection("sliders") },
                    )
                    HomeGridTile(
                        title = "Handle",
                        subtitle = settings.edgeSideMode.label,
                        icon = Icons.Default.Swipe,
                        shape = RoundedCornerShape(topStart = 6.dp, topEnd = 10.dp, bottomStart = 10.dp, bottomEnd = 24.dp),
                        modifier = Modifier.weight(1f),
                        onClick = { onJumpToTab(3) },
                    )
                }
            }
        }

        // 4. Local Private Swipe Stats Card
        item {
            val stats = runtime.swipeStats
            val topLabel = stats.topSliceLabel()
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    SensuTonalIconBadge(icon = Icons.Default.Insights)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (stats.todaySwipes == 1) "1 swipe today" else "${stats.todaySwipes} swipes today",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = when {
                                topLabel != null -> "Top slice: $topLabel · ${stats.totalSwipes} all-time · On-device only"
                                stats.totalSwipes > 0 -> "${stats.totalSwipes} all-time swipes · On-device only"
                                else -> "Swipe from the edge to see your daily stats · On-device only"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (stats.totalSwipes > 0) {
                        TextButton(onClick = {
                            PieStateRepository.resetSwipeStats()
                            Toast.makeText(context, "Stats cleared", Toast.LENGTH_SHORT).show()
                        }) {
                            Text("Clear")
                        }
                    }
                }
            }
        }

        // 5. 1-Tap Starter Profiles Carousel
        item {
            SensuSectionHeader(title = "Starter profiles", trailing = "1-tap setup")
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(StarterProfile.entries) { profile ->
                    Surface(
                        onClick = {
                            PieStateRepository.updateSettings { it.withStarterProfile(profile) }
                            Toast.makeText(context, "Applied ${profile.title} profile", Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.width(214.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                SensuTonalIconBadge(
                                    icon = PieIcons.resolve(profile.iconKey, outlined = false),
                                    size = 36.dp,
                                )
                                Text(
                                    profile.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                            }
                            Text(
                                profile.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeGridTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    shape: RoundedCornerShape,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.height(142.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            SensuTonalIconBadge(icon = icon, size = 44.dp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
        }
    }
}

/**
 * Sensu Slices Screen for customizing radial slices, outer rings, and sliders.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SlicesTabScreen(
    settings: SensuSettings,
    runtime: RuntimeStatus,
    initialSubSheet: String? = null,
    onConsumedInitialSheet: () -> Unit = {},
) {
    val context = LocalContext.current
    var activeSheet by remember { mutableStateOf<String?>(null) } // "outer", "sliders", "rings"
    var pickerTarget by remember { mutableStateOf<String?>(null) } // "main", "outer", or ringId
    var editingSlicePair by remember { mutableStateOf<Pair<String, PieSliceItem>?>(null) } // target ("main", "outer", or ringId) to slice
    var editingRingId by remember { mutableStateOf<String?>(null) }
    var highlightedSliceId by remember { mutableStateOf(settings.slices.firstOrNull()?.id) }

    LaunchedEffect(initialSubSheet) {
        if (initialSubSheet != null) {
            activeSheet = initialSubSheet
            onConsumedInitialSheet()
        }
    }

    val totalGroupRows = settings.slices.size + 1 // +1 for "+ Add slice" row

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        item {
            SensuSectionHeader(
                title = "In the pie, top to bottom",
                trailing = "${settings.slices.size} of 8 · Drag = to reorder",
            )
            Spacer(Modifier.height(6.dp))
        }

        // Segmented Slice Cards with Smooth Drag-to-Reorder!
        itemsIndexed(settings.slices, key = { _, it -> it.id }) { idx, slice ->
            val isHighlighted = slice.id == highlightedSliceId
            Surface(
                onClick = {
                    highlightedSliceId = slice.id
                    editingSlicePair = "main" to slice
                },
                shape = segmentedCardShape(idx, totalGroupRows),
                color = if (isHighlighted) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    SliceLeadingVisual(slice = slice, settings = settings, highlighted = isHighlighted, sizeDp = 44)

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = slice.displayLabel(settings.customRings),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        val holdSuffix = slice.holdItem?.let { " · Hold: ${it.displayLabel(settings.customRings)}" }.orEmpty()
                        Text(
                            text = slice.categorySubtitle(settings.customRings) + holdSuffix,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (slice.kind == PieItemKind.RING || slice.kind == PieItemKind.MODULE)
                                MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (slice.kind == PieItemKind.RING) {
                        IconButton(onClick = { editingRingId = slice.ringId }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit ring", modifier = Modifier.size(20.dp))
                        }
                    }

                    DragReorderHandle(
                        itemKey = slice.id,
                        currentIndex = idx,
                        totalCount = settings.slices.size,
                        canRemove = settings.slices.size > 1,
                        onSwap = { from, to ->
                            PieActionExecutor.performHaptic(context, HapticStrength.LIGHT)
                            PieStateRepository.updateSettings { cur ->
                                if (from !in cur.slices.indices || to !in cur.slices.indices) return@updateSettings cur
                                val m = cur.slices.toMutableList()
                                val moved = m.removeAt(from)
                                m.add(to, moved)
                                cur.copy(slices = m)
                            }
                        },
                        onRemove = {
                            PieStateRepository.updateSettings { cur ->
                                cur.copy(slices = cur.slices.filterNot { it.id == slice.id })
                            }
                        },
                    )
                }
            }
        }

        // Bottom "+ Add slice" card of segmented group
        item {
            Surface(
                onClick = { if (settings.slices.size < 8) pickerTarget = "main" },
                shape = segmentedCardShape(totalGroupRows - 1, totalGroupRows),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Add slice",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        // Around the pie section
        item {
            Spacer(Modifier.height(18.dp))
            SensuSectionHeader(title = "Around the pie")
            Spacer(Modifier.height(6.dp))
        }

        item {
            Surface(
                onClick = { activeSheet = "outer" },
                shape = segmentedCardShape(0, 3),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    SensuTonalIconBadge(icon = Icons.Default.DonutLarge, selected = settings.outerRingEnabled)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Outer ring", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (settings.outerRingEnabled) "${settings.activeOuterRingName()} · ${settings.outerRingItems.size} buttons"
                            else "Off · ${settings.outerRings.size} outer rings ready",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (settings.outerRingEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null)
                }
            }
        }

        item {
            Surface(
                onClick = { activeSheet = "sliders" },
                shape = segmentedCardShape(1, 3),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    SensuTonalIconBadge(icon = Icons.Default.LinearScale)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sliders", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            settings.activeSliderSummary(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null)
                }
            }
        }

        item {
            Surface(
                onClick = { activeSheet = "rings" },
                shape = segmentedCardShape(2, 3),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    SensuTonalIconBadge(icon = Icons.Default.PieChartOutline)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Rings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${settings.customRings.size} custom rings · Rings in rings supported",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null)
                }
            }
        }
    }

    // Outer Ring Studio Sheet (Create/Switch multiple Outer Rings + Live Preview + Edit/Reorder buttons!)
    if (activeSheet == "outer") {
        var creatingOuter by remember { mutableStateOf(false) }
        var newOuterName by remember { mutableStateOf("") }
        var newOuterIcon by remember { mutableStateOf("bolt") }

        ModalBottomSheet(onDismissRequest = { activeSheet = null }) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.9f)
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text("Outer ring", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Create custom outer rings that stand around your slices, a quick reach away.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Live Interactive Outer Ring Preview Card
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(Color(0xFF7D8998), Color(0xFFB5C1D0), Color(0xFFDCE6F2)),
                                    center = Offset(500f, 420f),
                                    radius = 560f,
                                )
                            ),
                    ) {
                        val outerDark = isSystemInDarkTheme()
                        val outerDensity = LocalDensity.current.density
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val sample = settings.copy(
                                outerRingEnabled = true,
                                centerWidget = CenterWidgetKind.NOTHING,
                            )
                            PieCanvasEngine.drawPie(
                                canvas = drawContext.canvas.nativeCanvas,
                                context = context,
                                anchorX = size.width * 0.5f,
                                anchorY = size.height,
                                side = PieAnchorSide.BOTTOM_CENTER,
                                density = outerDensity * 0.56f,
                                settings = sample,
                                systemDark = outerDark,
                                openProgress = 1f,
                                activeZone = if (sample.outerRingItems.isNotEmpty()) ActiveZone.OUTER_RING else ActiveZone.MAIN_SLICE,
                                selectedIndex = 0,
                                holdProgress = 0f,
                                holdTriggered = false,
                                subRingItems = null,
                                sliderLevels = listOf(0.58f, 0.52f),
                                drawBackdropDim = false,
                            )
                        }
                    }
                }

                // Enable Switch
                item {
                    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Show the outer ring", fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (settings.outerRingEnabled) "Active: ${settings.activeOuterRingName()}" else "Turn on to show around the pie",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            Switch(
                                checked = settings.outerRingEnabled,
                                onCheckedChange = { on -> PieStateRepository.updateSettings { it.copy(outerRingEnabled = on) } },
                            )
                        }
                    }
                }

                // Multi-Outer-Ring Selector + "+ New outer ring" Creator
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Your outer rings", fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = { creatingOuter = !creatingOuter }) {
                            Icon(if (creatingOuter) Icons.Default.Close else Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (creatingOuter) "Cancel" else "New outer ring")
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(settings.outerRings, key = { it.id }) { oring ->
                            val isSel = oring.id == settings.activeOuterRingId
                            FilterChip(
                                selected = isSel,
                                onClick = {
                                    PieStateRepository.updateSettings { cur ->
                                        cur.copy(
                                            outerRingEnabled = true,
                                            activeOuterRingId = oring.id,
                                            outerRingItems = oring.items,
                                        )
                                    }
                                },
                                label = { Text("${oring.name} (${oring.items.size})") },
                                leadingIcon = {
                                    Icon(PieIcons.resolve(oring.iconKey), contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                trailingIcon = if (settings.outerRings.size > 1 && oring.id != SensuSettings.DEFAULT_OUTER_RING_ID) {
                                    {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Delete outer ring",
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clickable {
                                                    PieStateRepository.updateSettings { cur ->
                                                        val remaining = cur.outerRings.filterNot { it.id == oring.id }
                                                        val nextActive = if (cur.activeOuterRingId == oring.id) remaining.first() else remaining.first { it.id == cur.activeOuterRingId }
                                                        cur.copy(
                                                            outerRings = remaining,
                                                            activeOuterRingId = nextActive.id,
                                                            outerRingItems = nextActive.items,
                                                        )
                                                    }
                                                },
                                        )
                                    }
                                } else null,
                            )
                        }
                    }
                }

                // Inline New Outer Ring Builder
                if (creatingOuter) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Create new outer ring", fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    value = newOuterName,
                                    onValueChange = { newOuterName = it },
                                    placeholder = { Text("e.g. Reading, Gaming, Camera…") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    val iconChoices = listOf("bolt", "donut_large", "star", "music_note", "favorite", "layers", "code", "apps")
                                    items(iconChoices) { ik ->
                                        FilterChip(
                                            selected = newOuterIcon == ik,
                                            onClick = { newOuterIcon = ik },
                                            label = { Text(ik.replace('_', ' ')) },
                                            leadingIcon = { Icon(PieIcons.resolve(ik), contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = {
                                            val created = CustomRing(
                                                name = newOuterName.trim().ifBlank { "Outer ring ${settings.outerRings.size + 1}" },
                                                iconKey = newOuterIcon,
                                                autoSeeded = true,
                                                items = emptyList(),
                                            )
                                            PieStateRepository.updateSettings { cur ->
                                                cur.copy(
                                                    outerRingEnabled = true,
                                                    outerRings = cur.outerRings + created,
                                                    activeOuterRingId = created.id,
                                                    outerRingItems = emptyList(),
                                                )
                                            }
                                            newOuterName = ""
                                            creatingOuter = false
                                            pickerTarget = "outer"
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("Create empty & pick")
                                    }
                                    Button(
                                        onClick = {
                                            val starter = listOf(
                                                PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.FLASHLIGHT),
                                                PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.SCREENSHOT),
                                                PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.BLUETOOTH_SETTINGS),
                                                PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.WIFI_PANEL),
                                            )
                                            val created = CustomRing(
                                                name = newOuterName.trim().ifBlank { "Outer ring ${settings.outerRings.size + 1}" },
                                                iconKey = newOuterIcon,
                                                autoSeeded = true,
                                                items = starter,
                                            )
                                            PieStateRepository.updateSettings { cur ->
                                                cur.copy(
                                                    outerRingEnabled = true,
                                                    outerRings = cur.outerRings + created,
                                                    activeOuterRingId = created.id,
                                                    outerRingItems = starter,
                                                )
                                            }
                                            newOuterName = ""
                                            creatingOuter = false
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("Create with 4 buttons")
                                    }
                                }
                            }
                        }
                    }
                }

                // Active Outer Ring Buttons Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("${settings.activeOuterRingName()} buttons (${settings.outerRingItems.size} of 10)", fontWeight = FontWeight.SemiBold)
                            Text("Tap a button to edit Tap/Hold · Drag = to reorder", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        FilledTonalButton(
                            enabled = settings.outerRingItems.size < 10,
                            onClick = { pickerTarget = "outer" },
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add")
                        }
                    }
                }

                if (settings.outerRingItems.isEmpty()) {
                    item {
                        Surface(
                            onClick = { pickerTarget = "outer" },
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Default.AddCircleOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("No buttons in this outer ring yet", fontWeight = FontWeight.SemiBold)
                                Text("Tap to add actions, apps, or shortcuts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                } else {
                    itemsIndexed(settings.outerRingItems, key = { _, it -> it.id }) { idx, item ->
                        Surface(
                            onClick = { editingSlicePair = "outer" to item },
                            shape = segmentedCardShape(idx, settings.outerRingItems.size),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                SliceLeadingVisual(slice = item, settings = settings, highlighted = false, sizeDp = 38)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.displayLabel(settings.customRings), fontWeight = FontWeight.SemiBold)
                                    val holdTxt = item.holdItem?.let { " · Hold: ${it.displayLabel(settings.customRings)}" }.orEmpty()
                                    Text(
                                        item.categorySubtitle(settings.customRings) + holdTxt,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                DragReorderHandle(
                                    itemKey = item.id,
                                    currentIndex = idx,
                                    totalCount = settings.outerRingItems.size,
                                    canRemove = true,
                                    onSwap = { from, to ->
                                        PieActionExecutor.performHaptic(context, HapticStrength.LIGHT)
                                        PieStateRepository.updateSettings { cur ->
                                            if (from !in cur.outerRingItems.indices || to !in cur.outerRingItems.indices) return@updateSettings cur
                                            val m = cur.outerRingItems.toMutableList()
                                            val moved = m.removeAt(from)
                                            m.add(to, moved)
                                            cur.withUpdatedOuterItems(m)
                                        }
                                    },
                                    onRemove = {
                                        PieStateRepository.updateSettings { cur ->
                                            cur.withUpdatedOuterItems(cur.outerRingItems.filterNot { it.id == item.id })
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Sliders Sheet
    if (activeSheet == "sliders") {
        ModalBottomSheet(onDismissRequest = { activeSheet = null }) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Text("Sliders", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Bands around the outside of the pie (Brightness, Volume, Ring, Alarm, Torch & Seek)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                item {
                    BandChoiceBlock("Upper band", settings.upperSlider) { k ->
                        PieStateRepository.updateSettings { it.copy(upperSlider = k) }
                    }
                }
                item {
                    BandChoiceBlock("Middle band", settings.middleSlider) { k ->
                        PieStateRepository.updateSettings { it.copy(middleSlider = k) }
                    }
                }
                item {
                    BandChoiceBlock("Lower band", settings.lowerSlider) { k ->
                        PieStateRepository.updateSettings { it.copy(lowerSlider = k) }
                    }
                }
                item {
                    Text("Behavior", fontWeight = FontWeight.SemiBold)
                    SliderBehavior.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { PieStateRepository.updateSettings { it.copy(sliderBehavior = mode) } }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = settings.sliderBehavior == mode,
                                onClick = { PieStateRepository.updateSettings { it.copy(sliderBehavior = mode) } },
                            )
                            Column {
                                Text(mode.label, fontWeight = FontWeight.Medium)
                                Text(mode.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    // Rings Manager Sheet (List of all custom rings + instant New Ring creator)
    if (activeSheet == "rings" && editingRingId == null) {
        var newRingName by remember { mutableStateOf("") }
        ModalBottomSheet(onDismissRequest = { activeSheet = null }) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.86f)
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Text("Rings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Groups inside groups, each as full as you like. Create a ring, fill it with buttons, and place it in the pie or promote it to an outer ring.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newRingName,
                            onValueChange = { newRingName = it },
                            placeholder = { Text("New ring name…") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                val created = CustomRing(
                                    name = newRingName.trim().ifBlank { "Ring ${settings.customRings.size + 1}" },
                                    iconKey = "donut_large",
                                    autoSeeded = true,
                                )
                                PieStateRepository.updateSettings { it.copy(customRings = it.customRings + created) }
                                newRingName = ""
                                editingRingId = created.id
                            },
                            shape = CircleShape,
                        ) { Text("Create") }
                    }
                }

                items(settings.customRings, key = { it.id }) { ring ->
                    val inPie = settings.slices.any { it.kind == PieItemKind.RING && it.ringId == ring.id }
                    Surface(
                        onClick = { editingRingId = ring.id },
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                                    SensuTonalIconBadge(icon = PieIcons.resolve(ring.iconKey), size = 40.dp)
                                    Column {
                                        Text(ring.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("${ring.items.size} buttons · Tap to edit & reorder", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (!inPie && settings.slices.size < 8) {
                                        TextButton(
                                            onClick = {
                                                PieStateRepository.updateSettings { cur ->
                                                    cur.copy(
                                                        slices = cur.slices + PieSliceItem(
                                                            kind = PieItemKind.RING,
                                                            ringId = ring.id,
                                                            customLabel = ring.name,
                                                            customIconKey = ring.iconKey,
                                                        )
                                                    )
                                                }
                                            }
                                        ) { Text("Add to pie") }
                                    }
                                    if (ring.id != SensuSettings.DEFAULT_APPS_RING_ID) {
                                        IconButton(
                                            onClick = {
                                                PieStateRepository.updateSettings { cur ->
                                                    cur.copy(
                                                        customRings = cur.customRings.filterNot { it.id == ring.id },
                                                        slices = cur.slices.filterNot { it.kind == PieItemKind.RING && it.ringId == ring.id },
                                                    )
                                                }
                                            }
                                        ) { Icon(Icons.Default.DeleteOutline, contentDescription = "Delete") }
                                    }
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(ring.items, key = { it.id }) { sub ->
                                    AssistChip(
                                        onClick = { editingRingId = ring.id },
                                        label = { Text(sub.displayLabel(settings.customRings)) },
                                        leadingIcon = { Icon(PieIcons.resolve(sub.effectiveIconKey(settings.customRings)), contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    )
                                }
                                item {
                                    AssistChip(
                                        onClick = { pickerTarget = ring.id },
                                        label = { Text("+ Add button") },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Dedicated Single Ring Editor Sheet (opens on pencil tap OR right after creating a ring!)
    val currentEditingRing = settings.customRings.firstOrNull { it.id == editingRingId }
    if (currentEditingRing != null) {
        var ringNameDraft by remember(currentEditingRing.id) { mutableStateOf(currentEditingRing.name) }
        val inPie = settings.slices.any { it.kind == PieItemKind.RING && it.ringId == currentEditingRing.id }

        ModalBottomSheet(onDismissRequest = { editingRingId = null }) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.88f)
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Edit ring", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Button(
                            onClick = {
                                val finalName = ringNameDraft.trim().ifBlank { currentEditingRing.name }
                                PieStateRepository.updateSettings { cur ->
                                    cur.copy(
                                        customRings = cur.customRings.map { r ->
                                            if (r.id == currentEditingRing.id) r.copy(name = finalName) else r
                                        },
                                        slices = cur.slices.map { s ->
                                            if (s.kind == PieItemKind.RING && s.ringId == currentEditingRing.id) s.copy(customLabel = finalName) else s
                                        },
                                    )
                                }
                                editingRingId = null
                            },
                            shape = CircleShape,
                        ) { Text("Done") }
                    }
                }

                item {
                    OutlinedTextField(
                        value = ringNameDraft,
                        onValueChange = { txt ->
                            ringNameDraft = txt
                            val clean = txt.trim()
                            if (clean.isNotBlank()) {
                                PieStateRepository.updateSettings { cur ->
                                    cur.copy(
                                        customRings = cur.customRings.map { r ->
                                            if (r.id == currentEditingRing.id) r.copy(name = clean) else r
                                        },
                                        slices = cur.slices.map { s ->
                                            if (s.kind == PieItemKind.RING && s.ringId == currentEditingRing.id) s.copy(customLabel = clean) else s
                                        },
                                    )
                                }
                            }
                        },
                        label = { Text("Ring name") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                item {
                    Text("Ring icon", fontWeight = FontWeight.SemiBold)
                    val ringIcons = listOf("apps", "donut_large", "bolt", "star", "music_note", "favorite", "layers", "code", "search", "link")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ringIcons) { ik ->
                            FilterChip(
                                selected = currentEditingRing.iconKey == ik,
                                onClick = {
                                    PieStateRepository.updateSettings { cur ->
                                        cur.copy(
                                            customRings = cur.customRings.map { r ->
                                                if (r.id == currentEditingRing.id) r.copy(iconKey = ik) else r
                                            },
                                            slices = cur.slices.map { s ->
                                                if (s.kind == PieItemKind.RING && s.ringId == currentEditingRing.id) s.copy(customIconKey = ik) else s
                                            },
                                        )
                                    }
                                },
                                label = { Text(ik.replace('_', ' ')) },
                                leadingIcon = { Icon(PieIcons.resolve(ik), contentDescription = null, modifier = Modifier.size(16.dp)) },
                            )
                        }
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (!inPie && settings.slices.size < 8) {
                            FilledTonalButton(
                                onClick = {
                                    PieStateRepository.updateSettings { cur ->
                                        cur.copy(
                                            slices = cur.slices + PieSliceItem(
                                                kind = PieItemKind.RING,
                                                ringId = currentEditingRing.id,
                                                customLabel = currentEditingRing.name,
                                                customIconKey = currentEditingRing.iconKey,
                                            )
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add slice to pie")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val promoted = CustomRing(
                                    name = currentEditingRing.name,
                                    iconKey = currentEditingRing.iconKey,
                                    autoSeeded = true,
                                    items = currentEditingRing.items.take(10),
                                )
                                PieStateRepository.updateSettings { cur ->
                                    cur.copy(
                                        outerRingEnabled = true,
                                        outerRings = cur.outerRings + promoted,
                                        activeOuterRingId = promoted.id,
                                        outerRingItems = promoted.items,
                                    )
                                }
                                editingRingId = null
                                activeSheet = "outer"
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Default.DonutLarge, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Use as Outer ring")
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Buttons (${currentEditingRing.items.size})", fontWeight = FontWeight.SemiBold)
                        Button(onClick = { pickerTarget = currentEditingRing.id }, shape = CircleShape) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add button")
                        }
                    }
                }

                if (currentEditingRing.items.isEmpty()) {
                    item {
                        Surface(
                            onClick = { pickerTarget = currentEditingRing.id },
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Default.AddCircleOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Empty ring · Tap to add your first button", fontWeight = FontWeight.SemiBold)
                                Text("Actions, apps, smart modules, or even another ring inside this ring", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                } else {
                    itemsIndexed(currentEditingRing.items, key = { _, it -> it.id }) { idx, sub ->
                        Surface(
                            onClick = { editingSlicePair = currentEditingRing.id to sub },
                            shape = segmentedCardShape(idx, currentEditingRing.items.size),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                SliceLeadingVisual(slice = sub, settings = settings, highlighted = false, sizeDp = 38)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sub.displayLabel(settings.customRings), fontWeight = FontWeight.SemiBold)
                                    Text(sub.categorySubtitle(settings.customRings), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                DragReorderHandle(
                                    itemKey = sub.id,
                                    currentIndex = idx,
                                    totalCount = currentEditingRing.items.size,
                                    canRemove = true,
                                    onSwap = { from, to ->
                                        PieActionExecutor.performHaptic(context, HapticStrength.LIGHT)
                                        PieStateRepository.updateSettings { cur ->
                                            cur.copy(
                                                customRings = cur.customRings.map { r ->
                                                    if (r.id != currentEditingRing.id || from !in r.items.indices || to !in r.items.indices) r
                                                    else {
                                                        val m = r.items.toMutableList()
                                                        val moved = m.removeAt(from)
                                                        m.add(to, moved)
                                                        r.copy(autoSeeded = true, items = m)
                                                    }
                                                }
                                            )
                                        }
                                    },
                                    onRemove = {
                                        PieStateRepository.updateSettings { cur ->
                                            cur.copy(
                                                customRings = cur.customRings.map { r ->
                                                    if (r.id == currentEditingRing.id) r.copy(autoSeeded = true, items = r.items.filterNot { it.id == sub.id }) else r
                                                }
                                            )
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (pickerTarget != null) {
        val target = pickerTarget!!
        SliceItemPickerSheet(
            installedApps = runtime.installedApps,
            customRings = settings.customRings.filterNot { it.id == target },
            onDismiss = { pickerTarget = null },
            onPicked = { newItem ->
                PieStateRepository.updateSettings { cur ->
                    when (target) {
                        "main" -> cur.copy(slices = (cur.slices + newItem).take(8))
                        "outer" -> cur.withUpdatedOuterItems((cur.outerRingItems + newItem).take(10), enableRing = true)
                        else -> cur.copy(
                            customRings = cur.customRings.map { r ->
                                if (r.id == target) r.copy(autoSeeded = true, items = r.items + newItem) else r
                            }
                        )
                    }
                }
                pickerTarget = null
            },
        )
    }

    if (editingSlicePair != null) {
        val (ownerTarget, targetSlice) = editingSlicePair!!
        EditSliceBottomSheet(
            slice = targetSlice,
            installedApps = runtime.installedApps,
            customRings = settings.customRings,
            holdDelayMs = settings.holdDelayMs,
            onDismiss = { editingSlicePair = null },
            onSave = { updated ->
                PieStateRepository.updateSettings { cur ->
                    when (ownerTarget) {
                        "main" -> cur.copy(slices = cur.slices.map { if (it.id == updated.id) updated else it })
                        "outer" -> cur.withUpdatedOuterItems(cur.outerRingItems.map { if (it.id == updated.id) updated else it })
                        else -> cur.copy(
                            customRings = cur.customRings.map { r ->
                                if (r.id == ownerTarget) r.copy(items = r.items.map { if (it.id == updated.id) updated else it }) else r
                            }
                        )
                    }
                }
                editingSlicePair = null
            },
        )
    }
}

@Composable
private fun SliceLeadingVisual(
    slice: PieSliceItem,
    settings: SensuSettings,
    highlighted: Boolean,
    sizeDp: Int,
) {
    val appBmp = if (slice.kind == PieItemKind.APP && slice.customIconKey.isBlank()) {
        PieStateRepository.getAppIconBitmap(slice.packageName)
    } else null
    if (appBmp != null) {
        Image(
            bitmap = appBmp.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier
                .size((sizeDp - 2).dp)
                .clip(CircleShape),
        )
    } else {
        SensuTonalIconBadge(
            icon = PieIcons.resolve(slice.effectiveIconKey(settings.customRings), settings.outlinedIcons),
            selected = highlighted,
            size = sizeDp.dp,
        )
    }
}

/**
 * Smooth vertical drag-to-reorder handle `=` with haptic ticks + tap fallback menu!
 */
@Composable
private fun DragReorderHandle(
    itemKey: String,
    currentIndex: Int,
    totalCount: Int,
    canRemove: Boolean,
    onSwap: (fromIndex: Int, toIndex: Int) -> Unit,
    onRemove: () -> Unit,
) {
    val latestIndex by rememberUpdatedState(currentIndex)
    val latestCount by rememberUpdatedState(totalCount)
    val latestSwap by rememberUpdatedState(onSwap)
    val stepPx = with(LocalDensity.current) { 56.dp.toPx() }
    var showMenu by remember { mutableStateOf(false) }

    Box {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .clickable { showMenu = true }
                .pointerInput(itemKey) {
                    var accumY = 0f
                    detectVerticalDragGestures(
                        onDragStart = { accumY = 0f },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            accumY += dragAmount
                            while (accumY >= stepPx && latestIndex < latestCount - 1) {
                                accumY -= stepPx
                                latestSwap(latestIndex, latestIndex + 1)
                            }
                            while (accumY <= -stepPx && latestIndex > 0) {
                                accumY += stepPx
                                latestSwap(latestIndex, latestIndex - 1)
                            }
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Default.DragHandle,
                contentDescription = "Drag to reorder",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            DropdownMenuItem(
                text = { Text("Move up") },
                enabled = currentIndex > 0,
                onClick = {
                    showMenu = false
                    onSwap(currentIndex, currentIndex - 1)
                },
            )
            DropdownMenuItem(
                text = { Text("Move down") },
                enabled = currentIndex < totalCount - 1,
                onClick = {
                    showMenu = false
                    onSwap(currentIndex, currentIndex + 1)
                },
            )
            if (canRemove) {
                DropdownMenuItem(
                    text = { Text("Remove") },
                    onClick = {
                        showMenu = false
                        onRemove()
                    },
                )
            }
        }
    }
}

@Composable
private fun BandChoiceBlock(
    title: String,
    current: SliderKind,
    onSelect: (SliderKind) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("$title · ${current.label}", fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SliderKind.entries) { kind ->
                FilterChip(
                    selected = current == kind,
                    onClick = { onSelect(kind) },
                    label = { Text(kind.label) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SliceItemPickerSheet(
    installedApps: List<InstalledAppInfo>,
    customRings: List<CustomRing>,
    onDismiss: () -> Unit,
    onPicked: (PieSliceItem) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var tab by remember { mutableIntStateOf(0) } // 0=Actions, 1=Apps, 2=Modules, 3=Rings, 4=Shortcuts
    var urlText by remember { mutableStateOf("https://") }

    val shortcutPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK && res.data != null) {
            @Suppress("DEPRECATION")
            val launchIntent = res.data?.getParcelableExtra<Intent>(Intent.EXTRA_SHORTCUT_INTENT)
            val name = res.data?.getStringExtra(Intent.EXTRA_SHORTCUT_NAME).orEmpty().ifBlank { "Shortcut" }
            if (launchIntent != null) {
                onPicked(
                    PieSliceItem(
                        kind = PieItemKind.APP_SHORTCUT,
                        customLabel = name,
                        shortcutIntentUri = launchIntent.toUri(Intent.URI_INTENT_SCHEME),
                    )
                )
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Add a slice", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search actions, apps and rings") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                shape = CircleShape,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            PrimaryScrollableTabRow(selectedTabIndex = tab, edgePadding = 0.dp) {
                listOf("Actions", "Apps", "Modules", "Rings", "Shortcuts").forEachIndexed { idx, t ->
                    Tab(selected = tab == idx, onClick = { tab = idx }, text = { Text(t) })
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                when (tab) {
                    0 -> {
                        val filtered = PieActionId.entries.filter {
                            query.isBlank() || it.title.contains(query, true) || it.subtitle.contains(query, true)
                        }
                        items(filtered) { act ->
                            ListItem(
                                headlineContent = { Text(act.title, fontWeight = FontWeight.Medium) },
                                supportingContent = { Text("${act.category.label} · ${act.subtitle}") },
                                leadingContent = { SensuTonalIconBadge(PieIcons.resolve(act.iconKey), size = 38.dp) },
                                modifier = Modifier.clickable {
                                    onPicked(PieSliceItem(kind = PieItemKind.ACTION, actionId = act))
                                },
                            )
                        }
                    }
                    1 -> {
                        val apps = installedApps.filter { query.isBlank() || it.label.contains(query, true) }
                        items(apps) { app ->
                            val bmp = remember(app.packageName) { PieStateRepository.getAppIconBitmap(app.packageName) }
                            ListItem(
                                headlineContent = { Text(app.label, fontWeight = FontWeight.Medium) },
                                supportingContent = { Text(app.packageName) },
                                leadingContent = {
                                    if (bmp != null) {
                                        Image(bmp.asImageBitmap(), contentDescription = null, modifier = Modifier.size(38.dp))
                                    } else {
                                        SensuTonalIconBadge(Icons.Default.Apps, size = 38.dp)
                                    }
                                },
                                modifier = Modifier.clickable {
                                    onPicked(
                                        PieSliceItem(
                                            kind = PieItemKind.APP,
                                            packageName = app.packageName,
                                            customLabel = app.label,
                                        )
                                    )
                                },
                            )
                        }
                    }
                    2 -> {
                        items(SmartModuleKind.entries) { mod ->
                            ListItem(
                                headlineContent = { Text(mod.title, fontWeight = FontWeight.SemiBold) },
                                supportingContent = { Text(mod.subtitle) },
                                leadingContent = { SensuTonalIconBadge(PieIcons.resolve(mod.iconKey), size = 38.dp) },
                                modifier = Modifier.clickable {
                                    onPicked(PieSliceItem(kind = PieItemKind.MODULE, moduleKind = mod))
                                },
                            )
                        }
                    }
                    3 -> {
                        items(customRings) { ring ->
                            ListItem(
                                headlineContent = { Text(ring.name, fontWeight = FontWeight.SemiBold) },
                                supportingContent = { Text("Ring · ${ring.items.size} buttons") },
                                leadingContent = { SensuTonalIconBadge(PieIcons.resolve(ring.iconKey), size = 38.dp) },
                                modifier = Modifier.clickable {
                                    onPicked(
                                        PieSliceItem(
                                            kind = PieItemKind.RING,
                                            ringId = ring.id,
                                            customLabel = ring.name,
                                            customIconKey = ring.iconKey,
                                        )
                                    )
                                },
                            )
                        }
                    }
                    4 -> {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(8.dp)) {
                                FilledTonalButton(
                                    onClick = {
                                        val pickIntent = Intent(Intent.ACTION_PICK_ACTIVITY).apply {
                                            putExtra(Intent.EXTRA_INTENT, Intent(Intent.ACTION_CREATE_SHORTCUT))
                                        }
                                        runCatching { shortcutPicker.launch(pickIntent) }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Pick an App Shortcut from installed apps")
                                }
                                HorizontalDivider()
                                OutlinedTextField(
                                    value = urlText,
                                    onValueChange = { urlText = it },
                                    label = { Text("Or open a Website URL") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Button(
                                    onClick = { onPicked(PieSliceItem(kind = PieItemKind.URL_SHORTCUT, url = urlText)) },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("Add URL slice")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditSliceBottomSheet(
    slice: PieSliceItem,
    installedApps: List<InstalledAppInfo>,
    customRings: List<CustomRing>,
    holdDelayMs: Int,
    onDismiss: () -> Unit,
    onSave: (PieSliceItem) -> Unit,
) {
    var working by remember(slice) { mutableStateOf(slice) }
    var pickingHold by remember { mutableStateOf(false) }
    var pickingReplace by remember { mutableStateOf(false) }
    var iconSearch by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Edit ${working.displayLabel(customRings)}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Button(onClick = { onSave(working) }, shape = CircleShape) { Text("Done") }
            }

            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tap", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(working.displayLabel(customRings), fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(onClick = { pickingReplace = true }, shape = CircleShape) { Text("Replace") }
                }
            }

            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Hold ($holdDelayMs ms)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(
                            working.holdItem?.displayLabel(customRings) ?: "Rest your finger on the slice for a second action",
                            fontWeight = FontWeight.Medium,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Row {
                        if (working.holdItem != null) {
                            IconButton(onClick = { working = working.copy(holdItem = null) }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear hold")
                            }
                        }
                        OutlinedButton(onClick = { pickingHold = true }, shape = CircleShape) { Text("Choose") }
                    }
                }
            }

            Text("Choose an icon", fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = iconSearch,
                onValueChange = { iconSearch = it },
                placeholder = { Text("Search icons…") },
                shape = CircleShape,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            val filteredIcons = PieIcons.catalog.filter {
                iconSearch.isBlank() || it.label.contains(iconSearch, true) || it.category.contains(iconSearch, true)
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filteredIcons) { entry ->
                    val selected = working.effectiveIconKey(customRings) == entry.key
                    FilterChip(
                        selected = selected,
                        onClick = { working = working.copy(customIconKey = entry.key) },
                        label = { Text(entry.label) },
                        leadingIcon = { Icon(entry.filled, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }

    if (pickingHold) {
        SliceItemPickerSheet(
            installedApps = installedApps,
            customRings = customRings,
            onDismiss = { pickingHold = false },
            onPicked = { picked ->
                working = working.copy(holdItem = picked)
                pickingHold = false
            },
        )
    }
    if (pickingReplace) {
        SliceItemPickerSheet(
            installedApps = installedApps,
            customRings = customRings,
            onDismiss = { pickingReplace = false },
            onPicked = { picked ->
                working = picked.copy(id = working.id, holdItem = working.holdItem)
                pickingReplace = false
            },
        )
    }
}

@Composable
fun ThemeMiniPiePreview(preset: PieThemePreset) {
    val context = LocalContext.current
    val densityVal = LocalDensity.current.density
    val baseSettings by PieStateRepository.settings.collectAsState()
    val sample = remember(preset, baseSettings.appPalette, baseSettings.customAccentArgb, baseSettings.colorStyle) {
        baseSettings.withTheme(preset).copy(
            centerWidget = CenterWidgetKind.NOTHING,
            outerRingEnabled = false,
        )
    }
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFC5D0DE)),
    ) {
        PieCanvasEngine.drawPie(
            canvas = drawContext.canvas.nativeCanvas,
            context = context,
            anchorX = size.width,
            anchorY = size.height * 0.55f,
            side = PieAnchorSide.RIGHT,
            density = densityVal * 0.52f,
            settings = sample,
            systemDark = false,
            openProgress = 1f,
            activeZone = ActiveZone.MAIN_SLICE,
            selectedIndex = 2,
            holdProgress = 0f,
            holdTriggered = false,
            subRingItems = null,
            sliderLevels = listOf(0.6f, 0.5f),
            drawBackdropDim = false,
        )
    }
}

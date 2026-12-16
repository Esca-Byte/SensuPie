package com.sensupie.app.ui.tabs

import android.Manifest
import android.app.StatusBarManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sensupie.app.BuildConfig
import com.sensupie.app.R
import com.sensupie.app.controls.PieActionExecutor
import com.sensupie.app.data.*
import com.sensupie.app.tile.PieTileService
import com.sensupie.app.ui.theme.SegmentedChoicePills
import com.sensupie.app.ui.theme.SensuSectionHeader
import com.sensupie.app.ui.theme.SensuThickSlider
import com.sensupie.app.ui.theme.SensuTonalIconBadge
import com.sensupie.app.ui.theme.segmentedCardShape
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Sensu Settings Screen for reliability, app exclusions, theme, feel, backup/restore, and about/permissions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsTabScreen(
    settings: SensuSettings,
    runtime: RuntimeStatus,
) {
    val context = LocalContext.current
    var expandWhereWorks by remember { mutableStateOf(false) }
    var showAppPauseSheet by remember { mutableStateOf(false) }
    var showReliabilitySheet by remember { mutableStateOf(false) }
    var showAboutPermissionsSheet by remember { mutableStateOf(false) }
    var showAdbDialog by remember { mutableStateOf(false) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    var showPasteConfigDialog by remember { mutableStateOf(false) }
    var pasteConfigInput by remember { mutableStateOf("") }
    var permRefreshTick by remember { mutableIntStateOf(0) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(PieStateRepository.exportSettingsJson().toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "Backup exported", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "Export failed: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Could not read file")
                PieStateRepository.importSettingsJson(raw).getOrThrow()
                Toast.makeText(context, "Backup restored", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "Invalid backup file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        permRefreshTick++
    }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { permRefreshTick++ }

    val whereSummary = remember(settings) {
        val parts = buildList {
            if (settings.pauseInGames) add("games")
            if (settings.pauseInFullscreenVideo) add("video")
            if (settings.pauseInLandscape) add("landscape")
            if (!settings.worksOnLockScreen) add("lock screen")
            if (settings.pausedPackages.isNotEmpty()) add("${settings.pausedPackages.size} apps")
        }
        if (parts.isEmpty()) "Works everywhere" else "Pauses for ${parts.joinToString(", ")}"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(
                "Where it works, theme and feel",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // 1. Reliability Card
        item {
            Surface(
                onClick = { showReliabilitySheet = true },
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    SensuTonalIconBadge(icon = Icons.Default.HealthAndSafety)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Reliability", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Uptime, battery and recovery",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null)
                }
            }
        }

        // 2. Where Sensu works Expandable Card
        item {
            Surface(
                onClick = { expandWhereWorks = !expandWhereWorks },
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        SensuTonalIconBadge(icon = Icons.Default.PauseCircle)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Where Sensu works", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(whereSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(
                            if (expandWhereWorks) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                        )
                    }

                    AnimatedVisibility(visible = expandWhereWorks) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                            ToggleLine("Pause in games", "Edge swipes go straight to the game", settings.pauseInGames) { on ->
                                PieStateRepository.updateSettings { it.copy(pauseInGames = on) }
                            }
                            ToggleLine("Pause in full-screen video", "Steps aside during landscape playback", settings.pauseInFullscreenVideo) { on ->
                                PieStateRepository.updateSettings { it.copy(pauseInFullscreenVideo = on) }
                            }
                            ToggleLine("Pause in landscape", "Pauses whenever the phone is rotated", settings.pauseInLandscape) { on ->
                                PieStateRepository.updateSettings { it.copy(pauseInLandscape = on) }
                            }
                            ToggleLine("Works on the lock screen", "Swipe in without unlocking", settings.worksOnLockScreen) { on ->
                                PieStateRepository.updateSettings { it.copy(worksOnLockScreen = on) }
                            }
                            HorizontalDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showAppPauseSheet = true }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text("Pause in specific apps", fontWeight = FontWeight.Medium)
                                    Text(
                                        if (settings.pausedPackages.isEmpty()) "Works in every app" else "${settings.pausedPackages.size} apps chosen",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(onClick = { showAppPauseSheet = true }) { Text("Choose") }
                            }
                        }
                    }
                }
            }
        }

        // 3. Sensu Quick Settings Tile Card + Caption
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        Icon(Icons.Default.ToggleOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sensu tile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (settings.isPaused) "Paused · tap to resume" else "Pause Sensu from Quick Settings",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Button(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val sbm = context.getSystemService(StatusBarManager::class.java)
                                    sbm?.requestAddTileService(
                                        ComponentName(context, PieTileService::class.java),
                                        "Sensu",
                                        Icon.createWithResource(context, R.drawable.ic_pie_tile),
                                        context.mainExecutor,
                                    ) {
                                        Toast.makeText(context, "Sensu tile ready in Quick Settings", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    PieStateRepository.updateSettings { it.copy(isPaused = !it.isPaused) }
                                }
                            },
                            shape = CircleShape,
                        ) {
                            Text("Add tile")
                        }
                    }
                }
                Text(
                    text = "While paused, handles disappear and nothing opens the pie. Swipes from the edge go to the app instead.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        }

        // 4. App theme Section
        item {
            SensuSectionHeader(title = "App theme")
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Surface(shape = segmentedCardShape(0, 3), color = MaterialTheme.colorScheme.surface) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        val modes = ThemeModePref.entries
                        SegmentedChoicePills(
                            options = modes.map { it.label },
                            selectedIndex = modes.indexOf(settings.appThemeMode),
                            onSelect = { idx -> PieStateRepository.updateSettings { it.copy(appThemeMode = modes[idx]) } },
                        )
                    }
                }

                Surface(shape = segmentedCardShape(1, 3), color = MaterialTheme.colorScheme.surface) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Icon(Icons.Default.Wallpaper, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Dynamic theme", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("Take colors from device wallpaper", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.dynamicWallpaperColors,
                            onCheckedChange = { on -> PieStateRepository.updateSettings { it.copy(dynamicWallpaperColors = on) } },
                        )
                    }
                }

                Surface(shape = segmentedCardShape(2, 3), color = MaterialTheme.colorScheme.surface) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("App theme", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(settings.appPalette.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(AppPalettePreset.entries) { preset ->
                                val selected = !settings.dynamicWallpaperColors && settings.appPalette == preset
                                Box(
                                    modifier = Modifier
                                        .size(66.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                        .clickable {
                                            PieStateRepository.updateSettings {
                                                it.copy(
                                                    dynamicWallpaperColors = false,
                                                    appPalette = preset,
                                                    customAccentArgb = preset.primaryArgb,
                                                )
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(Color(preset.gradTopArgb), Color(preset.gradBottomArgb))
                                                )
                                            )
                                            .border(1.dp, Color.Black.copy(alpha = 0.08f), CircleShape),
                                    )
                                    if (selected) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(4.dp)
                                                .size(20.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(13.dp),
                                                )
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

        // 5. Feel Section
        item {
            SensuSectionHeader(title = "Feel")
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Surface(shape = segmentedCardShape(0, 4), color = MaterialTheme.colorScheme.surface) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Icon(Icons.Default.Vibration, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Haptic feedback", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("A light tick as you cross each slice", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.hapticsEnabled,
                            onCheckedChange = { on -> PieStateRepository.updateSettings { it.copy(hapticsEnabled = on) } },
                        )
                    }
                }

                Surface(shape = segmentedCardShape(1, 4), color = MaterialTheme.colorScheme.surface) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Strength", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        val levels = listOf(HapticStrength.LIGHT, HapticStrength.MEDIUM, HapticStrength.STRONG)
                        SegmentedChoicePills(
                            options = levels.map { it.label },
                            selectedIndex = levels.indexOf(settings.hapticStrength).coerceAtLeast(0),
                            onSelect = { idx ->
                                val chosen = levels[idx]
                                PieStateRepository.updateSettings { it.copy(hapticsEnabled = true, hapticStrength = chosen) }
                                PieActionExecutor.performHaptic(context, chosen)
                            },
                        )
                    }
                }

                Surface(shape = segmentedCardShape(2, 4), color = MaterialTheme.colorScheme.surface) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Icon(Icons.Default.Gesture, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Flick to select", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("Picks by direction, so overshooting still lands", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.flickToSelect,
                            onCheckedChange = { on -> PieStateRepository.updateSettings { it.copy(flickToSelect = on) } },
                        )
                    }
                }

                Surface(shape = segmentedCardShape(3, 4), color = MaterialTheme.colorScheme.surface) {
                    Box(modifier = Modifier.padding(18.dp)) {
                        SensuThickSlider(
                            label = "Hold delay",
                            valueText = "${settings.holdDelayMs} ms",
                            value = settings.holdDelayMs.toFloat(),
                            range = 150f..800f,
                            onChange = { v -> PieStateRepository.updateSettings { it.copy(holdDelayMs = v.toInt()) } },
                        )
                    }
                }
            }
        }

        // 6. Backup & Share Section
        item {
            SensuSectionHeader(title = "Backup & share")
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Surface(shape = segmentedCardShape(0, 2), color = MaterialTheme.colorScheme.surface) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SensuTonalIconBadge(icon = Icons.Default.SaveAlt)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Config file (.json)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("Save or restore your slices, rings and theme", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        FilledTonalButton(
                            onClick = {
                                val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                                exportBackupLauncher.launch("sensupie-backup-$stamp.json")
                            },
                            shape = CircleShape,
                        ) { Text("Export") }
                        OutlinedButton(
                            onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                            shape = CircleShape,
                        ) { Text("Import") }
                    }
                }
                Surface(shape = segmentedCardShape(1, 2), color = MaterialTheme.colorScheme.surface) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SensuTonalIconBadge(icon = Icons.Default.Share)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Share setup code", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("Copy or paste JSON to share setups with friends", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        FilledTonalButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("sensupie_config", PieStateRepository.exportSettingsJson()))
                                Toast.makeText(context, "Setup JSON copied", Toast.LENGTH_SHORT).show()
                            },
                            shape = CircleShape,
                        ) { Text("Copy") }
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                pasteConfigInput = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                showPasteConfigDialog = true
                            },
                            shape = CircleShape,
                        ) { Text("Paste") }
                    }
                }
            }
        }

        // 7. Sensu Section (About & Permissions)
        item {
            SensuSectionHeader(title = "Sensu")
            Spacer(Modifier.height(6.dp))
            Surface(
                onClick = { showAboutPermissionsSheet = true },
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    SensuTonalIconBadge(icon = Icons.Default.Info)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sensu ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("Open source · Privacy, permissions & GitHub", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null)
                }
            }
        }
    }

    // Pause in specific apps Sheet
    if (showAppPauseSheet) {
        var search by remember { mutableStateOf("") }
        ModalBottomSheet(onDismissRequest = { showAppPauseSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.82f)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Pause in specific apps", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search apps") },
                    shape = CircleShape,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                val apps = runtime.installedApps.filter { search.isBlank() || it.label.contains(search, true) }
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(apps) { app ->
                        val paused = app.packageName in settings.pausedPackages
                        val bmp = remember(app.packageName) { PieStateRepository.getAppIconBitmap(app.packageName) }
                        ListItem(
                            headlineContent = { Text(app.label) },
                            supportingContent = { Text(app.packageName) },
                            leadingContent = {
                                if (bmp != null) Image(bmp.asImageBitmap(), contentDescription = null, modifier = Modifier.size(36.dp))
                                else SensuTonalIconBadge(Icons.Default.Apps, size = 36.dp)
                            },
                            trailingContent = {
                                Checkbox(
                                    checked = paused,
                                    onCheckedChange = { checked ->
                                        PieStateRepository.updateSettings { cur ->
                                            val next = if (checked) cur.pausedPackages + app.packageName else cur.pausedPackages - app.packageName
                                            cur.copy(pausedPackages = next)
                                        }
                                    },
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    // Reliability Sheet
    if (showReliabilitySheet) {
        ModalBottomSheet(onDismissRequest = { showReliabilitySheet = false }) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.82f)
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text("Reliability", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    val uptimeTxt = if (runtime.serviceConnected && runtime.serviceConnectedSinceMs > 0L) {
                        val mins = ((System.currentTimeMillis() - runtime.serviceConnectedSinceMs) / 60_000L).coerceAtLeast(0L)
                        "Up ${mins / 60}h ${mins % 60}m · Accessibility service active"
                    } else "Accessibility service is off"
                    Text(uptimeTxt, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
                }
                item {
                    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ToggleLine(
                                "Keep-alive service",
                                "Runs Sensu as a foreground service with a silent notification",
                                settings.keepAliveForegroundService,
                            ) { on -> PieStateRepository.updateSettings { it.copy(keepAliveForegroundService = on) } }
                            ToggleLine(
                                "Hide from Recents",
                                "Clearing recent apps can't close Sensu",
                                settings.hideFromRecents,
                            ) { on -> PieStateRepository.updateSettings { it.copy(hideFromRecents = on) } }
                            ToggleLine(
                                "Turn back on by itself",
                                "With ADB advanced access, restores Accessibility after a force-stop",
                                settings.autoRestoreSecureAdb,
                            ) { on -> PieStateRepository.updateSettings { it.copy(autoRestoreSecureAdb = on) } }
                        }
                    }
                }
                item {
                    SensuSectionHeader(title = "Log (${runtime.logs.size})")
                }
                if (runtime.logs.isEmpty()) {
                    item { Text("Nothing yet. Restarts, kills and recoveries show up here.") }
                } else {
                    items(runtime.logs) { entry ->
                        val ts = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(entry.timestampMs))
                        ListItem(
                            headlineContent = { Text(entry.title, fontWeight = FontWeight.SemiBold) },
                            supportingContent = { Text("$ts · ${entry.detail}") },
                        )
                    }
                }
            }
        }
    }

    // About, Privacy & Permissions Sheet
    if (showAboutPermissionsSheet) {
        val a11yOk = remember(permRefreshTick, runtime) { PieStateRepository.isAccessibilityEnabled(context) }
        val writeSysOk = remember(permRefreshTick) { PieStateRepository.canWriteSettings(context) }
        val dndOk = remember(permRefreshTick) { PieStateRepository.hasDndAccess(context) }
        val notifOk = remember(permRefreshTick) { PieStateRepository.hasNotificationListenerAccess(context) }
        val calOk = remember(permRefreshTick) { PieStateRepository.hasCalendarPermission(context) }
        val secureOk = remember(permRefreshTick) { PieStateRepository.hasWriteSecureSettings(context) }
        val battOk = remember(permRefreshTick) { PieStateRepository.isIgnoringBatteryOptimizations(context) }
        val shizukuOk = remember(permRefreshTick) { PieStateRepository.isShizukuInstalled(context) }

        ModalBottomSheet(onDismissRequest = { showAboutPermissionsSheet = false }) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.86f)
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text("Sensu ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "No account · No ads · Stays on device. Sensu has no analytics and no server of its own.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                item {
                    SensuSectionHeader(title = "Permissions · What each one is for")
                }
                item {
                    PermissionStatusRow("Accessibility service", "Draws the pie & presses Back, Home, Recents", a11yOk) {
                        PieStateRepository.markAwaitingAccessibilityReturn(true)
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                    PermissionStatusRow("Modify system settings", "Brightness slider, auto-rotate & screen timeout", writeSysOk) {
                        context.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                    PermissionStatusRow("Notification access", "Clear notifications & Now playing media controls", notifOk) {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                    PermissionStatusRow("Do Not Disturb access", "Do Not Disturb & Sound mode slices", dndOk) {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                    PermissionStatusRow("Calendar access", "Remaining events in the Calendar module", calOk) {
                        calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                    }
                    PermissionStatusRow("Unrestricted battery", "Keeps Android from closing Sensu in background", battOk) {
                        context.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                    PermissionStatusRow("Advanced access (ADB)", "Dark theme, Night Light, inversion & recovery", secureOk) {
                        showAdbDialog = true
                    }
                    PermissionStatusRow("Shizuku", "Shell switches & wireless debugging actions", shizukuOk) {
                        val launch = context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                        if (launch != null) context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
                item {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    SensuSectionHeader(title = "Open source")
                }
                item {
                    val repoUrl = "https://github.com/Esca-Byte/SensuPie"
                    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            ListItem(
                                headlineContent = { Text("Source code on GitHub", fontWeight = FontWeight.Medium) },
                                supportingContent = { Text("Star the repo, browse releases & read the code") },
                                leadingContent = { Icon(Icons.Default.Code, contentDescription = null) },
                                trailingContent = { Icon(Icons.Default.OpenInNew, contentDescription = null) },
                                modifier = Modifier.clickable {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(repoUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    }
                                },
                            )
                            ListItem(
                                headlineContent = { Text("Report a bug or request a feature", fontWeight = FontWeight.Medium) },
                                supportingContent = { Text("Open an issue on GitHub") },
                                leadingContent = { Icon(Icons.Default.BugReport, contentDescription = null) },
                                trailingContent = { Icon(Icons.Default.OpenInNew, contentDescription = null) },
                                modifier = Modifier.clickable {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("$repoUrl/issues")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    }
                                },
                            )
                            ListItem(
                                headlineContent = { Text("License", fontWeight = FontWeight.Medium) },
                                supportingContent = { Text("GNU General Public License v3.0 (GPL-3.0)") },
                                leadingContent = { Icon(Icons.Default.Gavel, contentDescription = null) },
                            )
                            HorizontalDivider()
                            ListItem(
                                headlineContent = { Text("Reset all settings", fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.error) },
                                supportingContent = { Text("Restore default slices, handles and theme") },
                                leadingContent = { Icon(Icons.Default.RestartAlt, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                modifier = Modifier.clickable { showResetConfirmDialog = true },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPasteConfigDialog) {
        AlertDialog(
            onDismissRequest = { showPasteConfigDialog = false },
            title = { Text("Paste setup JSON") },
            text = {
                OutlinedTextField(
                    value = pasteConfigInput,
                    onValueChange = { pasteConfigInput = it },
                    placeholder = { Text("Paste exported SensuPie JSON here") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        PieStateRepository.importSettingsJson(pasteConfigInput)
                            .onSuccess {
                                Toast.makeText(context, "Setup applied", Toast.LENGTH_SHORT).show()
                                showPasteConfigDialog = false
                            }
                            .onFailure {
                                Toast.makeText(context, "Invalid JSON config", Toast.LENGTH_SHORT).show()
                            }
                    },
                    shape = CircleShape,
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showPasteConfigDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            title = { Text("Reset all settings?") },
            text = { Text("This restores default slices, rings, sliders, handle settings and theme. Export a backup first if you want to keep your setup.") },
            confirmButton = {
                Button(
                    onClick = {
                        PieStateRepository.resetSettingsToDefaults()
                        Toast.makeText(context, "Settings reset to defaults", Toast.LENGTH_SHORT).show()
                        showResetConfirmDialog = false
                        showAboutPermissionsSheet = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = CircleShape,
                ) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showAdbDialog) {
        val cmd = "adb shell pm grant ${context.packageName} android.permission.WRITE_SECURE_SETTINGS"
        AlertDialog(
            onDismissRequest = { showAdbDialog = false },
            title = { Text("Advanced access") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Turn on USB debugging in Developer options, connect your phone to a computer, and run this command once:")
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Text(cmd, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("adb_cmd", cmd))
                        Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                        showAdbDialog = false
                    },
                    shape = CircleShape,
                ) { Text("Copy command") }
            },
            dismissButton = {
                TextButton(onClick = { permRefreshTick++; showAdbDialog = false }) { Text("I've run it") }
            },
        )
    }
}

@Composable
private fun ToggleLine(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PermissionStatusRow(
    title: String,
    subtitle: String,
    allowed: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (allowed) {
            AssistChip(
                onClick = onClick,
                label = { Text("Allowed") },
                leadingIcon = { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) },
            )
        } else {
            FilledTonalButton(onClick = onClick, shape = CircleShape) { Text("Allow") }
        }
    }
}

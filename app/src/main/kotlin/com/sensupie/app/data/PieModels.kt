package com.sensupie.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class ActionCategory(val label: String) {
    NAVIGATION("Navigation"),
    DEVICE("Device"),
    MEDIA("Media"),
    TEXT_SCROLL("Text & Scroll"),
    DEVELOPER("Developer"),
}

enum class PermissionRequirement(val label: String) {
    NONE("None"),
    ACCESSIBILITY("Accessibility service"),
    WRITE_SETTINGS("Modify system settings"),
    NOTIFICATION_ACCESS("Notification access"),
    DND_ACCESS("Do Not Disturb access"),
    CALENDAR("Calendar access"),
    WRITE_SECURE("Advanced access (ADB)"),
    SHIZUKU("Shizuku"),
}

enum class PieActionId(
    val title: String,
    val subtitle: String,
    val category: ActionCategory,
    val iconKey: String,
    val requirement: PermissionRequirement = PermissionRequirement.ACCESSIBILITY,
) {
    // Navigation
    QUICK_SETTINGS("Quick Settings", "Opens your quick toggles", ActionCategory.NAVIGATION, "quick_settings"),
    NOTIFICATIONS("Notifications", "Pulls down your notifications", ActionCategory.NAVIGATION, "notifications"),
    BACK("Back", "Goes back one screen", ActionCategory.NAVIGATION, "back"),
    HOME("Home", "Goes to your home screen", ActionCategory.NAVIGATION, "home"),
    RECENTS("Recents", "Shows your recently used apps", ActionCategory.NAVIGATION, "recents"),
    PREVIOUS_APP("Previous app", "Jumps to the last app you used", ActionCategory.NAVIGATION, "prev_app"),
    CLOSE_PANEL("Close panel", "Closes notifications and Quick Settings", ActionCategory.NAVIGATION, "close"),
    SPLIT_SCREEN("Split screen", "Shows two apps side by side", ActionCategory.NAVIGATION, "split_screen"),
    ALL_APPS("All apps", "Opens your app drawer", ActionCategory.NAVIGATION, "apps"),
    ASSISTANT("Assistant", "Opens your assistant", ActionCategory.NAVIGATION, "assistant", PermissionRequirement.NONE),
    WEB_SEARCH("Web search", "Searches the web", ActionCategory.NAVIGATION, "search", PermissionRequirement.NONE),
    OPEN_URL("Open a URL", "Opens a website you choose", ActionCategory.NAVIGATION, "link", PermissionRequirement.NONE),
    CLOSE_APP("Close app", "Closes the app you're in", ActionCategory.NAVIGATION, "close_app"),
    CLEAR_RECENT_APPS("Clear recent apps", "Closes apps in Recents", ActionCategory.NAVIGATION, "clear_all"),

    // Device & System
    SCREENSHOT("Screenshot", "Captures what's on screen", ActionCategory.DEVICE, "screenshot"),
    LOCK_SCREEN("Lock screen", "Turns the screen off", ActionCategory.DEVICE, "lock"),
    POWER_MENU("Power menu", "Restart, power off and more", ActionCategory.DEVICE, "power"),
    FLASHLIGHT("Flashlight", "Turns the flashlight on or off", ActionCategory.DEVICE, "flashlight", PermissionRequirement.NONE),
    WIFI_PANEL("Wi-Fi & internet", "Wi-Fi and mobile data in one place", ActionCategory.DEVICE, "wifi", PermissionRequirement.NONE),
    WIFI_SETTINGS("Wi-Fi settings", "Opens Wi-Fi settings", ActionCategory.DEVICE, "wifi_settings", PermissionRequirement.NONE),
    BLUETOOTH_SETTINGS("Bluetooth", "Quick popup for Bluetooth & paired devices", ActionCategory.DEVICE, "bluetooth", PermissionRequirement.NONE),
    BLUETOOTH_PAGE("Bluetooth settings", "Opens full Bluetooth settings", ActionCategory.DEVICE, "bluetooth", PermissionRequirement.NONE),
    MOBILE_DATA("Mobile data", "Turns mobile data on or off", ActionCategory.DEVICE, "mobile_data", PermissionRequirement.NONE),
    HOTSPOT_SETTINGS("Hotspot settings", "Opens hotspot settings", ActionCategory.DEVICE, "hotspot", PermissionRequirement.NONE),
    LOCATION_SETTINGS("Location", "Opens location settings", ActionCategory.DEVICE, "location", PermissionRequirement.NONE),
    NFC_PANEL("NFC panel", "Turn NFC on or off", ActionCategory.DEVICE, "nfc", PermissionRequirement.NONE),
    AIRPLANE_MODE("Airplane mode", "Opens airplane mode settings", ActionCategory.DEVICE, "airplane", PermissionRequirement.NONE),
    AUTO_ROTATE("Auto-rotate", "Turns auto-rotate on or off", ActionCategory.DEVICE, "auto_rotate", PermissionRequirement.WRITE_SETTINGS),
    ROTATE_LEFT("Rotate left", "Turns the screen to the left", ActionCategory.DEVICE, "rotate_left", PermissionRequirement.WRITE_SETTINGS),
    ROTATE_RIGHT("Rotate right", "Turns the screen to the right", ActionCategory.DEVICE, "rotate_right", PermissionRequirement.WRITE_SETTINGS),
    ADAPTIVE_BRIGHTNESS("Adaptive brightness", "Turns adaptive brightness on or off", ActionCategory.DEVICE, "brightness_auto", PermissionRequirement.WRITE_SETTINGS),
    SCREEN_TIMEOUT("Screen timeout", "Changes how long the screen stays on", ActionCategory.DEVICE, "timer", PermissionRequirement.WRITE_SETTINGS),
    KEEP_AWAKE("Keep awake", "Keeps the screen from turning off", ActionCategory.DEVICE, "keep_awake", PermissionRequirement.WRITE_SETTINGS),
    DARK_THEME("Dark theme", "Switches between light and dark", ActionCategory.DEVICE, "dark_mode", PermissionRequirement.WRITE_SECURE),
    NIGHT_LIGHT("Night Light", "Tints the screen warm for night", ActionCategory.DEVICE, "nightlight", PermissionRequirement.WRITE_SECURE),
    COLOR_INVERSION("Color inversion", "Swaps light and dark colors", ActionCategory.DEVICE, "invert_colors", PermissionRequirement.WRITE_SECURE),
    GRAYSCALE("Grayscale", "Shows everything in black and white", ActionCategory.DEVICE, "contrast", PermissionRequirement.WRITE_SECURE),
    EXTRA_DIM("Extra dim", "Dims below the lowest brightness", ActionCategory.DEVICE, "brightness_low", PermissionRequirement.WRITE_SECURE),
    DO_NOT_DISTURB("Do Not Disturb", "Silences calls and alerts", ActionCategory.DEVICE, "dnd", PermissionRequirement.DND_ACCESS),
    SOUND_MODE("Sound mode", "Switch between ring, vibrate and silent", ActionCategory.DEVICE, "vibration", PermissionRequirement.DND_ACCESS),
    BATTERY_SAVER("Battery Saver", "Turns Battery Saver on or off", ActionCategory.DEVICE, "battery_saver", PermissionRequirement.NONE),
    BATTERY_SETTINGS("Battery settings", "Opens battery settings", ActionCategory.DEVICE, "battery", PermissionRequirement.NONE),
    DISPLAY_SETTINGS("Display settings", "Opens display settings", ActionCategory.DEVICE, "display", PermissionRequirement.NONE),
    SOUND_SETTINGS("Sound settings", "Opens sound settings", ActionCategory.DEVICE, "volume_up", PermissionRequirement.NONE),
    DATA_USAGE("Data usage", "Shows how much data you've used", ActionCategory.DEVICE, "data_usage", PermissionRequirement.NONE),
    ALARMS("Alarms", "Opens your alarms", ActionCategory.DEVICE, "alarm", PermissionRequirement.NONE),
    TIMER("Timer", "Opens your timer", ActionCategory.DEVICE, "hourglass", PermissionRequirement.NONE),
    SWITCH_KEYBOARD("Switch keyboard", "Changes to your next keyboard", ActionCategory.DEVICE, "keyboard", PermissionRequirement.NONE),
    ACCESSIBILITY_BUTTON("Accessibility button", "Does what your accessibility button does", ActionCategory.DEVICE, "accessibility"),
    ACCESSIBILITY_SHORTCUT("Accessibility shortcut", "Runs your accessibility shortcut", ActionCategory.DEVICE, "accessibility"),
    HIDE_HANDLES("Hide handles", "Hides the handles for a while", ActionCategory.DEVICE, "visibility_off"),

    // Media & Audio
    PLAY_PAUSE("Play or pause", "Plays or pauses music and videos", ActionCategory.MEDIA, "play_pause", PermissionRequirement.NONE),
    NEXT_TRACK("Next track", "Skips to the next song", ActionCategory.MEDIA, "skip_next", PermissionRequirement.NONE),
    PREVIOUS_TRACK("Previous track", "Skips to the previous song", ActionCategory.MEDIA, "skip_prev", PermissionRequirement.NONE),
    VOLUME_UP("Volume up", "Turns the volume up", ActionCategory.MEDIA, "volume_up", PermissionRequirement.NONE),
    VOLUME_DOWN("Volume down", "Turns the volume down", ActionCategory.MEDIA, "volume_down", PermissionRequirement.NONE),
    MUTE("Mute", "Mutes media sound", ActionCategory.MEDIA, "volume_off", PermissionRequirement.NONE),
    SHOW_VOLUME_SLIDER("Show volume slider", "Shows the volume slider", ActionCategory.MEDIA, "tune", PermissionRequirement.NONE),
    VOLUME_PANEL("Volume panel", "Every volume slider at once", ActionCategory.MEDIA, "equalizer", PermissionRequirement.NONE),
    MEDIA_OUTPUT("Media output", "Chooses where media plays", ActionCategory.MEDIA, "speaker", PermissionRequirement.NONE),
    CLEAR_NOTIFICATIONS("Clear notifications", "Dismisses every notification", ActionCategory.MEDIA, "clear_notifications", PermissionRequirement.NOTIFICATION_ACCESS),

    // Text & Scrolling
    PAGE_DOWN("Page down", "Scrolls down one screen", ActionCategory.TEXT_SCROLL, "arrow_downward"),
    PAGE_UP("Page up", "Scrolls up one screen", ActionCategory.TEXT_SCROLL, "arrow_upward"),
    SCROLL_TO_BOTTOM("Scroll to bottom", "Jumps to the end of the page", ActionCategory.TEXT_SCROLL, "vertical_align_bottom"),
    SCROLL_TO_TOP("Scroll to top", "Jumps to the top of the page", ActionCategory.TEXT_SCROLL, "vertical_align_top"),
    FORWARD("Forward", "Goes forward a page in your browser", ActionCategory.TEXT_SCROLL, "arrow_forward"),

    // Developer & App Inspection
    APP_INFO("App info", "Opens info for the app you're in", ActionCategory.DEVELOPER, "info"),
    FORCE_STOP("Force stop", "Stops the app you're in", ActionCategory.DEVELOPER, "stop_circle"),
    DEVELOPER_OPTIONS("Developer options", "Opens developer options", ActionCategory.DEVELOPER, "code", PermissionRequirement.NONE),
    WIRELESS_DEBUGGING("Wireless debugging", "Opens wireless debugging", ActionCategory.DEVELOPER, "adb", PermissionRequirement.NONE),
    ANIMATION_SPEED("Animation speed", "Cycles animations through normal, half and off", ActionCategory.DEVELOPER, "speed", PermissionRequirement.WRITE_SECURE),
    SHOW_TAPS("Show taps", "Shows where you touch", ActionCategory.DEVELOPER, "touch_app", PermissionRequirement.WRITE_SETTINGS),
    LAYOUT_BOUNDS("Layout bounds", "Outlines views on screen", ActionCategory.DEVELOPER, "grid", PermissionRequirement.SHIZUKU),
}

enum class PieItemKind {
    ACTION,
    APP,
    MODULE,
    RING,
    URL_SHORTCUT,
    APP_SHORTCUT,
}

enum class SmartModuleKind(
    val title: String,
    val subtitle: String,
    val iconKey: String,
    val requirement: PermissionRequirement = PermissionRequirement.NONE,
) {
    RECENT_APPS("Recent apps", "The apps you used last, to switch back in a swipe", "history", PermissionRequirement.ACCESSIBILITY),
    NOW_PLAYING("Now playing", "What's playing, its controls and a seek bar", "music_note", PermissionRequirement.NOTIFICATION_ACCESS),
    CALENDAR("Calendar", "What's left of your day, and a new event", "calendar", PermissionRequirement.CALENDAR),
    CURRENT_APP("Current app", "Force stop, App info and more for the app you're in", "layers", PermissionRequirement.ACCESSIBILITY),
}

enum class NowPlayingLook(val label: String) {
    COVER_CENTER("In the center"),
    COVER_TURNING("In the center, turning"),
    COVER_WITH_ICON("The cover with the app's icon"),
    COVER_WITH_VISUALIZER("The cover with a visualizer"),
}

data class PieSliceItem(
    val id: String = UUID.randomUUID().toString(),
    val kind: PieItemKind = PieItemKind.ACTION,
    val actionId: PieActionId = PieActionId.BACK,
    val packageName: String = "",
    val customLabel: String = "",
    val customIconKey: String = "",
    val moduleKind: SmartModuleKind = SmartModuleKind.RECENT_APPS,
    val ringId: String = "",
    val url: String = "",
    val shortcutIntentUri: String = "",
    val holdItem: PieSliceItem? = null,
) {
    fun displayLabel(rings: List<CustomRing> = emptyList()): String {
        if (customLabel.isNotBlank()) return customLabel
        return when (kind) {
            PieItemKind.ACTION -> actionId.title
            PieItemKind.APP -> packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
            PieItemKind.MODULE -> moduleKind.title
            PieItemKind.RING -> rings.firstOrNull { it.id == ringId }?.name ?: "Apps"
            PieItemKind.URL_SHORTCUT -> url.removePrefix("https://").removePrefix("http://").take(18).ifBlank { "Website" }
            PieItemKind.APP_SHORTCUT -> "Shortcut"
        }
    }

    fun categorySubtitle(rings: List<CustomRing> = emptyList()): String {
        return when (kind) {
            PieItemKind.ACTION -> actionId.category.label
            PieItemKind.APP -> "App"
            PieItemKind.MODULE -> "Module · ${moduleKind.title}"
            PieItemKind.RING -> {
                val count = rings.firstOrNull { it.id == ringId }?.items?.size ?: 0
                "Ring · $count buttons"
            }
            PieItemKind.URL_SHORTCUT -> "Website"
            PieItemKind.APP_SHORTCUT -> "Shortcut"
        }
    }

    fun effectiveIconKey(rings: List<CustomRing> = emptyList()): String {
        if (customIconKey.isNotBlank()) return customIconKey
        return when (kind) {
            PieItemKind.ACTION -> actionId.iconKey
            PieItemKind.APP -> "apps"
            PieItemKind.MODULE -> moduleKind.iconKey
            PieItemKind.RING -> rings.firstOrNull { it.id == ringId }?.iconKey ?: "apps"
            PieItemKind.URL_SHORTCUT -> "link"
            PieItemKind.APP_SHORTCUT -> "star"
        }
    }

    fun isExpandable(): Boolean = kind == PieItemKind.MODULE || kind == PieItemKind.RING

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("kind", kind.name)
        put("actionId", actionId.name)
        put("packageName", packageName)
        put("customLabel", customLabel)
        put("customIconKey", customIconKey)
        put("moduleKind", moduleKind.name)
        put("ringId", ringId)
        put("url", url)
        put("shortcutIntentUri", shortcutIntentUri)
        if (holdItem != null) put("holdItem", holdItem.toJson())
    }

    companion object {
        fun fromJson(obj: JSONObject): PieSliceItem {
            val holdObj = obj.optJSONObject("holdItem")
            return PieSliceItem(
                id = obj.optString("id", UUID.randomUUID().toString()),
                kind = runCatching { PieItemKind.valueOf(obj.optString("kind", "ACTION")) }.getOrDefault(PieItemKind.ACTION),
                actionId = runCatching { PieActionId.valueOf(obj.optString("actionId", "BACK")) }.getOrDefault(PieActionId.BACK),
                packageName = obj.optString("packageName", ""),
                customLabel = obj.optString("customLabel", ""),
                customIconKey = obj.optString("customIconKey", ""),
                moduleKind = runCatching { SmartModuleKind.valueOf(obj.optString("moduleKind", "RECENT_APPS")) }.getOrDefault(SmartModuleKind.RECENT_APPS),
                ringId = obj.optString("ringId", ""),
                url = obj.optString("url", ""),
                shortcutIntentUri = obj.optString("shortcutIntentUri", ""),
                holdItem = holdObj?.let { fromJson(it) },
            )
        }
    }
}

data class CustomRing(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Apps",
    val iconKey: String = "apps",
    val autoSeeded: Boolean = false,
    val items: List<PieSliceItem> = emptyList(),
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("iconKey", iconKey)
        put("autoSeeded", autoSeeded)
        put("items", JSONArray().apply { items.forEach { put(it.toJson()) } })
    }

    companion object {
        fun fromJson(obj: JSONObject): CustomRing {
            val arr = obj.optJSONArray("items") ?: JSONArray()
            val list = buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(PieSliceItem.fromJson(it)) }
                }
            }
            return CustomRing(
                id = obj.optString("id", UUID.randomUUID().toString()),
                name = obj.optString("name", "Apps"),
                iconKey = obj.optString("iconKey", "apps"),
                autoSeeded = obj.optBoolean("autoSeeded", false),
                items = list,
            )
        }
    }
}

enum class SliderKind(val label: String, val iconKey: String) {
    OFF("Off", "close"),
    BRIGHTNESS("Brightness", "brightness"),
    MEDIA_VOLUME("Media volume", "volume_up"),
    RING_VOLUME("Ring volume", "notifications"),
    ALARM_VOLUME("Alarm volume", "alarm"),
    FLASHLIGHT("Flashlight", "flashlight"),
    MEDIA_SEEK("Media seek", "music_note"),
    NOTIFICATION_VOLUME("Notification volume", "notifications"),
}

enum class SliderBehavior(val label: String, val subtitle: String) {
    SLIDING("Sliding", "The level nudges from where you start"),
    TAP_TO_SET("Tap to set", "The level jumps to where you touch the band"),
}

enum class EdgeSideMode(val label: String, val subtitle: String) {
    LEFT("Left edge", "Swipe in from the left side"),
    RIGHT("Right edge", "Swipe in from the right side"),
    BOTH("Both edges", "Swipe in from the left or right edge"),
}

enum class HandleShape(val label: String) {
    PILL("Pill"),
    THREAD("Thread"),
    GLOW("Glow"),
    BEADS("Beads"),
    DROP("Drop"),
    MOON("Moon"),
    TAB("Tab"),
    AURORA("Aurora"),
}

enum class HandleColorMode(val label: String) {
    THEME("Theme"),
    ACCENT("Accent"),
    CONTRAST("Contrast"),
    CUSTOM("Your color"),
}

data class SingleHandleConfig(
    val verticalFraction: Float = 0.55f,
    val lengthDp: Int = 120,
    val thicknessDp: Int = 6,
    val shape: HandleShape = HandleShape.PILL,
    val colorMode: HandleColorMode = HandleColorMode.THEME,
    val customColorArgb: Long = 0xFF2B5B8EL,
    val visibilityPercent: Int = 60,
    val cornerHandleEnabled: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("verticalFraction", verticalFraction.toDouble())
        put("lengthDp", lengthDp)
        put("thicknessDp", thicknessDp)
        put("shape", shape.name)
        put("colorMode", colorMode.name)
        put("customColorArgb", customColorArgb)
        put("visibilityPercent", visibilityPercent)
        put("cornerHandleEnabled", cornerHandleEnabled)
    }

    companion object {
        fun fromJson(obj: JSONObject?): SingleHandleConfig {
            if (obj == null) return SingleHandleConfig()
            return SingleHandleConfig(
                verticalFraction = obj.optDouble("verticalFraction", 0.55).toFloat().coerceIn(0.1f, 0.9f),
                lengthDp = obj.optInt("lengthDp", 120).coerceIn(40, 240),
                thicknessDp = obj.optInt("thicknessDp", 6).coerceIn(3, 24),
                shape = runCatching { HandleShape.valueOf(obj.optString("shape", "PILL")) }.getOrDefault(HandleShape.PILL),
                colorMode = runCatching { HandleColorMode.valueOf(obj.optString("colorMode", "THEME")) }.getOrDefault(HandleColorMode.THEME),
                customColorArgb = obj.optLong("customColorArgb", 0xFF2B5B8EL),
                visibilityPercent = obj.optInt("visibilityPercent", 60).coerceIn(0, 100),
                cornerHandleEnabled = obj.optBoolean("cornerHandleEnabled", false),
            )
        }
    }
}

enum class AppPalettePreset(
    val label: String,
    val primaryArgb: Long,
    val gradTopArgb: Long,
    val gradBottomArgb: Long,
) {
    LAVENDER("Lavender", 0xFF6B538CL, 0xFFD9C2F0L, 0xFFF2D2E4L),
    OCEAN("Ocean", 0xFF2B5B8EL, 0xFFB8D4F4L, 0xFFD8C8F0L),
    SAGE("Sage", 0xFF336948L, 0xFFB8E2C8L, 0xFFDCE8B8L),
    SUNSET("Sunset", 0xFF8C5024L, 0xFFF5D0A9L, 0xFFF2C2C2L),
    ROSE("Rose", 0xFF8E3A59L, 0xFFF5C2D8L, 0xFFF5D6C2L),
}

enum class PieThemePreset(val label: String, val subtitle: String) {
    EXPRESSIVE("Expressive", "Tonal slices, soft shadows"),
    GLASS("Glass", "Frosted panes over a blurred screen"),
    RETRO("Retro", "Paper slices, ink outlines"),
    MONOLITH("Monolith", "One solid shape, fine dividers"),
    DOT("Dot", "Dot-matrix icons, one red light"),
    NOIR("Noir", "Black and white, always"),
}

enum class ThemeModePref(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    SYSTEM("System"),
}

enum class ColorStylePreset(val label: String, val subtitle: String) {
    TONAL("Tonal", "Quiet slices, a colored pick"),
    ACCENT("Accent", "Slices in the color"),
    CONTRAST("Contrast", "Flips the app's light or dark"),
    DARK("Dark", "Dark in light mode too"),
    AMOLED("AMOLED", "Pure black, a faint edge"),
}

enum class CenterWidgetKind(val label: String) {
    NOTHING("Off"),
    CLOCK("Clock"),
    BATTERY("Battery"),
    DATE("Date"),
    ALERTS("Alerts"),
    NOW_PLAYING("Now playing"),
}

enum class OpenMotionStyle(val label: String, val subtitle: String) {
    FAN("Fan", "Opens as one"),
    RIPPLE("Ripple", "Middle first"),
    CASCADE("Cascade", "Slice by slice"),
    FLIP("Flip", "Turns face up"),
    GATHER("Gather", "Settles in"),
    SWEEP("Sweep", "Sweeps round"),
    INSTANT("Instant", "No animation"),
}

enum class HapticStrength(val label: String) {
    OFF("Off"),
    LIGHT("Light"),
    MEDIUM("Medium"),
    STRONG("Strong"),
}

enum class SoundPack(val label: String) {
    OFF("Off"),
    MATERIAL("Material"),
    GLASS("Glass"),
    CLAY("Clay"),
    KEYS("Keys"),
    NOIR("Noir"),
    PEBBLE("Pebble"),
    TILE("Tile"),
    WOOD("Wood"),
}

enum class StarterProfile(
    val title: String,
    val subtitle: String,
    val iconKey: String,
) {
    ONE_HANDED_DAILY(
        "One-Handed Daily",
        "Navigation, Quick Settings, Notifications & Apps",
        "home",
    ),
    POWER_DEVELOPER(
        "Power Developer",
        "App Info, Force Stop, Dev Options, Animation & Taps",
        "code",
    ),
    MEDIA_READING(
        "Media & Reading",
        "Now Playing, Play/Pause, Page Up/Down & Scroll",
        "music_note",
    ),
    MINIMALIST(
        "Minimalist",
        "4 core actions with clean Glass styling",
        "contrast",
    ),
}

data class ReliabilityLogEntry(
    val timestampMs: Long,
    val title: String,
    val detail: String,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("timestampMs", timestampMs)
        put("title", title)
        put("detail", detail)
    }

    companion object {
        fun fromJson(obj: JSONObject): ReliabilityLogEntry = ReliabilityLogEntry(
            timestampMs = obj.optLong("timestampMs", System.currentTimeMillis()),
            title = obj.optString("title", ""),
            detail = obj.optString("detail", ""),
        )
    }
}

data class SensuSettings(
    val onboardingCompleted: Boolean = false,
    val isPaused: Boolean = false,
    val leftEdgeEnabled: Boolean = true,
    val rightEdgeEnabled: Boolean = true,
    val sameOnBothSides: Boolean = true,
    val leftHandle: SingleHandleConfig = SingleHandleConfig(),
    val rightHandle: SingleHandleConfig = SingleHandleConfig(),
    val stayAboveKeyboard: Boolean = true,

    // Slices, Outer Ring, Custom Rings & Sliders
    val slices: List<PieSliceItem> = defaultSlices(),
    val outerRingEnabled: Boolean = false,
    val outerRingItems: List<PieSliceItem> = defaultOuterRing(),
    val outerRings: List<CustomRing> = defaultOuterRings(),
    val activeOuterRingId: String = DEFAULT_OUTER_RING_ID,
    val customRings: List<CustomRing> = defaultCustomRings(),
    val upperSlider: SliderKind = SliderKind.BRIGHTNESS,
    val middleSlider: SliderKind = SliderKind.MEDIA_VOLUME,
    val lowerSlider: SliderKind = SliderKind.OFF,
    val sliderBehavior: SliderBehavior = SliderBehavior.SLIDING,
    val nowPlayingLook: NowPlayingLook = NowPlayingLook.COVER_WITH_VISUALIZER,

    // App & Pie Look
    val appPalette: AppPalettePreset = AppPalettePreset.OCEAN,
    val themePreset: PieThemePreset = PieThemePreset.EXPRESSIVE,
    val appThemeMode: ThemeModePref = ThemeModePref.SYSTEM,
    val dynamicWallpaperColors: Boolean = false,
    val colorStyle: ColorStylePreset = ColorStylePreset.TONAL,
    val customAccentArgb: Long = 0xFF2B5B8EL,
    val savedCustomColors: List<Long> = listOf(0xFF2B5B8EL, 0xFF6750A4L, 0xFF006A6AL, 0xFFB3261EL, 0xFF386A20L),
    val pieRadiusDp: Int = 154,
    val centerHolePercent: Int = 36,
    val sliceGapDp: Int = 4,
    val cornerRoundnessDp: Int = 14,
    val fillTheEdge: Boolean = false,
    val sliderBandThicknessDp: Int = 26,
    val dimBehindPercent: Int = 32,
    val backgroundBlur: Boolean = true,
    val bevelEnabled: Boolean = true,
    val outlineWidthDp: Float = 0f,
    val shadowStrengthPercent: Int = 42,
    val iconSizeDp: Int = 24,
    val outlinedIcons: Boolean = false,
    val centerWidget: CenterWidgetKind = CenterWidgetKind.CLOCK,
    val motionStyle: OpenMotionStyle = OpenMotionStyle.FAN,
    val motionSpeedPercent: Int = 100,

    // Feel & Gesture behavior
    val hapticsEnabled: Boolean = true,
    val hapticStrength: HapticStrength = HapticStrength.MEDIUM,
    val soundPack: SoundPack = SoundPack.MATERIAL,
    val holdDelayMs: Int = 300,
    val flickToSelect: Boolean = true,

    // Context & Reliability
    val pauseInLandscape: Boolean = false,
    val pauseInGames: Boolean = true,
    val pauseInFullscreenVideo: Boolean = true,
    val worksOnLockScreen: Boolean = false,
    val pausedPackages: Set<String> = emptySet(),
    val keepAliveForegroundService: Boolean = false,
    val hideFromRecents: Boolean = false,
    val autoRestoreSecureAdb: Boolean = false,
) {
    val edgeSideMode: EdgeSideMode
        get() = when {
            leftEdgeEnabled && rightEdgeEnabled -> EdgeSideMode.BOTH
            rightEdgeEnabled -> EdgeSideMode.RIGHT
            else -> EdgeSideMode.LEFT
        }

    fun effectiveHaptic(): HapticStrength = if (!hapticsEnabled) HapticStrength.OFF else hapticStrength

    fun activeOuterRingName(): String =
        outerRings.firstOrNull { it.id == activeOuterRingId }?.name ?: "Quick Controls"

    fun withUpdatedOuterItems(newItems: List<PieSliceItem>, enableRing: Boolean = outerRingEnabled): SensuSettings {
        val syncedList = if (outerRings.any { it.id == activeOuterRingId }) {
            outerRings.map { r -> if (r.id == activeOuterRingId) r.copy(autoSeeded = true, items = newItems) else r }
        } else {
            outerRings + CustomRing(id = activeOuterRingId, name = "Quick Controls", iconKey = "donut_large", autoSeeded = true, items = newItems)
        }
        return copy(
            outerRingEnabled = enableRing,
            outerRingItems = newItems,
            outerRings = syncedList,
        )
    }

    fun activeSliderSummary(): String {
        val list = listOf(upperSlider, middleSlider, lowerSlider).filter { it != SliderKind.OFF }
        return when (list.size) {
            0 -> "Off"
            1 -> list[0].label
            2 -> "${list[0].label} and ${list[1].label}"
            else -> "${list[0].label}, ${list[1].label} and ${list[2].label}"
        }
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("schemaVersion", 2)
        put("onboardingCompleted", onboardingCompleted)
        put("isPaused", isPaused)
        put("leftEdgeEnabled", leftEdgeEnabled)
        put("rightEdgeEnabled", rightEdgeEnabled)
        put("sameOnBothSides", sameOnBothSides)
        put("leftHandle", leftHandle.toJson())
        put("rightHandle", rightHandle.toJson())
        put("stayAboveKeyboard", stayAboveKeyboard)

        put("slices", JSONArray().apply { slices.forEach { put(it.toJson()) } })
        put("outerRingEnabled", outerRingEnabled)
        put("outerRingItems", JSONArray().apply { outerRingItems.forEach { put(it.toJson()) } })
        put("outerRings", JSONArray().apply { outerRings.forEach { put(it.toJson()) } })
        put("activeOuterRingId", activeOuterRingId)
        put("customRings", JSONArray().apply { customRings.forEach { put(it.toJson()) } })
        put("upperSlider", upperSlider.name)
        put("middleSlider", middleSlider.name)
        put("lowerSlider", lowerSlider.name)
        put("sliderBehavior", sliderBehavior.name)
        put("nowPlayingLook", nowPlayingLook.name)

        put("appPalette", appPalette.name)
        put("themePreset", themePreset.name)
        put("appThemeMode", appThemeMode.name)
        put("dynamicWallpaperColors", dynamicWallpaperColors)
        put("colorStyle", colorStyle.name)
        put("customAccentArgb", customAccentArgb)
        put("savedCustomColors", JSONArray().apply { savedCustomColors.forEach { put(it) } })
        put("pieRadiusDp", pieRadiusDp)
        put("centerHolePercent", centerHolePercent)
        put("sliceGapDp", sliceGapDp)
        put("cornerRoundnessDp", cornerRoundnessDp)
        put("fillTheEdge", fillTheEdge)
        put("sliderBandThicknessDp", sliderBandThicknessDp)
        put("dimBehindPercent", dimBehindPercent)
        put("backgroundBlur", backgroundBlur)
        put("bevelEnabled", bevelEnabled)
        put("outlineWidthDp", outlineWidthDp.toDouble())
        put("shadowStrengthPercent", shadowStrengthPercent)
        put("iconSizeDp", iconSizeDp)
        put("outlinedIcons", outlinedIcons)
        put("centerWidget", centerWidget.name)
        put("motionStyle", motionStyle.name)
        put("motionSpeedPercent", motionSpeedPercent)

        put("hapticsEnabled", hapticsEnabled)
        put("hapticStrength", hapticStrength.name)
        put("soundPack", soundPack.name)
        put("holdDelayMs", holdDelayMs)
        put("flickToSelect", flickToSelect)

        put("pauseInLandscape", pauseInLandscape)
        put("pauseInGames", pauseInGames)
        put("pauseInFullscreenVideo", pauseInFullscreenVideo)
        put("worksOnLockScreen", worksOnLockScreen)
        put("pausedPackages", JSONArray().apply { pausedPackages.forEach { put(it) } })
        put("keepAliveForegroundService", keepAliveForegroundService)
        put("hideFromRecents", hideFromRecents)
        put("autoRestoreSecureAdb", autoRestoreSecureAdb)
    }

    companion object {
        const val DEFAULT_APPS_RING_ID = "ring_apps_default"
        const val DEFAULT_OUTER_RING_ID = "outer_ring_quick_default"

        fun defaultSlices(): List<PieSliceItem> = listOf(
            PieSliceItem(
                kind = PieItemKind.ACTION,
                actionId = PieActionId.QUICK_SETTINGS,
                holdItem = PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.WIFI_PANEL),
            ),
            PieSliceItem(
                kind = PieItemKind.ACTION,
                actionId = PieActionId.NOTIFICATIONS,
                holdItem = PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.CLEAR_NOTIFICATIONS),
            ),
            PieSliceItem(
                kind = PieItemKind.ACTION,
                actionId = PieActionId.BACK,
                holdItem = PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.PREVIOUS_APP),
            ),
            PieSliceItem(
                kind = PieItemKind.ACTION,
                actionId = PieActionId.HOME,
                holdItem = PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.ALL_APPS),
            ),
            PieSliceItem(
                kind = PieItemKind.ACTION,
                actionId = PieActionId.RECENTS,
                holdItem = PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.SPLIT_SCREEN),
            ),
            PieSliceItem(
                kind = PieItemKind.RING,
                ringId = DEFAULT_APPS_RING_ID,
                customLabel = "Apps",
                customIconKey = "apps",
            ),
        )

        fun defaultOuterRing(): List<PieSliceItem> = listOf(
            PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.FLASHLIGHT),
            PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.SCREENSHOT),
            PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.WIFI_PANEL),
            PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.BLUETOOTH_SETTINGS),
            PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.PLAY_PAUSE),
            PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.LOCK_SCREEN),
        )

        fun defaultOuterRings(): List<CustomRing> = listOf(
            CustomRing(
                id = DEFAULT_OUTER_RING_ID,
                name = "Quick Controls",
                iconKey = "bolt",
                autoSeeded = true,
                items = defaultOuterRing(),
            ),
            CustomRing(
                id = "outer_ring_media_preset",
                name = "Media & Volume",
                iconKey = "music_note",
                autoSeeded = true,
                items = listOf(
                    PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.PREVIOUS_TRACK),
                    PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.PLAY_PAUSE),
                    PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.NEXT_TRACK),
                    PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.MEDIA_OUTPUT),
                    PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.VOLUME_PANEL),
                ),
            ),
        )

        fun defaultCustomRings(): List<CustomRing> = listOf(
            CustomRing(
                id = DEFAULT_APPS_RING_ID,
                name = "Apps",
                iconKey = "apps",
                autoSeeded = false,
                items = listOf(
                    PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.SCREENSHOT),
                    PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.FLASHLIGHT),
                    PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.WIFI_PANEL),
                    PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.PLAY_PAUSE),
                    PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.LOCK_SCREEN),
                ),
            ),
            CustomRing(
                id = "ring_media_default",
                name = "Media & Sound",
                iconKey = "music_note",
                autoSeeded = true,
                items = listOf(
                    PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.PREVIOUS_TRACK),
                    PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.PLAY_PAUSE),
                    PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.NEXT_TRACK),
                    PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.VOLUME_PANEL),
                    PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.MEDIA_OUTPUT),
                ),
            ),
        )

        fun fromJson(obj: JSONObject): SensuSettings {
            val slicesArr = obj.optJSONArray("slices")
            val parsedSlices = if (slicesArr != null) {
                buildList {
                    for (i in 0 until slicesArr.length()) {
                        slicesArr.optJSONObject(i)?.let { add(PieSliceItem.fromJson(it)) }
                    }
                }
            } else defaultSlices()

            val outerArr = obj.optJSONArray("outerRingItems")
            val parsedOuter = if (outerArr != null) {
                buildList {
                    for (i in 0 until outerArr.length()) {
                        outerArr.optJSONObject(i)?.let { add(PieSliceItem.fromJson(it)) }
                    }
                }
            } else defaultOuterRing()

            val outerRingsArr = obj.optJSONArray("outerRings")
            val parsedOuterRings = if (outerRingsArr != null && outerRingsArr.length() > 0) {
                buildList {
                    for (i in 0 until outerRingsArr.length()) {
                        outerRingsArr.optJSONObject(i)?.let { add(CustomRing.fromJson(it)) }
                    }
                }
            } else {
                listOf(
                    CustomRing(
                        id = DEFAULT_OUTER_RING_ID,
                        name = "Quick Controls",
                        iconKey = "bolt",
                        autoSeeded = true,
                        items = parsedOuter,
                    )
                ) + defaultOuterRings().drop(1)
            }
            val parsedActiveOuterId = obj.optString("activeOuterRingId", parsedOuterRings.first().id)

            val ringsArr = obj.optJSONArray("customRings")
            val parsedRings = if (ringsArr != null) {
                buildList {
                    for (i in 0 until ringsArr.length()) {
                        ringsArr.optJSONObject(i)?.let { add(CustomRing.fromJson(it)) }
                    }
                }
            } else defaultCustomRings()

            val colorsArr = obj.optJSONArray("savedCustomColors")
            val parsedColors = if (colorsArr != null) {
                buildList {
                    for (i in 0 until colorsArr.length()) add(colorsArr.optLong(i, 0xFF2B5B8EL))
                }
            } else listOf(0xFF2B5B8EL, 0xFF6750A4L, 0xFF006A6AL, 0xFFB3261EL, 0xFF386A20L)

            val pausedArr = obj.optJSONArray("pausedPackages")
            val parsedPaused = buildSet {
                if (pausedArr != null) {
                    for (i in 0 until pausedArr.length()) {
                        val pkg = pausedArr.optString(i, "")
                        if (pkg.isNotBlank()) add(pkg)
                    }
                }
            }

            return SensuSettings(
                onboardingCompleted = obj.optBoolean("onboardingCompleted", false),
                isPaused = obj.optBoolean("isPaused", false),
                leftEdgeEnabled = obj.optBoolean("leftEdgeEnabled", true),
                rightEdgeEnabled = obj.optBoolean("rightEdgeEnabled", true),
                sameOnBothSides = obj.optBoolean("sameOnBothSides", true),
                leftHandle = SingleHandleConfig.fromJson(obj.optJSONObject("leftHandle")),
                rightHandle = SingleHandleConfig.fromJson(obj.optJSONObject("rightHandle")),
                stayAboveKeyboard = obj.optBoolean("stayAboveKeyboard", true),

                slices = parsedSlices,
                outerRingEnabled = obj.optBoolean("outerRingEnabled", false),
                outerRingItems = parsedOuter,
                outerRings = parsedOuterRings,
                activeOuterRingId = parsedActiveOuterId,
                customRings = parsedRings,
                upperSlider = runCatching { SliderKind.valueOf(obj.optString("upperSlider", "BRIGHTNESS")) }.getOrDefault(SliderKind.BRIGHTNESS),
                middleSlider = runCatching { SliderKind.valueOf(obj.optString("middleSlider", "MEDIA_VOLUME")) }.getOrDefault(SliderKind.MEDIA_VOLUME),
                lowerSlider = runCatching { SliderKind.valueOf(obj.optString("lowerSlider", "OFF")) }.getOrDefault(SliderKind.OFF),
                sliderBehavior = runCatching { SliderBehavior.valueOf(obj.optString("sliderBehavior", "SLIDING")) }.getOrDefault(SliderBehavior.SLIDING),
                nowPlayingLook = runCatching { NowPlayingLook.valueOf(obj.optString("nowPlayingLook", "COVER_WITH_VISUALIZER")) }.getOrDefault(NowPlayingLook.COVER_WITH_VISUALIZER),

                appPalette = runCatching { AppPalettePreset.valueOf(obj.optString("appPalette", "OCEAN")) }.getOrDefault(AppPalettePreset.OCEAN),
                themePreset = runCatching { PieThemePreset.valueOf(obj.optString("themePreset", "EXPRESSIVE")) }.getOrDefault(PieThemePreset.EXPRESSIVE),
                appThemeMode = runCatching { ThemeModePref.valueOf(obj.optString("appThemeMode", "SYSTEM")) }.getOrDefault(ThemeModePref.SYSTEM),
                dynamicWallpaperColors = obj.optBoolean("dynamicWallpaperColors", false),
                colorStyle = runCatching { ColorStylePreset.valueOf(obj.optString("colorStyle", "TONAL")) }.getOrDefault(ColorStylePreset.TONAL),
                customAccentArgb = obj.optLong("customAccentArgb", 0xFF2B5B8EL),
                savedCustomColors = parsedColors,
                pieRadiusDp = obj.optInt("pieRadiusDp", 154).coerceIn(115, 240),
                centerHolePercent = obj.optInt("centerHolePercent", 36).coerceIn(20, 62),
                sliceGapDp = obj.optInt("sliceGapDp", 4).coerceIn(0, 12),
                cornerRoundnessDp = obj.optInt("cornerRoundnessDp", 14).coerceIn(2, 28),
                fillTheEdge = obj.optBoolean("fillTheEdge", false),
                sliderBandThicknessDp = obj.optInt("sliderBandThicknessDp", 26).coerceIn(16, 44),
                dimBehindPercent = obj.optInt("dimBehindPercent", 26).coerceIn(0, 80),
                backgroundBlur = obj.optBoolean("backgroundBlur", true),
                bevelEnabled = obj.optBoolean("bevelEnabled", true),
                outlineWidthDp = obj.optDouble("outlineWidthDp", 0.0).toFloat().coerceIn(0f, 4f),
                shadowStrengthPercent = obj.optInt("shadowStrengthPercent", 35).coerceIn(0, 100),
                iconSizeDp = obj.optInt("iconSizeDp", 22).coerceIn(16, 36),
                outlinedIcons = obj.optBoolean("outlinedIcons", false),
                centerWidget = runCatching { CenterWidgetKind.valueOf(obj.optString("centerWidget", "CLOCK")) }.getOrDefault(CenterWidgetKind.CLOCK),
                motionStyle = runCatching { OpenMotionStyle.valueOf(obj.optString("motionStyle", "FAN")) }.getOrDefault(OpenMotionStyle.FAN),
                motionSpeedPercent = obj.optInt("motionSpeedPercent", 100).coerceIn(40, 200),

                hapticsEnabled = obj.optBoolean("hapticsEnabled", true),
                hapticStrength = runCatching { HapticStrength.valueOf(obj.optString("hapticStrength", "MEDIUM")) }.getOrDefault(HapticStrength.MEDIUM),
                soundPack = runCatching { SoundPack.valueOf(obj.optString("soundPack", "MATERIAL")) }.getOrDefault(SoundPack.MATERIAL),
                holdDelayMs = obj.optInt("holdDelayMs", 300).coerceIn(150, 900),
                flickToSelect = obj.optBoolean("flickToSelect", true),

                pauseInLandscape = obj.optBoolean("pauseInLandscape", false),
                pauseInGames = obj.optBoolean("pauseInGames", true),
                pauseInFullscreenVideo = obj.optBoolean("pauseInFullscreenVideo", true),
                worksOnLockScreen = obj.optBoolean("worksOnLockScreen", false),
                pausedPackages = parsedPaused,
                keepAliveForegroundService = obj.optBoolean("keepAliveForegroundService", false),
                hideFromRecents = obj.optBoolean("hideFromRecents", false),
                autoRestoreSecureAdb = obj.optBoolean("autoRestoreSecureAdb", false),
            )
        }
    }
}

/** Per-theme geometry taken from Sensu's theme classes: gap, corner, outline and Retro's hard offset (all dp). */
data class ThemeGeometry(val gapDp: Int, val cornerDp: Int, val outlineDp: Float, val offsetDp: Float, val iconDp: Int)

fun PieThemePreset.geometry(): ThemeGeometry = when (this) {
    PieThemePreset.EXPRESSIVE -> ThemeGeometry(4, 12, 0f, 0f, 24)
    PieThemePreset.GLASS -> ThemeGeometry(5, 16, 1f, 0f, 24)
    PieThemePreset.RETRO -> ThemeGeometry(8, 8, 2f, 6f, 24)
    PieThemePreset.MONOLITH -> ThemeGeometry(0, 22, 0f, 0f, 24)
    PieThemePreset.NOIR -> ThemeGeometry(4, 10, 1f, 0f, 24)
    PieThemePreset.DOT -> ThemeGeometry(6, 16, 0f, 0f, 28)
}

fun SensuSettings.withTheme(preset: PieThemePreset): SensuSettings {
    val g = preset.geometry()
    return copy(themePreset = preset, sliceGapDp = g.gapDp, cornerRoundnessDp = g.cornerDp, outlineWidthDp = g.outlineDp, iconSizeDp = g.iconDp)
}

fun SensuSettings.withStarterProfile(profile: StarterProfile): SensuSettings = when (profile) {
    StarterProfile.ONE_HANDED_DAILY -> copy(
        slices = SensuSettings.defaultSlices(),
        outerRingEnabled = false,
        upperSlider = SliderKind.BRIGHTNESS,
        middleSlider = SliderKind.MEDIA_VOLUME,
        lowerSlider = SliderKind.OFF,
    ).withTheme(PieThemePreset.EXPRESSIVE)

    StarterProfile.POWER_DEVELOPER -> copy(
        slices = listOf(
            PieSliceItem(
                kind = PieItemKind.ACTION,
                actionId = PieActionId.APP_INFO,
                holdItem = PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.FORCE_STOP),
            ),
            PieSliceItem(
                kind = PieItemKind.ACTION,
                actionId = PieActionId.DEVELOPER_OPTIONS,
                holdItem = PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.WIRELESS_DEBUGGING),
            ),
            PieSliceItem(
                kind = PieItemKind.ACTION,
                actionId = PieActionId.ANIMATION_SPEED,
                holdItem = PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.SHOW_TAPS),
            ),
            PieSliceItem(
                kind = PieItemKind.ACTION,
                actionId = PieActionId.BACK,
                holdItem = PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.PREVIOUS_APP),
            ),
            PieSliceItem(
                kind = PieItemKind.ACTION,
                actionId = PieActionId.SCREENSHOT,
                holdItem = PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.KEEP_AWAKE),
            ),
            PieSliceItem(
                kind = PieItemKind.MODULE,
                moduleKind = SmartModuleKind.CURRENT_APP,
            ),
        ),
        upperSlider = SliderKind.BRIGHTNESS,
        middleSlider = SliderKind.MEDIA_VOLUME,
        lowerSlider = SliderKind.OFF,
    ).withTheme(PieThemePreset.MONOLITH)

    StarterProfile.MEDIA_READING -> copy(
        slices = listOf(
            PieSliceItem(
                kind = PieItemKind.MODULE,
                moduleKind = SmartModuleKind.NOW_PLAYING,
            ),
            PieSliceItem(
                kind = PieItemKind.ACTION,
                actionId = PieActionId.PLAY_PAUSE,
                holdItem = PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.NEXT_TRACK),
            ),
            PieSliceItem(
                kind = PieItemKind.ACTION,
                actionId = PieActionId.PAGE_DOWN,
                holdItem = PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.SCROLL_TO_BOTTOM),
            ),
            PieSliceItem(
                kind = PieItemKind.ACTION,
                actionId = PieActionId.PAGE_UP,
                holdItem = PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.SCROLL_TO_TOP),
            ),
            PieSliceItem(
                kind = PieItemKind.ACTION,
                actionId = PieActionId.BACK,
                holdItem = PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.HOME),
            ),
            PieSliceItem(
                kind = PieItemKind.ACTION,
                actionId = PieActionId.AUTO_ROTATE,
                holdItem = PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.DARK_THEME),
            ),
        ),
        upperSlider = SliderKind.BRIGHTNESS,
        middleSlider = SliderKind.MEDIA_VOLUME,
        lowerSlider = SliderKind.MEDIA_SEEK,
    ).withTheme(PieThemePreset.EXPRESSIVE)

    StarterProfile.MINIMALIST -> copy(
        slices = listOf(
            PieSliceItem(
                kind = PieItemKind.ACTION,
                actionId = PieActionId.NOTIFICATIONS,
                holdItem = PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.QUICK_SETTINGS),
            ),
            PieSliceItem(
                kind = PieItemKind.ACTION,
                actionId = PieActionId.BACK,
                holdItem = PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.PREVIOUS_APP),
            ),
            PieSliceItem(
                kind = PieItemKind.ACTION,
                actionId = PieActionId.HOME,
                holdItem = PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.LOCK_SCREEN),
            ),
            PieSliceItem(
                kind = PieItemKind.ACTION,
                actionId = PieActionId.RECENTS,
                holdItem = PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.SCREENSHOT),
            ),
        ),
        outerRingEnabled = false,
        upperSlider = SliderKind.BRIGHTNESS,
        middleSlider = SliderKind.OFF,
        lowerSlider = SliderKind.OFF,
    ).withTheme(PieThemePreset.GLASS)
}
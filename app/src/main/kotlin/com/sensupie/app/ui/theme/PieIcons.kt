package com.sensupie.app.ui.theme

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.LruCache
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.RotateLeft
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.automirrored.outlined.VolumeDown
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.math.cos
import kotlin.math.sin

data class IconCatalogEntry(
    val key: String,
    val label: String,
    val category: String,
    val filled: ImageVector,
    val outlined: ImageVector = filled,
)

object PieIcons {
    val catalog: List<IconCatalogEntry> = listOf(
        IconCatalogEntry("quick_settings", "Quick Settings", "Navigation", Icons.Filled.ToggleOn, Icons.Outlined.ToggleOn),
        IconCatalogEntry("notifications", "Notifications", "Navigation", Icons.Filled.Notifications, Icons.Outlined.Notifications),
        IconCatalogEntry("back", "Back", "Navigation", Icons.AutoMirrored.Filled.ArrowBack, Icons.AutoMirrored.Outlined.ArrowBack),
        IconCatalogEntry("home", "Home", "Navigation", Icons.Filled.Home, Icons.Outlined.Home),
        IconCatalogEntry("recents", "Recents", "Navigation", Icons.Filled.ViewCarousel, Icons.Outlined.ViewCarousel),
        IconCatalogEntry("apps", "Apps", "Navigation", Icons.Filled.Apps, Icons.Outlined.Apps),
        IconCatalogEntry("prev_app", "Switch App", "Navigation", Icons.Filled.SwapHoriz, Icons.Outlined.SwapHoriz),
        IconCatalogEntry("close", "Close", "Navigation", Icons.Filled.Close, Icons.Outlined.Close),
        IconCatalogEntry("split_screen", "Split Screen", "Navigation", Icons.Filled.VerticalSplit, Icons.Outlined.VerticalSplit),
        IconCatalogEntry("assistant", "Assistant", "Navigation", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
        IconCatalogEntry("search", "Search", "Navigation", Icons.Filled.Search, Icons.Outlined.Search),
        IconCatalogEntry("link", "Website Link", "Navigation", Icons.Filled.Link, Icons.Outlined.Link),
        IconCatalogEntry("close_app", "Close App", "Navigation", Icons.Filled.Cancel, Icons.Outlined.Cancel),
        IconCatalogEntry("clear_all", "Clear All", "Navigation", Icons.Filled.ClearAll, Icons.Outlined.ClearAll),

        IconCatalogEntry("screenshot", "Screenshot", "Device", Icons.Filled.Screenshot, Icons.Outlined.Screenshot),
        IconCatalogEntry("lock", "Lock Screen", "Device", Icons.Filled.Lock, Icons.Outlined.Lock),
        IconCatalogEntry("power", "Power", "Device", Icons.Filled.PowerSettingsNew, Icons.Outlined.PowerSettingsNew),
        IconCatalogEntry("flashlight", "Flashlight", "Device", Icons.Filled.FlashlightOn, Icons.Outlined.FlashlightOn),
        IconCatalogEntry("wifi", "Wi-Fi", "Device", Icons.Filled.Wifi, Icons.Outlined.Wifi),
        IconCatalogEntry("wifi_settings", "Wi-Fi Settings", "Device", Icons.Filled.NetworkWifi, Icons.Outlined.NetworkWifi),
        IconCatalogEntry("bluetooth", "Bluetooth", "Device", Icons.Filled.Bluetooth, Icons.Outlined.Bluetooth),
        IconCatalogEntry("mobile_data", "Mobile Data", "Device", Icons.Filled.SwapVert, Icons.Outlined.SwapVert),
        IconCatalogEntry("hotspot", "Hotspot", "Device", Icons.Filled.WifiTethering, Icons.Outlined.WifiTethering),
        IconCatalogEntry("location", "Location", "Device", Icons.Filled.LocationOn, Icons.Outlined.LocationOn),
        IconCatalogEntry("nfc", "NFC", "Device", Icons.Filled.Nfc, Icons.Outlined.Nfc),
        IconCatalogEntry("airplane", "Airplane", "Device", Icons.Filled.AirplanemodeActive, Icons.Outlined.AirplanemodeActive),
        IconCatalogEntry("auto_rotate", "Auto-rotate", "Device", Icons.Filled.ScreenRotation, Icons.Outlined.ScreenRotation),
        IconCatalogEntry("rotate_left", "Rotate Left", "Device", Icons.AutoMirrored.Filled.RotateLeft, Icons.AutoMirrored.Outlined.RotateLeft),
        IconCatalogEntry("rotate_right", "Rotate Right", "Device", Icons.AutoMirrored.Filled.RotateRight, Icons.AutoMirrored.Outlined.RotateRight),
        IconCatalogEntry("brightness", "Brightness", "Device", Icons.Filled.LightMode, Icons.Outlined.LightMode),
        IconCatalogEntry("brightness_auto", "Adaptive Brightness", "Device", Icons.Filled.BrightnessAuto, Icons.Outlined.BrightnessAuto),
        IconCatalogEntry("brightness_low", "Extra Dim", "Device", Icons.Filled.BrightnessLow, Icons.Outlined.BrightnessLow),
        IconCatalogEntry("timer", "Screen Timeout", "Device", Icons.Filled.Timer, Icons.Outlined.Timer),
        IconCatalogEntry("keep_awake", "Keep Awake", "Device", Icons.Filled.Coffee, Icons.Outlined.Coffee),
        IconCatalogEntry("dark_mode", "Dark Theme", "Device", Icons.Filled.DarkMode, Icons.Outlined.DarkMode),
        IconCatalogEntry("nightlight", "Night Light", "Device", Icons.Filled.Nightlight, Icons.Outlined.Nightlight),
        IconCatalogEntry("invert_colors", "Inversion", "Device", Icons.Filled.InvertColors, Icons.Outlined.InvertColors),
        IconCatalogEntry("contrast", "Grayscale", "Device", Icons.Filled.Contrast, Icons.Outlined.Contrast),
        IconCatalogEntry("dnd", "Do Not Disturb", "Device", Icons.Filled.DoNotDisturbOn, Icons.Outlined.DoNotDisturbOn),
        IconCatalogEntry("vibration", "Sound Mode", "Device", Icons.Filled.Vibration, Icons.Outlined.Vibration),
        IconCatalogEntry("battery_saver", "Battery Saver", "Device", Icons.Filled.BatterySaver, Icons.Outlined.BatterySaver),
        IconCatalogEntry("battery", "Battery", "Device", Icons.Filled.BatteryFull, Icons.Outlined.BatteryFull),
        IconCatalogEntry("display", "Display", "Device", Icons.Filled.Smartphone, Icons.Outlined.Smartphone),
        IconCatalogEntry("data_usage", "Data Usage", "Device", Icons.Filled.DataUsage, Icons.Outlined.DataUsage),
        IconCatalogEntry("alarm", "Alarms", "Device", Icons.Filled.Alarm, Icons.Outlined.Alarm),
        IconCatalogEntry("hourglass", "Timer", "Device", Icons.Filled.HourglassBottom, Icons.Outlined.HourglassBottom),
        IconCatalogEntry("keyboard", "Keyboard", "Device", Icons.Filled.Keyboard, Icons.Outlined.Keyboard),
        IconCatalogEntry("accessibility", "Accessibility", "Device", Icons.Filled.AccessibilityNew, Icons.Outlined.AccessibilityNew),
        IconCatalogEntry("visibility_off", "Hide Handles", "Device", Icons.Filled.VisibilityOff, Icons.Outlined.VisibilityOff),

        IconCatalogEntry("play_pause", "Play / Pause", "Media", Icons.Filled.PlayArrow, Icons.Outlined.PlayArrow),
        IconCatalogEntry("skip_next", "Next Track", "Media", Icons.Filled.SkipNext, Icons.Outlined.SkipNext),
        IconCatalogEntry("skip_prev", "Previous Track", "Media", Icons.Filled.SkipPrevious, Icons.Outlined.SkipPrevious),
        IconCatalogEntry("volume_up", "Volume Up", "Media", Icons.AutoMirrored.Filled.VolumeUp, Icons.AutoMirrored.Outlined.VolumeUp),
        IconCatalogEntry("volume_down", "Volume Down", "Media", Icons.AutoMirrored.Filled.VolumeDown, Icons.AutoMirrored.Outlined.VolumeDown),
        IconCatalogEntry("volume_off", "Mute", "Media", Icons.AutoMirrored.Filled.VolumeOff, Icons.AutoMirrored.Outlined.VolumeOff),
        IconCatalogEntry("tune", "Sliders", "Media", Icons.Filled.Tune, Icons.Outlined.Tune),
        IconCatalogEntry("equalizer", "Volume Panel", "Media", Icons.Filled.Equalizer, Icons.Outlined.Equalizer),
        IconCatalogEntry("speaker", "Media Output", "Media", Icons.Filled.Speaker, Icons.Outlined.Speaker),
        IconCatalogEntry("music_note", "Music", "Media", Icons.Filled.MusicNote, Icons.Outlined.MusicNote),
        IconCatalogEntry("clear_notifications", "Clear Notifications", "Media", Icons.Filled.NotificationsOff, Icons.Outlined.NotificationsOff),

        IconCatalogEntry("arrow_downward", "Page Down", "Scroll", Icons.Filled.ArrowDownward, Icons.Outlined.ArrowDownward),
        IconCatalogEntry("arrow_upward", "Page Up", "Scroll", Icons.Filled.ArrowUpward, Icons.Outlined.ArrowUpward),
        IconCatalogEntry("vertical_align_bottom", "Scroll Bottom", "Scroll", Icons.Filled.VerticalAlignBottom, Icons.Outlined.VerticalAlignBottom),
        IconCatalogEntry("vertical_align_top", "Scroll Top", "Scroll", Icons.Filled.VerticalAlignTop, Icons.Outlined.VerticalAlignTop),
        IconCatalogEntry("arrow_forward", "Forward", "Scroll", Icons.AutoMirrored.Filled.ArrowForward, Icons.AutoMirrored.Outlined.ArrowForward),

        IconCatalogEntry("info", "App Info", "Developer", Icons.Filled.Info, Icons.Outlined.Info),
        IconCatalogEntry("stop_circle", "Force Stop", "Developer", Icons.Filled.StopCircle, Icons.Outlined.StopCircle),
        IconCatalogEntry("code", "Developer", "Developer", Icons.Filled.Code, Icons.Outlined.Code),
        IconCatalogEntry("adb", "Debugging", "Developer", Icons.Filled.BugReport, Icons.Outlined.BugReport),
        IconCatalogEntry("speed", "Animation Speed", "Developer", Icons.Filled.Speed, Icons.Outlined.Speed),
        IconCatalogEntry("touch_app", "Show Taps", "Developer", Icons.Filled.TouchApp, Icons.Outlined.TouchApp),
        IconCatalogEntry("grid", "Layout Bounds", "Developer", Icons.Filled.GridOn, Icons.Outlined.GridOn),
        IconCatalogEntry("zoom_in", "Zoom", "Developer", Icons.Filled.ZoomIn, Icons.Outlined.ZoomIn),

        IconCatalogEntry("history", "Recent Apps", "Modules", Icons.Filled.History, Icons.Outlined.History),
        IconCatalogEntry("calendar", "Calendar", "Modules", Icons.Filled.Event, Icons.Outlined.Event),
        IconCatalogEntry("layers", "Current App", "Modules", Icons.Filled.Layers, Icons.Outlined.Layers),
        IconCatalogEntry("donut_large", "Ring", "Rings", Icons.Filled.DonutLarge, Icons.Outlined.DonutLarge),
        IconCatalogEntry("star", "Star", "Rings", Icons.Filled.Star, Icons.Outlined.StarOutline),
        IconCatalogEntry("favorite", "Heart", "Rings", Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder),
        IconCatalogEntry("bolt", "Bolt", "Rings", Icons.Filled.Bolt, Icons.Outlined.Bolt),
    )

    private val byKey = catalog.associateBy { it.key }
    private const val DOT_GRID = 11
    private val dotMaskCache = LruCache<String, BooleanArray>(64)

    fun resolve(key: String, outlined: Boolean = false): ImageVector {
        val entry = byKey[key] ?: byKey["star"]!!
        return if (outlined) entry.outlined else entry.filled
    }

    private fun getOrBuildDotMask(iconKey: String, outlined: Boolean): BooleanArray? {
        val cacheKey = "$iconKey|$outlined"
        dotMaskCache.get(cacheKey)?.let { return it }
        return runCatching {
            val sub = 3
            val bmpSize = DOT_GRID * sub
            val bmp = Bitmap.createBitmap(bmpSize, bmpSize, Bitmap.Config.ARGB_8888) ?: return null
            val offCanvas = Canvas(bmp)
            drawVectorGlyphInternal(
                canvas = offCanvas,
                iconKey = iconKey,
                cx = bmpSize * 0.5f,
                cy = bmpSize * 0.5f,
                radius = bmpSize * 0.46f,
                color = Color.WHITE,
                outlined = outlined,
            )
            val mask = BooleanArray(DOT_GRID * DOT_GRID)
            for (gy in 0 until DOT_GRID) {
                for (gx in 0 until DOT_GRID) {
                    var alphaSum = 0
                    for (sy in 0 until sub) {
                        for (sx in 0 until sub) {
                            alphaSum += Color.alpha(bmp.getPixel(gx * sub + sx, gy * sub + sy))
                        }
                    }
                    mask[gy * DOT_GRID + gx] = alphaSum >= 210
                }
            }
            bmp.recycle()
            dotMaskCache.put(cacheKey, mask)
            mask
        }.getOrNull()
    }

    /**
     * Crisp, authentic Sensu-style icon glyph renderer for the 60/120Hz Canvas Pie & Sliders.
     * Supports Nothing-style LED Dot-Matrix rendering when [dotMatrix] is true (`Dot` theme!).
     */
    fun drawOverlayGlyph(
        canvas: Canvas,
        iconKey: String,
        cx: Float,
        cy: Float,
        radius: Float,
        color: Int,
        outlined: Boolean,
        dotMatrix: Boolean = false,
    ) {
        if (dotMatrix) {
            val mask = getOrBuildDotMask(iconKey, outlined)
            if (mask != null) {
                val span = radius * 1.72f
                val cell = span / DOT_GRID
                val startX = cx - span * 0.5f + cell * 0.5f
                val startY = cy - span * 0.5f + cell * 0.5f
                val litR = (cell * 0.39f).coerceAtLeast(1.1f)
                val dimR = (cell * 0.16f).coerceAtLeast(0.6f)
                val litPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = color
                    style = Paint.Style.FILL
                }
                val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = color
                    alpha = (Color.alpha(color) * 0.13f).toInt().coerceIn(0, 40)
                    style = Paint.Style.FILL
                }
                for (gy in 0 until DOT_GRID) {
                    val py = startY + gy * cell
                    for (gx in 0 until DOT_GRID) {
                        val px = startX + gx * cell
                        if (mask[gy * DOT_GRID + gx]) {
                            canvas.drawCircle(px, py, litR, litPaint)
                        } else if ((gx + gy) % 2 == 0) {
                            canvas.drawCircle(px, py, dimR, dimPaint)
                        }
                    }
                }
                return
            }
        }
        drawVectorGlyphInternal(canvas, iconKey, cx, cy, radius, color, outlined)
    }

    private fun drawVectorGlyphInternal(
        canvas: Canvas,
        iconKey: String,
        cx: Float,
        cy: Float,
        radius: Float,
        color: Int,
        outlined: Boolean,
    ) {
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = (radius * 0.21f).coerceAtLeast(2.2f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = if (outlined) Paint.Style.STROKE else Paint.Style.FILL
            strokeWidth = stroke.strokeWidth
        }
        val r = radius * 0.82f
        val path = Path()

        when (iconKey) {
            "quick_settings" -> {
                // Custom vector Toggle Pill icon
                val pillRect = RectF(cx - r * 0.85f, cy - r * 0.45f, cx + r * 0.85f, cy + r * 0.45f)
                canvas.drawRoundRect(pillRect, r * 0.45f, r * 0.45f, stroke)
                val knobPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = color
                    style = Paint.Style.FILL
                }
                canvas.drawCircle(cx + r * 0.36f, cy, r * 0.24f, knobPaint)
            }
            "notifications", "clear_notifications" -> {
                // Crisp solid Bell icon
                path.moveTo(cx, cy - r * 0.78f)
                path.cubicTo(cx + r * 0.55f, cy - r * 0.72f, cx + r * 0.58f, cy - r * 0.1f, cx + r * 0.72f, cy + r * 0.42f)
                path.lineTo(cx - r * 0.72f, cy + r * 0.42f)
                path.cubicTo(cx - r * 0.58f, cy - r * 0.1f, cx - r * 0.55f, cy - r * 0.72f, cx, cy - r * 0.78f)
                path.close()
                canvas.drawPath(path, fill)
                canvas.drawCircle(cx, cy + r * 0.68f, r * 0.18f, fill)
                if (iconKey == "clear_notifications") {
                    canvas.drawLine(cx - r * 0.8f, cy - r * 0.8f, cx + r * 0.8f, cy + r * 0.8f, stroke)
                }
            }
            "back" -> {
                canvas.drawLine(cx + r * 0.72f, cy, cx - r * 0.68f, cy, stroke)
                path.moveTo(cx - r * 0.08f, cy - r * 0.6f)
                path.lineTo(cx - r * 0.72f, cy)
                path.lineTo(cx - r * 0.08f, cy + r * 0.6f)
                canvas.drawPath(path, stroke)
            }
            "home" -> {
                // Solid house with doorway cutout
                path.moveTo(cx, cy - r * 0.82f)
                path.lineTo(cx + r * 0.78f, cy - r * 0.12f)
                path.lineTo(cx + r * 0.78f, cy + r * 0.78f)
                path.lineTo(cx + r * 0.22f, cy + r * 0.78f)
                path.lineTo(cx + r * 0.22f, cy + r * 0.22f)
                path.lineTo(cx - r * 0.22f, cy + r * 0.22f)
                path.lineTo(cx - r * 0.22f, cy + r * 0.78f)
                path.lineTo(cx - r * 0.78f, cy + r * 0.78f)
                path.lineTo(cx - r * 0.78f, cy - r * 0.12f)
                path.close()
                canvas.drawPath(path, fill)
            }
            "recents" -> {
                // Custom vector Recents card + 2 side bars
                canvas.drawRoundRect(
                    RectF(cx - r * 0.82f, cy - r * 0.55f, cx + r * 0.18f, cy + r * 0.55f),
                    r * 0.18f,
                    r * 0.18f,
                    fill,
                )
                canvas.drawLine(cx + r * 0.45f, cy - r * 0.48f, cx + r * 0.45f, cy + r * 0.48f, stroke)
                canvas.drawLine(cx + r * 0.75f, cy - r * 0.36f, cx + r * 0.75f, cy + r * 0.36f, stroke)
            }
            "apps", "grid" -> {
                // Custom vector 3x3 9-dots App Grid icon
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = color
                    style = Paint.Style.FILL
                }
                val step = r * 0.56f
                val dr = r * 0.16f
                for (gx in -1..1) {
                    for (gy in -1..1) {
                        canvas.drawCircle(cx + gx * step, cy + gy * step, dr, dotPaint)
                    }
                }
            }
            "donut_large" -> {
                // Sensu's 4-segment Ring icon
                val rect = RectF(cx - r * 0.76f, cy - r * 0.76f, cx + r * 0.76f, cy + r * 0.76f)
                for (i in 0 until 4) {
                    canvas.drawArc(rect, i * 90f + 14f, 62f, false, stroke)
                }
            }
            "brightness", "brightness_auto", "brightness_low" -> {
                val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = color
                    style = Paint.Style.FILL
                }
                canvas.drawCircle(cx, cy, r * 0.38f, corePaint)
                for (i in 0 until 8) {
                    val a = Math.toRadians((i * 45).toDouble())
                    canvas.drawLine(
                        (cx + cos(a) * r * 0.58f).toFloat(),
                        (cy + sin(a) * r * 0.58f).toFloat(),
                        (cx + cos(a) * r * 0.84f).toFloat(),
                        (cy + sin(a) * r * 0.84f).toFloat(),
                        stroke,
                    )
                }
            }
            "volume_up", "volume_down", "volume_off", "speaker" -> {
                path.moveTo(cx - r * 0.72f, cy - r * 0.28f)
                path.lineTo(cx - r * 0.34f, cy - r * 0.28f)
                path.lineTo(cx + r * 0.12f, cy - r * 0.68f)
                path.lineTo(cx + r * 0.12f, cy + r * 0.68f)
                path.lineTo(cx - r * 0.34f, cy + r * 0.28f)
                path.lineTo(cx - r * 0.72f, cy + r * 0.28f)
                path.close()
                canvas.drawPath(path, fill)
                if (iconKey == "volume_off") {
                    canvas.drawLine(cx + r * 0.35f, cy - r * 0.35f, cx + r * 0.78f, cy + r * 0.35f, stroke)
                    canvas.drawLine(cx + r * 0.78f, cy - r * 0.35f, cx + r * 0.35f, cy + r * 0.35f, stroke)
                } else {
                    canvas.drawArc(RectF(cx + r * 0.02f, cy - r * 0.52f, cx + r * 0.72f, cy + r * 0.52f), -48f, 96f, false, stroke)
                }
            }
            "arrow_forward" -> {
                canvas.drawLine(cx - r * 0.72f, cy, cx + r * 0.68f, cy, stroke)
                path.moveTo(cx + r * 0.08f, cy - r * 0.6f)
                path.lineTo(cx + r * 0.72f, cy)
                path.lineTo(cx + r * 0.08f, cy + r * 0.6f)
                canvas.drawPath(path, stroke)
            }
            "arrow_upward", "vertical_align_top" -> {
                canvas.drawLine(cx, cy + r * 0.75f, cx, cy - r * 0.65f, stroke)
                path.moveTo(cx - r * 0.58f, cy - r * 0.05f)
                path.lineTo(cx, cy - r * 0.7f)
                path.lineTo(cx + r * 0.58f, cy - r * 0.05f)
                canvas.drawPath(path, stroke)
                if (iconKey == "vertical_align_top") {
                    canvas.drawLine(cx - r * 0.65f, cy - r * 0.88f, cx + r * 0.65f, cy - r * 0.88f, stroke)
                }
            }
            "arrow_downward", "vertical_align_bottom" -> {
                canvas.drawLine(cx, cy - r * 0.75f, cx, cy + r * 0.65f, stroke)
                path.moveTo(cx - r * 0.58f, cy + r * 0.05f)
                path.lineTo(cx, cy + r * 0.7f)
                path.lineTo(cx + r * 0.58f, cy + r * 0.05f)
                canvas.drawPath(path, stroke)
                if (iconKey == "vertical_align_bottom") {
                    canvas.drawLine(cx - r * 0.65f, cy + r * 0.88f, cx + r * 0.65f, cy + r * 0.88f, stroke)
                }
            }
            "screenshot" -> {
                val c = r * 0.72f
                val l = r * 0.38f
                canvas.drawLine(cx - c, cy - c, cx - c + l, cy - c, stroke)
                canvas.drawLine(cx - c, cy - c, cx - c, cy - c + l, stroke)
                canvas.drawLine(cx + c, cy - c, cx + c - l, cy - c, stroke)
                canvas.drawLine(cx + c, cy - c, cx + c, cy - c + l, stroke)
                canvas.drawLine(cx - c, cy + c, cx - c + l, cy + c, stroke)
                canvas.drawLine(cx - c, cy + c, cx - c, cy + c - l, stroke)
                canvas.drawLine(cx + c, cy + c, cx + c - l, cy + c, stroke)
                canvas.drawLine(cx + c, cy + c, cx + c, cy + c - l, stroke)
                canvas.drawCircle(cx, cy, r * 0.24f, fill)
            }
            "lock" -> {
                canvas.drawArc(RectF(cx - r * 0.42f, cy - r * 0.82f, cx + r * 0.42f, cy + r * 0.02f), 180f, 180f, false, stroke)
                canvas.drawRoundRect(RectF(cx - r * 0.62f, cy - r * 0.2f, cx + r * 0.62f, cy + r * 0.78f), r * 0.2f, r * 0.2f, fill)
            }
            "power" -> {
                canvas.drawArc(RectF(cx - r * 0.72f, cy - r * 0.65f, cx + r * 0.72f, cy + r * 0.79f), -55f, 290f, false, stroke)
                canvas.drawLine(cx, cy - r * 0.85f, cx, cy - r * 0.05f, stroke)
            }
            "flashlight", "bolt" -> {
                path.moveTo(cx + r * 0.12f, cy - r * 0.85f)
                path.lineTo(cx - r * 0.55f, cy + r * 0.06f)
                path.lineTo(cx + r * 0.02f, cy + r * 0.06f)
                path.lineTo(cx - r * 0.12f, cy + r * 0.85f)
                path.lineTo(cx + r * 0.55f, cy - r * 0.06f)
                path.lineTo(cx - r * 0.02f, cy - r * 0.06f)
                path.close()
                canvas.drawPath(path, fill)
            }
            "wifi", "wifi_settings", "hotspot" -> {
                canvas.drawArc(RectF(cx - r * 0.85f, cy - r * 0.55f, cx + r * 0.85f, cy + r * 1.15f), 215f, 110f, false, stroke)
                canvas.drawArc(RectF(cx - r * 0.52f, cy - r * 0.18f, cx + r * 0.52f, cy + r * 0.86f), 215f, 110f, false, stroke)
                canvas.drawCircle(cx, cy + r * 0.58f, r * 0.16f, fill)
            }
            "bluetooth" -> {
                path.moveTo(cx - r * 0.35f, cy - r * 0.4f)
                path.lineTo(cx + r * 0.38f, cy + r * 0.38f)
                path.lineTo(cx, cy + r * 0.8f)
                path.lineTo(cx, cy - r * 0.8f)
                path.lineTo(cx + r * 0.38f, cy - r * 0.38f)
                path.lineTo(cx - r * 0.35f, cy + r * 0.4f)
                canvas.drawPath(path, stroke)
            }
            "play_pause" -> {
                path.moveTo(cx - r * 0.45f, cy - r * 0.68f)
                path.lineTo(cx + r * 0.65f, cy)
                path.lineTo(cx - r * 0.45f, cy + r * 0.68f)
                path.close()
                canvas.drawPath(path, fill)
            }
            "skip_next" -> {
                path.moveTo(cx - r * 0.65f, cy - r * 0.6f)
                path.lineTo(cx + r * 0.25f, cy)
                path.lineTo(cx - r * 0.65f, cy + r * 0.6f)
                path.close()
                canvas.drawPath(path, fill)
                canvas.drawLine(cx + r * 0.5f, cy - r * 0.6f, cx + r * 0.5f, cy + r * 0.6f, stroke)
            }
            "skip_prev" -> {
                path.moveTo(cx + r * 0.65f, cy - r * 0.6f)
                path.lineTo(cx - r * 0.25f, cy)
                path.lineTo(cx + r * 0.65f, cy + r * 0.6f)
                path.close()
                canvas.drawPath(path, fill)
                canvas.drawLine(cx - r * 0.5f, cy - r * 0.6f, cx - r * 0.5f, cy + r * 0.6f, stroke)
            }
            "dark_mode", "nightlight" -> {
                canvas.drawArc(RectF(cx - r * 0.72f, cy - r * 0.72f, cx + r * 0.72f, cy + r * 0.72f), 40f, 260f, false, stroke)
            }
            "history", "timer" -> {
                canvas.drawCircle(cx, cy, r * 0.74f, stroke)
                canvas.drawLine(cx, cy - r * 0.42f, cx, cy, stroke)
                canvas.drawLine(cx, cy, cx + r * 0.34f, cy + r * 0.22f, stroke)
            }
            "calendar", "alarm" -> {
                canvas.drawRoundRect(RectF(cx - r * 0.72f, cy - r * 0.58f, cx + r * 0.72f, cy + r * 0.75f), r * 0.18f, r * 0.18f, stroke)
                canvas.drawLine(cx - r * 0.72f, cy - r * 0.15f, cx + r * 0.72f, cy - r * 0.15f, stroke)
            }
            "music_note" -> {
                canvas.drawCircle(cx - r * 0.22f, cy + r * 0.48f, r * 0.28f, fill)
                canvas.drawLine(cx + r * 0.05f, cy + r * 0.48f, cx + r * 0.05f, cy - r * 0.68f, stroke)
                canvas.drawLine(cx + r * 0.05f, cy - r * 0.68f, cx + r * 0.55f, cy - r * 0.48f, stroke)
            }
            "search", "zoom_in" -> {
                canvas.drawCircle(cx - r * 0.12f, cy - r * 0.12f, r * 0.52f, stroke)
                canvas.drawLine(cx + r * 0.26f, cy + r * 0.26f, cx + r * 0.78f, cy + r * 0.78f, stroke)
            }
            "tune", "equalizer" -> {
                canvas.drawLine(cx - r * 0.68f, cy - r * 0.38f, cx + r * 0.68f, cy - r * 0.38f, stroke)
                canvas.drawCircle(cx - r * 0.2f, cy - r * 0.38f, r * 0.2f, fill)
                canvas.drawLine(cx - r * 0.68f, cy + r * 0.38f, cx + r * 0.68f, cy + r * 0.38f, stroke)
                canvas.drawCircle(cx + r * 0.25f, cy + r * 0.38f, r * 0.2f, fill)
            }
            "battery", "battery_saver" -> {
                canvas.drawRoundRect(RectF(cx - r * 0.45f, cy - r * 0.65f, cx + r * 0.45f, cy + r * 0.78f), r * 0.16f, r * 0.16f, fill)
                canvas.drawRoundRect(RectF(cx - r * 0.2f, cy - r * 0.85f, cx + r * 0.2f, cy - r * 0.62f), r * 0.08f, r * 0.08f, fill)
            }
            "split_screen", "layers" -> {
                canvas.drawRoundRect(RectF(cx - r * 0.72f, cy - r * 0.7f, cx + r * 0.72f, cy - r * 0.1f), r * 0.16f, r * 0.16f, fill)
                canvas.drawRoundRect(RectF(cx - r * 0.72f, cy + r * 0.1f, cx + r * 0.72f, cy + r * 0.7f), r * 0.16f, r * 0.16f, fill)
            }
            "prev_app" -> {
                canvas.drawLine(cx - r * 0.7f, cy - r * 0.28f, cx + r * 0.6f, cy - r * 0.28f, stroke)
                canvas.drawLine(cx + r * 0.28f, cy - r * 0.58f, cx + r * 0.65f, cy - r * 0.28f, stroke)
                canvas.drawLine(cx + r * 0.7f, cy + r * 0.28f, cx - r * 0.6f, cy + r * 0.28f, stroke)
                canvas.drawLine(cx - r * 0.28f, cy + r * 0.58f, cx - r * 0.65f, cy + r * 0.28f, stroke)
            }
            "info" -> {
                canvas.drawCircle(cx, cy, r * 0.76f, stroke)
                canvas.drawLine(cx, cy - r * 0.08f, cx, cy + r * 0.42f, stroke)
                canvas.drawCircle(cx, cy - r * 0.36f, r * 0.12f, fill)
            }
            "close", "close_app", "stop_circle" -> {
                if (iconKey != "close") canvas.drawCircle(cx, cy, r * 0.76f, stroke)
                val d = if (iconKey == "close") r * 0.58f else r * 0.34f
                canvas.drawLine(cx - d, cy - d, cx + d, cy + d, stroke)
                canvas.drawLine(cx + d, cy - d, cx - d, cy + d, stroke)
            }
            else -> {
                canvas.drawCircle(cx, cy, r * 0.7f, stroke)
                canvas.drawCircle(cx, cy, r * 0.24f, fill)
            }
        }
    }
}

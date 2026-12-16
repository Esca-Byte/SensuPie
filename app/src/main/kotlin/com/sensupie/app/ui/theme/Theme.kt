package com.sensupie.app.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sensupie.app.data.ColorStylePreset
import com.sensupie.app.data.PieThemePreset
import com.sensupie.app.data.SensuSettings
import com.sensupie.app.data.ThemeModePref

data class PieVisualPalette(
    val sliceSurface: Int,
    val sliceSelected: Int,
    val iconNormal: Int,
    val iconSelected: Int,
    val outline: Int,
    val centerBg: Int,
    val centerText: Int,
    val dimScrim: Int,
    val sliderTrack: Int,
    val sliderFill: Int,
    val sliderIconOnFill: Int,
    val backing: Int = 0,
)

object PiePaletteResolver {
    fun resolve(settings: SensuSettings, systemDark: Boolean, dynamicPrimaryArgb: Int?): PieVisualPalette {
        val isDark = when (settings.appThemeMode) {
            ThemeModePref.DARK -> true
            ThemeModePref.LIGHT -> false
            ThemeModePref.SYSTEM -> systemDark
        }
        val baseAccent = when {
            settings.dynamicWallpaperColors && dynamicPrimaryArgb != null -> dynamicPrimaryArgb
            settings.colorStyle == ColorStylePreset.TONAL -> settings.appPalette.primaryArgb.toInt()
            else -> settings.customAccentArgb.toInt()
        }

        val dimAlpha = ((settings.dimBehindPercent / 100f) * 255).toInt().coerceIn(0, 220)
        val dimColor = android.graphics.Color.argb(dimAlpha, 18, 24, 34)

        return when (settings.themePreset) {
            // Colors below are taken from Sensu 0.1.3's theme classes (hard-coded ARGB constants).
            PieThemePreset.NOIR -> PieVisualPalette(
                sliceSurface = 0xFF141414.toInt(),
                sliceSelected = 0xFFF2F2F2.toInt(),
                iconNormal = 0xFFEDEDED.toInt(),
                iconSelected = 0xFF141414.toInt(),
                outline = android.graphics.Color.argb(76, 255, 255, 255),
                centerBg = 0xFF0A0A0A.toInt(),
                centerText = 0xFFEDEDED.toInt(),
                dimScrim = dimColor,
                sliderTrack = 0xFF141414.toInt(),
                sliderFill = 0xFFF2F2F2.toInt(),
                sliderIconOnFill = 0xFF141414.toInt(),
            )
            PieThemePreset.DOT -> {
                val red = 0xFFD71921.toInt()
                PieVisualPalette(
                    sliceSurface = if (isDark) 0xFF1F1F1F.toInt() else 0xFFF2F2F2.toInt(),
                    sliceSelected = red,
                    iconNormal = if (isDark) 0xFFF2F2F2.toInt() else android.graphics.Color.BLACK,
                    iconSelected = android.graphics.Color.WHITE,
                    outline = android.graphics.Color.argb(if (isDark) 41 else 31, if (isDark) 255 else 0, if (isDark) 255 else 0, if (isDark) 255 else 0),
                    centerBg = if (isDark) 0xFF1F1F1F.toInt() else 0xFFF2F2F2.toInt(),
                    centerText = if (isDark) 0xFFF2F2F2.toInt() else android.graphics.Color.BLACK,
                    dimScrim = dimColor,
                    sliderTrack = if (isDark) 0xFF1F1F1F.toInt() else 0xFFD4D4D4.toInt(),
                    sliderFill = red,
                    sliderIconOnFill = android.graphics.Color.WHITE,
                )
            }
            PieThemePreset.RETRO -> {
                val ink = if (isDark) 0xFFF1E7D6.toInt() else 0xFF2B2622.toInt()
                val salmon = 0xFFFFB4A6.toInt()
                PieVisualPalette(
                    sliceSurface = if (isDark) 0xFF2E2924.toInt() else 0xFFF4ECDD.toInt(),
                    sliceSelected = salmon,
                    iconNormal = ink,
                    iconSelected = 0xFF2B2622.toInt(),
                    outline = ink,
                    centerBg = if (isDark) 0xFF2E2924.toInt() else 0xFFF4ECDD.toInt(),
                    centerText = ink,
                    dimScrim = dimColor,
                    sliderTrack = if (isDark) 0xFF2E2924.toInt() else 0xFFF4ECDD.toInt(),
                    sliderFill = salmon,
                    sliderIconOnFill = 0xFF2B2622.toInt(),
                    backing = if (isDark) 0xFF15110C.toInt() else 0xFFD2C2A8.toInt(),
                )
            }
            PieThemePreset.GLASS -> {
                // Slice tint: white at alpha 1.3*(0.55t+0.3) light / 1.3*(0.3t+0.05) dark with t = 0.65.
                val t = 0.65f
                val a = if (isDark) 1.3f * (0.3f * t + 0.05f) else 1.3f * (0.55f * t + 0.3f)
                PieVisualPalette(
                    sliceSurface = android.graphics.Color.argb((a.coerceIn(0f, 1f) * 255).toInt(), 255, 255, 255),
                    sliceSelected = withAlpha(baseAccent, (0.7f * (if (isDark) 0.3f * t + 0.05f else 0.55f * t + 0.3f) * 255 * 1.6f).toInt().coerceIn(150, 235)),
                    iconNormal = if (isDark) android.graphics.Color.WHITE else android.graphics.Color.rgb(22, 32, 50),
                    iconSelected = contrastOn(baseAccent),
                    outline = android.graphics.Color.argb(if (isDark) 128 else 200, 255, 255, 255),
                    centerBg = android.graphics.Color.argb((a.coerceIn(0f, 1f) * 255).toInt(), 255, 255, 255),
                    centerText = if (isDark) android.graphics.Color.WHITE else android.graphics.Color.rgb(22, 32, 50),
                    dimScrim = dimColor,
                    sliderTrack = android.graphics.Color.argb((a.coerceIn(0f, 1f) * 255).toInt(), 255, 255, 255),
                    sliderFill = withAlpha(baseAccent, 235),
                    sliderIconOnFill = contrastOn(baseAccent),
                )
            }            else -> {
                // EXPRESSIVE & MONOLITH — Crisp white slices in light mode + deep Ocean blue active slice
                when (settings.colorStyle) {
                    ColorStylePreset.AMOLED -> PieVisualPalette(
                        sliceSurface = android.graphics.Color.rgb(6, 6, 8),
                        sliceSelected = baseAccent,
                        iconNormal = android.graphics.Color.rgb(238, 240, 245),
                        iconSelected = contrastOn(baseAccent),
                        outline = android.graphics.Color.argb(75, 255, 255, 255),
                        centerBg = android.graphics.Color.BLACK,
                        centerText = android.graphics.Color.WHITE,
                        dimScrim = dimColor,
                        sliderTrack = android.graphics.Color.rgb(22, 22, 26),
                        sliderFill = baseAccent,
                        sliderIconOnFill = contrastOn(baseAccent),
                    )
                    ColorStylePreset.DARK -> PieVisualPalette(
                        sliceSurface = android.graphics.Color.rgb(30, 34, 42),
                        sliceSelected = baseAccent,
                        iconNormal = android.graphics.Color.rgb(238, 242, 248),
                        iconSelected = contrastOn(baseAccent),
                        outline = android.graphics.Color.argb(55, 255, 255, 255),
                        centerBg = android.graphics.Color.rgb(24, 27, 34),
                        centerText = android.graphics.Color.WHITE,
                        dimScrim = dimColor,
                        sliderTrack = android.graphics.Color.rgb(44, 48, 58),
                        sliderFill = baseAccent,
                        sliderIconOnFill = contrastOn(baseAccent),
                    )
                    else -> PieVisualPalette(
                        sliceSurface = if (isDark) android.graphics.Color.rgb(44, 52, 66) else android.graphics.Color.WHITE,
                        sliceSelected = if (isDark) lighten(baseAccent, 0.2f) else baseAccent,
                        iconNormal = if (isDark) android.graphics.Color.rgb(236, 240, 248) else android.graphics.Color.rgb(26, 34, 46),
                        iconSelected = contrastOn(baseAccent),
                        outline = if (isDark) android.graphics.Color.argb(45, 255, 255, 255) else android.graphics.Color.argb(28, 20, 35, 60),
                        centerBg = if (isDark) android.graphics.Color.rgb(26, 30, 38) else android.graphics.Color.WHITE,
                        centerText = if (isDark) android.graphics.Color.WHITE else android.graphics.Color.rgb(24, 30, 40),
                        dimScrim = dimColor,
                        sliderTrack = if (isDark) android.graphics.Color.rgb(60, 70, 86) else android.graphics.Color.WHITE,
                        sliderFill = if (isDark) lighten(baseAccent, 0.2f) else baseAccent,
                        sliderIconOnFill = contrastOn(if (isDark) lighten(baseAccent, 0.2f) else baseAccent),
                    )
                }
            }
        }
    }

    private fun lighten(argb: Int, f: Float): Int = android.graphics.Color.rgb(
        (android.graphics.Color.red(argb) + (255 - android.graphics.Color.red(argb)) * f).toInt(),
        (android.graphics.Color.green(argb) + (255 - android.graphics.Color.green(argb)) * f).toInt(),
        (android.graphics.Color.blue(argb) + (255 - android.graphics.Color.blue(argb)) * f).toInt(),
    )

    private fun withAlpha(argb: Int, alpha: Int): Int =
        android.graphics.Color.argb(
            alpha.coerceIn(0, 255),
            android.graphics.Color.red(argb),
            android.graphics.Color.green(argb),
            android.graphics.Color.blue(argb),
        )

    private fun contrastOn(argb: Int): Int {
        val lum = Color(argb).luminance()
        return if (lum > 0.52f) android.graphics.Color.rgb(18, 22, 30) else android.graphics.Color.WHITE
    }
}

@Composable
fun SensuPieTheme(
    settings: SensuSettings,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (settings.appThemeMode) {
        ThemeModePref.DARK -> true
        ThemeModePref.LIGHT -> false
        ThemeModePref.SYSTEM -> systemDark
    }

    val colorScheme: ColorScheme = if (settings.dynamicWallpaperColors) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        val primary = Color(settings.appPalette.primaryArgb)
        val onPrimary = if (primary.luminance() > 0.5f) Color(0xFF101824) else Color.White
        if (darkTheme) {
            darkColorScheme(
                primary = Color(0xFF96C4FA),
                onPrimary = Color(0xFF06305F),
                primaryContainer = Color(0xFF1F4572),
                onPrimaryContainer = Color(0xFFD6E6FF),
                secondaryContainer = Color(0xFF233246),
                onSecondaryContainer = Color(0xFFD6E5F8),
                background = Color(0xFF0E141C),
                surface = Color(0xFF161E29),
                surfaceContainer = Color(0xFF1B2533),
                surfaceVariant = Color(0xFF232F40),
                onSurface = Color(0xFFEAF0F8),
                onSurfaceVariant = Color(0xFF9FB0C6),
            )
        } else {
            // Exact Sensu Ocean / M3 Expressive light palette for Material 3 Expressive!
            lightColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = Color(0xFFD2E4FC),
                onPrimaryContainer = Color(0xFF0D2847),
                secondary = primary,
                secondaryContainer = Color(0xFFDCE9FA),
                onSecondaryContainer = Color(0xFF132C4A),
                tertiaryContainer = Color(0xFFF3DEF8),
                onTertiaryContainer = Color(0xFF4A2559),
                background = Color(0xFFEBF2FA),
                onBackground = Color(0xFF111924),
                surface = Color(0xFFF8FBFF),
                onSurface = Color(0xFF111924),
                surfaceVariant = Color(0xFFDCE7F5),
                onSurfaceVariant = Color(0xFF4B5B70),
                surfaceContainer = Color(0xFFE2ECF9),
                outlineVariant = Color(0xFFC8D7EA),
            )
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content,
    )
}

/**
 * Material 3 Expressive segmented card shape: outer items have 24.dp rounded corners,
 * inner neighbours share crisp 6.dp subtle corners separated by a 2.dp gap.
 */
fun segmentedCardShape(index: Int, total: Int): RoundedCornerShape {
    val outer = 24.dp
    val inner = 6.dp
    return when {
        total <= 1 -> RoundedCornerShape(outer)
        index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
        index == total - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
        else -> RoundedCornerShape(inner)
    }
}

@Composable
fun SensuTonalIconBadge(
    icon: ImageVector,
    selected: Boolean = false,
    size: Dp = 42.dp,
) {
    Surface(
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(size * 0.52f),
            )
        }
    }
}

@Composable
fun SensuSectionHeader(
    title: String,
    trailing: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Thick Material 3 Expressive Pill Slider with vertical bar thumb `|` and end stop dot `•`
 * matching Screenshots 5, 6, 10, and 11!
 */
@Composable
fun SensuThickSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    enabled: Boolean = true,
    onChange: (Float) -> Unit,
) {
    val fraction = ((value - range.start) / (range.endInclusive - range.start).coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
    val activeColor = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            Text(valueText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .pointerInput(enabled, range) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { offset ->
                        val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onChange(range.start + f * (range.endInclusive - range.start))
                    }
                }
                .pointerInput(enabled, range) {
                    if (!enabled) return@pointerInput
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val f = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onChange(range.start + f * (range.endInclusive - range.start))
                    }
                }
        ) {
            val trackH = 14.dp.toPx()
            val cy = size.height / 2f
            val gap = 6.dp.toPx()
            val thumbX = (fraction * size.width).coerceIn(8.dp.toPx(), size.width - 8.dp.toPx())

            // Active left pill segment
            val leftW = (thumbX - gap).coerceAtLeast(trackH)
            if (fraction > 0.01f) {
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(0f, cy - trackH / 2f),
                    size = Size(leftW.coerceAtMost(thumbX - gap / 2f), trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
                )
            }

            // Inactive right pill segment
            val rightStart = (thumbX + gap).coerceAtMost(size.width)
            if (size.width - rightStart > 4.dp.toPx()) {
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(rightStart, cy - trackH / 2f),
                    size = Size(size.width - rightStart, trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
                )
                // End stop dot
                drawCircle(
                    color = activeColor,
                    radius = 2.5.dp.toPx(),
                    center = Offset(size.width - 8.dp.toPx(), cy),
                )
            }

            // Vertical pill bar thumb `|`
            val thumbW = 4.dp.toPx()
            val thumbH = 24.dp.toPx()
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(thumbX - thumbW / 2f, cy - thumbH / 2f),
                size = Size(thumbW, thumbH),
                cornerRadius = CornerRadius(thumbW / 2f, thumbW / 2f),
            )
        }
    }
}

@Composable
fun SegmentedChoicePills(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            Surface(
                shape = CircleShape,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .clip(CircleShape)
                    .clickable { onSelect(idx) },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

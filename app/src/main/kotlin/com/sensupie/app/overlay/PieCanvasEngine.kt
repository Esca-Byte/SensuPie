package com.sensupie.app.overlay

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.BatteryManager
import com.sensupie.app.controls.PieActionExecutor
import com.sensupie.app.data.CenterWidgetKind
import com.sensupie.app.data.HandleColorMode
import com.sensupie.app.data.HandleShape
import com.sensupie.app.data.OpenMotionStyle
import com.sensupie.app.data.PieItemKind
import com.sensupie.app.data.PieSliceItem
import com.sensupie.app.data.PieStateRepository
import com.sensupie.app.data.PieThemePreset
import com.sensupie.app.data.SensuSettings
import com.sensupie.app.data.SingleHandleConfig
import com.sensupie.app.data.SliderKind
import com.sensupie.app.ui.theme.PieIcons
import com.sensupie.app.ui.theme.PiePaletteResolver
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

enum class PieAnchorSide {
    LEFT,
    RIGHT,
    BOTTOM_CENTER,
    BOTTOM_LEFT_CORNER,
    BOTTOM_RIGHT_CORNER,
}

enum class ActiveZone {
    CENTER_CANCEL,
    MAIN_SLICE,
    OUTER_RING,
    SUB_RING,
    SLIDER_BAND,
}

data class HitTestResult(
    val zone: ActiveZone,
    val index: Int = -1,
    val angleNormalized: Float = 0.5f,
)

object PieCanvasEngine {

    fun computeArcSpan(isLeftEdge: Boolean, count: Int, fillEdge: Boolean): Pair<Float, Float> {
        return computeArcSpanForSide(
            side = if (isLeftEdge) PieAnchorSide.LEFT else PieAnchorSide.RIGHT,
            count = count,
            fillEdge = fillEdge,
        )
    }

    /**
     * Note on Android Canvas angles:
     * 0Â° = Right (+X), 90Â° = Down (+Y), 180Â° = Left (-X), 270Â° / -90Â° = Up (-Y).
     * To match Sensu's top-to-bottom slice order (Slice 0 = Quick Settings at TOP, Slice N-1 = Apps at BOTTOM):
     * - LEFT edge: starts at -sweep/2 (Top) and sweeps +sweep clockwise to +sweep/2 (Bottom).
     * - RIGHT edge: starts at 270Â° - ... wait: Top on Right edge is 270Â° (-90Â°), Left is 180Â°, Bottom is 90Â°!
     *   So on RIGHT edge, Top-to-Bottom goes COUNTER-CLOCKWISE from (180Â° + sweep/2) [Top-left] down through 180Â° to (180Â° - sweep/2) [Bottom-left]!
     */
    fun computeArcSpanForSide(side: PieAnchorSide, count: Int, fillEdge: Boolean): Pair<Float, Float> {
        val safeCount = count.coerceAtLeast(1)
        val totalSweep = when (side) {
            PieAnchorSide.BOTTOM_LEFT_CORNER, PieAnchorSide.BOTTOM_RIGHT_CORNER -> 88f
            else -> if (fillEdge) 174f else (safeCount * 28.5f).coerceIn(78f, 170f)
        }
        return when (side) {
            PieAnchorSide.LEFT -> Pair(-totalSweep / 2f, totalSweep)
            PieAnchorSide.RIGHT -> Pair(180f - totalSweep / 2f, totalSweep)
            PieAnchorSide.BOTTOM_CENTER -> Pair(270f - totalSweep / 2f, totalSweep)
            PieAnchorSide.BOTTOM_LEFT_CORNER -> Pair(-88f, totalSweep)
            PieAnchorSide.BOTTOM_RIGHT_CORNER -> Pair(182f, totalSweep)
        }
    }

    /**
     * Maps slice index `0..count-1` so index 0 is ALWAYS visually at the TOP (or LEFT on bottom-center)
     * on BOTH Left and Right screen edges.
     */
    fun sliceVisualIndexOrder(side: PieAnchorSide, rawSlot: Int, count: Int): Int {
        return if (side == PieAnchorSide.RIGHT) {
            (count - 1 - rawSlot).coerceIn(0, (count - 1).coerceAtLeast(0))
        } else {
            rawSlot.coerceIn(0, (count - 1).coerceAtLeast(0))
        }
    }

    fun activeSliders(settings: SensuSettings): List<SliderKind> =
        listOf(settings.upperSlider, settings.middleSlider, settings.lowerSlider)
            .filter { it != SliderKind.OFF }

    private fun normalizeAngleForSide(rawDeg: Float, side: PieAnchorSide): Float {
        var deg = rawDeg
        when (side) {
            PieAnchorSide.LEFT, PieAnchorSide.BOTTOM_LEFT_CORNER -> {
                if (deg > 180f) deg -= 360f
            }
            PieAnchorSide.RIGHT, PieAnchorSide.BOTTOM_CENTER, PieAnchorSide.BOTTOM_RIGHT_CORNER -> {
                if (deg < 0f) deg += 360f
            }
        }
        return deg
    }

    fun hitTest(
        anchorX: Float,
        anchorY: Float,
        touchX: Float,
        touchY: Float,
        side: PieAnchorSide,
        density: Float,
        settings: SensuSettings,
        subRingItems: List<PieSliceItem>?,
        expandedParentAngleDeg: Float? = null,
    ): HitTestResult {
        val dx = touchX - anchorX
        val dy = touchY - anchorY
        val dist = hypot(dx, dy)

        val outerR = settings.pieRadiusDp * density
        val innerR = outerR * (settings.centerHolePercent / 100f)
        if (dist < innerR * 0.82f) {
            return HitTestResult(ActiveZone.CENTER_CANCEL)
        }

        val rawDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
        val angleDeg = normalizeAngleForSide(rawDeg, side)

        val outerRingW = if (settings.outerRingEnabled && settings.outerRingItems.isNotEmpty()) 44f * density else 0f
        val subRingW = if (!subRingItems.isNullOrEmpty()) 68f * density else 0f
        val bandW = settings.sliderBandThicknessDp * density

        // 1. Sub-ring (Rings / Smart Modules / Rings-in-Rings fan-out)
        if (!subRingItems.isNullOrEmpty() && dist >= outerR * 0.94f && dist < outerR + subRingW + 52f * density) {
            val (srStart, srSweep) = computeSubRingSpan(side, subRingItems.size, expandedParentAngleDeg, settings.fillTheEdge)
            val slot = angleToSlot(angleDeg, srStart, srSweep, subRingItems.size)
            val idx = if (slot >= 0) sliceVisualIndexOrder(side, slot, subRingItems.size) else -1
            return if (idx >= 0) HitTestResult(ActiveZone.SUB_RING, idx) else HitTestResult(ActiveZone.CENTER_CANCEL)
        }

        // 2. Outer Ring (Pro buttons standing around the slices)
        if (subRingItems.isNullOrEmpty() && outerRingW > 0f && dist >= outerR && dist < outerR + outerRingW) {
            val (orStart, orSweep) = computeArcSpanForSide(side, settings.outerRingItems.size, settings.fillTheEdge)
            val slot = angleToSlot(angleDeg, orStart, orSweep, settings.outerRingItems.size)
            val idx = if (slot >= 0) sliceVisualIndexOrder(side, slot, settings.outerRingItems.size) else -1
            return if (idx >= 0) HitTestResult(ActiveZone.OUTER_RING, idx) else HitTestResult(ActiveZone.CENTER_CANCEL)
        }

        // 3. Split-Arc Perimeter Sliders
        val sliders = activeSliders(settings)
        val sliderInnerR = outerR + (if (subRingItems.isNullOrEmpty()) (if (outerRingW > 0f) outerRingW + 8f * density else 0f) else subRingW) + 2f * density
        val sliderOuterR = sliderInnerR + bandW + 40f * density
        if (subRingItems.isNullOrEmpty() && sliders.isNotEmpty() && dist in sliderInnerR..sliderOuterR) {
            val (arcStart, arcSweep) = computeArcSpanForSide(side, settings.slices.size.coerceAtLeast(4), settings.fillTheEdge)
            if (angleDeg in (arcStart - 18f)..(arcStart + arcSweep + 18f)) {
                val segSweep = arcSweep / sliders.size
                val rawSlot = (((angleDeg - arcStart) / segSweep).toInt()).coerceIn(0, sliders.lastIndex)
                val bIdx = sliceVisualIndexOrder(side, rawSlot, sliders.size)
                val segStart = arcStart + rawSlot * segSweep
                val localNorm = ((angleDeg - segStart) / segSweep).coerceIn(0f, 1f)
                val oriented = if (side == PieAnchorSide.LEFT || side == PieAnchorSide.BOTTOM_LEFT_CORNER) 1f - localNorm else localNorm
                return HitTestResult(ActiveZone.SLIDER_BAND, bIdx, oriented)
            }
        }

        // 4. Main Pie Slices
        if (settings.slices.isNotEmpty() && dist <= outerR + 18f * density) {
            val (startDeg, sweepDeg) = computeArcSpanForSide(side, settings.slices.size, settings.fillTheEdge)
            val slot = angleToSlot(angleDeg, startDeg, sweepDeg, settings.slices.size)
            val idx = if (slot >= 0) sliceVisualIndexOrder(side, slot, settings.slices.size) else -1
            if (idx >= 0) return HitTestResult(ActiveZone.MAIN_SLICE, idx)
        }

        return HitTestResult(ActiveZone.CENTER_CANCEL)
    }

    private fun computeSubRingSpan(
        side: PieAnchorSide,
        count: Int,
        parentAngleDeg: Float?,
        fillEdge: Boolean,
    ): Pair<Float, Float> {
        val (fullStart, fullSweep) = computeArcSpanForSide(side, count.coerceAtLeast(4), fillEdge)
        val desiredSweep = (count * 25f).coerceIn(52f, fullSweep)
        if (parentAngleDeg == null) return Pair(fullStart, fullSweep)
        val centeredStart = (parentAngleDeg - desiredSweep / 2f)
            .coerceIn(fullStart - 8f, (fullStart + fullSweep - desiredSweep + 8f).coerceAtLeast(fullStart - 8f))
        return Pair(centeredStart, desiredSweep)
    }

    private fun angleToSlot(angleDeg: Float, startDeg: Float, sweepDeg: Float, count: Int): Int {
        if (count <= 0) return -1
        val margin = 24f
        if (angleDeg < startDeg - margin || angleDeg > startDeg + sweepDeg + margin) return -1
        val clamped = angleDeg.coerceIn(startDeg, startDeg + sweepDeg - 0.01f)
        val step = sweepDeg / count
        return ((clamped - startDeg) / step).toInt().coerceIn(0, count - 1)
    }

    fun drawPie(
        canvas: Canvas,
        context: Context,
        anchorX: Float,
        anchorY: Float,
        side: PieAnchorSide,
        density: Float,
        settings: SensuSettings,
        systemDark: Boolean,
        openProgress: Float,
        activeZone: ActiveZone,
        selectedIndex: Int,
        holdProgress: Float,
        holdTriggered: Boolean,
        subRingItems: List<PieSliceItem>?,
        expandedParentAngleDeg: Float? = null,
        sliderLevels: List<Float>,
        drawBackdropDim: Boolean = true,
        sliceHoverAmounts: FloatArray? = null,
        subRingOpenProgress: Float = 1f,
    ) {
        val palette = PiePaletteResolver.resolve(settings, systemDark, null)
        val baseOuterR = settings.pieRadiusDp * density
        val baseInnerR = baseOuterR * (settings.centerHolePercent / 100f)

        // 0. Atmospheric Full-Screen Scrim + Soft Radial Anchor Halo
        if (drawBackdropDim && settings.dimBehindPercent > 0) {
            val dimPaint = Paint().apply {
                color = palette.dimScrim
                alpha = (Color.alpha(palette.dimScrim) * openProgress.coerceIn(0f, 1f)).toInt().coerceIn(0, 225)
            }
            canvas.drawRect(0f, 0f, canvas.width.toFloat(), canvas.height.toFloat(), dimPaint)
        }

        val haloRadius = (baseOuterR * 1.65f).coerceAtLeast(60f)
        if (openProgress > 0.05f) {
            val haloAlpha = (95 * openProgress.coerceIn(0f, 1f)).toInt().coerceIn(0, 110)
            val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    anchorX,
                    anchorY,
                    haloRadius,
                    intArrayOf(
                        Color.argb(haloAlpha, 42, 54, 72),
                        Color.argb((haloAlpha * 0.45f).toInt(), 64, 78, 98),
                        Color.TRANSPARENT,
                    ),
                    floatArrayOf(0f, 0.58f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawCircle(anchorX, anchorY, haloRadius, haloPaint)
        }

        val isMonolith = settings.themePreset == PieThemePreset.MONOLITH
        val isRetro = settings.themePreset == PieThemePreset.RETRO
        val isGlass = settings.themePreset == PieThemePreset.GLASS
        val isDot = settings.themePreset == PieThemePreset.DOT
        val retroOffsetPx = 4f * density
        val halfGapPx = if (isMonolith) 0.6f * density else (settings.sliceGapDp * 0.55f * density).coerceAtLeast(1.8f * density)
        val cornerRadiusPx = if (isMonolith) 2f * density else (settings.cornerRoundnessDp * density)

        // 1. Center Hub (Clock / Date / Battery / Alerts)
        drawCenterHub(
            canvas = canvas,
            context = context,
            anchorX = anchorX,
            anchorY = anchorY,
            innerR = (baseInnerR - 5f * density) * openProgress.coerceIn(0f, 1.05f),
            density = density,
            settings = settings,
            palette = palette,
        )

        if (isRetro && palette.backing != 0 && settings.slices.isNotEmpty() && openProgress > 0.05f) {
            val (bs, bsw) = computeArcSpanForSide(side, settings.slices.size, settings.fillTheEdge)
            val pad = 7f * density
            val bp = buildFilletedSectorPath(
                anchorX, anchorY, (baseInnerR - pad).coerceAtLeast(8f * density), baseOuterR + pad,
                bs - 2.5f, bsw + 5f, 0f, 16f * density, 16f * density, 12f * density, 12f * density,
            )
            val bAlpha = openProgress.coerceIn(0f, 1f)
            canvas.drawPath(bp, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlphaMul(palette.backing, bAlpha); style = Paint.Style.FILL })
            canvas.drawPath(bp, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlphaMul(palette.outline, bAlpha); style = Paint.Style.STROKE
                strokeWidth = settings.outlineWidthDp * density; strokeJoin = Paint.Join.ROUND
            })
        }

        // 2. Main Plush Constant-Gap Rounded Pie Slices with 120Hz Hover Expansion!
        val slices = settings.slices
        val subRingVisible = !subRingItems.isNullOrEmpty() && subRingOpenProgress > 0.02f
        if (slices.isNotEmpty()) {
            val (startDeg, totalSweep) = computeArcSpanForSide(side, slices.size, settings.fillTheEdge)
            val n = slices.size
            val weights = FloatArray(n) { s ->
                val vi = sliceVisualIndexOrder(side, s, n)
                val h = sliceHoverAmounts?.getOrNull(vi)
                    ?: if (activeZone == ActiveZone.MAIN_SLICE && selectedIndex == vi) 1f else 0f
                1f + 0.34f * h.coerceIn(0f, 1f)
            }
            val weightSum = weights.sum().coerceAtLeast(0.01f)
            val arcMid = startDeg + totalSweep / 2f
            var cumulative = 0f

            for (slot in slices.indices) {
                val i = sliceVisualIndexOrder(side, slot, n)
                val slotStart = startDeg + totalSweep * (cumulative / weightSum)
                val slotSweep = totalSweep * (weights[slot] / weightSum)
                cumulative += weights[slot]

                val itemProgress = sliceMotionFactor(settings.motionStyle, openProgress, i, n)
                if (itemProgress <= 0.02f) continue

                val hover = sliceHoverAmounts?.getOrNull(i)
                    ?: if (activeZone == ActiveZone.MAIN_SLICE && selectedIndex == i) 1f else 0f

                val ip = itemProgress.coerceIn(0f, 1.1f)
                val ip1 = ip.coerceIn(0f, 1f)
                var radiusScale = 1f
                var sweepScale = 1f
                var sweepAnchor = 0.5f
                var angleShift = 0f
                when (settings.motionStyle) {
                    OpenMotionStyle.FAN -> {
                        radiusScale = 0.35f + 0.65f * ip
                        angleShift = (arcMid - (slotStart + slotSweep / 2f)) * (1f - ip1)
                    }
                    OpenMotionStyle.RIPPLE -> radiusScale = 0.55f + 0.45f * ip
                    OpenMotionStyle.CASCADE -> radiusScale = 0.72f + 0.28f * ip
                    OpenMotionStyle.FLIP -> sweepScale = ip1.coerceAtLeast(0.1f)
                    OpenMotionStyle.GATHER -> radiusScale = 1.32f - 0.32f * ip
                    OpenMotionStyle.SWEEP -> {
                        sweepScale = ip1.coerceAtLeast(0.08f)
                        sweepAnchor = 0f
                    }
                    OpenMotionStyle.INSTANT -> Unit
                }
                val alphaMul = if (settings.motionStyle == OpenMotionStyle.INSTANT) 1f else (ip1 * 1.7f).coerceIn(0f, 1f)

                // Selected slice grows ANGULARLY (neighbours glide aside); only a 2dp radial lift keeps the slider moat uniform.
                val innerR = baseInnerR * (0.6f + 0.4f * radiusScale.coerceAtMost(1f))
                val outerR = baseOuterR * radiusScale + 2f * density * hover
                val segSweep = slotSweep * sweepScale
                val segStart = slotStart + angleShift + (slotSweep - segSweep) * sweepAnchor

                val blendedFill = withAlphaMul(blendArgb(palette.sliceSurface, palette.sliceSelected, hover.coerceIn(0f, 1f)), alphaMul)
                val blendedIcon = withAlphaMul(blendArgb(palette.iconNormal, palette.iconSelected, hover.coerceIn(0f, 1f)), alphaMul)

                drawConstantGapRoundedWedge(
                    canvas = canvas,
                    cx = anchorX,
                    cy = anchorY,
                    innerR = innerR,
                    outerR = outerR,
                    startDeg = segStart,
                    sweepDeg = segSweep,
                    halfGapPx = halfGapPx,
                    cornerPx = cornerRadiusPx,
                    fillColor = blendedFill,
                    outlineColor = palette.outline,
                    outlineWidthPx = settings.outlineWidthDp * density,
                    bevel = settings.bevelEnabled,
                    shadowAlpha = if (isRetro) 0 else (((settings.shadowStrengthPercent / 100f) * 58) * (1f + 0.35f * hover) * alphaMul).toInt(),
                    hardOffsetPx = if (isRetro) retroOffsetPx * alphaMul else 0f,
                    hardColor = withAlphaMul(palette.outline, alphaMul),
                    frostedGlass = isGlass,
                )

                val midRad = Math.toRadians((segStart + segSweep / 2.0))
                val midR = (innerR + outerR) * 0.52f
                val ix = (anchorX + cos(midRad) * midR).toFloat()
                val iy = (anchorY + sin(midRad) * midR).toFloat()

                val slice = slices[i]
                val effectiveSlice = if (hover > 0.5f && holdTriggered && slice.holdItem != null) slice.holdItem else slice
                val iconRadPx = (settings.iconSizeDp * 0.50f * density) * itemProgress.coerceIn(0f, 1.05f) * (1f + 0.08f * hover)

                drawToggleActiveBadge(
                    canvas = canvas,
                    context = context,
                    slice = effectiveSlice,
                    ix = ix,
                    iy = iy,
                    iconRadius = iconRadPx,
                    anchorX = anchorX,
                    anchorY = anchorY,
                    midRad = midRad,
                    innerR = innerR,
                    hover = hover,
                    palette = palette,
                    density = density,
                    alphaMul = alphaMul,
                )

                if (slice.isExpandable() && hover > 0.15f) {
                    val ringBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb((42 * hover * alphaMul).toInt().coerceIn(0, 60), 0, 0, 0)
                        style = Paint.Style.FILL
                    }
                    canvas.drawCircle(ix, iy, iconRadPx * 1.48f, ringBadgePaint)
                }

                drawSliceContentIcon(
                    canvas = canvas,
                    slice = effectiveSlice,
                    settings = settings,
                    cx = ix,
                    cy = iy,
                    radius = iconRadPx,
                    tintColor = blendedIcon,
                )

                // Crisp downward chevron `âŒ„` near outer rim of expandable Ring/Module slices (matching Image 1!)
                if (slice.isExpandable()) {
                    val chevR = outerR - 11f * density
                    val chx = (anchorX + cos(midRad) * chevR).toFloat()
                    val chy = (anchorY + sin(midRad) * chevR).toFloat()
                    val chevPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = blendedIcon
                        alpha = 205
                        style = Paint.Style.STROKE
                        strokeWidth = 1.7f * density
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                    }
                    val s = 3.0f * density
                    canvas.drawLine(chx - s, chy - s * 0.45f, chx, chy + s * 0.55f, chevPaint)
                    canvas.drawLine(chx, chy + s * 0.55f, chx + s, chy - s * 0.45f, chevPaint)
                }

                // Hold progress ring
                if (hover > 0.5f && slice.holdItem != null && holdProgress > 0.05f && !holdTriggered) {
                    val holdPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = palette.iconSelected
                        style = Paint.Style.STROKE
                        strokeWidth = 2.6f * density
                        strokeCap = Paint.Cap.ROUND
                    }
                    val hr = settings.iconSizeDp * 0.76f * density
                    canvas.drawArc(RectF(ix - hr, iy - hr, ix + hr, iy + hr), -90f, 360f * holdProgress, false, holdPaint)
                }
            }
        }

        // 3. Smooth Animated Sub-Ring Bloom (Rings / Smart Modules / Rings-in-Rings) OR Outer Ring
        val outerRingW = if (settings.outerRingEnabled && settings.outerRingItems.isNotEmpty()) 44f * density else 0f
        val subRingW = if (subRingVisible) 66f * density * subRingOpenProgress else 0f

        if (subRingVisible && subRingItems != null) {
            val srP = subRingOpenProgress.coerceIn(0f, 1.08f)
            val (srStart, srSweep) = computeSubRingSpan(side, subRingItems.size, expandedParentAngleDeg, settings.fillTheEdge)
            val srStep = srSweep / subRingItems.size
            val rIn = baseOuterR + (10f * density * srP)
            val rOut = rIn + 64f * density * srP

            for (slot in subRingItems.indices) {
                val i = sliceVisualIndexOrder(side, slot, subRingItems.size)
                val sel = activeZone == ActiveZone.SUB_RING && selectedIndex == i
                val segStart = srStart + slot * srStep
                val baseSub = subRingItems[i]
                val effSub = if (sel && holdTriggered && baseSub.holdItem != null) baseSub.holdItem else baseSub
                drawConstantGapRoundedWedge(
                    canvas = canvas,
                    cx = anchorX,
                    cy = anchorY,
                    innerR = rIn,
                    outerR = if (sel) rOut + 6f * density else rOut,
                    startDeg = segStart,
                    sweepDeg = srStep,
                    halfGapPx = halfGapPx,
                    cornerPx = settings.cornerRoundnessDp * density,
                    fillColor = if (sel) palette.sliceSelected else palette.sliceSurface,
                    outlineColor = palette.outline,
                    outlineWidthPx = settings.outlineWidthDp * density,
                    bevel = settings.bevelEnabled,
                    shadowAlpha = if (isRetro) 0 else 55,
                    hardOffsetPx = if (isRetro) retroOffsetPx else 0f,
                    hardColor = palette.outline,
                    frostedGlass = isGlass,
                )
                val midRad = Math.toRadians((segStart + srStep / 2.0))
                val midR = (rIn + (if (sel) rOut + 6f * density else rOut)) * 0.5f
                val ix = (anchorX + cos(midRad) * midR).toFloat()
                val iy = (anchorY + sin(midRad) * midR).toFloat()
                val subIconR = 13.5f * density * srP
                drawToggleActiveBadge(
                    canvas = canvas,
                    context = context,
                    slice = effSub,
                    ix = ix,
                    iy = iy,
                    iconRadius = subIconR,
                    anchorX = anchorX,
                    anchorY = anchorY,
                    midRad = midRad,
                    innerR = rIn,
                    hover = if (sel) 1f else 0f,
                    palette = palette,
                    density = density,
                    alphaMul = 1f,
                )
                drawSliceContentIcon(
                    canvas = canvas,
                    slice = effSub,
                    settings = settings,
                    cx = ix,
                    cy = iy,
                    radius = subIconR,
                    tintColor = if (sel) palette.iconSelected else palette.iconNormal,
                )
                if (sel && baseSub.holdItem != null && holdProgress > 0.05f && !holdTriggered) {
                    val holdPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = palette.iconSelected
                        style = Paint.Style.STROKE
                        strokeWidth = 2.4f * density
                        strokeCap = Paint.Cap.ROUND
                    }
                    val hr = subIconR * 1.45f
                    canvas.drawArc(RectF(ix - hr, iy - hr, ix + hr, iy + hr), -90f, 360f * holdProgress, false, holdPaint)
                }
            }
        } else if (outerRingW > 0f) {
            val items = settings.outerRingItems
            val (orStart, orSweep) = computeArcSpanForSide(side, items.size, settings.fillTheEdge)
            val orStep = orSweep / items.size
            val rIn = baseOuterR + 8f * density * openProgress
            val rOut = rIn + outerRingW * openProgress
            for (slot in items.indices) {
                val i = sliceVisualIndexOrder(side, slot, items.size)
                val sel = activeZone == ActiveZone.OUTER_RING && selectedIndex == i
                val segStart = orStart + slot * orStep
                val baseOuter = items[i]
                val effOuter = if (sel && holdTriggered && baseOuter.holdItem != null) baseOuter.holdItem else baseOuter
                drawConstantGapRoundedWedge(
                    canvas = canvas,
                    cx = anchorX,
                    cy = anchorY,
                    innerR = rIn,
                    outerR = if (sel) rOut + 3f * density else rOut,
                    startDeg = segStart,
                    sweepDeg = orStep,
                    halfGapPx = halfGapPx,
                    cornerPx = settings.cornerRoundnessDp * 0.85f * density,
                    fillColor = if (sel) palette.sliceSelected else palette.sliceSurface,
                    outlineColor = palette.outline,
                    outlineWidthPx = settings.outlineWidthDp * density,
                    bevel = settings.bevelEnabled,
                    shadowAlpha = if (isRetro) 0 else 45,
                    hardOffsetPx = if (isRetro) retroOffsetPx else 0f,
                    hardColor = palette.outline,
                    frostedGlass = isGlass,
                )
                val midRad = Math.toRadians((segStart + orStep / 2.0))
                val midR = (rIn + rOut) * 0.5f
                val ix = (anchorX + cos(midRad) * midR).toFloat()
                val iy = (anchorY + sin(midRad) * midR).toFloat()
                val outIconR = 11f * density * openProgress
                drawToggleActiveBadge(
                    canvas = canvas,
                    context = context,
                    slice = effOuter,
                    ix = ix,
                    iy = iy,
                    iconRadius = outIconR,
                    anchorX = anchorX,
                    anchorY = anchorY,
                    midRad = midRad,
                    innerR = rIn,
                    hover = if (sel) 1f else 0f,
                    palette = palette,
                    density = density,
                    alphaMul = openProgress.coerceIn(0f, 1f),
                )
                drawSliceContentIcon(
                    canvas = canvas,
                    slice = effOuter,
                    settings = settings,
                    cx = ix,
                    cy = iy,
                    radius = outIconR,
                    tintColor = if (sel) palette.iconSelected else palette.iconNormal,
                )
                if (sel && baseOuter.holdItem != null && holdProgress > 0.05f && !holdTriggered) {
                    val holdPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = palette.iconSelected
                        style = Paint.Style.STROKE
                        strokeWidth = 2.2f * density
                        strokeCap = Paint.Cap.ROUND
                    }
                    val hr = outIconR * 1.48f
                    canvas.drawArc(RectF(ix - hr, iy - hr, ix + hr, iy + hr), -90f, 360f * holdProgress, false, holdPaint)
                }
            }
        }

        // 4. M3 Expressive Split-Arc Sliders WITH Perpendicular Radial Thumb Bar `|` (matching Image 1 & 2!)
        val sliders = activeSliders(settings)
        if (!subRingVisible && sliders.isNotEmpty() && openProgress > 0.08f) {
            val op = openProgress.coerceIn(0f, 1.04f)
            val bandNominal = settings.sliderBandThicknessDp * density
            val bandW = bandNominal * op
            val ringExtent = if (outerRingW > 0f) outerRingW + 8f * density else 0f
            val rMid = (baseOuterR + ringExtent + 10f * density + bandNominal / 2f) * op.coerceAtMost(1.02f)
            val (arcStart, arcSweep) = computeArcSpanForSide(side, slices.size.coerceAtLeast(4), settings.fillTheEdge)
            val segGapDeg = Math.toDegrees((5.5f * density / rMid.coerceAtLeast(1f)).toDouble()).toFloat().coerceAtLeast(2f)
            val segSweep = (arcSweep - segGapDeg * (sliders.size - 1)) / sliders.size
            val capDeg = Math.toDegrees((bandW * 0.5f / rMid.coerceAtLeast(1f)).toDouble()).toFloat()
            val splitGapDeg = Math.toDegrees((7f * density / rMid.coerceAtLeast(1f)).toDouble()).toFloat()
            val smallR = 3f * density

            for (rawSlot in sliders.indices) {
                val b = sliceVisualIndexOrder(side, rawSlot, sliders.size)
                val sStart = arcStart + rawSlot * (segSweep + segGapDeg)
                val level = sliderLevels.getOrElse(b) { 0.5f }.coerceIn(0.1f, 0.9f)
                val activeBand = activeZone == ActiveZone.SLIDER_BAND && selectedIndex == b
                val strokeW = if (activeBand) bandW * 1.1f else bandW
                val rIn = rMid - strokeW / 2f
                val rOut = rMid + strokeW / 2f
                val capR = strokeW / 2f

                val avail = (segSweep - splitGapDeg).coerceAtLeast(capDeg * 4.4f)
                val minPart = capDeg * 2.2f
                val fillSweep = (avail * level).coerceIn(minPart, (avail - minPart).coerceAtLeast(minPart))
                val remSweep = (avail - fillSweep).coerceAtLeast(minPart)

                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.sliderFill; style = Paint.Style.FILL }
                val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.sliderTrack; style = Paint.Style.FILL }
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.sliderFill; style = Paint.Style.FILL }
                val thumbBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.sliderFill
                    style = Paint.Style.STROKE
                    strokeWidth = 3f * density
                    strokeCap = Paint.Cap.ROUND
                }

                val reverseDir = side == PieAnchorSide.LEFT || side == PieAnchorSide.BOTTOM_LEFT_CORNER
                val thumbDeg: Float
                val fillStart: Float
                val trackStart: Float
                if (reverseDir) {
                    trackStart = sStart
                    fillStart = sStart + remSweep + splitGapDeg
                    thumbDeg = sStart + remSweep + splitGapDeg * 0.5f
                    // track: dot end (round) first, small end last. fill: small end first, icon end (round) last.
                    canvas.drawPath(buildFilletedSectorPath(anchorX, anchorY, rIn, rOut, trackStart, remSweep, 0f, capR, smallR, capR, smallR), trackPaint)
                    canvas.drawPath(buildFilletedSectorPath(anchorX, anchorY, rIn, rOut, fillStart, fillSweep, 0f, smallR, capR, smallR, capR), fillPaint)
                } else {
                    fillStart = sStart
                    trackStart = sStart + fillSweep + splitGapDeg
                    thumbDeg = sStart + fillSweep + splitGapDeg * 0.5f
                    canvas.drawPath(buildFilletedSectorPath(anchorX, anchorY, rIn, rOut, fillStart, fillSweep, 0f, capR, smallR, capR, smallR), fillPaint)
                    canvas.drawPath(buildFilletedSectorPath(anchorX, anchorY, rIn, rOut, trackStart, remSweep, 0f, smallR, capR, smallR, capR), trackPaint)
                }

                val iconDeg = if (reverseDir) fillStart + fillSweep - capDeg else fillStart + capDeg
                val dotDeg = if (reverseDir) trackStart + capDeg else trackStart + remSweep - capDeg
                val iconRad = Math.toRadians(iconDeg.toDouble())
                PieIcons.drawOverlayGlyph(
                    canvas = canvas,
                    iconKey = sliders[b].iconKey,
                    cx = (anchorX + cos(iconRad) * rMid).toFloat(),
                    cy = (anchorY + sin(iconRad) * rMid).toFloat(),
                    radius = 7.2f * density * op,
                    color = palette.sliderIconOnFill,
                    outlined = false,
                    dotMatrix = isDot,
                )
                val dotRad = Math.toRadians(dotDeg.toDouble())
                canvas.drawCircle(
                    (anchorX + cos(dotRad) * rMid).toFloat(),
                    (anchorY + sin(dotRad) * rMid).toFloat(),
                    2.2f * density,
                    dotPaint,
                )

                // Perpendicular radial thumb bar `|` between the two pills.
                val tRad = Math.toRadians(thumbDeg.toDouble())
                val tInner = rMid - strokeW * 0.7f
                val tOuter = rMid + strokeW * 0.7f
                canvas.drawLine(
                    (anchorX + cos(tRad) * tInner).toFloat(),
                    (anchorY + sin(tRad) * tInner).toFloat(),
                    (anchorX + cos(tRad) * tOuter).toFloat(),
                    (anchorY + sin(tRad) * tOuter).toFloat(),
                    thumbBarPaint,
                )
            }
        }

        // 5. Floating Dark Label Pill ("Apps â€º" / "Quick Settings" â€” matching Image 1 & 2!)
        drawFloatingLabelPill(
            canvas = canvas,
            anchorX = anchorX,
            anchorY = anchorY,
            side = side,
            outerMostR = baseOuterR + outerRingW + (if (sliders.isNotEmpty()) settings.sliderBandThicknessDp * density + 18f * density else 12f * density),
            density = density,
            settings = settings,
            activeZone = activeZone,
            selectedIndex = selectedIndex,
            holdTriggered = holdTriggered,
            subRingItems = subRingItems,
            sliderLevels = sliderLevels,
        )
    }

    /**
     * Annular sector with true tangent circular fillets on all four corners (no CornerPathEffect,
     * which cannot round arc-to-line joins). Straight radial edges are inset by [g] (constant-width channels).
     * rO1/rI1 = outer/inner corner radius at the start angle; rO2/rI2 at the end angle.
     */
    fun buildFilletedSectorPath(
        cx: Float,
        cy: Float,
        innerR: Float,
        outerR: Float,
        startDeg: Float,
        sweepDeg: Float,
        g: Float,
        rO1: Float,
        rO2: Float,
        rI1: Float,
        rI2: Float,
    ): Path {
        val path = Path()
        if (outerR <= innerR + 1f || sweepDeg <= 0.4f) return path
        val thick = outerR - innerR
        var a = rO1.coerceIn(0.5f, thick * 0.5f)
        var b = rO2.coerceIn(0.5f, thick * 0.5f)
        var c = rI1.coerceIn(0.5f, thick * 0.5f)
        var d = rI2.coerceIn(0.5f, thick * 0.5f)
        fun off(r: Float, rad: Float): Float =
            Math.toDegrees(asin(((g + r) / rad.coerceAtLeast(1f)).coerceIn(0f, 0.98f).toDouble())).toFloat()
        var dO1 = off(a, outerR - a)
        var dO2 = off(b, outerR - b)
        var dI1 = off(c, innerR + c)
        var dI2 = off(d, innerR + d)
        var tries = 0
        while (tries < 10 && (dO1 + dO2 > sweepDeg * 0.9f || dI1 + dI2 > sweepDeg * 0.9f)) {
            a *= 0.8f; b *= 0.8f; c *= 0.8f; d *= 0.8f
            dO1 = off(a, outerR - a); dO2 = off(b, outerR - b)
            dI1 = off(c, innerR + c); dI2 = off(d, innerR + d)
            tries++
        }
        val t1 = startDeg
        val t2 = startDeg + sweepDeg
        fun px(r: Float, deg: Float) = cx + r * cos(Math.toRadians(deg.toDouble())).toFloat()
        fun py(r: Float, deg: Float) = cy + r * sin(Math.toRadians(deg.toDouble())).toFloat()
        fun oval(r: Float, deg: Float, rr: Float): RectF {
            val x = px(r, deg); val y = py(r, deg)
            return RectF(x - rr, y - rr, x + rr, y + rr)
        }
        val full = RectF(cx - outerR, cy - outerR, cx + outerR, cy + outerR)
        val core = RectF(cx - innerR, cy - innerR, cx + innerR, cy + innerR)

        path.arcTo(oval(outerR - a, t1 + dO1, a), t1 - 90f, 90f + dO1, true)
        path.arcTo(full, t1 + dO1, sweepDeg - dO1 - dO2, false)
        path.arcTo(oval(outerR - b, t2 - dO2, b), t2 - dO2, 90f + dO2, false)
        path.arcTo(oval(innerR + d, t2 - dI2, d), t2 + 90f, 90f - dI2, false)
        path.arcTo(core, t2 - dI2, -(sweepDeg - dI1 - dI2), false)
        path.arcTo(oval(innerR + c, t1 + dI1, c), t1 + dI1 + 180f, 90f - dI1, false)
        path.close()
        return path
    }

    private fun drawConstantGapRoundedWedge(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        innerR: Float,
        outerR: Float,
        startDeg: Float,
        sweepDeg: Float,
        halfGapPx: Float,
        cornerPx: Float,
        fillColor: Int,
        outlineColor: Int,
        outlineWidthPx: Float,
        bevel: Boolean,
        shadowAlpha: Int,
        hardOffsetPx: Float = 0f,
        hardColor: Int = 0,
        frostedGlass: Boolean = false,
    ) {
        if (outerR <= innerR + 4f || sweepDeg < 0.5f) return
        val path = buildFilletedSectorPath(
            cx, cy, innerR, outerR, startDeg, sweepDeg, halfGapPx,
            rO1 = cornerPx, rO2 = cornerPx, rI1 = cornerPx * 0.62f, rI2 = cornerPx * 0.62f,
        )

        if (hardOffsetPx > 0f) {
            val hp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = hardColor; style = Paint.Style.FILL }
            canvas.save()
            canvas.translate(hardOffsetPx * 0.7f, hardOffsetPx)
            canvas.drawPath(path, hp)
            canvas.restore()
        }

        if (shadowAlpha > 0) {
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(shadowAlpha.coerceIn(0, 95), 10, 18, 32)
                style = Paint.Style.FILL
            }
            canvas.save()
            canvas.translate(0f, 3f)
            canvas.drawPath(path, shadowPaint)
            canvas.restore()
        }

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fillColor
            style = Paint.Style.FILL
            if (frostedGlass) {
                val bounds = RectF()
                path.computeBounds(bounds, true)
                val baseA = Color.alpha(fillColor)
                val topFrost = Color.argb((baseA * 1.18f).toInt().coerceIn(0, 248), Color.red(fillColor), Color.green(fillColor), Color.blue(fillColor))
                val botFrost = Color.argb((baseA * 0.74f).toInt().coerceIn(0, 225), Color.red(fillColor), Color.green(fillColor), Color.blue(fillColor))
                shader = LinearGradient(bounds.left, bounds.top, bounds.right, bounds.bottom, topFrost, botFrost, Shader.TileMode.CLAMP)
            }
        }
        canvas.drawPath(path, fillPaint)

        if (frostedGlass) {
            val bounds = RectF()
            path.computeBounds(bounds, true)
            val rimShaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.2f
                strokeJoin = Paint.Join.ROUND
                shader = LinearGradient(
                    bounds.left,
                    bounds.top,
                    bounds.right,
                    bounds.bottom,
                    Color.argb(215, 255, 255, 255),
                    Color.argb(65, 255, 255, 255),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawPath(path, rimShaderPaint)
        } else if (bevel) {
            val bevelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(60, 255, 255, 255)
                style = Paint.Style.STROKE
                strokeWidth = 1.6f
            }
            canvas.drawPath(path, bevelPaint)
        }

        if (!frostedGlass && outlineWidthPx > 0.1f) {
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = outlineColor
                style = Paint.Style.STROKE
                strokeWidth = outlineWidthPx
                strokeJoin = Paint.Join.ROUND
            }
            canvas.drawPath(path, strokePaint)
        }
    }

    private fun withAlphaMul(argb: Int, m: Float): Int =
        Color.argb((Color.alpha(argb) * m.coerceIn(0f, 1f)).toInt(), Color.red(argb), Color.green(argb), Color.blue(argb))

    private fun drawToggleActiveBadge(
        canvas: Canvas,
        context: Context,
        slice: PieSliceItem,
        ix: Float,
        iy: Float,
        iconRadius: Float,
        anchorX: Float,
        anchorY: Float,
        midRad: Double,
        innerR: Float,
        hover: Float,
        palette: com.sensupie.app.ui.theme.PieVisualPalette,
        density: Float,
        alphaMul: Float,
    ) {
        val isOn = PieActionExecutor.isSliceToggleActive(context, slice) ?: return
        if (!isOn) return

        val badgeColor = if (hover > 0.5f) palette.iconSelected else palette.sliceSelected
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = badgeColor
            alpha = ((if (hover > 0.5f) 42 else 34) * alphaMul).toInt().coerceIn(0, 75)
            style = Paint.Style.FILL
        }
        canvas.drawCircle(ix, iy, iconRadius * 1.46f, haloPaint)

        val dotR = innerR + 7.5f * density
        val dx = (anchorX + cos(midRad) * dotR).toFloat()
        val dy = (anchorY + sin(midRad) * dotR).toFloat()
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = badgeColor
            alpha = (235 * alphaMul).toInt().coerceIn(0, 255)
            style = Paint.Style.FILL
        }
        canvas.drawCircle(dx, dy, 2.5f * density, dotPaint)
    }

    private fun drawSliceContentIcon(
        canvas: Canvas,
        slice: PieSliceItem,
        settings: SensuSettings,
        cx: Float,
        cy: Float,
        radius: Float,
        tintColor: Int,
    ) {
        if (slice.kind == PieItemKind.APP && slice.packageName.isNotBlank() && slice.customIconKey.isBlank()) {
            val bmp: Bitmap? = PieStateRepository.getAppIconBitmap(slice.packageName)
            if (bmp != null) {
                val dst = RectF(cx - radius * 1.22f, cy - radius * 1.22f, cx + radius * 1.22f, cy + radius * 1.22f)
                canvas.drawBitmap(bmp, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                return
            }
        }
        PieIcons.drawOverlayGlyph(
            canvas = canvas,
            iconKey = slice.effectiveIconKey(settings.customRings),
            cx = cx,
            cy = cy,
            radius = radius,
            color = tintColor,
            outlined = settings.outlinedIcons,
            dotMatrix = settings.themePreset == PieThemePreset.DOT,
        )
    }

    private fun drawCenterHub(
        canvas: Canvas,
        context: Context,
        anchorX: Float,
        anchorY: Float,
        innerR: Float,
        density: Float,
        settings: SensuSettings,
        palette: com.sensupie.app.ui.theme.PieVisualPalette,
    ) {
        if (innerR < 24f * density || settings.centerWidget == CenterWidgetKind.NOTHING) return
        val hubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.centerBg
            style = Paint.Style.FILL
        }
        canvas.drawCircle(anchorX, anchorY, innerR, hubPaint)

        val primaryText: String
        val secondaryText: String
        when (settings.centerWidget) {
            CenterWidgetKind.CLOCK -> {
                primaryText = SimpleDateFormat("H:mm", Locale.getDefault()).format(Date())
                secondaryText = SimpleDateFormat("d EEE", Locale.getDefault()).format(Date())
            }
            CenterWidgetKind.DATE -> {
                primaryText = SimpleDateFormat("MMM d", Locale.getDefault()).format(Date())
                secondaryText = SimpleDateFormat("EEEE", Locale.getDefault()).format(Date())
            }
            CenterWidgetKind.BATTERY -> {
                val bm = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val lvl = bm?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                primaryText = if (lvl >= 0) "$lvl%" else "--%"
                secondaryText = "Battery"
            }
            CenterWidgetKind.ALERTS -> {
                primaryText = "${PieStateRepository.runtime.value.notificationCount}"
                secondaryText = "Alerts"
            }
            CenterWidgetKind.NOW_PLAYING -> {
                val np = PieStateRepository.runtime.value.nowPlaying
                primaryText = np.title.take(10).ifBlank { "Idle" }
                secondaryText = np.artist.take(10)
            }
            CenterWidgetKind.NOTHING -> return
        }

        val shiftX = when {
            anchorX <= 12f -> innerR * 0.44f
            anchorX >= canvas.width - 12f -> -innerR * 0.44f
            else -> 0f
        }
        val shiftY = if (anchorY > canvas.height * 0.85f) -innerR * 0.36f else 0f

        val t1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.centerText
            textSize = 12f * density
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
            if (settings.themePreset == PieThemePreset.DOT) typeface = Typeface.MONOSPACE
        }
        val t2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.centerText
            alpha = 165
            textSize = 8.8f * density
            textAlign = Paint.Align.CENTER
            if (settings.themePreset == PieThemePreset.DOT) typeface = Typeface.MONOSPACE
        }
        canvas.drawText(primaryText, anchorX + shiftX, anchorY + shiftY - 1f * density, t1)
        if (secondaryText.isNotBlank()) {
            canvas.drawText(secondaryText, anchorX + shiftX, anchorY + shiftY + 10f * density, t2)
        }
    }

    private fun drawFloatingLabelPill(
        canvas: Canvas,
        anchorX: Float,
        anchorY: Float,
        side: PieAnchorSide,
        outerMostR: Float,
        density: Float,
        settings: SensuSettings,
        activeZone: ActiveZone,
        selectedIndex: Int,
        holdTriggered: Boolean,
        subRingItems: List<PieSliceItem>?,
        sliderLevels: List<Float>,
    ) {
        val label: String = when (activeZone) {
            ActiveZone.MAIN_SLICE -> {
                val s = settings.slices.getOrNull(selectedIndex)
                val eff = if (holdTriggered && s?.holdItem != null) s.holdItem else s
                val base = eff?.displayLabel(settings.customRings).orEmpty()
                if (eff != null && eff.isExpandable()) "$base ›" else base
            }
            ActiveZone.SUB_RING -> {
                val s = subRingItems?.getOrNull(selectedIndex)
                val eff = if (holdTriggered && s?.holdItem != null) s.holdItem else s
                val base = eff?.displayLabel(settings.customRings).orEmpty()
                if (eff != null && eff.isExpandable()) "$base ›" else base
            }
            ActiveZone.OUTER_RING -> {
                val s = settings.outerRingItems.getOrNull(selectedIndex)
                val eff = if (holdTriggered && s?.holdItem != null) s.holdItem else s
                eff?.displayLabel(settings.customRings).orEmpty()
            }
            ActiveZone.SLIDER_BAND -> {
                val sliders = activeSliders(settings)
                val k = sliders.getOrNull(selectedIndex)
                val pct = ((sliderLevels.getOrElse(selectedIndex) { 0.5f }) * 100).toInt()
                if (k != null) "${k.label} $pct%" else ""
            }
            ActiveZone.CENTER_CANCEL -> ""
        }
        if (label.isBlank()) return

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 12f * density
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(236, 26, 32, 42)
        }
        val tw = textPaint.measureText(label)
        val padH = 14f * density
        val pillH = 26f * density

        val px = when (side) {
            PieAnchorSide.LEFT, PieAnchorSide.BOTTOM_LEFT_CORNER ->
                (anchorX + outerMostR * 0.44f).coerceIn(tw / 2f + padH + 8f, canvas.width - tw / 2f - padH - 8f)
            PieAnchorSide.RIGHT, PieAnchorSide.BOTTOM_RIGHT_CORNER ->
                (anchorX - outerMostR * 0.44f).coerceIn(tw / 2f + padH + 8f, canvas.width - tw / 2f - padH - 8f)
            PieAnchorSide.BOTTOM_CENTER -> anchorX
        }
        val py = (anchorY - outerMostR - 18f * density).coerceAtLeast(pillH + 10f * density)

        val rect = RectF(px - tw / 2f - padH, py - pillH / 2f, px + tw / 2f + padH, py + pillH / 2f)
        canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, pillPaint)
        canvas.drawText(label, px, py + 4.2f * density, textPaint)
    }

    private fun sliceMotionFactor(style: OpenMotionStyle, progress: Float, index: Int, count: Int): Float {
        val p = progress.coerceIn(0f, 1.12f)
        if (style == OpenMotionStyle.INSTANT) return 1f
        fun staggered(delay: Float): Float = ((p - delay) / (1f - delay)).coerceIn(0f, 1.1f)
        val n = count.coerceAtLeast(1)
        return when (style) {
            OpenMotionStyle.FAN, OpenMotionStyle.GATHER, OpenMotionStyle.FLIP -> p
            OpenMotionStyle.CASCADE -> staggered(index.toFloat() / n * 0.5f)
            OpenMotionStyle.SWEEP -> staggered(index.toFloat() / n * 0.6f)
            OpenMotionStyle.RIPPLE -> {
                val mid = (count - 1) / 2f
                staggered(abs(index - mid) / mid.coerceAtLeast(1f) * 0.42f)
            }
            OpenMotionStyle.INSTANT -> 1f
        }
    }

    private fun blendArgb(c1: Int, c2: Int, t: Float): Int {
        val f = t.coerceIn(0f, 1f)
        val a = (Color.alpha(c1) + (Color.alpha(c2) - Color.alpha(c1)) * f).toInt()
        val r = (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * f).toInt()
        val g = (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * f).toInt()
        val b = (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * f).toInt()
        return Color.argb(a.coerceIn(0, 255), r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
    }

    fun drawEdgeHandle(
        canvas: Canvas,
        width: Float,
        height: Float,
        isLeftEdge: Boolean,
        config: SingleHandleConfig,
        themePrimaryArgb: Int,
        accentArgb: Int,
        systemDark: Boolean,
        density: Float,
    ) {
        if (config.visibilityPercent <= 0) return
        val baseColor = when (config.colorMode) {
            HandleColorMode.THEME -> themePrimaryArgb
            HandleColorMode.ACCENT -> accentArgb
            HandleColorMode.CONTRAST -> if (systemDark) Color.WHITE else Color.rgb(24, 30, 42)
            HandleColorMode.CUSTOM -> config.customColorArgb.toInt()
        }
        val alphaVal = ((config.visibilityPercent / 100f) * 255).toInt().coerceIn(0, 255)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = baseColor
            alpha = alphaVal
        }
        val thick = (config.thicknessDp * density).coerceAtMost(width)
        val left = if (isLeftEdge) 0f else width - thick
        val right = left + thick

        when (config.shape) {
            HandleShape.PILL -> {
                canvas.drawRoundRect(RectF(left, 2f, right, height - 2f), thick, thick, paint)
            }
            HandleShape.TAB -> {
                val tabW = (thick * 1.45f).coerceAtMost(width)
                val tl = if (isLeftEdge) 0f else width - tabW
                val tr = tl + tabW
                canvas.drawRoundRect(RectF(tl, height * 0.15f, tr, height * 0.85f), thick * 0.7f, thick * 0.7f, paint)
                val notchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    alpha = (alphaVal * 0.85f).toInt()
                    strokeWidth = 1.6f * density
                    strokeCap = Paint.Cap.ROUND
                }
                val cx = (tl + tr) / 2f
                for (row in -1..1) {
                    val ny = height / 2f + row * 5f * density
                    canvas.drawLine(cx - 2f * density, ny, cx + 2f * density, ny, notchPaint)
                }
            }
            HandleShape.THREAD -> {
                val thinW = (thick * 0.38f).coerceAtLeast(2f * density)
                val tl = if (isLeftEdge) 0f else width - thinW
                canvas.drawRoundRect(RectF(tl, 4f, tl + thinW, height - 4f), thinW, thinW, paint)
            }
            HandleShape.BEADS -> {
                val count = 5
                val step = height / (count + 1)
                val br = min(thick * 0.45f, step * 0.34f)
                val cx = (left + right) / 2f
                for (i in 1..count) {
                    canvas.drawCircle(cx, i * step, br, paint)
                }
            }
            HandleShape.GLOW, HandleShape.AURORA -> {
                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (config.shape == HandleShape.AURORA) Color.rgb(122, 78, 168) else baseColor
                    alpha = (alphaVal * 0.35f).toInt()
                }
                val gw = (thick * 2.2f).coerceAtMost(width)
                val gl = if (isLeftEdge) 0f else width - gw
                canvas.drawRoundRect(RectF(gl, height * 0.08f, gl + gw, height * 0.92f), gw, gw, glowPaint)
                val coreW = thick * 0.55f
                val cl = if (isLeftEdge) 0f else width - coreW
                canvas.drawRoundRect(RectF(cl, height * 0.14f, cl + coreW, height * 0.86f), coreW, coreW, paint)
            }
            HandleShape.DROP -> {
                val path = Path()
                if (isLeftEdge) {
                    path.moveTo(0f, height * 0.2f)
                    path.cubicTo(thick * 1.8f, height * 0.35f, thick * 1.8f, height * 0.65f, 0f, height * 0.8f)
                    path.close()
                } else {
                    path.moveTo(width, height * 0.2f)
                    path.cubicTo(width - thick * 1.8f, height * 0.35f, width - thick * 1.8f, height * 0.65f, width, height * 0.8f)
                    path.close()
                }
                canvas.drawPath(path, paint)
            }
            HandleShape.MOON -> {
                val path = Path()
                if (isLeftEdge) {
                    path.moveTo(0f, height * 0.12f)
                    path.quadTo(thick * 1.6f, height * 0.5f, 0f, height * 0.88f)
                    path.quadTo(thick * 0.7f, height * 0.5f, 0f, height * 0.12f)
                    path.close()
                } else {
                    path.moveTo(width, height * 0.12f)
                    path.quadTo(width - thick * 1.6f, height * 0.5f, width, height * 0.88f)
                    path.quadTo(width - thick * 0.7f, height * 0.5f, width, height * 0.12f)
                    path.close()
                }
                canvas.drawPath(path, paint)
            }
        }
    }
}

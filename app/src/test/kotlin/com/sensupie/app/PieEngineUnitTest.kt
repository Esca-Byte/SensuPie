package com.sensupie.app

import com.sensupie.app.data.PieActionId
import com.sensupie.app.data.PieItemKind
import com.sensupie.app.data.PieSliceItem
import com.sensupie.app.data.PieThemePreset
import com.sensupie.app.data.SensuSettings
import com.sensupie.app.data.SliderKind
import com.sensupie.app.data.StarterProfile
import com.sensupie.app.data.withStarterProfile
import com.sensupie.app.overlay.ActiveZone
import com.sensupie.app.overlay.PieAnchorSide
import com.sensupie.app.overlay.PieCanvasEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PieEngineUnitTest {
    @Test
    fun radialArcSpan_computesExpectedLeftRightAndBottomAngles() {
        val (leftStart, leftSweep) = PieCanvasEngine.computeArcSpan(isLeftEdge = true, count = 6, fillEdge = false)
        assertTrue(leftSweep > 100f)
        assertEquals(-leftSweep / 2f, leftStart, 0.01f)

        val (rightStart, rightSweep) = PieCanvasEngine.computeArcSpan(isLeftEdge = false, count = 6, fillEdge = true)
        assertEquals(174f, rightSweep, 0.01f)
        assertEquals(180f - 87f, rightStart, 0.01f)

        val (bottomStart, bottomSweep) = PieCanvasEngine.computeArcSpanForSide(PieAnchorSide.BOTTOM_CENTER, 6, false)
        assertEquals(270f - bottomSweep / 2f, bottomStart, 0.01f)
    }

    @Test
    fun hitTest_detectsMainSliceOuterRingAndSplitSliderBands() {
        val settings = SensuSettings(outerRingEnabled = false)
        // Touch straight to the right of left-edge anchor inside main slice ring (dist = 100)
        val sliceHit = PieCanvasEngine.hitTest(
            anchorX = 0f,
            anchorY = 500f,
            touchX = 100f,
            touchY = 500f,
            side = PieAnchorSide.LEFT,
            density = 1f,
            settings = settings,
            subRingItems = null,
        )
        assertEquals(ActiveZone.MAIN_SLICE, sliceHit.zone)

        // Touch in the split-arc slider band outside slices (dist ~ 196 > 178)
        val sliderHit = PieCanvasEngine.hitTest(
            anchorX = 0f,
            anchorY = 500f,
            touchX = 175f,
            touchY = 460f,
            side = PieAnchorSide.LEFT,
            density = 1f,
            settings = settings,
            subRingItems = null,
        )
        assertEquals(ActiveZone.SLIDER_BAND, sliderHit.zone)

        // Enable Outer Ring and verify hit-test between outerR (154) and outerR + 44 (198)
        val outerHit = PieCanvasEngine.hitTest(
            anchorX = 0f,
            anchorY = 500f,
            touchX = 170f,
            touchY = 500f,
            side = PieAnchorSide.LEFT,
            density = 1f,
            settings = settings.copy(outerRingEnabled = true),
            subRingItems = null,
        )
        assertEquals(ActiveZone.OUTER_RING, outerHit.zone)

        // Verify left-edge Volume slider (lower band, touchY > anchorY) increases when sliding UP (smaller Y)
        val lowerBottomHit = PieCanvasEngine.hitTest(
            anchorX = 0f,
            anchorY = 500f,
            touchX = 120f,
            touchY = 630f,
            side = PieAnchorSide.LEFT,
            density = 1f,
            settings = settings,
            subRingItems = null,
        )
        val lowerHigherUpHit = PieCanvasEngine.hitTest(
            anchorX = 0f,
            anchorY = 500f,
            touchX = 174f,
            touchY = 525f,
            side = PieAnchorSide.LEFT,
            density = 1f,
            settings = settings,
            subRingItems = null,
        )
        assertEquals(ActiveZone.SLIDER_BAND, lowerBottomHit.zone)
        assertEquals(1, lowerBottomHit.index)
        assertEquals(ActiveZone.SLIDER_BAND, lowerHigherUpHit.zone)
        assertEquals(1, lowerHigherUpHit.index)
        assertTrue(lowerHigherUpHit.angleNormalized > lowerBottomHit.angleNormalized)
    }

    @Test
    fun defaults_matchOfficialSensuSixSlicesAndSliders() {
        val defaults = SensuSettings()
        assertEquals(6, defaults.slices.size)
        assertEquals(PieActionId.QUICK_SETTINGS, defaults.slices[0].actionId)
        assertEquals(PieItemKind.RING, defaults.slices[5].kind)
        assertEquals("Brightness and Media volume", defaults.activeSliderSummary())

        val slice = PieSliceItem(
            kind = PieItemKind.ACTION,
            actionId = PieActionId.SCREENSHOT,
            holdItem = PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.LOCK_SCREEN),
        )
        assertEquals("Screenshot", slice.displayLabel())
        assertEquals("Lock screen", slice.holdItem?.displayLabel())

        // Verify multi-outer-ring creation and item syncing
        val updatedOuter = defaults.withUpdatedOuterItems(
            listOf(PieSliceItem(kind = PieItemKind.ACTION, actionId = PieActionId.BLUETOOTH_SETTINGS)),
            enableRing = true,
        )
        assertTrue(updatedOuter.outerRingEnabled)
        assertEquals(1, updatedOuter.outerRingItems.size)
        assertEquals(1, updatedOuter.outerRings.first { it.id == updatedOuter.activeOuterRingId }.items.size)
    }

    @Test
    fun starterProfiles_configureExpectedSlicesThemesAndSliders() {
        val base = SensuSettings()
        assertTrue(base.leftEdgeEnabled)
        assertTrue(base.rightEdgeEnabled)

        val dev = base.withStarterProfile(StarterProfile.POWER_DEVELOPER)
        assertEquals(PieThemePreset.MONOLITH, dev.themePreset)
        assertEquals(6, dev.slices.size)
        assertEquals(PieActionId.APP_INFO, dev.slices[0].actionId)

        val media = base.withStarterProfile(StarterProfile.MEDIA_READING)
        assertEquals(SliderKind.MEDIA_SEEK, media.lowerSlider)
        assertEquals(6, media.slices.size)

        val minimal = base.withStarterProfile(StarterProfile.MINIMALIST)
        assertEquals(PieThemePreset.GLASS, minimal.themePreset)
        assertEquals(4, minimal.slices.size)
        assertEquals(SliderKind.OFF, minimal.middleSlider)
    }
}

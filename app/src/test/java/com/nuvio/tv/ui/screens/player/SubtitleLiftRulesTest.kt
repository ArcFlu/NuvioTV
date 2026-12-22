package com.nuvio.tv.ui.screens.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleLiftRulesTest {

    @Test
    fun `overlay preview uses the configured bottom offset instead of lifting`() {
        val lift = computeSubtitleLiftPx(
            previewConfiguredPosition = true,
            controlsVisible = true,
            controlsClearancePx = 180f,
            fallbackControlsLiftPx = 130f,
            skipVisible = true,
            skipClearancePx = 90f,
            postPlayVisible = true,
            postPlayClearancePx = 120f,
            seekVisible = true,
            seekClearancePx = 70f,
        )

        assertEquals(0f, lift)
    }

    @Test
    fun `controls lift uses the measured clearance when controls are actually visible`() {
        val lift = computeSubtitleLiftPx(
            previewConfiguredPosition = false,
            controlsVisible = true,
            controlsClearancePx = 180f,
            fallbackControlsLiftPx = 130f,
            skipVisible = false,
            skipClearancePx = 90f,
            postPlayVisible = false,
            postPlayClearancePx = 120f,
            seekVisible = false,
            seekClearancePx = 70f,
        )

        assertEquals(180f, lift)
    }

    @Test
    fun `hidden controls do not lift just because showControls stayed true`() {
        val lift = computeSubtitleLiftPx(
            previewConfiguredPosition = false,
            controlsVisible = false,
            controlsClearancePx = 180f,
            fallbackControlsLiftPx = 130f,
            skipVisible = false,
            skipClearancePx = 0f,
            postPlayVisible = false,
            postPlayClearancePx = 0f,
            seekVisible = false,
            seekClearancePx = 0f,
        )

        assertEquals(0f, lift)
    }

    @Test
    fun `the tallest visible bottom overlay wins`() {
        val lift = computeSubtitleLiftPx(
            previewConfiguredPosition = false,
            controlsVisible = false,
            controlsClearancePx = 180f,
            fallbackControlsLiftPx = 130f,
            skipVisible = true,
            skipClearancePx = 80f,
            postPlayVisible = true,
            postPlayClearancePx = 140f,
            seekVisible = true,
            seekClearancePx = 60f,
        )

        assertEquals(140f, lift)
    }

    @Test
    fun `lift rises right away even while a line is showing`() {
        assertEquals(
            SubtitleLiftDecision(200f, null),
            nextSubtitleLift(200f, 0f, cueVersion = 3, cueVisible = true, applyImmediately = false, pendingDropCueVersion = null, dropTimedOut = false)
        )
    }

    @Test
    fun `lift drops only after the shown line changes`() {
        val waiting = nextSubtitleLift(0f, 200f, cueVersion = 3, cueVisible = true, applyImmediately = false, pendingDropCueVersion = null, dropTimedOut = false)
        assertEquals(SubtitleLiftDecision(200f, 3L), waiting)
        assertEquals(waiting, nextSubtitleLift(0f, 200f, 3, true, false, waiting.pendingDropCueVersion, false))
        assertEquals(SubtitleLiftDecision(0f, null), nextSubtitleLift(0f, 200f, 4, true, false, waiting.pendingDropCueVersion, false))
    }

    @Test
    fun `lift drops right away with no line, when paused or previewing, or after the timeout`() {
        assertEquals(SubtitleLiftDecision(0f, null), nextSubtitleLift(0f, 200f, 3, cueVisible = false, applyImmediately = false, pendingDropCueVersion = null, dropTimedOut = false))
        assertEquals(SubtitleLiftDecision(0f, null), nextSubtitleLift(0f, 200f, 3, cueVisible = true, applyImmediately = true, pendingDropCueVersion = null, dropTimedOut = false))
        assertEquals(SubtitleLiftDecision(0f, null), nextSubtitleLift(0f, 200f, 3, cueVisible = true, applyImmediately = false, pendingDropCueVersion = 3L, dropTimedOut = true))
    }

    @Test
    fun `controls dismissal immediately releases subtitle lift during playback`() {
        assertTrue(
            shouldApplySubtitleLiftImmediately(
                isPlaying = true,
                previewConfiguredPosition = false,
                controlsVisible = false
            )
        )
        assertFalse(
            shouldApplySubtitleLiftImmediately(
                isPlaying = true,
                previewConfiguredPosition = false,
                controlsVisible = true
            )
        )
    }

    private val metrics = SubtitleTextMetrics(
        textSizePx = 40f,
        bold = false,
        scaleX = 1f,
        innerPaddingPx = 5f,
        wrapWidthPx = 1800f,
        centerXPx = 960f
    )

    @Test
    fun `block width uses the widest line plus padding and scale`() {
        val width = subtitleBlockWidthPx("short\na much longer line", metrics.copy(scaleX = 1.5f)) { it.length * 10f }
        assertEquals((180f + 10f) * 1.5f, width)
    }

    @Test
    fun `block width caps a wrapping line at the wrap width`() {
        assertEquals(1810f, subtitleBlockWidthPx("x".repeat(500), metrics) { it.length * 10f })
    }

    private fun fits(width: Float?, titleRight: Float = 0f, iconsLeft: Float = 1400f) =
        subtitleFitsBesideControls(width, centerXPx = 960f, titleRightPx = titleRight, iconsLeftPx = iconsLeft, marginPx = 16f)

    @Test
    fun `subtitle fits beside the controls only when it touches neither the title nor the icons`() {
        assertTrue(fits(800f))
        assertFalse(fits(900f))
        assertTrue(fits(600f, titleRight = 600f))
        assertFalse(fits(800f, titleRight = 600f))
    }

    @Test
    fun `an unknown subtitle width or unmeasured icon row never counts as fitting`() {
        assertFalse(fits(null))
        assertFalse(fits(100f, iconsLeft = 0f))
    }

    @Test
    fun `a gap between lines keeps the low position and a bitmap line does not`() {
        val measure = { text: String -> text.length * 10f }
        assertTrue(fits(subtitleLineWidthForLiftPx(SubtitleCueState(visible = false), measure)))
        assertFalse(fits(subtitleLineWidthForLiftPx(SubtitleCueState(visible = true, hasBitmap = true), measure)))
        assertEquals(40f, subtitleLineWidthForLiftPx(SubtitleCueState(visible = true, text = "What"), measure))
    }

    @Test
    fun `subtitle sits just above the bar only when it fits beside the controls`() {
        assertEquals(120f, effectiveSubtitleControlsClearancePx(260f, 120f, fitsBesideControls = true))
        assertEquals(260f, effectiveSubtitleControlsClearancePx(260f, 120f, fitsBesideControls = false))
        assertEquals(260f, effectiveSubtitleControlsClearancePx(260f, 0f, fitsBesideControls = true))
    }
}

package com.nuvio.tv.ui.screens.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerControlLabelPlacementTest {
    private val screen = 1920
    private val margin = 24

    @Test
    fun `label stays centred on a button in the middle`() {
        assertEquals(700, controlLabelLeftPx(800, 120, 320, screen, margin))
    }

    @Test
    fun `label over the rightmost button is pulled back inside the screen`() {
        val label = 330 // "Close more actions" is wider than the button
        val left = controlLabelLeftPx(buttonLeftPx = 1750, buttonSizePx = 116, labelWidthPx = label, screenWidthPx = screen, marginPx = margin)
        assertTrue(left + label <= screen - margin)
        assertEquals(screen - margin - label, left)
    }

    @Test
    fun `label over the leftmost button is pulled back inside the screen`() {
        assertEquals(margin, controlLabelLeftPx(buttonLeftPx = 40, buttonSizePx = 116, labelWidthPx = 330, screenWidthPx = screen, marginPx = margin))
    }

    @Test
    fun `label wider than the screen is pinned to the left margin`() {
        assertEquals(margin, controlLabelLeftPx(500, 116, 2000, screen, margin))
    }
}

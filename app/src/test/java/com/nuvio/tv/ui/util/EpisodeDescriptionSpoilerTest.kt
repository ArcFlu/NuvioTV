package com.nuvio.tv.ui.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeDescriptionSpoilerTest {
    private fun hidden(
        description: String? = "Plot",
        blur: Boolean = true,
        watched: Boolean = false,
        current: Boolean = false,
        revealed: Boolean = false
    ) = shouldHideEpisodeDescription(description, blur, watched, current, revealed)

    @Test
    fun `future episode is hidden`() = assertTrue(hidden())

    @Test
    fun `watched, current and revealed episodes are readable`() {
        assertFalse(hidden(watched = true))
        assertFalse(hidden(current = true))
        assertFalse(hidden(revealed = true))
    }

    @Test
    fun `nothing is hidden when the setting is off or there is no description`() {
        assertFalse(hidden(blur = false))
        assertFalse(hidden(description = " "))
        assertFalse(hidden(description = null))
    }
}

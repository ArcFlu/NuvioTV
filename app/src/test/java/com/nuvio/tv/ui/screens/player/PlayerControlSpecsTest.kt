package com.nuvio.tv.ui.screens.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerControlSpecsTest {
    private val all = PlayerControlFlags(
        nextEpisode = true, subtitles = true, audio = true, chapters = true, discTitles = true,
        episodes = true, party = true, externalPlayer = true, issueReports = true
    )
    private val none = PlayerControlFlags(false, false, false, false, false, false, false, false, false)

    @Test
    fun `full set contains every expected control in a stable order`() {
        val ids = playerControlSpecs(all).map { it.id }
        val expected = listOf(
            PlayerControlId.NEXT_EPISODE, PlayerControlId.SUBTITLES, PlayerControlId.AUDIO,
            PlayerControlId.CHAPTERS, PlayerControlId.SOURCES, PlayerControlId.DISC_TITLES,
            PlayerControlId.EPISODES, PlayerControlId.PARTY, PlayerControlId.SPEED,
            PlayerControlId.ASPECT, PlayerControlId.SWAP_ENGINE, PlayerControlId.EXTERNAL_PLAYER,
            PlayerControlId.INFO, PlayerControlId.REPORT
        )
        assertEquals(expected, ids)
    }

    @Test
    fun `always-on controls cannot be dropped`() {
        val ids = playerControlSpecs(none).map { it.id }
        assertEquals(
            listOf(PlayerControlId.SOURCES, PlayerControlId.SPEED, PlayerControlId.ASPECT,
                PlayerControlId.SWAP_ENGINE, PlayerControlId.INFO),
            ids
        )
    }

    @Test
    fun `every enum entry is covered by the full set and has a label`() {
        val specs = playerControlSpecs(all)
        assertEquals(PlayerControlId.entries.toSet(), specs.map { it.id }.toSet())
        specs.forEach { assertTrue("${it.id} label", it.labelRes != 0) }
    }

    @Test
    fun `control ids are unique so the single focus row has no duplicate stops`() {
        // The row is one focus group rendered in this list's order; real D-pad traversal needs an instrumented test.
        val ids = playerControlSpecs(all).map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertFalse(ids.isEmpty())
    }

    @Test
    fun `optional controls follow their flag`() {
        val ids = playerControlSpecs(none.copy(subtitles = true, party = true)).map { it.id }
        assertTrue(PlayerControlId.SUBTITLES in ids)
        assertTrue(PlayerControlId.PARTY in ids)
        assertFalse(PlayerControlId.AUDIO in ids)
    }
}

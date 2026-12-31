package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.core.player.StartHoldBuffer
import com.nuvio.tv.ui.screens.player.SubtitleStartHoldPolicy.Decision
import com.nuvio.tv.ui.screens.player.SubtitleStartHoldPolicy.Subtitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleStartHoldPolicyTest {
    private val syncing = SubtitleStartHoldPolicy.Input(
        elapsedMs = 1_000L,
        subtitle = Subtitle.ADDON,
        choosingSubtitle = false,
        syncIdleMs = 0L,
        synced = false,
    )

    private fun decide(input: SubtitleStartHoldPolicy.Input) = SubtitleStartHoldPolicy.decide(input)

    @Test
    fun `waits briefly while the picked subtitle is being synced and plays once it is`() {
        assertEquals(Decision.HOLD, decide(syncing))
        assertEquals(Decision.SYNCED, decide(syncing.copy(synced = true)))
    }

    @Test
    fun `plays after the short wait while the search goes on`() {
        val released = syncing.copy(elapsedMs = SubtitleStartHoldPolicy.MAX_HOLD_MS)
        assertEquals(Decision.SEARCH, decide(released))
        assertEquals(Decision.SYNCED, decide(released.copy(synced = true)))
        assertEquals(Decision.TIMEOUT, decide(released.copy(elapsedMs = SubtitleStartHoldPolicy.MAX_SEARCH_MS)))
    }

    @Test
    fun `embedded subtitles or none do not hold playback`() {
        assertEquals(Decision.NOT_NEEDED, decide(syncing.copy(subtitle = Subtitle.EMBEDDED, elapsedMs = 0L)))
        assertEquals(Decision.HOLD, decide(syncing.copy(subtitle = Subtitle.NONE, elapsedMs = 200L)))
        assertEquals(Decision.NOT_NEEDED, decide(syncing.copy(subtitle = Subtitle.NONE)))
    }

    @Test
    fun `slow add-ons do not keep playback waiting for a subtitle to be picked`() {
        val choosing = syncing.copy(subtitle = Subtitle.NONE, choosingSubtitle = true)
        assertEquals(Decision.HOLD, decide(choosing))
        assertEquals(Decision.SEARCH, decide(choosing.copy(elapsedMs = SubtitleStartHoldPolicy.MAX_HOLD_MS)))
    }

    @Test
    fun `a failed sync ends the search after the handover to the audio had its chance`() {
        assertEquals(Decision.HOLD, decide(syncing.copy(syncIdleMs = 200L)))
        assertEquals(Decision.NOT_NEEDED, decide(syncing.copy(syncIdleMs = SubtitleStartHoldPolicy.SETTLE_MS)))
    }

    @Test
    fun `loads further ahead only during the hold and within its limits`() {
        val buffer = StartHoldBuffer(maxBytes = 100L)
        assertFalse(buffer.wantsMore(60_000_000L, 10L))
        buffer.active = true
        assertTrue(buffer.wantsMore(60_000_000L, 10L))
        assertFalse(buffer.wantsMore(StartHoldBuffer.MAX_BUFFERED_US, 10L))
        assertFalse(buffer.wantsMore(60_000_000L, 100L))
        buffer.active = false
        assertEquals(80L * 1024L * 1024L, StartHoldBuffer.defaultMaxBytes(200L * 1024L * 1024L))
    }
}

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
        heldMs = 5_000L,
        subtitle = Subtitle.ADDON,
        choosingSubtitle = false,
        syncIdleMs = 0L,
        synced = false,
        bufferFullMs = 0L,
    )

    private fun decide(input: SubtitleStartHoldPolicy.Input) = SubtitleStartHoldPolicy.decide(input)

    @Test
    fun `waits while the picked subtitle is being synced and plays once it is`() {
        assertEquals(Decision.HOLD, decide(syncing))
        assertEquals(Decision.SYNCED, decide(syncing.copy(synced = true)))
    }

    @Test
    fun `never waits longer than the limit`() {
        assertEquals(Decision.TIMEOUT, decide(syncing.copy(heldMs = SubtitleStartHoldPolicy.MAX_HOLD_MS)))
    }

    @Test
    fun `embedded subtitles or none do not hold playback`() {
        assertEquals(Decision.NOT_NEEDED, decide(syncing.copy(subtitle = Subtitle.EMBEDDED, heldMs = 0L)))
        assertEquals(Decision.NOT_NEEDED, decide(syncing.copy(subtitle = Subtitle.NONE, heldMs = 1_000L)))
    }

    @Test
    fun `waits a limited time for a subtitle to be picked`() {
        val choosing = syncing.copy(subtitle = Subtitle.NONE, choosingSubtitle = true)
        assertEquals(Decision.HOLD, decide(choosing.copy(heldMs = 3_000L)))
        assertEquals(Decision.NOT_NEEDED, decide(choosing.copy(heldMs = SubtitleStartHoldPolicy.MAX_CHOOSING_MS)))
    }

    @Test
    fun `a failed sync plays after the handover to the audio had its chance`() {
        assertEquals(Decision.HOLD, decide(syncing.copy(syncIdleMs = 200L)))
        assertEquals(Decision.NOT_NEEDED, decide(syncing.copy(syncIdleMs = SubtitleStartHoldPolicy.SETTLE_MS)))
    }

    @Test
    fun `plays once everything loaded has been analysed without a match`() {
        assertEquals(Decision.HOLD, decide(syncing.copy(bufferFullMs = 2_000L)))
        assertEquals(
            Decision.NO_MORE_AUDIO,
            decide(syncing.copy(heldMs = 12_000L, bufferFullMs = SubtitleStartHoldPolicy.ANALYSE_REST_MS)),
        )
    }

    @Test
    fun `loads further ahead only during the hold and within its limits`() {
        val buffer = StartHoldBuffer(maxBytes = 100L)
        assertFalse(buffer.wantsMore(60_000_000L, 10L))
        buffer.active = true
        assertTrue(buffer.wantsMore(60_000_000L, 10L))
        assertFalse(buffer.full)
        assertFalse(buffer.wantsMore(StartHoldBuffer.MAX_BUFFERED_US, 10L))
        assertTrue(buffer.full)
        assertFalse(buffer.wantsMore(60_000_000L, 100L))
        buffer.active = false
        assertFalse(buffer.full)
        assertEquals(80L * 1024L * 1024L, StartHoldBuffer.defaultMaxBytes(200L * 1024L * 1024L))
    }
}

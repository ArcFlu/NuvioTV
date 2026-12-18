package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.data.repository.SkipInterval
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NextEpisodeCountdownTest {
    private val duration = 1_360_000L
    private val outro = SkipInterval(startTime = 1_300.0, endTime = 1_340.0, type = "outro", provider = "introdb")
    private val withOutro = listOf(outro)

    private fun decide(
        position: Long,
        intervals: List<SkipInterval> = withOutro,
        hasNext: Boolean = true,
        autoplay: Boolean = true,
        dismissed: Boolean = false,
        countdown: Int = 10,
        visibleFor: Long = 5_000L,
        dur: Long = duration
    ) = NextEpisodeCountdown.decide(position, dur, intervals, hasNext, autoplay, dismissed, countdown, 5, visibleFor)

    @Test
    fun `card does not appear while the outro is still playing`() {
        assertFalse(decide(1_300_000L).show)
        assertFalse(decide(1_339_999L).show)
    }

    @Test
    fun `card appears when the credits end with a full countdown and never advances instantly`() {
        val d = decide(1_340_000L, visibleFor = 0L)
        assertTrue(d.show)
        assertEquals(10, d.remainingSec)
        assertFalse("no instant autoplay", d.startHandoff)
    }

    @Test
    fun `countdown value follows playback position`() {
        assertEquals(7, decide(1_343_000L).remainingSec)
        assertEquals(1, decide(1_349_000L).remainingSec)
    }

    @Test
    fun `hand-off starts only in the last seconds and only after the card was visible`() {
        assertFalse(decide(1_343_000L).startHandoff)
        assertTrue(decide(1_347_000L, visibleFor = 2_000L).startHandoff)
        assertFalse(decide(1_347_000L, visibleFor = 200L).startHandoff)
    }

    @Test
    fun `pausing holds the timer because it follows position`() {
        assertEquals(decide(1_344_000L), decide(1_344_000L))
    }

    @Test
    fun `seeking back hides the card and the countdown restarts from the full value`() {
        assertFalse(decide(1_200_000L).show)
        assertEquals(10, decide(1_340_000L).remainingSec)
    }

    @Test
    fun `cancel hides it for this episode`() {
        assertFalse(decide(1_345_000L, dismissed = true).show)
    }

    @Test
    fun `without autoplay the card shows but there is no countdown`() {
        val d = decide(1_345_000L, autoplay = false)
        assertTrue(d.show)
        assertNull(d.remainingSec)
        assertFalse(d.startHandoff)
    }

    @Test
    fun `no outro data falls back to the last 35 seconds`() {
        assertFalse(decide(1_324_999L, intervals = emptyList()).show)
        val d = decide(1_325_000L, intervals = emptyList())
        assertTrue(d.show)
        assertEquals(10, d.remainingSec)
    }

    @Test
    fun `last episode shows nothing`() {
        assertFalse(decide(1_350_000L, hasNext = false).show)
        assertFalse(decide(1_350_000L, intervals = emptyList(), hasNext = false).show)
    }

    @Test
    fun `outro running to the end shows the card in time for the countdown and after the skip button time`() {
        val toEnd = listOf(SkipInterval(startTime = 1_380.0, endTime = 1_400.0, type = "outro", provider = "introdb"))
        assertEquals(1_390_000L, NextEpisodeCountdown.cardStartMs(1_400_000L, toEnd, 10, 5))
        // 15 s countdown: the Skip outro button (15 s) keeps its time first.
        assertEquals(1_395_000L, NextEpisodeCountdown.cardStartMs(1_400_000L, toEnd, 15, 15))
    }

    @Test
    fun `skipping the outro lands on the card start so the card follows`() {
        assertTrue(decide((outro.endTime * 1000).toLong()).show)
    }

    @Test
    fun `long tail after the credits holds the countdown until the last seconds`() {
        // Outro ends at 1340 s of a 1400 s file: 60 s of stinger remain.
        val longTail = listOf(SkipInterval(startTime = 1_300.0, endTime = 1_340.0, type = "outro", provider = "introdb"))
        assertEquals(1_390_000L, NextEpisodeCountdown.cardStartMs(1_400_000L, longTail, 10, 5))
        // Under 35 s remaining the countdown starts at the segment end.
        assertEquals(1_340_000L, NextEpisodeCountdown.cardStartMs(1_370_000L, longTail, 10, 5))
    }

    @Test
    fun `unknown duration shows nothing`() {
        assertFalse(decide(10_000L, dur = 0L).show)
    }

    @Test
    fun `countdown setting is normalized to 5 10 15 default 10`() {
        assertEquals(10, normalizeNextEpisodeCountdownSeconds(null))
        assertEquals(5, normalizeNextEpisodeCountdownSeconds(5))
        assertEquals(15, normalizeNextEpisodeCountdownSeconds(14))
        assertEquals(10, normalizeNextEpisodeCountdownSeconds(8))
    }
}

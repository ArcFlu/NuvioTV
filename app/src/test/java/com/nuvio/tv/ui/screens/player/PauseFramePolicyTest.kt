package com.nuvio.tv.ui.screens.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PauseFramePolicyTest {

    @Test
    fun `the frame is clear well before the details screen appears`() {
        assertTrue(PAUSE_DETAILS_DELAY_MS - PAUSE_CLEAR_FRAME_DELAY_MS >= 20_000L)
    }

    @Test
    fun `down counts as a dismissal only right after the controls faded by themselves`() {
        assertTrue(isDismissRightAfterPauseClear(clearedAtMs = 10_000L, nowMs = 10_400L))
        assertFalse(isDismissRightAfterPauseClear(clearedAtMs = 10_000L, nowMs = 11_500L))
        assertFalse(isDismissRightAfterPauseClear(clearedAtMs = 0L, nowMs = 500L))
    }

    @Test
    fun `buffering or playing is not a viewer pause`() {
        assertTrue(isPausedByViewer(isPlaying = false, userPausedManually = true))
        assertFalse(isPausedByViewer(isPlaying = false, userPausedManually = false))
        assertFalse(isPausedByViewer(isPlaying = true, userPausedManually = true))
    }

    @Test
    fun `a key press restarts the timers only for a manual pause`() {
        assertTrue(shouldRestartPauseTimers(isPlaying = false, userPausedManually = true, timersStarted = true, frameHeld = false))
        assertTrue(shouldRestartPauseTimers(isPlaying = false, userPausedManually = true, timersStarted = false, frameHeld = true))
        assertFalse(shouldRestartPauseTimers(isPlaying = false, userPausedManually = true, timersStarted = false, frameHeld = false))
        assertFalse(shouldRestartPauseTimers(isPlaying = true, userPausedManually = true, timersStarted = true, frameHeld = false))
        assertFalse(shouldRestartPauseTimers(isPlaying = false, userPausedManually = false, timersStarted = true, frameHeld = false))
    }
}

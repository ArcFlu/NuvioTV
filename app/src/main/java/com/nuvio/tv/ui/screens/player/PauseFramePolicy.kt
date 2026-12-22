package com.nuvio.tv.ui.screens.player

/**
 * Pausing is often about looking at the picture, so the controls get out of the way first and the
 * details screen (which dims the video) only comes much later.
 */
internal const val PAUSE_CLEAR_FRAME_DELAY_MS = 5_000L
internal const val PAUSE_DETAILS_DELAY_MS = 30_000L

/**
 * Down or Back pressed to clear the frame just after the controls faded by themselves means "clear it":
 * Down must not bring them back and Back must not exit the player.
 */
internal const val PAUSE_CLEAR_DISMISS_GRACE_MS = 1_500L

internal fun isDismissRightAfterPauseClear(clearedAtMs: Long, nowMs: Long): Boolean =
    clearedAtMs > 0L && nowMs - clearedAtMs in 0L until PAUSE_CLEAR_DISMISS_GRACE_MS

/** A key press while paused restarts the clear-frame and details timers. */
internal fun shouldRestartPauseTimers(
    isPlaying: Boolean,
    userPausedManually: Boolean,
    timersStarted: Boolean,
    frameHeld: Boolean
): Boolean = !isPlaying && userPausedManually && (timersStarted || frameHeld)

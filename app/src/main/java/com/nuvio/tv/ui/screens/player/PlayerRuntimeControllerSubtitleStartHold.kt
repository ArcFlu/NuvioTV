package com.nuvio.tv.ui.screens.player

import android.os.SystemClock
import android.util.Log
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.nuvio.tv.R
import com.nuvio.tv.ui.screens.player.audiosync.AudioSyncFallback
import com.nuvio.tv.ui.screens.player.autosync.AutoSyncPreferences
import com.nuvio.tv.ui.screens.player.autosync.AutoSyncState
import com.nuvio.tv.ui.screens.player.autosync.AutoSyncSyncedSubtitle
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** One quick search for the subtitle timing of [player]; see [SubtitleStartHoldPolicy]. */
internal class SubtitleStartHold(val player: ExoPlayer) {
    var job: Job? = null

    /** Shows the first frame and starts playback; set once that frame is rendered. */
    var reveal: (() -> Unit)? = null

    /** Playback no longer waits; the search goes on behind it. */
    var released = false
}

internal val PlayerRuntimeController.isHoldingStartForSubtitles: Boolean
    get() = subtitleStartHold?.released == false

/**
 * Called before [player] starts loading: listens to the audio from its first second, loads
 * further ahead, and keeps playback at the first frame for a moment in case the timing is known soon.
 */
internal fun PlayerRuntimeController.beginSubtitleStartHold(player: ExoPlayer, startPaused: Boolean, tunneled: Boolean) {
    cancelSubtitleStartHold()
    if (startPaused || tunneled || isPartySynced || isInBackground) return
    if (subtitleStartHoldDoneUrl == currentStreamUrl || subtitleDisabledByPersistedPreference) return
    if (!currentStreamUrl.startsWith("http", ignoreCase = true)) return
    AutoSyncPreferences.ensureLoaded(context)
    if (!AutoSyncPreferences.isEnabled(context)) return
    // Null when the audio sync is off.
    val audio = AudioSyncFallback.of(this) ?: return
    audio.listenFromStart()
    startHoldBuffer.active = true
    val hold = SubtitleStartHold(player)
    subtitleStartHold = hold
    hold.job = scope.launch { runSubtitleStartHold(hold) }
}

/** The first frame is ready: runs [reveal] now, or once the hold ends. */
internal fun PlayerRuntimeController.revealAfterSubtitleStartHold(reveal: () -> Unit) {
    val hold = subtitleStartHold
    if (hold == null || hold.released) reveal() else hold.reveal = reveal
}

/** Ends the hold without starting playback: another stream, a closing player or the background. */
internal fun PlayerRuntimeController.cancelSubtitleStartHold(revealPaused: Boolean = false) {
    val hold = subtitleStartHold ?: return
    subtitleStartHold = null
    startHoldBuffer.active = false
    AudioSyncFallback.endHold(this)
    hold.job?.cancel()
    if (revealPaused && !hold.released && hold.reveal != null) {
        _uiState.update { it.copy(showLoadingOverlay = false, loadingMessage = null) }
    }
}

private suspend fun PlayerRuntimeController.runSubtitleStartHold(hold: SubtitleStartHold) {
    var readyAtMs = 0L
    var syncSeenAtMs = 0L
    var lastUrl: String? = null
    var announced = false
    while (scope.isActive && subtitleStartHold === hold) {
        if (_exoPlayer !== hold.player) return cancelSubtitleStartHold()
        // Play was pressed (or a watchdog started a stuck player): that wins.
        if (!hold.released && hold.player.playWhenReady) releaseSubtitleStartHold(hold, "PLAY_PRESSED", readyAtMs)
        // Picking a subtitle stops the listening of the run before it.
        if (AutoSyncSyncedSubtitle.status.value == null) AudioSyncFallback.of(this)?.listenFromStart()
        val now = SystemClock.elapsedRealtime()
        if (readyAtMs == 0L && hold.player.playbackState == Player.STATE_READY) {
            readyAtMs = now
            syncSeenAtMs = now
        }
        if (readyAtMs != 0L) {
            if (hold.player.isCurrentMediaItemLive) return endSubtitleStartHold(hold, "LIVE", readyAtMs)
            val state = _uiState.value
            val url = state.selectedAddonSubtitle?.url
            val status = AutoSyncSyncedSubtitle.status.value?.takeIf { it.url == url }
            // A subtitle picked just now gets time for its sync to start.
            if (status?.state == AutoSyncState.IN_PROGRESS || url != lastUrl) syncSeenAtMs = now
            lastUrl = url
            val decision = SubtitleStartHoldPolicy.decide(
                SubtitleStartHoldPolicy.Input(
                    elapsedMs = now - readyAtMs,
                    subtitle = when {
                        url != null -> SubtitleStartHoldPolicy.Subtitle.ADDON
                        state.selectedSubtitleTrackIndex >= 0 -> SubtitleStartHoldPolicy.Subtitle.EMBEDDED
                        else -> SubtitleStartHoldPolicy.Subtitle.NONE
                    },
                    choosingSubtitle = pendingRestoredAddonSubtitle != null ||
                        (subtitleLanguageTargets().isNotEmpty() &&
                            (state.isLoadingAddonSubtitles || !hasScannedTextTracksOnce)),
                    syncIdleMs = now - syncSeenAtMs,
                    synced = url != null && (
                        AutoSyncSyncedSubtitle.details.value?.url == url ||
                            status?.state == AutoSyncState.SYNCED ||
                            status?.state == AutoSyncState.NOT_NEEDED
                        ),
                )
            )
            if (decision == SubtitleStartHoldPolicy.Decision.SEARCH) {
                if (!hold.released) releaseSubtitleStartHold(hold, decision.name, readyAtMs)
            } else if (decision != SubtitleStartHoldPolicy.Decision.HOLD) {
                // The new timing is published just before the retimed lines reach the screen.
                if (!hold.released && decision == SubtitleStartHoldPolicy.Decision.SYNCED) delay(APPLY_MS)
                return endSubtitleStartHold(hold, decision.name, readyAtMs)
            }
            if (!hold.released && !announced && hold.reveal != null) {
                announced = true
                setLoadingStatus(
                    phase = "syncing_subtitles",
                    message = context.getString(R.string.player_loading_syncing_subtitles),
                )
            }
        }
        delay(POLL_MS)
    }
}

private fun PlayerRuntimeController.endSubtitleStartHold(hold: SubtitleStartHold, reason: String, readyAtMs: Long) {
    if (subtitleStartHold !== hold) return
    subtitleStartHold = null
    subtitleStartHoldDoneUrl = currentStreamUrl
    startHoldBuffer.active = false
    val elapsedMs = if (readyAtMs == 0L) 0L else SystemClock.elapsedRealtime() - readyAtMs
    val player = hold.player
    Log.i(
        PlayerRuntimeController.TAG,
        "SUBTITLE_HOLD end reason=$reason elapsedMs=$elapsedMs played=${hold.released} " +
            "bufferedMs=${player.totalBufferedDuration} analysedMs=${AudioSyncFallback.of(this)?.analysedMs() ?: 0L} " +
            "offsetMs=${AutoSyncSyncedSubtitle.details.value?.offsetMsAt(player.currentPosition)} " +
            "via=${AutoSyncSyncedSubtitle.status.value?.via} state=${AutoSyncSyncedSubtitle.status.value?.state}"
    )
    AudioSyncFallback.endHold(this)
    // Nothing is being synced: no reason to keep listening.
    if (reason == SubtitleStartHoldPolicy.Decision.NOT_NEEDED.name || reason == "LIVE") AudioSyncFallback.stop(this)
    if (!hold.released) startHeldPlayback(hold)
}

/** Lets the film play while the search for its timing goes on. */
private fun PlayerRuntimeController.releaseSubtitleStartHold(hold: SubtitleStartHold, reason: String, readyAtMs: Long) {
    hold.released = true
    subtitleStartHoldDoneUrl = currentStreamUrl
    val heldMs = if (readyAtMs == 0L) 0L else SystemClock.elapsedRealtime() - readyAtMs
    Log.i(PlayerRuntimeController.TAG, "SUBTITLE_HOLD release reason=$reason heldMs=$heldMs")
    startHeldPlayback(hold)
}

private fun PlayerRuntimeController.startHeldPlayback(hold: SubtitleStartHold) {
    val player = hold.player
    val reveal = hold.reveal
    if (reveal != null) {
        reveal()
    } else if (player.playbackState == Player.STATE_READY && !userPausedManually) {
        // Prime the decoder as a normal start does; the first frame then reveals and plays.
        player.playWhenReady = true
    }
}

private const val POLL_MS = 100L
private const val APPLY_MS = 200L

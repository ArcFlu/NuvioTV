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

/** One wait at the first frame of [player]; see [SubtitleStartHoldPolicy]. */
internal class SubtitleStartHold(val player: ExoPlayer) {
    var job: Job? = null

    /** Shows the first frame and starts playback; set once that frame is rendered. */
    var reveal: (() -> Unit)? = null
}

internal val PlayerRuntimeController.isHoldingStartForSubtitles: Boolean
    get() = subtitleStartHold != null

/**
 * Called before [player] starts loading: listens to the audio from its first second, loads
 * further ahead, and keeps playback at the first frame until the subtitle's timing is known.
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
    if (hold == null) reveal() else hold.reveal = reveal
}

/** Ends the hold without starting playback: another stream, a closing player or the background. */
internal fun PlayerRuntimeController.cancelSubtitleStartHold(revealPaused: Boolean = false) {
    val hold = subtitleStartHold ?: return
    subtitleStartHold = null
    startHoldBuffer.active = false
    AudioSyncFallback.endHold(this)
    hold.job?.cancel()
    if (revealPaused && hold.reveal != null) {
        _uiState.update { it.copy(showLoadingOverlay = false, loadingMessage = null) }
    }
}

private suspend fun PlayerRuntimeController.runSubtitleStartHold(hold: SubtitleStartHold) {
    var readyAtMs = 0L
    var syncSeenAtMs = 0L
    var fullAtMs = 0L
    var announced = false
    while (scope.isActive && subtitleStartHold === hold) {
        if (_exoPlayer !== hold.player) return cancelSubtitleStartHold()
        // Play was pressed (or a watchdog started a stuck player): that wins.
        if (hold.player.playWhenReady) return endSubtitleStartHold(hold, "PLAY_PRESSED", readyAtMs)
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
            if (status?.state == AutoSyncState.IN_PROGRESS) syncSeenAtMs = now
            if (!startHoldBuffer.full) fullAtMs = 0L else if (fullAtMs == 0L) fullAtMs = now
            val decision = SubtitleStartHoldPolicy.decide(
                SubtitleStartHoldPolicy.Input(
                    heldMs = now - readyAtMs,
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
                    bufferFullMs = if (fullAtMs == 0L) 0L else now - fullAtMs,
                )
            )
            if (decision != SubtitleStartHoldPolicy.Decision.HOLD) {
                // The new timing is published just before the retimed lines reach the screen.
                if (decision == SubtitleStartHoldPolicy.Decision.SYNCED) delay(APPLY_MS)
                return endSubtitleStartHold(hold, decision.name, readyAtMs)
            }
            if (!announced && hold.reveal != null) {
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
    val heldMs = if (readyAtMs == 0L) 0L else SystemClock.elapsedRealtime() - readyAtMs
    val player = hold.player
    Log.i(
        PlayerRuntimeController.TAG,
        "SUBTITLE_HOLD end reason=$reason heldMs=$heldMs " +
            "bufferedMs=${player.totalBufferedDuration} analysedMs=${AudioSyncFallback.of(this)?.analysedMs() ?: 0L} " +
            "offsetMs=${AutoSyncSyncedSubtitle.details.value?.offsetMsAt(player.currentPosition)} " +
            "via=${AutoSyncSyncedSubtitle.status.value?.via} state=${AutoSyncSyncedSubtitle.status.value?.state}"
    )
    AudioSyncFallback.endHold(this)
    // Nothing is being synced: no reason to keep listening.
    if (reason == SubtitleStartHoldPolicy.Decision.NOT_NEEDED.name || reason == "LIVE") AudioSyncFallback.stop(this)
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

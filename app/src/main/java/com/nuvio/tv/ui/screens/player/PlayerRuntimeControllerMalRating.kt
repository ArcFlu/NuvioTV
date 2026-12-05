package com.nuvio.tv.ui.screens.player

import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val MAL_CHECK_TIMEOUT_MS = 5_000L

/**
 * After an anime's last episode ended, asks MyAnimeList whether the title is finished airing and
 * still unrated. The player stays open while the check runs, then shows the rating card or leaves
 * as usual. Does nothing when MyAnimeList is not connected or the title is not an anime.
 */
internal fun PlayerRuntimeController.startMalRatingCheck() {
    if (!malRatingPrompter.isConnected) return
    val media = currentScrobbleItem ?: buildScrobbleItem() ?: return
    _uiState.update { it.copy(malRateCheckPending = true, malRatePrompt = null) }
    scope.launch {
        val prompt = try {
            withTimeoutOrNull(MAL_CHECK_TIMEOUT_MS) { malRatingPrompter.promptFor(media) }
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
        _uiState.update { it.copy(malRateCheckPending = false, malRatePrompt = prompt) }
    }
}

internal fun PlayerRuntimeController.dismissMalRatePrompt() {
    _uiState.update { it.copy(malRateCheckPending = false, malRatePrompt = null) }
}

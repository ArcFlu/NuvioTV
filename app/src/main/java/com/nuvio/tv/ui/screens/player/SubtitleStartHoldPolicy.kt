package com.nuvio.tv.ui.screens.player

/**
 * Whether to keep looking for the subtitle's timing at full speed. Playback waits at its first
 * frame only for [MAX_HOLD_MS], enough for a timing saved earlier; after that the search goes on
 * behind the running film until [MAX_SEARCH_MS].
 */
internal object SubtitleStartHoldPolicy {
    enum class Subtitle { NONE, EMBEDDED, ADDON }

    data class Input(
        /** Time since the player was first ready to play. */
        val elapsedMs: Long,
        val subtitle: Subtitle,
        /** No subtitle is picked yet, but one may be: add-ons or tracks are still being read. */
        val choosingSubtitle: Boolean,
        /** Time since a sync of the picked subtitle was last running; 0 while it runs. */
        val syncIdleMs: Long,
        /** A sync found a timing for the picked subtitle and applied it. */
        val synced: Boolean,
    )

    enum class Decision { HOLD, SEARCH, SYNCED, NOT_NEEDED, TIMEOUT }

    fun decide(input: Input): Decision = when {
        input.synced -> Decision.SYNCED
        input.subtitle == Subtitle.EMBEDDED -> Decision.NOT_NEEDED
        input.elapsedMs >= MAX_SEARCH_MS -> Decision.TIMEOUT
        input.subtitle == Subtitle.NONE && !input.choosingSubtitle && input.elapsedMs >= SETTLE_MS -> Decision.NOT_NEEDED
        input.subtitle == Subtitle.ADDON && input.syncIdleMs >= SETTLE_MS -> Decision.NOT_NEEDED
        input.elapsedMs >= MAX_HOLD_MS -> Decision.SEARCH
        else -> Decision.HOLD
    }

    const val MAX_HOLD_MS = 3_000L
    const val MAX_SEARCH_MS = 60_000L
    /** Picking a subtitle, starting its sync and handing over to the audio are separate steps. */
    const val SETTLE_MS = 700L
}

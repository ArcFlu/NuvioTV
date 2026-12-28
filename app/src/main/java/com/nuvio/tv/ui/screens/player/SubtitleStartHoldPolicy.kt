package com.nuvio.tv.ui.screens.player

/**
 * Whether playback should still wait at its first frame for the subtitle sync, so subtitles are
 * never shown at a timing that is about to be corrected.
 */
internal object SubtitleStartHoldPolicy {
    enum class Subtitle { NONE, EMBEDDED, ADDON }

    data class Input(
        /** Time since the player was first ready to play. */
        val heldMs: Long,
        val subtitle: Subtitle,
        /** No subtitle is picked yet, but one may be: add-ons or tracks are still being read. */
        val choosingSubtitle: Boolean,
        /** Time since a sync of the picked subtitle was last running; 0 while it runs. */
        val syncIdleMs: Long,
        /** A sync found a timing for the picked subtitle and applied it. */
        val synced: Boolean,
        /** Time since the hold loaded all the audio it may; 0 while it still loads. */
        val bufferFullMs: Long,
    )

    enum class Decision { HOLD, SYNCED, NOT_NEEDED, NO_MORE_AUDIO, TIMEOUT }

    fun decide(input: Input): Decision = when {
        input.synced -> Decision.SYNCED
        input.subtitle == Subtitle.EMBEDDED -> Decision.NOT_NEEDED
        input.heldMs >= MAX_HOLD_MS -> Decision.TIMEOUT
        input.subtitle == Subtitle.NONE ->
            if (input.choosingSubtitle && input.heldMs < MAX_CHOOSING_MS) Decision.HOLD
            else if (input.heldMs < SETTLE_MS) Decision.HOLD
            else Decision.NOT_NEEDED
        input.syncIdleMs >= SETTLE_MS -> Decision.NOT_NEEDED
        input.bufferFullMs >= ANALYSE_REST_MS -> Decision.NO_MORE_AUDIO
        else -> Decision.HOLD
    }

    const val MAX_HOLD_MS = 20_000L
    const val MAX_CHOOSING_MS = 6_000L
    /** Picking a subtitle, starting its sync and handing over to the audio are separate steps. */
    const val SETTLE_MS = 700L
    /** After the last audio arrived, time to finish analysing it. */
    const val ANALYSE_REST_MS = 8_000L
}

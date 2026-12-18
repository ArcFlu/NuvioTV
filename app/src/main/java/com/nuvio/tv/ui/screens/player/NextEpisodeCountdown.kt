package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.data.repository.SkipInterval

/**
 * Pure trigger logic for the next-episode card and its countdown.
 *
 * The countdown is driven by playback position (card start + countdown = trigger), so pausing holds it
 * and seeking back resets it without any extra state. Dismissal (Back / Cancel) is the only flag.
 */
internal const val NEXT_EPISODE_COUNTDOWN_DEFAULT_SEC = 10
internal val NEXT_EPISODE_COUNTDOWN_OPTIONS = listOf(5, 10, 15)

internal fun normalizeNextEpisodeCountdownSeconds(raw: Int?): Int =
    if (raw == null) NEXT_EPISODE_COUNTDOWN_DEFAULT_SEC
    else NEXT_EPISODE_COUNTDOWN_OPTIONS.minByOrNull { kotlin.math.abs(it - raw) } ?: NEXT_EPISODE_COUNTDOWN_DEFAULT_SEC

internal object NextEpisodeCountdown {
    /** Without outro data the card appears this long before the end. */
    const val FALLBACK_WINDOW_MS = 35_000L

    /** More than this much video after the credits/outro segment holds the card until the last countdown. */
    const val STINGER_TAIL_MS = 35_000L

    /** The existing source search + "playing via" countdown takes over for the last stretch. */
    const val HANDOFF_MS = 3_000L

    /** The card must have been on screen this long before anything auto-advances. */
    const val MIN_VISIBLE_MS = 1_000L

    /** Position at which the card appears, or null when the duration is unknown. */
    fun cardStartMs(
        durationMs: Long,
        skipIntervals: List<SkipInterval>,
        countdownSec: Int,
        skipButtonSec: Int
    ): Long? {
        if (durationMs <= 0L) return null
        val countdownMs = countdownSec * 1_000L
        val outros = skipIntervals.filter { it.type in PlayerNextEpisodeRules.OUTRO_SEGMENT_TYPES }
        if (outros.isEmpty()) {
            return (durationMs - maxOf(FALLBACK_WINDOW_MS, countdownMs)).coerceAtLeast(0L)
        }
        val latest = outros.maxByOrNull { it.endTime }!!
        val outroStartMs = (outros.minOf { it.startTime } * 1_000.0).toLong()
        // Heuristic scenes are ignored here: the stinger rule below covers long tails.
        val scene = latest.followingPostCreditsScene(skipIntervals, durationMs)?.takeIf { it.provider != "heuristic" }
        val outroEndMs = (latest.endTime * 1_000.0).toLong()
        val baseMs = if (scene != null) (scene.endTime * 1_000.0).toLong() else outroEndMs
        // Stinger rule: a long tail after the credits is held back, the countdown runs in the last seconds.
        if (durationMs - baseMs > STINGER_TAIL_MS) return (durationMs - countdownMs).coerceAtLeast(0L)
        // Credits end -> card; if they run to the very end, show it in time for the countdown,
        // but never before the Skip outro button has had its own time on screen.
        val latestStart = durationMs - countdownMs
        val skipButtonDoneMs = outroStartMs + skipButtonSec * 1_000L
        return minOf(baseMs, maxOf(latestStart, skipButtonDoneMs)).coerceIn(0L, durationMs)
    }

    data class Decision(
        val show: Boolean,
        /** Whole seconds until auto-advance, or null when auto-advance is off. */
        val remainingSec: Int?,
        /** 0..1 progress of the countdown, for the fill on the button. */
        val fraction: Float,
        /** True when the source search / final "playing via" countdown should start now. */
        val startHandoff: Boolean
    )

    private val HIDDEN = Decision(false, null, 0f, false)

    fun decide(
        positionMs: Long,
        durationMs: Long,
        skipIntervals: List<SkipInterval>,
        hasNext: Boolean,
        autoplayEnabled: Boolean,
        dismissed: Boolean,
        countdownSec: Int,
        skipButtonSec: Int,
        visibleForMs: Long
    ): Decision {
        if (!hasNext || dismissed) return HIDDEN
        if (durationMs > 0L && positionMs > durationMs + PlayerNextEpisodeRules.END_OF_VIDEO_EPSILON_MS) return HIDDEN
        val start = cardStartMs(durationMs, skipIntervals, countdownSec, skipButtonSec) ?: return HIDDEN
        if (positionMs < start) return HIDDEN
        if (!autoplayEnabled) return Decision(true, null, 0f, false)
        val totalMs = (countdownSec * 1_000L).coerceAtLeast(1L)
        val remainingMs = (start + totalMs - positionMs).coerceIn(0L, totalMs)
        val remainingSec = ((remainingMs + 999L) / 1_000L).toInt()
        val fraction = 1f - remainingMs.toFloat() / totalMs.toFloat()
        val handoff = remainingMs <= HANDOFF_MS && visibleForMs >= MIN_VISIBLE_MS
        return Decision(true, remainingSec, fraction, handoff)
    }
}

package com.nuvio.tv.ui.screens.player

import android.graphics.Typeface

/**
 * How far to lift unpositioned subtitles above the player's bottom UI.
 *
 * When the subtitle overlay or style panel is open, lift is disabled so the
 * configured bottom offset is shown and can be previewed while adjusting it.
 */
internal fun computeSubtitleLiftPx(
    previewConfiguredPosition: Boolean,
    controlsVisible: Boolean,
    controlsClearancePx: Float,
    fallbackControlsLiftPx: Float,
    skipVisible: Boolean,
    skipClearancePx: Float,
    postPlayVisible: Boolean,
    postPlayClearancePx: Float,
    seekVisible: Boolean,
    seekClearancePx: Float,
): Float {
    if (previewConfiguredPosition) return 0f
    return maxOf(
        if (controlsVisible) {
            controlsClearancePx.takeIf { it > 0f } ?: fallbackControlsLiftPx
        } else {
            0f
        },
        if (skipVisible) skipClearancePx else 0f,
        if (postPlayVisible) postPlayClearancePx else 0f,
        if (seekVisible) seekClearancePx else 0f,
    )
}

internal const val SUBTITLE_LIFT_DROP_TIMEOUT_MS = 3_000L

internal fun shouldApplySubtitleLiftImmediately(
    isPlaying: Boolean,
    previewConfiguredPosition: Boolean,
    controlsVisible: Boolean
): Boolean = !isPlaying || previewConfiguredPosition || !controlsVisible

internal data class SubtitleLiftDecision(
    val appliedLiftPx: Float,
    val pendingDropCueVersion: Long?
)

internal fun nextSubtitleLift(
    targetLiftPx: Float,
    appliedLiftPx: Float,
    cueVersion: Long,
    cueVisible: Boolean,
    applyImmediately: Boolean,
    pendingDropCueVersion: Long?,
    dropTimedOut: Boolean
): SubtitleLiftDecision {
    if (targetLiftPx >= appliedLiftPx || !cueVisible || applyImmediately || dropTimedOut) {
        return SubtitleLiftDecision(targetLiftPx, null)
    }
    if (pendingDropCueVersion == null) return SubtitleLiftDecision(appliedLiftPx, cueVersion)
    if (cueVersion != pendingDropCueVersion) return SubtitleLiftDecision(targetLiftPx, null)
    return SubtitleLiftDecision(appliedLiftPx, pendingDropCueVersion)
}

internal data class SubtitleTextMetrics(
    val textSizePx: Float,
    val bold: Boolean,
    val scaleX: Float,
    val innerPaddingPx: Float,
    val wrapWidthPx: Float,
    val centerXPx: Float,
    val typeface: Typeface? = null
)

internal fun SubtitleTextMetrics.forStyledRenderer(typeface: Typeface?): SubtitleTextMetrics {
    val paddingPx = styledSubtitlePaddingXPx(textSizePx)
    return copy(
        innerPaddingPx = paddingPx,
        wrapWidthPx = (wrapWidthPx + (innerPaddingPx - paddingPx) * 2f).coerceAtLeast(0f),
        typeface = typeface
    )
}

internal fun subtitleBlockWidthPx(
    text: String,
    metrics: SubtitleTextMetrics,
    measureLine: (String) -> Float
): Float {
    val widestLine = text.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .maxOfOrNull(measureLine) ?: return 0f
    return (minOf(widestLine, metrics.wrapWidthPx) + metrics.innerPaddingPx * 2f) * metrics.scaleX
}

/** No line takes no room, so a gap between lines must not raise the lift; a bitmap line has no known width. */
internal fun subtitleLineWidthForLiftPx(cue: SubtitleCueState, measure: (String) -> Float): Float? = when {
    !cue.visible -> 0f
    cue.hasBitmap -> null
    else -> measure(cue.text)
}

/** Whether the line fits between the title (left, if any) and the icon row (right). Unknown sizes never fit. */
internal fun subtitleFitsBesideControls(
    blockWidthPx: Float?,
    centerXPx: Float,
    titleRightPx: Float,
    iconsLeftPx: Float,
    marginPx: Float
): Boolean {
    if (blockWidthPx == null || iconsLeftPx <= 0f) return false
    val half = blockWidthPx / 2f + marginPx
    return centerXPx + half <= iconsLeftPx && (titleRightPx <= 0f || centerXPx - half >= titleRightPx)
}

internal fun effectiveSubtitleControlsClearancePx(
    fullClearancePx: Float,
    progressBarClearancePx: Float,
    fitsBesideControls: Boolean
): Float =
    // Sit just above the bar only when the line touches neither the title nor the icon row; otherwise clear them all.
    if (fitsBesideControls && progressBarClearancePx > 0f) {
        minOf(progressBarClearancePx, fullClearancePx)
    } else {
        fullClearancePx
    }

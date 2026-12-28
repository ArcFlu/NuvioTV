package com.nuvio.tv.ui.util

import android.os.Build
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp

/**
 * Whether an episode description is hidden as a spoiler: only episodes still ahead of the viewer.
 * Watched episodes, the one being watched or up next ([isCurrent]) and revealed ones stay readable.
 */
internal fun shouldHideEpisodeDescription(
    description: String?,
    blurUnwatched: Boolean,
    isWatched: Boolean,
    isCurrent: Boolean,
    isRevealed: Boolean
): Boolean = blurUnwatched && !isWatched && !isCurrent && !isRevealed && !description.isNullOrBlank()

/** Blurs the text, or leaves its space empty on Android versions that cannot blur (before 12). */
internal fun Modifier.episodeDescriptionSpoiler(hidden: Boolean): Modifier = when {
    !hidden -> this
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> clearAndSetSemantics { }.blur(8.dp)
    else -> clearAndSetSemantics { }.drawWithContent { }
}

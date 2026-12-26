package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.domain.model.Subtitle

private val EPISODE_MARKER = Regex("""s(\d{1,2})[ ._-]*e(\d{1,4})|\b(\d{1,2})x(\d{2,3})\b|\b(?:episode|ep|e)[ ._-]*(\d{1,4})\b""")
private val SUBTITLE_EXTENSION = Regex("""\.(srt|ass|ssa|vtt|sub|smi)$""")
private val TOKEN_SEPARATOR = Regex("""[^\p{L}\p{N}]+""")
private val EPISODE_ONLY_TOKEN = Regex("""\d+|\d{5,}v|(?=.*\d)[0-9a-f]{8}""")

/** What the add-on says this subtitle was made for, or null when it says nothing. */
internal val Subtitle.releaseHint: String?
    get() = releaseName?.takeIf { it.isNotBlank() } ?: label?.takeIf { it.isNotBlank() }

/** The parts of a release name that stay the same from one episode to the next. */
internal fun subtitleReleaseTokens(releaseName: String?): Set<String> {
    if (releaseName.isNullOrBlank()) return emptySet()
    return releaseName.trim().lowercase()
        .replace(SUBTITLE_EXTENSION, "")
        .replace(EPISODE_MARKER, " ")
        .split(TOKEN_SEPARATOR)
        .filterTo(linkedSetOf()) { it.isNotEmpty() && !EPISODE_ONLY_TOKEN.matches(it) }
}

/** True when the name carries another episode's number: add-ons do list files under the wrong episode. */
internal fun namesAnotherEpisode(releaseName: String?, season: Int?, episode: Int?): Boolean {
    if (releaseName == null || season == null || episode == null) return false
    val match = EPISODE_MARKER.find(releaseName.lowercase()) ?: return false
    val namedSeason = (match.groupValues[1].ifEmpty { match.groupValues[3] }).toIntOrNull() ?: return false
    val namedEpisode = (match.groupValues[2].ifEmpty { match.groupValues[4] }).toIntOrNull() ?: return false
    return namedSeason == season && namedEpisode != episode
}

/**
 * The subtitle on this episode that continues the one picked on an earlier episode of the series.
 *
 * Subtitle ids and list order change with every episode, so the release name (minus the episode
 * number) is what identifies "the same subtitle". While add-ons are still answering only a certain
 * match is returned, so a better one that arrives later is not missed.
 */
internal fun findSeriesSubtitle(
    candidates: List<Subtitle>,
    remembered: PlayerRuntimeController.RememberedSubtitleSelection.Addon,
    season: Int?,
    episode: Int?,
    stillLoading: Boolean
): Subtitle? {
    val sameAddon = candidates.filter { it.addonName == remembered.addonName }
    sameAddon.firstOrNull { it.id == remembered.id }?.let { return it }

    val sameLanguage = sameAddon.filter { PlayerSubtitleUtils.matchesLanguageCode(it.lang, remembered.language) }
    val (wrongEpisode, usable) = sameLanguage.partition { namesAnotherEpisode(it.releaseHint, season, episode) }
    val target = subtitleReleaseTokens(remembered.releaseName)
    if (target.isNotEmpty()) {
        usable.firstOrNull { subtitleReleaseTokens(it.releaseHint) == target }?.let { return it }
    }
    if (stillLoading) return null
    // maxByOrNull keeps the first of equals, so without a release name this is the add-on's own order.
    return usable.ifEmpty { wrongEpisode }.maxByOrNull { releaseSimilarity(target, subtitleReleaseTokens(it.releaseHint)) }
}

private fun releaseSimilarity(a: Set<String>, b: Set<String>): Float =
    if (a.isEmpty() || b.isEmpty()) 0f else 2f * a.count { it in b } / (a.size + b.size)

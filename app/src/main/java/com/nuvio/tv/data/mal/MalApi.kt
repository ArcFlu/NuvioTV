package com.nuvio.tv.data.mal

import android.util.Log
import com.nuvio.tv.core.tracking.TrackingExternalIds
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val ANI_ZIP_MAPPINGS = "https://api.ani.zip/mappings"

internal object MalStatus {
    const val WATCHING = "watching"
    const val COMPLETED = "completed"
    const val PLAN_TO_WATCH = "plan_to_watch"
    const val FINISHED_AIRING = "finished_airing"
}

@Serializable
internal data class MalListStatus(
    val status: String? = null,
    @SerialName("num_episodes_watched") val numEpisodesWatched: Int = 0,
    val score: Int = 0
)

@Serializable
internal data class MalAnimeInfo(
    val id: Long = 0,
    val title: String = "",
    val status: String? = null,
    @SerialName("num_episodes") val numEpisodes: Int = 0,
    @SerialName("my_list_status") val myListStatus: MalListStatus? = null
)

@Serializable
internal data class MalListNode(
    val id: Long = 0,
    val title: String? = null,
    @SerialName("start_date") val startDate: String? = null,
    @SerialName("alternative_titles") val alternativeTitles: MalAlternativeTitles? = null
)

@Serializable
internal data class MalAlternativeTitles(val en: String? = null)

@Serializable
internal data class MalListItem(val node: MalListNode = MalListNode())

@Serializable
internal data class MalListPaging(val next: String? = null)

@Serializable
internal data class MalListPage(val data: List<MalListItem> = emptyList(), val paging: MalListPaging? = null)

/**
 * Turns MAL API v2's ISO start date ("2026-04-08", "2026-04" or "2026") into the dd-mm-yyyy form
 * [parseMalStartDate] reads, with "00" for the parts MAL does not know.
 */
internal fun malIsoDateToDisplay(iso: String?): String? {
    val parts = iso?.split("-") ?: return null
    val year = parts.getOrNull(0)?.takeIf { it.length == 4 && it.toIntOrNull() != null } ?: return null
    val month = parts.getOrNull(1)?.takeIf { it.toIntOrNull() != null } ?: "00"
    val day = parts.getOrNull(2)?.takeIf { it.toIntOrNull() != null } ?: "00"
    return "$day-$month-$year"
}

internal fun MalListNode.toPublicEntry() = MalPublicListEntry(
    animeId = id,
    title = title,
    titleEnglish = alternativeTitles?.en?.takeIf { it.isNotBlank() },
    startDate = malIsoDateToDisplay(startDate)
)

internal class MalApiException(val status: Int) : Exception("MyAnimeList request failed ($status)")

private val malJson = Json { ignoreUnknownKeys = true }

internal fun malScoreToRating(score: Int): Double? = score.takeIf { it in 1..10 }?.toDouble()

/** Form body for a score-only update: the list status and progress stay as they are. */
internal fun malScoreForm(score: Int?): String = "score=${(score ?: 0).coerceIn(0, 10)}"

/** Form body for the finish-of-anime rating: the score plus the completed status. */
internal fun malFinishRatingForm(score: Int): String =
    "status=completed&score=${score.coerceIn(1, 10)}"

internal fun malUpdateForm(update: MalUpdate): String = buildList {
    add("status=${update.status}")
    update.numWatchedEpisodes?.let { add("num_watched_episodes=$it") }
}.joinToString("&")

@Singleton
class MalApi @Inject constructor(
    private val http: MalHttp,
    private val auth: MalAuthRepository
) {
    internal suspend fun anime(malId: Long): MalAnimeInfo? {
        val headers = auth.authorizedHeaders() ?: return null
        val response = http.request(
            "GET",
            "$MAL_API_BASE/anime/$malId?fields=title,status,num_episodes,my_list_status",
            headers
        )
        if (response.status == 404) return null
        if (response.status !in 200..299) throw MalApiException(response.status)
        return malJson.decodeFromString<MalAnimeInfo>(response.body)
    }

    /**
     * The main series of a side story such as an OVA or special: the first related entry (parent
     * story, then prequel, then sequel) that MAL types as TV or movie. Null when there is none.
     */
    internal suspend fun parentStory(malId: Long): Long? {
        val headers = auth.authorizedHeaders() ?: return null
        val response = http.request("GET", "$MAL_API_BASE/anime/$malId?fields=related_anime", headers)
        if (response.status !in 200..299) {
            Log.d("MalApi", "related lookup for mal=$malId failed: HTTP ${response.status}")
            return null
        }
        for (candidate in parseMalMainSeriesCandidates(response.body)) {
            val typed = http.request("GET", "$MAL_API_BASE/anime/$candidate?fields=media_type", headers)
            if (typed.status !in 200..299) continue
            val mediaType = runCatching { malJson.decodeFromString<MalMediaTypeResponse>(typed.body) }
                .getOrNull()?.mediaType
            if (isMainMalMediaType(mediaType)) {
                Log.d("MalApi", "mal=$malId is a side story of mal=$candidate ($mediaType)")
                return candidate
            }
        }
        Log.d("MalApi", "mal=$malId related=${malRelationSummary(response.body)}: no main series found")
        return null
    }

    /** The signed-in user's Plan To Watch list with start dates (works for private lists). */
    internal suspend fun planToWatch(): List<MalPublicListEntry>? {
        val headers = auth.authorizedHeaders() ?: return null
        val entries = mutableListOf<MalPublicListEntry>()
        var url: String? = "$MAL_API_BASE/users/@me/animelist?status=plan_to_watch" +
            "&fields=start_date,alternative_titles&limit=100&nsfw=true"
        var pages = 0
        while (url != null && pages < 50) {
            val response = http.request("GET", url, headers)
            if (response.status !in 200..299) throw MalApiException(response.status)
            val page = malJson.decodeFromString<MalListPage>(response.body)
            entries += page.data.map { it.node.toPublicEntry() }
            url = page.paging?.next
            pages++
        }
        return entries
    }

    internal suspend fun updateStatus(malId: Long, update: MalUpdate): Boolean =
        put(malId, malUpdateForm(update))

    /** Sets only the score (0 clears it). */
    internal suspend fun setScore(malId: Long, score: Int): Boolean = put(malId, malScoreForm(score))

    /** Rates a finished anime and marks it completed. */
    internal suspend fun rateFinished(malId: Long, score: Int): Boolean = put(malId, malFinishRatingForm(score))

    private suspend fun put(malId: Long, form: String): Boolean {
        val headers = auth.authorizedHeaders() ?: return false
        val response = http.request(
            method = "PUT",
            url = "$MAL_API_BASE/anime/$malId/my_list_status",
            headers = headers + mapOf("Content-Type" to "application/x-www-form-urlencoded"),
            formBody = form
        )
        if (response.status !in 200..299) throw MalApiException(response.status)
        return true
    }
}

@Serializable
private data class AniZipResponse(val mappings: AniZipMappings? = null)

@Serializable
private data class AniZipMappings(
    @SerialName("mal_id") val malId: Long? = null,
    val type: String? = null
)

/** ani.zip's media type for the mapped entry ("TV", "MOVIE", "OVA", "SPECIAL", ...), upper-cased. */
internal fun parseAniZipType(body: String): String? =
    runCatching { malJson.decodeFromString<AniZipResponse>(body).mappings?.type }
        .getOrNull()?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }

/** True for the entries that are the show itself; OVAs, specials and music videos are side stories. */
internal fun isMainAniZipType(type: String?): Boolean = type == null || type == "TV" || type == "MOVIE"

@Serializable
internal data class MalRelatedAnime(
    val node: MalListNode = MalListNode(),
    @SerialName("relation_type") val relationType: String? = null
)

@Serializable
internal data class MalRelatedResponse(@SerialName("related_anime") val related: List<MalRelatedAnime> = emptyList())

/**
 * Related entries that may be the main series of a side story, best first: its parent story, then
 * its prequel or sequel (MAL links an "episode 0" OVA to the series as a sequel).
 */
internal fun parseMalMainSeriesCandidates(body: String): List<Long> {
    val related = runCatching { malJson.decodeFromString<MalRelatedResponse>(body) }.getOrNull()?.related
        ?: return emptyList()
    return listOf("parent_story", "prequel", "sequel")
        .mapNotNull { type -> related.firstOrNull { it.relationType == type && it.node.id > 0 }?.node?.id }
        .distinct()
}

@Serializable
internal data class MalMediaTypeResponse(@SerialName("media_type") val mediaType: String? = null)

/** True for MAL media types that are the show itself (TV or movie). */
internal fun isMainMalMediaType(mediaType: String?): Boolean =
    mediaType?.lowercase() == "tv" || mediaType?.lowercase() == "movie"

/** "relation_type:id" pairs of a related-anime response, for the log. */
internal fun malRelationSummary(body: String): String =
    runCatching { malJson.decodeFromString<MalRelatedResponse>(body) }.getOrNull()
        ?.related?.joinToString(",") { "${it.relationType}:${it.node.id}" } ?: "unreadable"

internal fun parseAniZipMalId(body: String): Long? =
    runCatching { malJson.decodeFromString<AniZipResponse>(body).mappings?.malId }
        .getOrNull()?.takeIf { it > 0 }

/** The ani.zip query for [ids], or null when none of them can identify an anime there. */
internal fun aniZipQueryFor(ids: TrackingExternalIds, season: Int?): String? = when {
    ids.kitsu != null -> "kitsu_id=${ids.kitsu}"
    // IMDb ids name the whole show, which ani.zip maps to its first season only.
    !ids.imdb.isNullOrBlank() && (season == null || season <= 1) ->
        "imdb_id=${URLEncoder.encode(ids.imdb, "UTF-8")}"
    else -> null
}

/**
 * Maps IMDb/Kitsu/MAL ids to a MAL id. A 404 from ani.zip means the title is not an anime. An IMDb id
 * can map to an OVA or special that shares the show's id, so a side story found that way is replaced
 * by its parent story through [parentOf] (the entry itself is kept when it has none).
 */
@Singleton
class MalIdResolver internal constructor(
    private val http: MalHttp,
    private val parentOf: suspend (Long) -> Long?
) {
    @Inject
    constructor(http: MalHttp, api: MalApi) : this(http, { id -> api.parentStory(id) })

    internal constructor(http: MalHttp) : this(http, { null })

    private val cache = mutableMapOf<String, Long?>()
    private val lock = Mutex()

    suspend fun resolve(ids: TrackingExternalIds, season: Int?): Long? {
        ids.mal?.let { return it }
        val query = aniZipQueryFor(ids, season) ?: return null
        lock.withLock { if (cache.containsKey(query)) return cache[query] }
        val response = try {
            http.request("GET", "$ANI_ZIP_MAPPINGS?$query", mapOf("Accept" to "application/json"))
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            return null
        }
        var malId = when {
            response.status == 404 -> null
            response.status in 200..299 -> parseAniZipMalId(response.body)
            else -> return null // transient: do not cache
        }
        if (malId != null && query.startsWith("imdb_id=") && !isMainAniZipType(parseAniZipType(response.body))) {
            val parent = try {
                parentOf(malId)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                return malId // transient: use the entry now, look again next time
            }
            if (parent != null) malId = parent
        }
        lock.withLock { cache[query] = malId }
        return malId
    }
}

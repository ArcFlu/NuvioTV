package com.nuvio.tv.data.mal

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
private data class AniZipMappings(@SerialName("mal_id") val malId: Long? = null)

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

/** Maps IMDb/Kitsu/MAL ids to a MAL id. A 404 from ani.zip means the title is not an anime. */
@Singleton
class MalIdResolver @Inject constructor(private val http: MalHttp) {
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
        val malId = when {
            response.status == 404 -> null
            response.status in 200..299 -> parseAniZipMalId(response.body)
            else -> return null // transient: do not cache
        }
        lock.withLock { cache[query] = malId }
        return malId
    }
}

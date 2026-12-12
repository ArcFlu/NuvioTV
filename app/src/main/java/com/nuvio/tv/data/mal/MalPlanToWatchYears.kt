package com.nuvio.tv.data.mal

import com.nuvio.tv.domain.model.CatalogRow
import com.nuvio.tv.domain.model.MetaPreview
import android.util.Log
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The MAL Plan To Watch catalog of the mal-stremio addon. */
const val MAL_PLAN_TO_WATCH_ADDON_ID = "com.sagetendo.mal-stremio-addon"
const val MAL_PLAN_TO_WATCH_CATALOG_ID = "plan_to_watch"

fun CatalogRow.isMalPlanToWatch(): Boolean =
    addonId == MAL_PLAN_TO_WATCH_ADDON_ID && catalogId == MAL_PLAN_TO_WATCH_CATALOG_ID

@Serializable
internal data class MalPublicListEntry(
    @SerialName("anime_id") val animeId: Long = 0,
    @SerialName("anime_title") val title: String? = null,
    @SerialName("anime_title_eng") val titleEnglish: String? = null,
    @SerialName("anime_start_date_string") val startDate: String? = null
)

/** A MAL start date. [month] and [day] are 0 when MAL shows "00" (unknown). */
internal data class MalStartDate(val year: Int, val month: Int, val day: Int)

/** Parses MAL's dd-mm-yy ("00" = unknown); null when the title has no announced date. */
internal fun parseMalStartDate(raw: String?): MalStartDate? {
    val parts = raw?.split("-") ?: return null
    if (parts.size != 3) return null
    val day = parts[0].toIntOrNull() ?: return null
    val month = parts[1].toIntOrNull() ?: return null
    val yy = parts[2].toIntOrNull() ?: return null
    if (parts[2] == "00" && day == 0 && month == 0) return null
    val year = if (parts[2].length == 4) yy else if (yy >= 70) 1900 + yy else 2000 + yy
    return MalStartDate(year, month, day)
}

internal class PlanToWatchBucket(val label: String, val range: IntRange)

/** This year and later, the previous four years one by one, then fixed ranges. */
internal fun planToWatchBuckets(currentYear: Int): List<PlanToWatchBucket> = buildList {
    add(PlanToWatchBucket("$currentYear+", currentYear..Int.MAX_VALUE))
    for (year in currentYear - 1 downTo currentYear - 4) add(PlanToWatchBucket("$year", year..year))
    add(PlanToWatchBucket("2020-21", 2020..2021))
    add(PlanToWatchBucket("2015-19", 2015..2019))
    add(PlanToWatchBucket("2010-14", 2010..2014))
    add(PlanToWatchBucket("2000-09", 2000..2009))
    add(PlanToWatchBucket("Before 2000", Int.MIN_VALUE..1999))
}

private fun normalizeTitle(title: String): String = title.lowercase().filter { it.isLetterOrDigit() }

/** Start dates of the user's public Plan To Watch list, looked up by MAL id or title. */
internal class MalPlanToWatchDates(entries: List<MalPublicListEntry>) {
    private val byId = entries.associate { it.animeId to parseMalStartDate(it.startDate) }
    private val byTitle = buildMap<String, MalStartDate?> {
        entries.forEach { entry ->
            val date = parseMalStartDate(entry.startDate)
            listOfNotNull(entry.title, entry.titleEnglish).forEach { putIfAbsent(normalizeTitle(it), date) }
        }
    }

    fun dateOf(item: MetaPreview): MalStartDate? {
        item.id.substringAfterLast(':').toLongOrNull()?.let { id -> if (id in byId) return byId[id] }
        return byTitle[normalizeTitle(item.name)]
    }
}

/** Newest first by start date; titles without one keep their order at the end. */
internal fun List<MetaPreview>.sortedByMalStartDate(dates: MalPlanToWatchDates): List<MetaPreview> =
    sortedWith(
        compareByDescending<MetaPreview> { dates.dateOf(it)?.year ?: Int.MIN_VALUE }
            .thenByDescending { dates.dateOf(it)?.month ?: 0 }
            .thenByDescending { dates.dateOf(it)?.day ?: 0 }
    )

/** Year groups of [items], newest first, only groups that have a title. Undated titles are left out. */
internal fun groupPlanToWatchByYear(
    items: List<MetaPreview>,
    dates: MalPlanToWatchDates,
    currentYear: Int
): List<Pair<String, List<MetaPreview>>> {
    val sorted = items.sortedByMalStartDate(dates)
    val buckets = planToWatchBuckets(currentYear)
    val groups = buckets.associateWith { mutableListOf<MetaPreview>() }
    sorted.forEach { item ->
        val year = dates.dateOf(item)?.year ?: return@forEach
        buckets.firstOrNull { year in it.range }?.let { groups.getValue(it) += item }
    }
    return buckets.mapNotNull { bucket ->
        groups.getValue(bucket).takeIf { it.isNotEmpty() }?.let { bucket.label to it }
    }
}

/** The main Plan To Watch row sorted newest first, followed by one row per year group. */
internal fun planToWatchRowsWithYears(
    row: CatalogRow,
    dates: MalPlanToWatchDates,
    currentYear: Int
): List<CatalogRow> {
    val sorted = row.copy(items = row.items.sortedByMalStartDate(dates))
    val yearRows = groupPlanToWatchByYear(row.items, dates, currentYear).map { (label, items) ->
        row.copy(
            catalogId = "${row.catalogId}#$label",
            catalogName = "${row.catalogName} · $label",
            items = items,
            hasMore = false,
            supportsSkip = false
        )
    }
    return listOf(sorted) + yearRows
}

/** Loads the start dates of the signed-in user's public MAL Plan To Watch list once per user. */
@Singleton
class MalPlanToWatchSource internal constructor(
    private val username: () -> String?,
    private val fetchEntries: suspend (String) -> List<MalPublicListEntry>?
) {
    @Inject
    constructor(auth: MalAuthRepository, http: MalHttp) : this(
        { auth.signedInUsername() },
        { user -> fetchPublicPlanToWatch(http, user) }
    )

    private val _dates = MutableStateFlow<MalPlanToWatchDates?>(null)
    private var loadedFor: String? = null
    private var lastFailureMs = 0L

    internal val dates: StateFlow<MalPlanToWatchDates?> = _dates.asStateFlow()

    /** Fetches the dates for the signed-in user; true when new dates arrived and Home should rebuild. */
    suspend fun load(): Boolean {
        val user = username()?.takeIf { it.isNotBlank() }
        if (user == null) {
            Log.d(LOG_TAG, "no MAL username yet")
            return false
        }
        if (loadedFor == user) return false
        if (System.currentTimeMillis() - lastFailureMs < RETRY_AFTER_FAILURE_MS) return false
        loadedFor = user
        val entries = runCatching { fetchEntries(user) }
            .onFailure {
                if (it is kotlinx.coroutines.CancellationException) throw it
                Log.d(LOG_TAG, "public list fetch threw ${it::class.simpleName}: ${it.message?.take(120)}")
            }
            .getOrNull()
        Log.d(LOG_TAG, "public Plan To Watch list: ${entries?.size ?: "unavailable"} entries")
        if (entries == null) {
            loadedFor = null
            lastFailureMs = System.currentTimeMillis()
            return false
        }
        _dates.value = MalPlanToWatchDates(entries)
        return true
    }

    companion object {
        private const val RETRY_AFTER_FAILURE_MS = 60_000L

        /** A source that never has dates, for callers without a MAL account. */
        val NONE = MalPlanToWatchSource({ null }, { null })
    }
}

private const val LOG_TAG = "MalPlanToWatch"

private val publicListJson = Json { ignoreUnknownKeys = true; coerceInputValues = true }

/** The public Plan To Watch list (status 6) of [username]; null when it cannot be read. */
internal suspend fun fetchPublicPlanToWatch(http: MalHttp, username: String): List<MalPublicListEntry>? {
    val entries = mutableListOf<MalPublicListEntry>()
    var offset = 0
    while (offset < 3000) {
        val name = URLEncoder.encode(username, "UTF-8")
        val response = http.request(
            method = "GET",
            url = "https://myanimelist.net/animelist/$name/load.json?status=6&offset=$offset"
        )
        if (response.status !in 200..299) {
            Log.d(LOG_TAG, "public list request failed: HTTP ${response.status}")
            return null
        }
        val page = try {
            publicListJson.decodeFromString<List<MalPublicListEntry>>(response.body)
        } catch (error: kotlinx.serialization.SerializationException) {
            Log.d(LOG_TAG, "public list not decodable (${error.message?.take(120)}): ${response.body.take(120)}")
            return null
        }
        entries += page
        if (page.size < 300) break
        offset += page.size
    }
    return entries
}

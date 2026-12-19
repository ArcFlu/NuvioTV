package com.nuvio.tv.data.mal

import com.nuvio.tv.domain.model.CatalogRow
import com.nuvio.tv.domain.model.MetaPreview
import android.util.Log
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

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

/**
 * A random order that holds until the app restarts, so cards do not move on every Home rebuild.
 * Titles that arrive with a later page are mixed in behind the first card, so the row stays at its start.
 */
internal class SessionShuffle(private val random: Random = Random.Default) {
    private val ranks = HashMap<String, Double>()

    @Synchronized
    fun order(items: List<MetaPreview>): List<MetaPreview> {
        val first = ranks.values.minOrNull() ?: 0.0
        return items.sortedBy { ranks.getOrPut(it.id) { first + random.nextDouble() * (1 - first) } }
    }
}

/** The main Plan To Watch row, followed by one row per year group. */
internal fun planToWatchRowsWithYears(
    row: CatalogRow,
    dates: MalPlanToWatchDates,
    currentYear: Int,
    mainOrder: (List<MetaPreview>) -> List<MetaPreview> = { it.sortedByMalStartDate(dates) }
): List<CatalogRow> {
    val main = row.copy(items = mainOrder(row.items))
    val yearRows = groupPlanToWatchByYear(row.items, dates, currentYear).map { (label, items) ->
        row.copy(
            catalogId = "${row.catalogId}#$label",
            catalogName = "${row.catalogName} · $label",
            items = items,
            hasMore = false,
            supportsSkip = false
        )
    }
    return listOf(main) + yearRows
}

/** Loads the start dates of the signed-in user's MAL Plan To Watch list once per user. */
@Singleton
class MalPlanToWatchSource internal constructor(
    private val username: () -> String?,
    private val fetchEntries: suspend () -> List<MalPublicListEntry>?,
    private val now: () -> Long = System::currentTimeMillis
) {
    @Inject
    constructor(auth: MalAuthRepository, api: MalApi) : this(
        { auth.signedInUsername() },
        { api.planToWatch() }
    )

    internal val shuffle = SessionShuffle()

    /** Row sizes a next page was already asked for, so a failed page is not retried in a loop. */
    internal val requestedPages = mutableSetOf<Int>()

    private val _dates = MutableStateFlow<MalPlanToWatchDates?>(null)
    private var loadedFor: String? = null
    private var retryAfter = 0L

    internal val dates: StateFlow<MalPlanToWatchDates?> = _dates.asStateFlow()

    /** Fetches the dates for the signed-in user; true when new dates arrived and Home should rebuild. */
    suspend fun load(): Boolean {
        val user = username()?.takeIf { it.isNotBlank() }
        if (user == null) {
            Log.d(LOG_TAG, "not signed in to MyAnimeList")
            return false
        }
        if (loadedFor == user) return false
        if (now() < retryAfter) return false
        loadedFor = user
        val entries = try {
            fetchEntries()
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (error: MalApiException) {
            Log.d(LOG_TAG, "Plan To Watch list request failed: HTTP ${error.status}")
            null
        } catch (error: Exception) {
            Log.d(LOG_TAG, "Plan To Watch list failed: ${error.javaClass.simpleName}")
            null
        }
        Log.d(LOG_TAG, "Plan To Watch list: ${entries?.size ?: "unavailable"} entries")
        if (entries == null) {
            loadedFor = null
            retryAfter = now() + RETRY_COOLDOWN_MS
            return false
        }
        _dates.value = MalPlanToWatchDates(entries)
        return true
    }

    companion object {
        /** A source that never has dates, for callers without a MAL account. */
        val NONE = MalPlanToWatchSource({ null }, { null })
    }
}

private const val LOG_TAG = "MalPlanToWatch"

/** After a failed load, Home passes do not refetch for this long. */
private const val RETRY_COOLDOWN_MS = 60_000L

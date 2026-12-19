package com.nuvio.tv.data.mal

import org.junit.Assert.assertNotEquals
import kotlin.random.Random
import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.PosterShape
import org.junit.Assert.assertEquals
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MalPlanToWatchYearsTest {
    private fun item(id: Long, name: String) = MetaPreview(
        id = "mal:$id", type = ContentType.SERIES, name = name, poster = null,
        posterShape = PosterShape.POSTER, background = null, logo = null, description = null,
        releaseInfo = null, imdbRating = null, genres = emptyList()
    )

    @Test
    fun parsesMalDates() {
        assertEquals(MalStartDate(2024, 4, 7), parseMalStartDate("07-04-24"))
        assertEquals(MalStartDate(1998, 0, 0), parseMalStartDate("00-00-98"))
        assertNull(parseMalStartDate(null))
    }

    @Test
    fun groupsByYearNewestFirstAndSkipsEmptyAndUndated() {
        val dates = MalPlanToWatchDates(
            listOf(
                MalPublicListEntry(1, "New", null, "01-01-27"),
                MalPublicListEntry(2, "Last year", null, "05-10-25"),
                MalPublicListEntry(3, "Old", null, "00-00-98"),
                MalPublicListEntry(4, "Mid", null, "01-04-21"),
                MalPublicListEntry(5, "Undated", null, null)
            )
        )
        val items = listOf(item(5, "Undated"), item(3, "Old"), item(2, "Last year"), item(4, "Mid"), item(1, "New"))
        val groups = groupPlanToWatchByYear(items, dates, currentYear = 2026)
        assertEquals(listOf("2026+", "2025", "2020-21", "Before 2000"), groups.map { it.first })
        assertEquals(listOf("New"), groups[0].second.map { it.name })
        assertEquals(
            listOf("New", "Last year", "Mid", "Old", "Undated"),
            items.sortedByMalStartDate(dates).map { it.name }
        )
    }

    @Test
    fun convertsApiV2StartDates() {
        assertEquals("08-04-2026", malIsoDateToDisplay("2026-04-08"))
        assertEquals("00-04-2026", malIsoDateToDisplay("2026-04"))
        assertEquals("00-00-2026", malIsoDateToDisplay("2026"))
        assertNull(malIsoDateToDisplay(null))
        assertNull(malIsoDateToDisplay(""))
        assertEquals(MalStartDate(2026, 4, 8), parseMalStartDate(malIsoDateToDisplay("2026-04-08")))
        assertEquals(MalStartDate(2026, 0, 0), parseMalStartDate(malIsoDateToDisplay("2026")))
    }

    @Test
    fun decodesApiV2ListPage() {
        val body = """{"data":[
            {"node":{"id":57,"title":"Beastars","start_date":"2019-10-09",
              "alternative_titles":{"en":"Beastars","ja":"x"},"main_picture":{"medium":"u"}},
             "list_status":{"status":"plan_to_watch"}},
            {"node":{"id":9,"title":"No date"}}],
          "paging":{"next":"https://api.myanimelist.net/v2/users/@me/animelist?offset=100"}}"""
        val page = Json { ignoreUnknownKeys = true }.decodeFromString<MalListPage>(body)
        val entries = page.data.map { it.node.toPublicEntry() }
        assertEquals(listOf(57L, 9L), entries.map { it.animeId })
        assertEquals("09-10-2019", entries[0].startDate)
        assertNull(entries[1].startDate)
        assertTrue(page.paging?.next?.contains("offset=100") == true)
    }

    @Test
    fun sourceLoadsDatesOnceAndRetriesAfterAFailure() = runBlocking {
        var calls = 0
        var fail = true
        var clock = 1_000L
        val source = MalPlanToWatchSource(
            username = { "someone" },
            fetchEntries = {
                calls++
                if (fail) null else listOf(MalPublicListEntry(1, "A", null, "01-01-2026"))
            },
            now = { clock }
        )
        assertFalse(source.load())
        assertNull(source.dates.value)
        fail = false
        assertFalse(source.load()) // inside the cooldown: no refetch
        assertEquals(1, calls)
        clock += 61_000L
        assertTrue(source.load())
        assertEquals(MalStartDate(2026, 1, 1), source.dates.value?.dateOf(item(1, "A")))
        assertFalse(source.load())
        assertEquals(2, calls)
    }

    @Test
    fun sourceDoesNothingWhenSignedOut() = runBlocking {
        val source = MalPlanToWatchSource(username = { null }, fetchEntries = { error("must not fetch") })
        assertFalse(source.load())
    }

    @Test
    fun `session shuffle keeps its order across rebuilds and mixes in later pages`() {
        fun item(id: Int) = MetaPreview(
            id = "mal:$id", type = ContentType.SERIES, name = "t$id", poster = null,
            posterShape = PosterShape.POSTER, background = null, logo = null,
            description = null, releaseInfo = null, imdbRating = null, genres = emptyList()
        )
        val shuffle = SessionShuffle(Random(1))
        val first = shuffle.order((1..100).map(::item))
        assertNotEquals((1..100).map { "mal:$it" }, first.map { it.id })
        assertEquals(first, shuffle.order((1..100).map(::item)))
        val all = shuffle.order((1..200).map(::item))
        assertEquals(200, all.map { it.id }.toSet().size)
        assertEquals(first, all.filter { it in first })
        assertEquals(first.first(), all.first())
    }
}

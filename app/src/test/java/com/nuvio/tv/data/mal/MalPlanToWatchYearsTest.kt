package com.nuvio.tv.data.mal

import com.nuvio.tv.domain.model.ContentType
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.PosterShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}

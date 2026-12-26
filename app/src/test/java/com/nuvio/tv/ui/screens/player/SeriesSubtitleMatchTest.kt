package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.domain.model.Subtitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** File names and ids are what OpenSubtitles v3 returned for one series on 2026-12-26. */
class SeriesSubtitleMatchTest {
    private fun sub(id: String, name: String?, lang: String = "eng", addon: String = "OpenSubtitles v3") =
        Subtitle(id = id, url = "https://example.test/$id", lang = lang, addonName = addon, addonLogo = null, releaseName = name)

    private fun picked(id: String, name: String?, lang: String = "en") =
        PlayerRuntimeController.RememberedSubtitleSelection.Addon(id, "https://example.test/$id", lang, "OpenSubtitles v3", name)

    private val episode3 = listOf(
        sub("9264577", "Dali-and-Cocky-Prince-S01E01-Flazhicon-com.srt"),
        sub("11385525", "Dali.and.Cocky.Prince.S01E03.KOREAN.WEB-DL.NF.eng.srt"),
        sub("11855395", "Dali.and.the.Cocky.Prince.S01E03.1080p.WEB-DL.H264.AAC-VIU.srt"),
        sub("11790454", "Dali.and.Cocky.Prince.S01E03.srt")
    )
    private val episode4 = listOf(
        sub("11385526", "Dali.and.Cocky.Prince.S01E04.KOREAN.WEB-DL.NF.eng.srt"),
        sub("11790456", "Dali.and.Cocky.Prince.S01E04.srt"),
        sub("10122185", "[English] Dali and Cocky Prince episode 4 - 1186888v [DownSub.com].srt"),
        sub("9098360", "Dali and Cocky Prince S01E04 (NetNaija.com).srt")
    )

    @Test
    fun `every pick is found again on the next episode although its id changed`() {
        assertEquals("11385526", findSeriesSubtitle(episode4, picked("11385525", episode3[1].releaseName), 1, 4, false)?.id)
        assertEquals("11790456", findSeriesSubtitle(episode4, picked("11790454", episode3[3].releaseName), 1, 4, false)?.id)
        assertEquals("11385525", findSeriesSubtitle(episode3, picked("11385526", episode4[0].releaseName), 1, 3, false)?.id)
    }

    @Test
    fun `the same id wins when the episode is opened again`() {
        assertEquals("9098360", findSeriesSubtitle(episode4, picked("9098360", episode4[0].releaseName), 1, 4, false)?.id)
    }

    @Test
    fun `while add-ons are loading only the same release is taken`() {
        val viu = picked("11855395", episode3[2].releaseName)
        assertNull(findSeriesSubtitle(episode4, viu, 1, 4, stillLoading = true))
        assertEquals("11385526", findSeriesSubtitle(episode4, picked("x", episode3[1].releaseName), 1, 4, stillLoading = true)?.id)
    }

    @Test
    fun `without the same release the closest one is used, never another episode's file`() {
        assertEquals("11385526", findSeriesSubtitle(episode4, picked("11855395", episode3[2].releaseName), 1, 4, false)?.id)
        // A pick saved before release names were stored: first of the add-on's list that is this episode.
        assertEquals("11385525", findSeriesSubtitle(episode3, picked("old", null), 1, 3, false)?.id)
    }

    @Test
    fun `another language or add-on is never taken`() {
        val others = listOf(sub("1", episode4[0].releaseName, lang = "spa"), sub("2", episode4[0].releaseName, addon = "Other"))
        assertNull(findSeriesSubtitle(others, picked("11385525", episode3[1].releaseName), 1, 4, false))
    }

    @Test
    fun `an episode title or checksum in the name does not hide the release`() {
        val target = picked("a", "[Group] Show - S02E05 - Old Title [1080p][A1B2C3D4].ass")
        val next = listOf(
            sub("b", "Show.S02E06.New.Name.720p.WEB-OTHER.srt"),
            sub("c", "[Group] Show - S02E06 - New Name [1080p][0F9E8D7C].ass")
        )
        assertEquals("c", findSeriesSubtitle(next, target, 2, 6, false)?.id)
    }

    @Test
    fun `episode numbers are read from the name`() {
        assertTrue(namesAnotherEpisode("Dali-and-Cocky-Prince-S01E01-Flazhicon-com.srt", 1, 3))
        assertFalse(namesAnotherEpisode("Dali.and.Cocky.Prince.S01E03.srt", 1, 3))
        assertTrue(namesAnotherEpisode("Show 1x02.srt", 1, 3))
        assertFalse(namesAnotherEpisode("[English] Show episode 4.srt", 1, 3))
        assertFalse(namesAnotherEpisode(null, 1, 3))
    }
}

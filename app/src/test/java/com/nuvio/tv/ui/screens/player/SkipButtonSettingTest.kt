package com.nuvio.tv.ui.screens.player

import androidx.datastore.preferences.core.intPreferencesKey
import com.nuvio.tv.TestPreferencesStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class SkipButtonSettingTest {
    @Test
    fun `default is 5 seconds and options are 5 10 15`() {
        assertEquals(5, SKIP_BUTTON_SECONDS_DEFAULT)
        assertEquals(listOf(5, 10, 15), SKIP_BUTTON_SECONDS_OPTIONS)
        assertEquals(5_000, SKIP_INTRO_AUTO_HIDE_TIMEOUT_MS)
    }

    @Test
    fun `missing value uses the default`() {
        assertEquals(5, normalizeSkipButtonSeconds(null))
    }

    @Test
    fun `allowed values are kept`() {
        SKIP_BUTTON_SECONDS_OPTIONS.forEach { assertEquals(it, normalizeSkipButtonSeconds(it)) }
    }

    @Test
    fun `old or odd values snap to the nearest option`() {
        assertEquals(10, normalizeSkipButtonSeconds(9))
        assertEquals(15, normalizeSkipButtonSeconds(20_000 / 1000))
        assertEquals(5, normalizeSkipButtonSeconds(0))
        assertEquals(15, normalizeSkipButtonSeconds(99))
    }

    @Test
    fun `stored value round trips through preferences`() = runBlocking {
        val key = intPreferencesKey("skip_intro_button_seconds")
        val store = TestPreferencesStore()
        store.updateData { it.toMutablePreferences().also { p -> p[key] = 15 } }
        assertEquals(15, normalizeSkipButtonSeconds(store.data.first()[key]))
    }

    @Test
    fun `auto hide countdown uses the configured timeout`() {
        assertEquals(15_000, skipIntroAutoHideRemainingMs(0f, 15_000))
        assertEquals(5_000, skipIntroAutoHideRemainingMs(0f))
    }
}

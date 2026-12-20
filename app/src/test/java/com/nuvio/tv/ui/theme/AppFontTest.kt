package com.nuvio.tv.ui.theme

import com.nuvio.tv.domain.model.AppFont
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppFontTest {
    @Test
    fun `every font option resolves to a family`() {
        AppFont.entries.forEach { assertNotNull(it.name, getFontFamily(it)) }
    }

    @Test
    fun `default font is RedVid Sans and all requested options exist`() {
        assertEquals("RedVid Sans", AppFont.REDVID_SANS.displayName)
        assertEquals("Inter", AppFont.INTER.displayName)
        val names = AppFont.entries.map { it.displayName }
        listOf("Fira Code", "Hack", "Inconsolata").forEach { assertTrue(it, it in names) }
        assertTrue("Netflix option present", names.any { it.startsWith("Netflix") })
    }

    @Test
    fun `option labels are unique`() {
        val names = AppFont.entries.map { it.displayName }
        assertEquals(names.size, names.toSet().size)
    }
}

package com.nuvio.tv.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.nuvio.tv.domain.model.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePalettesTest {

    private val themes = mapOf(
        "Muji" to AppTheme.MUJI,
        "ACNH" to AppTheme.ACNH,
        "Dark Forest" to AppTheme.DARK_FOREST
    )

    private fun contrast(a: Color, b: Color): Float {
        val l1 = a.luminance() + 0.05f
        val l2 = b.luminance() + 0.05f
        return maxOf(l1, l2) / minOf(l1, l2)
    }

    @Test
    fun `every new theme resolves to its own palette with opaque core roles`() {
        themes.forEach { (name, theme) ->
            val p = ThemeColors.getColorPalette(theme)
            listOf(p.secondary, p.secondaryVariant, p.focusRing, p.background, p.surface, p.textPrimary,
                p.textSecondary, p.textTertiary, p.divider).forEach {
                assertEquals("$name role must be opaque", 1f, it.alpha, 0.001f)
            }
            assertNotEquals("$name must differ from White theme", ThemeColors.White.background, p.background)
        }
    }

    @Test
    fun `primary text has at least 4_5 contrast on background card and surface`() {
        themes.forEach { (name, theme) ->
            val p = ThemeColors.getColorPalette(theme)
            listOf("background" to p.background, "surface" to p.surface, "card" to p.backgroundCard,
                "elevated" to p.backgroundElevated, "panel" to p.panel).forEach { (role, bg) ->
                assertTrue("$name textPrimary on $role = ${contrast(p.textPrimary, bg)}", contrast(p.textPrimary, bg) >= 4.5f)
            }
        }
    }

    @Test
    fun `secondary text has at least 3 contrast on background and 2_8 on surface`() {
        // Canonical Muji secondary text (8A857B) is 3.2:1 on the background and 2.9:1 on the surface; 4.5 would mean changing the agreed palette.
        themes.forEach { (name, theme) ->
            val p = ThemeColors.getColorPalette(theme)
            assertTrue("$name textSecondary on background", contrast(p.textSecondary, p.background) >= 3f)
            assertTrue("$name textSecondary on surface", contrast(p.textSecondary, p.surface) >= 2.8f)
        }
    }

    @Test
    fun `focus ring has at least 3 contrast on background and surface`() {
        themes.forEach { (name, theme) ->
            val p = ThemeColors.getColorPalette(theme)
            assertTrue("$name focusRing on background = ${contrast(p.focusRing, p.background)}", contrast(p.focusRing, p.background) >= 3f)
            assertTrue("$name focusRing on surface = ${contrast(p.focusRing, p.surface)}", contrast(p.focusRing, p.surface) >= 3f)
        }
    }

    @Test
    fun `Muji uses the brand red as accent and on-accent text is readable`() {
        val p = ThemeColors.getColorPalette(AppTheme.MUJI)
        assertEquals(Color(0xFF7F0019), p.secondary)
        assertEquals(Color(0xFF7F0019), p.focusRing)
        assertEquals(Color(0xFFB79F7F), p.secondaryVariant)
        assertTrue(contrast(p.onSecondary, p.secondary) >= 4.5f)
        assertTrue(contrast(p.secondary, p.background) >= 4.5f)
    }

    @Test
    fun `dividers are softer than text`() {
        themes.forEach { (name, theme) ->
            val p = ThemeColors.getColorPalette(theme)
            assertTrue("$name divider vs background", contrast(p.divider, p.background) < contrast(p.textSecondary, p.background))
        }
    }

    @Test
    fun `original dark themes keep white primary text`() {
        listOf(AppTheme.WHITE, AppTheme.OCEAN, AppTheme.CRIMSON, AppTheme.EMERALD).forEach {
            assertEquals(it.name, Color.White, ThemeColors.getColorPalette(it).textPrimary)
        }
    }
}

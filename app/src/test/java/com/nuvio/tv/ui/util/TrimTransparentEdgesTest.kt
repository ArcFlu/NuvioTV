package com.nuvio.tv.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrimTransparentEdgesTest {
    private val solid = 0xFF102030.toInt()
    private val faint = 0x10FFFFFF

    @Test
    fun `bounds hug the visible pixels and ignore a faint glow`() {
        val pixels = IntArray(5 * 4)
        pixels[1 * 5 + 2] = solid
        pixels[2 * 5 + 3] = solid
        pixels[0] = faint
        assertEquals(listOf(2, 1, 3, 2), opaqueBounds(pixels, 5, 4))
    }

    @Test
    fun `a full image keeps its size and an empty one has no bounds`() {
        assertEquals(listOf(0, 0, 2, 1), opaqueBounds(IntArray(6) { solid }, 3, 2))
        assertNull(opaqueBounds(IntArray(6), 3, 2))
    }
}

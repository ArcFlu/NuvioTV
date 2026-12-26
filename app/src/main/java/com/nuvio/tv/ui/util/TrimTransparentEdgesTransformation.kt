package com.nuvio.tv.ui.util

import android.graphics.Bitmap
import coil3.size.Size
import coil3.transform.Transformation

/** Cuts the empty margin some logo images carry, so the visible artwork lines up with the text around it. */
class TrimTransparentEdgesTransformation : Transformation() {

    override val cacheKey: String = "trim_transparent_edges"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val width = input.width
        val height = input.height
        val pixels = IntArray(width * height)
        input.getPixels(pixels, 0, width, 0, 0, width, height)
        val bounds = opaqueBounds(pixels, width, height) ?: return input
        val (left, top, right, bottom) = bounds
        if (left == 0 && top == 0 && right == width - 1 && bottom == height - 1) return input
        return Bitmap.createBitmap(input, left, top, right - left + 1, bottom - top + 1)
    }
}

/** Left, top, right and bottom (inclusive) of what is visible, or null when nothing is. */
internal fun opaqueBounds(pixels: IntArray, width: Int, height: Int): List<Int>? {
    var left = width
    var top = height
    var right = -1
    var bottom = -1
    for (y in 0 until height) {
        for (x in 0 until width) {
            if ((pixels[y * width + x] ushr 24) <= FAINT_ALPHA) continue
            if (x < left) left = x
            if (x > right) right = x
            if (y < top) top = y
            bottom = y
        }
    }
    return if (right < 0) null else listOf(left, top, right, bottom)
}

private const val FAINT_ALPHA = 24

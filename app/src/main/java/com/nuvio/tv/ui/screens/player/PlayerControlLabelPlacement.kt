package com.nuvio.tv.ui.screens.player

/**
 * Left edge (window px) for a control's label: centred on the button, then kept [marginPx] inside the screen.
 * A label wider than the space left is pinned to the left margin.
 */
internal fun controlLabelLeftPx(
    buttonLeftPx: Int,
    buttonSizePx: Int,
    labelWidthPx: Int,
    screenWidthPx: Int,
    marginPx: Int
): Int {
    val centred = buttonLeftPx + (buttonSizePx - labelWidthPx) / 2
    val maxLeft = (screenWidthPx - marginPx - labelWidthPx).coerceAtLeast(marginPx)
    return centred.coerceIn(marginPx, maxLeft)
}

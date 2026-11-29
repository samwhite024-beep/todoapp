package com.familytodo.spike.widget

import kotlin.math.floor
import kotlin.math.max

/**
 * Pure "show only what fits" calculation. No scrolling: whatever does not fit is summarised by an
 * Open-list button. Kept free of Android types so it is unit tested on the JVM.
 */
object WidgetFit {
    const val HEADER_DP = 40f
    const val FOOTER_DP = 36f
    const val PADDING_DP = 16f   // 8dp top + 8dp bottom
    const val MIN_ROW_DP = 48f   // minimum touch target

    data class Result(val visible: Int, val hidden: Int, val showOpenList: Boolean)

    /** Row height grows with system font scale so enlarged text is not clipped. */
    fun rowDp(fontScale: Float): Float = max(MIN_ROW_DP, 19.2f * fontScale + 16f)

    /** [items] = undo rows + task rows, in display order. */
    fun compute(heightDp: Float, rowDp: Float, items: Int): Result {
        val avail = heightDp - HEADER_DP - PADDING_DP
        val fitAll = max(0, floor(avail / rowDp).toInt())
        if (items <= fitAll) return Result(items, 0, false)
        val fitWithFooter = max(0, floor((avail - FOOTER_DP) / rowDp).toInt())
        val visible = minOf(items, fitWithFooter)
        return Result(visible, items - visible, true)
    }
}

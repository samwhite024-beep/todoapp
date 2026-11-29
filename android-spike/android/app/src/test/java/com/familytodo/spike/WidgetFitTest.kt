package com.familytodo.spike

import com.familytodo.spike.widget.WidgetFit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetFitTest {
    private val row = WidgetFit.rowDp(1.0f) // 48dp at normal text size

    @Test fun `everything fits - no open-list button`() {
        // 40 header + 16 padding + 3 rows * 48 = 200
        val r = WidgetFit.compute(200f, row, 3)
        assertEquals(3, r.visible); assertEquals(0, r.hidden); assertFalse(r.showOpenList)
    }

    @Test fun `overflow shows only what fits plus the open-list button`() {
        // 40 + 16 + 36 footer + 2 rows * 48 = 188
        val r = WidgetFit.compute(188f, row, 10)
        assertEquals(2, r.visible); assertEquals(8, r.hidden); assertTrue(r.showOpenList)
    }

    @Test fun `a widget too small for any row still offers open-list`() {
        val r = WidgetFit.compute(70f, row, 4)
        assertEquals(0, r.visible); assertEquals(4, r.hidden); assertTrue(r.showOpenList)
    }

    @Test fun `empty list needs no open-list button`() {
        val r = WidgetFit.compute(120f, row, 0)
        assertEquals(0, r.visible); assertFalse(r.showOpenList)
    }

    @Test fun `larger system font gives taller rows and fewer visible tasks`() {
        val normal = WidgetFit.compute(300f, WidgetFit.rowDp(1.0f), 20).visible
        val large = WidgetFit.compute(300f, WidgetFit.rowDp(2.0f), 20).visible
        assertTrue("large=$large normal=$normal", large < normal)
        assertTrue(WidgetFit.rowDp(2.0f) >= WidgetFit.MIN_ROW_DP)
    }

    @Test fun `visible plus hidden always equals items`() {
        for (h in 0..600 step 7) for (n in 0..12) {
            val r = WidgetFit.compute(h.toFloat(), row, n)
            assertTrue(r.visible in 0..n); assertEquals(n, r.visible + r.hidden)
        }
    }
}

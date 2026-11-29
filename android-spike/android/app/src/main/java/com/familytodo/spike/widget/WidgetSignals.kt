package com.familytodo.spike.widget

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Process-wide "data changed or a deadline passed" signal for open widget sessions.
 *
 * Why this exists: Glance runs provideGlance() only when it starts a NEW render session. While a session is
 * still open, GlanceAppWidget.update() merely recomposes, so data loaded once in provideGlance() goes stale
 * (observed on the Android 14 emulator: Undo control stayed visible after its deadline). The widget content
 * therefore collects this signal and reloads from Room whenever it changes.
 */
object WidgetSignals {
    val tick = MutableStateFlow(0L)
    fun bump() { tick.value = tick.value + 1 }
}

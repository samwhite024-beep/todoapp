package com.familytodo.spike.widget

import android.content.Context
import androidx.glance.appwidget.updateAll

object WidgetRefresh {
    /** Reload every widget: bump the signal for open sessions, and updateAll to start sessions for closed ones. */
    suspend fun all(context: Context) {
        WidgetSignals.bump()
        TaskWidget().updateAll(context)
    }
}

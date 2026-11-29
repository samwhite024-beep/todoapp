package com.familytodo.spike.widget

import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.action.ActionParameters

object WidgetKeys {
    val TASK_ID = ActionParameters.Key<String>("taskId")
    val VERSION = ActionParameters.Key<Long>("version")

    /** Per-widget-instance configuration, stored in Glance's per-instance Preferences state. */
    val LIST = stringPreferencesKey("list")
}

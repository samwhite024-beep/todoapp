package com.familytodo.spike.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.familytodo.spike.data.Graph

/**
 * Widget button callbacks. They run in the app process through Room only: no WebView, no JavaScript,
 * no network. They are safe to run with the app closed or the phone offline.
 */
class CompleteAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[WidgetKeys.TASK_ID] ?: return
        val result = Graph.repo(context).completeTask(id)
        if (result.ok) UndoExpiryWorker.schedule(context, id)
        WidgetRefresh.all(context)
    }
}

class UndoAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[WidgetKeys.TASK_ID] ?: return
        val version = parameters[WidgetKeys.VERSION] ?: return
        // An expired, stale or foreign tap is refused inside the repository transaction; we just redraw.
        Graph.repo(context).undoComplete(id, version)
        WidgetRefresh.all(context)
    }
}

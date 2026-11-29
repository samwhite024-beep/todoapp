package com.familytodo.spike.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.familytodo.spike.MainActivity

/**
 * Explicit intents into the app. Each carries a unique data URI so distinct widget buttons never
 * share a PendingIntent. They only name a destination; they do not need JavaScript to be running.
 */
object LaunchIntents {
    const val EXTRA_ROUTE = "route"
    const val EXTRA_TASK_ID = "taskId"
    const val EXTRA_LIST = "list"

    private fun base(context: Context, uri: String): Intent =
        Intent(context, MainActivity::class.java).apply {
            data = Uri.parse(uri)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

    fun details(context: Context, taskId: String): Intent =
        base(context, "familytodo://details/$taskId").putExtra(EXTRA_ROUTE, "details").putExtra(EXTRA_TASK_ID, taskId)

    /** Add ALWAYS targets Backlog capture, regardless of which list the widget shows. */
    fun capture(context: Context): Intent =
        base(context, "familytodo://capture").putExtra(EXTRA_ROUTE, "capture")

    fun openList(context: Context, list: String): Intent =
        base(context, "familytodo://list/$list").putExtra(EXTRA_ROUTE, "list").putExtra(EXTRA_LIST, list)
}

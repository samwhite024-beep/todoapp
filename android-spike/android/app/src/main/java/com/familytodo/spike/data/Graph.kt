package com.familytodo.spike.data

import android.content.Context

/** Process-wide access to the single repository, used by the bridge, widgets and workers. */
object Graph {
    @Volatile private var repo: TaskRepository? = null

    fun repo(context: Context): TaskRepository =
        repo ?: synchronized(this) {
            repo ?: TaskRepository(AppDatabase.get(context)).also { repo = it }
        }
}

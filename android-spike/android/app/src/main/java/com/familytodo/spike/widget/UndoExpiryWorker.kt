package com.familytodo.spike.widget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.familytodo.spike.data.Graph
import com.familytodo.spike.data.TaskRepository
import java.util.concurrent.TimeUnit

/**
 * Redraws widgets just after an Undo deadline so the Undo control disappears. This is a COSMETIC redraw:
 * correctness comes from the stored deadline checked in TaskRepository.undoComplete, so a late or skipped
 * redraw can leave a stale button visible but can never make an expired Undo succeed.
 * No exact-alarm permission and no foreground service are used.
 */
class UndoExpiryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val repo = Graph.repo(applicationContext)
        repo.purgeExpiredUndo()
        repo.log("EXPIRY_REDRAW", "task=${inputData.getString(KEY_TASK)}")
        WidgetRefresh.all(applicationContext)
        return Result.success()
    }

    companion object {
        private const val KEY_TASK = "taskId"

        fun schedule(context: Context, taskId: String) {
            val request = OneTimeWorkRequestBuilder<UndoExpiryWorker>()
                .setInitialDelay(TaskRepository.UNDO_WINDOW_MS + 150, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(KEY_TASK to taskId))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("undo-expiry-$taskId", ExistingWorkPolicy.REPLACE, request)
        }
    }
}

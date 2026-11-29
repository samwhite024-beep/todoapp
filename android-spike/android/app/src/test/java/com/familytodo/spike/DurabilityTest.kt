package com.familytodo.spike

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.familytodo.spike.data.AppDatabase
import com.familytodo.spike.data.Status
import com.familytodo.spike.data.TaskRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Closes and reopens a file-backed database to model process death. NOT a phone-reboot or power-loss test. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DurabilityTest {
    @Test fun `tasks, outbox and the stored undo deadline survive closing and reopening the database`(): Unit = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val name = "durability-test.db"
        ctx.deleteDatabase(name)
        var now = 2_000_000L

        var db = Room.databaseBuilder(ctx, AppDatabase::class.java, name).build()
        var repo = TaskRepository(db, clock = { now })
        val id = repo.addTask("persist me").id!!
        repo.completeTask(id)
        val token = db.taskDao().getUndo(id)!!.resultingVersion
        db.close() // "process death"

        db = Room.databaseBuilder(ctx, AppDatabase::class.java, name).build()
        repo = TaskRepository(db, clock = { now })
        assertEquals(2, repo.snapshot().outboxCount)
        assertEquals(Status.COMPLETED, repo.getTask(id)!!.status)
        now += 3_000 // still inside the stored five-second window
        assertTrue(repo.undoComplete(id, token).ok)
        db.close()
        ctx.deleteDatabase(name)
    }
}

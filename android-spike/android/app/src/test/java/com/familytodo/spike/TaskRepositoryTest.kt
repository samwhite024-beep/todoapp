package com.familytodo.spike

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.familytodo.spike.data.AppDatabase
import com.familytodo.spike.data.ListName
import com.familytodo.spike.data.Status
import com.familytodo.spike.data.TaskRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Exercises the real Room repository on the JVM (Robolectric SQLite). This is NOT a phone or emulator test. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TaskRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: TaskRepository
    private var now = 1_000_000L
    private var counter = 0

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).build()
        repo = TaskRepository(db, clock = { now }, newId = { "id-${++counter}" })
    }

    @After fun tearDown() = db.close()

    private suspend fun task(id: String) = repo.getTask(id)!!

    private suspend fun addIn(list: String, title: String): String {
        val id = repo.addTask(title).id!!
        if (list != ListName.BACKLOG) assertTrue(repo.moveTask(id, list).ok)
        return id
    }

    @Test fun `add captures at the top of Backlog and queues a create operation`() = runBlocking {
        val a = repo.addTask("first").id!!
        val b = repo.addTask("second").id!!
        assertEquals(listOf(b, a), db.taskDao().active(ListName.BACKLOG).map { it.id })
        assertEquals(2, repo.snapshot().outboxCount)
        assertEquals("create", repo.outbox().first().type)
    }

    @Test fun `title limits count code points - 200 emoji accepted, 201 and blank refused`() = runBlocking {
        assertTrue(repo.addTask("😀".repeat(200)).ok)
        assertEquals("TITLE_TOO_LONG", repo.addTask("😀".repeat(201)).outcome)
        assertEquals("TITLE_EMPTY", repo.addTask("   ").outcome)
        assertEquals(1, db.taskDao().count())
    }

    @Test fun `complete is immediate and stores a five second deadline and an outbox operation`() = runBlocking {
        val id = repo.addTask("t").id!!
        assertTrue(repo.completeTask(id).ok)
        assertEquals(Status.COMPLETED, task(id).status)
        assertEquals(now + 5_000, db.taskDao().getUndo(id)!!.deadlineMs)
        assertEquals(listOf("create", "complete"), repo.outbox().map { it.type })
        assertEquals(1L, repo.outbox().last().expectedVersion)
    }

    @Test fun `undo at 4999 ms restores to the original list and position`() = runBlocking {
        val id = addIn(ListName.TODAY, "t")
        val before = task(id)
        repo.completeTask(id)
        val token = db.taskDao().getUndo(id)!!.resultingVersion
        now += 4_999
        val r = repo.undoComplete(id, token)
        assertEquals("RESTORED_ORIGINAL", r.outcome)
        val after = task(id)
        assertEquals(Status.ACTIVE, after.status)
        assertEquals(ListName.TODAY, after.list)
        assertEquals(before.position, after.position)
        assertNull(after.completedAt)
    }

    @Test fun `undo at exactly the deadline and after is refused and completion stands`() = runBlocking {
        for (offset in listOf(5_000L, 5_001L, 60_000L)) {
            val id = repo.addTask("t$offset").id!!
            repo.completeTask(id)
            val token = db.taskDao().getUndo(id)!!.resultingVersion
            now += offset
            val r = repo.undoComplete(id, token)
            assertFalse("offset=$offset", r.ok)
            assertEquals("EXPIRED", r.outcome)
            assertEquals(Status.COMPLETED, task(id).status)
        }
    }

    @Test fun `undo falls back to Backlog when Priority has refilled`() = runBlocking {
        val p = (1..5).map { addIn(ListName.PRIORITY, "p$it") }
        repo.completeTask(p[0])
        val token = db.taskDao().getUndo(p[0])!!.resultingVersion
        val filler = repo.addTask("filler").id!!
        assertTrue(repo.moveTask(filler, ListName.PRIORITY).ok)   // the freed slot is taken
        val r = repo.undoComplete(p[0], token)
        assertEquals("RESTORED_TO_BACKLOG_PRIORITY_FULL", r.outcome)
        assertEquals(ListName.BACKLOG, task(p[0]).list)
        assertEquals(5, db.taskDao().activeCount(ListName.PRIORITY))
    }

    @Test fun `a stale undo token cannot undo a later completion`() = runBlocking {
        val id = repo.addTask("t").id!!
        repo.completeTask(id)
        val oldToken = db.taskDao().getUndo(id)!!.resultingVersion
        assertTrue(repo.undoComplete(id, oldToken).ok)
        repo.completeTask(id)                                      // completes again, new version
        assertEquals("STALE_TOKEN", repo.undoComplete(id, oldToken).outcome)
        assertEquals(Status.COMPLETED, task(id).status)
    }

    @Test fun `rapid completions of two tasks never undo the wrong one and a double tap is safe`() = runBlocking {
        val a = repo.addTask("a").id!!
        val b = repo.addTask("b").id!!
        repo.completeTask(a)
        repo.completeTask(b)
        val tokenA = db.taskDao().getUndo(a)!!.resultingVersion
        assertTrue(repo.undoComplete(a, tokenA).ok)
        assertEquals(Status.ACTIVE, task(a).status)
        assertEquals(Status.COMPLETED, task(b).status)
        assertEquals("NO_UNDO_RECORD", repo.undoComplete(a, tokenA).outcome)
    }

    @Test fun `priority never exceeds five and a freed slot is reusable`() = runBlocking {
        val ids = (1..6).map { repo.addTask("t$it").id!! }
        ids.take(5).forEach { assertTrue(repo.moveTask(it, ListName.PRIORITY).ok) }
        assertEquals("PRIORITY_FULL", repo.moveTask(ids[5], ListName.PRIORITY).outcome)
        repo.completeTask(ids[0])
        assertTrue(repo.moveTask(ids[5], ListName.PRIORITY).ok)
        assertEquals(5, db.taskDao().activeCount(ListName.PRIORITY))
    }

    @Test fun `twenty concurrent moves into Priority admit exactly five`() = runBlocking {
        val ids = (1..20).map { repo.addTask("t$it").id!! }
        val results = ids.map { id -> async(Dispatchers.IO) { repo.moveTask(id, ListName.PRIORITY) } }.awaitAll()
        assertEquals(5, results.count { it.ok })
        assertEquals(5, db.taskDao().activeCount(ListName.PRIORITY))
    }

    @Test fun `a failure inside a mutation rolls back the task change and the undo record`() = runBlocking {
        // Make the outbox insert violate its unique operationId so the whole transaction must roll back.
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db2 = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).build()
        val ids = ArrayDeque(listOf("T1", "T1", "T1")) // task id, op id (create), op id (complete) -> duplicate op id
        val r2 = TaskRepository(db2, clock = { now }, newId = { ids.removeFirst() })
        val id = r2.addTask("x").id!!
        assertTrue(runCatching { r2.completeTask(id) }.isFailure)
        assertEquals(Status.ACTIVE, r2.getTask(id)!!.status)
        assertNull(db2.taskDao().getUndo(id))
        db2.close()
    }

    @Test fun `seed is synthetic, idempotent and respects the Priority cap`() = runBlocking {
        assertTrue(repo.seedSynthetic())
        assertFalse(repo.seedSynthetic())
        assertEquals(5, db.taskDao().activeCount(ListName.PRIORITY))
        assertEquals(10, db.taskDao().activeCount(ListName.TODAY))
        assertEquals(6, db.taskDao().activeCount(ListName.BACKLOG))
    }

    @Test fun `widget data shows an undo only for its originating list and only until the deadline`() = runBlocking {
        val id = addIn(ListName.TODAY, "t")
        repo.completeTask(id)
        assertEquals(1, repo.widgetData(ListName.TODAY).undos.size)
        assertEquals(0, repo.widgetData(ListName.PRIORITY).undos.size)
        now += 5_000
        assertEquals(0, repo.widgetData(ListName.TODAY).undos.size)
    }
}

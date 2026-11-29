package com.familytodo.spike.data

import androidx.room.withTransaction
import java.util.UUID

data class OpResult(val ok: Boolean, val outcome: String, val id: String? = null)

/** An Undo that is still valid at render time, joined with its task for display. */
data class UndoView(val taskId: String, val title: String, val resultingVersion: Long, val deadlineMs: Long)

data class WidgetData(val tasks: List<TaskEntity>, val undos: List<UndoView>)

data class Snapshot(
    val tasks: List<TaskEntity>,
    val undo: List<UndoEntity>,
    val outboxCount: Int,
    val nowMs: Long,
)

/**
 * The ONE native repository. The Capacitor bridge, the home-screen widgets and the background worker all go
 * through this class. Every mutation commits the task change and its outbox operation in a single Room
 * transaction (SQLite serialises writers, so widget and app writes cannot interleave inside a transaction).
 *
 * Nothing here depends on JavaScript, a WebView, the network or an in-memory timer.
 */
class TaskRepository(
    private val db: AppDatabase,
    private val clock: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) {
    private val dao get() = db.taskDao()

    companion object {
        const val UNDO_WINDOW_MS = 5_000L
        const val PRIORITY_CAP = 5
        const val TITLE_MAX = 200
        private const val STEP = 1024L
    }

    // ---------------------------------------------------------------- reads

    suspend fun snapshot(): Snapshot {
        val now = clock()
        return Snapshot(dao.all(), dao.undos().filter { it.deadlineMs > now }, dao.outboxCount(), now)
    }

    /**
     * Data for one widget render. Only active tasks of [list] in manual order, plus any still-valid Undo that
     * originated from that list. An Undo is shown only while deadline > now AND the task has not changed since.
     */
    suspend fun widgetData(list: String): WidgetData {
        val now = clock()
        val tasks = dao.active(list)
        val undos = dao.undos().mapNotNull { u ->
            if (u.deadlineMs <= now || u.prevList != list) return@mapNotNull null
            val t = dao.get(u.taskId) ?: return@mapNotNull null
            if (t.status != Status.COMPLETED || t.version != u.resultingVersion) return@mapNotNull null
            UndoView(u.taskId, t.title, u.resultingVersion, u.deadlineMs)
        }
        return WidgetData(tasks, undos)
    }

    suspend fun getTask(id: String): TaskEntity? = dao.get(id)

    suspend fun outbox(): List<OutboxEntity> = dao.outbox()

    suspend fun recentDiag(limit: Int = 30): List<DiagEntity> = dao.recentDiag(limit)

    // ---------------------------------------------------------------- mutations

    /** Add always captures at the TOP of Backlog, whatever surface (app or any widget) it came from. */
    suspend fun addTask(rawTitle: String): OpResult {
        val title = rawTitle.trim()
        if (title.isEmpty()) return OpResult(false, "TITLE_EMPTY")
        if (title.codePointCount(0, title.length) > TITLE_MAX) return OpResult(false, "TITLE_TOO_LONG")
        return db.withTransaction {
            val now = clock()
            val id = newId()
            val task = TaskEntity(
                id = id, title = title, list = ListName.BACKLOG, status = Status.ACTIVE,
                position = dao.minPosition(ListName.BACKLOG) - STEP, version = 1,
                completedAt = null, createdAt = now, updatedAt = now,
            )
            dao.insert(task)
            enqueue("create", id, 0, """{"list":"BACKLOG"}""", now)
            OpResult(true, "ADDED", id)
        }
    }

    /** Completes immediately, records a persisted Undo window, and queues the sync operation - one transaction. */
    suspend fun completeTask(id: String): OpResult {
        val result = db.withTransaction {
            val now = clock()
            val t = dao.get(id) ?: return@withTransaction OpResult(false, "NOT_FOUND")
            if (t.status != Status.ACTIVE) return@withTransaction OpResult(false, "NOT_ACTIVE")
            dao.purgeExpiredUndo(now)
            val done = t.copy(status = Status.COMPLETED, completedAt = now, version = t.version + 1, updatedAt = now)
            dao.update(done)
            dao.putUndo(UndoEntity(id, t.list, t.position, done.version, now + UNDO_WINDOW_MS))
            enqueue("complete", id, t.version, """{"completedAt":$now}""", now)
            OpResult(true, "COMPLETED", id)
        }
        if (result.ok) log("COMPLETE", "task=${result.id}")
        return result
    }

    /**
     * Undo by (task id, version token). Refused - without touching anything - unless ALL hold:
     *  an Undo record exists, the token matches it, now < deadline (exactly at the deadline is refused),
     *  and the task is still the completed task that produced the token (no later change).
     * If the original list was Priority and it has refilled to the cap, the task returns to Backlog instead.
     */
    suspend fun undoComplete(id: String, resultingVersion: Long): OpResult {
        val result = db.withTransaction {
            val now = clock()
            val u = dao.getUndo(id) ?: return@withTransaction OpResult(false, "NO_UNDO_RECORD", id)
            if (u.resultingVersion != resultingVersion) return@withTransaction OpResult(false, "STALE_TOKEN", id)
            if (now >= u.deadlineMs) {
                dao.deleteUndo(id)
                return@withTransaction OpResult(false, "EXPIRED", id)
            }
            val t = dao.get(id) ?: return@withTransaction OpResult(false, "NOT_FOUND", id)
            if (t.status != Status.COMPLETED) return@withTransaction OpResult(false, "NOT_COMPLETED", id)
            if (t.version != u.resultingVersion) return@withTransaction OpResult(false, "STALE_VERSION", id)

            val fallback = u.prevList == ListName.PRIORITY && dao.activeCount(ListName.PRIORITY) >= PRIORITY_CAP
            val (list, position) = if (fallback) ListName.BACKLOG to (dao.minPosition(ListName.BACKLOG) - STEP)
            else u.prevList to u.prevPosition
            val restored = t.copy(
                status = Status.ACTIVE, completedAt = null, list = list, position = position,
                version = t.version + 1, updatedAt = now,
            )
            dao.update(restored)
            dao.deleteUndo(id)
            enqueue("undo_complete", id, t.version, """{"list":"$list"}""", now)
            OpResult(true, if (fallback) "RESTORED_TO_BACKLOG_PRIORITY_FULL" else "RESTORED_ORIGINAL", id)
        }
        log(if (result.ok) "UNDO" else "UNDO_REFUSED", "task=$id outcome=${result.outcome}")
        return result
    }

    /** Moves an active task to the top of another list. Priority is capped at five, enforced in the transaction. */
    suspend fun moveTask(id: String, list: String): OpResult = db.withTransaction {
        val now = clock()
        if (list !in ListName.all) return@withTransaction OpResult(false, "BAD_LIST", id)
        val t = dao.get(id) ?: return@withTransaction OpResult(false, "NOT_FOUND", id)
        if (t.status != Status.ACTIVE) return@withTransaction OpResult(false, "NOT_ACTIVE", id)
        if (t.list == list) return@withTransaction OpResult(false, "ALREADY_THERE", id)
        if (list == ListName.PRIORITY && dao.activeCount(ListName.PRIORITY) >= PRIORITY_CAP) {
            return@withTransaction OpResult(false, "PRIORITY_FULL", id)
        }
        dao.update(t.copy(list = list, position = dao.minPosition(list) - STEP, version = t.version + 1, updatedAt = now))
        enqueue("move", id, t.version, """{"list":"$list"}""", now)
        OpResult(true, "MOVED", id)
    }

    /** Housekeeping: drop Undo rows whose deadline has passed. Safe to call at any time. */
    suspend fun purgeExpiredUndo(): Int = dao.purgeExpiredUndo(clock())

    // ---------------------------------------------------------------- synthetic data / diagnostics

    /** Synthetic tasks only. No-op unless the database is empty. Includes Unicode and one maximum-length title. */
    suspend fun seedSynthetic(): Boolean = db.withTransaction {
        if (dao.count() > 0) return@withTransaction false
        val now = clock()
        val plan = buildList {
            (1..5).forEach { add(ListName.PRIORITY to "Priority task $it") }
            (1..9).forEach { add(ListName.TODAY to "Today task $it") }
            add(ListName.TODAY to "Café ☕ 買い物 — Unicode title that is deliberately long enough to truncate on a single line in a narrow widget")
            (1..6).forEach { add(ListName.BACKLOG to "Backlog task $it") }
        }
        plan.forEachIndexed { i, (list, title) ->
            val id = newId()
            // earlier entries sort first: ascending positions per list
            dao.insert(
                TaskEntity(id, title, list, Status.ACTIVE, i * STEP, 1, null, now, now),
            )
            enqueue("create", id, 0, """{"list":"$list"}""", now)
        }
        true
    }

    suspend fun resetAll() = db.withTransaction {
        dao.deleteAll(); dao.deleteOutbox(); dao.deleteAllUndo(); dao.deleteDiag()
    }

    suspend fun log(kind: String, detail: String) {
        dao.insertDiag(DiagEntity(ts = clock(), kind = kind, detail = detail))
        dao.trimDiag()
    }

    // ---------------------------------------------------------------- internals

    private suspend fun enqueue(type: String, entityId: String, expectedVersion: Long, payload: String, now: Long) {
        dao.insertOutbox(OutboxEntity(0, newId(), entityId, type, expectedVersion, payload, now))
    }
}

package com.familytodo.spike.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Lists a task can be in. Stored as text so the schema stays readable and forward compatible. */
object ListName {
    const val BACKLOG = "BACKLOG"
    const val TODAY = "TODAY"
    const val PRIORITY = "PRIORITY"
    val all = listOf(BACKLOG, TODAY, PRIORITY)
}

object Status {
    const val ACTIVE = "ACTIVE"
    const val COMPLETED = "COMPLETED"
}

@Entity(tableName = "tasks", indices = [Index("status", "list", "position")])
data class TaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val list: String,
    val status: String,
    /** Order key within a list. Lower sorts first. New/moved tasks take (min - STEP) = top. */
    val position: Long,
    /** Incremented by every committed mutation; carried by outbox commands as expected_version. */
    val version: Long,
    val completedAt: Long?,
    val createdAt: Long,
    val updatedAt: Long,
)

/** Durable outgoing-operation queue. Written in the SAME transaction as the task change. */
@Entity(tableName = "outbox", indices = [Index("operationId", unique = true)])
data class OutboxEntity(
    @PrimaryKey(autoGenerate = true) val seq: Long = 0,
    val operationId: String,
    val entityId: String,
    val type: String,
    val expectedVersion: Long,
    /** Minimal typed JSON payload. Synthetic data only in this spike. */
    val payload: String,
    val createdAt: Long,
)

/**
 * Persisted Undo window. The deadline is an absolute epoch-ms timestamp stored in the database, so it
 * survives process death and reboot and never depends on a timer or on when the widget is redrawn.
 */
@Entity(tableName = "undo")
data class UndoEntity(
    @PrimaryKey val taskId: String,
    val prevList: String,
    val prevPosition: Long,
    /** Task version produced by the completion. A later change to the task makes this token stale. */
    val resultingVersion: Long,
    val deadlineMs: Long,
)

/** Small on-device event log so redraw timing can be read in the app without adb. Synthetic spike only. */
@Entity(tableName = "diag")
data class DiagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ts: Long,
    val kind: String,
    val detail: String,
)

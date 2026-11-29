package com.familytodo.spike.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun get(id: String): TaskEntity?

    @Query("SELECT * FROM tasks ORDER BY status, list, position, id")
    suspend fun all(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE status = 'ACTIVE' AND list = :list ORDER BY position ASC, id ASC")
    suspend fun active(list: String): List<TaskEntity>

    @Query("SELECT COUNT(*) FROM tasks WHERE status = 'ACTIVE' AND list = :list")
    suspend fun activeCount(list: String): Int

    @Query("SELECT COALESCE(MIN(position), 0) FROM tasks WHERE status = 'ACTIVE' AND list = :list")
    suspend fun minPosition(list: String): Long

    @Query("SELECT COUNT(*) FROM tasks")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(task: TaskEntity)

    @Update
    suspend fun update(task: TaskEntity)

    @Query("DELETE FROM tasks")
    suspend fun deleteAll()

    // ---- outbox ----
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOutbox(op: OutboxEntity)

    @Query("SELECT COUNT(*) FROM outbox")
    suspend fun outboxCount(): Int

    @Query("SELECT * FROM outbox ORDER BY seq ASC")
    suspend fun outbox(): List<OutboxEntity>

    @Query("DELETE FROM outbox")
    suspend fun deleteOutbox()

    // ---- undo ----
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putUndo(u: UndoEntity)

    @Query("SELECT * FROM undo WHERE taskId = :taskId")
    suspend fun getUndo(taskId: String): UndoEntity?

    @Query("SELECT * FROM undo ORDER BY deadlineMs ASC")
    suspend fun undos(): List<UndoEntity>

    @Query("DELETE FROM undo WHERE taskId = :taskId")
    suspend fun deleteUndo(taskId: String)

    @Query("DELETE FROM undo WHERE deadlineMs <= :now")
    suspend fun purgeExpiredUndo(now: Long): Int

    @Query("DELETE FROM undo")
    suspend fun deleteAllUndo()

    // ---- diagnostics ----
    @Insert
    suspend fun insertDiag(d: DiagEntity)

    @Query("SELECT * FROM diag ORDER BY id DESC LIMIT :limit")
    suspend fun recentDiag(limit: Int): List<DiagEntity>

    @Query("DELETE FROM diag WHERE id NOT IN (SELECT id FROM diag ORDER BY id DESC LIMIT 200)")
    suspend fun trimDiag()

    @Query("DELETE FROM diag")
    suspend fun deleteDiag()
}

package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.RecurrenceRuleEntity
import com.example.data.local.entity.TaskEntity
import com.example.data.local.entity.TaskLogEntity
import com.example.data.local.entity.TaskWithRecurrence
import com.example.data.model.TaskLogStatus
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

@Dao
interface TaskDao {

    @Transaction
    @Query("SELECT * FROM tasks ORDER BY isArchived ASC, sortOrder ASC, isCompleted ASC, priority DESC, dueTime ASC, createdAt DESC")
    fun observeAllTasksWithRecurrence(): Flow<List<TaskWithRecurrence>>

    @Query("SELECT * FROM task_logs ORDER BY occurrenceDate DESC")
    fun observeAllTaskLogs(): Flow<List<TaskLogEntity>>

    @Query("SELECT * FROM task_logs WHERE occurrenceDate BETWEEN :start AND :end ORDER BY occurrenceDate ASC")
    fun observeLogsInRange(start: LocalDate, end: LocalDate): Flow<List<TaskLogEntity>>

    @Query("SELECT * FROM tasks WHERE id = :taskId LIMIT 1")
    suspend fun getTaskById(taskId: String): TaskEntity?

    @Query("SELECT * FROM recurrence_rules WHERE id = :ruleId LIMIT 1")
    suspend fun getRecurrenceRuleById(ruleId: String): RecurrenceRuleEntity?

    @Query("SELECT * FROM task_logs WHERE taskId = :taskId AND occurrenceDate = :date LIMIT 1")
    suspend fun getTaskLog(taskId: String, date: LocalDate): TaskLogEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM tasks")
    suspend fun getNextSortOrder(): Int

    @Query("SELECT * FROM recurrence_rules")
    suspend fun getAllRecurrenceRules(): List<RecurrenceRuleEntity>

    @Query("SELECT * FROM tasks ORDER BY sortOrder ASC")
    suspend fun getAllTasks(): List<TaskEntity>

    @Query("SELECT * FROM task_logs ORDER BY occurrenceDate ASC")
    suspend fun getAllTaskLogs(): List<TaskLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurrenceRule(rule: RecurrenceRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity)

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTaskLog(log: TaskLogEntity)

    @Query("DELETE FROM task_logs WHERE taskId = :taskId AND occurrenceDate = :date")
    suspend fun deleteTaskLog(taskId: String, date: LocalDate)

    @Query("DELETE FROM tasks WHERE id = :taskId")
    suspend fun deleteTaskById(taskId: String)

    @Query("DELETE FROM recurrence_rules WHERE id = :ruleId")
    suspend fun deleteRecurrenceRuleById(ruleId: String)

    @Query("UPDATE tasks SET sortOrder = :sortOrder, updatedAt = :updatedAt WHERE id = :taskId")
    suspend fun updateTaskSortOrder(taskId: String, sortOrder: Int, updatedAt: Instant = Instant.now())

    @Query("UPDATE tasks SET isArchived = :archived, updatedAt = :updatedAt WHERE id = :taskId")
    suspend fun setTaskArchived(taskId: String, archived: Boolean, updatedAt: Instant = Instant.now())

    @Query("UPDATE tasks SET goalId = :goalId, updatedAt = :updatedAt WHERE id = :taskId")
    suspend fun setTaskGoalId(taskId: String, goalId: String?, updatedAt: Instant = Instant.now())

    @Transaction
    suspend fun createTaskWithRecurrence(task: TaskEntity, rule: RecurrenceRuleEntity?) {
        val nextOrder = getNextSortOrder()
        if (rule != null) {
            insertRecurrenceRule(rule)
            insertTask(task.copy(recurrenceRuleId = rule.id, sortOrder = nextOrder))
        } else {
            insertTask(task.copy(sortOrder = nextOrder))
        }
    }

    /**
     * Updates task details and recurrence rule while preserving historical task_logs records.
     */
    @Transaction
    suspend fun updateTaskWithRecurrence(
        task: TaskEntity,
        newRule: RecurrenceRuleEntity?,
        clearRecurrence: Boolean
    ) {
        val oldTask = getTaskById(task.id)
        val oldRuleId = oldTask?.recurrenceRuleId
        when {
            clearRecurrence -> {
                updateTask(task.copy(recurrenceRuleId = null, updatedAt = Instant.now()))
                if (oldRuleId != null) {
                    deleteRecurrenceRuleById(oldRuleId)
                }
            }
            newRule != null -> {
                val ruleToSave = if (oldRuleId != null) newRule.copy(id = oldRuleId) else newRule
                insertRecurrenceRule(ruleToSave)
                updateTask(task.copy(recurrenceRuleId = ruleToSave.id, updatedAt = Instant.now()))
            }
            else -> {
                updateTask(task.copy(recurrenceRuleId = oldRuleId, updatedAt = Instant.now()))
            }
        }
    }

    @Transaction
    suspend fun toggleTaskCompletionForDate(taskId: String, date: LocalDate) {
        val task = getTaskById(taskId) ?: return
        val now = Instant.now()
        if (task.recurrenceRuleId != null) {
            val existing = getTaskLog(taskId, date)
            if (existing?.status == TaskLogStatus.COMPLETED) {
                deleteTaskLog(taskId, date)
            } else {
                upsertTaskLog(
                    TaskLogEntity(
                        id = existing?.id ?: UUID.randomUUID().toString(),
                        taskId = taskId,
                        occurrenceDate = date,
                        status = TaskLogStatus.COMPLETED,
                        completedAt = now,
                        note = "",
                        zoneId = ZoneId.systemDefault()
                    )
                )
            }
        } else {
            val existing = getTaskLog(taskId, task.dueDate ?: date)
            val wasSkipped = existing?.status == TaskLogStatus.SKIPPED
            val nowCompleted = if (wasSkipped) true else !task.isCompleted
            updateTask(
                task.copy(
                    isCompleted = nowCompleted,
                    completedAt = if (nowCompleted) now else null,
                    updatedAt = now
                )
            )
            if (nowCompleted) {
                upsertTaskLog(
                    TaskLogEntity(
                        id = existing?.id ?: UUID.randomUUID().toString(),
                        taskId = taskId,
                        occurrenceDate = task.dueDate ?: date,
                        status = TaskLogStatus.COMPLETED,
                        completedAt = now,
                        note = "",
                        zoneId = ZoneId.systemDefault()
                    )
                )
            } else {
                deleteTaskLog(taskId, task.dueDate ?: date)
            }
        }
    }

    @Transaction
    suspend fun skipTaskForDate(taskId: String, date: LocalDate, reason: String) {
        val task = getTaskById(taskId) ?: return
        val targetDate = if (task.recurrenceRuleId != null) date else (task.dueDate ?: date)
        val existing = getTaskLog(taskId, targetDate)
        if (task.recurrenceRuleId == null && task.isCompleted) {
            updateTask(task.copy(isCompleted = false, completedAt = null, updatedAt = Instant.now()))
        }
        upsertTaskLog(
            TaskLogEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                taskId = taskId,
                occurrenceDate = targetDate,
                status = TaskLogStatus.SKIPPED,
                completedAt = Instant.now(),
                note = reason.trim(),
                zoneId = ZoneId.systemDefault()
            )
        )
    }

    @Transaction
    suspend fun unskipTaskForDate(taskId: String, date: LocalDate) {
        val task = getTaskById(taskId) ?: return
        val targetDate = if (task.recurrenceRuleId != null) date else (task.dueDate ?: date)
        val existing = getTaskLog(taskId, targetDate)
        if (existing?.status == TaskLogStatus.SKIPPED) {
            deleteTaskLog(taskId, targetDate)
        }
    }

    @Transaction
    suspend fun restoreTaskSnapshot(task: TaskEntity, previousLog: TaskLogEntity?, targetDate: LocalDate) {
        updateTask(task.copy(updatedAt = Instant.now()))
        if (previousLog != null) {
            upsertTaskLog(previousLog)
        } else {
            deleteTaskLog(task.id, targetDate)
        }
    }

    @Transaction
    suspend fun updateTaskSortOrders(orderedIds: List<String>) {
        val now = Instant.now()
        orderedIds.forEachIndexed { index, taskId ->
            updateTaskSortOrder(taskId, index, now)
        }
    }

    @Transaction
    suspend fun deleteTaskWithCleanup(taskId: String) {
        val task = getTaskById(taskId) ?: return
        deleteTaskById(taskId)
        task.recurrenceRuleId?.let { deleteRecurrenceRuleById(it) }
    }
}

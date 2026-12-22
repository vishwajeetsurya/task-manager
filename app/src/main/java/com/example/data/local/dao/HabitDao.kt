package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.HabitLogEntity
import com.example.data.local.entity.HabitWithLogs
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

@Dao
interface HabitDao {

    @Transaction
    @Query("SELECT * FROM habits ORDER BY isArchived ASC, sortOrder ASC, createdAt ASC")
    fun observeAllHabitsWithLogs(): Flow<List<HabitWithLogs>>

    @Query("SELECT * FROM habit_logs WHERE date BETWEEN :start AND :end ORDER BY date ASC")
    fun observeLogsInRange(start: LocalDate, end: LocalDate): Flow<List<HabitLogEntity>>

    @Query("SELECT * FROM habits WHERE id = :habitId LIMIT 1")
    suspend fun getHabitById(habitId: String): HabitEntity?

    @Query("SELECT * FROM habit_logs WHERE habitId = :habitId AND date = :date LIMIT 1")
    suspend fun getLogForDate(habitId: String, date: LocalDate): HabitLogEntity?

    @Query("SELECT * FROM habits ORDER BY sortOrder ASC")
    suspend fun getAllHabits(): List<HabitEntity>

    @Query("SELECT * FROM habit_logs ORDER BY date ASC")
    suspend fun getAllHabitLogs(): List<HabitLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabit(habit: HabitEntity)

    @Update
    suspend fun updateHabit(habit: HabitEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHabitLog(log: HabitLogEntity)

    @Query("DELETE FROM habit_logs WHERE habitId = :habitId AND date = :date")
    suspend fun deleteHabitLog(habitId: String, date: LocalDate)

    @Query("DELETE FROM habits WHERE id = :habitId")
    suspend fun deleteHabitById(habitId: String)

    @Query("UPDATE habits SET isArchived = :archived, updatedAt = :updatedAt WHERE id = :habitId")
    suspend fun setHabitArchived(habitId: String, archived: Boolean, updatedAt: Instant = Instant.now())

    @Transaction
    suspend fun incrementHabitProgress(habitId: String, date: LocalDate, delta: Int = 1) {
        val habit = getHabitById(habitId) ?: return
        val existing = getLogForDate(habitId, date)
        val currentCount = existing?.completedCount ?: 0
        val nextCount = (currentCount + delta).coerceIn(0, habit.targetCount.coerceAtLeast(1))
        if (nextCount == 0 && existing != null) {
            deleteHabitLog(habitId, date)
        } else if (nextCount > 0) {
            upsertHabitLog(
                HabitLogEntity(
                    id = existing?.id ?: UUID.randomUUID().toString(),
                    habitId = habitId,
                    date = date,
                    completedCount = nextCount,
                    isCompleted = nextCount >= habit.targetCount.coerceAtLeast(1),
                    note = existing?.note.orEmpty(),
                    loggedAt = Instant.now(),
                    zoneId = ZoneId.systemDefault()
                )
            )
        }
    }

    @Transaction
    suspend fun toggleHabitCompletion(habitId: String, date: LocalDate) {
        val habit = getHabitById(habitId) ?: return
        val existing = getLogForDate(habitId, date)
        if (existing?.isCompleted == true) {
            deleteHabitLog(habitId, date)
        } else {
            upsertHabitLog(
                HabitLogEntity(
                    id = existing?.id ?: UUID.randomUUID().toString(),
                    habitId = habitId,
                    date = date,
                    completedCount = habit.targetCount.coerceAtLeast(1),
                    isCompleted = true,
                    note = existing?.note.orEmpty(),
                    loggedAt = Instant.now(),
                    zoneId = ZoneId.systemDefault()
                )
            )
        }
    }
}

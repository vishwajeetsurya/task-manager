package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.data.local.entity.DailyReflectionEntity
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

@Dao
interface ReflectionDao {

    @Query("SELECT * FROM daily_reflections ORDER BY date DESC")
    fun observeAllReflections(): Flow<List<DailyReflectionEntity>>

    @Query("SELECT * FROM daily_reflections WHERE date = :date LIMIT 1")
    fun observeReflectionByDate(date: LocalDate): Flow<DailyReflectionEntity?>

    @Query("SELECT * FROM daily_reflections WHERE date = :date LIMIT 1")
    suspend fun getReflectionByDate(date: LocalDate): DailyReflectionEntity?

    @Query("SELECT * FROM daily_reflections ORDER BY date ASC")
    suspend fun getAllReflections(): List<DailyReflectionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReflection(reflection: DailyReflectionEntity)

    @Transaction
    suspend fun saveReflectionForDate(
        date: LocalDate,
        mood: Int,
        energy: Int,
        gratitude: String,
        highlights: String,
        tomorrowFocus: String,
        dailyWins: String = "",
        tomorrowTop3: String = ""
    ) {
        val existing = getReflectionByDate(date)
        upsertReflection(
            DailyReflectionEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                date = date,
                mood = mood.coerceIn(1, 5),
                energy = energy.coerceIn(1, 5),
                gratitudeText = gratitude.trim(),
                highlightsText = highlights.trim(),
                tomorrowFocusText = tomorrowFocus.trim(),
                dailyWinsText = dailyWins.trim(),
                tomorrowTop3Text = tomorrowTop3.trim(),
                zoneId = ZoneId.systemDefault(),
                updatedAt = Instant.now()
            )
        )
    }
}

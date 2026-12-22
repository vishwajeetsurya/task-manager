package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.FocusMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

@Entity(
    tableName = "focus_sessions",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("date"),
        Index("taskId"),
        Index("habitId")
    ]
)
data class FocusSessionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val taskId: String? = null,
    val habitId: String? = null,
    val durationSeconds: Int,
    val targetSeconds: Int,
    val mode: FocusMode = FocusMode.POMODORO,
    val startedAt: Instant,
    val endedAt: Instant = Instant.now(),
    val date: LocalDate = LocalDate.now(ZoneId.systemDefault()),
    val zoneId: ZoneId = ZoneId.systemDefault(),
    val completed: Boolean = true
)

@Entity(
    tableName = "daily_reflections",
    indices = [Index(value = ["date"], unique = true)]
)
data class DailyReflectionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val date: LocalDate,
    val mood: Int = 3,
    val energy: Int = 3,
    val gratitudeText: String = "",
    val highlightsText: String = "",
    val tomorrowFocusText: String = "",
    val dailyWinsText: String = "",
    val tomorrowTop3Text: String = "",
    val zoneId: ZoneId = ZoneId.systemDefault(),
    val updatedAt: Instant = Instant.now()
)

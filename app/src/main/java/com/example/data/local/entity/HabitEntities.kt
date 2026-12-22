package com.example.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.data.model.HabitFrequency
import com.example.data.model.ReminderMode
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

@Entity(
    tableName = "habits",
    indices = [Index("isArchived"), Index("sortOrder")]
)
data class HabitEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String = "",
    val iconName: String = "spa",
    val colorHex: String = "#123B35",
    val targetCount: Int = 1,
    val unit: String = "times",
    val frequency: HabitFrequency = HabitFrequency.DAILY,
    val targetDaysPerWeek: Int = 7,
    val daysOfWeekMask: Int = 127,
    val reminderTime: LocalTime? = null,
    val reminderMode: ReminderMode = ReminderMode.OFF,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now()
)

@Entity(
    tableName = "habit_logs",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["habitId", "date"], unique = true),
        Index("date")
    ]
)
data class HabitLogEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val habitId: String,
    val date: LocalDate,
    val completedCount: Int = 0,
    val isCompleted: Boolean = false,
    val note: String = "",
    val loggedAt: Instant = Instant.now(),
    val zoneId: ZoneId = ZoneId.systemDefault()
)

data class HabitWithLogs(
    @Embedded val habit: HabitEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "habitId"
    )
    val logs: List<HabitLogEntity> = emptyList()
)

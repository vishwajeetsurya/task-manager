package com.example.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.data.model.RecurrenceFrequency
import com.example.data.model.ReminderMode
import com.example.data.model.TaskLogStatus
import com.example.data.model.TaskPriority
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

@Entity(tableName = "recurrence_rules")
data class RecurrenceRuleEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val frequency: RecurrenceFrequency,
    val interval: Int = 1,
    /** Bitmask for DayOfWeek (bit 0 = Monday .. bit 6 = Sunday). 127 = every day. */
    val daysOfWeekMask: Int = 127,
    val startDate: LocalDate,
    val endDate: LocalDate? = null,
    val maxOccurrences: Int? = null,
    val createdAt: Instant = Instant.now()
)

@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(
            entity = RecurrenceRuleEntity::class,
            parentColumns = ["id"],
            childColumns = ["recurrenceRuleId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("dueDate"),
        Index("recurrenceRuleId"),
        Index("isCompleted"),
        Index("isArchived"),
        Index("sortOrder"),
        Index("goalId")
    ]
)
data class TaskEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val notes: String = "",
    val dueDate: LocalDate? = null,
    val dueTime: LocalTime? = null,
    val endTime: LocalTime? = null,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val estimatedMinutes: Int = 15,
    val category: String = "",
    val recurrenceRuleId: String? = null,
    val goalId: String? = null,
    val isCompleted: Boolean = false,
    val isArchived: Boolean = false,
    val reminderMode: ReminderMode = ReminderMode.OFF,
    val sortOrder: Int = 0,
    val completedAt: Instant? = null,
    val zoneId: ZoneId = ZoneId.systemDefault(),
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now()
)

@Entity(
    tableName = "task_logs",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["taskId", "occurrenceDate"], unique = true),
        Index("occurrenceDate")
    ]
)
data class TaskLogEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val taskId: String,
    val occurrenceDate: LocalDate,
    val status: TaskLogStatus,
    val completedAt: Instant = Instant.now(),
    val note: String = "",
    val zoneId: ZoneId = ZoneId.systemDefault()
)

data class TaskWithRecurrence(
    @Embedded val task: TaskEntity,
    @Relation(
        parentColumn = "recurrenceRuleId",
        entityColumn = "id"
    )
    val recurrenceRule: RecurrenceRuleEntity? = null
)

package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.model.FocusMode
import com.example.data.model.GoalStatus
import com.example.data.model.HabitFrequency
import com.example.data.model.RecurrenceFrequency
import com.example.data.model.ReminderMode
import com.example.data.model.TaskLogStatus
import com.example.data.model.TaskPriority
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Timezone-safe Room converters.
 * - Calendar dates (LocalDate) persist as ISO-8601 strings (yyyy-MM-dd) so DST or timezone travel
 *   never shifts a habit/task day.
 * - Wall-clock times (LocalTime) persist as ISO strings (HH:mm).
 * - Absolute moments (Instant) persist as UTC epoch milliseconds.
 */
class UdayaTypeConverters {

    @TypeConverter
    fun fromLocalDate(value: LocalDate?): String? = value?.format(DateTimeFormatter.ISO_LOCAL_DATE)

    @TypeConverter
    fun toLocalDate(value: String?): LocalDate? =
        value?.takeIf { it.isNotBlank() }?.let { LocalDate.parse(it, DateTimeFormatter.ISO_LOCAL_DATE) }

    @TypeConverter
    fun fromLocalTime(value: LocalTime?): String? = value?.format(DateTimeFormatter.ISO_LOCAL_TIME)

    @TypeConverter
    fun toLocalTime(value: String?): LocalTime? =
        value?.takeIf { it.isNotBlank() }?.let { LocalTime.parse(it, DateTimeFormatter.ISO_LOCAL_TIME) }

    @TypeConverter
    fun fromInstant(value: Instant?): Long? = value?.toEpochMilli()

    @TypeConverter
    fun toInstant(value: Long?): Instant? = value?.let(Instant::ofEpochMilli)

    @TypeConverter
    fun fromZoneId(value: ZoneId?): String? = value?.id

    @TypeConverter
    fun toZoneId(value: String?): ZoneId? = value?.takeIf { it.isNotBlank() }?.let(ZoneId::of)

    @TypeConverter
    fun fromTaskPriority(value: TaskPriority?): String? = value?.name

    @TypeConverter
    fun toTaskPriority(value: String?): TaskPriority? =
        value?.let { runCatching { TaskPriority.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromRecurrenceFrequency(value: RecurrenceFrequency?): String? = value?.name

    @TypeConverter
    fun toRecurrenceFrequency(value: String?): RecurrenceFrequency? =
        value?.let { runCatching { RecurrenceFrequency.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromTaskLogStatus(value: TaskLogStatus?): String? = value?.name

    @TypeConverter
    fun toTaskLogStatus(value: String?): TaskLogStatus? =
        value?.let { runCatching { TaskLogStatus.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromHabitFrequency(value: HabitFrequency?): String? = value?.name

    @TypeConverter
    fun toHabitFrequency(value: String?): HabitFrequency? =
        value?.let { runCatching { HabitFrequency.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromGoalStatus(value: GoalStatus?): String? = value?.name

    @TypeConverter
    fun toGoalStatus(value: String?): GoalStatus? =
        value?.let { runCatching { GoalStatus.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromFocusMode(value: FocusMode?): String? = value?.name

    @TypeConverter
    fun toFocusMode(value: String?): FocusMode? =
        value?.let { runCatching { FocusMode.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun fromReminderMode(value: ReminderMode?): String = (value ?: ReminderMode.OFF).name

    @TypeConverter
    fun toReminderMode(value: String?): ReminderMode =
        value?.let { runCatching { ReminderMode.valueOf(it) }.getOrNull() } ?: ReminderMode.OFF
}

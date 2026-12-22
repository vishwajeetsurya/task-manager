package com.example.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.data.local.dao.FocusDao
import com.example.data.local.dao.GoalDao
import com.example.data.local.dao.HabitDao
import com.example.data.local.dao.ReflectionDao
import com.example.data.local.dao.TaskDao
import com.example.data.local.entity.DailyReflectionEntity
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.GoalEntity
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.HabitLogEntity
import com.example.data.local.entity.MilestoneEntity
import com.example.data.local.entity.RecurrenceRuleEntity
import com.example.data.local.entity.TaskEntity
import com.example.data.local.entity.TaskLogEntity

@Database(
    entities = [
        RecurrenceRuleEntity::class,
        TaskEntity::class,
        TaskLogEntity::class,
        HabitEntity::class,
        HabitLogEntity::class,
        GoalEntity::class,
        MilestoneEntity::class,
        FocusSessionEntity::class,
        DailyReflectionEntity::class
    ],
    version = 4,
    exportSchema = false
)
@TypeConverters(UdayaTypeConverters::class)
abstract class UdayaDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun habitDao(): HabitDao
    abstract fun goalDao(): GoalDao
    abstract fun focusDao(): FocusDao
    abstract fun reflectionDao(): ReflectionDao

    companion object {
        const val DATABASE_NAME = "udaya_database"
    }
}

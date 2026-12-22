package com.example.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Explicit Room migration registry.
 * Preserves all user records across v1 -> v2 -> v3 upgrades with no destructive fallback.
 */
object UdayaDatabaseMigrations {
    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE tasks ADD COLUMN endTime TEXT")
            db.execSQL("ALTER TABLE tasks ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE tasks ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_tasks_isArchived ON tasks(isArchived)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_tasks_sortOrder ON tasks(sortOrder)")
        }
    }

    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE tasks ADD COLUMN goalId TEXT")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_tasks_goalId ON tasks(goalId)")
            db.execSQL("ALTER TABLE goals ADD COLUMN horizonDays INTEGER NOT NULL DEFAULT 30")
            db.execSQL("ALTER TABLE goals ADD COLUMN weeklyReviewNote TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE daily_reflections ADD COLUMN dailyWinsText TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE daily_reflections ADD COLUMN tomorrowTop3Text TEXT NOT NULL DEFAULT ''")
        }
    }

    val MIGRATION_3_4: Migration = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE tasks ADD COLUMN reminderMode TEXT NOT NULL DEFAULT 'OFF'")
            db.execSQL("ALTER TABLE habits ADD COLUMN reminderMode TEXT NOT NULL DEFAULT 'OFF'")
        }
    }

    val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
}

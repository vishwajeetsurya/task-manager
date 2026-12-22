package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.UdayaDatabase
import com.example.data.local.UdayaDatabaseMigrations
import com.example.data.local.entity.DailyReflectionEntity
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.GoalEntity
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.MilestoneEntity
import com.example.data.local.entity.RecurrenceRuleEntity
import com.example.data.local.entity.TaskEntity
import com.example.data.model.FocusMode
import com.example.data.model.RecurrenceFrequency
import com.example.data.model.TaskLogStatus
import com.example.data.model.TaskPriority
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UdayaDatabaseAndMigrationTest {

    private lateinit var db: UdayaDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, UdayaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun task_crud_recurrence_and_preserved_logs() = runTest {
        val today = LocalDate.of(2026, 12, 22)
        val rule = RecurrenceRuleEntity(id = "r1", frequency = RecurrenceFrequency.DAILY, startDate = today.minusDays(5))
        val task = TaskEntity(id = "t1", title = "Meditate", priority = TaskPriority.HIGH, dueDate = today)

        db.taskDao().createTaskWithRecurrence(task, rule)
        db.taskDao().toggleTaskCompletionForDate("t1", today.minusDays(1))
        db.taskDao().skipTaskForDate("t1", today, "Travel")

        // Updating task title preserves historical task_logs records
        db.taskDao().updateTaskWithRecurrence(
            task = task.copy(title = "Morning breathwork", recurrenceRuleId = rule.id),
            newRule = rule,
            clearRecurrence = false
        )

        val updated = db.taskDao().getTaskById("t1")
        assertEquals("Morning breathwork", updated?.title)
        assertEquals(TaskLogStatus.COMPLETED, db.taskDao().getTaskLog("t1", today.minusDays(1))?.status)
        assertEquals(TaskLogStatus.SKIPPED, db.taskDao().getTaskLog("t1", today)?.status)

        db.taskDao().deleteTaskWithCleanup("t1")
        assertNull(db.taskDao().getTaskById("t1"))
        assertNull(db.taskDao().getRecurrenceRuleById("r1"))
    }

    @Test
    fun goal_linking_and_delete_unlinks_tasks() = runTest {
        val goal = GoalEntity(id = "g1", title = "Finish course", category = "LEARNING", horizonDays = 60)
        val milestone = MilestoneEntity(id = "m1", goalId = "g1", title = "Module 1")
        val task = TaskEntity(id = "t1", title = "Study chapter 1", goalId = "g1")

        db.goalDao().insertGoalWithMilestones(goal, listOf(milestone))
        db.taskDao().insertTask(task)

        db.goalDao().toggleMilestoneAndSyncGoalStatus("m1")
        assertEquals("COMPLETED", db.goalDao().getGoalById("g1")?.status?.name)

        db.goalDao().deleteGoalWithUnlink("g1")
        assertNull(db.goalDao().getGoalById("g1"))
        assertNotNull(db.taskDao().getTaskById("t1"))
        assertNull(db.taskDao().getTaskById("t1")?.goalId)
    }

    @Test
    fun habit_focus_reflection_crud_and_clear_all() = runTest {
        val today = LocalDate.of(2026, 12, 22)
        db.habitDao().insertHabit(HabitEntity(id = "h1", title = "Water", targetCount = 2, unit = "L"))
        db.habitDao().incrementHabitProgress("h1", today, 1)
        assertEquals(false, db.habitDao().getLogForDate("h1", today)?.isCompleted)
        db.habitDao().incrementHabitProgress("h1", today, 1)
        assertEquals(true, db.habitDao().getLogForDate("h1", today)?.isCompleted)

        db.focusDao().insertSession(
            FocusSessionEntity(
                id = "f1",
                durationSeconds = 300,
                targetSeconds = 300,
                mode = FocusMode.QUICK_5,
                startedAt = Instant.now(),
                date = today
            )
        )
        assertEquals(1, db.focusDao().getAllSessions().size)

        db.reflectionDao().upsertReflection(
            DailyReflectionEntity(id = "dr1", date = today, mood = 4, energy = 5, dailyWinsText = "Good pace")
        )
        assertEquals(4, db.reflectionDao().getReflectionByDate(today)?.mood)

        db.clearAllTables()
        assertTrue(db.habitDao().getAllHabits().isEmpty())
        assertTrue(db.focusDao().getAllSessions().isEmpty())
        assertTrue(db.reflectionDao().getAllReflections().isEmpty())
    }

    @Test
    fun explicit_migrations_1_to_2_to_3_to_4_preserve_data_and_add_columns() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "udaya_migration_test.db"
        context.deleteDatabase(dbName)
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "CREATE TABLE tasks (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, isCompleted INTEGER NOT NULL DEFAULT 0)"
                    )
                    db.execSQL(
                        "CREATE TABLE habits (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL)"
                    )
                    db.execSQL(
                        "CREATE TABLE goals (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL)"
                    )
                    db.execSQL(
                        "CREATE TABLE daily_reflections (id TEXT NOT NULL PRIMARY KEY, date TEXT NOT NULL)"
                    )
                    db.execSQL("INSERT INTO tasks (id, title, isCompleted) VALUES ('old_t', 'Walk', 1)")
                    db.execSQL("INSERT INTO habits (id, title) VALUES ('old_h', 'Water')")
                    db.execSQL("INSERT INTO goals (id, title) VALUES ('old_g', 'Fitness')")
                    db.execSQL("INSERT INTO daily_reflections (id, date) VALUES ('old_r', '2026-12-01')")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        try {
            val supportDb = helper.writableDatabase
            UdayaDatabaseMigrations.MIGRATION_1_2.migrate(supportDb)
            UdayaDatabaseMigrations.MIGRATION_2_3.migrate(supportDb)
            UdayaDatabaseMigrations.MIGRATION_3_4.migrate(supportDb)

            supportDb.query(
                "SELECT id, title, isArchived, sortOrder, endTime, goalId, reminderMode FROM tasks WHERE id = 'old_t'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Walk", cursor.getString(1))
                assertEquals(0, cursor.getInt(2))
                assertEquals(0, cursor.getInt(3))
                assertTrue(cursor.isNull(4))
                assertTrue(cursor.isNull(5))
                assertEquals("OFF", cursor.getString(6))
            }

            supportDb.query(
                "SELECT id, title, reminderMode FROM habits WHERE id = 'old_h'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Water", cursor.getString(1))
                assertEquals("OFF", cursor.getString(2))
            }

            supportDb.query(
                "SELECT id, title, horizonDays, weeklyReviewNote FROM goals WHERE id = 'old_g'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Fitness", cursor.getString(1))
                assertEquals(30, cursor.getInt(2))
                assertEquals("", cursor.getString(3))
            }

            supportDb.query(
                "SELECT id, date, dailyWinsText, tomorrowTop3Text FROM daily_reflections WHERE id = 'old_r'"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("2026-12-01", cursor.getString(1))
                assertEquals("", cursor.getString(2))
                assertEquals("", cursor.getString(3))
            }
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }
}

package com.example.di

import android.content.Context
import androidx.room.Room
import com.example.data.local.UdayaDatabase
import com.example.data.local.UdayaDatabaseMigrations
import com.example.data.local.dao.FocusDao
import com.example.data.local.dao.GoalDao
import com.example.data.local.dao.HabitDao
import com.example.data.local.dao.ReflectionDao
import com.example.data.local.dao.TaskDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideUdayaDatabase(@ApplicationContext context: Context): UdayaDatabase {
        return Room.databaseBuilder(
            context,
            UdayaDatabase::class.java,
            UdayaDatabase.DATABASE_NAME
        )
            .addMigrations(*UdayaDatabaseMigrations.ALL_MIGRATIONS)
            .build()
    }

    @Provides
    fun provideTaskDao(database: UdayaDatabase): TaskDao = database.taskDao()

    @Provides
    fun provideHabitDao(database: UdayaDatabase): HabitDao = database.habitDao()

    @Provides
    fun provideGoalDao(database: UdayaDatabase): GoalDao = database.goalDao()

    @Provides
    fun provideFocusDao(database: UdayaDatabase): FocusDao = database.focusDao()

    @Provides
    fun provideReflectionDao(database: UdayaDatabase): ReflectionDao = database.reflectionDao()
}

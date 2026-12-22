package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.udayaDataStore: DataStore<Preferences> by preferencesDataStore(name = "udaya_preferences")

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val primaryGoal: String = "",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val displayName: String = "",
    val morningReminderEnabled: Boolean = false,
    val morningReminderHour: Int = 7,
    val morningReminderMinute: Int = 0,
    val quietHoursEnabled: Boolean = false,
    val quietHoursStartMinutes: Int = 22 * 60,
    val quietHoursEndMinutes: Int = 7 * 60,
    val allowAlarmsDuringQuietHours: Boolean = true,
    val dismissedSuggestionKeys: Set<String> = emptySet()
)

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val PRIMARY_GOAL = stringPreferencesKey("primary_goal")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val LANGUAGE = stringPreferencesKey("language")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val MORNING_REMINDER_ENABLED = booleanPreferencesKey("morning_reminder_enabled")
        val MORNING_REMINDER_HOUR = intPreferencesKey("morning_reminder_hour")
        val MORNING_REMINDER_MINUTE = intPreferencesKey("morning_reminder_minute")
        val QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
        val QUIET_HOURS_START_MINUTES = intPreferencesKey("quiet_hours_start_minutes")
        val QUIET_HOURS_END_MINUTES = intPreferencesKey("quiet_hours_end_minutes")
        val ALLOW_ALARMS_IN_QUIET_HOURS = booleanPreferencesKey("allow_alarms_in_quiet_hours")
        val DISMISSED_SUGGESTIONS = stringSetPreferencesKey("dismissed_suggestions")
    }

    val preferences: Flow<UserPreferences> = context.udayaDataStore.data.map { prefs ->
        UserPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            primaryGoal = prefs[Keys.PRIMARY_GOAL].orEmpty(),
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            language = prefs[Keys.LANGUAGE]
                ?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
                ?: AppLanguage.SYSTEM,
            displayName = prefs[Keys.DISPLAY_NAME].orEmpty(),
            morningReminderEnabled = prefs[Keys.MORNING_REMINDER_ENABLED] ?: false,
            morningReminderHour = prefs[Keys.MORNING_REMINDER_HOUR] ?: 7,
            morningReminderMinute = prefs[Keys.MORNING_REMINDER_MINUTE] ?: 0,
            quietHoursEnabled = prefs[Keys.QUIET_HOURS_ENABLED] ?: false,
            quietHoursStartMinutes = prefs[Keys.QUIET_HOURS_START_MINUTES] ?: (22 * 60),
            quietHoursEndMinutes = prefs[Keys.QUIET_HOURS_END_MINUTES] ?: (7 * 60),
            allowAlarmsDuringQuietHours = prefs[Keys.ALLOW_ALARMS_IN_QUIET_HOURS] ?: true,
            dismissedSuggestionKeys = prefs[Keys.DISMISSED_SUGGESTIONS].orEmpty()
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean, primaryGoal: String? = null) {
        context.udayaDataStore.edit {
            it[Keys.ONBOARDING_COMPLETED] = completed
            if (primaryGoal != null) {
                it[Keys.PRIMARY_GOAL] = primaryGoal
            }
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.udayaDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.udayaDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.udayaDataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setDisplayName(name: String) {
        context.udayaDataStore.edit { it[Keys.DISPLAY_NAME] = name.trim() }
    }

    suspend fun setMorningReminder(enabled: Boolean, hour: Int, minute: Int) {
        context.udayaDataStore.edit {
            it[Keys.MORNING_REMINDER_ENABLED] = enabled
            it[Keys.MORNING_REMINDER_HOUR] = hour.coerceIn(0, 23)
            it[Keys.MORNING_REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setQuietHours(enabled: Boolean, startMinutes: Int, endMinutes: Int) {
        context.udayaDataStore.edit {
            it[Keys.QUIET_HOURS_ENABLED] = enabled
            it[Keys.QUIET_HOURS_START_MINUTES] = startMinutes.coerceIn(0, 23 * 60 + 59)
            it[Keys.QUIET_HOURS_END_MINUTES] = endMinutes.coerceIn(0, 23 * 60 + 59)
        }
    }

    suspend fun setAllowAlarmsDuringQuietHours(allow: Boolean) {
        context.udayaDataStore.edit { it[Keys.ALLOW_ALARMS_IN_QUIET_HOURS] = allow }
    }

    suspend fun dismissSuggestionKey(key: String) {
        context.udayaDataStore.edit { prefs ->
            val current = prefs[Keys.DISMISSED_SUGGESTIONS].orEmpty()
            prefs[Keys.DISMISSED_SUGGESTIONS] = current + key
        }
    }

    suspend fun resetAllData(keepOnboardingDone: Boolean = true) {
        context.udayaDataStore.edit { prefs ->
            val lang = prefs[Keys.LANGUAGE]
            val theme = prefs[Keys.THEME_MODE]
            prefs.clear()
            if (keepOnboardingDone) prefs[Keys.ONBOARDING_COMPLETED] = true
            lang?.let { prefs[Keys.LANGUAGE] = it }
            theme?.let { prefs[Keys.THEME_MODE] = it }
        }
    }

    companion object {
        /**
         * Returns true if [nowMinutes] (0..1439) falls inside [startMinutes, endMinutes),
         * properly supporting overnight quiet windows (e.g., 22:00 to 07:00).
         */
        fun isWithinQuietHours(nowMinutes: Int, startMinutes: Int, endMinutes: Int): Boolean {
            val now = nowMinutes.mod(1440)
            val start = startMinutes.mod(1440)
            val end = endMinutes.mod(1440)
            if (start == end) return false
            return if (start < end) {
                now in start until end
            } else {
                now >= start || now < end
            }
        }
    }
}

package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "smart_calendar_settings")

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val globalReminderEnabled: Boolean = true,
    val globalReminderOffsetMinutes: Int = 30,
    val workStartMinute: Int = 8 * 60,
    val workEndMinute: Int = 22 * 60,
    val lastBackupEpochMillis: Long = 0L
)

class SettingsPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val GLOBAL_REMINDER_ENABLED = booleanPreferencesKey("global_reminder_enabled")
        val GLOBAL_REMINDER_OFFSET = intPreferencesKey("global_reminder_offset_minutes")
        val WORK_START = intPreferencesKey("work_start_minute")
        val WORK_END = intPreferencesKey("work_end_minute")
        val LAST_BACKUP = longPreferencesKey("last_backup_millis")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val mode = prefs[Keys.THEME_MODE]?.let {
            runCatching { ThemeMode.valueOf(it) }.getOrDefault(ThemeMode.SYSTEM)
        } ?: ThemeMode.SYSTEM

        AppSettings(
            themeMode = mode,
            globalReminderEnabled = prefs[Keys.GLOBAL_REMINDER_ENABLED] ?: true,
            globalReminderOffsetMinutes = prefs[Keys.GLOBAL_REMINDER_OFFSET] ?: 30,
            workStartMinute = prefs[Keys.WORK_START] ?: (8 * 60),
            workEndMinute = prefs[Keys.WORK_END] ?: (22 * 60),
            lastBackupEpochMillis = prefs[Keys.LAST_BACKUP] ?: 0L
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setGlobalReminderEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.GLOBAL_REMINDER_ENABLED] = enabled }
    }

    suspend fun setGlobalReminderOffsetMinutes(minutes: Int) {
        context.settingsDataStore.edit { it[Keys.GLOBAL_REMINDER_OFFSET] = minutes }
    }

    suspend fun setWorkHours(startMinute: Int, endMinute: Int) {
        context.settingsDataStore.edit {
            it[Keys.WORK_START] = startMinute
            it[Keys.WORK_END] = endMinute
        }
    }

    suspend fun setLastBackupTimestamp(millis: Long) {
        context.settingsDataStore.edit { it[Keys.LAST_BACKUP] = millis }
    }
}

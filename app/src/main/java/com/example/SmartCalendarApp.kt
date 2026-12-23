package com.example

import android.app.Application
import com.example.data.local.SettingsPreferences
import com.example.data.local.SmartCalendarDatabase
import com.example.data.repository.CalendarRepository
import com.example.reminder.ReminderScheduler

class SmartCalendarApp : Application() {
    lateinit var database: SmartCalendarDatabase
        private set
    lateinit var repository: CalendarRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = SmartCalendarDatabase.getInstance(this)
        val settingsPreferences = SettingsPreferences(this)
        repository = CalendarRepository(
            eventDao = database.eventDao(),
            templateDao = database.templateDao(),
            settingsPreferences = settingsPreferences
        )
        ReminderScheduler.ensureChannel(this)
    }
}

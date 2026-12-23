package com.example.data.repository

import com.example.data.local.AppSettings
import com.example.data.local.EventDao
import com.example.data.local.SettingsPreferences
import com.example.data.local.TemplateDao
import com.example.data.model.CalendarEvent
import com.example.data.model.EventTemplate
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow

class CalendarRepository(
    private val eventDao: EventDao,
    private val templateDao: TemplateDao,
    private val settingsPreferences: SettingsPreferences
) {
    val events: Flow<List<CalendarEvent>> = eventDao.observeAllEvents()
    val templates: Flow<List<EventTemplate>> = templateDao.observeAllTemplates()
    val settings: Flow<AppSettings> = settingsPreferences.settingsFlow

    suspend fun getAllEventsSnapshot(): List<CalendarEvent> = eventDao.getAllEventsSnapshot()
    suspend fun getAllTemplatesSnapshot(): List<EventTemplate> = templateDao.getAllTemplatesSnapshot()

    suspend fun insertEvent(event: CalendarEvent): Long = eventDao.insertEvent(event)
    suspend fun updateEvent(event: CalendarEvent) = eventDao.updateEvent(event)
    suspend fun deleteEvent(event: CalendarEvent) = eventDao.deleteEvent(event)
    suspend fun deleteEventsByIds(ids: List<Long>) = eventDao.deleteByIds(ids)
    suspend fun insertEvents(events: List<CalendarEvent>) = eventDao.insertAll(events)

    suspend fun replaceAllData(events: List<CalendarEvent>, templates: List<EventTemplate>) {
        eventDao.clearAll()
        templateDao.clearAll()
        if (events.isNotEmpty()) eventDao.insertAll(events)
        if (templates.isNotEmpty()) templateDao.insertAll(templates)
    }

    suspend fun insertTemplate(template: EventTemplate): Long = templateDao.insertTemplate(template)
    suspend fun updateTemplate(template: EventTemplate) = templateDao.updateTemplate(template)
    suspend fun deleteTemplate(template: EventTemplate) = templateDao.deleteTemplate(template)

    suspend fun setThemeMode(mode: ThemeMode) = settingsPreferences.setThemeMode(mode)
    suspend fun setGlobalReminderEnabled(enabled: Boolean) = settingsPreferences.setGlobalReminderEnabled(enabled)
    suspend fun setGlobalReminderOffsetMinutes(minutes: Int) = settingsPreferences.setGlobalReminderOffsetMinutes(minutes)
    suspend fun setWorkHours(startMinute: Int, endMinute: Int) = settingsPreferences.setWorkHours(startMinute, endMinute)
    suspend fun setLastBackupTimestamp(millis: Long) = settingsPreferences.setLastBackupTimestamp(millis)
}

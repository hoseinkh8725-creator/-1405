package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.TypeConverter
import androidx.room.Update
import com.example.data.model.CalendarEvent
import com.example.data.model.EventCategory
import com.example.data.model.EventPriority
import com.example.data.model.EventTemplate
import com.example.data.model.RecurrenceType
import kotlinx.coroutines.flow.Flow

class CalendarConverters {
    @TypeConverter
    fun fromCategory(value: EventCategory): String = value.name

    @TypeConverter
    fun toCategory(value: String): EventCategory =
        runCatching { EventCategory.valueOf(value) }.getOrDefault(EventCategory.PERSONAL)

    @TypeConverter
    fun fromPriority(value: EventPriority): String = value.name

    @TypeConverter
    fun toPriority(value: String): EventPriority =
        runCatching { EventPriority.valueOf(value) }.getOrDefault(EventPriority.NORMAL)

    @TypeConverter
    fun fromRecurrence(value: RecurrenceType): String = value.name

    @TypeConverter
    fun toRecurrence(value: String): RecurrenceType =
        runCatching { RecurrenceType.valueOf(value) }.getOrDefault(RecurrenceType.NONE)
}

@Dao
interface EventDao {
    @Query("SELECT * FROM events ORDER BY epochDay ASC, startMinute ASC")
    fun observeAllEvents(): Flow<List<CalendarEvent>>

    @Query("SELECT * FROM events ORDER BY epochDay ASC, startMinute ASC")
    suspend fun getAllEventsSnapshot(): List<CalendarEvent>

    @Query("SELECT * FROM events WHERE id = :id LIMIT 1")
    suspend fun getEventById(id: Long): CalendarEvent?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: CalendarEvent): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(events: List<CalendarEvent>)

    @Update
    suspend fun updateEvent(event: CalendarEvent)

    @Delete
    suspend fun deleteEvent(event: CalendarEvent)

    @Query("DELETE FROM events WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM events")
    suspend fun clearAll()
}

@Dao
interface TemplateDao {
    @Query("SELECT * FROM templates ORDER BY id ASC")
    fun observeAllTemplates(): Flow<List<EventTemplate>>

    @Query("SELECT * FROM templates ORDER BY id ASC")
    suspend fun getAllTemplatesSnapshot(): List<EventTemplate>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplate(template: EventTemplate): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(templates: List<EventTemplate>)

    @Update
    suspend fun updateTemplate(template: EventTemplate)

    @Delete
    suspend fun deleteTemplate(template: EventTemplate)

    @Query("DELETE FROM templates")
    suspend fun clearAll()
}

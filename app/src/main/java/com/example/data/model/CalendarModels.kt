package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class EventCategory(val titleFa: String, val colorHex: Long) {
    WORK("کاری", 0xFF2563EB),
    STUDY("آموزش", 0xFF7C3AED),
    PERSONAL("شخصی", 0xFF059669),
    HEALTH("ورزش", 0xFFEA580C),
    MEETING("جلسه", 0xFF0284C7),
    URGENT("فوری", 0xFFDC2626)
}

enum class EventPriority(val titleFa: String) {
    NORMAL("عادی"),
    HIGH("مهم"),
    URGENT("فوری")
}

enum class RecurrenceType(val titleFa: String) {
    NONE("بدون تکرار"),
    DAILY("روزانه"),
    WEEKLY("هفتگی"),
    MONTHLY("ماهانه")
}

enum class ThemeMode(val titleFa: String) {
    LIGHT("روشن"),
    DARK("تاریک"),
    SYSTEM("مطابق سیستم")
}

@Entity(tableName = "events")
data class CalendarEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val epochDay: Long,
    val startMinute: Int,
    val durationMinutes: Int,
    val location: String = "",
    val notes: String = "",
    val category: EventCategory = EventCategory.PERSONAL,
    val priority: EventPriority = EventPriority.NORMAL,
    val recurrence: RecurrenceType = RecurrenceType.NONE,
    val reminderEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "templates")
data class EventTemplate(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sampleText: String,
    val defaultHour: Int,
    val defaultMinute: Int,
    val durationMinutes: Int,
    val location: String = "",
    val category: EventCategory = EventCategory.PERSONAL,
    val recurrence: RecurrenceType = RecurrenceType.NONE
)

package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.CalendarEvent
import com.example.data.model.EventCategory
import com.example.data.model.EventPriority
import com.example.data.model.EventTemplate
import com.example.data.model.RecurrenceType
import com.example.util.JalaliCalendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Database(
    entities = [CalendarEvent::class, EventTemplate::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(CalendarConverters::class)
abstract class SmartCalendarDatabase : RoomDatabase() {
    abstract fun eventDao(): EventDao
    abstract fun templateDao(): TemplateDao

    companion object {
        @Volatile
        private var INSTANCE: SmartCalendarDatabase? = null

        fun getInstance(context: Context): SmartCalendarDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): SmartCalendarDatabase {
            return Room.databaseBuilder(
                context,
                SmartCalendarDatabase::class.java,
                "smart_calendar_fa.db"
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                            seedInitialData(getInstance(context))
                        }
                    }
                })
                .build()
        }

        private suspend fun seedInitialData(db: SmartCalendarDatabase) {
            val today = JalaliCalendar.todayEpochDay()
            val defaultTemplates = listOf(
                EventTemplate(
                    name = "باشگاه",
                    sampleText = "امروز ساعت ۱۸ باشگاه ورزشی به مدت ۱ ساعت",
                    defaultHour = 18,
                    defaultMinute = 0,
                    durationMinutes = 60,
                    location = "باشگاه ورزشی",
                    category = EventCategory.HEALTH,
                    recurrence = RecurrenceType.DAILY
                ),
                EventTemplate(
                    name = "جلسه هفتگی",
                    sampleText = "شنبه ساعت ۱۰ صبح جلسه هفتگی تیم در دفتر مرکزی",
                    defaultHour = 10,
                    defaultMinute = 0,
                    durationMinutes = 60,
                    location = "دفتر مرکزی",
                    category = EventCategory.MEETING,
                    recurrence = RecurrenceType.WEEKLY
                ),
                EventTemplate(
                    name = "مطالعه",
                    sampleText = "امشب ساعت ۲۱ مطالعه کتاب به مدت ۴۵ دقیقه در منزل",
                    defaultHour = 21,
                    defaultMinute = 0,
                    durationMinutes = 45,
                    location = "کتابخانه منزل",
                    category = EventCategory.STUDY,
                    recurrence = RecurrenceType.DAILY
                )
            )
            db.templateDao().insertAll(defaultTemplates)

            val starterEvents = listOf(
                CalendarEvent(
                    title = "جلسه هم‌اندیشی طراحی محصول",
                    epochDay = today,
                    startMinute = 9 * 60,
                    durationMinutes = 90,
                    location = "دفتر مرکزی، اتاق شیشه‌ای",
                    category = EventCategory.WORK,
                    priority = EventPriority.HIGH
                ),
                CalendarEvent(
                    title = "مطالعه و مرور معماری اندروید",
                    epochDay = today,
                    startMinute = 12 * 60,
                    durationMinutes = 75,
                    location = "کتابخانه منزل",
                    category = EventCategory.STUDY,
                    priority = EventPriority.NORMAL
                ),
                CalendarEvent(
                    title = "جلسه فروش و بررسی قرارداد",
                    epochDay = today,
                    startMinute = 17 * 60 + 30,
                    durationMinutes = 90,
                    location = "دفتر خیابان ولیعصر",
                    category = EventCategory.MEETING,
                    priority = EventPriority.HIGH
                ),
                CalendarEvent(
                    title = "جلسه هماهنگی تیم",
                    epochDay = today + 1,
                    startMinute = 17 * 60 + 30,
                    durationMinutes = 90,
                    location = "دفتر مرکزی",
                    category = EventCategory.MEETING,
                    priority = EventPriority.NORMAL
                )
            )
            db.eventDao().insertAll(starterEvents)
        }
    }
}

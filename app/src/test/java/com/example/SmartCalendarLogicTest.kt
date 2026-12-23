package com.example

import com.example.data.model.CalendarEvent
import com.example.data.model.EventCategory
import com.example.data.model.RecurrenceType
import com.example.util.JalaliCalendar
import com.example.util.PersianFormat
import com.example.util.PersianNlpParser
import com.example.util.ScheduleAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartCalendarLogicTest {

    @Test
    fun jalaliRoundTripConversion_isAccurate() {
        // 2026-03-21 is Farvardin 1, 1405 (Saturday = 0)
        val nowruzEpoch = JalaliCalendar.gregorianToEpochDay(2026, 3, 21)
        val nowruz = JalaliCalendar.epochDayToJalali(nowruzEpoch)
        assertEquals(1405, nowruz.year)
        assertEquals(1, nowruz.month)
        assertEquals(1, nowruz.day)
        assertEquals(0, nowruz.dayOfWeekPersian())

        // 2026-12-23 is Dey 2, 1405 (Wednesday = 4)
        val wedEpoch = JalaliCalendar.gregorianToEpochDay(2026, 12, 23)
        val wed = JalaliCalendar.epochDayToJalali(wedEpoch)
        assertEquals(1405, wed.year)
        assertEquals(10, wed.month)
        assertEquals(2, wed.day)
        assertEquals(4, wed.dayOfWeekPersian())

        val roundTrip = JalaliCalendar.jalaliToEpochDay(wed.year, wed.month, wed.day)
        assertEquals(wedEpoch, roundTrip)
    }

    @Test
    fun jalaliLeapYear_detectsKnownYears() {
        assertTrue(JalaliCalendar.isLeapJalaliYear(1403))
        assertEquals(30, JalaliCalendar.monthLength(1403, 12))
        assertFalse(JalaliCalendar.isLeapJalaliYear(1404))
        assertEquals(29, JalaliCalendar.monthLength(1404, 12))
    }

    @Test
    fun persianNlp_parsesComplexSampleSentence() {
        val base = JalaliCalendar.jalaliToEpochDay(1405, 10, 3)
        val parsed = PersianNlpParser.parse(
            "فردا ساعت ۵ عصر با آقای رضایی به مدت یک ساعت و نیم در دفتر مرکزی",
            baseEpochDay = base
        )
        assertEquals(base + 1, parsed.epochDay)
        assertEquals(17 * 60, parsed.startMinute)
        assertEquals(90, parsed.durationMinutes)
        assertEquals("دفتر مرکزی", parsed.location)
        assertTrue(parsed.title.contains("رضایی"))
        assertEquals(EventCategory.WORK, parsed.category)
    }

    @Test
    fun persianNlp_parsesWeeklyTemplateSentence() {
        val base = JalaliCalendar.jalaliToEpochDay(1405, 10, 3)
        val parsed = PersianNlpParser.parse(
            "هر هفته شنبه ساعت ۱۰ صبح جلسه هفتگی تیم در دفتر مرکزی",
            baseEpochDay = base
        )
        assertEquals(10 * 60, parsed.startMinute)
        assertEquals(RecurrenceType.WEEKLY, parsed.recurrence)
        assertEquals(EventCategory.MEETING, parsed.category)
        assertEquals("دفتر مرکزی", parsed.location)
    }

    @Test
    fun conflictDetection_findsOverlapAndSuggestsFreeSlots() {
        val day = JalaliCalendar.jalaliToEpochDay(1405, 10, 4)
        val existing = listOf(
            CalendarEvent(
                id = 1,
                title = "جلسه فروش",
                epochDay = day,
                startMinute = 17 * 60 + 30,
                durationMinutes = 90
            )
        )
        val result = ScheduleAnalyzer.detectConflicts(
            events = existing,
            epochDay = day,
            startMinute = 17 * 60,
            durationMinutes = 90
        )
        assertTrue(result.hasConflict)
        assertEquals("جلسه فروش", result.conflictingEvents.first().event.title)
        assertTrue(result.suggestedSlots.isNotEmpty())
        // Ensure no suggestion overlaps existing event
        for (slot in result.suggestedSlots) {
            assertTrue(slot.endMinute <= 17 * 60 + 30 || slot.startMinute >= 19 * 60)
        }
    }

    @Test
    fun freeSlotsFinder_mergesBusyIntervalsCorrectly() {
        val day = JalaliCalendar.jalaliToEpochDay(1405, 10, 3)
        val events = listOf(
            CalendarEvent(id = 1, title = "صبح", epochDay = day, startMinute = 9 * 60, durationMinutes = 90),
            CalendarEvent(id = 2, title = "هم‌پوشان", epochDay = day, startMinute = 10 * 60, durationMinutes = 60),
            CalendarEvent(id = 3, title = "عصر", epochDay = day, startMinute = 18 * 60, durationMinutes = 120)
        )
        val free = ScheduleAnalyzer.findFreeSlotsForDay(
            events = events,
            epochDay = day,
            minDurationMinutes = 60,
            workStartMinute = 8 * 60,
            workEndMinute = 22 * 60
        )
        // Expected: [08:00-09:00], [11:00-18:00], [20:00-22:00]
        assertEquals(3, free.size)
        assertEquals(8 * 60, free[0].startMinute)
        assertEquals(9 * 60, free[0].endMinute)
        assertEquals(11 * 60, free[1].startMinute)
        assertEquals(18 * 60, free[1].endMinute)
        assertEquals(20 * 60, free[2].startMinute)
        assertEquals(22 * 60, free[2].endMinute)
    }

    @Test
    fun persianFormat_formatsDigitsAndDurations() {
        assertEquals("۱۷:۳۰", PersianFormat.time(17 * 60 + 30))
        assertEquals("۱ ساعت و نیم", PersianFormat.duration(90))
        assertEquals("۴۵ دقیقه", PersianFormat.duration(45))
    }
}

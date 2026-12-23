package com.example.util

import com.example.data.model.EventCategory
import com.example.data.model.EventPriority
import com.example.data.model.RecurrenceType

data class ParsedEventDraft(
    val title: String,
    val epochDay: Long,
    val startMinute: Int,
    val durationMinutes: Int,
    val location: String,
    val category: EventCategory,
    val priority: EventPriority,
    val recurrence: RecurrenceType,
    val hasExplicitDate: Boolean,
    val hasExplicitTime: Boolean,
    val hasExplicitDuration: Boolean,
    val hasExplicitLocation: Boolean
)

/**
 * Offline Persian natural language event parser.
 * Handles formal and colloquial Persian sentences completely on-device without internet.
 */
object PersianNlpParser {

    private val numberWords = listOf(
        "بیست و چهار" to 24, "بیست و سه" to 23, "بیست و دو" to 22, "بیست و یک" to 21,
        "پانزده" to 15, "شانزده" to 16, "هفده" to 17, "هجده" to 18, "نوزده" to 19,
        "یازده" to 11, "دوازده" to 12, "سیزده" to 13, "چهارده" to 14,
        "چهل و پنج" to 45, "بیست" to 20, "سی" to 30, "چهل" to 40, "پنجاه" to 50,
        "یک" to 1, "یه" to 1, "دو" to 2, "سه" to 3, "چهار" to 4, "پنج" to 5,
        "شش" to 6, "شیش" to 6, "هفت" to 7, "هشت" to 8, "نه" to 9, "ده" to 10
    )

    private val monthNameToNumber = mapOf(
        "فروردین" to 1, "اردیبهشت" to 2, "خرداد" to 3,
        "تیر" to 4, "مرداد" to 5, "شهریور" to 6,
        "مهر" to 7, "آبان" to 8, "ابان" to 8, "آذر" to 9, "اذر" to 9,
        "دی" to 10, "بهمن" to 11, "اسفند" to 12
    )

    private val weekdayMap = listOf(
        "پنجشنبه" to 5, "پنج شنبه" to 5,
        "چهارشنبه" to 4, "چهار شنبه" to 4,
        "سه شنبه" to 3,
        "دوشنبه" to 2, "دو شنبه" to 2,
        "یکشنبه" to 1, "یک شنبه" to 1,
        "جمعه" to 6,
        "شنبه" to 0
    )

    fun parse(rawInput: String, baseEpochDay: Long = JalaliCalendar.todayEpochDay()): ParsedEventDraft {
        val original = rawInput.trim()
        var working = PersianFormat.normalizeDigits(original)
            .replace(Regex("\\s+"), " ")
            .trim()

        // 1. Parse recurrence
        val recurrence = when {
            working.contains(Regex("(هر\\s*روز|روزانه)")) -> RecurrenceType.DAILY
            working.contains(Regex("(هر\\s*هفته|هفتگی)")) -> RecurrenceType.WEEKLY
            working.contains(Regex("(هر\\s*ماه|ماهانه)")) -> RecurrenceType.MONTHLY
            else -> RecurrenceType.NONE
        }
        working = working
            .replace(Regex("(هر\\s*روز|روزانه|هر\\s*هفته|هفتگی|هر\\s*ماه|ماهانه)"), " ")
            .trim()

        // 2. Parse priority
        val priority = when {
            working.contains(Regex("(فوری|اضطراری|خیلی\\s*مهم|ضروری)")) -> EventPriority.URGENT
            working.contains(Regex("(مهم|حساس|اولویت\\s*بالا)")) -> EventPriority.HIGH
            else -> EventPriority.NORMAL
        }

        // 3. Parse duration BEFORE time so phrases like "یک ساعت و نیم" don't confuse time regex
        var durationMinutes = 60
        var hasDuration = false

        val durationComplexRegex = Regex(
            "(?:به\\s*مدت\\s*)?(یک|یه|دو|سه|چهار|پنج|\\d+(?:\\.\\d+)?)\\s*ساعت\\s*(?:و\\s*(نیم|ربع|(\\d+|پانزده|بیست|سی|چهل|چهل و پنج)\\s*دقیقه))?"
        )
        durationComplexRegex.find(working)?.let { match ->
            val hStr = match.groupValues[1]
            val hours = hStr.toDoubleOrNull() ?: wordToNumber(hStr)?.toDouble() ?: 1.0
            var total = (hours * 60).toInt()
            val tail = match.groupValues[2]
            if (tail == "نیم") total += 30
            else if (tail == "ربع") total += 15
            else if (match.groupValues[3].isNotEmpty()) {
                val mStr = match.groupValues[3]
                total += mStr.toIntOrNull() ?: wordToNumber(mStr) ?: 0
            }
            if (total in 15..720) {
                durationMinutes = total
                hasDuration = true
                working = working.removeRange(match.range)
            }
        }

        if (!hasDuration) {
            val halfHourRegex = Regex("(?:به\\s*مدت\\s*)?نیم\\s*ساعت")
            val quarterRegex = Regex("(?:به\\s*مدت\\s*)?(?:یک|یه)\\s*ربع")
            val minutesOnlyRegex = Regex("(?:به\\s*مدت\\s*)?(\\d+|پانزده|بیست|سی|چهل|چهل و پنج|پنجاه)\\s*دقیقه")
            when {
                halfHourRegex.containsMatchIn(working) -> {
                    durationMinutes = 30; hasDuration = true
                    working = halfHourRegex.replace(working, " ")
                }
                quarterRegex.containsMatchIn(working) -> {
                    durationMinutes = 15; hasDuration = true
                    working = quarterRegex.replace(working, " ")
                }
                minutesOnlyRegex.containsMatchIn(working) -> {
                    val m = minutesOnlyRegex.find(working)!!
                    val mins = m.groupValues[1].toIntOrNull() ?: wordToNumber(m.groupValues[1]) ?: 30
                    if (mins in 10..600) {
                        durationMinutes = mins; hasDuration = true
                        working = working.removeRange(m.range)
                    }
                }
            }
        }

        // 4. Parse explicit time range like "از ساعت 14 تا 16" or "17:30 تا 19:00"
        var startMinute = 10 * 60
        var hasTime = false

        val rangeRegex = Regex(
            "(?:از\\s*)?(?:ساعت\\s*)?(\\d{1,2})(?::(\\d{2}))?\\s*تا\\s*(?:ساعت\\s*)?(\\d{1,2})(?::(\\d{2}))?(?:\\s*(صبح|ظهر|عصر|بعد\\s*از\\s*ظهر|غروب|شب))?"
        )
        rangeRegex.find(working)?.let { match ->
            var h1 = match.groupValues[1].toIntOrNull() ?: 10
            val m1 = match.groupValues[2].toIntOrNull() ?: 0
            var h2 = match.groupValues[3].toIntOrNull() ?: (h1 + 1)
            val m2 = match.groupValues[4].toIntOrNull() ?: 0
            val period = match.groupValues[5]
            if (period.isNotEmpty() && isPmPeriod(period)) {
                if (h1 in 1..11) h1 += 12
                if (h2 in 1..11) h2 += 12
            }
            val start = (h1 * 60 + m1).coerceIn(0, 1425)
            val end = (h2 * 60 + m2).coerceIn(0, 1440)
            if (end > start) {
                startMinute = start
                if (!hasDuration) {
                    durationMinutes = (end - start).coerceIn(15, 720)
                    hasDuration = true
                }
                hasTime = true
                working = working.removeRange(match.range)
            }
        }

        // 5. Parse single time expression
        if (!hasTime) {
            val colonTimeRegex = Regex("(?:ساعت\\s*)?(\\d{1,2}):(\\d{2})(?:\\s*(صبح|ظهر|عصر|بعد\\s*از\\s*ظهر|غروب|شب))?")
            colonTimeRegex.find(working)?.let { match ->
                var hour = match.groupValues[1].toIntOrNull() ?: 10
                val min = (match.groupValues[2].toIntOrNull() ?: 0).coerceIn(0, 59)
                val period = match.groupValues[3]
                if (isPmPeriod(period) && hour in 1..11) hour += 12
                if (period == "صبح" && hour == 12) hour = 0
                if (hour in 0..23) {
                    startMinute = hour * 60 + min
                    hasTime = true
                    working = working.removeRange(match.range)
                }
            }
        }

        if (!hasTime) {
            val hourWordRegex = Regex(
                "(?:ساعت\\s*)(\\d{1,2}|یک|یه|دو|سه|چهار|پنج|شش|شیش|هفت|هشت|نه|ده|یازده|دوازده)(?:\\s*و\\s*(نیم|ربع|(\\d{1,2}|پانزده|بیست|سی|چهل|چهل و پنج)))?(?:\\s*(صبح|ظهر|عصر|بعد\\s*از\\s*ظهر|غروب|شب))?"
            )
            hourWordRegex.find(working)?.let { match ->
                var hour = match.groupValues[1].toIntOrNull() ?: wordToNumber(match.groupValues[1]) ?: 10
                val extra = match.groupValues[2]
                val min = when {
                    extra == "نیم" -> 30
                    extra == "ربع" -> 15
                    match.groupValues[3].isNotEmpty() ->
                        match.groupValues[3].toIntOrNull() ?: wordToNumber(match.groupValues[3]) ?: 0
                    else -> 0
                }.coerceIn(0, 59)
                val period = match.groupValues[4]
                if (isPmPeriod(period) && hour in 1..11) hour += 12
                else if (period.isEmpty() && hour in 1..6 && (working.contains("عصر") || working.contains("شب") || working.contains("امشب"))) {
                    hour += 12
                }
                if (period == "صبح" && hour == 12) hour = 0
                if (hour in 0..23) {
                    startMinute = hour * 60 + min
                    hasTime = true
                    working = working.removeRange(match.range)
                }
            }
        }

        if (!hasTime) {
            val barePeriodHour = Regex("(\\d{1,2}|یک|دو|سه|چهار|پنج|شش|شیش|هفت|هشت|نه|ده|یازده|دوازده)\\s*(صبح|ظهر|عصر|بعد\\s*از\\s*ظهر|غروب|شب)")
            barePeriodHour.find(working)?.let { match ->
                var hour = match.groupValues[1].toIntOrNull() ?: wordToNumber(match.groupValues[1]) ?: 10
                val period = match.groupValues[2]
                if (isPmPeriod(period) && hour in 1..11) hour += 12
                if (period == "صبح" && hour == 12) hour = 0
                if (hour in 0..23) {
                    startMinute = hour * 60
                    hasTime = true
                    working = working.removeRange(match.range)
                }
            }
        }

        // 6. Parse date
        var epochDay = baseEpochDay
        var hasDate = false
        val baseJalali = JalaliCalendar.epochDayToJalali(baseEpochDay)

        // Check numeric Jalali date yyyy/mm/dd or mm/dd
        val numericDateRegex = Regex("(?:(\\d{4})/)?(\\d{1,2})/(\\d{1,2})")
        numericDateRegex.find(working)?.let { match ->
            val y = match.groupValues[1].toIntOrNull() ?: baseJalali.year
            val m = match.groupValues[2].toIntOrNull() ?: baseJalali.month
            val d = match.groupValues[3].toIntOrNull() ?: baseJalali.day
            if (m in 1..12 && d in 1..JalaliCalendar.monthLength(y, m)) {
                epochDay = JalaliCalendar.jalaliToEpochDay(y, m, d)
                hasDate = true
                working = working.removeRange(match.range)
            }
        }

        // Check named Jalali month date e.g. "5 دی"
        if (!hasDate) {
            val monthNamesPattern = monthNameToNumber.keys.joinToString("|")
            val namedDateRegex = Regex("(\\d{1,2})\\s+($monthNamesPattern)(?:\\s+(\\d{4}))?")
            namedDateRegex.find(working)?.let { match ->
                val d = match.groupValues[1].toIntOrNull() ?: baseJalali.day
                val m = monthNameToNumber[match.groupValues[2]] ?: baseJalali.month
                var y = match.groupValues[3].toIntOrNull() ?: baseJalali.year
                if (match.groupValues[3].isEmpty() && JalaliDate(y, m, d.coerceAtMost(JalaliCalendar.monthLength(y, m))) < baseJalali) {
                    y += 1
                }
                val validDay = d.coerceIn(1, JalaliCalendar.monthLength(y, m))
                epochDay = JalaliCalendar.jalaliToEpochDay(y, m, validDay)
                hasDate = true
                working = working.removeRange(match.range)
            }
        }

        // Check relative words
        if (!hasDate) {
            val inDaysRegex = Regex("(\\d+|یک|دو|سه|چهار|پنج|شش|هفت)\\s*روز\\s*(?:دیگه|دیگر|بعد)")
            when {
                working.contains(Regex("(پس\\s*فردا|پسفردا)")) -> {
                    epochDay = baseEpochDay + 2; hasDate = true
                    working = working.replace(Regex("(پس\\s*فردا|پسفردا)"), " ")
                }
                working.contains("فردا") -> {
                    epochDay = baseEpochDay + 1; hasDate = true
                    working = working.replace("فردا", " ")
                }
                working.contains("امشب") -> {
                    epochDay = baseEpochDay; hasDate = true
                    if (!hasTime) { startMinute = 20 * 60; hasTime = true }
                    working = working.replace("امشب", " ")
                }
                working.contains("امروز") -> {
                    epochDay = baseEpochDay; hasDate = true
                    working = working.replace("امروز", " ")
                }
                working.contains(Regex("هفته\\s*(?:بعد|آینده)")) -> {
                    epochDay = baseEpochDay + 7; hasDate = true
                    working = working.replace(Regex("هفته\\s*(?:بعد|آینده)"), " ")
                }
                inDaysRegex.containsMatchIn(working) -> {
                    val m = inDaysRegex.find(working)!!
                    val count = m.groupValues[1].toIntOrNull() ?: wordToNumber(m.groupValues[1]) ?: 1
                    epochDay = baseEpochDay + count
                    hasDate = true
                    working = working.removeRange(m.range)
                }
            }
        }

        // Check Persian weekdays
        if (!hasDate) {
            val todayDow = JalaliCalendar.persianDayOfWeek(baseEpochDay)
            for ((name, dow) in weekdayMap) {
                val regex = Regex("(?:روز\\s*)?$name(?:\\s*(آینده|بعد|بعدی))?")
                val match = regex.find(working)
                if (match != null) {
                    var delta = (dow - todayDow + 7) % 7
                    if (delta == 0 && match.groupValues[1].isNotEmpty()) delta = 7
                    epochDay = baseEpochDay + delta
                    hasDate = true
                    working = working.removeRange(match.range)
                    break
                }
            }
        }

        // Default time if omitted
        if (!hasTime) {
            if (working.contains("صبح")) startMinute = 9 * 60
            else if (working.contains("ظهر")) startMinute = 13 * 60
            else if (working.contains("عصر")) startMinute = 17 * 60
            else if (working.contains("شب")) startMinute = 20 * 60
            else if (epochDay == baseEpochDay) {
                val nextHour = ((JalaliCalendar.nowMinuteOfDay() + 59) / 60).coerceIn(8, 22)
                startMinute = nextHour * 60
            }
        }

        // 7. Parse location
        var location = ""
        var hasLocation = false
        val locationRegex = Regex(
            "(?:^|\\s)(?:در|توی|تو|مکان[:\\s]*)\\s+([^،,.!؛]+?)(?=\\s+(?:به\\s*مدت|ساعت|از\\s*ساعت|هر\\s*روز|هر\\s*هفته|هر\\s*ماه|با\\s+|$)|[،,.!؛]|$)"
        )
        locationRegex.find(working)?.let { match ->
            val candidate = match.groupValues[1].trim()
            if (candidate.isNotEmpty() && candidate !in listOf("این", "آن", "حاضر")) {
                location = candidate
                hasLocation = true
                working = working.removeRange(match.range)
            }
        }
        if (!hasLocation && working.contains("آنلاین")) {
            location = "آنلاین"
            hasLocation = true
        }

        // 8. Category detection from full normalized input
        val fullNorm = PersianFormat.normalizeDigits(original)
        val category = detectCategory(fullNorm, priority)

        // 9. Clean up leftover tokens to produce a neat title
        var title = working
            .replace(Regex("(?:^|\\s)(صبح|ظهر|عصر|بعد\\s*از\\s*ظهر|غروب|شب|امروز|به\\s*مدت|ساعت|روز|در|و)(?=\\s|$)"), " ")
            .replace(Regex("^[\\s،,.:؛-]+|[\\s،,.:؛-]+$"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (title.isBlank()) {
            title = when (category) {
                EventCategory.HEALTH -> "ورزش و باشگاه"
                EventCategory.STUDY -> "مطالعه و آموزش"
                EventCategory.MEETING -> "جلسه"
                EventCategory.WORK -> "کار و برنامه‌ریزی"
                EventCategory.URGENT -> "کار فوری"
                EventCategory.PERSONAL -> original.take(40).ifBlank { "رویداد جدید" }
            }
        }

        return ParsedEventDraft(
            title = title,
            epochDay = epochDay,
            startMinute = startMinute.coerceIn(0, 1425),
            durationMinutes = durationMinutes.coerceIn(15, 720),
            location = location,
            category = category,
            priority = priority,
            recurrence = recurrence,
            hasExplicitDate = hasDate,
            hasExplicitTime = hasTime,
            hasExplicitDuration = hasDuration,
            hasExplicitLocation = hasLocation
        )
    }

    private fun isPmPeriod(period: String): Boolean {
        return period.contains("عصر") ||
            period.contains("بعد از ظهر") ||
            period.contains("غروب") ||
            period.contains("شب") ||
            period.contains("ظهر")
    }

    private fun wordToNumber(word: String): Int? {
        val trimmed = word.trim()
        return numberWords.firstOrNull { it.first == trimmed }?.second
    }

    private fun detectCategory(text: String, priority: EventPriority): EventCategory = when {
        priority == EventPriority.URGENT -> EventCategory.URGENT
        text.contains(Regex("(باشگاه|ورزش|تمرین|دویدن|شنا|یوگا|فوتبال|دکتر|پزشک|داروخانه|دندانپزشک|آزمایش|سلامت)")) -> EventCategory.HEALTH
        text.contains(Regex("(مطالعه|کتاب|درس|کلاس|آموزش|دوره|زبان|کنفرانس|وبینار|امتحان|تمرین\\s*کد|تحقیق)")) -> EventCategory.STUDY
        text.contains(Regex("(جلسه|میتینگ|هم\\s*اندیشی|مصاحبه|هماهنگی|اسکرام|ارائه)")) -> EventCategory.MEETING
        text.contains(Regex("(پروژه|قرارداد|فروش|دفتر|شرکت|مشتری|گزارش|فاکتور|حسابداری|ایمیل|کاری|کار)")) -> EventCategory.WORK
        else -> EventCategory.PERSONAL
    }
}

package com.example.util

import java.util.Calendar

data class JalaliDate(
    val year: Int,
    val month: Int, // 1..12
    val day: Int    // 1..31
) : Comparable<JalaliDate> {
    override fun compareTo(other: JalaliDate): Int {
        if (year != other.year) return year - other.year
        if (month != other.month) return month - other.month
        return day - other.day
    }

    fun toEpochDay(): Long = JalaliCalendar.jalaliToEpochDay(year, month, day)

    fun dayOfWeekPersian(): Int = JalaliCalendar.persianDayOfWeek(toEpochDay())

    fun weekdayName(): String = JalaliCalendar.WEEKDAY_NAMES[dayOfWeekPersian()]

    fun weekdayShort(): String = JalaliCalendar.WEEKDAY_SHORT[dayOfWeekPersian()]

    fun monthName(): String = JalaliCalendar.MONTH_NAMES[month - 1]

    fun formatShort(): String = "${PersianFormat.digits(day)} ${monthName()}"

    fun formatHeader(): String = "${weekdayName()}، ${formatShort()}"

    fun formatFull(): String = "${weekdayName()}، ${PersianFormat.digits(day)} ${monthName()} ${PersianFormat.digits(year)}"

    fun formatNumeric(): String =
        "${PersianFormat.digits(year)}/${PersianFormat.digits(month.toString().padStart(2, '0'))}/${PersianFormat.digits(day.toString().padStart(2, '0'))}"

    fun plusDays(days: Long): JalaliDate = JalaliCalendar.epochDayToJalali(toEpochDay() + days)

    fun plusMonths(months: Int): JalaliDate {
        val totalMonths = (year * 12) + (month - 1) + months
        val newYear = totalMonths / 12
        val newMonth = (totalMonths % 12) + 1
        val maxDay = JalaliCalendar.monthLength(newYear, newMonth)
        return JalaliDate(newYear, newMonth, day.coerceAtMost(maxDay))
    }
}

object JalaliCalendar {
    val MONTH_NAMES = listOf(
        "فروردین", "اردیبهشت", "خرداد",
        "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر",
        "دی", "بهمن", "اسفند"
    )

    // Index 0 = Saturday (شنبه) ... Index 6 = Friday (جمعه)
    val WEEKDAY_NAMES = listOf(
        "شنبه", "یک‌شنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنج‌شنبه", "جمعه"
    )

    val WEEKDAY_SHORT = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")

    fun todayEpochDay(): Long {
        val cal = Calendar.getInstance()
        return gregorianToEpochDay(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun today(): JalaliDate = epochDayToJalali(todayEpochDay())

    fun nowMinuteOfDay(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    fun epochDayAndMinuteToMillis(epochDay: Long, minuteOfDay: Int): Long {
        val (gy, gm, gd) = epochDayToGregorian(epochDay)
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, gy)
            set(Calendar.MONTH, gm - 1)
            set(Calendar.DAY_OF_MONTH, gd)
            set(Calendar.HOUR_OF_DAY, (minuteOfDay / 60).coerceIn(0, 23))
            set(Calendar.MINUTE, (minuteOfDay % 60).coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    /** 0 = Saturday (شنبه), 1 = Sunday ... 6 = Friday (جمعه) */
    fun persianDayOfWeek(epochDay: Long): Int {
        // 1970-01-01 (epochDay=0) was Thursday -> index 5 (پنج‌شنبه)
        val mod = ((epochDay + 5L) % 7L + 7L) % 7L
        return mod.toInt()
    }

    fun startOfPersianWeek(epochDay: Long): Long = epochDay - persianDayOfWeek(epochDay)

    fun isLeapJalaliYear(jy: Int): Boolean {
        val breaks = intArrayOf(
            -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181,
            1210, 1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178
        )
        var jp = breaks[0]
        var jump = 0
        for (i in 1 until breaks.size) {
            val jm = breaks[i]
            jump = jm - jp
            if (jy < jm) break
            jp = jm
        }
        var n = jy - jp
        if (jump - n < 6) n = n - jump + ((jump + 4) / 33) * 33
        var leap = (((n + 1) % 33) - 1) % 4
        if (leap == -1) leap = 4
        return leap == 0
    }

    fun monthLength(jy: Int, jm: Int): Int = when {
        jm in 1..6 -> 31
        jm in 7..11 -> 30
        jm == 12 -> if (isLeapJalaliYear(jy)) 30 else 29
        else -> 30
    }

    /** Accurate Gregorian -> Unix Epoch Day (Howard Hinnant algorithm) */
    fun gregorianToEpochDay(gy: Int, gm: Int, gd: Int): Long {
        val y = gy.toLong() - if (gm <= 2) 1L else 0L
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = y - era * 400
        val m = gm.toLong()
        val doy = (153 * (m + if (m > 2) -3 else 9) + 2) / 5 + gd - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097 + doe - 719468
    }

    /** Accurate Unix Epoch Day -> Gregorian Triple(year, month, day) */
    fun epochDayToGregorian(epochDay: Long): Triple<Int, Int, Int> {
        val z = epochDay + 719468
        val era = (if (z >= 0) z else z - 146096) / 146097
        val doe = z - era * 146097
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val y = yoe + era * 400
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = doy - (153 * mp + 2) / 5 + 1
        val m = mp + if (mp < 10) 3 else -9
        val year = y + if (m <= 2) 1 else 0
        return Triple(year.toInt(), m.toInt(), d.toInt())
    }

    fun jalaliToGregorian(jy: Int, jm: Int, jd: Int): Triple<Int, Int, Int> {
        val gyStart = jy + 621
        val marchDay = jalCalMarchDay(jy)
        val marchEpoch = gregorianToEpochDay(gyStart, 3, marchDay)
        val dayOfYear = if (jm <= 6) {
            (jm - 1) * 31 + (jd - 1)
        } else {
            186 + (jm - 7) * 30 + (jd - 1)
        }
        return epochDayToGregorian(marchEpoch + dayOfYear)
    }

    fun jalaliToEpochDay(jy: Int, jm: Int, jd: Int): Long {
        val (gy, gm, gd) = jalaliToGregorian(jy, jm, jd)
        return gregorianToEpochDay(gy, gm, gd)
    }

    fun epochDayToJalali(epochDay: Long): JalaliDate {
        val (gy, gm, gd) = epochDayToGregorian(epochDay)
        var jy = gy - 621
        var marchDay = jalCalMarchDay(jy)
        var farvardin1 = gregorianToEpochDay(gy, 3, marchDay)
        var diff = (epochDay - farvardin1).toInt()
        if (diff < 0) {
            jy -= 1
            marchDay = jalCalMarchDay(jy)
            farvardin1 = gregorianToEpochDay(gy - 1, 3, marchDay)
            diff = (epochDay - farvardin1).toInt()
        }
        return if (diff < 186) {
            JalaliDate(jy, 1 + diff / 31, 1 + diff % 31)
        } else {
            val d = diff - 186
            JalaliDate(jy, 7 + d / 30, 1 + d % 30)
        }
    }

    private fun jalCalMarchDay(jy: Int): Int {
        val breaks = intArrayOf(
            -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181,
            1210, 1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178
        )
        val gy = jy + 621
        var leapJ = -14
        var jp = breaks[0]
        var jump = 0
        for (i in 1 until breaks.size) {
            val jm = breaks[i]
            jump = jm - jp
            if (jy < jm) break
            leapJ = leapJ + (jump / 33) * 8 + (jump % 33) / 4
            jp = jm
        }
        var n = jy - jp
        leapJ = leapJ + (n / 33) * 8 + ((n % 33) + 3) / 4
        if (jump % 33 == 4 && jump - n == 4) leapJ += 1
        val leapG = gy / 4 - ((gy / 100 + 1) * 3) / 4 - 150
        return 20 + leapJ - leapG
    }
}

object PersianFormat {
    private val PERSIAN_DIGITS = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    fun digits(value: Int): String = digits(value.toString())

    fun digits(value: String): String = buildString(value.length) {
        for (ch in value) {
            when (ch) {
                in '0'..'9' -> append(PERSIAN_DIGITS[ch - '0'])
                in '٠'..'٩' -> append(PERSIAN_DIGITS[ch - '٠'])
                else -> append(ch)
            }
        }
    }

    fun normalizeDigits(input: String): String = buildString(input.length) {
        for (ch in input) {
            when (ch) {
                in '۰'..'۹' -> append(('0'.code + (ch - '۰')).toChar())
                in '٠'..'٩' -> append(('0'.code + (ch - '٠')).toChar())
                'ي' -> append('ی')
                'ك' -> append('ک')
                '\u200C' -> append(' ')
                else -> append(ch)
            }
        }
    }

    fun time(minuteOfDay: Int): String {
        val clamped = ((minuteOfDay % 1440) + 1440) % 1440
        val h = (clamped / 60).toString().padStart(2, '0')
        val m = (clamped % 60).toString().padStart(2, '0')
        return digits("$h:$m")
    }

    fun timeRange(startMinute: Int, durationMinutes: Int): String {
        return "${time(startMinute)} تا ${time(startMinute + durationMinutes)}"
    }

    fun duration(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0 -> "${digits(m)} دقیقه"
            m == 0 -> "${digits(h)} ساعت"
            m == 30 && h == 1 -> "۱ ساعت و نیم"
            m == 30 -> "${digits(h)} ساعت و نیم"
            else -> "${digits(h)} ساعت و ${digits(m)} دقیقه"
        }
    }
}

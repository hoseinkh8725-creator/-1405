package com.example.util

import com.example.data.model.CalendarEvent
import com.example.data.model.RecurrenceType

/** An occurrence of a CalendarEvent on a specific epochDay (handles recurring events). */
data class EventInstance(
    val event: CalendarEvent,
    val epochDay: Long
) {
    val startMinute: Int get() = event.startMinute
    val endMinute: Int get() = (event.startMinute + event.durationMinutes).coerceAtMost(1440)
    val durationMinutes: Int get() = event.durationMinutes
}

data class FreeSlot(
    val epochDay: Long,
    val startMinute: Int,
    val endMinute: Int
) {
    val durationMinutes: Int get() = endMinute - startMinute
}

data class ConflictResult(
    val conflictingEvents: List<EventInstance>,
    val suggestedSlots: List<FreeSlot>
) {
    val hasConflict: Boolean get() = conflictingEvents.isNotEmpty()
}

object ScheduleAnalyzer {

    /** Expands base events (including recurring ones) onto a specific [epochDay]. */
    fun eventsOnDay(events: List<CalendarEvent>, epochDay: Long): List<EventInstance> {
        val targetJalali = JalaliCalendar.epochDayToJalali(epochDay)
        return events.mapNotNull { event ->
            if (matchesDay(event, epochDay, targetJalali)) {
                EventInstance(event, epochDay)
            } else null
        }.sortedBy { it.startMinute }
    }

    /** Expands base events across an inclusive range [startDay..endDay]. */
    fun eventsInRange(
        events: List<CalendarEvent>,
        startDay: Long,
        endDay: Long
    ): List<EventInstance> {
        val list = mutableListOf<EventInstance>()
        for (day in startDay..endDay) {
            list.addAll(eventsOnDay(events, day))
        }
        return list
    }

    private fun matchesDay(
        event: CalendarEvent,
        targetDay: Long,
        targetJalali: JalaliDate
    ): Boolean {
        if (targetDay < event.epochDay) return false
        if (event.epochDay == targetDay) return true
        return when (event.recurrence) {
            RecurrenceType.NONE -> false
            RecurrenceType.DAILY -> true
            RecurrenceType.WEEKLY -> (targetDay - event.epochDay) % 7L == 0L
            RecurrenceType.MONTHLY -> {
                val origin = JalaliCalendar.epochDayToJalali(event.epochDay)
                val targetMax = JalaliCalendar.monthLength(targetJalali.year, targetJalali.month)
                val desiredDay = origin.day.coerceAtMost(targetMax)
                targetJalali.day == desiredDay
            }
        }
    }

    /** Checks overlap between proposed interval and existing events on the same day. */
    fun detectConflicts(
        events: List<CalendarEvent>,
        epochDay: Long,
        startMinute: Int,
        durationMinutes: Int,
        excludeEventId: Long = -1L,
        workStartMinute: Int = 8 * 60,
        workEndMinute: Int = 22 * 60
    ): ConflictResult {
        val proposedEnd = (startMinute + durationMinutes).coerceAtMost(1440)
        val sameDay = eventsOnDay(events, epochDay).filter { it.event.id != excludeEventId }
        val conflicts = sameDay.filter { instance ->
            startMinute < instance.endMinute && proposedEnd > instance.startMinute
        }
        if (conflicts.isEmpty()) {
            return ConflictResult(emptyList(), emptyList())
        }

        // Find free slots on this day (preferring closest to requested time)
        val allFree = findFreeSlotsForDay(
            events = events.filter { it.id != excludeEventId },
            epochDay = epochDay,
            minDurationMinutes = durationMinutes,
            workStartMinute = workStartMinute,
            workEndMinute = workEndMinute
        )

        // Generate tight candidate slots of exact duration closest to startMinute
        val candidates = mutableListOf<FreeSlot>()
        for (slot in allFree) {
            if (slot.endMinute - slot.startMinute >= durationMinutes) {
                // Offer slot right at the start if it ends after conflict, or right before conflict
                val beforeEnd = slot.endMinute
                val rightBefore = beforeEnd - durationMinutes
                if (slot.endMinute <= startMinute + 15 && rightBefore >= slot.startMinute) {
                    candidates.add(FreeSlot(epochDay, rightBefore, rightBefore + durationMinutes))
                } else {
                    candidates.add(FreeSlot(epochDay, slot.startMinute, slot.startMinute + durationMinutes))
                }
            }
        }
        val best = candidates
            .distinctBy { it.startMinute }
            .sortedBy { kotlin.math.abs(it.startMinute - startMinute) }
            .take(2)

        return ConflictResult(conflicts, best)
    }

    /** Finds all free intervals >= minDurationMinutes inside [workStartMinute..workEndMinute] on a day. */
    fun findFreeSlotsForDay(
        events: List<CalendarEvent>,
        epochDay: Long,
        minDurationMinutes: Int,
        workStartMinute: Int = 8 * 60,
        workEndMinute: Int = 22 * 60
    ): List<FreeSlot> {
        val dayEvents = eventsOnDay(events, epochDay)
        val intervals = dayEvents
            .map {
                it.startMinute.coerceIn(workStartMinute, workEndMinute) to
                    it.endMinute.coerceIn(workStartMinute, workEndMinute)
            }
            .filter { it.second > it.first }
            .sortedBy { it.first }

        // Merge overlapping busy intervals
        val merged = mutableListOf<Pair<Int, Int>>()
        for (interval in intervals) {
            if (merged.isEmpty() || interval.first > merged.last().second) {
                merged.add(interval)
            } else {
                val last = merged.removeAt(merged.lastIndex)
                merged.add(last.first to maxOf(last.second, interval.second))
            }
        }

        val freeSlots = mutableListOf<FreeSlot>()
        var cursor = workStartMinute
        for ((busyStart, busyEnd) in merged) {
            if (busyStart - cursor >= minDurationMinutes) {
                freeSlots.add(FreeSlot(epochDay, cursor, busyStart))
            }
            cursor = maxOf(cursor, busyEnd)
        }
        if (workEndMinute - cursor >= minDurationMinutes) {
            freeSlots.add(FreeSlot(epochDay, cursor, workEndMinute))
        }
        return freeSlots
    }

    /** Finds gaps (> minGapMinutes) strictly between consecutive events on a timeline day. */
    fun gapsBetweenEvents(
        instances: List<EventInstance>,
        minGapMinutes: Int = 30
    ): List<Pair<Int, Int>> {
        if (instances.size < 2) return emptyList()
        val sorted = instances.sortedBy { it.startMinute }
        val gaps = mutableListOf<Pair<Int, Int>>()
        var maxEndSoFar = sorted.first().endMinute
        for (i in 1 until sorted.size) {
            val next = sorted[i]
            if (next.startMinute - maxEndSoFar > minGapMinutes) {
                gaps.add(maxEndSoFar to next.startMinute)
            }
            maxEndSoFar = maxOf(maxEndSoFar, next.endMinute)
        }
        return gaps
    }

    fun findFreeSlotsInRange(
        events: List<CalendarEvent>,
        startDay: Long,
        endDay: Long,
        minDurationMinutes: Int,
        workStartMinute: Int = 8 * 60,
        workEndMinute: Int = 22 * 60
    ): List<FreeSlot> {
        val result = mutableListOf<FreeSlot>()
        for (day in startDay..endDay) {
            result.addAll(
                findFreeSlotsForDay(events, day, minDurationMinutes, workStartMinute, workEndMinute)
            )
        }
        return result
    }
}

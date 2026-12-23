package com.example.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.SmartCalendarApp
import com.example.data.local.AppSettings
import com.example.data.model.CalendarEvent
import com.example.data.model.RecurrenceType
import com.example.util.JalaliCalendar
import com.example.util.PersianFormat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

object ReminderScheduler {
    const val CHANNEL_ID = "smart_calendar_reminders"
    const val EXTRA_EVENT_ID = "extra_event_id"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_TEXT = "extra_text"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.reminder_channel_description)
                enableVibration(true)
            }
            val nm = context.getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    fun scheduleAll(context: Context, events: List<CalendarEvent>, settings: AppSettings) {
        ensureChannel(context)
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val now = System.currentTimeMillis()
        val offsetMillis = settings.globalReminderOffsetMinutes * 60_000L

        for (event in events) {
            cancel(context, event.id)
            if (!settings.globalReminderEnabled || !event.reminderEnabled) continue

            val triggerAt = nextTriggerMillis(event, offsetMillis, now) ?: continue
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                putExtra(EXTRA_EVENT_ID, event.id)
                putExtra(EXTRA_TITLE, event.title)
                val timeStr = PersianFormat.time(event.startMinute)
                val loc = if (event.location.isNotBlank()) " • ${event.location}" else ""
                putExtra(EXTRA_TEXT, "ساعت $timeStr$loc")
            }
            val pi = PendingIntent.getBroadcast(
                context,
                event.id.toInt(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                } else {
                    alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
            } catch (_: SecurityException) {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        }
    }

    fun cancel(context: Context, eventId: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, ReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            eventId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pi)
    }

    private fun nextTriggerMillis(event: CalendarEvent, offsetMillis: Long, now: Long): Long? {
        val today = JalaliCalendar.todayEpochDay()
        val candidateDay = when {
            event.epochDay >= today -> event.epochDay
            event.recurrence == RecurrenceType.DAILY -> today
            event.recurrence == RecurrenceType.WEEKLY -> {
                val diff = today - event.epochDay
                val rem = diff % 7L
                if (rem == 0L) today else today + (7L - rem)
            }
            event.recurrence == RecurrenceType.MONTHLY -> {
                val origin = JalaliCalendar.epochDayToJalali(event.epochDay)
                var j = JalaliCalendar.epochDayToJalali(today)
                val maxThis = JalaliCalendar.monthLength(j.year, j.month)
                val candThis = j.copy(day = origin.day.coerceAtMost(maxThis)).toEpochDay()
                if (candThis >= today) candThis else {
                    j = j.plusMonths(1)
                    j.copy(day = origin.day.coerceAtMost(JalaliCalendar.monthLength(j.year, j.month))).toEpochDay()
                }
            }
            else -> return null
        }

        val eventMillis = JalaliCalendar.epochDayAndMinuteToMillis(candidateDay, event.startMinute)
        var trigger = eventMillis - offsetMillis
        if (trigger <= now && event.recurrence != RecurrenceType.NONE) {
            val nextDay = when (event.recurrence) {
                RecurrenceType.DAILY -> candidateDay + 1
                RecurrenceType.WEEKLY -> candidateDay + 7
                RecurrenceType.MONTHLY -> {
                    val nextM = JalaliCalendar.epochDayToJalali(candidateDay).plusMonths(1)
                    nextM.toEpochDay()
                }
                else -> return null
            }
            trigger = JalaliCalendar.epochDayAndMinuteToMillis(nextDay, event.startMinute) - offsetMillis
        }
        return if (trigger > now) trigger else null
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ReminderScheduler.ensureChannel(context)
        val hasPerm = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) return

        val eventId = intent.getLongExtra(ReminderScheduler.EXTRA_EVENT_ID, 0L)
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE) ?: "یادآوری رویداد"
        val text = intent.getStringExtra(ReminderScheduler.EXTRA_TEXT) ?: ""

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            eventId.toInt(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPi)
            .build()

        NotificationManagerCompat.from(context).notify(eventId.toInt(), notification)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? SmartCalendarApp ?: return@launch
                val events = app.repository.getAllEventsSnapshot()
                val settings = app.repository.settings.first()
                ReminderScheduler.scheduleAll(context, events, settings)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

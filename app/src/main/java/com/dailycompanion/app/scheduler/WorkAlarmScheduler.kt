package com.dailycompanion.app.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.dailycompanion.app.data.local.ReminderEntity
import com.dailycompanion.app.data.prefs.SettingsState
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object WorkAlarmScheduler {

    const val ACTION_WORK_START = "com.dailycompanion.app.ACTION_WORK_START"
    const val ACTION_WORK_END = "com.dailycompanion.app.ACTION_WORK_END"
    const val ACTION_REMINDER = "com.dailycompanion.app.ACTION_REMINDER"

    private const val REQ_WORK_START = 1001
    private const val REQ_WORK_END = 1002
    private const val REQ_REMINDER_BASE = 20_000

    fun canScheduleExact(context: Context): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun syncWorkAlarms(context: Context, settings: SettingsState) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        val startPi = buildWorkPendingIntent(context, ACTION_WORK_START, REQ_WORK_START)
        val endPi = buildWorkPendingIntent(context, ACTION_WORK_END, REQ_WORK_END)

        am.cancel(startPi)
        am.cancel(endPi)

        if (!settings.workPushEnabled) return

        val startMillis = nextDailyTriggerMillis(settings.workStartTime)
        val endMillis = nextDailyTriggerMillis(settings.workEndTime)

        scheduleCompatibleAlarm(am, startMillis, startPi)
        scheduleCompatibleAlarm(am, endMillis, endPi)
    }

    fun scheduleSingleWorkAlarm(context: Context, action: String, timeStr: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val reqCode = if (action == ACTION_WORK_START) REQ_WORK_START else REQ_WORK_END
        val pi = buildWorkPendingIntent(context, action, reqCode)
        val nextMillis = nextDailyTriggerMillis(timeStr, forceTomorrowIfNow = true)
        scheduleCompatibleAlarm(am, nextMillis, pi)
    }

    fun scheduleReminder(context: Context, reminder: ReminderEntity) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildReminderPendingIntent(context, reminder.id)
        am.cancel(pi)

        if (!reminder.isEnabled || reminder.isCompleted) return

        val triggerMillis = computeNextReminderMillis(reminder) ?: return
        scheduleCompatibleAlarm(am, triggerMillis, pi)
    }

    fun cancelReminder(context: Context, reminderId: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(buildReminderPendingIntent(context, reminderId))
    }

    private fun scheduleCompatibleAlarm(
        am: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (am.canScheduleExactAlarms()) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                } else {
                    // Graceful fallback when exact alarm permission is not granted yet
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                }
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    private fun buildWorkPendingIntent(context: Context, action: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildReminderPendingIntent(context: Context, reminderId: Long): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_REMINDER
            putExtra("reminder_id", reminderId)
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_REMINDER_BASE + (reminderId % 100_000).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun nextDailyTriggerMillis(timeStr: String, forceTomorrowIfNow: Boolean = false): Long {
        val parts = timeStr.split(':')
        val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
        val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0

        val now = LocalDateTime.now()
        var candidate = LocalDateTime.of(LocalDate.now(), LocalTime.of(hour, minute))
        val threshold = if (forceTomorrowIfNow) now.plusSeconds(30) else now
        if (!candidate.isAfter(threshold)) {
            candidate = candidate.plusDays(1)
        }
        return candidate.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    private fun computeNextReminderMillis(reminder: ReminderEntity): Long? {
        val timeParts = reminder.time.split(':')
        val hour = timeParts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
        val minute = timeParts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        val targetTime = LocalTime.of(hour, minute)
        val now = LocalDateTime.now()

        return when (reminder.repeatMode) {
            "DAILY" -> {
                var dt = LocalDateTime.of(LocalDate.now(), targetTime)
                if (!dt.isAfter(now)) dt = dt.plusDays(1)
                dt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }

            "WEEKDAYS" -> {
                var dt = LocalDateTime.of(LocalDate.now(), targetTime)
                if (!dt.isAfter(now)) dt = dt.plusDays(1)
                while (dt.dayOfWeek == DayOfWeek.SATURDAY || dt.dayOfWeek == DayOfWeek.SUNDAY) {
                    dt = dt.plusDays(1)
                }
                dt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }

            else -> {
                val date = runCatching { LocalDate.parse(reminder.date) }.getOrNull() ?: return null
                val dt = LocalDateTime.of(date, targetTime)
                if (!dt.isAfter(now)) null
                else dt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }
        }
    }
}

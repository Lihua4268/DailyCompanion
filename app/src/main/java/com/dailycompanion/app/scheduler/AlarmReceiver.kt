package com.dailycompanion.app.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import com.dailycompanion.app.data.local.AppDatabase
import com.dailycompanion.app.data.prefs.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val settings = AppSettings(context)
        val settingsState = settings.state.value

        when (action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                WorkAlarmScheduler.syncWorkAlarms(context, settingsState)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val active = AppDatabase.getInstance(context).dao().getActiveReminders()
                        active.forEach { WorkAlarmScheduler.scheduleReminder(context, it) }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            WorkAlarmScheduler.ACTION_WORK_START -> {
                if (settingsState.workPushEnabled) {
                    WorkAlarmScheduler.scheduleSingleWorkAlarm(
                        context,
                        WorkAlarmScheduler.ACTION_WORK_START,
                        settingsState.workStartTime
                    )
                    enqueueDailyPushWork(context, "WORK_START")
                }
            }

            WorkAlarmScheduler.ACTION_WORK_END -> {
                if (settingsState.workPushEnabled) {
                    WorkAlarmScheduler.scheduleSingleWorkAlarm(
                        context,
                        WorkAlarmScheduler.ACTION_WORK_END,
                        settingsState.workEndTime
                    )
                    enqueueDailyPushWork(context, "WORK_END")
                }
            }

            NotificationHelper.ACTION_BLESSING_RETRY -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val dao = AppDatabase.getInstance(context).dao()
                        val latest = dao.getRecentBlessings(1).firstOrNull()
                        if (latest != null) {
                            dao.updateBlessingFeedback(latest.id, "retry")
                            enqueueDailyPushWork(context, latest.triggerType)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            NotificationHelper.ACTION_REMINDER_SNOOZE -> {
                val reminderId = intent.getLongExtra("reminder_id", -1L)
                if (reminderId <= 0L) return
                val input = Data.Builder().putLong("reminder_id", reminderId).build()
                val request = OneTimeWorkRequestBuilder<ReminderSnoozeWorker>()
                    .setInputData(input)
                    .setInitialDelay(10, TimeUnit.MINUTES)
                    .build()
                WorkManager.getInstance(context).enqueue(request)
            }

            WorkAlarmScheduler.ACTION_REMINDER -> {
                val reminderId = intent.getLongExtra("reminder_id", -1L)
                if (reminderId <= 0L) return
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val dao = AppDatabase.getInstance(context).dao()
                        val reminder = dao.getReminderById(reminderId)
                        if (reminder != null && reminder.isEnabled && !reminder.isCompleted) {
                            NotificationHelper.showReminderNotification(
                                context = context,
                                reminderId = reminder.id,
                                title = reminder.title,
                                note = reminder.note
                            )
                            if (reminder.repeatMode == "ONCE") {
                                dao.updateReminder(reminder.copy(isCompleted = true))
                            } else {
                                WorkAlarmScheduler.scheduleReminder(context, reminder)
                            }
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    private fun enqueueDailyPushWork(context: Context, triggerType: String) {
        val input = Data.Builder()
            .putString("trigger_type", triggerType)
            .build()

        val request = OneTimeWorkRequestBuilder<DailyPushWorker>()
            .setInputData(input)
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()

        WorkManager.getInstance(context).enqueue(request)
    }
}

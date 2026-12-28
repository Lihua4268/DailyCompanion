package com.dailycompanion.app.scheduler

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.dailycompanion.app.data.local.AppDatabase

/** 提醒通知「稍后 10 分钟」：延迟后再次弹同一条提醒。 */
class ReminderSnoozeWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val reminderId = inputData.getLong("reminder_id", -1L)
        if (reminderId <= 0L) return Result.success()
        val dao = AppDatabase.getInstance(applicationContext).dao()
        val reminder = dao.getReminderById(reminderId)
        if (reminder != null && reminder.isEnabled) {
            NotificationHelper.showReminderNotification(
                context = applicationContext,
                reminderId = reminder.id,
                title = reminder.title,
                note = reminder.note
            )
        }
        return Result.success()
    }
}

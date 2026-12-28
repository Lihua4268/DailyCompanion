package com.dailycompanion.app.scheduler

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.dailycompanion.app.MainActivity

object NotificationHelper {

    const val CHANNEL_BLESSING = "channel_daily_blessing"
    const val CHANNEL_REMINDER = "channel_reminder"
    const val ACTION_BLESSING_RETRY = "com.dailycompanion.app.ACTION_BLESSING_RETRY"
    const val ACTION_REMINDER_SNOOZE = "com.dailycompanion.app.ACTION_REMINDER_SNOOZE"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val blessingChannel = NotificationChannel(
                CHANNEL_BLESSING,
                "每日上下班关怀与AI祝福",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "在设定的开始工作与结束工作时间推送天气、健康与AI祝福"
                enableVibration(true)
            }

            val reminderChannel = NotificationChannel(
                CHANNEL_REMINDER,
                "日程与待办提醒",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "日历待办与重要事项定时提醒"
                enableVibration(true)
            }

            nm.createNotificationChannel(blessingChannel)
            nm.createNotificationChannel(reminderChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showBlessingNotification(
        context: Context,
        title: String,
        content: String,
        notificationId: Int = (System.currentTimeMillis() % 100_000).toInt()
    ) {
        if (!hasNotificationPermission(context)) return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val retryIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_BLESSING_RETRY
        }
        val retryPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 70_000,
            retryIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_BLESSING)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(android.R.drawable.ic_menu_rotate, "🔁 换一条", retryPendingIntent)
            .addAction(android.R.drawable.ic_menu_edit, "✍️ 记一笔", pendingIntent)
            .build()

        runCatching {
            @Suppress("MissingPermission")
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    fun showReminderNotification(
        context: Context,
        reminderId: Long,
        title: String,
        note: String
    ) {
        if (!hasNotificationPermission(context)) return

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            (reminderId + 50_000).toInt(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bodyText = note.ifBlank { "现在是预设的提醒时间，别忘了处理哦！" }
        val snoozeIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_REMINDER_SNOOZE
            putExtra("reminder_id", reminderId)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            (reminderId + 65_000).toInt(),
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDER)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("⏰ 提醒：$title")
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(android.R.drawable.ic_lock_idle_alarm, "😴 稍后 10 分钟", snoozePendingIntent)
            .build()

        runCatching {
            @Suppress("MissingPermission")
            NotificationManagerCompat.from(context).notify((reminderId + 50_000).toInt(), notification)
        }
    }

    fun showWeeklyReportNotification(
        context: Context,
        weekStart: String,
        content: String
    ) {
        if (!hasNotificationPermission(context)) return
        val notificationId = 40_000 + (kotlin.math.abs(weekStart.hashCode()) % 9_000)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_BLESSING)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("📈 本周状态洞察已生成")
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        runCatching {
            @Suppress("MissingPermission")
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}

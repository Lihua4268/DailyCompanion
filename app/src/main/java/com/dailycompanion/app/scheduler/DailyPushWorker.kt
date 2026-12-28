package com.dailycompanion.app.scheduler

import android.app.Notification
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.dailycompanion.app.data.health.HealthConnectManager
import com.dailycompanion.app.data.local.AppDatabase
import com.dailycompanion.app.data.local.BlessingHistoryEntity
import com.dailycompanion.app.data.local.DailyHealthEntity
import com.dailycompanion.app.data.prefs.AppSettings
import com.dailycompanion.app.data.remote.AiActionCodec
import com.dailycompanion.app.data.remote.AiBlessingService
import com.dailycompanion.app.data.remote.BlessingContext
import com.dailycompanion.app.data.remote.BlessingResult
import com.dailycompanion.app.data.remote.FeedbackMemory
import com.dailycompanion.app.data.remote.PreferenceProfileBuilder
import com.dailycompanion.app.data.remote.WeatherService
import com.dailycompanion.app.domain.QuietHours
import com.dailycompanion.app.domain.SafetyGuard
import com.dailycompanion.app.domain.TeachingCalendar
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class DailyPushWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun getForegroundInfo(): ForegroundInfo {
        NotificationHelper.createChannels(applicationContext)
        val notification: Notification = NotificationCompat.Builder(
            applicationContext,
            NotificationHelper.CHANNEL_BLESSING
        )
            .setSmallIcon(android.R.drawable.ic_popup_sync)
            .setContentTitle("正在生成今日关怀祝福…")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        return ForegroundInfo(9901, notification)
    }

    override suspend fun doWork(): Result {
        val triggerType = inputData.getString("trigger_type") ?: "WORK_START"
        executePushFlow(
            context = applicationContext,
            triggerType = triggerType,
            sendSystemNotification = true,
            strictAiTest = false
        )
        return Result.success()
    }

    companion object {
        suspend fun executePushFlow(
            context: Context,
            triggerType: String,
            sendSystemNotification: Boolean,
            strictAiTest: Boolean = false
        ): Pair<BlessingHistoryEntity, String?> {
            val settingsRepo = AppSettings(context)
            var currentSettings = settingsRepo.state.value
            val dao = AppDatabase.getInstance(context).dao()

            // 1. Auto-refresh weather (fallback to cached weather if offline)
            val weatherResult = WeatherService.fetchCurrentWeather(context, currentSettings)
            weatherResult.onSuccess { info ->
                if (info.fromDeviceLocation) {
                    settingsRepo.updateLocation(info.cityName, info.latitude, info.longitude, true)
                }
                settingsRepo.updateCachedWeather(
                    temp = info.temperature,
                    desc = info.description,
                    detail = info.detail,
                    cityName = info.cityName
                )
                currentSettings = settingsRepo.state.value
            }

            val weatherSummary = if (currentSettings.cachedTemp != "--") {
                "${currentSettings.cachedWeatherDesc} ${currentSettings.cachedTemp} (${currentSettings.cachedWeatherDetail})"
            } else {
                currentSettings.cachedWeatherDesc
            }

            // 2. Read phone health data (or graceful manual fallback)
            val healthSnapshot = HealthConnectManager.readTodaySnapshot(
                context = context,
                manualSteps = currentSettings.manualSteps,
                manualSleepHours = currentSettings.manualSleepHours,
                manualDate = currentSettings.manualStepsDate,
                healthSourceKey = currentSettings.healthSource
            )

            // 2.5 将今日健康快照落库，供周报聚合（有数据才记录）
            if (healthSnapshot.steps > 0 || healthSnapshot.sleepHours > 0f ||
                healthSnapshot.exerciseMinutes > 0 || healthSnapshot.avgHeartRate > 0
            ) {
                dao.upsertDailyHealth(
                    DailyHealthEntity(
                        date = LocalDate.now().toString(),
                        steps = healthSnapshot.steps,
                        sleepHours = healthSnapshot.sleepHours,
                        exerciseMinutes = healthSnapshot.exerciseMinutes,
                        avgHeartRate = healthSnapshot.avgHeartRate,
                        sourceLabel = healthSnapshot.sourceLabel,
                        deepSleepHours = healthSnapshot.deepSleepHours,
                        lightSleepHours = healthSnapshot.lightSleepHours,
                        remSleepHours = healthSnapshot.remSleepHours,
                        awakeHours = healthSnapshot.awakeHours
                    )
                )
            }

            // 3. Gather today's courses, manual logs, reminders & countdowns
            val today = LocalDate.now()
            val todayStr = today.toString()
            val currentWeek = TeachingCalendar.currentWeek(
                currentSettings.semesterStartDate,
                currentSettings.totalWeeks,
                today
            )
            val todayCourses = dao.getCoursesForDay(today.dayOfWeek.value)
                .filter { TeachingCalendar.isActiveInWeek(it, currentWeek) }
            val todayLogs = dao.getLogsForDate(todayStr)
            val todayReminders = dao.getRemindersForDate(todayStr).filter { !it.isCompleted }
            val countdowns = dao.getAllCountdowns()
            val recentBlessings = dao.getRecentBlessings(20)
            val latestBlessing = recentBlessings.firstOrNull()
            val isRetry = latestBlessing?.feedback == "retry"
            val feedbackHint = FeedbackMemory.buildHint(recentBlessings)
            // 长期偏好画像：基于最近 200 条历史统计（跨天持久化在本地数据库）
            val profile = PreferenceProfileBuilder.build(dao.getRecentBlessings(200))

            val blessingCtx = BlessingContext(
                triggerType = triggerType,
                settings = currentSettings,
                weatherSummary = weatherSummary,
                health = healthSnapshot,
                todayCourses = todayCourses,
                todayLogs = todayLogs,
                todayReminders = todayReminders,
                upcomingCountdowns = countdowns,
                feedbackHint = feedbackHint,
                profileHint = profile.summary,
                isRetry = isRetry,
                previousContent = if (isRetry) latestBlessing?.content.orEmpty() else ""
            )

            // 3.5 安全护栏：若用户记录出现危机信号，不使用普通祝福模板
            val userText = todayLogs.joinToString(" ") { "${it.title} ${it.detail}" }
            val rawResult = if (SafetyGuard.containsCrisisRisk(userText)) {
                BlessingResult(
                    content = SafetyGuard.supportMessage(currentSettings.userName),
                    isAiGenerated = false,
                    errorNote = null
                )
            } else {
                AiBlessingService.generateBlessing(blessingCtx, strictAiTest = strictAiTest)
            }

            // 4. 校验并去重可执行动作（确认后由用户手动执行）
            val tomorrowStr = today.plusDays(1).toString()
            val validActions = rawResult.actions.filter { action ->
                when (action.type) {
                    AiActionCodec.TYPE_CREATE_REMINDER -> {
                        val dateOk = action.date == todayStr || action.date == tomorrowStr
                        val timeOk = Regex("^\\d{1,2}:\\d{2}$").matches(action.time)
                        dateOk && timeOk &&
                            dao.getRemindersForDate(action.date).none { it.title == action.title }
                    }
                    AiActionCodec.TYPE_ADD_COUNTDOWN -> action.date.isNotBlank()
                    else -> true
                }
            }.take(2)
            val genResult = rawResult.copy(actions = validActions)
            val nowTime = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))

            val entity = BlessingHistoryEntity(
                date = todayStr,
                time = nowTime,
                triggerType = triggerType,
                content = genResult.content,
                contextSummary = blessingCtx.buildCompactSummary(),
                isAiGenerated = genResult.isAiGenerated,
                style = currentSettings.aiStyle,
                actionsJson = AiActionCodec.encode(genResult.actions)
            )
            val insertedId = dao.insertBlessing(entity)
            val savedEntity = entity.copy(id = insertedId)

            if (sendSystemNotification && !QuietHours.isQuiet(currentSettings)) {
                val title = when (triggerType) {
                    "WORK_START" -> "🌅 开启工作 · 今日专属祝福"
                    "WORK_END" -> "🌙 结束工作 · 晚间关怀推送"
                    else -> "✨ 时光日伴 · 即时关怀祝福"
                }
                NotificationHelper.showBlessingNotification(
                    context = context,
                    title = title,
                    content = genResult.content
                )
            }

            return savedEntity to genResult.errorNote
        }
    }
}

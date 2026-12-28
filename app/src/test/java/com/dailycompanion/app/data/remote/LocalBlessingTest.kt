package com.dailycompanion.app.data.remote

import com.dailycompanion.app.data.health.HealthSnapshot
import com.dailycompanion.app.data.local.ActivityLogEntity
import com.dailycompanion.app.data.local.CountdownEntity
import com.dailycompanion.app.data.local.CourseEntity
import com.dailycompanion.app.data.local.ReminderEntity
import com.dailycompanion.app.data.prefs.SettingsState
import com.dailycompanion.app.domain.CareMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LocalBlessingTest {

    private fun settings(name: String = "小赵", city: String = "南京") = SettingsState(
        userName = name,
        cityName = city
    )

    private fun context(
        trigger: String = "MANUAL",
        settings: SettingsState = settings(),
        weather: String = "",
        health: HealthSnapshot = HealthSnapshot(steps = 0, sleepHours = 0f),
        courses: List<CourseEntity> = emptyList(),
        logs: List<ActivityLogEntity> = emptyList(),
        reminders: List<ReminderEntity> = emptyList(),
        countdowns: List<CountdownEntity> = emptyList(),
        previous: String = "",
        isRetry: Boolean = false
    ) = BlessingContext(
        triggerType = trigger,
        settings = settings,
        weatherSummary = weather,
        health = health,
        todayCourses = courses,
        todayLogs = logs,
        todayReminders = reminders,
        upcomingCountdowns = countdowns,
        previousContent = previous,
        isRetry = isRetry
    )

    private fun log(category: String, title: String) = ActivityLogEntity(
        date = LocalDate.now().toString(),
        time = "10:00",
        category = category,
        title = title
    )

    @Test
    fun composer_fillsUserNameAndLeavesNoRawPlaceholders() {
        val ctx = context(
            trigger = "WORK_START",
            weather = "晴 22°",
            health = HealthSnapshot(steps = 8200, sleepHours = 7.5f, exerciseMinutes = 30),
            courses = listOf(
                CourseEntity(name = "高等数学", dayOfWeek = 1, startTime = "08:00", endTime = "09:40", location = "教一201")
            ),
            logs = listOf(log("coffee", "☕ 喝咖啡"), log("study", "📚 专注学习")),
            reminders = listOf(
                ReminderEntity(title = "交作业", date = LocalDate.now().toString(), time = "20:00")
            ),
            countdowns = listOf(
                CountdownEntity(title = "期末考试", targetDate = LocalDate.now().plusDays(2).toString())
            )
        )
        val text = LocalBlessingComposer.generate(ctx)
        assertTrue(text.contains("小赵"))
        assertFalse(text.contains("{"))
        assertFalse(text.contains("}"))
    }

    @Test
    fun composer_producesDiverseOutputsForRepeatedCalls() {
        val ctx = context(
            weather = "晴 24°",
            health = HealthSnapshot(steps = 6500, sleepHours = 7.0f),
            logs = listOf(log("water", "💧 喝水打卡"))
        )
        val outputs = (1..40).map { LocalBlessingComposer.generate(ctx) }.toSet()
        assertTrue("离线组合应有多样性，实际只有 ${outputs.size} 种", outputs.size >= 8)
    }

    @Test
    fun composer_retryNeverReturnsPreviousText() {
        val baseCtx = context(weather = "多云 18°", health = HealthSnapshot(steps = 5200, sleepHours = 6.5f))
        val first = LocalBlessingComposer.generate(baseCtx)
        repeat(10) {
            val retry = LocalBlessingComposer.generate(
                baseCtx.copy(previousContent = first, isRetry = true)
            )
            assertNotEquals(first, retry)
            assertFalse(retry.isBlank())
        }
    }

    @Test
    fun composer_usesWeatherCityInRainScene() {
        val text = LocalBlessingComposer.generate(
            context(weather = "中雨 18°", health = HealthSnapshot(steps = 5000, sleepHours = 7.5f))
        )
        assertTrue("雨天提示应带城市名，实际：$text", text.contains("南京"))
    }

    @Test
    fun composer_usesCoffeeLogs() {
        val logs = listOf(log("coffee", "☕ 喝咖啡"), log("coffee", "☕ 喝咖啡"))
        val text = LocalBlessingComposer.generate(
            context(logs = logs, health = HealthSnapshot(steps = 5000, sleepHours = 7.5f))
        )
        assertTrue("两次咖啡应触发咖啡提醒，实际：$text", text.contains("咖啡"))
    }

    @Test
    fun composer_usesTodayCountdown() {
        val target = LocalDate.now().toString()
        val text = LocalBlessingComposer.generate(
            context(countdowns = listOf(CountdownEntity(title = "期末考试", targetDate = target)))
        )
        assertTrue("当天倒数日应出现在祝福中，实际：$text", text.contains("期末考试"))
    }

    @Test
    fun composer_usesTodayReminder() {
        val reminders = listOf(
            ReminderEntity(title = "交实验报告", date = LocalDate.now().toString(), time = "20:00")
        )
        val text = LocalBlessingComposer.generate(context(reminders = reminders))
        assertTrue("待办提醒应出现在祝福中，实际：$text", text.contains("交实验报告"))
    }

    @Test
    fun composer_handlesWorkEndWithoutData() {
        val text = LocalBlessingComposer.generate(context(trigger = "WORK_END"))
        assertTrue(text.isNotBlank())
        assertTrue(text.contains("小赵"))
    }

    @Test
    fun moodAnalyzer_classifiesContexts() {
        assertEquals(
            CareMode.TIRED,
            LocalMoodAnalyzer.analyze(context(health = HealthSnapshot(steps = 2000, sleepHours = 4.5f))).first
        )
        assertEquals(
            CareMode.OVERCAFFEINATED,
            LocalMoodAnalyzer.analyze(
                context(
                    health = HealthSnapshot(steps = 2000, sleepHours = 7f),
                    logs = listOf(log("coffee", "喝咖啡"), log("coffee", "喝咖啡"), log("coffee", "喝咖啡"))
                )
            ).first
        )
        assertEquals(
            CareMode.STUDY_BUSY,
            LocalMoodAnalyzer.analyze(
                context(
                    health = HealthSnapshot(steps = 2000, sleepHours = 7f),
                    logs = listOf(log("study", "专注学习"))
                )
            ).first
        )
        assertEquals(
            CareMode.STUDY_BUSY,
            LocalMoodAnalyzer.analyze(
                context(
                    health = HealthSnapshot(steps = 2000, sleepHours = 7f),
                    countdowns = listOf(
                        CountdownEntity(title = "期末考试", targetDate = LocalDate.now().plusDays(3).toString())
                    )
                )
            ).first
        )
        assertEquals(
            CareMode.ENERGETIC,
            LocalMoodAnalyzer.analyze(context(health = HealthSnapshot(steps = 9000, sleepHours = 7f))).first
        )
        assertEquals(
            CareMode.BALANCED,
            LocalMoodAnalyzer.analyze(context(health = HealthSnapshot(steps = 5000, sleepHours = 7.5f))).first
        )
        assertEquals(
            CareMode.GENTLE,
            LocalMoodAnalyzer.analyze(context(health = HealthSnapshot(steps = 1000, sleepHours = 7.5f))).first
        )
    }

    @Test
    fun moodAnalyzer_alwaysReturnsTips() {
        listOf(
            context(),
            context(health = HealthSnapshot(steps = 9000, sleepHours = 4f)),
            context(logs = listOf(log("stay_up", "🌃 熬夜")))
        ).forEach { ctx ->
            val (_, tips) = LocalMoodAnalyzer.analyze(ctx)
            assertTrue(tips.isNotEmpty())
            assertTrue(tips.none { it.isBlank() })
        }
    }

    @Test
    fun corpusAudit_hasNoDuplicateEntriesAndLargeCorpus() {
        val report = LocalCorpusAudit.report()
        assertTrue("语料总量应不少于 1400 条，实际 ${report.totalEntries}", report.totalEntries >= 1400)
        assertEquals("语料库不应包含重复句式：${report.duplicateEntries.take(5)}", 0, report.duplicateEntries.size)
        assertEquals(report.uniqueEntries, report.totalEntries)
        assertTrue(report.summary.contains("离线语料库"))
    }
}

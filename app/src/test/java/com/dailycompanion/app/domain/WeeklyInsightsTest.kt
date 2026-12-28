package com.dailycompanion.app.domain

import com.dailycompanion.app.data.local.ActivityLogEntity
import com.dailycompanion.app.data.local.BlessingHistoryEntity
import com.dailycompanion.app.data.local.CountdownEntity
import com.dailycompanion.app.data.local.CourseEntity
import com.dailycompanion.app.data.local.DailyHealthEntity
import com.dailycompanion.app.data.local.ReminderEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WeeklyInsightsTest {

    private val today = LocalDate.of(2026, 12, 23) // 周三
    private val weekStart = "2026-12-21"
    private val weekEnd = "2026-12-23"

    private fun health(
        date: String,
        steps: Long,
        sleep: Float,
        deep: Float = 0f,
        light: Float = 0f,
        rem: Float = 0f,
        awake: Float = 0f,
        exercise: Long = 0L,
        hr: Long = 0L
    ) = DailyHealthEntity(
        date = date,
        steps = steps,
        sleepHours = sleep,
        exerciseMinutes = exercise,
        avgHeartRate = hr,
        deepSleepHours = deep,
        lightSleepHours = light,
        remSleepHours = rem,
        awakeHours = awake
    )

    private fun log(date: String, category: String, title: String) = ActivityLogEntity(
        date = date,
        time = "10:00",
        category = category,
        title = title
    )

    private fun course(name: String, day: Int) = CourseEntity(
        name = name,
        dayOfWeek = day,
        startTime = "08:00",
        endTime = "09:40"
    )

    private fun sampleStats(): WeeklyStats = WeeklyInsights.build(
        today = today,
        health = listOf(
            health("2026-12-20", steps = 100, sleep = 4f), // 上周，不计入
            health("2026-12-21", steps = 4000, sleep = 6f, deep = 1.5f, light = 3f, rem = 1.2f, awake = 0.3f, exercise = 20, hr = 70),
            health("2026-12-22", steps = 9000, sleep = 7.5f, deep = 2f, light = 4f, rem = 1.5f, awake = 0.5f, exercise = 45, hr = 80),
            health("2026-12-23", steps = 2000, sleep = 5f, exercise = 15)
        ),
        logs = listOf(
            log("2026-12-20", "coffee", "☕ 喝咖啡"), // 上周，不计入
            log("2026-12-21", "coffee", "☕ 喝咖啡"),
            log("2026-12-21", "coffee", "☕ 喝咖啡"),
            log("2026-12-22", "coffee", "☕ 喝咖啡"),
            log("2026-12-22", "coffee", "☕ 喝咖啡"),
            log("2026-12-21", "water", "💧 喝水打卡"),
            log("2026-12-22", "water", "💧 喝水打卡"),
            log("2026-12-22", "stay_up", "🌃 熬夜"),
            log("2026-12-23", "exercise", "🏃 剧烈运动")
        ),
        reminders = listOf(
            ReminderEntity(title = "A", date = "2026-12-21", time = "09:00", isCompleted = true),
            ReminderEntity(title = "B", date = "2026-12-22", time = "09:00", isCompleted = false),
            ReminderEntity(title = "C", date = "2026-12-23", time = "09:00"),
            ReminderEntity(title = "D", date = "2026-12-30", time = "09:00") // 下周，不计入
        ),
        courses = listOf(
            course("高数", 1),
            course("线代", 1),
            course("人工智能", 3),
            course("英语", 3),
            course("物理", 3),
            course("体育", 3),
            course("思政", 5)
        ),
        countdowns = listOf(
            CountdownEntity(title = "期末考试", targetDate = "2026-12-23"),
            CountdownEntity(title = "寒假", targetDate = "2027-01-02") // 10 天后，不进入 7 天内列表
        ),
        blessings = listOf(
            BlessingHistoryEntity(date = "2026-12-21", time = "09:00", triggerType = "WORK_START", content = "a", contextSummary = "", isAiGenerated = false, feedback = "useful"),
            BlessingHistoryEntity(date = "2026-12-22", time = "18:00", triggerType = "WORK_END", content = "b", contextSummary = "", isAiGenerated = false, feedback = "disliked"),
            BlessingHistoryEntity(date = "2026-12-20", time = "09:00", triggerType = "WORK_START", content = "c", contextSummary = "", isAiGenerated = false, feedback = "useful")
        )
    )

    @Test
    fun weekStartOf_returnsMonday() {
        assertEquals(LocalDate.of(2026, 12, 21), WeeklyInsights.weekStartOf(today))
        assertEquals(LocalDate.of(2026, 12, 21), WeeklyInsights.weekStartOf(LocalDate.of(2026, 12, 27)))
    }

    @Test
    fun build_aggregatesOnlyCurrentWeekData() {
        val stats = sampleStats()
        assertEquals(weekStart, stats.weekStart)
        assertEquals(weekEnd, stats.weekEnd)
        assertEquals(3, stats.healthDays)
        assertEquals(5000, stats.avgSteps)
        assertEquals(9000, stats.bestSteps)
        assertEquals("2026-12-22", stats.bestStepsDate)
        assertEquals(6.1667f, stats.avgSleep, 0.001f)
        assertEquals(5f, stats.minSleep, 0.001f)
        assertEquals(1.75f, stats.avgDeepSleep, 0.001f)
        assertEquals(3.5f, stats.avgLightSleep, 0.001f)
        assertEquals(1.35f, stats.avgRemSleep, 0.001f)
        assertEquals(0.4f, stats.avgAwakeSleep, 0.001f)
        assertEquals(80L, stats.totalExerciseMinutes)
        assertEquals(75, stats.avgHeartRate)

        assertEquals(4, stats.coffeeCount)
        assertEquals(2, stats.waterCount)
        assertEquals(1, stats.lateNightCount)
        assertEquals(1, stats.exerciseLogCount)

        assertEquals(3, stats.remindersTotal)
        assertEquals(1, stats.remindersCompleted)
        assertEquals(7, stats.coursesCount)
        assertEquals("周三", stats.busiestDay)
        assertEquals(4, stats.busiestDayCourses)

        assertEquals(listOf("期末考试" to 0L), stats.nearCountdowns)
        assertEquals(1, stats.usefulFeedback)
        assertEquals(1, stats.dislikedFeedback)
    }

    @Test
    fun promptText_containsSleepStagesAndCountdown() {
        val text = sampleStats().toPromptText()
        assertTrue(text.contains("统计区间：2026-12-21 至 2026-12-23"))
        assertTrue(text.contains("日均步数 5000 步"))
        assertTrue(text.contains("最高 9000 步（2026-12-22）"))
        assertTrue(text.contains("深睡"))
        assertTrue(text.contains("生活记录：咖啡 4 次，运动打卡 1 次，喝水 2 次，疲惫/熬夜记录 1 次"))
        assertTrue(text.contains("最忙是周三（4 节）"))
        assertTrue(text.contains("今天是「期末考试」"))
        assertTrue(text.contains("觉得有用 1 条"))
    }

    @Test
    fun localReport_mentionsDeepSleepAndSuggestion() {
        val report = WeeklyInsights.buildLocalReport(sampleStats(), "小赵")
        assertTrue(report.contains("小赵"))
        assertTrue(report.contains("平均睡眠 6.2 小时"))
        assertTrue(report.contains("深睡平均 1.8 小时"))
        assertTrue(report.contains("今天就是「期末考试」"))
        assertTrue(report.contains("下周只试一件小事"))
        assertTrue(report.contains("时光日伴"))
        assertFalse(report.contains("null"))
    }

    @Test
    fun localReport_handlesNoHealthData() {
        val stats = WeeklyStats(weekStart = weekStart, weekEnd = weekEnd)
        val report = WeeklyInsights.buildLocalReport(stats, "")
        assertTrue(report.contains("朋友"))
        assertTrue(report.contains("还没有记录到步数与睡眠数据"))
        assertTrue(report.contains("手动健康录入"))
        assertTrue(stats.toPromptText().contains("本周暂无步数/睡眠记录"))
    }
}

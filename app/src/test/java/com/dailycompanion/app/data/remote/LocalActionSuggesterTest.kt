package com.dailycompanion.app.data.remote

import com.dailycompanion.app.data.health.HealthSnapshot
import com.dailycompanion.app.data.local.ActivityLogEntity
import com.dailycompanion.app.data.local.CountdownEntity
import com.dailycompanion.app.data.local.ReminderEntity
import com.dailycompanion.app.data.prefs.SettingsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LocalActionSuggesterTest {

    private fun ctx(
        trigger: String = "MANUAL",
        health: HealthSnapshot = HealthSnapshot(steps = 5000, sleepHours = 7.5f),
        logs: List<ActivityLogEntity> = emptyList(),
        reminders: List<ReminderEntity> = emptyList(),
        countdowns: List<CountdownEntity> = emptyList()
    ) = BlessingContext(
        triggerType = trigger,
        settings = SettingsState(userName = "小赵"),
        weatherSummary = "",
        health = health,
        todayCourses = emptyList(),
        todayLogs = logs,
        todayReminders = reminders,
        upcomingCountdowns = countdowns
    )

    private fun log(category: String, title: String) = ActivityLogEntity(
        date = LocalDate.now().toString(),
        time = "10:00",
        category = category,
        title = title
    )

    @Test
    fun suggest_sleepDeprivationCreatesBedtimeReminder() {
        val actions = LocalActionSuggester.suggest(ctx(health = HealthSnapshot(steps = 5000, sleepHours = 4.5f)))
        assertEquals(1, actions.size)
        val action = actions.single()
        assertEquals(AiActionCodec.TYPE_CREATE_REMINDER, action.type)
        assertEquals("放下手机准备睡觉", action.title)
        assertEquals("23:00", action.time)
        assertTrue(action.note.contains("4.5"))
    }

    @Test
    fun suggest_skipsReminderAlreadyPresentToday() {
        val existing = listOf(
            ReminderEntity(
                title = "放下手机准备睡觉",
                date = LocalDate.now().toString(),
                time = "23:00"
            )
        )
        val actions = LocalActionSuggester.suggest(
            ctx(health = HealthSnapshot(steps = 5000, sleepHours = 4.5f), reminders = existing)
        )
        assertTrue(actions.isEmpty())
    }

    @Test
    fun suggest_threeCoffeesSuggestsEveningCutoff() {
        val logs = listOf(
            log("coffee", "喝咖啡"),
            log("coffee", "喝咖啡"),
            log("coffee", "喝咖啡")
        )
        val actions = LocalActionSuggester.suggest(
            ctx(health = HealthSnapshot(steps = 5000, sleepHours = 7.5f), logs = logs)
        )
        val coffeeAction = actions.first { it.title == "晚上少喝咖啡" }
        assertEquals("20:00", coffeeAction.time)
        assertTrue(coffeeAction.note.contains("3"))
    }

    @Test
    fun suggest_lowStepsAfterWorkSuggestsWalk() {
        val actions = LocalActionSuggester.suggest(
            ctx(
                trigger = "WORK_END",
                health = HealthSnapshot(steps = 1500, sleepHours = 7.5f)
            )
        )
        val walk = actions.first { it.title == "饭后散步 15 分钟" }
        assertEquals("19:30", walk.time)
        assertTrue(walk.note.contains("1500"))

        // 非下班场景不建议散步
        val manual = LocalActionSuggester.suggest(
            ctx(trigger = "MANUAL", health = HealthSnapshot(steps = 1500, sleepHours = 7.5f))
        )
        assertFalse(manual.any { it.title == "饭后散步 15 分钟" })
    }

    @Test
    fun suggest_nearCountdownPreparesReminder() {
        val tomorrow = LocalDate.now().plusDays(1).toString()
        val actions = LocalActionSuggester.suggest(
            ctx(
                health = HealthSnapshot(steps = 5000, sleepHours = 7.5f),
                countdowns = listOf(CountdownEntity(title = "期末考试", targetDate = tomorrow))
            )
        )
        val prep = actions.first { it.title == "准备「期末考试」" }
        assertEquals("20:00", prep.time)
        assertTrue(prep.note.contains("还有 1 天"))

        val today = LocalDate.now().toString()
        val todayActions = LocalActionSuggester.suggest(
            ctx(
                health = HealthSnapshot(steps = 5000, sleepHours = 7.5f),
                countdowns = listOf(CountdownEntity(title = "答辩", targetDate = today))
            )
        )
        assertTrue(todayActions.first { it.title == "准备「答辩」" }.note.contains("就是今天"))
    }

    @Test
    fun suggest_capsAtTwoActions() {
        val logs = listOf(log("coffee", "喝咖啡"), log("coffee", "喝咖啡"), log("coffee", "喝咖啡"))
        val actions = LocalActionSuggester.suggest(
            ctx(
                trigger = "WORK_END",
                health = HealthSnapshot(steps = 1000, sleepHours = 4f),
                logs = logs,
                countdowns = listOf(
                    CountdownEntity(title = "考试", targetDate = LocalDate.now().plusDays(1).toString())
                )
            )
        )
        assertTrue(actions.size <= 2)
        assertTrue(actions.isNotEmpty())
    }
}

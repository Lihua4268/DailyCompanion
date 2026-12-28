package com.dailycompanion.app.data.remote

import com.dailycompanion.app.data.health.HealthSnapshot
import com.dailycompanion.app.data.local.ActivityLogEntity
import com.dailycompanion.app.data.prefs.SettingsState
import com.dailycompanion.app.domain.WeeklyStats
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AiBlessingServiceTest {

    private fun settings() = SettingsState(userName = "小赵", cityName = "南京")

    private fun context(
        health: HealthSnapshot = HealthSnapshot(steps = 4000, sleepHours = 4.5f),
        isRetry: Boolean = false,
        previous: String = ""
    ) = BlessingContext(
        triggerType = "MANUAL",
        settings = settings(),
        weatherSummary = "晴 20°",
        health = health,
        todayCourses = emptyList(),
        todayLogs = emptyList(),
        todayReminders = emptyList(),
        upcomingCountdowns = emptyList(),
        isRetry = isRetry,
        previousContent = previous
    )

    @Test
    fun generateBlessing_withoutApiKeyFallsBackToLocalAndActions() = runBlocking {
        val result = AiBlessingService.generateBlessing(context(), strictAiTest = false)
        assertFalse(result.isAiGenerated)
        assertTrue(result.content.contains("小赵"))
        assertTrue(result.content.isNotBlank())
        // 睡眠不足 4.5h 时，本地规则应给出 1 条睡前提醒动作
        assertEquals(1, result.actions.size)
        assertEquals("放下手机准备睡觉", result.actions.single().title)
        assertEquals(null, result.errorNote)
    }

    @Test
    fun generateBlessing_strictModeExplainsMissingKey() = runBlocking {
        val result = AiBlessingService.generateBlessing(context(), strictAiTest = true)
        assertFalse(result.isAiGenerated)
        assertTrue(result.errorNote.orEmpty().contains("尚未配置 API Key"))
    }

    @Test
    fun generateWeeklyInsight_withoutApiKeyUsesLocalReport() = runBlocking {
        val stats = WeeklyStats(weekStart = "2026-12-21", weekEnd = "2026-12-23", healthDays = 3, avgSteps = 5000)
        val result = AiBlessingService.generateWeeklyInsight(stats, settings(), "小赵")
        assertFalse(result.isAiGenerated)
        assertTrue(result.content.contains("小赵"))
        assertTrue(result.content.contains("时光日伴"))
        assertTrue(result.errorNote.orEmpty().contains("尚未配置 API Key"))
    }

    @Test
    fun parseBlessingResponse_readsJsonAndActions() {
        val raw = """
            ```json
            {"blessing":"今晚早点睡，明天会更有精神。","actions":[{"type":"create_reminder","title":"睡觉","date":"2026-12-27","time":"23:00","note":"别熬夜"}]}
            ```
        """.trimIndent()
        val (blessing, actions) = AiBlessingService.parseBlessingResponse(raw)
        assertEquals("今晚早点睡，明天会更有精神。", blessing)
        assertEquals(1, actions.size)
        assertEquals(AiActionCodec.TYPE_CREATE_REMINDER, actions[0].type)
        assertEquals("睡觉", actions[0].title)
        assertEquals("23:00", actions[0].time)
    }

    @Test
    fun parseBlessingResponse_toleratesPlainTextAndEmptyBlessing() {
        val plain = "  今天辛苦啦，记得早点休息。  "
        val (text, actions) = AiBlessingService.parseBlessingResponse(plain)
        assertEquals("今天辛苦啦，记得早点休息。", text)
        assertTrue(actions.isEmpty())

        // 非法 JSON 或缺少 blessing 时退回纯文本
        val (badText, badActions) = AiBlessingService.parseBlessingResponse("{not valid json")
        assertEquals("{not valid json", badText)
        assertTrue(badActions.isEmpty())

        val (noKey, _) = AiBlessingService.parseBlessingResponse("""{"foo":"bar"}""")
        assertEquals("""{"foo":"bar"}""", noKey)

        // blessing 为空字符串时也退回原文，不返回空内容
        val (blankBlessing, _) = AiBlessingService.parseBlessingResponse("""{"blessing":"  ","actions":[]}""")
        assertTrue(blankBlessing.isNotBlank())
    }

    @Test
    fun normalizeChatEndpoint_handlesCommonBaseUrls() {
        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            AiBlessingService.normalizeChatEndpoint("https://api.deepseek.com/v1")
        )
        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            AiBlessingService.normalizeChatEndpoint("https://api.deepseek.com/v1/")
        )
        assertEquals(
            "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions",
            AiBlessingService.normalizeChatEndpoint("https://dashscope.aliyuncs.com/compatible-mode/v1")
        )
        assertEquals(
            "https://example.com/chat/completions",
            AiBlessingService.normalizeChatEndpoint("https://example.com/chat/completions")
        )
        assertEquals(
            "https://example.com/v1/chat/completions",
            AiBlessingService.normalizeChatEndpoint("https://example.com")
        )
        assertEquals(
            "https://example.com/openai/chat/completions",
            AiBlessingService.normalizeChatEndpoint("https://example.com/openai")
        )
    }

    @Test
    fun healingContextSnapshot_containsCoreFields() {
        val logs = listOf(
            ActivityLogEntity(date = LocalDate.now().toString(), time = "09:00", category = "coffee", title = "☕ 喝咖啡")
        )
        val ctx = context().copy(todayLogs = logs)
        val summary = ctx.buildCompactSummary()
        assertTrue(summary.contains("南京"))
        assertTrue(summary.contains("步数4000"))
        assertTrue(summary.contains("睡眠4.5h"))
        assertTrue(summary.contains("喝咖啡"))
        assertNotNull(ctx.settings.userName)
    }
}

package com.dailycompanion.app.data.remote

import com.dailycompanion.app.data.health.HealthSnapshot
import com.dailycompanion.app.data.local.ActivityLogEntity
import com.dailycompanion.app.data.local.CountdownEntity
import com.dailycompanion.app.data.local.CourseEntity
import com.dailycompanion.app.data.local.ReminderEntity
import com.dailycompanion.app.data.prefs.SettingsState
import com.dailycompanion.app.domain.WeeklyInsights
import com.dailycompanion.app.domain.WeeklyStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class BlessingContext(
    val triggerType: String, // WORK_START, WORK_END, MANUAL
    val settings: SettingsState,
    val weatherSummary: String,
    val health: HealthSnapshot,
    val todayCourses: List<CourseEntity>,
    val todayLogs: List<ActivityLogEntity>,
    val todayReminders: List<ReminderEntity>,
    val upcomingCountdowns: List<CountdownEntity>,
    // 由历史反馈（有用/不像我/换一条）压缩出的偏好提示，可为空
    val feedbackHint: String = "",
    // 长期偏好画像摘要（由 200 条历史统计生成）
    val profileHint: String = "",
    // 本次是否为「换一条」重写
    val isRetry: Boolean = false,
    // 上一条祝福内容（重写时避免雷同）
    val previousContent: String = ""
) {
    fun buildCompactSummary(): String {
        val parts = mutableListOf<String>()
        parts.add("${settings.cityName} $weatherSummary")
        if (health.steps > 0 || health.sleepHours > 0f) {
            parts.add("步数${health.steps}·睡眠${String.format("%.1f", health.sleepHours)}h")
        }
        if (todayCourses.isNotEmpty()) {
            parts.add("今日${todayCourses.size}节课")
        }
        if (todayLogs.isNotEmpty()) {
            parts.add("记录:${todayLogs.take(3).joinToString("/") { it.title }}")
        }
        return parts.joinToString(" | ")
    }
}

data class BlessingResult(
    val content: String,
    val isAiGenerated: Boolean,
    val errorNote: String? = null,
    val actions: List<AiAction> = emptyList()
)

object AiBlessingService {

    suspend fun generateBlessing(
        ctx: BlessingContext,
        strictAiTest: Boolean = false
    ): BlessingResult = withContext(Dispatchers.IO) {
        val primaryKey = ctx.settings.aiApiKey.trim()
        val backupKey = ctx.settings.backupApiKey.trim()
        if (primaryKey.isBlank() && backupKey.isBlank()) {
            val local = generateSmartLocalBlessing(ctx)
            val localActions = LocalActionSuggester.suggest(ctx)
            return@withContext BlessingResult(
                content = local,
                isAiGenerated = false,
                errorNote = if (strictAiTest) "尚未配置 API Key，已使用本地智能模板生成" else null,
                actions = localActions
            )
        }

        val systemPrompt = buildString {
            append("你是一位贴心、真诚、懂生活节奏的私人日伴助手。请根据用户当天的天气、上下班节点、课表、健康数据、喝咖啡/运动记录以及倒数日，生成个性化祝福与关怀建议。")
            append("风格要求：")
            append(ctx.settings.aiStyle)
            append("。")
            if (ctx.profileHint.isNotBlank()) {
                append("长期偏好画像（供参考）：")
                append(ctx.profileHint)
                append("。")
            }
            if (ctx.feedbackHint.isNotBlank()) {
                append("以下是用户对近期祝福的反馈，本次生成必须遵守：")
                append(ctx.feedbackHint)
                append("。")
            }
            append("输出要求：只输出一个 JSON 对象，不要输出 Markdown 代码块或额外解释，格式为 ")
            append("{\"blessing\":\"100~160字正文\",\"actions\":[{\"type\":\"create_reminder\",\"title\":\"提醒标题\",\"date\":\"yyyy-MM-dd\",\"time\":\"HH:mm\",\"note\":\"备注\"}]}。")
            append("blessing 必填，像朋友发消息一样自然温暖，不要标题或列表符号。")
            append("actions 最多 2 个，宁缺毋滥，没有真正合适的动作就返回 []；type 只能是：")
            append("create_reminder（新建提醒，字段 title/date/time/note）、add_log（补记生活记录，字段 category/title/detail）、add_countdown（添加倒数日，字段 title/date）。")
            append("date 只能是今天或明天，time 必须是 HH:mm；不要编造用户没有提到的重大事项，也不要重复用户已有提醒。")
        }

        runCatching {
            val basePrompt = buildUserPrompt(ctx)
            val rewriteNote = if (ctx.isRetry && ctx.previousContent.isNotBlank()) {
                "\n重写要求：上一条祝福是「${ctx.previousContent.take(80)}」。这是用户点击“换一条”后的重写，必须更换开头、句式和措辞，不得与上一条相同或高度相似。"
            } else ""
            val userPrompt = basePrompt + rewriteNote
            var raw = chatWithFallback(
                settings = ctx.settings,
                systemPrompt = systemPrompt,
                userPrompt = userPrompt,
                maxTokens = 460,
                temperature = if (ctx.isRetry) 1.0 else 0.8
            )
            var parsed = parseBlessingResponse(raw)
            if (ctx.isRetry && ctx.previousContent.isNotBlank() && parsed.first.trim() == ctx.previousContent.trim()) {
                raw = chatWithFallback(
                    settings = ctx.settings,
                    systemPrompt = systemPrompt + "\n务必使用与上一条完全不同的开头与句式。",
                    userPrompt = userPrompt + "\n刚才生成的内容与上一条相同，请彻底重写。",
                    maxTokens = 460,
                    temperature = 1.05
                )
                parsed = parseBlessingResponse(raw)
            }
            BlessingResult(
                content = parsed.first,
                isAiGenerated = true,
                actions = AiActionCodec.sanitize(parsed.second)
            )
        }.getOrElse { err ->
            BlessingResult(
                content = generateSmartLocalBlessing(ctx),
                isAiGenerated = false,
                errorNote = err.message ?: "AI 请求失败，已切换本地兜底祝福",
                actions = LocalActionSuggester.suggest(ctx)
            )
        }
    }

    /**
     * 本周状态洞察：用同一套 OpenAI 兼容接口生成 120~180 字周评。
     * 无 Key / 请求失败时降级为 WeeklyInsights.buildLocalReport 的本地规则文案。
     */
    suspend fun generateWeeklyInsight(
        stats: WeeklyStats,
        settings: SettingsState,
        userName: String
    ): BlessingResult = withContext(Dispatchers.IO) {
        val localReport = WeeklyInsights.buildLocalReport(stats, userName)
        if (settings.aiApiKey.trim().isBlank() && settings.backupApiKey.trim().isBlank()) {
            return@withContext BlessingResult(
                content = localReport,
                isAiGenerated = false,
                errorNote = "尚未配置 API Key，已生成本地规则洞察"
            )
        }

        val systemPrompt = "你是一位擅长数据分析、表达温和的生活教练。请根据用户本周的作息、运动、咖啡因、课表与待办完成情况，写一段120~180字的本周状态小结：先肯定一个具体亮点，再指出一个最值得改善的点，最后给出下周一条具体可执行的小建议。称呼用户为「${userName.ifBlank { "朋友" }}」。不要输出Markdown标题或列表符号，语气自然真诚，不制造焦虑，也不要编造数据。只输出正文，不要 JSON。"
        val userPrompt = stats.toPromptText()

        runCatching {
            val content = chatWithFallback(
                settings = settings,
                systemPrompt = systemPrompt,
                userPrompt = userPrompt,
                maxTokens = 380
            )
            BlessingResult(content = content, isAiGenerated = true)
        }.getOrElse { err ->
            BlessingResult(
                content = localReport,
                isAiGenerated = false,
                errorNote = err.message ?: "AI 请求失败，已切换本地规则洞察"
            )
        }
    }

    /** 解析模型返回：正常是 JSON（blessing + actions），也容忍模型直接返回纯文本。 */
    internal fun parseBlessingResponse(raw: String): Pair<String, List<AiAction>> {
        val trimmed = raw.trim()
        val cleaned = trimmed
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val jsonStart = cleaned.indexOf('{')
        val jsonEnd = cleaned.lastIndexOf('}')
        if (jsonStart >= 0 && jsonEnd > jsonStart) {
            val candidate = cleaned.substring(jsonStart, jsonEnd + 1)
            val obj = runCatching { JSONObject(candidate) }.getOrNull()
            if (obj != null && obj.has("blessing")) {
                val blessing = obj.optString("blessing").trim()
                val actions = mutableListOf<AiAction>()
                val arr = obj.optJSONArray("actions")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val a = arr.optJSONObject(i) ?: continue
                        actions.add(
                            AiAction(
                                type = a.optString("type"),
                                title = a.optString("title"),
                                detail = a.optString("detail"),
                                date = a.optString("date"),
                                time = a.optString("time"),
                                note = a.optString("note"),
                                category = a.optString("category")
                            )
                        )
                    }
                }
                if (blessing.isNotBlank()) {
                    return blessing to actions
                }
            }
        }
        return trimmed to emptyList()
    }

    /** 主接口失败自动切备用接口；两者都失败才抛出异常由上层降级本地模板。 */
    private fun chatWithFallback(
        settings: SettingsState,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int,
        temperature: Double = 0.8
    ): String {
        var lastError: Throwable? = null
        val primaryKey = settings.aiApiKey.trim()
        if (primaryKey.isNotBlank()) {
            runCatching {
                postChatOnce(
                    baseUrl = settings.aiBaseUrl,
                    apiKey = primaryKey,
                    model = settings.aiModel.ifBlank { "deepseek-chat" },
                    systemPrompt = systemPrompt,
                    userPrompt = userPrompt,
                    maxTokens = maxTokens,
                    temperature = temperature
                )
            }.onSuccess { return it }.onFailure { lastError = it }
        }
        val backupKey = settings.backupApiKey.trim()
        if (backupKey.isNotBlank()) {
            runCatching {
                postChatOnce(
                    baseUrl = settings.backupBaseUrl,
                    apiKey = backupKey,
                    model = settings.backupModel.ifBlank { "qwen-plus" },
                    systemPrompt = systemPrompt,
                    userPrompt = userPrompt,
                    maxTokens = maxTokens,
                    temperature = temperature
                )
            }.onSuccess { return it }.onFailure { err ->
                lastError = IllegalStateException(
                    "主接口失败：${lastError?.message ?: "未知错误"}；备用接口失败：${err.message ?: "未知错误"}"
                )
            }
        }
        throw lastError ?: IllegalStateException("尚未配置 API Key")
    }

    /** 调用 OpenAI 兼容的 /chat/completions 接口，返回去除推理段后的正文。 */
    private fun postChatOnce(
        baseUrl: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int,
        temperature: Double
    ): String {
        val endpoint = normalizeChatEndpoint(baseUrl)
        val payload = JSONObject().apply {
            put("model", model)
            put("temperature", temperature)
            put("max_tokens", maxTokens)
            put(
                "messages",
                JSONArray().apply {
                    put(JSONObject().put("role", "system").put("content", systemPrompt))
                    put(JSONObject().put("role", "user").put("content", userPrompt))
                }
            )
        }

        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 25_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer $apiKey")
        }

        val responseBody = try {
            conn.outputStream.bufferedWriter(Charsets.UTF_8).use {
                it.write(payload.toString())
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("AI 接口返回 HTTP $code: ${text.take(180)}")
            }
            text
        } finally {
            conn.disconnect()
        }

        val json = JSONObject(responseBody)
        val content = json.getJSONArray("choices")
            .getJSONObject(0)
            .getJSONObject("message")
            .getString("content")
            .replace(Regex("\u003cthink>[\\s\\S]*?\u003c/think>"), "")
            .trim()

        if (content.isBlank()) {
            throw IllegalStateException("AI 返回内容为空")
        }
        return content
    }

    internal fun normalizeChatEndpoint(baseUrl: String): String {
        val trimmed = baseUrl.trim().trimEnd('/')
        return when {
            trimmed.endsWith("/chat/completions") -> trimmed
            trimmed.endsWith("/v1") || trimmed.endsWith("/openai") -> "$trimmed/chat/completions"
            else -> "$trimmed/v1/chat/completions"
        }
    }

    private fun buildUserPrompt(ctx: BlessingContext): String {
        val momentLabel = when (ctx.triggerType) {
            "WORK_START" -> "现在是开始工作时间（${ctx.settings.workStartTime}），请给开工/早安鼓励"
            "WORK_END" -> "现在是结束工作时间（${ctx.settings.workEndTime}），请给下班放松关怀与晚安祝福"
            else -> "现在是日常关怀时刻，请给即时鼓励与贴心叮嘱"
        }
        val coursesText = if (ctx.todayCourses.isEmpty()) {
            "今日无排课"
        } else {
            ctx.todayCourses.joinToString("；") { "${it.startTime}-${it.endTime} ${it.name}(${it.location.ifBlank { "未填地点" }})" }
        }
        val logsText = if (ctx.todayLogs.isEmpty()) {
            "暂无手动打卡"
        } else {
            ctx.todayLogs.joinToString("；") { "${it.time} ${it.title}${if (it.detail.isNotBlank()) "(${it.detail})" else ""}" }
        }
        val remindersText = if (ctx.todayReminders.isEmpty()) {
            "无待办提醒"
        } else {
            ctx.todayReminders.joinToString("；") { "${it.time} ${it.title}" }
        }
        val today = LocalDate.now()
        val countdownText = ctx.upcomingCountdowns.take(2).mapNotNull { cd ->
            val target = runCatching { LocalDate.parse(cd.targetDate) }.getOrNull() ?: return@mapNotNull null
            val days = ChronoUnit.DAYS.between(today, target)
            if (days >= 0) "距离「${cd.title}」还有${days}天" else null
        }.joinToString("；").ifBlank { "无近期倒数日" }

        val hasSleepStages = ctx.health.deepSleepHours > 0f ||
            ctx.health.lightSleepHours > 0f || ctx.health.remSleepHours > 0f
        val sleepStageText = if (hasSleepStages) {
            val awakePart = if (ctx.health.awakeHours > 0f) "、清醒 ${String.format("%.1f", ctx.health.awakeHours)} 小时" else ""
            "（深睡 ${String.format("%.1f", ctx.health.deepSleepHours)} 小时、浅睡 ${String.format("%.1f", ctx.health.lightSleepHours)} 小时、REM ${String.format("%.1f", ctx.health.remSleepHours)} 小时$awakePart）"
        } else ""

        return """
            用户称呼：${ctx.settings.userName}
            推送时机：$momentLabel
            今日日期：$today（明天：${today.plusDays(1)}）
            城市与天气：${ctx.settings.cityName}，${ctx.weatherSummary}
            健康数据（来源：${ctx.health.sourceLabel}）：今日步数 ${ctx.health.steps} 步，睡眠 ${String.format("%.1f", ctx.health.sleepHours)} 小时$sleepStageText，运动 ${ctx.health.exerciseMinutes} 分钟${if (ctx.health.avgHeartRate > 0) "，平均心率 ${ctx.health.avgHeartRate} bpm" else ""}
            今日课表：$coursesText
            今日个人记录：$logsText
            今日待办提醒：$remindersText
            近期倒数日：$countdownText
        """.trimIndent()
    }

    /** 离线 / 无 Key / 请求失败时的本地祝福：从本地语料库按场景与上下文组合并轮换，保证多样性。 */
    fun generateSmartLocalBlessing(ctx: BlessingContext): String {
        return LocalBlessingComposer.generate(ctx)
    }
}

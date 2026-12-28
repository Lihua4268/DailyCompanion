package com.dailycompanion.app.data.remote

import org.json.JSONArray
import org.json.JSONObject

/** 模型（或本地规则）给出的可执行动作，确认后由 App 调用本地能力落地。 */
data class AiAction(
    val type: String,
    val title: String = "",
    val detail: String = "",
    val date: String = "",
    val time: String = "",
    val note: String = "",
    val category: String = ""
)

object AiActionCodec {

    const val TYPE_CREATE_REMINDER = "create_reminder"
    const val TYPE_ADD_LOG = "add_log"
    const val TYPE_ADD_COUNTDOWN = "add_countdown"

    private val allowedTypes = setOf(TYPE_CREATE_REMINDER, TYPE_ADD_LOG, TYPE_ADD_COUNTDOWN)

    fun encode(actions: List<AiAction>): String {
        if (actions.isEmpty()) return ""
        val arr = JSONArray()
        actions.take(3).forEach { a ->
            val obj = JSONObject()
            obj.put("type", a.type)
            if (a.title.isNotBlank()) obj.put("title", a.title.take(40))
            if (a.detail.isNotBlank()) obj.put("detail", a.detail.take(80))
            if (a.date.isNotBlank()) obj.put("date", a.date)
            if (a.time.isNotBlank()) obj.put("time", a.time)
            if (a.note.isNotBlank()) obj.put("note", a.note.take(80))
            if (a.category.isNotBlank()) obj.put("category", a.category)
            arr.put(obj)
        }
        return arr.toString()
    }

    fun decode(raw: String): List<AiAction> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<AiAction>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(
                    AiAction(
                        type = o.optString("type").trim(),
                        title = o.optString("title").trim(),
                        detail = o.optString("detail").trim(),
                        date = o.optString("date").trim(),
                        time = o.optString("time").trim(),
                        note = o.optString("note").trim(),
                        category = o.optString("category").trim()
                    )
                )
            }
            sanitize(list)
        }.getOrElse { emptyList() }
    }

    /** 白名单 + 字段清洗 + 去重，防止模型输出越权或重复动作。 */
    fun sanitize(actions: List<AiAction>): List<AiAction> {
        val out = mutableListOf<AiAction>()
        val seen = HashSet<String>()
        actions.forEach { a ->
            val type = a.type.trim()
            if (type !in allowedTypes) return@forEach
            val title = a.title.trim().take(40)
            val cleaned = when (type) {
                TYPE_CREATE_REMINDER -> {
                    if (title.isBlank()) return@forEach
                    a.copy(type = type, title = title, note = a.note.trim().take(80))
                }
                TYPE_ADD_LOG -> {
                    if (title.isBlank()) return@forEach
                    a.copy(
                        type = type,
                        title = title,
                        detail = a.detail.trim().take(80),
                        category = a.category.trim().ifBlank { "custom" }
                    )
                }
                TYPE_ADD_COUNTDOWN -> {
                    if (title.isBlank() || a.date.isBlank()) return@forEach
                    a.copy(type = type, title = title, date = a.date.trim())
                }
                else -> a
            }
            val key = "${cleaned.type}|${cleaned.title}|${cleaned.date}|${cleaned.time}"
            if (seen.add(key)) out.add(cleaned)
        }
        return out.take(3)
    }

    fun describe(action: AiAction): String = when (action.type) {
        TYPE_CREATE_REMINDER -> "⏰ 新建提醒：${action.date.ifBlank { "今天" }} ${action.time} ${action.title}"
        TYPE_ADD_LOG -> "📝 补记一条：${action.title}" + if (action.detail.isNotBlank()) "（${action.detail}）" else ""
        TYPE_ADD_COUNTDOWN -> "⏳ 添加倒数日：${action.title}（${action.date}）"
        else -> action.title
    }
}

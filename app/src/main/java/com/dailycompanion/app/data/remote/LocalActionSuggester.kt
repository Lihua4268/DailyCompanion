package com.dailycompanion.app.data.remote

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 离线 / 兜底时的本地动作建议：用规则从上下文里推导 1~2 个可执行动作（主要是新建提醒），
 * 与 AI 返回的 actions 走同一套确认与执行通道。
 */
object LocalActionSuggester {

    fun suggest(ctx: BlessingContext): List<AiAction> {
        val today = LocalDate.now()
        val todayStr = today.toString()
        val existingTitles = ctx.todayReminders.map { it.title }.toSet()
        val actions = mutableListOf<AiAction>()

        fun addReminder(title: String, time: String, note: String, date: String = todayStr) {
            if (actions.size >= 2) return
            if (existingTitles.any { it.contains(title.take(4)) } || actions.any { it.title == title }) return
            actions.add(
                AiAction(
                    type = AiActionCodec.TYPE_CREATE_REMINDER,
                    title = title,
                    date = date,
                    time = time,
                    note = note
                )
            )
        }

        val sleep = ctx.health.sleepHours
        val coffee = ctx.todayLogs.count { it.category == "coffee" || it.title.contains("咖啡") }
        val steps = ctx.health.steps

        if (sleep in 0.1f..6.0f) {
            addReminder(
                title = "放下手机准备睡觉",
                time = "23:00",
                note = "昨晚睡眠约 ${String.format("%.1f", sleep)} 小时，今晚早点休息"
            )
        }
        if (coffee >= 3) {
            addReminder(
                title = "晚上少喝咖啡",
                time = "20:00",
                note = "今天已喝 $coffee 次咖啡，睡前尽量不再摄入咖啡因"
            )
        }
        if (steps in 1..2999L && ctx.triggerType == "WORK_END") {
            addReminder(
                title = "饭后散步 15 分钟",
                time = "19:30",
                note = "今天步数 ${steps} 步，出门活动一下肩颈"
            )
        }
        val nearCd = ctx.upcomingCountdowns.firstNotNullOfOrNull { cd ->
            val target = runCatching { LocalDate.parse(cd.targetDate) }.getOrNull()
                ?: return@firstNotNullOfOrNull null
            val days = ChronoUnit.DAYS.between(today, target)
            if (days in 0..2) cd.title to days else null
        }
        if (nearCd != null) {
            addReminder(
                title = "准备「${nearCd.first}」",
                time = "20:00",
                note = if (nearCd.second == 0L) "就是今天，检查一下需要带的东西" else "还有 ${nearCd.second} 天，提前把材料和安排准备好"
            )
        }
        return AiActionCodec.sanitize(actions)
    }
}

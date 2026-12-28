package com.dailycompanion.app.domain

import com.dailycompanion.app.data.local.ActivityLogEntity
import com.dailycompanion.app.data.local.BlessingHistoryEntity
import com.dailycompanion.app.data.local.CountdownEntity
import com.dailycompanion.app.data.local.CourseEntity
import com.dailycompanion.app.data.local.DailyHealthEntity
import com.dailycompanion.app.data.local.ReminderEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

/** 本周（周一至今日）的聚合数据，用于 AI 周评与本地规则洞察。 */
data class WeeklyStats(
    val weekStart: String,
    val weekEnd: String,
    val healthDays: Int = 0,
    val avgSteps: Int = 0,
    val bestSteps: Int = 0,
    val bestStepsDate: String = "",
    val avgSleep: Float = 0f,
    val minSleep: Float = 0f,
    val avgDeepSleep: Float = 0f,
    val avgLightSleep: Float = 0f,
    val avgRemSleep: Float = 0f,
    val avgAwakeSleep: Float = 0f,
    val totalExerciseMinutes: Long = 0L,
    val avgHeartRate: Int = 0,
    val coffeeCount: Int = 0,
    val exerciseLogCount: Int = 0,
    val lateNightCount: Int = 0,
    val waterCount: Int = 0,
    val remindersTotal: Int = 0,
    val remindersCompleted: Int = 0,
    val coursesCount: Int = 0,
    val busiestDay: String = "",
    val busiestDayCourses: Int = 0,
    val nearCountdowns: List<Pair<String, Long>> = emptyList(),
    val usefulFeedback: Int = 0,
    val dislikedFeedback: Int = 0
) {
    /** 给大模型的紧凑数据文本。 */
    fun toPromptText(): String {
        val sb = StringBuilder()
        sb.append("统计区间：${weekStart} 至 ${weekEnd}\n")
        if (healthDays == 0) {
            sb.append("健康数据：本周暂无步数/睡眠记录\n")
        } else {
            sb.append("健康数据（$healthDays 天）：日均步数 $avgSteps 步，最高 $bestSteps 步（$bestStepsDate）；")
            sb.append("日均睡眠 ${format1(avgSleep)} 小时，最短 ${format1(minSleep)} 小时")
            if (avgDeepSleep > 0f || avgRemSleep > 0f) {
                sb.append("（平均深睡 ${format1(avgDeepSleep)} 小时、浅睡 ${format1(avgLightSleep)} 小时、REM ${format1(avgRemSleep)} 小时、清醒 ${format1(avgAwakeSleep)} 小时）")
            }
            sb.append("；运动合计 $totalExerciseMinutes 分钟")
            if (avgHeartRate > 0) sb.append("，平均心率 $avgHeartRate bpm")
            sb.append("\n")
        }
        sb.append("生活记录：咖啡 $coffeeCount 次，运动打卡 $exerciseLogCount 次，喝水 $waterCount 次，疲惫/熬夜记录 $lateNightCount 次\n")
        sb.append("待办提醒：共 $remindersTotal 条，已完成 $remindersCompleted 条\n")
        sb.append("课表：共 $coursesCount 节课")
        if (busiestDay.isNotBlank()) sb.append("，最忙是$busiestDay（$busiestDayCourses 节）")
        sb.append("\n")
        if (nearCountdowns.isEmpty()) {
            sb.append("近期倒数日：7 天内没有临近事项\n")
        } else {
            sb.append("近期倒数日：")
            sb.append(nearCountdowns.joinToString("；") { (title, days) ->
                if (days == 0L) "今天是「$title」" else "距离「$title」还有 $days 天"
            })
            sb.append("\n")
        }
        if (usefulFeedback > 0 || dislikedFeedback > 0) {
            sb.append("祝福反馈：用户觉得有用 $usefulFeedback 条，觉得不像自己 $dislikedFeedback 条\n")
        }
        return sb.toString().trimEnd()
    }

    companion object {
        fun format1(v: Float): String = String.format(Locale.CHINA, "%.1f", v)
    }
}

object WeeklyInsights {

    fun weekStartOf(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun build(
        today: LocalDate,
        health: List<DailyHealthEntity>,
        logs: List<ActivityLogEntity>,
        reminders: List<ReminderEntity>,
        courses: List<CourseEntity>,
        countdowns: List<CountdownEntity>,
        blessings: List<BlessingHistoryEntity>
    ): WeeklyStats {
        val start = weekStartOf(today)
        val startStr = start.toString()
        val endStr = today.toString()

        val healthIn = health.filter { it.date >= startStr && it.date <= endStr }
        val logsIn = logs.filter { it.date >= startStr && it.date <= endStr }
        val remindersIn = reminders.filter { it.date >= startStr && it.date <= endStr }
        val blessingsIn = blessings.filter { it.date >= startStr && it.date <= endStr }

        val stepsValues = healthIn.map { it.steps }
        val sleepValues = healthIn.map { it.sleepHours.toDouble() }.filter { it > 0.0 }
        val deepValues = healthIn.map { it.deepSleepHours.toDouble() }.filter { it > 0.0 }
        val lightValues = healthIn.map { it.lightSleepHours.toDouble() }.filter { it > 0.0 }
        val remValues = healthIn.map { it.remSleepHours.toDouble() }.filter { it > 0.0 }
        val awakeValues = healthIn.map { it.awakeHours.toDouble() }.filter { it > 0.0 }
        val hrValues = healthIn.map { it.avgHeartRate }.filter { it > 0L }
        val best = healthIn.maxByOrNull { it.steps }

        val coffee = logsIn.count { it.category == "coffee" || it.title.contains("咖啡") }
        val exerciseLogs = logsIn.count { it.category == "exercise" || it.title.contains("运动") }
        val water = logsIn.count { it.category == "water" || it.title.contains("喝水") }
        val lateNight = logsIn.count {
            it.category == "late_night" || it.category == "stay_up" ||
                it.title.contains("疲惫") || it.title.contains("熬夜")
        }

        val busiest = courses.groupBy { it.dayOfWeek }.maxByOrNull { it.value.size }

        val near = countdowns.mapNotNull { cd ->
            val target = runCatching { LocalDate.parse(cd.targetDate) }.getOrNull() ?: return@mapNotNull null
            val days = ChronoUnit.DAYS.between(today, target)
            if (days in 0..7) cd.title to days else null
        }.sortedBy { it.second }.take(2)

        return WeeklyStats(
            weekStart = startStr,
            weekEnd = endStr,
            healthDays = healthIn.size,
            avgSteps = if (stepsValues.isNotEmpty()) stepsValues.average().roundToInt() else 0,
            bestSteps = best?.steps?.toInt() ?: 0,
            bestStepsDate = best?.date ?: "",
            avgSleep = if (sleepValues.isNotEmpty()) (sleepValues.average()).toFloat() else 0f,
            minSleep = if (sleepValues.isNotEmpty()) sleepValues.min().toFloat() else 0f,
            avgDeepSleep = if (deepValues.isNotEmpty()) deepValues.average().toFloat() else 0f,
            avgLightSleep = if (lightValues.isNotEmpty()) lightValues.average().toFloat() else 0f,
            avgRemSleep = if (remValues.isNotEmpty()) remValues.average().toFloat() else 0f,
            avgAwakeSleep = if (awakeValues.isNotEmpty()) awakeValues.average().toFloat() else 0f,
            totalExerciseMinutes = healthIn.sumOf { it.exerciseMinutes },
            avgHeartRate = if (hrValues.isNotEmpty()) hrValues.average().roundToInt() else 0,
            coffeeCount = coffee,
            exerciseLogCount = exerciseLogs,
            lateNightCount = lateNight,
            waterCount = water,
            remindersTotal = remindersIn.size,
            remindersCompleted = remindersIn.count { it.isCompleted },
            coursesCount = courses.size,
            busiestDay = busiest?.let { dayLabel(it.key) } ?: "",
            busiestDayCourses = busiest?.value?.size ?: 0,
            nearCountdowns = near,
            usefulFeedback = blessingsIn.count { it.feedback == "useful" },
            dislikedFeedback = blessingsIn.count { it.feedback == "disliked" }
        )
    }

    private fun dayLabel(dayOfWeek: Int): String = when (dayOfWeek) {
        1 -> "周一"
        2 -> "周二"
        3 -> "周三"
        4 -> "周四"
        5 -> "周五"
        6 -> "周六"
        else -> "周日"
    }

    /** 无 API Key 或请求失败时的本地规则洞察，保证功能始终可用。 */
    fun buildLocalReport(stats: WeeklyStats, userName: String): String {
        val name = userName.ifBlank { "朋友" }
        val range = "${stats.weekStart.takeLast(5).replace("-", ".")}–${stats.weekEnd.takeLast(5).replace("-", ".")}"
        val lines = mutableListOf<String>()

        if (stats.healthDays == 0) {
            lines.add("${name}，本周（$range）还没有记录到步数与睡眠数据。")
        } else {
            val stepText = when {
                stats.avgSteps >= 8000 -> "日均 ${stats.avgSteps} 步，活动量很棒"
                stats.avgSteps >= 5000 -> "日均 ${stats.avgSteps} 步，基础活动量保持得不错"
                else -> "日均 ${stats.avgSteps} 步，整体偏静"
            }
            val sleepText = when {
                stats.avgSleep >= 7f -> "平均睡眠 ${format1(stats.avgSleep)} 小时，休息比较充足"
                stats.avgSleep >= 6f -> "平均睡眠 ${format1(stats.avgSleep)} 小时，基本够用"
                else -> "平均睡眠只有 ${format1(stats.avgSleep)} 小时，欠账有点多"
            }
            lines.add("${name}，本周（$range）你$stepText，$sleepText。")
            if (stats.avgDeepSleep > 0f && stats.avgSleep > 0f) {
                val deepRatio = (stats.avgDeepSleep / stats.avgSleep * 100f).toInt().coerceIn(0, 100)
                lines.add("睡眠结构上，深睡平均 ${format1(stats.avgDeepSleep)} 小时（约占 $deepRatio%），REM 平均 ${format1(stats.avgRemSleep)} 小时。")
            }
            if (stats.bestSteps > 0) {
                lines.add("单日最高 ${stats.bestSteps} 步（${stats.bestStepsDate.takeLast(5).replace("-", ".")}），是本周最活跃的一天。")
            }
        }

        if (stats.coffeeCount >= 4) {
            lines.add("这周喝了 ${stats.coffeeCount} 次咖啡，下午之后尽量换成温水或淡茶，睡眠会更稳。")
        } else if (stats.coffeeCount in 1..3) {
            lines.add("咖啡 ${stats.coffeeCount} 次，还在比较节制的范围。")
        }

        if (stats.totalExerciseMinutes >= 90) {
            lines.add("运动累计 ${stats.totalExerciseMinutes} 分钟，兑现得很扎实，注意拉伸和补水。")
        } else if (stats.totalExerciseMinutes > 0) {
            lines.add("运动累计 ${stats.totalExerciseMinutes} 分钟，比久坐不动好，但还差一点火候。")
        } else if (stats.healthDays > 0) {
            lines.add("本周还没有运动记录，哪怕两次 15 分钟快走也能明显提神。")
        }

        if (stats.remindersTotal > 0) {
            lines.add("待办完成 ${stats.remindersCompleted}/${stats.remindersTotal} 条。")
        }
        if (stats.nearCountdowns.isNotEmpty()) {
            val (title, days) = stats.nearCountdowns.first()
            lines.add(if (days == 0L) "今天就是「$title」，祝你一切顺利！" else "距离「$title」还有 $days 天，可以开始倒排小计划了。")
        }

        // 下周一条具体可执行的小建议（优先补最弱的一项）
        val suggestion = when {
            stats.healthDays == 0 -> "下周先完成一次手动健康录入，或授权 Health Connect，让洞察更准确。"
            stats.avgSleep in 0.1f..5.99f -> "下周只试一件小事：把上床时间提前 20 分钟，连续做 4 天。"
            stats.avgSteps < 6000 -> "下周只试一件小事：晚饭后散步 15 分钟，至少做 3 次。"
            stats.coffeeCount >= 4 -> "下周只试一件小事：下午 2 点后不再喝咖啡，用温水替代。"
            stats.totalExerciseMinutes < 60 -> "下周只试一件小事：安排两次 20 分钟的快走或拉伸。"
            stats.remindersTotal > 0 && stats.remindersCompleted < stats.remindersTotal * 0.6 -> "下周只试一件小事：每天只挑 3 件最重要的待办，先完成再添加。"
            else -> "下周只试一件小事：保持现在的节奏，睡前给自己留 10 分钟不刷手机的时间。"
        }
        lines.add(suggestion)
        lines.add("—— 时光日伴 · 本周状态小结")
        return lines.joinToString("")
    }

    private fun format1(v: Float): String = String.format(Locale.CHINA, "%.1f", v)
}

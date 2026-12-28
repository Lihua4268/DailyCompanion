package com.dailycompanion.app.data.remote

import com.dailycompanion.app.domain.CareMode
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 离线"轻智能"：不调用大模型，仅根据睡眠、步数、咖啡、记录、课表与倒数日
 * 用规则推断今日状态（需要休息 / 咖啡因偏多 / 学习节奏紧 / 状态在线 / 状态平稳），
 * 再为本地组合器提供对应策略的候选句，让离线祝福更贴合当天情境。
 */
object LocalMoodAnalyzer {

    fun analyze(ctx: BlessingContext): Pair<CareMode, List<String>> {
        val logs = ctx.todayLogs
        val coffee = logs.count { it.category == "coffee" || it.title.contains("咖啡") }
        val fatigueLog = logs.any {
            it.category == "late_night" || it.category == "stay_up" ||
                it.title.contains("疲惫") || it.title.contains("熬夜")
        }
        val studyLog = logs.any { it.category == "study" || it.category == "deep_work" }
        val exerciseDone = logs.any { it.category == "exercise" || it.title.contains("运动") } ||
            ctx.health.exerciseMinutes >= 30
        val steps = ctx.health.steps
        val sleep = ctx.health.sleepHours

        val today = LocalDate.now()
        val examNear = ctx.upcomingCountdowns.any { cd ->
            val target = runCatching { LocalDate.parse(cd.targetDate) }.getOrNull() ?: return@any false
            val days = ChronoUnit.DAYS.between(today, target)
            days in 0..7 && (cd.title.contains("考") || cd.title.contains("试") || cd.title.contains("答辩") || cd.title.contains("截止"))
        }

        return when {
            fatigueLog || sleep in 0.1f..5.5f ->
                CareMode.TIRED to tiredTips
            coffee >= 3 ->
                CareMode.OVERCAFFEINATED to coffeeTips
            examNear || studyLog || ctx.todayCourses.size >= 4 ->
                CareMode.STUDY_BUSY to studyTips
            exerciseDone || steps >= 8000 ->
                CareMode.ENERGETIC to energeticTips
            sleep >= 7.0f && steps >= 4000 ->
                CareMode.BALANCED to balancedTips
            else -> CareMode.GENTLE to gentleTips
        }
    }

    private val tiredTips = listOf(
        "今天的你看起来有点累，先把节奏放慢一点，别用意志力硬撑。",
        "察觉到疲惫的时候，休息不是偷懒，是给明天充电。",
        "如果今天状态一般，就把目标缩到最小：好好吃饭、早点睡觉。",
        "累了就先做一件最轻松的事，其他的等精神回来再说。"
    )

    private val coffeeTips = listOf(
        "今天咖啡喝得有点多啦，傍晚以后换成温水，让神经慢慢安静下来。",
        "咖啡因能提神，但今晚的睡眠更珍贵，下一杯先忍住吧。",
        "喝了这么多咖啡，记得多吃点东西垫垫胃，也别忘了喝水。",
        "提神的额度今天用得差不多了，晚上早点睡才是真正的回血。"
    )

    private val studyTips = listOf(
        "今天的学习任务不轻，把大事拆成三件小事，一件件完成就很好。",
        "事情多的时候先别慌，写下最重要的那一件，先开个头。",
        "专注很重要，但课间记得抬头看看远处，让眼睛和肩膀歇一歇。",
        "面对任务清单，完成比完美更重要，先动起来再慢慢调整。"
    )

    private val energeticTips = listOf(
        "今天的你状态在线，趁这股劲把最想推进的事往前挪一挪。",
        "精力不错的一天，记得把这份好状态也分一点给休息。",
        "运动让你整个人都亮起来了，保持这个节奏，也别忘了拉伸。",
        "动起来的感觉真不错，今天适合给自己一个小小的肯定。"
    )

    private val balancedTips = listOf(
        "今天的节奏挺稳的，睡够、动了、也在认真生活，继续保持。",
        "状态平稳就是最好的状态，不用刻意加码，舒服地过完今天吧。",
        "睡眠和活动量都还不错，今天适合稳扎稳打地做点小事。",
        "今天没有大起大落，这种平稳本身就值得珍惜。"
    )

    private val gentleTips = listOf(
        "今天也给自己多一点耐心，不用急着变成更厉害的人。",
        "普通的一天也值得被认真对待，慢慢来就好。",
        "如果暂时没什么特别的，就安心地把眼前的日子过好。",
        "今天的小愿望：对自己温柔一点，说话算数一点。"
    )
}

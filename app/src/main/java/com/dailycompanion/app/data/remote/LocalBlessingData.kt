package com.dailycompanion.app.data.remote

import com.dailycompanion.app.domain.CareMode
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlin.random.Random

/**
 * 离线 / 无 API Key 时使用的本地语料库。
 * 按场景、天气、健康、课表、倒数日、时段分池存放，由 LocalBlessingComposer 组合，
 * 保证断网时也能得到结构完整、措辞多样的问候。
 */
internal object LocalBlessingData {

    val workStartOpenings = listOf(
        "{name}，开工顺利！新的一天按自己的节奏稳步推进就好。",
        "早安，{name}！先深呼吸一下，今天也按自己的步调慢慢出发。",
        "开工啦，{name}！给今天一点耐心，一件一件来就好。",
        "{name}，早上好！先把第一件小事做好，剩下的路会慢慢清晰。",
        "新的一天开始啦，{name}！愿你今天思路清爽，心里不慌。",
        "{name}，早安！今天的你不需要一开始就很厉害，先开始就很棒。",
        "开工时间到，{name}！先伸个懒腰，把注意力放回眼前这一件事。",
        "早上好，{name}！今天也请多相信自己一点，稳步向前。",
        "新的一天已上线，{name}！愿你忙而不乱，累有所得。",
        "{name}，早安！喝口温水，想好今天最重要的一件事，然后出发吧。",
        "早上好呀，{name}！昨天的疲惫就留在昨天，今天重新轻装上阵。",
        "{name}，开工快乐！愿你今天的努力都有回应，难题都有解法。"
    )

    val workEndOpenings = listOf(
        "{name}，辛苦啦，到下班时间了！把工作先放一放，好好享受属于自己的夜晚吧。",
        "下班时间到，{name}！今天已经尽力了，剩下的交给明天，今晚好好放松。",
        "{name}，收工啦！关掉工作模式，给自己留一点轻松的夜晚时光。",
        "今天的班就上到这里，{name}！伸伸肩颈，晚风会替你带走一点疲惫。",
        "{name}，辛苦一整天了！不管完成多少，愿意坚持到现在的你都很棒。",
        "下班啦，{name}！把未完成的事留在明天，今晚先好好吃顿饭。",
        "{name}，收工时间到！今天也辛苦你了，回去的路上慢一点，注意安全。",
        "工作模式关闭，{name}！今晚不用再证明什么，安心做回自己就好。",
        "又过完充实的一天，{name}！愿今晚的你有热饭、有好梦、有好心情。",
        "{name}，下班快乐！把今天的疲惫留在门外，进门只带轻松。",
        "收工啦，{name}！今天的事今天翻篇，今晚的时间只属于你自己。",
        "{name}，辛苦了！下班后的每一分钟都很珍贵，别再用焦虑填满它。"
    )

    val manualOpenings = listOf(
        "{name}，愿你此刻心情舒畅，忙中有序。",
        "{name}，停下来歇一口气吧，此刻的你已经做得很好。",
        "嗨，{name}，给现在的自己一个微笑，慢慢来，一切都在变好。",
        "{name}，不管此刻在忙什么，都别忘了抬头看看窗外，放松一下眼睛。",
        "{name}，此刻的你值得一句肯定：能走到这里，已经很不容易了。",
        "嗨，{name}！给自己两分钟，喝口水，缓一缓，再继续也不迟。",
        "{name}，愿你今天的每一份认真，都被温柔以待。",
        "{name}，忙的时候记得呼吸，累的时候记得停一停。",
        "给此刻的 {name} 一点掌声：你正在认真生活，这本身就很了不起。",
        "{name}，愿你有条不紊地忙，也有声有色地生活。",
        "嘿，{name}！如果今天是晴天，就晒晒心情；如果是雨天，就听听雨声。",
        "{name}，此刻的小提醒：你不需要时刻高效，偶尔松弛也很重要。",
        "{name}，生活不是赶路，偶尔停下来看看风景也没关系。",
        "愿你被今天的小事温柔对待，{name}。先照顾好自己，再谈其他。"
    )

    val morningManualOpenings = listOf(
        "早上好，{name}！新的一天刚刚开始，先给自己一个从容的微笑。",
        "{name}，早安！今天也请慢慢来，把日子过成自己喜欢的样子。"
    )

    val noonManualOpenings = listOf(
        "中午好，{name}！忙了一上午，记得好好吃饭、适当午休。",
        "{name}，午安！放下手里的活，给自己留二十分钟喘口气。"
    )

    val afternoonManualOpenings = listOf(
        "下午好，{name}！一天过半，喝口水，伸个懒腰再继续吧。",
        "{name}，下午好！累了就看看远处，别让盯着屏幕的眼睛太辛苦。"
    )

    val eveningManualOpenings = listOf(
        "晚上好，{name}！今天辛苦了，把节奏放慢一点，好好享受夜晚。",
        "{name}，晚上好！如果今天有点累，就早点洗漱休息，别硬撑。"
    )

    val nightManualOpenings = listOf(
        "夜深了，{name}！如果还醒着，记得放下手机，让眼睛和大脑都休息一下。",
        "{name}，很晚了，今天的事就到这里吧，好好睡一觉，明天再继续。"
    )

    val endings = listOf(
        "照顾好自己，其他的慢慢来。",
        "记得按时吃饭、多喝温水，愿你今天顺顺利利。",
        "别太用力，保持节奏，一切都会好起来的。",
        "愿你所念皆如愿，所行皆坦途。",
        "今天也要好好爱自己呀。",
        "有风的时候走慢一点，累的时候就歇一会儿。",
        "愿你的努力都有回响，愿你的日子常有小确幸。",
        "无论今天怎样，明天又是崭新的一页。",
        "认真生活的人，运气都不会太差。",
        "把心放宽一点，好消息正在路上。",
        "祝你今天心情明朗，眼里有光。",
        "记得给自己留一点发呆和放空的时间。",
        "愿你被世界温柔以待，也有力量温柔地对待自己。",
        "慢一点没关系，方向对了就好。"
    )

    // 天气相关（不含城市与具体温度，由组合器填充）
    val weatherRain = listOf(
        "今天{city}有雨，出门记得带伞，路上慢一点。",
        "{city}今天有雨，雨具别忘了，鞋子也可以挑双不怕水的。",
        "看天气{city}今天要下雨，尽量提前一点出门，别淋着啦。",
        "今天{city}可能下雨，包里塞把折叠伞，心里会踏实很多。"
    )

    val weatherSnow = listOf(
        "今天{city}有雪，注意保暖和防滑，路上慢慢走。",
        "{city}今天下雪啦，多穿一件，围巾手套都带上。",
        "看天气{city}有降雪，出门记得穿防滑的鞋，注意安全。"
    )

    val weatherClear = listOf(
        "今天{city}天气晴朗，课间或午休去晒晒太阳吧。",
        "{city}今天阳光不错，忙完手头的事，记得去户外走一走。",
        "今天{city}天很晴，愿你今天的心情也跟着亮堂堂的。"
    )

    val weatherCloudy = listOf(
        "今天{city}多云，气温还算温和，很适合下课散散步。",
        "{city}今天云层有点厚，但心情可以自己点亮，别被天气影响。",
        "今天{city}是阴天，光线柔和，记得给自己找点小开心。"
    )

    val weatherFog = listOf(
        "今天{city}有雾，能见度较低，出行注意安全，慢慢来。",
        "{city}今天雾气有点重，出门记得戴口罩，骑车走路都小心些。"
    )

    val weatherGeneric = listOf(
        "今天{city}{weatherShort}，出门前看一眼温度，照顾好自己。",
        "{city}今天{weatherShort}，记得根据气温添减衣物。",
        "看今天{city}的天气是{weatherShort}，愿你安排得舒服又从容。"
    )

    val coffeeTips = listOf(
        "今天已经喝了 {n} 次咖啡，记得多补充温水，晚间尽量少摄入咖啡因哦。",
        "{n} 杯咖啡下肚啦，提神归提神，别忘了白开水也要跟上。",
        "今天第 {n} 次咖啡了，傍晚之后就换成温水或淡茶吧，晚上会睡得更好。",
        "咖啡已经喝了 {n} 次，没关系的，接下来多喝几口水把节奏稳一稳。"
    )

    val coffeeOneEveningTips = listOf(
        "白天有咖啡加持，今晚早点放松休息，养好精神。",
        "今天喝了一杯咖啡，晚上就别再续杯啦，给自己留一个好睡眠。"
    )

    val vigorousTips = listOf(
        "今天完成了高强度运动，做得很棒！注意拉伸放松与电解质补充。",
        "今天的运动量很扎实，记得拉伸一下大腿和小腿，再补点水。",
        "运动完成度很高，给你点个赞！晚上让身体好好恢复一下。"
    )

    val sedentaryTips = listOf(
        "今天久坐较多（当前 {steps} 步），下班路上不妨散散步活动一下肩颈。",
        "目前才走了 {steps} 步，坐得有点久啦，起来接杯水、转一转脖子吧。",
        "今天步数还不多（{steps} 步），给自己定个小目标：起身走动五分钟。"
    )

    val stepsMidTips = listOf(
        "今天已经走了 {steps} 步，状态不错，晚点再补一小段散步就更好啦。",
        "{steps} 步达成！离今天的运动小目标已经不远了，继续保持。"
    )

    val stepsGoodTips = listOf(
        "今日步数已达 {steps} 步，活力满满！",
        "走了 {steps} 步，今天的活动量相当可观，记得放松一下小腿。",
        "步数已经来到 {steps} 步，今天的你动得真不少，给自己鼓个掌。"
    )

    val sleepTips = listOf(
        "昨晚睡眠约 {sleep} 小时略显不足，今晚争取早点入睡。",
        "昨晚只睡了 {sleep} 小时，今天中午有空的话补个 20 分钟小觉吧。",
        "睡眠 {sleep} 小时有点短，今晚把手机放远一点，早点休息。"
    )

    val sleepVeryLowTips = listOf(
        "昨晚只睡了 {sleep} 小时，今天别太勉强自己，能早睡就早点睡。",
        "睡眠不到 6 小时（{sleep}h），注意力可能会下降，重要的事慢慢做、别着急。"
    )

    val sleepGoodTips = listOf(
        "昨晚睡了 {sleep} 小时，休息得不错，今天也要保持这个作息节奏。"
    )

    val courseMorningTips = listOf(
        "今天有早八（{firstTime} {course}），早餐记得吃，别踩点冲进教室。",
        "早上第一节是 {firstTime} 的《{course}》，今晚就把书包和资料收拾好吧。"
    )

    val courseSingleTips = listOf(
        "今天只有 1 节课（{firstTime} {course}），其余时间可以好好安排复习或休息。",
        "今天课不多，只有 {firstTime} 的《{course}》，上完课给自己留点自由时间。"
    )

    val courseManyTips = listOf(
        "今天课表有点满（共 {count} 节），课间记得站起来活动一下，别一直坐着。",
        "今天有 {count} 节课要上，提前把水和文具备好，节奏放稳一点。"
    )

    val courseDefaultTips = listOf(
        "今日共有 {count} 节课（首节 {firstTime}《{course}》），别忘带好资料。",
        "今天有 {count} 节课，第一节是 {firstTime} 的《{course}》，出门前检查一下 U 盘和笔记本。"
    )

    val reminderTips = listOf(
        "今天还有 {count} 件待办要处理，第一件是 {time} 的「{title}」，一件件来就好。",
        "别忘了今天的待办：{time}「{title}」等共 {count} 项，做完一项划掉一项。"
    )

    val countdownTodayTips = listOf(
        "今天正是「{title}」的日子，祝一切顺遂圆满！",
        "就是今天！「{title}」到了，愿你从容应对，收获好结果。"
    )

    val countdownSoonTips = listOf(
        "距离「{title}」还有 {days} 天，可以开始把准备事项列个小清单啦。",
        "「{title}」进入倒计时（还有 {days} 天），别急，按计划一步步准备就好。"
    )

    val countdownMidTips = listOf(
        "距离「{title}」还有 {days} 天，期待美好如期而至。",
        "还有 {days} 天就是「{title}」了，提前把时间和安排留出来吧。"
    )

    val countdownFarTips = listOf(
        "距离「{title}」还有 {days} 天，时间还宽裕，偶尔想一想就很好。",
        "「{title}」在 {days} 天后，先把期待存起来，慢慢准备。"
    )

    val genericTips = listOf(
        "记得劳逸结合、按时喝水，祝你今天拥有好心情！",
        "忙的时候别忘记吃饭，再重要的事也排在身体后面。",
        "今天也给自己留十分钟发呆的时间，让脑子放个假。",
        "不管今天进度如何，你已经比昨天多走了一点点。",
        "累了就看看远处、活动一下肩颈，别让眼睛和腰太辛苦。",
        "愿你今天遇到的人都很友善，遇到的事都有好结果。",
        "把要做的事写下来，脑子会轻松很多，试试看吧。",
        "今天的小目标：认真吃饭，好好睡觉，对自己温柔一点。"
    )

    val waterTips = listOf(
        "忙起来也别忘了喝水，给身体补一点水分。",
        "手边的水杯见底了吗？去接一杯温水吧。"
    )
}

/**
 * 本地组合器：从语料库按上下文挑选并组合，离线时也有大量不同说法；
 * 重试（换一条）会主动避开与上一条相同的开头。
 */
object LocalBlessingComposer {

    private val seedSalt = java.util.concurrent.atomic.AtomicLong(0L)

    fun generate(ctx: BlessingContext): String {
        val previous = ctx.previousContent.trim()
        val salt = seedSalt.incrementAndGet() * 6364136223846793005L
        val rnd = Random(System.nanoTime() xor salt xor previous.hashCode().toLong())
        val openings = openingsFor(ctx)
        val shuffled = openings.shuffled(rnd)
        val ordered = if (previous.isBlank()) {
            shuffled
        } else {
            val fresh = shuffled.filterNot { opening -> previous.startsWith(opening.take(12)) }
            (fresh + shuffled).distinct()
        }

        var firstCandidate = ""
        ordered.forEachIndexed { index, opening ->
            val candidate = compose(ctx, opening, rnd)
            if (index == 0) firstCandidate = candidate
            if (previous.isBlank() || candidate.trim() != previous) return candidate
        }
        return firstCandidate
    }

    private fun fill(template: String, name: String, ctx: BlessingContext): String {
        return template
            .replace("{name}", name)
            .replace("{city}", ctx.settings.cityName)
    }

    private fun openingsFor(ctx: BlessingContext): List<String> {
        val name = ctx.settings.userName.ifBlank { "朋友" }
        val templates = when (ctx.triggerType) {
            "WORK_START" -> mergePools(LocalBlessingData.workStartOpenings, LocalBlessingExtra.workStartOpenings)
            "WORK_END" -> mergePools(LocalBlessingData.workEndOpenings, LocalBlessingExtra.workEndOpenings)
            else -> {
                val hour = LocalTime.now().hour
                val timePool = when (hour) {
                    in 5..10 -> LocalBlessingData.morningManualOpenings
                    in 11..13 -> LocalBlessingData.noonManualOpenings
                    in 14..17 -> LocalBlessingData.afternoonManualOpenings
                    in 18..22 -> LocalBlessingData.eveningManualOpenings
                    else -> LocalBlessingData.nightManualOpenings
                }
                mergePools(LocalBlessingData.manualOpenings, LocalBlessingExtra.manualOpenings, timePool)
            }
        }
        return templates.map { fill(it, name, ctx) }
    }

    private fun compose(ctx: BlessingContext, opening: String, rnd: Random): String {
        val tips = mutableListOf<String>()

        // 离线轻智能：先按规则推断今日状态，把对应策略句作为首条提醒（GENTLE 时有一定概率不追加）
        val (careMode, moodTips) = LocalMoodAnalyzer.analyze(ctx)
        if (careMode != CareMode.GENTLE || rnd.nextBoolean()) {
            tips.add(moodTips[rnd.nextInt(moodTips.size)])
        }

        weatherTip(ctx, rnd)?.let { tips.add(it) }
        coffeeTip(ctx, rnd)?.let { tips.add(it) }
        movementTip(ctx, rnd)?.let { tips.add(it) }
        sleepTip(ctx, rnd)?.let { tips.add(it) }
        courseTip(ctx, rnd)?.let { tips.add(it) }
        reminderTip(ctx, rnd)?.let { tips.add(it) }
        countdownTip(ctx, rnd)?.let { tips.add(it) }

        val selected: MutableList<String> = if (tips.size > 3) {
            // 状态策略句优先保留，其余提醒随机取 2 条，避免同次堆太多
            val rest = tips.drop(1).shuffled(rnd).take(2)
            (listOf(tips.first()) + rest).toMutableList()
        } else {
            tips.toMutableList()
        }

        if (selected.isEmpty()) {
            val genericPool = mergePools(LocalBlessingData.genericTips, LocalBlessingExtra.genericTips)
            selected.addAll(genericPool.shuffled(rnd).take(2))
        } else if (rnd.nextInt(4) == 0) {
            // 偶尔补一句喝水/放松类提醒，增加组合变化
            val waterPool = mergePools(LocalBlessingData.waterTips, LocalBlessingExtra.waterTips)
            selected.add(waterPool[rnd.nextInt(waterPool.size)])
        }

        val endingPool = mergePools(LocalBlessingData.endings, LocalBlessingExtra.endings)
        val ending = endingPool[rnd.nextInt(endingPool.size)]
        return buildString {
            append(opening)
            selected.forEach { append(it) }
            append(ending)
        }
    }

    private fun weatherTip(ctx: BlessingContext, rnd: Random): String? {
        val summary = ctx.weatherSummary
        if (summary.isBlank() || summary.contains("点击刷新")) return null
        val city = ctx.settings.cityName
        val tempC = Regex("(-?\\d+)°").find(summary)?.groupValues?.get(1)?.toIntOrNull()
        val templates = when {
            summary.contains("雷") || summary.contains("雨") ->
                mergePools(LocalBlessingData.weatherRain, LocalBlessingExtra.weatherRain)
            summary.contains("雪") ->
                mergePools(LocalBlessingData.weatherSnow, LocalBlessingExtra.weatherSnow)
            tempC != null && tempC >= 30 ->
                LocalBlessingExtra.weatherHot
            tempC != null && tempC <= 3 ->
                LocalBlessingExtra.weatherCold
            summary.contains("晴") ->
                mergePools(LocalBlessingData.weatherClear, LocalBlessingExtra.weatherClear)
            summary.contains("云") || summary.contains("阴") ->
                mergePools(LocalBlessingData.weatherCloudy, LocalBlessingExtra.weatherCloudy)
            summary.contains("雾") ->
                mergePools(LocalBlessingData.weatherFog, LocalBlessingExtra.weatherFog)
            else ->
                LocalBlessingData.weatherGeneric
        }
        val shortWeather = summary.take(16)
        return templates[rnd.nextInt(templates.size)]
            .replace("{city}", city)
            .replace("{weatherShort}", shortWeather)
    }

    private fun coffeeTip(ctx: BlessingContext, rnd: Random): String? {
        val count = ctx.todayLogs.count { it.category == "coffee" || it.title.contains("咖啡") }
        if (count >= 2) {
            val pool = mergePools(LocalBlessingData.coffeeTips, LocalBlessingExtra.coffeeTips)
            return pool[rnd.nextInt(pool.size)].replace("{n}", count.toString())
        }
        if (count == 1 && ctx.triggerType == "WORK_END") {
            val pool = mergePools(LocalBlessingData.coffeeOneEveningTips, LocalBlessingExtra.coffeeOneEveningTips)
            return pool[rnd.nextInt(pool.size)]
        }
        return null
    }

    private fun movementTip(ctx: BlessingContext, rnd: Random): String? {
        val vigorousCount = ctx.todayLogs.count { it.category == "exercise" || it.title.contains("运动") }
        val steps = ctx.health.steps
        if (vigorousCount > 0 || ctx.health.exerciseMinutes >= 30) {
            val pool = mergePools(LocalBlessingData.vigorousTips, LocalBlessingExtra.vigorousTips)
            return pool[rnd.nextInt(pool.size)]
        }
        if (steps in 1..2999 && ctx.triggerType == "WORK_END") {
            val pool = mergePools(LocalBlessingData.sedentaryTips, LocalBlessingExtra.sedentaryTips)
            return pool[rnd.nextInt(pool.size)].replace("{steps}", steps.toString())
        }
        if (steps >= 8000) {
            val pool = mergePools(LocalBlessingData.stepsGoodTips, LocalBlessingExtra.stepsGoodTips)
            return pool[rnd.nextInt(pool.size)].replace("{steps}", steps.toString())
        }
        if (steps in 5000..7999) {
            val pool = mergePools(LocalBlessingData.stepsMidTips, LocalBlessingExtra.stepsMidTips)
            return pool[rnd.nextInt(pool.size)].replace("{steps}", steps.toString())
        }
        return null
    }

    private fun sleepTip(ctx: BlessingContext, rnd: Random): String? {
        val sleep = ctx.health.sleepHours
        val sleepText = String.format("%.1f", sleep)
        if (sleep in 0.1f..5.0f) {
            val pool = mergePools(LocalBlessingData.sleepVeryLowTips, LocalBlessingExtra.sleepVeryLowTips)
            return pool[rnd.nextInt(pool.size)].replace("{sleep}", sleepText)
        }
        if (sleep in 5.1f..6.0f) {
            val pool = mergePools(LocalBlessingData.sleepTips, LocalBlessingExtra.sleepLowTips)
            return pool[rnd.nextInt(pool.size)].replace("{sleep}", sleepText)
        }
        if (sleep >= 8.0f) {
            val pool = mergePools(LocalBlessingData.sleepGoodTips, LocalBlessingExtra.sleepGoodTips)
            return pool[rnd.nextInt(pool.size)].replace("{sleep}", sleepText)
        }
        return null
    }

    private fun courseTip(ctx: BlessingContext, rnd: Random): String? {
        if (ctx.todayCourses.isEmpty() || ctx.triggerType == "WORK_END") return null
        val first = ctx.todayCourses.first()
        val firstTime = first.startTime
        val course = first.name
        val count = ctx.todayCourses.size
        val templates = when {
            count == 1 -> mergePools(LocalBlessingData.courseSingleTips, LocalBlessingExtra.courseSingleTips)
            count >= 4 -> mergePools(LocalBlessingData.courseManyTips, LocalBlessingExtra.courseManyTips)
            firstTime <= "09:00" -> mergePools(LocalBlessingData.courseMorningTips, LocalBlessingExtra.courseEarlyTips)
            else -> mergePools(LocalBlessingData.courseDefaultTips, LocalBlessingExtra.courseDefaultTips)
        }
        return templates[rnd.nextInt(templates.size)]
            .replace("{firstTime}", firstTime)
            .replace("{course}", course)
            .replace("{count}", count.toString())
    }

    private fun reminderTip(ctx: BlessingContext, rnd: Random): String? {
        if (ctx.todayReminders.isEmpty()) return null
        val first = ctx.todayReminders.first()
        val pool = mergePools(LocalBlessingData.reminderTips, LocalBlessingExtra.reminderTips)
        return pool[rnd.nextInt(pool.size)]
            .replace("{count}", ctx.todayReminders.size.toString())
            .replace("{time}", first.time)
            .replace("{title}", first.title)
    }

    private fun countdownTip(ctx: BlessingContext, rnd: Random): String? {
        val today = LocalDate.now()
        val nextCd = ctx.upcomingCountdowns.firstNotNullOfOrNull { cd ->
            val target = runCatching { LocalDate.parse(cd.targetDate) }.getOrNull()
                ?: return@firstNotNullOfOrNull null
            val diff = ChronoUnit.DAYS.between(today, target)
            if (diff in 0..30) cd.title to diff else null
        } ?: return null
        val templates = when {
            nextCd.second == 0L -> mergePools(LocalBlessingData.countdownTodayTips, LocalBlessingExtra.countdownTodayTips)
            nextCd.second <= 3L -> mergePools(LocalBlessingData.countdownSoonTips, LocalBlessingExtra.countdownSoonTips)
            nextCd.second <= 14L -> mergePools(LocalBlessingData.countdownMidTips, LocalBlessingExtra.countdownMidTips)
            else -> mergePools(LocalBlessingData.countdownFarTips, LocalBlessingExtra.countdownFarTips)
        }
        return templates[rnd.nextInt(templates.size)]
            .replace("{title}", nextCd.first)
            .replace("{days}", nextCd.second.toString())
    }
}

/**
 * 合并基础语料池与扩展语料池并按原文案去重，避免同一句在多个池中重复出现。
 * 供组合器与语料审计共用。
 */
internal fun mergePools(vararg pools: List<String>): List<String> =
    pools.flatMap { it }.distinct()


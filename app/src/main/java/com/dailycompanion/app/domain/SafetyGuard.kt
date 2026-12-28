package com.dailycompanion.app.domain

/**
 * 内容安全护栏：识别用户随手记/文本中的心理危机信号，避免继续走普通祝福模板，
 * 改为稳定给出求助渠道与陪伴文案。
 */
object SafetyGuard {

    private val crisisKeywords = listOf(
        "不想活", "活不下去", "活着没意思", "活着没有意义", "想死", "自杀", "轻生",
        "自残", "割腕", "跳楼", "结束生命", "end my life", "suicide", "kill myself",
        "没有我大家会更好", "想消失", "撑不下去了"
    )

    const val HOTLINE_NUMBER = "12356"
    const val HOTLINE_TEXT =
        "全国心理援助热线 12356（24 小时）\n学校心理健康中心 / 辅导员\n紧急情况请立即拨打 120 或 110"

    fun containsCrisisRisk(text: String): Boolean {
        if (text.isBlank()) return false
        val lower = text.lowercase()
        return crisisKeywords.any { lower.contains(it) }
    }

    fun supportMessage(userName: String): String {
        val name = userName.ifBlank { "朋友" }
        return "$name，看到你现在可能很难受，谢谢你愿意说出来。你并不孤单，也不需要一个人扛着。" +
            "请尽快联系身边信任的人，或拨打全国心理援助热线 12356（24 小时），也可以联系学校心理中心或辅导员。" +
            "如果情况紧急，请立即拨打 120 或 110。此刻最重要的，是让专业的人陪着你。"
    }
}

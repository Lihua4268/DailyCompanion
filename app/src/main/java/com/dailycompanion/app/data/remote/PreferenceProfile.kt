package com.dailycompanion.app.data.remote

import com.dailycompanion.app.data.local.BlessingHistoryEntity

data class StyleFeedbackStat(
    val style: String,
    val useful: Int,
    val disliked: Int,
    val retry: Int
) {
    val score: Int get() = useful * 2 - disliked
}

/** 由历史祝福反馈汇总出的长期偏好画像（不是模型参数，是可解释的统计记忆）。 */
data class PreferenceProfile(
    val totalBlessings: Int = 0,
    val usefulCount: Int = 0,
    val dislikedCount: Int = 0,
    val retryCount: Int = 0,
    val styleStats: List<StyleFeedbackStat> = emptyList(),
    val preferredStyle: String? = null,
    val summary: String = "暂无足够反馈，继续使用当前风格即可。"
)

object PreferenceProfileBuilder {

    fun build(history: List<BlessingHistoryEntity>): PreferenceProfile {
        if (history.isEmpty()) return PreferenceProfile()
        val useful = history.count { it.feedback == "useful" }
        val disliked = history.count { it.feedback == "disliked" }
        val retry = history.count { it.feedback == "retry" }

        val stats = history
            .filter { it.feedback in listOf("useful", "disliked", "retry") }
            .groupBy { it.style.ifBlank { "未知风格" } }
            .map { (style, list) ->
                StyleFeedbackStat(
                    style = style,
                    useful = list.count { it.feedback == "useful" },
                    disliked = list.count { it.feedback == "disliked" },
                    retry = list.count { it.feedback == "retry" }
                )
            }
            .sortedByDescending { it.score }

        val best = stats.firstOrNull { it.useful + it.disliked >= 1 && it.score > 0 }?.style
        val summary = buildString {
            append("近 ${history.size} 条祝福中，用户觉得有用 $useful 条、不像我 $disliked 条、要求换说法 $retry 条。")
            if (stats.isNotEmpty()) {
                append("各风格表现：")
                append(
                    stats.joinToString("；") { stat ->
                        "${stat.style} 有用${stat.useful}/不像我${stat.disliked}/换一条${stat.retry}"
                    }
                )
                append("。")
            }
            if (best != null) {
                append("历史反馈最认可「$best」风格，可在合适时延续这种表达。")
            } else if (disliked > useful && disliked >= 2) {
                append("用户近期对模板化表达比较敏感，请少用空泛抒情，多写具体观察和可执行的小建议。")
            } else {
                append("反馈样本还少，按当前选择的风格生成即可。")
            }
        }
        return PreferenceProfile(
            totalBlessings = history.size,
            usefulCount = useful,
            dislikedCount = disliked,
            retryCount = retry,
            styleStats = stats,
            preferredStyle = best,
            summary = summary
        )
    }
}

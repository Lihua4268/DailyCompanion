package com.dailycompanion.app.data.remote

import com.dailycompanion.app.data.local.BlessingHistoryEntity

/**
 * 把用户对历史祝福的反馈压缩成一小段可注入 Prompt 的偏好提示，实现轻量"记忆"。
 * 取值：useful 有用 / disliked 不像我 / retry 换一条。
 */
object FeedbackMemory {

    fun buildHint(recent: List<BlessingHistoryEntity>): String {
        val useful = recent.filter { it.feedback == "useful" }
        val disliked = recent.filter { it.feedback == "disliked" }
        // 只有"最新一条"被要求换说法时才追加要求，生成新祝福后自动失效
        val latest = recent.firstOrNull()
        val retried = latest?.feedback == "retry"
        val parts = mutableListOf<String>()

        if (useful.isNotEmpty()) {
            val example = useful.first().content.take(36).replace("\n", " ")
            parts.add("用户认可过 ${useful.size} 条祝福（如「$example」），请延续这种具体、真诚、不空洞的表达")
        }
        if (disliked.isNotEmpty()) {
            val examples = disliked.take(2).joinToString("」「") { it.content.take(36).replace("\n", " ") }
            parts.add("用户明确不喜欢这类表达：「$examples」，请避免类似的套话、说教口吻或句式")
        }
        if (retried) {
            val previous = latest?.content.orEmpty().take(80).replace("\n", " ")
            parts.add("用户要求把上一条祝福换一种说法，上一条是「$previous」；本次必须更换开头、句式和措辞，不得与上一条相同或只改一两个词")
        }
        return parts.joinToString("；")
    }
}

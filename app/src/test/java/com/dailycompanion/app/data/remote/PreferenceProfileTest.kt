package com.dailycompanion.app.data.remote

import com.dailycompanion.app.data.local.BlessingHistoryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PreferenceProfileTest {

    private fun blessing(
        id: Long = 0,
        style: String = "温暖治愈",
        feedback: String = "",
        content: String = "示例祝福内容",
        timestamp: Long = 0L
    ) = BlessingHistoryEntity(
        id = id,
        date = "2026-12-27",
        time = "09:00",
        triggerType = "MANUAL",
        content = content,
        contextSummary = "",
        isAiGenerated = true,
        feedback = feedback,
        style = style,
        timestamp = timestamp
    )

    @Test
    fun build_emptyHistoryReturnsDefaultProfile() {
        val profile = PreferenceProfileBuilder.build(emptyList())
        assertEquals(0, profile.totalBlessings)
        assertNull(profile.preferredStyle)
        assertTrue(profile.styleStats.isEmpty())
        assertTrue(profile.summary.contains("暂无"))
    }

    @Test
    fun build_ranksStylesByUsefulMinusDislikedScore() {
        val history = listOf(
            blessing(id = 5, style = "温暖治愈", feedback = "useful", content = "a", timestamp = 5),
            blessing(id = 4, style = "温暖治愈", feedback = "useful", content = "b", timestamp = 4),
            blessing(id = 3, style = "温暖治愈", feedback = "disliked", content = "c", timestamp = 3),
            blessing(id = 2, style = "元气幽默", feedback = "disliked", content = "d", timestamp = 2),
            blessing(id = 1, style = "简洁干练", feedback = "retry", content = "e", timestamp = 1),
            blessing(id = 0, style = "", feedback = "", content = "f", timestamp = 0)
        )
        val profile = PreferenceProfileBuilder.build(history)
        assertEquals(6, profile.totalBlessings)
        assertEquals(2, profile.usefulCount)
        assertEquals(2, profile.dislikedCount)
        assertEquals(1, profile.retryCount)
        assertEquals("温暖治愈", profile.preferredStyle)
        // 温暖治愈 score = 2*2 - 1 = 3，元气幽默 = -1，简洁干练 = 0
        assertEquals(listOf("温暖治愈", "简洁干练", "元气幽默"), profile.styleStats.map { it.style })
        assertEquals(3, profile.styleStats.first().score)
        assertTrue(profile.summary.contains("近 6 条祝福中"))
        assertTrue(profile.summary.contains("温暖治愈 有用2/不像我1/换一条0"))
        assertTrue(profile.summary.contains("最认可「温暖治愈」风格"))
    }

    @Test
    fun build_flagsDislikeHeavyHistory() {
        val history = listOf(
            blessing(id = 3, style = "温暖治愈", feedback = "disliked", content = "a", timestamp = 3),
            blessing(id = 2, style = "温暖治愈", feedback = "disliked", content = "b", timestamp = 2),
            blessing(id = 1, style = "温暖治愈", feedback = "useful", content = "c", timestamp = 1)
        )
        val profile = PreferenceProfileBuilder.build(history)
        // score = 2*1 - 2 = 0，没有正分风格；disliked(2) > useful(1) 且 disliked >= 2
        assertNull(profile.preferredStyle)
        assertTrue(profile.summary.contains("少用空泛抒情"))
    }

    @Test
    fun feedbackMemory_emptyWhenNoFeedback() {
        assertEquals("", FeedbackMemory.buildHint(emptyList()))
        assertEquals(
            "",
            FeedbackMemory.buildHint(listOf(blessing(feedback = ""), blessing(feedback = "")))
        )
    }

    @Test
    fun feedbackMemory_summarizesUsefulDislikedAndRetry() {
        val history = listOf(
            blessing(id = 4, feedback = "retry", content = "最新一条被要求换说法", timestamp = 4),
            blessing(id = 3, feedback = "useful", content = "这条很有用", timestamp = 3),
            blessing(id = 2, feedback = "useful", content = "这条也有用", timestamp = 2),
            blessing(id = 1, feedback = "disliked", content = "不喜欢这种说教口吻", timestamp = 1)
        )
        val hint = FeedbackMemory.buildHint(history)
        assertTrue(hint.contains("用户认可过 2 条祝福"))
        assertTrue(hint.contains("这条很有用"))
        assertTrue(hint.contains("用户明确不喜欢这类表达"))
        assertTrue(hint.contains("不喜欢这种说教口吻"))
        assertTrue(hint.contains("最新一条被要求换说法"))
        assertTrue(hint.contains("换一种说法"))
    }

    @Test
    fun feedbackMemory_retryHintOnlyForLatestItem() {
        val history = listOf(
            blessing(id = 2, feedback = "useful", content = "最新一条", timestamp = 2),
            blessing(id = 1, feedback = "retry", content = "旧的换一条记录", timestamp = 1)
        )
        val hint = FeedbackMemory.buildHint(history)
        assertFalse(hint.contains("换一种说法"))
        assertTrue(hint.contains("用户认可过 1 条祝福"))
    }
}

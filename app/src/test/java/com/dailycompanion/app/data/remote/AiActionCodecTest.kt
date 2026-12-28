package com.dailycompanion.app.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiActionCodecTest {

    @Test
    fun encodeDecode_roundTripsAndDropsBlankFields() {
        val actions = listOf(
            AiAction(
                type = AiActionCodec.TYPE_CREATE_REMINDER,
                title = "23:00 睡觉",
                date = "2026-12-27",
                time = "23:00",
                note = "今天咖啡喝多了"
            ),
            AiAction(
                type = AiActionCodec.TYPE_ADD_LOG,
                title = "喝水",
                detail = "补充水分 300ml",
                category = "water"
            )
        )
        val encoded = AiActionCodec.encode(actions)
        assertTrue(encoded.startsWith("["))
        val decoded = AiActionCodec.decode(encoded)
        assertEquals(2, decoded.size)
        assertEquals(actions[0], decoded[0])
        assertEquals(actions[1], decoded[1])
        assertEquals("", AiActionCodec.encode(emptyList()))
        assertTrue(AiActionCodec.decode("").isEmpty())
        assertTrue(AiActionCodec.decode("not-json").isEmpty())
    }

    @Test
    fun sanitize_enforcesTypeWhitelistAndRequiredFields() {
        val raw = listOf(
            AiAction(type = "delete_database", title = "删库"),
            AiAction(type = AiActionCodec.TYPE_CREATE_REMINDER, title = "  "),
            AiAction(type = AiActionCodec.TYPE_CREATE_REMINDER, title = " 早八出门 ", time = "07:10", date = "2026-12-29"),
            AiAction(type = AiActionCodec.TYPE_ADD_LOG, title = "散步"),
            AiAction(type = AiActionCodec.TYPE_ADD_COUNTDOWN, title = "考试"),
            AiAction(type = AiActionCodec.TYPE_ADD_COUNTDOWN, title = "答辩", date = "2027-01-10")
        )
        val cleaned = AiActionCodec.sanitize(raw)
        assertEquals(3, cleaned.size)
        assertEquals("早八出门", cleaned[0].title)
        assertEquals("custom", cleaned[1].category)
        assertEquals("答辩", cleaned[2].title)
        assertTrue(cleaned.none { it.type == "delete_database" })
    }

    @Test
    fun sanitize_deduplicatesAndLimitsToThree() {
        val duplicate = AiAction(
            type = AiActionCodec.TYPE_CREATE_REMINDER,
            title = "睡觉提醒",
            date = "2026-12-27",
            time = "23:00"
        )
        val many = listOf(
            duplicate,
            duplicate.copy(),
            duplicate.copy(title = "喝水提醒"),
            duplicate.copy(title = "散步提醒"),
            duplicate.copy(title = "复习提醒"),
            duplicate.copy(title = "第四个提醒")
        )
        val cleaned = AiActionCodec.sanitize(many)
        assertEquals(3, cleaned.size)
        assertEquals(listOf("睡觉提醒", "喝水提醒", "散步提醒"), cleaned.map { it.title })
        assertFalse(cleaned.map { it.title }.contains("第四个提醒"))
    }

    @Test
    fun encode_truncatesLongFieldsAndCapsAtThree() {
        val long = AiAction(
            type = AiActionCodec.TYPE_CREATE_REMINDER,
            title = "标".repeat(80),
            note = "注".repeat(150),
            date = "2026-12-27",
            time = "23:00"
        )
        val decoded = AiActionCodec.decode(AiActionCodec.encode(listOf(long, long.copy(title = "b"), long.copy(title = "c"), long.copy(title = "d"))))
        assertEquals(3, decoded.size)
        assertEquals(40, decoded[0].title.length)
        assertEquals(80, decoded[0].note.length)
    }

    @Test
    fun describe_formatsEachActionType() {
        assertEquals(
            "⏰ 新建提醒：2026-12-27 23:00 睡觉",
            AiActionCodec.describe(
                AiAction(type = AiActionCodec.TYPE_CREATE_REMINDER, title = "睡觉", date = "2026-12-27", time = "23:00")
            )
        )
        assertEquals(
            "⏰ 新建提醒：今天 23:00 睡觉",
            AiActionCodec.describe(AiAction(type = AiActionCodec.TYPE_CREATE_REMINDER, title = "睡觉", time = "23:00"))
        )
        assertEquals(
            "📝 补记一条：喝水（补充水分 300ml）",
            AiActionCodec.describe(AiAction(type = AiActionCodec.TYPE_ADD_LOG, title = "喝水", detail = "补充水分 300ml"))
        )
        assertEquals(
            "⏳ 添加倒数日：期末考试（2027-01-10）",
            AiActionCodec.describe(AiAction(type = AiActionCodec.TYPE_ADD_COUNTDOWN, title = "期末考试", date = "2027-01-10"))
        )
    }
}

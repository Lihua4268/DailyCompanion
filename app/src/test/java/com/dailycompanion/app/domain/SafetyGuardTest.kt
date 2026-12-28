package com.dailycompanion.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafetyGuardTest {

    @Test
    fun containsCrisisRisk_detectsChineseAndEnglishSignals() {
        assertTrue(SafetyGuard.containsCrisisRisk("今天真的不想活了"))
        assertTrue(SafetyGuard.containsCrisisRisk("觉得撑不下去了"))
        assertTrue(SafetyGuard.containsCrisisRisk("I want to end my life"))
        assertTrue(SafetyGuard.containsCrisisRisk("最近总想自杀"))
        assertTrue(SafetyGuard.containsCrisisRisk("有自残冲动"))
    }

    @Test
    fun containsCrisisRisk_ignoresNormalDailyText() {
        assertFalse(SafetyGuard.containsCrisisRisk(""))
        assertFalse(SafetyGuard.containsCrisisRisk("   "))
        assertFalse(SafetyGuard.containsCrisisRisk("今天有点累，想早点睡觉"))
        assertFalse(SafetyGuard.containsCrisisRisk("考试快到了有点紧张"))
        assertFalse(SafetyGuard.containsCrisisRisk("跑步累死了但是很开心"))
    }

    @Test
    fun supportMessage_includesHotlineAndUserName() {
        val msg = SafetyGuard.supportMessage("小赵")
        assertTrue(msg.contains("小赵"))
        assertTrue(msg.contains("12356"))
        assertTrue(msg.contains("120") && msg.contains("110"))
        assertTrue(msg.contains("心理"))
        assertEquals(true, SafetyGuard.HOTLINE_TEXT.contains("12356"))
        assertTrue(SafetyGuard.supportMessage("").contains("朋友"))
    }
}

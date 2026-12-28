package com.dailycompanion.app.domain

import com.dailycompanion.app.data.local.CourseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TeachingCalendarTest {

    private fun course(
        name: String = "高等数学",
        day: Int = 1,
        start: String = "08:00",
        end: String = "09:40",
        weekStart: Int = 1,
        weekEnd: Int = 16,
        weekType: String = "ALL"
    ) = CourseEntity(
        name = name,
        dayOfWeek = day,
        startTime = start,
        endTime = end,
        weekStart = weekStart,
        weekEnd = weekEnd,
        weekType = weekType
    )

    @Test
    fun normalizeStart_snapsAnyDateToThatWeeksMonday() {
        // 2026-09-09 是周三，应归一到 2026-09-07 周一
        assertEquals("2026-09-07", TeachingCalendar.normalizeStart("2026-09-09"))
        assertEquals("2026-09-07", TeachingCalendar.normalizeStart("2026-09-07"))
        // 周日应回退到同周周一
        assertEquals("2026-09-07", TeachingCalendar.normalizeStart("2026-09-13"))
        assertNull(TeachingCalendar.normalizeStart(""))
        assertNull(TeachingCalendar.normalizeStart("2026/09/07"))
    }

    @Test
    fun currentWeek_countsFromSemesterStartAndClampsToTotalWeeks() {
        val start = "2026-09-07"
        assertEquals(1, TeachingCalendar.currentWeek(start, 16, LocalDate.parse("2026-09-07")))
        assertEquals(1, TeachingCalendar.currentWeek(start, 16, LocalDate.parse("2026-09-13")))
        assertEquals(2, TeachingCalendar.currentWeek(start, 16, LocalDate.parse("2026-09-14")))
        assertEquals(16, TeachingCalendar.currentWeek(start, 16, LocalDate.parse("2026-12-28")))
        // 开学前或未设置起始日：按第 1 周处理
        assertEquals(1, TeachingCalendar.currentWeek(start, 16, LocalDate.parse("2026-09-01")))
        assertEquals(1, TeachingCalendar.currentWeek("", 16, LocalDate.parse("2026-11-01")))
    }

    @Test
    fun isActiveInWeek_respectsWeekRangeAndOddEvenType() {
        assertTrue(TeachingCalendar.isActiveInWeek(course(), 1))
        assertTrue(TeachingCalendar.isActiveInWeek(course(weekStart = 3, weekEnd = 8), 5))
        assertFalse(TeachingCalendar.isActiveInWeek(course(weekStart = 3, weekEnd = 8), 2))
        assertFalse(TeachingCalendar.isActiveInWeek(course(weekStart = 3, weekEnd = 8), 9))

        assertTrue(TeachingCalendar.isActiveInWeek(course(weekType = "ODD"), 7))
        assertFalse(TeachingCalendar.isActiveInWeek(course(weekType = "ODD"), 8))
        assertTrue(TeachingCalendar.isActiveInWeek(course(weekType = "EVEN"), 8))
        assertFalse(TeachingCalendar.isActiveInWeek(course(weekType = "EVEN"), 7))
    }

    @Test
    fun clampToGrid_cropsCourseToSevenToTwentyOneTimeline() {
        assertEquals(480 to 580, TeachingCalendar.clampToGrid("08:00", "09:40"))
        // 06:30-08:00 只保留 07:00-08:00
        assertEquals(420 to 480, TeachingCalendar.clampToGrid("06:30", "08:00"))
        // 20:30-22:00 只保留 20:30-21:00
        assertEquals(1230 to 1260, TeachingCalendar.clampToGrid("20:30", "22:00"))
        assertNull(TeachingCalendar.clampToGrid("21:30", "22:30"))
        assertNull(TeachingCalendar.clampToGrid("05:00", "06:30"))
        assertNull(TeachingCalendar.clampToGrid("10:00", "10:00"))
        assertNull(TeachingCalendar.clampToGrid("11:00", "10:00"))
    }

    @Test
    fun overlaps_detectsTimeAndTeachingWeekIntersection() {
        val a = course(name = "A", start = "08:00", end = "09:40", weekStart = 1, weekEnd = 8)
        // 时间重叠且周次有交集
        assertTrue(TeachingCalendar.overlaps(a, course(name = "B", start = "09:00", end = "10:30", weekEnd = 16)))
        // 首尾相接（09:40 开始）不算冲突
        assertFalse(TeachingCalendar.overlaps(a, course(name = "B", start = "09:40", end = "11:00")))
        // 不同天
        assertFalse(TeachingCalendar.overlaps(a, course(name = "B", day = 2, start = "08:00", end = "09:40")))
        // 周次无交集
        assertFalse(
            TeachingCalendar.overlaps(
                a,
                course(name = "B", start = "08:00", end = "09:40", weekStart = 9, weekEnd = 16)
            )
        )
        // 单周与双周永远无交集
        assertTrue(TeachingCalendar.overlaps(course(weekType = "ODD"), course(weekType = "ODD")))
        assertFalse(TeachingCalendar.overlaps(course(weekType = "ODD"), course(weekType = "EVEN")))
    }

    @Test
    fun labelsAndDuration() {
        assertEquals("1-16周", TeachingCalendar.weeksLabel(course()))
        assertEquals("1-8周单周", TeachingCalendar.weeksLabel(course(weekStart = 1, weekEnd = 8, weekType = "ODD")))
        assertEquals("2-16周双周", TeachingCalendar.weeksLabel(course(weekStart = 2, weekEnd = 16, weekType = "EVEN")))
        assertEquals("5周", TeachingCalendar.weeksLabel(course(weekStart = 5, weekEnd = 5)))
        assertEquals(100, TeachingCalendar.durationMinutes("08:00", "09:40"))
        assertEquals(0, TeachingCalendar.durationMinutes("10:00", "09:00"))
    }
}

package com.dailycompanion.app.domain

import com.dailycompanion.app.data.local.CourseEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * 教学周与课表时间轴工具。
 * 学期第 1 周从 settings.semesterStartDate 所在周的周一算起；
 * 课表网格按 07:00–21:00 的连续时间轴布局，不依赖任何学校的固定节次。
 */
object TeachingCalendar {

    const val DEFAULT_TOTAL_WEEKS = 16

    /** 课表时间轴范围：07:00–21:00。 */
    const val GRID_START_MINUTES = 7 * 60
    const val GRID_END_MINUTES = 21 * 60
    const val GRID_TOTAL_MINUTES = GRID_END_MINUTES - GRID_START_MINUTES

    fun parseStart(raw: String): LocalDate? =
        runCatching { LocalDate.parse(raw.trim()) }.getOrNull()

    /** 把任意日期归一到所在周的周一，作为第 1 周起始日。 */
    fun normalizeStart(raw: String): String? =
        parseStart(raw)
            ?.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            ?.toString()

    fun currentWeek(
        semesterStartDate: String,
        totalWeeks: Int,
        today: LocalDate = LocalDate.now()
    ): Int {
        val start = parseStart(semesterStartDate) ?: return 1
        val total = totalWeeks.coerceIn(1, 30)
        val days = ChronoUnit.DAYS.between(start, today)
        val rawWeek = Math.floorDiv(days, 7L).toInt() + 1
        return rawWeek.coerceIn(1, total)
    }

    fun weekTypeLabel(type: String): String = when (type) {
        "ODD" -> "单周"
        "EVEN" -> "双周"
        else -> ""
    }

    fun isActiveInWeek(course: CourseEntity, week: Int): Boolean {
        val start = course.weekStart.coerceAtLeast(1)
        val end = course.weekEnd.coerceAtLeast(start)
        if (week !in start..end) return false
        return when (course.weekType) {
            "ODD" -> week % 2 == 1
            "EVEN" -> week % 2 == 0
            else -> true
        }
    }

    fun weeksLabel(course: CourseEntity): String {
        val range = if (course.weekStart == course.weekEnd) {
            "${course.weekStart}周"
        } else {
            "${course.weekStart}-${course.weekEnd}周"
        }
        val suffix = weekTypeLabel(course.weekType)
        return if (suffix.isBlank()) range else "$range$suffix"
    }

    fun toMinutes(hhmm: String): Int {
        val parts = hhmm.trim().split(':')
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 8
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return h * 60 + m
    }

    /**
     * 把课程开始/结束时间裁剪到 07:00–21:00 时间轴内。
     * 返回 0 基的起止分钟（start 7*60 表示 07:00）；与时间轴无交集时返回 null。
     */
    fun clampToGrid(startTime: String, endTime: String): Pair<Int, Int>? {
        val rawStart = toMinutes(startTime)
        val rawEnd = toMinutes(endTime)
        if (rawEnd <= rawStart) return null
        val start = maxOf(rawStart, GRID_START_MINUTES)
        val end = minOf(rawEnd, GRID_END_MINUTES)
        if (end <= start) return null
        return start to end
    }

    /** 两门课程是否存在真实冲突：同一天、时间重叠且教学周有交集。 */
    fun overlaps(a: CourseEntity, b: CourseEntity): Boolean {
        if (a.dayOfWeek != b.dayOfWeek) return false
        val aStart = toMinutes(a.startTime)
        val aEnd = toMinutes(a.endTime)
        val bStart = toMinutes(b.startTime)
        val bEnd = toMinutes(b.endTime)
        if (!(aStart < bEnd && bStart < aEnd)) return false
        val low = maxOf(a.weekStart.coerceAtLeast(1), b.weekStart.coerceAtLeast(1))
        val high = minOf(a.weekEnd, b.weekEnd)
        if (low > high) return false
        for (week in low..high) {
            val aOn = when (a.weekType) {
                "ODD" -> week % 2 == 1
                "EVEN" -> week % 2 == 0
                else -> true
            }
            val bOn = when (b.weekType) {
                "ODD" -> week % 2 == 1
                "EVEN" -> week % 2 == 0
                else -> true
            }
            if (aOn && bOn) return true
        }
        return false
    }

    /** HH:mm 格式化为两位数分钟显示，用于课程详情。 */
    fun durationMinutes(startTime: String, endTime: String): Int {
        val diff = toMinutes(endTime) - toMinutes(startTime)
        return if (diff > 0) diff else 0
    }
}

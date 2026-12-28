package com.dailycompanion.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimetableImporterTest {

    @Test
    fun parseAuto_parsesSampleJsonWithWeekFields() {
        val courses = TimetableImporter.parseAuto(TimetableImporter.SAMPLE_JSON).getOrThrow()
        assertEquals(4, courses.size)

        val math = courses.first { it.name == "高等数学" }
        assertEquals(1, math.dayOfWeek)
        assertEquals("08:00", math.startTime)
        assertEquals("09:40", math.endTime)
        assertEquals("教一 201", math.location)
        assertEquals("李老师", math.teacher)
        assertEquals(1, math.weekStart)
        assertEquals(16, math.weekEnd)
        assertEquals("ALL", math.weekType)

        val english = courses.first { it.name == "大学英语" }
        assertEquals(3, english.dayOfWeek)
        assertEquals(1, english.weekStart)
        assertEquals(8, english.weekEnd)
        assertEquals("ODD", english.weekType)
    }

    @Test
    fun parseJson_supportsObjectWrapperAliasesAndWeekDefaults() {
        val raw = """
            {
              "courses": [
                {
                  "courseName": "线性代数",
                  "weekday": "2",
                  "start": "10:00",
                  "end": "11:40",
                  "room": "教二 105",
                  "note": "赵老师"
                },
                {
                  "title": "体育",
                  "dayOfWeek": "周五",
                  "startTime": "16:00",
                  "endTime": "17:30",
                  "weekStart": 3,
                  "weekEnd": 12,
                  "weekType": "双周"
                }
              ]
            }
        """.trimIndent()
        val courses = TimetableImporter.parseJson(raw)
        assertEquals(2, courses.size)

        val linear = courses[0]
        assertEquals("线性代数", linear.name)
        assertEquals(2, linear.dayOfWeek)
        assertEquals("10:00", linear.startTime)
        assertEquals("11:40", linear.endTime)
        assertEquals("教二 105", linear.location)
        assertEquals("赵老师", linear.teacher)
        assertEquals(1, linear.weekStart)
        assertEquals(16, linear.weekEnd)
        assertEquals("ALL", linear.weekType)

        val pe = courses[1]
        assertEquals("体育", pe.name)
        assertEquals(5, pe.dayOfWeek)
        assertEquals(3, pe.weekStart)
        assertEquals(12, pe.weekEnd)
        assertEquals("EVEN", pe.weekType)
    }

    @Test
    fun parseJson_clampsInvalidWeekRange() {
        val raw = """[{"name":"实验课","dayOfWeek":4,"startTime":"14:00","endTime":"15:40","weekStart":10,"weekEnd":2}]"""
        val course = TimetableImporter.parseJson(raw).single()
        assertEquals(10, course.weekStart)
        // weekEnd 必须不小于 weekStart
        assertEquals(10, course.weekEnd)
    }

    @Test
    fun parseCsv_parsesChineseDaysAndWeekColumns() {
        val raw = """
            课程名,星期,开始,结束,地点,教师,起始周,结束周,类型
            高等数学,周一,8:00,9:40,教一201,李老师,1,8,单
            大学物理,周三,14:00,15:40,理综楼302,陈老师,2,16,双周
            形势与政策,周五,19:00,20:30,大礼堂
        """.trimIndent()
        val courses = TimetableImporter.parseCsv(raw)
        assertEquals(3, courses.size)

        val math = courses[0]
        assertEquals("高等数学", math.name)
        assertEquals(1, math.dayOfWeek)
        assertEquals("08:00", math.startTime)
        assertEquals("09:40", math.endTime)
        assertEquals("教一201", math.location)
        assertEquals("李老师", math.teacher)
        assertEquals(1, math.weekStart)
        assertEquals(8, math.weekEnd)
        assertEquals("ODD", math.weekType)

        val physics = courses[1]
        assertEquals(3, physics.dayOfWeek)
        assertEquals("EVEN", physics.weekType)
        assertEquals(2, physics.weekStart)
        assertEquals(16, physics.weekEnd)

        val policy = courses[2]
        assertEquals(5, policy.dayOfWeek)
        assertEquals(1, policy.weekStart)
        assertEquals(16, policy.weekEnd)
        assertEquals("ALL", policy.weekType)
    }

    @Test
    fun parseIcs_parsesWeeklyRruleAndDeduplicates() {
        val ics = """
            BEGIN:VCALENDAR
            BEGIN:VEVENT
            SUMMARY:高等数学
            DTSTART;TZID=Asia/Shanghai:20260907T080000
            DTEND;TZID=Asia/Shanghai:20260907T094000
            LOCATION:教一201
            DESCRIPTION:李老师
            RRULE:FREQ=WEEKLY;BYDAY=MO,WE
            END:VEVENT
            BEGIN:VEVENT
            SUMMARY:高等数学
            DTSTART;TZID=Asia/Shanghai:20260909T080000
            DTEND;TZID=Asia/Shanghai:20260909T094000
            LOCATION:教一201
            DESCRIPTION:李老师
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()
        val courses = TimetableImporter.parseIcs(ics)
        // 第一个 VEVENT 展开周一、周三两节，第二个 VEVENT 与周三完全重复被去重
        assertEquals(2, courses.size)
        assertEquals(setOf(1, 3), courses.map { it.dayOfWeek }.toSet())
        courses.forEach {
            assertEquals("高等数学", it.name)
            assertEquals("08:00", it.startTime)
            assertEquals("09:40", it.endTime)
            assertEquals("教一201", it.location)
            assertEquals("李老师", it.teacher)
        }
    }

    @Test
    fun parseAuto_detectsFormatAndRejectsGarbage() {
        val ics = "BEGIN:VEVENT\nSUMMARY:只有一节\nDTSTART:20260907T080000\nDTEND:20260907T094000\nEND:VEVENT"
        assertEquals("只有一节", TimetableImporter.parseAuto(ics).getOrThrow().single().name)

        val csv = "实验课,星期二,13:30,15:05,实验楼101"
        assertEquals(2, TimetableImporter.parseAuto(csv).getOrThrow().single().dayOfWeek)

        assertTrue(TimetableImporter.parseAuto("").isFailure)
        assertTrue(TimetableImporter.parseAuto("这不是任何合法课表格式").isFailure)
    }

    @Test
    fun normalizeTime_handlesCommonInputs() {
        assertEquals("08:05", TimetableImporter.normalizeTime("8:5"))
        assertEquals("09:40", TimetableImporter.normalizeTime("9：40"))
        assertEquals("08:00", TimetableImporter.normalizeTime(""))
        assertEquals("23:59", TimetableImporter.normalizeTime("25:70"))
    }

    @Test
    fun parseDayOfWeek_handlesNumbersAndNames() {
        assertEquals(1, TimetableImporter.parseDayOfWeek("1"))
        assertEquals(7, TimetableImporter.parseDayOfWeek("7"))
        assertEquals(1, TimetableImporter.parseDayOfWeek("0"))
        assertEquals(3, TimetableImporter.parseDayOfWeek("周三"))
        assertEquals(7, TimetableImporter.parseDayOfWeek("SUN"))
        assertEquals(5, TimetableImporter.parseDayOfWeek("FRI"))
        assertEquals(1, TimetableImporter.parseDayOfWeek("unknown"))
    }

    @Test
    fun sampleJson_isValidForParseAuto() {
        assertFalse(TimetableImporter.parseAuto(TimetableImporter.SAMPLE_JSON).getOrThrow().isEmpty())
    }
}

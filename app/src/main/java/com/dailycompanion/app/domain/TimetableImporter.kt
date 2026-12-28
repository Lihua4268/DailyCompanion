package com.dailycompanion.app.domain

import com.dailycompanion.app.data.local.CourseEntity
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object TimetableImporter {

    val SAMPLE_JSON = """
[
  {
    "name": "高等数学",
    "dayOfWeek": 1,
    "startTime": "08:00",
    "endTime": "09:40",
    "location": "教一 201",
    "teacher": "李老师",
    "weekStart": 1,
    "weekEnd": 16,
    "weekType": "ALL"
  },
  {
    "name": "人工智能导论",
    "dayOfWeek": 2,
    "startTime": "10:00",
    "endTime": "11:40",
    "location": "信息楼 305",
    "teacher": "王教授",
    "weekStart": 1,
    "weekEnd": 16,
    "weekType": "ALL"
  },
  {
    "name": "大学英语",
    "dayOfWeek": 3,
    "startTime": "14:00",
    "endTime": "15:40",
    "location": "外语楼 108",
    "teacher": "张老师",
    "weekStart": 1,
    "weekEnd": 8,
    "weekType": "ODD"
  },
  {
    "name": "体育与健康",
    "dayOfWeek": 5,
    "startTime": "16:00",
    "endTime": "17:30",
    "location": "东区体育馆",
    "teacher": "陈教练",
    "weekStart": 1,
    "weekEnd": 16,
    "weekType": "ALL"
  }
]
    """.trimIndent()

    fun parseAuto(rawText: String): Result<List<CourseEntity>> = runCatching {
        val text = rawText.trim().removePrefix("\uFEFF")
        require(text.isNotBlank()) { "导入内容为空" }

        val courses = when {
            text.contains("BEGIN:VCALENDAR", ignoreCase = true) ||
                text.contains("BEGIN:VEVENT", ignoreCase = true) -> parseIcs(text)

            text.startsWith("[") || text.startsWith("{") -> parseJson(text)

            else -> parseCsv(text)
        }

        require(courses.isNotEmpty()) { "未解析到有效课程，请检查 JSON / ICS / CSV 格式" }
        courses
    }

    fun parseJson(text: String): List<CourseEntity> {
        val array = if (text.startsWith("{")) {
            val obj = JSONObject(text)
            obj.optJSONArray("courses")
                ?: obj.optJSONArray("data")
                ?: throw IllegalArgumentException("JSON 对象中需包含 courses 数组字段")
        } else {
            JSONArray(text)
        }

        val result = mutableListOf<CourseEntity>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val name = item.optString("name")
                .ifBlank { item.optString("courseName") }
                .ifBlank { item.optString("title") }
                .trim()
            if (name.isBlank()) continue

            val rawDay = item.opt("dayOfWeek") ?: item.opt("weekday") ?: item.opt("day") ?: 1
            val day = parseDayOfWeek(rawDay.toString())
            val start = normalizeTime(
                item.optString("startTime").ifBlank { item.optString("start", "08:00") }
            )
            val end = normalizeTime(
                item.optString("endTime").ifBlank { item.optString("end", "09:40") }
            )
            val location = item.optString("location")
                .ifBlank { item.optString("room") }
                .trim()
            val teacher = item.optString("teacher")
                .ifBlank { item.optString("note") }
                .trim()

            val weekStart = item.optInt("weekStart", item.optInt("startWeek", 1)).coerceIn(1, 30)
            val weekEnd = maxOf(weekStart, item.optInt("weekEnd", item.optInt("endWeek", 16)).coerceIn(1, 30))
            val weekType = normalizeWeekType(item.optString("weekType").ifBlank { item.optString("weeks") })
            result.add(
                CourseEntity(
                    name = name,
                    dayOfWeek = day,
                    startTime = start,
                    endTime = end,
                    location = location,
                    teacher = teacher,
                    weekStart = weekStart,
                    weekEnd = weekEnd,
                    weekType = weekType
                )
            )
        }
        return result
    }

    fun parseIcs(text: String): List<CourseEntity> {
        // Unfold RFC 5545 folded lines
        val unfolded = text.replace("\r\n ", "")
            .replace("\r\n\t", "")
            .replace("\n ", "")
            .replace("\n\t", "")
        val lines = unfolded.lines()

        val list = mutableListOf<CourseEntity>()
        var inEvent = false
        var summary = ""
        var location = ""
        var description = ""
        var dtStartRaw = ""
        var dtEndRaw = ""
        var rrule = ""

        for (rawLine in lines) {
            val line = rawLine.trim()
            when {
                line.equals("BEGIN:VEVENT", ignoreCase = true) -> {
                    inEvent = true
                    summary = ""
                    location = ""
                    description = ""
                    dtStartRaw = ""
                    dtEndRaw = ""
                    rrule = ""
                }

                line.equals("END:VEVENT", ignoreCase = true) && inEvent -> {
                    inEvent = false
                    if (summary.isNotBlank() && dtStartRaw.isNotBlank()) {
                        val startDt = parseIcsDateTime(dtStartRaw)
                        val endDt = parseIcsDateTime(dtEndRaw).takeIf { dtEndRaw.isNotBlank() }
                        val startStr = startDt?.format(DateTimeFormatter.ofPattern("HH:mm")) ?: "08:00"
                        val endStr = endDt?.format(DateTimeFormatter.ofPattern("HH:mm")) ?: "09:40"

                        val rruleDays = parseRruleDays(rrule)
                        val targetDays = if (rruleDays.isNotEmpty()) {
                            rruleDays
                        } else {
                            listOf(startDt?.dayOfWeek?.value ?: 1)
                        }

                        for (d in targetDays) {
                            list.add(
                                CourseEntity(
                                    name = summary,
                                    dayOfWeek = d,
                                    startTime = startStr,
                                    endTime = endStr,
                                    location = location,
                                    teacher = description.take(30)
                                )
                            )
                        }
                    }
                }

                inEvent -> {
                    val colonIdx = line.indexOf(':')
                    if (colonIdx > 0) {
                        val keyPart = line.substring(0, colonIdx).uppercase()
                        val value = line.substring(colonIdx + 1).trim()
                        val baseKey = keyPart.substringBefore(';')
                        when (baseKey) {
                            "SUMMARY" -> summary = unescapeIcs(value)
                            "LOCATION" -> location = unescapeIcs(value)
                            "DESCRIPTION" -> description = unescapeIcs(value)
                            "DTSTART" -> dtStartRaw = value
                            "DTEND" -> dtEndRaw = value
                            "RRULE" -> rrule = value
                        }
                    }
                }
            }
        }

        // Deduplicate identical weekly courses exported across multiple semester weeks
        return list.distinctBy { "${it.name}|${it.dayOfWeek}|${it.startTime}|${it.endTime}|${it.location}" }
    }

    fun parseCsv(text: String): List<CourseEntity> {
        val result = mutableListOf<CourseEntity>()
        for (rawLine in text.lines()) {
            val line = rawLine.trim()
            if (line.isBlank() || line.startsWith("#") || line.startsWith("课程")) continue
            val cols = line.split(',', '，', '\t').map { it.trim() }
            if (cols.size < 4) continue
            val name = cols[0]
            if (name.isBlank()) continue
            val day = parseDayOfWeek(cols[1])
            val start = normalizeTime(cols[2])
            val end = normalizeTime(cols[3])
            val loc = cols.getOrNull(4).orEmpty()
            val teacher = cols.getOrNull(5).orEmpty()
            val weekStart = cols.getOrNull(6)?.filter { it.isDigit() }?.toIntOrNull()?.coerceIn(1, 30) ?: 1
            val weekEnd = maxOf(
                weekStart,
                cols.getOrNull(7)?.filter { it.isDigit() }?.toIntOrNull()?.coerceIn(1, 30) ?: 16
            )
            val weekType = normalizeWeekType(cols.getOrNull(8).orEmpty())
            result.add(
                CourseEntity(
                    name = name,
                    dayOfWeek = day,
                    startTime = start,
                    endTime = end,
                    location = loc,
                    teacher = teacher,
                    weekStart = weekStart,
                    weekEnd = weekEnd,
                    weekType = weekType
                )
            )
        }
        return result
    }

    private fun parseIcsDateTime(value: String): LocalDateTime? = runCatching {
        val clean = value.trim()
        if (clean.endsWith("Z")) {
            val raw = clean.removeSuffix("Z")
            val ldtUtc = LocalDateTime.parse(raw, DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss"))
            val instant = ldtUtc.atZone(ZoneId.of("UTC")).toInstant()
            LocalDateTime.ofInstant(instant, ZoneId.systemDefault())
        } else if (clean.contains("T")) {
            val pattern = if (clean.substringAfter("T").length >= 6) {
                "yyyyMMdd'T'HHmmss"
            } else {
                "yyyyMMdd'T'HHmm"
            }
            LocalDateTime.parse(clean.take(pattern.length - 2), DateTimeFormatter.ofPattern(pattern))
        } else {
            null
        }
    }.getOrNull()

    private fun parseRruleDays(rrule: String): List<Int> {
        if (rrule.isBlank()) return emptyList()
        val byDay = rrule.split(';')
            .firstOrNull { it.startsWith("BYDAY=", ignoreCase = true) }
            ?.substringAfter('=')
            ?: return emptyList()
        return byDay.split(',').mapNotNull { token ->
            when (token.trim().takeLast(2).uppercase()) {
                "MO" -> 1
                "TU" -> 2
                "WE" -> 3
                "TH" -> 4
                "FR" -> 5
                "SA" -> 6
                "SU" -> 7
                else -> null
            }
        }
    }

    private fun unescapeIcs(v: String): String =
        v.replace("\\n", " ").replace("\\,", ",").replace("\\;", ";").trim()

    fun parseDayOfWeek(raw: String): Int {
        val s = raw.trim().uppercase()
        s.toIntOrNull()?.let { return it.coerceIn(1, 7) }
        return when {
            s.contains("一") || s == "MON" || s == "MO" -> 1
            s.contains("二") || s == "TUE" || s == "TU" -> 2
            s.contains("三") || s == "WED" || s == "WE" -> 3
            s.contains("四") || s == "THU" || s == "TH" -> 4
            s.contains("五") || s == "FRI" || s == "FR" -> 5
            s.contains("六") || s == "SAT" || s == "SA" -> 6
            s.contains("日") || s.contains("天") || s == "SUN" || s == "SU" -> 7
            else -> 1
        }
    }

    private fun normalizeWeekType(raw: String): String {
        val s = raw.trim().uppercase()
        return when {
            s.contains("ODD") || s.contains("单") -> "ODD"
            s.contains("EVEN") || s.contains("双") -> "EVEN"
            else -> "ALL"
        }
    }

    fun normalizeTime(raw: String): String {
        val parts = raw.trim().replace('：', ':').split(':')
        val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 8
        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        return String.format("%02d:%02d", h, m)
    }
}

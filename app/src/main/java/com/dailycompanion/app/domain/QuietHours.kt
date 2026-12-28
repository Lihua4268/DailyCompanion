package com.dailycompanion.app.domain

import com.dailycompanion.app.data.prefs.SettingsState
import java.time.LocalTime

/** 推送免打扰时段判断，支持跨午夜（如 22:30–07:30）。 */
object QuietHours {

    fun parseMinutes(hhmm: String): Int {
        val parts = hhmm.trim().split(':')
        val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 22
        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        return h * 60 + m
    }

    fun isQuiet(start: String, end: String, nowMinutes: Int): Boolean {
        val s = parseMinutes(start)
        val e = parseMinutes(end)
        if (s == e) return false
        return if (s < e) nowMinutes in s until e else nowMinutes >= s || nowMinutes < e
    }

    fun isQuiet(settings: SettingsState, now: LocalTime = LocalTime.now()): Boolean {
        if (!settings.quietHoursEnabled) return false
        return isQuiet(settings.quietStart, settings.quietEnd, now.hour * 60 + now.minute)
    }
}

package com.dailycompanion.app.domain

import com.dailycompanion.app.data.prefs.SettingsState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class QuietHoursTest {

    @Test
    fun isQuiet_handlesRangeAcrossMidnight() {
        // 22:30 - 07:30
        assertTrue(QuietHours.isQuiet("22:30", "07:30", 22 * 60 + 30))
        assertTrue(QuietHours.isQuiet("22:30", "07:30", 23 * 60 + 59))
        assertTrue(QuietHours.isQuiet("22:30", "07:30", 0))
        assertTrue(QuietHours.isQuiet("22:30", "07:30", 7 * 60 + 29))
        assertFalse(QuietHours.isQuiet("22:30", "07:30", 7 * 60 + 30))
        assertFalse(QuietHours.isQuiet("22:30", "07:30", 22 * 60 + 29))
        assertFalse(QuietHours.isQuiet("22:30", "07:30", 12 * 60))
    }

    @Test
    fun isQuiet_handlesSameDayRange() {
        // 09:00 - 18:00
        assertTrue(QuietHours.isQuiet("09:00", "18:00", 9 * 60))
        assertTrue(QuietHours.isQuiet("09:00", "18:00", 17 * 60 + 59))
        assertFalse(QuietHours.isQuiet("09:00", "18:00", 18 * 60))
        assertFalse(QuietHours.isQuiet("09:00", "18:00", 8 * 60 + 59))
    }

    @Test
    fun isQuiet_equalStartEndNeverQuiet() {
        assertFalse(QuietHours.isQuiet("08:00", "08:00", 8 * 60))
        assertFalse(QuietHours.isQuiet("08:00", "08:00", 12 * 60))
    }

    @Test
    fun isQuiet_respectsEnabledSwitch() {
        val disabled = SettingsState(quietHoursEnabled = false, quietStart = "22:30", quietEnd = "07:30")
        assertFalse(QuietHours.isQuiet(disabled, LocalTime.of(23, 0)))

        val enabled = SettingsState(quietHoursEnabled = true, quietStart = "22:30", quietEnd = "07:30")
        assertTrue(QuietHours.isQuiet(enabled, LocalTime.of(23, 0)))
        assertTrue(QuietHours.isQuiet(enabled, LocalTime.of(6, 0)))
        assertFalse(QuietHours.isQuiet(enabled, LocalTime.of(12, 0)))
    }

    @Test
    fun parseMinutes_toleratesMalformedInput() {
        assertTrue(QuietHours.parseMinutes("22:30") == 22 * 60 + 30)
        assertTrue(QuietHours.parseMinutes("bad") == 22 * 60)
        assertTrue(QuietHours.parseMinutes("7:5") == 7 * 60 + 5)
    }
}

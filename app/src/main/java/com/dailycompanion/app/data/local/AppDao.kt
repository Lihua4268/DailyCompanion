package com.dailycompanion.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {

    // --- Courses (Timetable) ---
    @Query("SELECT * FROM courses ORDER BY dayOfWeek ASC, startTime ASC")
    fun observeAllCourses(): Flow<List<CourseEntity>>

    @Query("SELECT * FROM courses WHERE dayOfWeek = :dayOfWeek ORDER BY startTime ASC")
    suspend fun getCoursesForDay(dayOfWeek: Int): List<CourseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCourse(course: CourseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCourses(courses: List<CourseEntity>)

    @Delete
    suspend fun deleteCourse(course: CourseEntity)

    @Query("DELETE FROM courses")
    suspend fun clearAllCourses()

    // --- Activity Logs (Coffee, Exercise, Custom...) ---
    @Query("SELECT * FROM activity_logs ORDER BY timestamp DESC")
    fun observeAllLogs(): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs WHERE date = :date ORDER BY timestamp DESC")
    suspend fun getLogsForDate(date: String): List<ActivityLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: ActivityLogEntity): Long

    @Delete
    suspend fun deleteLog(log: ActivityLogEntity)

    @Query("DELETE FROM activity_logs WHERE id = :id")
    suspend fun deleteLogById(id: Long)

    // --- Reminders ---
    @Query("SELECT * FROM reminders ORDER BY isCompleted ASC, date ASC, time ASC")
    fun observeAllReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE isEnabled = 1 AND isCompleted = 0")
    suspend fun getActiveReminders(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getReminderById(id: Long): ReminderEntity?

    @Query("SELECT * FROM reminders WHERE date = :date ORDER BY time ASC")
    suspend fun getRemindersForDate(date: String): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: ReminderEntity): Long

    @Update
    suspend fun updateReminder(reminder: ReminderEntity)

    @Delete
    suspend fun deleteReminder(reminder: ReminderEntity)

    // --- Countdowns ---
    @Query("SELECT * FROM countdowns ORDER BY isPinned DESC, targetDate ASC")
    fun observeAllCountdowns(): Flow<List<CountdownEntity>>

    @Query("SELECT * FROM countdowns ORDER BY isPinned DESC, targetDate ASC")
    suspend fun getAllCountdowns(): List<CountdownEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCountdown(countdown: CountdownEntity): Long

    @Update
    suspend fun updateCountdown(countdown: CountdownEntity)

    @Delete
    suspend fun deleteCountdown(countdown: CountdownEntity)

    // --- Blessing History ---
    @Query("SELECT * FROM blessing_history ORDER BY timestamp DESC LIMIT 50")
    fun observeRecentBlessings(): Flow<List<BlessingHistoryEntity>>

    @Query("SELECT * FROM blessing_history ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentBlessings(limit: Int): List<BlessingHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlessing(blessing: BlessingHistoryEntity): Long

    @Query("UPDATE blessing_history SET feedback = :feedback WHERE id = :id")
    suspend fun updateBlessingFeedback(id: Long, feedback: String)

    @Query("UPDATE blessing_history SET actionsJson = :actionsJson WHERE id = :id")
    suspend fun updateBlessingActions(id: Long, actionsJson: String)

    @Delete
    suspend fun deleteBlessing(blessing: BlessingHistoryEntity)

    // --- Daily Health Snapshots (for weekly insights) ---
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyHealth(health: DailyHealthEntity)

    @Query("SELECT * FROM daily_health WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC")
    suspend fun getDailyHealthBetween(startDate: String, endDate: String): List<DailyHealthEntity>

    // --- Range queries for weekly aggregation ---
    @Query("SELECT * FROM activity_logs WHERE date BETWEEN :startDate AND :endDate ORDER BY timestamp ASC")
    suspend fun getLogsBetween(startDate: String, endDate: String): List<ActivityLogEntity>

    @Query("SELECT * FROM reminders WHERE date BETWEEN :startDate AND :endDate")
    suspend fun getRemindersBetween(startDate: String, endDate: String): List<ReminderEntity>

    @Query("SELECT * FROM courses")
    suspend fun getAllCoursesOnce(): List<CourseEntity>

    // --- Weekly Insight Reports ---
    @Query("SELECT * FROM weekly_reports ORDER BY weekStart DESC LIMIT 1")
    fun observeLatestWeeklyReport(): Flow<WeeklyReportEntity?>

    @Query("SELECT * FROM weekly_reports WHERE weekStart = :weekStart LIMIT 1")
    suspend fun getWeeklyReport(weekStart: String): WeeklyReportEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWeeklyReport(report: WeeklyReportEntity)

    // --- Backup / Restore helpers ---
    @Query("SELECT * FROM reminders")
    suspend fun getAllRemindersOnce(): List<ReminderEntity>

    @Query("SELECT * FROM activity_logs")
    suspend fun getAllLogsOnce(): List<ActivityLogEntity>

    @Query("SELECT * FROM blessing_history")
    suspend fun getAllBlessingsOnce(): List<BlessingHistoryEntity>

    @Query("SELECT * FROM daily_health")
    suspend fun getAllDailyHealthOnce(): List<DailyHealthEntity>

    @Query("SELECT * FROM weekly_reports")
    suspend fun getAllWeeklyReportsOnce(): List<WeeklyReportEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLogs(logs: List<ActivityLogEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminders(items: List<ReminderEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCountdowns(items: List<CountdownEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlessings(items: List<BlessingHistoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDailyHealth(items: List<DailyHealthEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWeeklyReports(items: List<WeeklyReportEntity>)

    @Query("DELETE FROM reminders")
    suspend fun clearAllReminders()

    @Query("DELETE FROM activity_logs")
    suspend fun clearAllLogs()

    @Query("DELETE FROM countdowns")
    suspend fun clearAllCountdowns()

    @Query("DELETE FROM blessing_history")
    suspend fun clearAllBlessings()

    @Query("DELETE FROM daily_health")
    suspend fun clearAllDailyHealth()

    @Query("DELETE FROM weekly_reports")
    suspend fun clearAllWeeklyReports()
}

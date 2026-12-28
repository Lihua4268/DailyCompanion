package com.dailycompanion.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "courses")
data class CourseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val dayOfWeek: Int, // 1 (周一) .. 7 (周日)
    val startTime: String, // HH:mm
    val endTime: String,   // HH:mm
    val location: String = "",
    val teacher: String = "",
    // 上课教学周：weekStart..weekEnd（含两端），weekType = ALL 全部 / ODD 单周 / EVEN 双周
    @ColumnInfo(defaultValue = "1")
    val weekStart: Int = 1,
    @ColumnInfo(defaultValue = "16")
    val weekEnd: Int = 16,
    @ColumnInfo(defaultValue = "ALL")
    val weekType: String = "ALL"
)

@Entity(tableName = "activity_logs")
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String, // yyyy-MM-dd
    val time: String, // HH:mm
    val category: String, // coffee, exercise, water, late_night, mood, custom
    val title: String,
    val detail: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val note: String = "",
    val date: String, // yyyy-MM-dd
    val time: String, // HH:mm
    val repeatMode: String = "ONCE", // ONCE, DAILY, WEEKDAYS
    val isCompleted: Boolean = false,
    val isEnabled: Boolean = true
)

@Entity(tableName = "countdowns")
data class CountdownEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val targetDate: String, // yyyy-MM-dd
    val category: String = "重要日",
    val isPinned: Boolean = false
)

@Entity(tableName = "blessing_history")
data class BlessingHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String, // yyyy-MM-dd
    val time: String, // HH:mm
    val triggerType: String, // WORK_START, WORK_END, MANUAL
    val content: String,
    val contextSummary: String,
    val isAiGenerated: Boolean,
    val timestamp: Long = System.currentTimeMillis(),
    // 用户反馈："" 未反馈, "useful" 有用, "disliked" 不像我, "retry" 换一条
    @ColumnInfo(defaultValue = "")
    val feedback: String = "",
    // 生成时使用的语气风格（用于长期偏好画像统计）
    @ColumnInfo(defaultValue = "")
    val style: String = "",
    // 模型/本地规则给出的可执行建议（JSON 数组），用户确认后执行
    @ColumnInfo(defaultValue = "")
    val actionsJson: String = ""
)

/** 每日健康快照，用于周报与长期趋势聚合（Health Connect 或手动兜底数据）。 */
@Entity(tableName = "daily_health")
data class DailyHealthEntity(
    @PrimaryKey val date: String, // yyyy-MM-dd
    val steps: Long = 0L,
    val sleepHours: Float = 0f,
    val exerciseMinutes: Long = 0L,
    val avgHeartRate: Long = 0L,
    val sourceLabel: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0")
    val deepSleepHours: Float = 0f,
    @ColumnInfo(defaultValue = "0")
    val lightSleepHours: Float = 0f,
    @ColumnInfo(defaultValue = "0")
    val remSleepHours: Float = 0f,
    @ColumnInfo(defaultValue = "0")
    val awakeHours: Float = 0f
)

/** 每周状态洞察缓存：同一周只保留最新一份，离线也可查看。 */
@Entity(tableName = "weekly_reports")
data class WeeklyReportEntity(
    @PrimaryKey val weekStart: String, // 周一 yyyy-MM-dd
    val weekEnd: String, // 生成当日 yyyy-MM-dd
    val content: String,
    val isAiGenerated: Boolean,
    val createdAt: Long = System.currentTimeMillis()
)

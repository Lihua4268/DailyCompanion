package com.dailycompanion.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dailycompanion.app.DailyCompanionApp
import com.dailycompanion.app.data.health.HealthConnectManager
import com.dailycompanion.app.data.health.HealthDataSource
import com.dailycompanion.app.data.health.HealthSnapshot
import com.dailycompanion.app.data.local.ActivityLogEntity
import com.dailycompanion.app.data.local.BlessingHistoryEntity
import com.dailycompanion.app.data.local.CountdownEntity
import com.dailycompanion.app.data.local.CourseEntity
import com.dailycompanion.app.data.local.DailyHealthEntity
import com.dailycompanion.app.data.local.ReminderEntity
import com.dailycompanion.app.data.local.WeeklyReportEntity
import com.dailycompanion.app.data.remote.AiActionCodec
import com.dailycompanion.app.data.remote.AiBlessingService
import com.dailycompanion.app.data.remote.CityLocation
import com.dailycompanion.app.data.remote.PreferenceProfileBuilder
import com.dailycompanion.app.data.remote.WeatherService
import com.dailycompanion.app.domain.QuietHours
import com.dailycompanion.app.domain.SafetyGuard
import com.dailycompanion.app.domain.TeachingCalendar
import com.dailycompanion.app.domain.TimetableImporter
import com.dailycompanion.app.domain.WeeklyInsights
import com.dailycompanion.app.domain.WeeklyStats
import com.dailycompanion.app.scheduler.DailyPushWorker
import com.dailycompanion.app.scheduler.NotificationHelper
import com.dailycompanion.app.scheduler.WorkAlarmScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as DailyCompanionApp
    private val dao = app.database.dao()
    private val settingsRepo = app.settings

    val settings = settingsRepo.state

    val courses: StateFlow<List<CourseEntity>> = dao.observeAllCourses()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allLogs: StateFlow<List<ActivityLogEntity>> = dao.observeAllLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reminders: StateFlow<List<ReminderEntity>> = dao.observeAllReminders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val countdowns: StateFlow<List<CountdownEntity>> = dao.observeAllCountdowns()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val blessings: StateFlow<List<BlessingHistoryEntity>> = dao.observeRecentBlessings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val weeklyReport: StateFlow<WeeklyReportEntity?> = dao.observeLatestWeeklyReport()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _weeklyStats = MutableStateFlow<WeeklyStats?>(null)
    val weeklyStats: StateFlow<WeeklyStats?> = _weeklyStats.asStateFlow()

    private val _weeklyLoading = MutableStateFlow(false)
    val weeklyLoading: StateFlow<Boolean> = _weeklyLoading.asStateFlow()

    private val weeklyMutex = Mutex()

    private val _healthSnapshot = MutableStateFlow(HealthSnapshot())
    val healthSnapshot: StateFlow<HealthSnapshot> = _healthSnapshot.asStateFlow()

    private val _healthTrend = MutableStateFlow<List<DailyHealthEntity>>(emptyList())
    val healthTrend: StateFlow<List<DailyHealthEntity>> = _healthTrend.asStateFlow()

    private val _preferenceSummary = MutableStateFlow("")
    val preferenceSummary: StateFlow<String> = _preferenceSummary.asStateFlow()

    private val _safetyAlert = MutableStateFlow(false)
    val safetyAlert: StateFlow<Boolean> = _safetyAlert.asStateFlow()

    private val _citySearchResults = MutableStateFlow<List<CityLocation>>(emptyList())
    val citySearchResults: StateFlow<List<CityLocation>> = _citySearchResults.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _undoAvailable = MutableStateFlow(false)
    val undoAvailable: StateFlow<Boolean> = _undoAvailable.asStateFlow()
    private var lastUndoAction: (suspend () -> Unit)? = null

    init {
        refreshHealth()
        refreshWeather(silent = true)
        refreshPreferenceProfile()
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
        _undoAvailable.value = false
        lastUndoAction = null
    }

    private fun postMessage(msg: String, undo: (suspend () -> Unit)? = null) {
        _statusMessage.value = msg
        lastUndoAction = undo
        _undoAvailable.value = undo != null
    }

    fun undoLastAction() {
        val action = lastUndoAction ?: return
        lastUndoAction = null
        _undoAvailable.value = false
        viewModelScope.launch {
            runCatching { action() }
                .onSuccess { _statusMessage.value = "已撤销上一步操作" }
                .onFailure { _statusMessage.value = "撤销失败：${it.message}" }
        }
    }

    fun dismissSafetyAlert() {
        _safetyAlert.value = false
    }

    // --- Weather & City ---
    fun refreshWeather(silent: Boolean = false) {
        viewModelScope.launch {
            val res = WeatherService.fetchCurrentWeather(app, settings.value)
            res.onSuccess { info ->
                if (info.fromDeviceLocation) {
                    settingsRepo.updateLocation(info.cityName, info.latitude, info.longitude, true)
                }
                settingsRepo.updateCachedWeather(
                    temp = info.temperature,
                    desc = info.description,
                    detail = info.detail,
                    cityName = info.cityName
                )
                if (!silent) {
                    val located = if (info.fromDeviceLocation) "已定位到${info.cityName}，" else ""
                    postMessage("${located}已更新天气：${info.description} ${info.temperature}")
                }
            }.onFailure { err ->
                if (!silent) postMessage("天气获取失败：${err.message ?: "请检查网络"}")
            }
        }
    }

    fun searchCities(query: String) {
        if (query.isBlank()) {
            _citySearchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            WeatherService.searchCity(query)
                .onSuccess { _citySearchResults.value = it }
                .onFailure { postMessage("城市搜索失败，请直接选择常用城市") }
        }
    }

    fun selectCity(city: CityLocation, autoLocation: Boolean = false) {
        settingsRepo.updateLocation(city.name, city.latitude, city.longitude, autoLocation)
        _citySearchResults.value = emptyList()
        refreshWeather(silent = false)
    }

    fun toggleAutoLocation(enabled: Boolean) {
        val s = settings.value
        settingsRepo.updateLocation(s.cityName, s.latitude, s.longitude, enabled)
        if (enabled) refreshWeather(silent = false)
    }

    // --- Health Data & 7-day trend ---
    fun refreshHealth() {
        viewModelScope.launch {
            val s = settings.value
            val snapshot = HealthConnectManager.readTodaySnapshot(
                context = app,
                manualSteps = s.manualSteps,
                manualSleepHours = s.manualSleepHours,
                manualDate = s.manualStepsDate,
                healthSourceKey = s.healthSource
            )
            _healthSnapshot.value = snapshot

            // 落库今日健康快照（含睡眠分期），供趋势与周报聚合；无有效数据时不覆盖
            if (snapshot.steps > 0 || snapshot.sleepHours > 0f ||
                snapshot.exerciseMinutes > 0 || snapshot.avgHeartRate > 0
            ) {
                dao.upsertDailyHealth(
                    DailyHealthEntity(
                        date = LocalDate.now().toString(),
                        steps = snapshot.steps,
                        sleepHours = snapshot.sleepHours,
                        exerciseMinutes = snapshot.exerciseMinutes,
                        avgHeartRate = snapshot.avgHeartRate,
                        sourceLabel = snapshot.sourceLabel,
                        deepSleepHours = snapshot.deepSleepHours,
                        lightSleepHours = snapshot.lightSleepHours,
                        remSleepHours = snapshot.remSleepHours,
                        awakeHours = snapshot.awakeHours
                    )
                )
            }
            val today = LocalDate.now()
            _healthTrend.value = dao.getDailyHealthBetween(
                today.minusDays(6).toString(),
                today.toString()
            )
            refreshWeeklyInternal(force = false)
        }
    }

    fun updateHealthSource(sourceKey: String) {
        settingsRepo.updateHealthSource(sourceKey)
        refreshHealth()
        postMessage("健康数据源已切换为：${HealthDataSource.fromKey(sourceKey).label}")
    }

    fun updateTeachingCalendar(startDate: String, totalWeeks: Int) {
        settingsRepo.updateTeachingCalendar(startDate, totalWeeks)
        val label = if (startDate.isBlank()) "未设置开学日期" else "第1周始于 ${settings.value.semesterStartDate}"
        postMessage("教学周已设置：共 ${settings.value.totalWeeks} 周，$label")
    }

    fun updateUserName(name: String) {
        val safeName = name.trim().ifBlank { "朋友" }
        settingsRepo.updateUserName(safeName)
        postMessage("已更新称呼：$safeName")
    }

    fun saveManualHealth(steps: Int, sleepHours: Float) {
        val today = LocalDate.now().toString()
        settingsRepo.updateManualHealth(steps, sleepHours, today)
        refreshHealth()
        postMessage("已更新今日健康快照")
    }

    // --- Weekly Insight Report ---
    fun refreshWeeklyInsight() {
        if (_weeklyLoading.value) return
        viewModelScope.launch {
            _weeklyLoading.value = true
            try {
                refreshWeeklyInternal(force = true)
            } finally {
                _weeklyLoading.value = false
            }
        }
    }

    private suspend fun refreshWeeklyInternal(force: Boolean) {
        weeklyMutex.withLock {
            val today = LocalDate.now()
            val weekStart = WeeklyInsights.weekStartOf(today)
            val startStr = weekStart.toString()
            val endStr = today.toString()

            val stats = WeeklyInsights.build(
                today = today,
                health = dao.getDailyHealthBetween(startStr, endStr),
                logs = dao.getLogsBetween(startStr, endStr),
                reminders = dao.getRemindersBetween(startStr, endStr),
                courses = dao.getAllCoursesOnce(),
                countdowns = dao.getAllCountdowns(),
                blessings = dao.getRecentBlessings(50)
            )
            _weeklyStats.value = stats

            val existing = dao.getWeeklyReport(startStr)
            if (existing != null && !force) return@withLock

            val settingsNow = settings.value
            val result = AiBlessingService.generateWeeklyInsight(
                stats = stats,
                settings = settingsNow,
                userName = settingsNow.userName
            )
            dao.upsertWeeklyReport(
                WeeklyReportEntity(
                    weekStart = startStr,
                    weekEnd = endStr,
                    content = result.content,
                    isAiGenerated = result.isAiGenerated
                )
            )
            if (!QuietHours.isQuiet(settingsNow)) {
                NotificationHelper.showWeeklyReportNotification(app, startStr, result.content)
            }
            if (force) {
                val mode = if (result.isAiGenerated) "AI 驱动" else "本地规则"
                val note = result.errorNote?.let { "（$it）" } ?: ""
                postMessage("已用${mode}生成本周洞察$note")
            }
        }
    }

    // --- Long-term preference profile ---
    private fun refreshPreferenceProfile() {
        viewModelScope.launch {
            val profile = PreferenceProfileBuilder.build(dao.getRecentBlessings(200))
            _preferenceSummary.value = profile.summary
        }
    }

    // --- Blessing Feedback / AI Actions ---
    fun submitBlessingFeedback(item: BlessingHistoryEntity, feedback: String) {
        viewModelScope.launch {
            dao.updateBlessingFeedback(item.id, feedback)
            refreshPreferenceProfile()
            when (feedback) {
                "useful" -> postMessage("已记下：这条祝福对你有帮助，会写入长期偏好")
                "disliked" -> postMessage("已记下：以后少用这类表达")
                "retry" -> {
                    if (_isBusy.value) {
                        postMessage("正在生成中，请稍候再试")
                    } else {
                        triggerBlessingNow(item.triggerType, sendNotification = false)
                    }
                }
            }
        }
    }

    /** 用户确认后执行 AI 给出的动作（白名单：新建提醒 / 补记记录 / 加倒数日）。 */
    fun executeAiActions(item: BlessingHistoryEntity) {
        val actions = AiActionCodec.decode(item.actionsJson)
        if (actions.isEmpty()) return
        viewModelScope.launch {
            val today = LocalDate.now()
            val todayStr = today.toString()
            val tomorrowStr = today.plusDays(1).toString()
            var executed = 0
            actions.forEach { action ->
                when (action.type) {
                    AiActionCodec.TYPE_CREATE_REMINDER -> {
                        if (action.date != todayStr && action.date != tomorrowStr) return@forEach
                        if (!Regex("^\\d{1,2}:\\d{2}$").matches(action.time)) return@forEach
                        val entity = ReminderEntity(
                            title = action.title.take(40),
                            note = action.note.take(80),
                            date = action.date,
                            time = TimetableImporter.normalizeTime(action.time),
                            repeatMode = "ONCE"
                        )
                        val id = dao.insertReminder(entity)
                        WorkAlarmScheduler.scheduleReminder(app, entity.copy(id = id))
                        executed++
                    }

                    AiActionCodec.TYPE_ADD_LOG -> {
                        val nowTime = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
                        dao.insertLog(
                            ActivityLogEntity(
                                date = todayStr,
                                time = nowTime,
                                category = action.category.ifBlank { "custom" },
                                title = action.title.take(40),
                                detail = action.detail.take(80)
                            )
                        )
                        executed++
                    }

                    AiActionCodec.TYPE_ADD_COUNTDOWN -> {
                        val target = runCatching { LocalDate.parse(action.date) }.getOrNull()
                        if (target != null && !target.isBefore(today)) {
                            dao.insertCountdown(
                                CountdownEntity(
                                    title = action.title.take(40),
                                    targetDate = action.date,
                                    category = "重要日"
                                )
                            )
                            executed++
                        }
                    }
                }
            }
            dao.updateBlessingActions(item.id, "")
            postMessage(if (executed > 0) "已执行 $executed 条 AI 建议" else "没有可执行的有效建议")
        }
    }

    fun dismissAiActions(item: BlessingHistoryEntity) {
        viewModelScope.launch {
            dao.updateBlessingActions(item.id, "")
            postMessage("已忽略 AI 建议")
        }
    }

    // --- Work Schedule & Push ---
    fun updateWorkSchedule(startTime: String, endTime: String, enabled: Boolean) {
        settingsRepo.updateWorkSchedule(startTime, endTime, enabled)
        WorkAlarmScheduler.syncWorkAlarms(app, settings.value)
        postMessage(
            if (enabled) "已设置每日 $startTime 开工、$endTime 收工定时推送"
            else "已关闭每日上下班定时推送"
        )
    }

    fun updateAiConfig(
        userName: String,
        baseUrl: String,
        apiKey: String,
        model: String,
        style: String,
        backupBaseUrl: String = "",
        backupApiKey: String = "",
        backupModel: String = ""
    ) {
        settingsRepo.updateAiConfig(
            userName, baseUrl, apiKey, model, style,
            backupBaseUrl, backupApiKey, backupModel
        )
        postMessage("已保存 AI 接口与偏好设置")
    }

    fun updateQuietHours(enabled: Boolean, start: String, end: String) {
        settingsRepo.updateQuietHours(enabled, start, end)
        postMessage("免打扰时段已更新")
    }

    fun triggerBlessingNow(
        triggerType: String,
        sendNotification: Boolean = true,
        strictAiTest: Boolean = false
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val (saved, errNote) = DailyPushWorker.executePushFlow(
                    context = app,
                    triggerType = triggerType,
                    sendSystemNotification = sendNotification,
                    strictAiTest = strictAiTest
                )
                refreshHealth()
                refreshPreferenceProfile()
                val actionCount = AiActionCodec.decode(saved.actionsJson).size
                val actionNote = if (actionCount > 0) "，附带 $actionCount 条可执行建议" else ""
                if (errNote != null) {
                    postMessage("已生成祝福$actionNote（提示：$errNote）")
                } else {
                    val mode = if (saved.isAiGenerated) "AI 驱动" else "本地智能模板"
                    postMessage("✨ 已通过 $mode 生成并推送祝福$actionNote！")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteBlessing(item: BlessingHistoryEntity) {
        viewModelScope.launch {
            dao.deleteBlessing(item)
            postMessage("已删除一条祝福记录", undo = { dao.insertBlessing(item) })
        }
    }

    // --- Manual Activity Logs (15 quick options) ---
    fun addActivityLog(
        category: String,
        title: String,
        detail: String = "",
        date: String = LocalDate.now().toString()
    ) {
        viewModelScope.launch {
            val nowTime = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
            val insertedId = dao.insertLog(
                ActivityLogEntity(
                    date = date,
                    time = nowTime,
                    category = category,
                    title = title.trim(),
                    detail = detail.trim()
                )
            )
            if (SafetyGuard.containsCrisisRisk("$title $detail")) {
                _safetyAlert.value = true
            }
            postMessage(
                "已记录：$title ${detail.takeIf { it.isNotBlank() } ?: ""}".trim(),
                undo = { dao.deleteLogById(insertedId) }
            )
        }
    }

    fun deleteActivityLog(log: ActivityLogEntity) {
        viewModelScope.launch {
            dao.deleteLog(log)
            postMessage("已删除记录：${log.title}", undo = { dao.insertLog(log) })
        }
    }

    // --- Timetable / Courses ---
    fun addCourse(
        name: String,
        dayOfWeek: Int,
        startTime: String,
        endTime: String,
        location: String,
        teacher: String,
        weekStart: Int = 1,
        weekEnd: Int = settings.value.totalWeeks.coerceAtLeast(1),
        weekType: String = "ALL"
    ) {
        if (name.isBlank()) return
        val maxWeek = settings.value.totalWeeks.coerceAtLeast(1)
        val safeStart = weekStart.coerceIn(1, maxWeek)
        val safeEnd = weekEnd.coerceIn(safeStart, maxWeek)
        viewModelScope.launch {
            dao.insertCourse(
                CourseEntity(
                    name = name.trim(),
                    dayOfWeek = dayOfWeek.coerceIn(1, 7),
                    startTime = TimetableImporter.normalizeTime(startTime),
                    endTime = TimetableImporter.normalizeTime(endTime),
                    location = location.trim(),
                    teacher = teacher.trim(),
                    weekStart = safeStart,
                    weekEnd = safeEnd,
                    weekType = if (weekType in listOf("ODD", "EVEN")) weekType else "ALL"
                )
            )
            postMessage("已添加课程：$name")
        }
    }

    /** 编辑已有课程（保留原 id，Room REPLACE 即更新）。 */
    fun updateCourse(course: CourseEntity, weekStart: Int, weekEnd: Int, weekType: String) {
        val maxWeek = settings.value.totalWeeks.coerceAtLeast(1)
        val safeStart = weekStart.coerceIn(1, maxWeek)
        val safeEnd = weekEnd.coerceIn(safeStart, maxWeek)
        viewModelScope.launch {
            dao.insertCourse(
                course.copy(
                    name = course.name.trim(),
                    startTime = TimetableImporter.normalizeTime(course.startTime),
                    endTime = TimetableImporter.normalizeTime(course.endTime),
                    location = course.location.trim(),
                    teacher = course.teacher.trim(),
                    weekStart = safeStart,
                    weekEnd = safeEnd,
                    weekType = if (weekType in listOf("ODD", "EVEN")) weekType else "ALL"
                )
            )
            postMessage("已更新课程：${course.name}")
        }
    }

    fun deleteCourse(course: CourseEntity) {
        viewModelScope.launch {
            dao.deleteCourse(course)
            postMessage("已删除课程：${course.name}", undo = { dao.insertCourse(course) })
        }
    }

    fun clearAllCourses() {
        viewModelScope.launch {
            val backup = dao.getAllCoursesOnce()
            dao.clearAllCourses()
            postMessage("已清空全部课表", undo = { dao.insertCourses(backup) })
        }
    }

    /** 课表冲突检测：同一天、时间重叠且教学周有交集。 */
    fun findCourseConflict(candidate: CourseEntity, excludeId: Long = 0L): CourseEntity? {
        val cStart = TimetableImporter.normalizeTime(candidate.startTime)
        val cEnd = TimetableImporter.normalizeTime(candidate.endTime)
        val cStartMin = TeachingCalendar.toMinutes(cStart)
        val cEndMin = TeachingCalendar.toMinutes(cEnd)
        return courses.value.firstOrNull { other ->
            if (other.id == candidate.id || (excludeId > 0 && other.id == excludeId)) return@firstOrNull false
            if (other.dayOfWeek != candidate.dayOfWeek) return@firstOrNull false
            val oStart = TeachingCalendar.toMinutes(other.startTime)
            val oEnd = TeachingCalendar.toMinutes(other.endTime)
            val timeOverlap = cStartMin < oEnd && oStart < cEndMin
            val weekOverlap = weeksOverlap(
                candidate.weekStart, candidate.weekEnd, candidate.weekType,
                other.weekStart, other.weekEnd, other.weekType
            )
            timeOverlap && weekOverlap
        }
    }

    private fun weeksOverlap(
        s1: Int, e1: Int, t1: String,
        s2: Int, e2: Int, t2: String
    ): Boolean {
        val a1 = minOf(s1, e1).coerceAtLeast(1)
        val a2 = maxOf(s1, e1)
        val b1 = minOf(s2, e2).coerceAtLeast(1)
        val b2 = maxOf(s2, e2)
        val low = maxOf(a1, b1)
        val high = minOf(a2, b2)
        if (low > high) return false
        for (w in low..high) {
            if (weekMatches(w, t1) && weekMatches(w, t2)) return true
        }
        return false
    }

    private fun weekMatches(week: Int, type: String): Boolean = when (type) {
        "ODD" -> week % 2 == 1
        "EVEN" -> week % 2 == 0
        else -> true
    }

    fun importCoursesFromText(rawText: String, replaceExisting: Boolean = false) {
        viewModelScope.launch {
            TimetableImporter.parseAuto(rawText)
                .onSuccess { list ->
                    if (replaceExisting) dao.clearAllCourses()
                    dao.insertCourses(list)
                    postMessage("成功导入 ${list.size} 门课程！")
                }
                .onFailure { err ->
                    postMessage("课表导入失败：${err.message}")
                }
        }
    }

    fun importCoursesFromUri(uri: Uri, replaceExisting: Boolean = false) {
        viewModelScope.launch {
            val readRes = withContext(Dispatchers.IO) {
                runCatching {
                    app.contentResolver.openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        ?: throw IllegalStateException("无法读取所选文件")
                }
            }
            readRes.onSuccess { content ->
                importCoursesFromText(content, replaceExisting)
            }.onFailure { err ->
                postMessage("读取课表文件失败：${err.message}")
            }
        }
    }

    // --- Reminders ---
    fun addReminder(
        title: String,
        note: String,
        date: String,
        time: String,
        repeatMode: String
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val entity = ReminderEntity(
                title = title.trim(),
                note = note.trim(),
                date = date,
                time = TimetableImporter.normalizeTime(time),
                repeatMode = repeatMode
            )
            val newId = dao.insertReminder(entity)
            WorkAlarmScheduler.scheduleReminder(app, entity.copy(id = newId))
            postMessage("已添加提醒：$title ($date $time)")
        }
    }

    fun toggleReminderCompleted(reminder: ReminderEntity) {
        viewModelScope.launch {
            val updated = reminder.copy(isCompleted = !reminder.isCompleted)
            dao.updateReminder(updated)
            if (updated.isCompleted) {
                WorkAlarmScheduler.cancelReminder(app, updated.id)
            } else {
                WorkAlarmScheduler.scheduleReminder(app, updated)
            }
        }
    }

    fun deleteReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            WorkAlarmScheduler.cancelReminder(app, reminder.id)
            dao.deleteReminder(reminder)
            postMessage("已删除提醒：${reminder.title}", undo = {
                val id = dao.insertReminder(reminder)
                WorkAlarmScheduler.scheduleReminder(app, reminder.copy(id = id))
            })
        }
    }

    // --- Countdowns ---
    fun addCountdown(
        title: String,
        targetDate: String,
        category: String,
        isPinned: Boolean
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            dao.insertCountdown(
                CountdownEntity(
                    title = title.trim(),
                    targetDate = targetDate,
                    category = category.ifBlank { "重要日" },
                    isPinned = isPinned
                )
            )
            postMessage("已添加倒数日：$title")
        }
    }

    fun toggleCountdownPin(item: CountdownEntity) {
        viewModelScope.launch {
            dao.updateCountdown(item.copy(isPinned = !item.isPinned))
        }
    }

    fun deleteCountdown(item: CountdownEntity) {
        viewModelScope.launch {
            dao.deleteCountdown(item)
            postMessage("已删除倒数日：${item.title}", undo = { dao.insertCountdown(item) })
        }
    }

    // --- Backup / Restore (data portability) ---
    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val json = buildBackupJson().toString(2)
                    app.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                        it.write(json)
                    } ?: throw IllegalStateException("无法写入导出文件")
                }
            }
            postMessage(if (result.isSuccess) "已导出备份文件（含课表、记录、提醒、积分与健康数据）" else "导出失败：${result.exceptionOrNull()?.message}")
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val text = app.contentResolver.openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: throw IllegalStateException("无法读取备份文件")
                    restoreBackupJson(JSONObject(text))
                }
            }
            result.onSuccess { counts ->
                postMessage("备份已恢复：${counts}（API Key 不随备份迁移，请重新填写）")
                refreshHealth()
                refreshPreferenceProfile()
            }.onFailure { err ->
                postMessage("导入失败：${err.message ?: "备份文件格式不正确"}")
            }
        }
    }

    private suspend fun buildBackupJson(): JSONObject {
        val root = JSONObject()
        root.put("app", "DailyCompanion")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())
        val s = settings.value
        root.put(
            "settings",
            JSONObject().apply {
                put("userName", s.userName)
                put("workStartTime", s.workStartTime)
                put("workEndTime", s.workEndTime)
                put("workPushEnabled", s.workPushEnabled)
                put("cityName", s.cityName)
                put("latitude", s.latitude)
                put("longitude", s.longitude)
                put("autoLocationEnabled", s.autoLocationEnabled)
                put("aiStyle", s.aiStyle)
                put("healthSource", s.healthSource)
                put("semesterStartDate", s.semesterStartDate)
                put("totalWeeks", s.totalWeeks)
            }
        )
        root.put("courses", JSONArray().apply {
            dao.getAllCoursesOnce().forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("name", c.name); put("dayOfWeek", c.dayOfWeek)
                    put("startTime", c.startTime); put("endTime", c.endTime)
                    put("location", c.location); put("teacher", c.teacher)
                    put("weekStart", c.weekStart); put("weekEnd", c.weekEnd); put("weekType", c.weekType)
                })
            }
        })
        root.put("logs", JSONArray().apply {
            dao.getAllLogsOnce().forEach { l ->
                put(JSONObject().apply {
                    put("id", l.id); put("date", l.date); put("time", l.time)
                    put("category", l.category); put("title", l.title)
                    put("detail", l.detail); put("timestamp", l.timestamp)
                })
            }
        })
        root.put("reminders", JSONArray().apply {
            dao.getAllRemindersOnce().forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id); put("title", r.title); put("note", r.note)
                    put("date", r.date); put("time", r.time); put("repeatMode", r.repeatMode)
                    put("isCompleted", r.isCompleted); put("isEnabled", r.isEnabled)
                })
            }
        })
        root.put("countdowns", JSONArray().apply {
            dao.getAllCountdowns().forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("title", c.title); put("targetDate", c.targetDate)
                    put("category", c.category); put("isPinned", c.isPinned)
                })
            }
        })
        root.put("blessings", JSONArray().apply {
            dao.getAllBlessingsOnce().forEach { b ->
                put(JSONObject().apply {
                    put("id", b.id); put("date", b.date); put("time", b.time)
                    put("triggerType", b.triggerType); put("content", b.content)
                    put("contextSummary", b.contextSummary); put("isAiGenerated", b.isAiGenerated)
                    put("timestamp", b.timestamp); put("feedback", b.feedback)
                    put("style", b.style); put("actionsJson", b.actionsJson)
                })
            }
        })
        root.put("dailyHealth", JSONArray().apply {
            dao.getAllDailyHealthOnce().forEach { h ->
                put(JSONObject().apply {
                    put("date", h.date); put("steps", h.steps); put("sleepHours", h.sleepHours)
                    put("exerciseMinutes", h.exerciseMinutes); put("avgHeartRate", h.avgHeartRate)
                    put("sourceLabel", h.sourceLabel); put("updatedAt", h.updatedAt)
                    put("deepSleepHours", h.deepSleepHours); put("lightSleepHours", h.lightSleepHours)
                    put("remSleepHours", h.remSleepHours); put("awakeHours", h.awakeHours)
                })
            }
        })
        root.put("weeklyReports", JSONArray().apply {
            dao.getAllWeeklyReportsOnce().forEach { r ->
                put(JSONObject().apply {
                    put("weekStart", r.weekStart); put("weekEnd", r.weekEnd)
                    put("content", r.content); put("isAiGenerated", r.isAiGenerated); put("createdAt", r.createdAt)
                })
            }
        })
        return root
    }

    private suspend fun restoreBackupJson(root: JSONObject): String {
        val appName = root.optString("app")
        if (appName != "DailyCompanion" || root.optInt("version") <= 0) {
            throw IllegalStateException("不是时光日伴的备份文件")
        }
        root.optJSONObject("settings")?.let { s ->
            settingsRepo.restorePreferences(
                userName = s.optString("userName", "朋友"),
                workStartTime = s.optString("workStartTime", "09:00"),
                workEndTime = s.optString("workEndTime", "18:00"),
                workPushEnabled = s.optBoolean("workPushEnabled", true),
                cityName = s.optString("cityName", "北京"),
                latitude = s.optDouble("latitude", 39.9042),
                longitude = s.optDouble("longitude", 116.4074),
                autoLocationEnabled = s.optBoolean("autoLocationEnabled", true),
                aiStyle = s.optString("aiStyle", "温暖治愈"),
                healthSource = s.optString("healthSource", "health_connect"),
                semesterStartDate = s.optString("semesterStartDate", ""),
                totalWeeks = s.optInt("totalWeeks", 16)
            )
        }

        root.optJSONArray("courses")?.let { arr ->
            val list = mutableListOf<CourseEntity>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(
                    CourseEntity(
                        id = o.optLong("id", 0),
                        name = o.optString("name"),
                        dayOfWeek = o.optInt("dayOfWeek", 1),
                        startTime = o.optString("startTime", "08:00"),
                        endTime = o.optString("endTime", "09:40"),
                        location = o.optString("location"),
                        teacher = o.optString("teacher"),
                        weekStart = o.optInt("weekStart", 1),
                        weekEnd = o.optInt("weekEnd", 16),
                        weekType = o.optString("weekType", "ALL")
                    )
                )
            }
            dao.clearAllCourses()
            dao.insertCourses(list)
        }
        root.optJSONArray("logs")?.let { arr ->
            val list = mutableListOf<ActivityLogEntity>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(
                    ActivityLogEntity(
                        id = o.optLong("id", 0),
                        date = o.optString("date"),
                        time = o.optString("time", "08:00"),
                        category = o.optString("category", "custom"),
                        title = o.optString("title"),
                        detail = o.optString("detail"),
                        timestamp = o.optLong("timestamp", System.currentTimeMillis())
                    )
                )
            }
            dao.clearAllLogs()
            dao.insertLogs(list)
        }
        root.optJSONArray("reminders")?.let { arr ->
            val list = mutableListOf<ReminderEntity>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(
                    ReminderEntity(
                        id = o.optLong("id", 0),
                        title = o.optString("title"),
                        note = o.optString("note"),
                        date = o.optString("date"),
                        time = o.optString("time", "09:00"),
                        repeatMode = o.optString("repeatMode", "ONCE"),
                        isCompleted = o.optBoolean("isCompleted", false),
                        isEnabled = o.optBoolean("isEnabled", true)
                    )
                )
            }
            dao.clearAllReminders()
            dao.insertReminders(list)
        }
        root.optJSONArray("countdowns")?.let { arr ->
            val list = mutableListOf<CountdownEntity>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(
                    CountdownEntity(
                        id = o.optLong("id", 0),
                        title = o.optString("title"),
                        targetDate = o.optString("targetDate"),
                        category = o.optString("category", "重要日"),
                        isPinned = o.optBoolean("isPinned", false)
                    )
                )
            }
            dao.clearAllCountdowns()
            dao.insertCountdowns(list)
        }
        root.optJSONArray("blessings")?.let { arr ->
            val list = mutableListOf<BlessingHistoryEntity>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(
                    BlessingHistoryEntity(
                        id = o.optLong("id", 0),
                        date = o.optString("date"),
                        time = o.optString("time", "08:00"),
                        triggerType = o.optString("triggerType", "MANUAL"),
                        content = o.optString("content"),
                        contextSummary = o.optString("contextSummary"),
                        isAiGenerated = o.optBoolean("isAiGenerated", false),
                        timestamp = o.optLong("timestamp", System.currentTimeMillis()),
                        feedback = o.optString("feedback"),
                        style = o.optString("style"),
                        actionsJson = o.optString("actionsJson")
                    )
                )
            }
            dao.clearAllBlessings()
            dao.insertBlessings(list)
        }
        root.optJSONArray("dailyHealth")?.let { arr ->
            val list = mutableListOf<DailyHealthEntity>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(
                    DailyHealthEntity(
                        date = o.optString("date"),
                        steps = o.optLong("steps", 0),
                        sleepHours = o.optDouble("sleepHours", 0.0).toFloat(),
                        exerciseMinutes = o.optLong("exerciseMinutes", 0),
                        avgHeartRate = o.optLong("avgHeartRate", 0),
                        sourceLabel = o.optString("sourceLabel"),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                        deepSleepHours = o.optDouble("deepSleepHours", 0.0).toFloat(),
                        lightSleepHours = o.optDouble("lightSleepHours", 0.0).toFloat(),
                        remSleepHours = o.optDouble("remSleepHours", 0.0).toFloat(),
                        awakeHours = o.optDouble("awakeHours", 0.0).toFloat()
                    )
                )
            }
            dao.clearAllDailyHealth()
            dao.insertDailyHealth(list)
        }
        root.optJSONArray("weeklyReports")?.let { arr ->
            val list = mutableListOf<WeeklyReportEntity>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(
                    WeeklyReportEntity(
                        weekStart = o.optString("weekStart"),
                        weekEnd = o.optString("weekEnd"),
                        content = o.optString("content"),
                        isAiGenerated = o.optBoolean("isAiGenerated", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
            dao.clearAllWeeklyReports()
            dao.insertWeeklyReports(list)
        }
        // 恢复后重排上下班闹钟与提醒
        WorkAlarmScheduler.syncWorkAlarms(app, settings.value)
        runCatching { dao.getActiveReminders().forEach { WorkAlarmScheduler.scheduleReminder(app, it) } }
        return "课表 ${root.optJSONArray("courses")?.length() ?: 0} 门，" +
            "记录 ${root.optJSONArray("logs")?.length() ?: 0} 条，" +
            "提醒 ${root.optJSONArray("reminders")?.length() ?: 0} 条"
    }
}

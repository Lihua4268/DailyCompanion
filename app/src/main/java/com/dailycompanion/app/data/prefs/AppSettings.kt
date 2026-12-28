package com.dailycompanion.app.data.prefs

import android.content.Context
import com.dailycompanion.app.domain.TeachingCalendar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SettingsState(
    val userName: String = "朋友",
    val workStartTime: String = "09:00",
    val workEndTime: String = "18:00",
    val workPushEnabled: Boolean = true,
    val cityName: String = "北京",
    val latitude: Double = 39.9042,
    val longitude: Double = 116.4074,
    val autoLocationEnabled: Boolean = true,
    val cachedTemp: String = "--",
    val cachedWeatherDesc: String = "点击刷新天气",
    val cachedWeatherDetail: String = "",
    val cachedWeatherTime: Long = 0L,
    val aiBaseUrl: String = "https://api.deepseek.com/v1",
    val aiApiKey: String = "",
    val aiModel: String = "deepseek-chat",
    val aiStyle: String = "温暖治愈",
    val manualSteps: Int = 0,
    val manualSleepHours: Float = 0f,
    val manualStepsDate: String = "",
    // 健康数据来源：health_connect(自动) / huawei / xiaomi / manual
    val healthSource: String = "health_connect",
    // 教学周：第 1 周周一日期（yyyy-MM-dd，空表示未设置）与总周数
    val semesterStartDate: String = "",
    val totalWeeks: Int = 16,
    // 备用 AI 接口（主接口失败时自动切换）
    val backupBaseUrl: String = "https://dashscope.aliyuncs.com/compatible-mode/v1",
    val backupApiKey: String = "",
    val backupModel: String = "qwen-plus",
    // 推送免打扰时段（可跨午夜，如 22:30 - 07:30）
    val quietHoursEnabled: Boolean = false,
    val quietStart: String = "22:30",
    val quietEnd: String = "07:30"
)

class AppSettings(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        "daily_companion_prefs",
        Context.MODE_PRIVATE
    )

    private val _state = MutableStateFlow(loadState())
    val state: StateFlow<SettingsState> = _state.asStateFlow()

    /** 旧版本曾把 API Key 明文存在 aiApiKey 字段，读取时自动迁移为 Keystore 密文并删除明文。 */
    private fun readApiKey(): String {
        val secure = prefs.getString(KEY_AI_API_KEY_SECURE, "") ?: ""
        if (secure.isNotBlank()) return SecureStore.decrypt(secure)

        val legacy = prefs.getString(LEGACY_AI_API_KEY, "") ?: ""
        if (legacy.isBlank()) return ""

        val encrypted = SecureStore.encrypt(legacy)
        if (encrypted.isNotBlank()) {
            prefs.edit()
                .putString(KEY_AI_API_KEY_SECURE, encrypted)
                .remove(LEGACY_AI_API_KEY)
                .apply()
        }
        return legacy
    }

    private fun readSecurePreference(key: String): String {
        val secure = prefs.getString(key, "") ?: ""
        return if (secure.isBlank()) "" else SecureStore.decrypt(secure)
    }

    private fun loadState(): SettingsState {
        return SettingsState(
            userName = prefs.getString("userName", "朋友") ?: "朋友",
            workStartTime = prefs.getString("workStartTime", "09:00") ?: "09:00",
            workEndTime = prefs.getString("workEndTime", "18:00") ?: "18:00",
            workPushEnabled = prefs.getBoolean("workPushEnabled", true),
            cityName = prefs.getString("cityName", "北京") ?: "北京",
            latitude = prefs.getString("latitude", "39.9042")?.toDoubleOrNull() ?: 39.9042,
            longitude = prefs.getString("longitude", "116.4074")?.toDoubleOrNull() ?: 116.4074,
            autoLocationEnabled = prefs.getBoolean("autoLocationEnabled", true),
            cachedTemp = prefs.getString("cachedTemp", "--") ?: "--",
            cachedWeatherDesc = prefs.getString("cachedWeatherDesc", "点击刷新天气") ?: "点击刷新天气",
            cachedWeatherDetail = prefs.getString("cachedWeatherDetail", "") ?: "",
            cachedWeatherTime = prefs.getLong("cachedWeatherTime", 0L),
            aiBaseUrl = prefs.getString("aiBaseUrl", "https://api.deepseek.com/v1") ?: "https://api.deepseek.com/v1",
            aiApiKey = readApiKey(),
            aiModel = prefs.getString("aiModel", "deepseek-chat") ?: "deepseek-chat",
            aiStyle = prefs.getString("aiStyle", "温暖治愈") ?: "温暖治愈",
            manualSteps = prefs.getInt("manualSteps", 0),
            manualSleepHours = prefs.getFloat("manualSleepHours", 0f),
            manualStepsDate = prefs.getString("manualStepsDate", "") ?: "",
            healthSource = prefs.getString("healthSource", "health_connect") ?: "health_connect",
            semesterStartDate = prefs.getString("semesterStartDate", "") ?: "",
            totalWeeks = prefs.getInt("totalWeeks", 16).coerceIn(1, 30),
            backupBaseUrl = prefs.getString("backupBaseUrl", "https://dashscope.aliyuncs.com/compatible-mode/v1")
                ?: "https://dashscope.aliyuncs.com/compatible-mode/v1",
            backupApiKey = readSecurePreference(KEY_BACKUP_API_KEY_SECURE),
            backupModel = prefs.getString("backupModel", "qwen-plus") ?: "qwen-plus",
            quietHoursEnabled = prefs.getBoolean("quietHoursEnabled", false),
            quietStart = prefs.getString("quietStart", "22:30") ?: "22:30",
            quietEnd = prefs.getString("quietEnd", "07:30") ?: "07:30"
        )
    }

    fun updateWorkSchedule(startTime: String, endTime: String, enabled: Boolean) {
        prefs.edit()
            .putString("workStartTime", startTime)
            .putString("workEndTime", endTime)
            .putBoolean("workPushEnabled", enabled)
            .apply()
        _state.value = loadState()
    }

    fun updateLocation(cityName: String, lat: Double, lon: Double, autoLocation: Boolean) {
        prefs.edit()
            .putString("cityName", cityName)
            .putString("latitude", lat.toString())
            .putString("longitude", lon.toString())
            .putBoolean("autoLocationEnabled", autoLocation)
            .apply()
        _state.value = loadState()
    }

    fun updateCachedWeather(temp: String, desc: String, detail: String, cityName: String? = null) {
        val editor = prefs.edit()
            .putString("cachedTemp", temp)
            .putString("cachedWeatherDesc", desc)
            .putString("cachedWeatherDetail", detail)
            .putLong("cachedWeatherTime", System.currentTimeMillis())
        if (!cityName.isNullOrBlank()) {
            editor.putString("cityName", cityName)
        }
        editor.apply()
        _state.value = loadState()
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
        val trimmedKey = apiKey.trim()
        val secureKey = if (trimmedKey.isBlank()) "" else SecureStore.encrypt(trimmedKey)
        val trimmedBackupKey = backupApiKey.trim()
        val secureBackupKey = if (trimmedBackupKey.isBlank()) "" else SecureStore.encrypt(trimmedBackupKey)
        prefs.edit()
            .putString("userName", userName.ifBlank { "朋友" })
            .putString("aiBaseUrl", baseUrl.trim().trimEnd('/'))
            .putString(KEY_AI_API_KEY_SECURE, secureKey)
            .remove(LEGACY_AI_API_KEY)
            .putString("aiModel", model.trim().ifBlank { "deepseek-chat" })
            .putString("aiStyle", style)
            .putString("backupBaseUrl", backupBaseUrl.trim().trimEnd('/'))
            .putString(KEY_BACKUP_API_KEY_SECURE, secureBackupKey)
            .putString("backupModel", backupModel.trim().ifBlank { "qwen-plus" })
            .apply()
        _state.value = loadState()
    }

    fun updateQuietHours(enabled: Boolean, start: String, end: String) {
        prefs.edit()
            .putBoolean("quietHoursEnabled", enabled)
            .putString("quietStart", start)
            .putString("quietEnd", end)
            .apply()
        _state.value = loadState()
    }

    /** 数据恢复时写回非敏感偏好（不动 API Key）。 */
    fun restorePreferences(
        userName: String,
        workStartTime: String,
        workEndTime: String,
        workPushEnabled: Boolean,
        cityName: String,
        latitude: Double,
        longitude: Double,
        autoLocationEnabled: Boolean,
        aiStyle: String,
        healthSource: String,
        semesterStartDate: String,
        totalWeeks: Int
    ) {
        prefs.edit()
            .putString("userName", userName.ifBlank { "朋友" })
            .putString("workStartTime", workStartTime)
            .putString("workEndTime", workEndTime)
            .putBoolean("workPushEnabled", workPushEnabled)
            .putString("cityName", cityName)
            .putString("latitude", latitude.toString())
            .putString("longitude", longitude.toString())
            .putBoolean("autoLocationEnabled", autoLocationEnabled)
            .putString("aiStyle", aiStyle)
            .putString("healthSource", healthSource)
            .putString("semesterStartDate", semesterStartDate)
            .putInt("totalWeeks", totalWeeks.coerceIn(1, 30))
            .apply()
        _state.value = loadState()
    }

    fun updateTeachingCalendar(startDate: String, totalWeeks: Int) {
        val normalized = TeachingCalendar.normalizeStart(startDate) ?: ""
        prefs.edit()
            .putString("semesterStartDate", normalized)
            .putInt("totalWeeks", totalWeeks.coerceIn(1, 30))
            .apply()
        _state.value = loadState()
    }

    fun updateHealthSource(sourceKey: String) {
        prefs.edit().putString("healthSource", sourceKey).apply()
        _state.value = loadState()
    }

    fun updateUserName(name: String) {
        prefs.edit().putString("userName", name.trim().ifBlank { "朋友" }).apply()
        _state.value = loadState()
    }

    fun updateManualHealth(steps: Int, sleepHours: Float, date: String) {
        prefs.edit()
            .putInt("manualSteps", steps.coerceAtLeast(0))
            .putFloat("manualSleepHours", sleepHours.coerceIn(0f, 24f))
            .putString("manualStepsDate", date)
            .apply()
        _state.value = loadState()
    }

    private companion object {
        const val KEY_AI_API_KEY_SECURE = "aiApiKeySecure"
        const val KEY_BACKUP_API_KEY_SECURE = "backupAiApiKeySecure"
        const val LEGACY_AI_API_KEY = "aiApiKey"
    }
}

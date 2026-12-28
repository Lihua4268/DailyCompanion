package com.dailycompanion.app.data.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class HealthSdkState {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE
}

data class HealthSnapshot(
    val sdkState: HealthSdkState = HealthSdkState.UNAVAILABLE,
    val hasPermissions: Boolean = false,
    val steps: Long = 0L,
    val sleepHours: Float = 0f,
    val exerciseMinutes: Long = 0L,
    val avgHeartRate: Long = 0L,
    val sourceLabel: String = "未同步",
    // 睡眠分期（来自 Health Connect 手环/手表同步的 SleepSessionRecord.stages）
    val deepSleepHours: Float = 0f,
    val lightSleepHours: Float = 0f,
    val remSleepHours: Float = 0f,
    val awakeHours: Float = 0f
)

object HealthConnectManager {

    val PERMISSIONS = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class)
    )

    fun checkSdkState(context: Context): HealthSdkState {
        return try {
            when (HealthConnectClient.getSdkStatus(context)) {
                HealthConnectClient.SDK_AVAILABLE -> HealthSdkState.AVAILABLE
                HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthSdkState.UPDATE_REQUIRED
                else -> HealthSdkState.UNAVAILABLE
            }
        } catch (_: Exception) {
            HealthSdkState.UNAVAILABLE
        }
    }

    suspend fun hasAllPermissions(context: Context): Boolean {
        if (checkSdkState(context) != HealthSdkState.AVAILABLE) return false
        return try {
            val client = HealthConnectClient.getOrCreate(context)
            val granted = client.permissionController.getGrantedPermissions()
            granted.containsAll(PERMISSIONS)
        } catch (_: Exception) {
            false
        }
    }

    suspend fun readTodaySnapshot(
        context: Context,
        manualSteps: Int,
        manualSleepHours: Float,
        manualDate: String,
        healthSourceKey: String = HealthDataSource.AUTO.key
    ): HealthSnapshot {
        val source = HealthDataSource.fromKey(healthSourceKey)
        val todayStr = LocalDate.now().toString()
        val effectiveManualSteps = if (manualDate == todayStr) manualSteps.toLong() else 0L
        val effectiveManualSleep = if (manualDate == todayStr) manualSleepHours else 0f
        val hasManual = effectiveManualSteps > 0L || effectiveManualSleep > 0f

        val sdkState = checkSdkState(context)

        // 手动模式：完全使用用户手动录入的数据，不读取系统健康库
        if (source == HealthDataSource.MANUAL) {
            return HealthSnapshot(
                sdkState = sdkState,
                hasPermissions = false,
                steps = effectiveManualSteps,
                sleepHours = effectiveManualSleep,
                sourceLabel = if (hasManual) "手动健康记录" else "手动录入（尚未填写）"
            )
        }

        if (sdkState != HealthSdkState.AVAILABLE) {
            return HealthSnapshot(
                sdkState = sdkState,
                hasPermissions = false,
                steps = effectiveManualSteps,
                sleepHours = effectiveManualSleep,
                sourceLabel = if (hasManual) "手动健康记录" else "未安装 Health Connect"
            )
        }

        return try {
            val client = HealthConnectClient.getOrCreate(context)
            val granted = client.permissionController.getGrantedPermissions()
            val hasAnyPerm = granted.intersect(PERMISSIONS).isNotEmpty()
            if (!hasAnyPerm) {
                return HealthSnapshot(
                    sdkState = sdkState,
                    hasPermissions = false,
                    steps = effectiveManualSteps,
                    sleepHours = effectiveManualSleep,
                    sourceLabel = if (hasManual) "手动健康记录" else "待授权 Health Connect"
                )
            }

            // 华为/小米运动健康通过 Health Connect 共享数据时，按来源包名过滤，只取对应 App 的记录
            val originFilter: Set<DataOrigin> = source.dataOriginPackages
                .map { DataOrigin(it) }
                .toSet()

            val zone = ZoneId.systemDefault()
            val startOfDay = LocalDate.now().atStartOfDay(zone).toInstant()
            val now = Instant.now()

            // 1. Aggregated steps & heart rate today
            val agg = client.aggregate(
                AggregateRequest(
                    metrics = setOf(StepsRecord.COUNT_TOTAL, HeartRateRecord.BPM_AVG),
                    timeRangeFilter = TimeRangeFilter.between(startOfDay, now),
                    dataOriginFilter = originFilter
                )
            )
            val hcSteps = agg[StepsRecord.COUNT_TOTAL] ?: 0L
            val hcHeartRate = agg[HeartRateRecord.BPM_AVG] ?: 0L

            // 2. Sleep sessions in last 24 hours（含深睡/浅睡/REM/清醒分期）
            val sleepStart = now.minus(Duration.ofHours(24))
            val sleepRecords = client.readRecords(
                ReadRecordsRequest(
                    recordType = SleepSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(sleepStart, now),
                    dataOriginFilter = originFilter
                )
            ).records
            var sessionMinutes = 0L
            var deepMinutes = 0f
            var lightMinutes = 0f
            var remMinutes = 0f
            var awakeMinutes = 0f
            sleepRecords.forEach { record ->
                sessionMinutes += Duration.between(record.startTime, record.endTime).toMinutes().coerceAtLeast(0)
                record.stages.forEach { stage ->
                    val mins = Duration.between(stage.startTime, stage.endTime).toMinutes().coerceAtLeast(0).toFloat()
                    when (stage.stage) {
                        SleepSessionRecord.STAGE_TYPE_DEEP -> deepMinutes += mins
                        SleepSessionRecord.STAGE_TYPE_LIGHT -> lightMinutes += mins
                        SleepSessionRecord.STAGE_TYPE_REM -> remMinutes += mins
                        SleepSessionRecord.STAGE_TYPE_AWAKE,
                        SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED,
                        SleepSessionRecord.STAGE_TYPE_OUT_OF_BED -> awakeMinutes += mins
                        SleepSessionRecord.STAGE_TYPE_SLEEPING,
                        SleepSessionRecord.STAGE_TYPE_UNKNOWN -> lightMinutes += mins
                    }
                }
            }
            val stagedSleepMinutes = deepMinutes + lightMinutes + remMinutes
            // 有分期时总睡眠只取深睡+浅睡+REM；只有整段记录时退回会话总时长
            val hcSleepHours = if (stagedSleepMinutes > 0f) stagedSleepMinutes / 60f else sessionMinutes / 60f
            val deepSleepHours = deepMinutes / 60f
            val lightSleepHours = lightMinutes / 60f
            val remSleepHours = remMinutes / 60f
            val awakeHours = awakeMinutes / 60f

            // 3. Exercise sessions today
            val exerciseRecords = client.readRecords(
                ReadRecordsRequest(
                    recordType = ExerciseSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(startOfDay, now),
                    dataOriginFilter = originFilter
                )
            ).records
            val exerciseMins = exerciseRecords.sumOf {
                Duration.between(it.startTime, it.endTime).toMinutes().coerceAtLeast(0)
            }

            val hasVendorData = hcSteps > 0L || hcSleepHours > 0f || exerciseMins > 0L || hcHeartRate > 0L

            // 选择了华为/小米来源，但系统 Health Connect 里还没有它们同步的数据
            if (source != HealthDataSource.AUTO && !hasVendorData) {
                return HealthSnapshot(
                    sdkState = sdkState,
                    hasPermissions = granted.containsAll(PERMISSIONS),
                    steps = effectiveManualSteps,
                    sleepHours = effectiveManualSleep,
                    sourceLabel = if (hasManual) {
                        "手动健康记录（${source.label}暂无同步）"
                    } else {
                        "${source.label} · 暂无同步数据"
                    }
                )
            }

            HealthSnapshot(
                sdkState = sdkState,
                hasPermissions = granted.containsAll(PERMISSIONS),
                steps = if (hcSteps > 0) hcSteps else effectiveManualSteps,
                sleepHours = if (hcSleepHours > 0f) hcSleepHours else effectiveManualSleep,
                exerciseMinutes = exerciseMins,
                avgHeartRate = hcHeartRate,
                sourceLabel = if (source == HealthDataSource.AUTO) "Health Connect" else source.label,
                deepSleepHours = if (hcSleepHours > 0f) deepSleepHours else 0f,
                lightSleepHours = if (hcSleepHours > 0f) lightSleepHours else 0f,
                remSleepHours = if (hcSleepHours > 0f) remSleepHours else 0f,
                awakeHours = if (hcSleepHours > 0f) awakeHours else 0f
            )
        } catch (_: Exception) {
            HealthSnapshot(
                sdkState = sdkState,
                hasPermissions = false,
                steps = effectiveManualSteps,
                sleepHours = effectiveManualSleep,
                sourceLabel = "手动兜底数据"
            )
        }
    }
}

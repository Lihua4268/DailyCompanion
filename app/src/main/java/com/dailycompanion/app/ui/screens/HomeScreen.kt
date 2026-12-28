package com.dailycompanion.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dailycompanion.app.R
import com.dailycompanion.app.data.health.HealthSdkState
import com.dailycompanion.app.data.health.HealthSnapshot
import com.dailycompanion.app.data.local.ActivityLogEntity
import com.dailycompanion.app.data.local.BlessingHistoryEntity
import com.dailycompanion.app.data.local.CountdownEntity
import com.dailycompanion.app.data.local.CourseEntity
import com.dailycompanion.app.data.local.DailyHealthEntity
import com.dailycompanion.app.data.local.WeeklyReportEntity
import com.dailycompanion.app.data.prefs.SettingsState
import com.dailycompanion.app.data.remote.AiActionCodec
import com.dailycompanion.app.domain.TeachingCalendar
import com.dailycompanion.app.domain.WeeklyStats
import com.dailycompanion.app.ui.components.IosArtworkBanner
import com.dailycompanion.app.ui.components.IosCard
import com.dailycompanion.app.ui.components.IosEmptyStateCard
import com.dailycompanion.app.ui.components.TimePickerModal
import com.dailycompanion.app.ui.components.bouncyClick
import com.dailycompanion.app.ui.theme.MotionTokens
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * 「今日」首页（Apple Cupertino 视觉与弹簧微交互重构）
 * 图片数量预算：同屏严格不超过 2 张（1 张昼夜自适应天气背景头图 + 推送记录为空时最多 1 张空状态插画）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    settings: SettingsState,
    health: HealthSnapshot,
    courses: List<CourseEntity>,
    allLogs: List<ActivityLogEntity>,
    countdowns: List<CountdownEntity>,
    blessings: List<BlessingHistoryEntity>,
    healthTrend: List<DailyHealthEntity>,
    weeklyStats: WeeklyStats?,
    weeklyReport: WeeklyReportEntity?,
    isWeeklyLoading: Boolean,
    isBusy: Boolean,
    onRefreshWeather: () -> Unit,
    onOpenCitySelector: () -> Unit,
    onUpdateWorkSchedule: (String, String, Boolean) -> Unit,
    onTriggerBlessing: (String) -> Unit,
    onRequestHealthPermissions: () -> Unit,
    onSaveManualHealth: (Int, Float) -> Unit,
    onAddLog: (String, String, String) -> Unit,
    onDeleteLog: (ActivityLogEntity) -> Unit,
    onDeleteBlessing: (BlessingHistoryEntity) -> Unit,
    onFeedbackBlessing: (BlessingHistoryEntity, String) -> Unit,
    onRefreshWeeklyInsight: () -> Unit,
    onUpdateUserName: (String) -> Unit,
    onExecuteAiActions: (BlessingHistoryEntity) -> Unit,
    onDismissAiActions: (BlessingHistoryEntity) -> Unit
) {
    val today = LocalDate.now()
    val todayStr = today.toString()
    val weekdayName = today.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.CHINA)
    val isNightHero = remember {
        val h = LocalTime.now().hour
        h < 6 || h >= 18
    }

    val currentWeek = remember(settings.semesterStartDate, settings.totalWeeks) {
        TeachingCalendar.currentWeek(settings.semesterStartDate, settings.totalWeeks, today)
    }
    val todayCourses = remember(courses, today, currentWeek) {
        courses.filter {
            it.dayOfWeek == today.dayOfWeek.value && TeachingCalendar.isActiveInWeek(it, currentWeek)
        }
    }
    val todayLogs = remember(allLogs, todayStr) {
        allLogs.filter { it.date == todayStr }
    }

    var refreshSpins by remember { mutableIntStateOf(0) }
    val refreshRotation by animateFloatAsState(
        targetValue = refreshSpins * 360f,
        animationSpec = MotionTokens.defaultSpatialSpring(),
        label = "weatherRefreshSpin"
    )

    var pickingStartTime by remember { mutableStateOf(false) }
    var pickingEndTime by remember { mutableStateOf(false) }
    var showCustomLogDialog by remember { mutableStateOf(false) }
    var showManualHealthDialog by remember { mutableStateOf(false) }
    var showWaterDialog by remember { mutableStateOf(false) }
    var showNameDialog by remember { mutableStateOf(false) }
    var presetDialogCategory by remember { mutableStateOf<Pair<String, String>?>(null) }

    if (pickingStartTime) {
        TimePickerModal(
            title = "选择每日开始工作时间",
            initialTime = settings.workStartTime,
            onDismiss = { pickingStartTime = false },
            onConfirm = { newStart ->
                pickingStartTime = false
                onUpdateWorkSchedule(newStart, settings.workEndTime, settings.workPushEnabled)
            }
        )
    }

    if (pickingEndTime) {
        TimePickerModal(
            title = "选择每日结束工作时间",
            initialTime = settings.workEndTime,
            onDismiss = { pickingEndTime = false },
            onConfirm = { newEnd ->
                pickingEndTime = false
                onUpdateWorkSchedule(settings.workStartTime, newEnd, settings.workPushEnabled)
            }
        )
    }

    if (presetDialogCategory != null) {
        val (cat, label) = presetDialogCategory!!
        QuickLogDetailDialog(
            title = label,
            defaultHint = when (cat) {
                "coffee" -> "例如：冰美式 1 杯 / 拿铁"
                "exercise" -> "例如：跑步 5 公里 / 力量训练 45 分钟"
                else -> "补充备注（可选）"
            },
            onDismiss = { presetDialogCategory = null },
            onConfirm = { detail ->
                presetDialogCategory = null
                onAddLog(cat, label, detail)
            }
        )
    }

    if (showCustomLogDialog) {
        CustomLogDialog(
            onDismiss = { showCustomLogDialog = false },
            onConfirm = { title, detail ->
                showCustomLogDialog = false
                onAddLog("custom", title, detail)
            }
        )
    }

    if (showManualHealthDialog) {
        ManualHealthDialog(
            currentSteps = health.steps.toInt(),
            currentSleep = health.sleepHours,
            onDismiss = { showManualHealthDialog = false },
            onConfirm = { steps, sleep ->
                showManualHealthDialog = false
                onSaveManualHealth(steps, sleep)
            }
        )
    }

    if (showWaterDialog) {
        WaterAmountDialog(
            onDismiss = { showWaterDialog = false },
            onConfirm = { ml ->
                showWaterDialog = false
                onAddLog("water", "💧 喝水打卡", "补充水分 ${ml}ml")
            }
        )
    }

    if (showNameDialog) {
        NameDialog(
            currentName = settings.userName,
            onDismiss = { showNameDialog = false },
            onConfirm = { newName ->
                showNameDialog = false
                onUpdateUserName(newName)
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Apple Weather 风格昼夜自适应插画头部（界面第 1 张图片）
        item(key = "hero_weather") {
            IosArtworkBanner(
                imageRes = if (isNightHero) R.drawable.img_home_night else R.drawable.img_home_day,
                height = 172.dp,
                cornerRadius = 24.dp,
                scrimColors = if (isNightHero) {
                    listOf(
                        Color(0x55091026),
                        Color(0x28091026),
                        Color(0x70091026)
                    )
                } else {
                    listOf(
                        Color(0x380A2D66),
                        Color(0x180A2D66),
                        Color(0x580A2D66)
                    )
                }
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.bouncyClick(scaleDown = 0.96f) {
                                showNameDialog = true
                            }
                        ) {
                            Text(
                                text = "你好，${settings.userName}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "$todayStr · $weekdayName",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.90f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    color = Color.White.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "改称呼",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Surface(
                            color = Color.White.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.35f)),
                            modifier = Modifier.bouncyClick(scaleDown = 0.94f) {
                                onOpenCitySelector()
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Star,
                                    contentDescription = null,
                                    tint = Color(0xFFFFE082),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "${settings.cityName} · 切换",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${settings.cachedWeatherDesc}  ${settings.cachedTemp}",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            if (settings.cachedWeatherDetail.isNotBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = settings.cachedWeatherDetail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.20f),
                            border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.30f)),
                            modifier = Modifier
                                .size(38.dp)
                                .bouncyClick(scaleDown = 0.90f) {
                                    refreshSpins += 1
                                    onRefreshWeather()
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Refresh,
                                    contentDescription = "刷新天气",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .size(19.dp)
                                        .graphicsLayer { rotationZ = refreshRotation }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. 每日工作时段与实时推送卡片
        item(key = "work_schedule") {
            IosCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Notifications,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                "每日作息与关怀推送",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                if (settings.aiApiKey.isNotBlank()) "AI 驱动祝福已就绪 (${settings.aiModel})"
                                else "本地千条语料智能祝福（可在设置配置 AI）",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = settings.workPushEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateWorkSchedule(settings.workStartTime, settings.workEndTime, enabled)
                        }
                    )
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TimeSlotBox(
                        modifier = Modifier.weight(1f),
                        label = "🌅 开始工作",
                        time = settings.workStartTime,
                        onClick = { pickingStartTime = true }
                    )
                    TimeSlotBox(
                        modifier = Modifier.weight(1f),
                        label = "🌙 结束工作",
                        time = settings.workEndTime,
                        onClick = { pickingEndTime = true }
                    )
                }

                Spacer(Modifier.height(12.dp))

                Button(
                    onClick = { onTriggerBlessing("MANUAL") },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(17.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            Icons.Default.Notifications,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (isBusy) "正在为你生成专属问候…" else "立即生成并实时推送",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // 3. 置顶/近期倒数日高亮胶囊卡
        val nearestCountdowns = countdowns.mapNotNull { cd ->
            val target = runCatching { LocalDate.parse(cd.targetDate) }.getOrNull() ?: return@mapNotNull null
            val diff = ChronoUnit.DAYS.between(today, target)
            cd to diff
        }.sortedWith(
            compareByDescending<Pair<CountdownEntity, Long>> { it.first.isPinned }
                .thenBy { kotlin.math.abs(it.second) }
        )

        if (nearestCountdowns.isNotEmpty()) {
            item(key = "top_countdown") {
                val (topCd, daysDiff) = nearestCountdowns.first()
                IosCard(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "⏳ 倒数日 · ${topCd.category}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                topCd.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "目标日 ${topCd.targetDate}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = when {
                                    daysDiff > 0 -> "还有 $daysDiff 天"
                                    daysDiff == 0L -> "就是今天"
                                    else -> "已过 ${-daysDiff} 天"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        // 4. Apple Health 风格健康与睡眠分期/7天趋势卡
        item(key = "health_card") {
            IosCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = Color(0xFFFFE5E7),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Favorite,
                                    contentDescription = null,
                                    tint = Color(0xFFFF2D55),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("今日健康摘要", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "数据源：${health.sourceLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row {
                        if (health.sdkState == HealthSdkState.AVAILABLE && !health.hasPermissions) {
                            TextButton(onClick = onRequestHealthPermissions) {
                                Text("授权健康")
                            }
                        }
                        TextButton(onClick = { showManualHealthDialog = true }) {
                            Text("手动录入")
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricPill(
                        modifier = Modifier.weight(1f),
                        title = "步数",
                        value = "${health.steps} 步"
                    )
                    MetricPill(
                        modifier = Modifier.weight(1f),
                        title = "睡眠",
                        value = "${String.format(Locale.CHINA, "%.1f", health.sleepHours)} h"
                    )
                    MetricPill(
                        modifier = Modifier.weight(1f),
                        title = if (health.avgHeartRate > 0) "均心率" else "运动",
                        value = if (health.avgHeartRate > 0) "${health.avgHeartRate} bpm" else "${health.exerciseMinutes} 分钟"
                    )
                }

                if (health.sleepHours > 0f) {
                    Spacer(Modifier.height(12.dp))
                    val hasSleepStages = health.deepSleepHours > 0f ||
                        health.lightSleepHours > 0f || health.remSleepHours > 0f
                    if (hasSleepStages) {
                        SleepStageBreakdown(
                            deepHours = health.deepSleepHours,
                            lightHours = health.lightSleepHours,
                            remHours = health.remSleepHours,
                            awakeHours = health.awakeHours
                        )
                    } else {
                        Text(
                            "睡眠分期：当前仅记录总时长。佩戴手环/手表并同步至 Health Connect 后可展示深睡、浅睡、REM 与清醒结构。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (healthTrend.any { it.steps > 0 || it.sleepHours > 0f }) {
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(10.dp))
                    HealthTrendChart(trend = healthTrend)
                }
            }
        }

        // 5. 状态与习惯随手记（15 项弹性胶囊微交互）
        item(key = "quick_logs") {
            IosCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("状态与习惯随手记", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "轻触记录，自动融入今日 AI 关怀与周报",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.bouncyClick(scaleDown = 0.93f) {
                            showCustomLogDialog = true
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                "自定义",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QUICK_LOG_OPTIONS.forEach { option ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.bouncyClick(scaleDown = 0.93f) {
                                when {
                                    option.category == "water" -> showWaterDialog = true
                                    option.askDetail -> presetDialogCategory = option.category to option.title
                                    else -> onAddLog(option.category, option.title, option.defaultDetail)
                                }
                            }
                        ) {
                            Text(
                                text = option.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = todayLogs.isNotEmpty(),
                    enter = fadeIn(MotionTokens.fastEffectsSpring()) + expandVertically(MotionTokens.defaultSpatialSpring()),
                    exit = fadeOut(MotionTokens.fastEffectsSpring()) + shrinkVertically(MotionTokens.defaultSpatialSpring())
                ) {
                    Column(modifier = Modifier.padding(top = 12.dp)) {
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(8.dp))
                        todayLogs.take(6).forEach { log ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${log.time}  ${log.title}" +
                                        if (log.detail.isNotBlank()) " · ${log.detail}" else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onDeleteLog(log) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "删除",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. 今日课表速览卡
        item(key = "today_courses") {
            IosCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "📚 今日课表 ($weekdayName · 第${currentWeek}周)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (todayCourses.isNotEmpty()) {
                        Text(
                            "${todayCourses.size} 节",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (todayCourses.isEmpty()) {
                    Text(
                        "今天没有课程安排，可在底部「课表」页导入或添加课程。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    todayCourses.forEach { c ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(c.name, fontWeight = FontWeight.SemiBold)
                                    if (c.location.isNotBlank() || c.teacher.isNotBlank()) {
                                        Text(
                                            listOfNotNull(
                                                c.location.takeIf { it.isNotBlank() },
                                                c.teacher.takeIf { it.isNotBlank() }
                                            ).joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    "${c.startTime} - ${c.endTime}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // 7. 本周状态洞察卡
        item(key = "weekly_insight") {
            IosCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "📈 本周状态洞察",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (weeklyStats != null) {
                            Text(
                                "${weeklyStats.weekStart.takeLast(5)} – ${weeklyStats.weekEnd.takeLast(5)} · 周度回顾",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.bouncyClick(
                            enabled = !isWeeklyLoading,
                            scaleDown = 0.94f
                        ) {
                            onRefreshWeeklyInsight()
                        }
                    ) {
                        Text(
                            text = if (isWeeklyLoading) "生成中…" else "生成周报",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                if (weeklyStats != null) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricPill(
                            modifier = Modifier.weight(1f),
                            title = "日均步数",
                            value = if (weeklyStats.healthDays > 0) "${weeklyStats.avgSteps}" else "--"
                        )
                        MetricPill(
                            modifier = Modifier.weight(1f),
                            title = "日均睡眠",
                            value = if (weeklyStats.healthDays > 0) "${String.format(Locale.CHINA, "%.1f", weeklyStats.avgSleep)}h" else "--"
                        )
                        MetricPill(
                            modifier = Modifier.weight(1f),
                            title = "咖啡/运动",
                            value = "${weeklyStats.coffeeCount}次/${weeklyStats.totalExerciseMinutes}分"
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }

                when {
                    isWeeklyLoading && weeklyReport == null -> {
                        Text(
                            "正在整理本周数据，生成状态小结…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    weeklyReport == null -> {
                        Text(
                            "轻触右上角「生成周报」，汇总本周作息与习惯，并给出下周一条可执行小建议。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    else -> {
                        Text(
                            text = weeklyReport.content,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = (if (weeklyReport.isAiGenerated) "AI 周报" else "本地规则洞察") +
                                " · 统计至 ${weeklyReport.weekEnd.takeLast(5).replace("-", ".")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 8. 祝福与推送记录列表标题
        item(key = "blessings_header") {
            Text(
                "💌 祝福与关怀记录",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 4.dp, top = 2.dp)
            )
        }

        if (blessings.isEmpty()) {
            // 仅在无记录时展示空状态插画（全界面第 2 张图片，严格 <= 2 张）
            item(key = "blessings_empty") {
                IosEmptyStateCard(
                    imageRes = R.drawable.img_empty_spot,
                    title = "还没有关怀推送记录",
                    subtitle = "轻触上方「立即生成并实时推送」，即可体验融合天气、健康、课表与习惯的专属祝福"
                )
            }
        } else {
            items(blessings.take(10), key = { it.id }) { item ->
                IosCard(
                    modifier = Modifier.animateItem(),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val tag = when (item.triggerType) {
                            "WORK_START" -> "🌅 开工祝福"
                            "WORK_END" -> "🌙 下班关怀"
                            else -> "✨ 即时祝福"
                        }
                        val engine = if (item.isAiGenerated) "AI 生成" else "智能语料"
                        Text(
                            "$tag · $engine · ${item.date} ${item.time}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        IconButton(
                            onClick = { onDeleteBlessing(item) },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "删除",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = item.content,
                        style = MaterialTheme.typography.bodyMedium
                    )

                    if (item.contextSummary.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "上下文：${item.contextSummary}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FeedbackPill(
                            label = if (item.feedback == "useful") "👍 已觉得有用" else "👍 有用",
                            selected = item.feedback == "useful",
                            enabled = true,
                            onClick = { onFeedbackBlessing(item, "useful") }
                        )
                        FeedbackPill(
                            label = "🔁 换一条",
                            selected = item.feedback == "retry",
                            enabled = !isBusy,
                            onClick = { onFeedbackBlessing(item, "retry") }
                        )
                        FeedbackPill(
                            label = if (item.feedback == "disliked") "🙅 不像我" else "🙅 不像我",
                            selected = item.feedback == "disliked",
                            enabled = true,
                            onClick = { onFeedbackBlessing(item, "disliked") }
                        )
                    }

                    val aiActions = remember(item.actionsJson) { AiActionCodec.decode(item.actionsJson) }
                    AnimatedVisibility(
                        visible = aiActions.isNotEmpty(),
                        enter = fadeIn(MotionTokens.fastEffectsSpring()) + expandVertically(MotionTokens.defaultSpatialSpring()),
                        exit = fadeOut(MotionTokens.fastEffectsSpring()) + shrinkVertically(MotionTokens.defaultSpatialSpring())
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    "🤖 AI 建议顺手执行 ${aiActions.size} 项动作",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(Modifier.height(4.dp))
                                aiActions.forEach { action ->
                                    Text(
                                        text = "• ${AiActionCodec.describe(action)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilledTonalButton(
                                        onClick = { onExecuteAiActions(item) },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
                                    ) {
                                        Text("一键执行", style = MaterialTheme.typography.labelMedium)
                                    }
                                    TextButton(onClick = { onDismissAiActions(item) }) {
                                        Text("忽略", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedbackPill(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.bouncyClick(enabled = enabled, scaleDown = 0.93f, onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun TimeSlotBox(
    modifier: Modifier = Modifier,
    label: String,
    time: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.bouncyClick(scaleDown = 0.95f, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = time,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                "轻触修改",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MetricPill(
    modifier: Modifier = Modifier,
    title: String,
    value: String
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun QuickLogDetailDialog(
    title: String,
    defaultHint: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var detail by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("记录 $title", fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = detail,
                onValueChange = { detail = it },
                label = { Text(defaultHint) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(detail) }) {
                Text("保存记录")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

@Composable
private fun CustomLogDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("添加自定义生活数据", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("事件名称（如：喝奶茶、冥想、自习）") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = detail,
                    onValueChange = { detail = it },
                    label = { Text("补充说明（可选，如：三分糖 / 30分钟）") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (title.isNotBlank()) onConfirm(title, detail) },
                enabled = title.isNotBlank()
            ) {
                Text("添加")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun ManualHealthDialog(
    currentSteps: Int,
    currentSleep: Float,
    onDismiss: () -> Unit,
    onConfirm: (Int, Float) -> Unit
) {
    var stepsText by remember { mutableStateOf(if (currentSteps > 0) currentSteps.toString() else "") }
    var sleepText by remember { mutableStateOf(if (currentSleep > 0f) currentSleep.toString() else "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("手动更新今日健康数据", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "当手机未安装系统 Health Connect 或手环未同步时，可手动录入步数与睡眠用于 AI 分析：",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = stepsText,
                    onValueChange = { stepsText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("今日步数") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sleepText,
                    onValueChange = { sleepText = it },
                    label = { Text("昨晚睡眠时长（小时，如 7.5）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val steps = stepsText.toIntOrNull() ?: 0
                    val sleep = sleepText.toFloatOrNull() ?: 0f
                    onConfirm(steps, sleep)
                }
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun WaterAmountDialog(
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var amountText by remember { mutableStateOf("250") }
    val amount = amountText.toIntOrNull()
    val valid = amount != null && amount in 1..5000

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("💧 喝水打卡", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input ->
                        amountText = input.filter { it.isDigit() }.take(4)
                    },
                    label = { Text("饮水量（ml）") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(200, 250, 300, 500).forEach { preset ->
                        AssistChip(
                            onClick = { amountText = preset.toString() },
                            shape = RoundedCornerShape(50),
                            label = { Text("${preset}ml") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { amount?.let(onConfirm) },
                enabled = valid
            ) {
                Text("记录")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun NameDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(currentName) { mutableStateOf(currentName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("修改你的称呼", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(16) },
                    label = { Text("首页问候与祝福中使用的称呼") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "留空将恢复为「朋友」",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name.trim().ifBlank { "朋友" }) },
                enabled = true
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

private data class QuickLogOption(
    val category: String,
    val title: String,
    val defaultDetail: String = "",
    val askDetail: Boolean = false
)

private val QUICK_LOG_OPTIONS = listOf(
    QuickLogOption("coffee", "☕ 喝咖啡", askDetail = true),
    QuickLogOption("exercise", "🏃 剧烈运动", askDetail = true),
    QuickLogOption("water", "💧 喝水"),
    QuickLogOption("late_night", "🌙 有些疲惫", "需要注意休息"),
    QuickLogOption("mood", "😊 状态超棒", "精力充沛"),
    QuickLogOption("meal", "🍚 好好吃饭", "按时吃饭，营养均衡"),
    QuickLogOption("fruit", "🍎 吃点水果", "补充维生素"),
    QuickLogOption("nap", "🛌 午休小憩", "闭眼休息充充电"),
    QuickLogOption("walk", "🚶 出门散步", "活动一下筋骨"),
    QuickLogOption("study", "📚 专注学习", "沉浸式学习一段时间"),
    QuickLogOption("deep_work", "🧠 深度思考", "保持专注，效率在线"),
    QuickLogOption("relax", "🎧 听歌放松", "让心情慢下来"),
    QuickLogOption("mindful", "🧘 拉伸冥想", "放松肩颈和呼吸"),
    QuickLogOption("shower", "🚿 洗个热水澡", "洗去一天的疲惫"),
    QuickLogOption("stay_up", "🌃 熬夜", "今晚记得早点补觉")
)

@Composable
private fun HealthTrendChart(trend: List<DailyHealthEntity>) {
    val today = LocalDate.now()
    val days = (6 downTo 0).map { offset ->
        val date = today.minusDays(offset.toLong())
        date to trend.firstOrNull { it.date == date.toString() }
    }
    val maxSteps = days.maxOf { it.second?.steps ?: 0L }.coerceAtLeast(1L)
    val maxSleep = days.maxOf { (it.second?.sleepHours ?: 0f).toDouble() }.coerceAtLeast(0.1)

    var chartRevealed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { chartRevealed = true }
    val growthProgress by animateFloatAsState(
        targetValue = if (chartRevealed) 1f else 0f,
        animationSpec = MotionTokens.slowSpatialSpring(),
        label = "trendBarGrowth"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "近七天步数与睡眠趋势图" }
    ) {
        Text(
            "近 7 天趋势",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            days.forEach { (date, entity) ->
                val steps = entity?.steps ?: 0L
                val sleep = entity?.sleepHours ?: 0f
                val stepRatio = ((steps.toFloat() / maxSteps.toFloat()) * growthProgress).coerceIn(0f, 1f)
                val sleepRatio = ((sleep / maxSleep.toFloat()) * growthProgress).coerceIn(0f, 1f)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.height(38.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .width(12.dp)
                                .height((36f * stepRatio).coerceAtLeast(3f).dp)
                                .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                .background(
                                    if (steps > 0) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier.height(24.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .width(12.dp)
                                .height((22f * sleepRatio).coerceAtLeast(3f).dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    if (sleep > 0f) Color(0xFF5856D6)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                )
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "${date.monthValue}/${date.dayOfMonth}",
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "上排蓝色：步数　下排靛紫：睡眠时长",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private data class SleepSegment(val label: String, val hours: Float, val color: Color)

@Composable
private fun SleepStageBreakdown(
    deepHours: Float,
    lightHours: Float,
    remHours: Float,
    awakeHours: Float
) {
    val segments = listOf(
        SleepSegment("深睡", deepHours, Color(0xFF3634A3)),
        SleepSegment("浅睡", lightHours, Color(0xFF5AC8FA)),
        SleepSegment("REM", remHours, Color(0xFFAF52DE)),
        SleepSegment("清醒", awakeHours, Color(0xFFFF9500))
    )
    val total = segments.sumOf { it.hours.toDouble() }.toFloat()
    if (total <= 0f) return

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            "夜间睡眠结构",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(9.dp)
                .clip(RoundedCornerShape(5.dp))
        ) {
            segments.filter { it.hours > 0f }.forEach { segment ->
                Box(
                    modifier = Modifier
                        .weight(segment.hours)
                        .fillMaxHeight()
                        .background(segment.color)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            segments.forEach { segment ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(segment.color)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            segment.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        String.format(Locale.CHINA, "%.1fh", segment.hours),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

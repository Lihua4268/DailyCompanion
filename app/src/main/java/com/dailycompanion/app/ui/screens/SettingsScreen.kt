package com.dailycompanion.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.dailycompanion.app.R
import com.dailycompanion.app.data.health.HealthDataSource
import com.dailycompanion.app.data.health.HealthSdkState
import com.dailycompanion.app.data.health.HealthSnapshot
import com.dailycompanion.app.data.prefs.SettingsState
import com.dailycompanion.app.data.remote.LocalCorpusAudit
import com.dailycompanion.app.domain.SafetyGuard
import com.dailycompanion.app.ui.components.IosCard
import com.dailycompanion.app.ui.components.TimePickerModal
import com.dailycompanion.app.ui.components.bouncyClick
import com.dailycompanion.app.ui.theme.MotionTokens

private const val DEVELOPER_EMAIL = "lihua4268@outlook.com"

private data class AiProviderPreset(
    val label: String,
    val baseUrl: String,
    val defaultModel: String
)

private val AI_PRESETS = listOf(
    AiProviderPreset("DeepSeek", "https://api.deepseek.com/v1", "deepseek-chat"),
    AiProviderPreset("通义千问", "https://dashscope.aliyuncs.com/compatible-mode/v1", "qwen-plus"),
    AiProviderPreset("硅基流动", "https://api.siliconflow.cn/v1", "Qwen/Qwen2.5-7B-Instruct"),
    AiProviderPreset("OpenAI", "https://api.openai.com/v1", "gpt-4o-mini"),
    AiProviderPreset("Gemini", "https://generativelanguage.googleapis.com/v1beta/openai", "gemini-2.0-flash")
)

/**
 * 「智能与设置」页（Apple HIG Inset-Grouped 风格 + 开发者联系卡片）
 * 图片数量预算：全界面固定 2 张（AI 极光柔光顶栏 1 张 + 关于与开发者卡片东大徽章 1 张，严格 <= 2 张）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: SettingsState,
    health: HealthSnapshot,
    hasNotificationPerm: Boolean,
    canExactAlarm: Boolean,
    isBusy: Boolean,
    onTestAiBlessing: () -> Unit,
    onToggleAutoLocation: (Boolean) -> Unit,
    onOpenCitySelector: () -> Unit,
    onRequestLocationPerm: () -> Unit,
    onRequestNotificationPerm: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onRequestHealthPerm: () -> Unit,
    onSelectHealthSource: (String) -> Unit,
    preferenceSummary: String,
    onSaveAiConfig: (String, String, String, String, String, String, String, String) -> Unit,
    onUpdateQuietHours: (Boolean, String, String) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onShowFeedbackMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current

    var userName by remember(settings.userName) { mutableStateOf(settings.userName) }
    var baseUrl by remember(settings.aiBaseUrl) { mutableStateOf(settings.aiBaseUrl) }
    var apiKey by remember(settings.aiApiKey) { mutableStateOf(settings.aiApiKey) }
    var model by remember(settings.aiModel) { mutableStateOf(settings.aiModel) }
    var style by remember(settings.aiStyle) { mutableStateOf(settings.aiStyle) }
    var showApiKey by remember { mutableStateOf(false) }

    var backupBaseUrl by remember(settings.backupBaseUrl) { mutableStateOf(settings.backupBaseUrl) }
    var backupApiKey by remember(settings.backupApiKey) { mutableStateOf(settings.backupApiKey) }
    var backupModel by remember(settings.backupModel) { mutableStateOf(settings.backupModel) }
    var showBackupFields by remember {
        mutableStateOf(settings.backupBaseUrl.isNotBlank() || settings.backupApiKey.isNotBlank())
    }

    var quietEnabled by remember(settings.quietHoursEnabled) { mutableStateOf(settings.quietHoursEnabled) }
    var quietStart by remember(settings.quietStart) { mutableStateOf(settings.quietStart) }
    var quietEnd by remember(settings.quietEnd) { mutableStateOf(settings.quietEnd) }
    var pickQuietStart by remember { mutableStateOf(false) }
    var pickQuietEnd by remember { mutableStateOf(false) }

    val corpusSummary = remember { LocalCorpusAudit.summary() }
    val saveConfig: () -> Unit = {
        onSaveAiConfig(
            userName, baseUrl, apiKey, model, style,
            backupBaseUrl, backupApiKey, backupModel
        )
    }

    if (pickQuietStart) {
        TimePickerModal(
            title = "免打扰开始时间",
            initialTime = quietStart,
            onDismiss = { pickQuietStart = false },
            onConfirm = { picked ->
                quietStart = picked
                pickQuietStart = false
                onUpdateQuietHours(quietEnabled, picked, quietEnd)
            }
        )
    }
    if (pickQuietEnd) {
        TimePickerModal(
            title = "免打扰结束时间",
            initialTime = quietEnd,
            onDismiss = { pickQuietEnd = false },
            onConfirm = { picked ->
                quietEnd = picked
                pickQuietEnd = false
                onUpdateQuietHours(quietEnabled, quietStart, picked)
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. AI 智能引擎与 API Key 配置卡（内嵌第 1 张插画：Apple Intelligence 柔和极光顶栏）
        item(key = "ai_config_card") {
            IosCard(contentPadding = PaddingValues(0.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(94.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_settings_aurora),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                    ) {
                        Text(
                            "✨ AI 智能关怀与模型配置",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            "兼容 OpenAI 规范接口 · 密钥经系统 Keystore AES-256-GCM 加密存储",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("服务商快捷预设", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AI_PRESETS.forEach { preset ->
                            AssistChip(
                                onClick = {
                                    baseUrl = preset.baseUrl
                                    model = preset.defaultModel
                                },
                                shape = RoundedCornerShape(50),
                                label = { Text(preset.label) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = userName,
                        onValueChange = { userName = it },
                        label = { Text("你的称呼（用于专属问候）") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        label = { Text("API Base URL") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text("API Key (sk-...)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            TextButton(onClick = { showApiKey = !showApiKey }) {
                                Text(if (showApiKey) "隐藏" else "显示")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        label = { Text("模型名称 (Model)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // 可折叠备用容错接口，保持界面清爽同时完整保留主备容错能力
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "主备容错：备用 AI 接口（可选）",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = { showBackupFields = !showBackupFields }) {
                            Text(if (showBackupFields) "收起" else "展开配置")
                        }
                    }

                    AnimatedVisibility(
                        visible = showBackupFields,
                        enter = fadeIn(MotionTokens.fastEffectsSpring()) + expandVertically(MotionTokens.defaultSpatialSpring()),
                        exit = fadeOut(MotionTokens.fastEffectsSpring()) + shrinkVertically(MotionTokens.defaultSpatialSpring())
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = backupBaseUrl,
                                onValueChange = { backupBaseUrl = it },
                                label = { Text("备用 API Base URL") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = backupApiKey,
                                onValueChange = { backupApiKey = it },
                                label = { Text("备用 API Key（主接口失败自动切换）") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = backupModel,
                                onValueChange = { backupModel = it },
                                label = { Text("备用模型名称") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Text("生成语气风格", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("温暖治愈", "元气幽默", "简洁干练", "诗意文艺").forEach { itemStyle ->
                            FilterChip(
                                selected = style == itemStyle,
                                onClick = { style = itemStyle },
                                shape = RoundedCornerShape(50),
                                label = { Text(itemStyle) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = saveConfig,
                            shape = RoundedCornerShape(14.dp),
                            elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("保存设置")
                        }
                        FilledTonalButton(
                            onClick = {
                                saveConfig()
                                onTestAiBlessing()
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("保存并测试")
                        }
                    }
                }
            }
        }

        // 2. 推送免打扰时段
        item(key = "quiet_hours") {
            IosCard {
                Text(
                    "🔕 推送免打扰时段",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "免打扰时段内仅静默生成祝福与周报，不弹系统通知（支持跨午夜）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = quietEnabled,
                        onCheckedChange = { enabled ->
                            quietEnabled = enabled
                            onUpdateQuietHours(enabled, quietStart, quietEnd)
                        }
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { pickQuietStart = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("开始 $quietStart")
                    }
                    OutlinedButton(
                        onClick = { pickQuietEnd = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("结束 $quietEnd")
                    }
                }
            }
        }

        // 3. AI 长期偏好画像
        item(key = "preference_profile") {
            IosCard {
                Text(
                    "🧠 AI 长期偏好画像",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    preferenceSummary.ifBlank { "暂无反馈记录。在首页对祝福点「有用 / 换一条 / 不像我」后，会自动累积成长期偏好记忆。" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "基于最近 200 条历史反馈在本机统计并注入提示词，不上传第三方训练。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 4. 天气与城市定位
        item(key = "weather_location") {
            IosCard {
                Text(
                    "🌤️ 天气与城市定位",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("优先使用手机模糊定位获取天气", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "当前城市：${settings.cityName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.autoLocationEnabled,
                        onCheckedChange = {
                            onToggleAutoLocation(it)
                            if (it) onRequestLocationPerm()
                        }
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onOpenCitySelector,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("切换/搜索城市")
                    }
                    OutlinedButton(
                        onClick = onRequestLocationPerm,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("授权定位权限")
                    }
                }
            }
        }

        // 5. 系统权限与健康数据源
        item(key = "permissions_health") {
            IosCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "🛡️ 系统权限与健康数据源",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    PermissionRow(
                        title = "系统消息通知权限",
                        desc = if (hasNotificationPerm) "已开启，可正常接收上下班推送与提醒"
                        else "未授权，请开启以便接收每日定时祝福",
                        ok = hasNotificationPerm,
                        actionLabel = if (hasNotificationPerm) null else "去开启",
                        onAction = onRequestNotificationPerm
                    )

                    PermissionRow(
                        title = "定时精准闹钟调度",
                        desc = if (canExactAlarm) "已具备精准定时能力"
                        else "当前使用省电闹钟兜底，建议开启精准闹钟以准点推送",
                        ok = canExactAlarm,
                        actionLabel = if (canExactAlarm) null else "授权精准定时",
                        onAction = onOpenExactAlarmSettings
                    )

                    val healthOk = health.sdkState == HealthSdkState.AVAILABLE && health.hasPermissions
                    val healthDesc = when (health.sdkState) {
                        HealthSdkState.AVAILABLE ->
                            if (health.hasPermissions) "已连接 Android Health Connect"
                            else "检测到系统支持 Health Connect，点击可授权读取步数与睡眠"
                        HealthSdkState.UPDATE_REQUIRED ->
                            "系统 Health Connect 组件需更新，已自动启用手动健康兼容模式"
                        HealthSdkState.UNAVAILABLE ->
                            "当前机型未安装 Health Connect，已自动启用手动健康兼容模式"
                    }
                    PermissionRow(
                        title = "手机健康数据接入",
                        desc = healthDesc,
                        ok = healthOk,
                        actionLabel = if (health.sdkState == HealthSdkState.AVAILABLE && !health.hasPermissions) "授权读取" else null,
                        onAction = onRequestHealthPerm
                    )

                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                    Text("健康数据来源切换", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HealthDataSource.selectable.forEach { source ->
                            FilterChip(
                                selected = settings.healthSource == source.key,
                                onClick = { onSelectHealthSource(source.key) },
                                shape = RoundedCornerShape(50),
                                label = { Text(source.label) }
                            )
                        }
                    }
                    Text(
                        when (HealthDataSource.fromKey(settings.healthSource)) {
                            HealthDataSource.AUTO ->
                                "自动汇总手机 Health Connect 中所有健康应用写入的步数、睡眠分期、运动与心率。"
                            HealthDataSource.HUAWEI ->
                                "只读取华为运动健康写入 Health Connect 的数据；请先在华为运动健康开启同步。"
                            HealthDataSource.XIAOMI ->
                                "只读取小米运动健康写入 Health Connect 的数据；请先在小米运动健康开启同步。"
                            HealthDataSource.MANUAL ->
                                "完全不读取系统健康库，仅使用首页「手动录入」的步数与睡眠。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 6. 数据备份与迁移
        item(key = "data_backup") {
            IosCard {
                Text(
                    "💾 数据备份与迁移",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "导出 JSON 备份包含课表（含教学周）、生活记录、提醒、倒数日、祝福历史、睡眠分期与健康趋势；API Key 不写入备份文件。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onExportBackup,
                        shape = RoundedCornerShape(14.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("导出 JSON 备份")
                    }
                    FilledTonalButton(
                        onClick = onImportBackup,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("导入并恢复")
                    }
                }
            }
        }

        // 7. 关于应用、开发者联系方式 (lihua4268@outlook.com) 与边界声明（第 2 张图片：东大徽章）
        item(key = "about_and_developer") {
            IosCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_seu_emblem),
                        contentDescription = "时光日伴徽标",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(60.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "时光日伴 · DailyCompanion",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "版本 v2.1.0 · 校园生活与 AI 关怀助手",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "本地优先架构 · $corpusSummary",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(12.dp))

                // 开发者联系方式区块
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Email,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "开发者联系方式",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = DEVELOPER_EMAIL,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .weight(1f)
                                    .bouncyClick(scaleDown = 0.95f) {
                                        val mailIntent = Intent(
                                            Intent.ACTION_SENDTO,
                                            Uri.parse("mailto:$DEVELOPER_EMAIL")
                                        ).apply {
                                            putExtra(Intent.EXTRA_SUBJECT, "时光日伴 v2.1.0 反馈与建议")
                                        }
                                        runCatching {
                                            context.startActivity(mailIntent)
                                        }.onFailure {
                                            copyEmailToClipboard(context)
                                            onShowFeedbackMessage("未检测到邮件客户端，已自动复制邮箱：$DEVELOPER_EMAIL")
                                        }
                                    }
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "✉️ 发送邮件",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .weight(1f)
                                    .bouncyClick(scaleDown = 0.95f) {
                                        copyEmailToClipboard(context)
                                        onShowFeedbackMessage("已复制开发者邮箱：$DEVELOPER_EMAIL")
                                    }
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "📋 复制邮箱",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    "📌 角色与边界声明",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "时光日伴是校园生活关怀与时间管理工具，不提供医疗诊断、心理治疗或用药建议。AI 生成内容仅供参考，请以实际情况为准。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "如果你或身边的人正经历持续的情绪困扰，请联系学校心理健康中心或辅导员，或拨打${SafetyGuard.HOTLINE_TEXT}。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

private fun copyEmailToClipboard(context: Context) {
    runCatching {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("Developer Email", DEVELOPER_EMAIL))
    }
}

@Composable
private fun PermissionRow(
    title: String,
    desc: String,
    ok: Boolean,
    actionLabel: String?,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = if (ok) Color(0xFF34C759) else Color(0xFFFF9500),
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (actionLabel != null) {
            Spacer(Modifier.width(8.dp))
            OutlinedButton(
                onClick = onAction,
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

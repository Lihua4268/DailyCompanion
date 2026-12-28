package com.dailycompanion.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dailycompanion.app.data.health.HealthConnectManager
import com.dailycompanion.app.data.remote.CityLocation
import com.dailycompanion.app.data.remote.WeatherService
import com.dailycompanion.app.domain.SafetyGuard
import com.dailycompanion.app.scheduler.NotificationHelper
import com.dailycompanion.app.scheduler.WorkAlarmScheduler
import com.dailycompanion.app.ui.MainViewModel
import com.dailycompanion.app.ui.components.SplashOverlay
import com.dailycompanion.app.ui.components.bouncyClick
import com.dailycompanion.app.ui.screens.CalendarScreen
import com.dailycompanion.app.ui.screens.HomeScreen
import com.dailycompanion.app.ui.screens.SettingsScreen
import com.dailycompanion.app.ui.screens.TimetableScreen
import com.dailycompanion.app.ui.theme.DailyCompanionTheme
import com.dailycompanion.app.ui.theme.MotionTokens
import kotlinx.coroutines.launch
import java.time.LocalDate

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DailyCompanionTheme {
                DailyCompanionRoot(viewModel = viewModel)
            }
        }
    }
}

private data class CupertinoTabItem(
    val label: String,
    val title: String,
    val icon: ImageVector
)

private val APP_TABS = listOf(
    CupertinoTabItem("今日", "时光日伴", Icons.Default.Home),
    CupertinoTabItem("日程", "日历 · 提醒 · 倒数日", Icons.Default.DateRange),
    CupertinoTabItem("课表", "我的课表", Icons.Default.Menu),
    CupertinoTabItem("设置", "智能与设置", Icons.Default.Settings)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DailyCompanionRoot(viewModel: MainViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val courses by viewModel.courses.collectAsStateWithLifecycle()
    val allLogs by viewModel.allLogs.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val countdowns by viewModel.countdowns.collectAsStateWithLifecycle()
    val blessings by viewModel.blessings.collectAsStateWithLifecycle()
    val weeklyReport by viewModel.weeklyReport.collectAsStateWithLifecycle()
    val weeklyStats by viewModel.weeklyStats.collectAsStateWithLifecycle()
    val weeklyLoading by viewModel.weeklyLoading.collectAsStateWithLifecycle()
    val health by viewModel.healthSnapshot.collectAsStateWithLifecycle()
    val healthTrend by viewModel.healthTrend.collectAsStateWithLifecycle()
    val preferenceSummary by viewModel.preferenceSummary.collectAsStateWithLifecycle()
    val safetyAlert by viewModel.safetyAlert.collectAsStateWithLifecycle()
    val undoAvailable by viewModel.undoAvailable.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val citySearchResults by viewModel.citySearchResults.collectAsStateWithLifecycle()

    var showSplash by rememberSaveable { mutableStateOf(true) }
    var currentTab by rememberSaveable { mutableIntStateOf(0) }
    var previousTab by remember { mutableIntStateOf(0) }
    var showCityDialog by remember { mutableStateOf(false) }
    var replaceOnFileImport by remember { mutableStateOf(false) }

    var hasNotificationPerm by remember {
        mutableStateOf(NotificationHelper.hasNotificationPermission(context))
    }
    var canExactAlarm by remember {
        mutableStateOf(WorkAlarmScheduler.canScheduleExact(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationPerm = NotificationHelper.hasNotificationPermission(context)
                canExactAlarm = WorkAlarmScheduler.canScheduleExact(context)
                viewModel.refreshHealth()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPerm = granted
    }

    val locationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.toggleAutoLocation(true)
        }
    }

    val healthPermLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { _ ->
        viewModel.refreshHealth()
    }

    val timetableFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importCoursesFromUri(uri, replaceOnFileImport)
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) viewModel.exportBackup(uri)
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) viewModel.importBackup(uri)
    }

    LaunchedEffect(showSplash) {
        if (!showSplash && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPerm) {
            runCatching {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage, undoAvailable) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            val result = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = if (undoAvailable) "撤销" else null,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.undoLastAction()
            }
            viewModel.clearStatusMessage()
        }
    }

    if (showCityDialog) {
        CitySelectorDialog(
            currentCity = settings.cityName,
            searchResults = citySearchResults,
            onSearch = { viewModel.searchCities(it) },
            onSelectCity = { city ->
                showCityDialog = false
                viewModel.selectCity(city, autoLocation = false)
            },
            onDismiss = { showCityDialog = false }
        )
    }

    if (safetyAlert) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissSafetyAlert() },
            shape = RoundedCornerShape(24.dp),
            title = { Text("你并不孤单", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(SafetyGuard.supportMessage(settings.userName))
                    Text(
                        SafetyGuard.HOTLINE_TEXT,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "这条提醒不替代专业帮助；如果方便，现在就联系一个你信任的人。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.dismissSafetyAlert() }) { Text("我知道了") }
            }
        )
    }

    val requestHealthSafely: () -> Unit = {
        runCatching {
            healthPermLauncher.launch(HealthConnectManager.PERMISSIONS)
        }.onFailure {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }
    }

    val openExactAlarmSettings: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                )
            }.onFailure {
                runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
            }
        }
    }

    val requestNotificationSafely: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    }
                )
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            AnimatedContent(
                                targetState = APP_TABS[currentTab].title,
                                transitionSpec = {
                                    fadeIn(MotionTokens.fastEffectsSpring())
                                        .togetherWith(fadeOut(MotionTokens.fastEffectsSpring()))
                                },
                                label = "topBarTitleAnim"
                            ) { titleText ->
                                Text(
                                    text = titleText,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.3).sp
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.96f)
                        )
                    )
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                CupertinoBottomBar(
                    tabs = APP_TABS,
                    selectedIndex = currentTab,
                    onSelect = { nextTab ->
                        if (nextTab != currentTab) {
                            previousTab = currentTab
                            currentTab = nextTab
                        }
                    }
                )
            }
        ) { innerPadding ->
            val forward = currentTab >= previousTab
            AnimatedContent(
                targetState = currentTab,
                transitionSpec = { MotionTokens.tabTransition(forward = forward) },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                label = "mainTabTransition"
            ) { tab ->
                when (tab) {
                    0 -> HomeScreen(
                        settings = settings,
                        health = health,
                        courses = courses,
                        allLogs = allLogs,
                        countdowns = countdowns,
                        blessings = blessings,
                        healthTrend = healthTrend,
                        weeklyStats = weeklyStats,
                        weeklyReport = weeklyReport,
                        isWeeklyLoading = weeklyLoading,
                        isBusy = isBusy,
                        onRefreshWeather = { viewModel.refreshWeather(silent = false) },
                        onOpenCitySelector = { showCityDialog = true },
                        onUpdateWorkSchedule = { start, end, enabled ->
                            viewModel.updateWorkSchedule(start, end, enabled)
                        },
                        onTriggerBlessing = { type ->
                            viewModel.triggerBlessingNow(type, sendNotification = true)
                        },
                        onRequestHealthPermissions = requestHealthSafely,
                        onSaveManualHealth = { steps, sleep ->
                            viewModel.saveManualHealth(steps, sleep)
                        },
                        onAddLog = { cat, title, detail ->
                            viewModel.addActivityLog(cat, title, detail)
                        },
                        onDeleteLog = { viewModel.deleteActivityLog(it) },
                        onDeleteBlessing = { viewModel.deleteBlessing(it) },
                        onFeedbackBlessing = { item, feedback ->
                            viewModel.submitBlessingFeedback(item, feedback)
                        },
                        onRefreshWeeklyInsight = { viewModel.refreshWeeklyInsight() },
                        onUpdateUserName = { newName -> viewModel.updateUserName(newName) },
                        onExecuteAiActions = { item -> viewModel.executeAiActions(item) },
                        onDismissAiActions = { item -> viewModel.dismissAiActions(item) }
                    )

                    1 -> CalendarScreen(
                        courses = courses,
                        reminders = reminders,
                        countdowns = countdowns,
                        allLogs = allLogs,
                        onAddReminder = { title, note, date, time, repeat ->
                            viewModel.addReminder(title, note, date, time, repeat)
                        },
                        onToggleReminder = { viewModel.toggleReminderCompleted(it) },
                        onDeleteReminder = { viewModel.deleteReminder(it) },
                        onAddCountdown = { title, date, cat, pinned ->
                            viewModel.addCountdown(title, date, cat, pinned)
                        },
                        onToggleCountdownPin = { viewModel.toggleCountdownPin(it) },
                        onDeleteCountdown = { viewModel.deleteCountdown(it) }
                    )

                    2 -> TimetableScreen(
                        courses = courses,
                        semesterStartDate = settings.semesterStartDate,
                        totalWeeks = settings.totalWeeks,
                        onAddCourse = { name, day, start, end, loc, teacher, weekStart, weekEnd, weekType ->
                            viewModel.addCourse(name, day, start, end, loc, teacher, weekStart, weekEnd, weekType)
                        },
                        onDeleteCourse = { viewModel.deleteCourse(it) },
                        onClearAll = { viewModel.clearAllCourses() },
                        onImportText = { raw, replace ->
                            viewModel.importCoursesFromText(raw, replace)
                        },
                        onPickImportFile = { replace ->
                            replaceOnFileImport = replace
                            runCatching {
                                timetableFileLauncher.launch(arrayOf("*/*"))
                            }
                        },
                        onUpdateCourse = { course, ws, we, wt ->
                            viewModel.updateCourse(course, ws, we, wt)
                        },
                        onUpdateTeachingCalendar = { startDate, totalWeeks ->
                            viewModel.updateTeachingCalendar(startDate, totalWeeks)
                        }
                    )

                    3 -> SettingsScreen(
                        settings = settings,
                        health = health,
                        hasNotificationPerm = hasNotificationPerm,
                        canExactAlarm = canExactAlarm,
                        isBusy = isBusy,
                        onSaveAiConfig = { name, url, key, model, style, backupUrl, backupKey, backupModel ->
                            viewModel.updateAiConfig(
                                name, url, key, model, style,
                                backupUrl, backupKey, backupModel
                            )
                        },
                        onTestAiBlessing = {
                            viewModel.triggerBlessingNow(
                                triggerType = "MANUAL",
                                sendNotification = true,
                                strictAiTest = true
                            )
                        },
                        onToggleAutoLocation = { viewModel.toggleAutoLocation(it) },
                        onOpenCitySelector = { showCityDialog = true },
                        onRequestLocationPerm = {
                            runCatching {
                                locationPermLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                            }
                        },
                        onRequestNotificationPerm = requestNotificationSafely,
                        onOpenExactAlarmSettings = openExactAlarmSettings,
                        onRequestHealthPerm = requestHealthSafely,
                        onSelectHealthSource = { sourceKey -> viewModel.updateHealthSource(sourceKey) },
                        preferenceSummary = preferenceSummary,
                        onUpdateQuietHours = { enabled, start, end ->
                            viewModel.updateQuietHours(enabled, start, end)
                        },
                        onExportBackup = {
                            runCatching {
                                exportBackupLauncher.launch("时光日伴备份-${LocalDate.now()}.json")
                            }
                        },
                        onImportBackup = {
                            runCatching { importBackupLauncher.launch(arrayOf("*/*")) }
                        },
                        onShowFeedbackMessage = { msg ->
                            scope.launch {
                                snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
                            }
                        }
                    )
                }
            }
        }

        // 东南大学大礼堂主题非线性开屏动画层（仅冷启动展示，可轻触跳过）
        SplashOverlay(
            visible = showSplash,
            onFinished = { showSplash = false }
        )
    }
}

@Composable
private fun CupertinoBottomBar(
    tabs: List<CupertinoTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { index, item ->
                    val selected = index == selectedIndex
                    val tint by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = MotionTokens.fastEffectsSpring(),
                        label = "tabTint"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.12f else 1.0f,
                        animationSpec = MotionTokens.fastSpatialSpring(),
                        label = "tabIconBounce"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .bouncyClick(scaleDown = 0.90f) { onSelect(index) }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = tint,
                            modifier = Modifier
                                .size(23.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = tint
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CitySelectorDialog(
    currentCity: String,
    searchResults: List<CityLocation>,
    onSearch: (String) -> Unit,
    onSelectCity: (CityLocation) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("切换天气城市（当前：$currentCity）", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("输入城市名（如：南京、苏州）") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { onSearch(query) },
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Text("搜索")
                    }
                }

                if (searchResults.isNotEmpty()) {
                    Text("搜索结果：", style = MaterialTheme.typography.labelMedium)
                    searchResults.forEach { city ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectCity(city) }
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${city.name} (${city.admin})", fontWeight = FontWeight.Medium)
                            Text("选择", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Text("热门城市快捷选择：", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WeatherService.PRESET_CITIES.forEach { city ->
                        AssistChip(
                            onClick = { onSelectCity(city) },
                            shape = RoundedCornerShape(50),
                            label = { Text(city.name) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        }
    )
}

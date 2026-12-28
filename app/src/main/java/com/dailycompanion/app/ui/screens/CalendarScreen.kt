package com.dailycompanion.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.dailycompanion.app.R
import com.dailycompanion.app.data.local.ActivityLogEntity
import com.dailycompanion.app.data.local.CountdownEntity
import com.dailycompanion.app.data.local.CourseEntity
import com.dailycompanion.app.data.local.ReminderEntity
import com.dailycompanion.app.ui.components.DatePickerModal
import com.dailycompanion.app.ui.components.IosArtworkBanner
import com.dailycompanion.app.ui.components.IosCard
import com.dailycompanion.app.ui.components.IosEmptyStateCard
import com.dailycompanion.app.ui.components.IosSegmentedControl
import com.dailycompanion.app.ui.components.TimePickerModal
import com.dailycompanion.app.ui.components.bouncyClick
import com.dailycompanion.app.ui.theme.MotionTokens
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * 「日历 · 提醒 · 倒数日」页（Apple UISegmentedControl 胶囊切换 + 非线性滑入动画）
 * 图片数量预算：任一可见子视图严格 1~2 张（顶部季节/沙漏柔光插画 1 张 + 列表为空时最多 1 张空状态插图）。
 */
@Composable
fun CalendarScreen(
    courses: List<CourseEntity>,
    reminders: List<ReminderEntity>,
    countdowns: List<CountdownEntity>,
    allLogs: List<ActivityLogEntity>,
    onAddReminder: (String, String, String, String, String) -> Unit,
    onToggleReminder: (ReminderEntity) -> Unit,
    onDeleteReminder: (ReminderEntity) -> Unit,
    onAddCountdown: (String, String, String, Boolean) -> Unit,
    onToggleCountdownPin: (CountdownEntity) -> Unit,
    onDeleteCountdown: (CountdownEntity) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var previousTab by remember { mutableIntStateOf(0) }
    var currentMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }

    var showAddReminderDialog by remember { mutableStateOf(false) }
    var showAddCountdownDialog by remember { mutableStateOf(false) }

    if (showAddReminderDialog) {
        AddReminderDialog(
            initialDate = selectedDate.toString(),
            onDismiss = { showAddReminderDialog = false },
            onConfirm = { title, note, date, time, repeat ->
                showAddReminderDialog = false
                onAddReminder(title, note, date, time, repeat)
            }
        )
    }

    if (showAddCountdownDialog) {
        AddCountdownDialog(
            initialDate = selectedDate.toString(),
            onDismiss = { showAddCountdownDialog = false },
            onConfirm = { title, targetDate, category, pinned ->
                showAddCountdownDialog = false
                onAddCountdown(title, targetDate, category, pinned)
            }
        )
    }

    val pendingReminderCount = reminders.count { !it.isCompleted }

    Column(modifier = Modifier.fillMaxSize()) {
        IosSegmentedControl(
            items = listOf(
                "月历",
                "提醒 ($pendingReminderCount)",
                "倒数日 (${countdowns.size})"
            ),
            selectedIndex = selectedTab,
            onSelect = { next ->
                if (next != selectedTab) {
                    previousTab = selectedTab
                    selectedTab = next
                }
            },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )

        val forward = selectedTab >= previousTab
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = { MotionTokens.tabTransition(forward = forward) },
            modifier = Modifier.fillMaxSize(),
            label = "calendarSubTabTransition"
        ) { tab ->
            when (tab) {
                0 -> MonthCalendarTab(
                    currentMonth = currentMonth,
                    selectedDate = selectedDate,
                    courses = courses,
                    reminders = reminders,
                    countdowns = countdowns,
                    allLogs = allLogs,
                    onPrevMonth = { currentMonth = currentMonth.minusMonths(1) },
                    onNextMonth = { currentMonth = currentMonth.plusMonths(1) },
                    onJumpToday = {
                        val now = LocalDate.now()
                        currentMonth = YearMonth.from(now)
                        selectedDate = now
                    },
                    onSelectDate = { selectedDate = it },
                    onOpenAddReminder = { showAddReminderDialog = true },
                    onOpenAddCountdown = { showAddCountdownDialog = true },
                    onToggleReminder = onToggleReminder,
                    onDeleteReminder = onDeleteReminder
                )

                1 -> RemindersListTab(
                    reminders = reminders,
                    onOpenAddReminder = { showAddReminderDialog = true },
                    onToggleReminder = onToggleReminder,
                    onDeleteReminder = onDeleteReminder
                )

                2 -> CountdownsListTab(
                    countdowns = countdowns,
                    onOpenAddCountdown = { showAddCountdownDialog = true },
                    onTogglePin = onToggleCountdownPin,
                    onDelete = onDeleteCountdown
                )
            }
        }
    }
}

@Composable
private fun MonthCalendarTab(
    currentMonth: YearMonth,
    selectedDate: LocalDate,
    courses: List<CourseEntity>,
    reminders: List<ReminderEntity>,
    countdowns: List<CountdownEntity>,
    allLogs: List<ActivityLogEntity>,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToday: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onOpenAddReminder: () -> Unit,
    onOpenAddCountdown: () -> Unit,
    onToggleReminder: (ReminderEntity) -> Unit,
    onDeleteReminder: (ReminderEntity) -> Unit
) {
    val today = LocalDate.now()
    val selectedDateStr = selectedDate.toString()

    val reminderDates = remember(reminders) { reminders.map { it.date }.toSet() }
    val countdownDates = remember(countdowns) { countdowns.map { it.targetDate }.toSet() }
    val logDates = remember(allLogs) { allLogs.map { it.date }.toSet() }

    val dayCourses = remember(courses, selectedDate) {
        courses.filter { it.dayOfWeek == selectedDate.dayOfWeek.value }
    }
    val dayReminders = remember(reminders, selectedDateStr) {
        reminders.filter {
            it.date == selectedDateStr ||
                it.repeatMode == "DAILY" ||
                (it.repeatMode == "WEEKDAYS" && selectedDate.dayOfWeek.value in 1..5)
        }
    }
    val dayCountdowns = remember(countdowns, selectedDateStr) {
        countdowns.filter { it.targetDate == selectedDateStr }
    }
    val dayLogs = remember(allLogs, selectedDateStr) {
        allLogs.filter { it.date == selectedDateStr }
    }

    val totalDayItems = dayCountdowns.size + dayReminders.size + dayCourses.size + dayLogs.size

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 第 1 张插画：四季银杏梧桐柔光顶栏
        item(key = "calendar_season_banner") {
            IosArtworkBanner(
                imageRes = R.drawable.img_calendar_header,
                height = 96.dp,
                cornerRadius = 22.dp,
                scrimColors = listOf(
                    Color.White.copy(alpha = 0.25f),
                    Color.White.copy(alpha = 0.10f),
                    Color.White.copy(alpha = 0.35f)
                )
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "${selectedDate.year}年${selectedDate.monthValue}月${selectedDate.dayOfMonth}日",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1C1C1E)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (totalDayItems == 0) "今日松弛留白 · 轻触下方日期浏览全月"
                        else "当日共 $totalDayItems 项日程、课程与生活记录",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF48484A)
                    )
                }
            }
        }

        // Apple Calendar 风格月历网格卡片
        item(key = "month_grid_card") {
            IosCard(contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onPrevMonth) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "上个月")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${currentMonth.year}年 ${currentMonth.monthValue}月",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.bouncyClick(scaleDown = 0.93f) { onJumpToday() }
                        ) {
                            Text(
                                "今天",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    IconButton(onClick = onNextMonth) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "下个月")
                    }
                }

                val weekHeaders = listOf("一", "二", "三", "四", "五", "六", "日")
                Row(modifier = Modifier.fillMaxWidth()) {
                    weekHeaders.forEach { label ->
                        Text(
                            text = label,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                val firstDay = currentMonth.atDay(1)
                val leadingEmpty = firstDay.dayOfWeek.value - 1
                val daysInMonth = currentMonth.lengthOfMonth()
                val totalCells = ((leadingEmpty + daysInMonth + 6) / 7) * 7

                for (week in 0 until (totalCells / 7)) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        for (dow in 0..6) {
                            val cellIdx = week * 7 + dow
                            val dayNum = cellIdx - leadingEmpty + 1
                            if (dayNum !in 1..daysInMonth) {
                                Spacer(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                )
                            } else {
                                val date = currentMonth.atDay(dayNum)
                                val dateStr = date.toString()
                                val isSelected = date == selectedDate
                                val isToday = date == today
                                val hasReminder = reminderDates.contains(dateStr)
                                val hasCountdown = countdownDates.contains(dateStr)
                                val hasLog = logDates.contains(dateStr)

                                val cellBg by animateColorAsState(
                                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary
                                    else Color.Transparent,
                                    animationSpec = MotionTokens.fastEffectsSpring(),
                                    label = "calendarCellBg"
                                )

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .padding(2.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(cellBg)
                                        .then(
                                            if (isToday && !isSelected) {
                                                Modifier.border(
                                                    1.2.dp,
                                                    MaterialTheme.colorScheme.primary,
                                                    RoundedCornerShape(12.dp)
                                                )
                                            } else Modifier
                                        )
                                        .bouncyClick(scaleDown = 0.88f) { onSelectDate(date) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = dayNum.toString(),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurface
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                            modifier = Modifier.height(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (hasCountdown) {
                                                DotIndicator(if (isSelected) Color.White else Color(0xFFFF9500))
                                            }
                                            if (hasReminder) {
                                                DotIndicator(if (isSelected) Color.White else Color(0xFF007AFF))
                                            }
                                            if (hasLog) {
                                                DotIndicator(if (isSelected) Color.White else Color(0xFF34C759))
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

        // 快捷新建操作栏
        item(key = "quick_add_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = onOpenAddReminder,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("加提醒 (${selectedDate.monthValue}/${selectedDate.dayOfMonth})")
                }
                OutlinedButton(
                    onClick = onOpenAddCountdown,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("加倒数日")
                }
            }
        }

        item(key = "agenda_header") {
            Text(
                "📌 $selectedDateStr 日程清单",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        if (totalDayItems == 0) {
            // 第 2 张插画（仅在所选日无日程时出现，严格 <= 2 张）
            item(key = "empty_day_agenda") {
                IosEmptyStateCard(
                    imageRes = R.drawable.img_empty_spot,
                    title = "这一天暂无安排",
                    subtitle = "可以轻触上方按钮为这一天添加提醒或重要倒数日"
                )
            }
        }

        items(dayCountdowns, key = { "cd_${it.id}" }) { cd ->
            IosCard(
                modifier = Modifier.animateItem(),
                containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                contentPadding = PaddingValues(14.dp)
            ) {
                Text(
                    "⏳ 倒数日目标：${cd.title} (${cd.category})",
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }

        items(dayReminders, key = { "rem_${it.id}" }) { rem ->
            ReminderItemCard(
                modifier = Modifier.animateItem(),
                reminder = rem,
                onToggle = { onToggleReminder(rem) },
                onDelete = { onDeleteReminder(rem) }
            )
        }

        if (dayCourses.isNotEmpty()) {
            item(key = "day_courses") {
                IosCard(contentPadding = PaddingValues(14.dp)) {
                    Text("📚 当日课程 (${dayCourses.size}节)", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    dayCourses.forEach { c ->
                        Text(
                            "• ${c.startTime}-${c.endTime} ${c.name} ${c.location}".trim(),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }

        if (dayLogs.isNotEmpty()) {
            item(key = "day_logs") {
                IosCard(contentPadding = PaddingValues(14.dp)) {
                    Text("📝 当日生活记录", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    dayLogs.forEach { log ->
                        Text(
                            "• ${log.time} ${log.title} ${log.detail}".trim(),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DotIndicator(color: Color) {
    Box(
        modifier = Modifier
            .size(5.dp)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
private fun RemindersListTab(
    reminders: List<ReminderEntity>,
    onOpenAddReminder: () -> Unit,
    onToggleReminder: (ReminderEntity) -> Unit,
    onDeleteReminder: (ReminderEntity) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 第 1 张插画：时光沙漏柔光横幅
        item(key = "reminders_banner") {
            IosArtworkBanner(
                imageRes = R.drawable.img_countdown_header,
                height = 104.dp,
                cornerRadius = 22.dp,
                scrimColors = listOf(
                    Color.White.copy(alpha = 0.25f),
                    Color.White.copy(alpha = 0.12f),
                    Color.White.copy(alpha = 0.35f)
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "定时提醒",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1C1C1E)
                        )
                        Text(
                            "准点系统通知 · 支持稍后 10 分钟",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF48484A)
                        )
                    }
                    Button(
                        onClick = onOpenAddReminder,
                        shape = RoundedCornerShape(50),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("新建")
                    }
                }
            }
        }

        if (reminders.isEmpty()) {
            // 第 2 张插画（仅在列表为空时显示，严格 <= 2 张）
            item(key = "reminders_empty") {
                IosEmptyStateCard(
                    imageRes = R.drawable.img_empty_spot,
                    title = "暂无待办提醒",
                    subtitle = "添加提醒后，到达设定时间会向手机发送带「稍后 10 分钟」操作的通知"
                )
            }
        } else {
            items(reminders, key = { it.id }) { rem ->
                ReminderItemCard(
                    modifier = Modifier.animateItem(),
                    reminder = rem,
                    onToggle = { onToggleReminder(rem) },
                    onDelete = { onDeleteReminder(rem) }
                )
            }
        }
    }
}

@Composable
private fun ReminderItemCard(
    reminder: ReminderEntity,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val repeatLabel = when (reminder.repeatMode) {
        "DAILY" -> "每天"
        "WEEKDAYS" -> "工作日"
        else -> reminder.date
    }
    IosCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = reminder.isCompleted,
                onCheckedChange = { onToggle() }
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = reminder.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (reminder.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                )
                Text(
                    text = "$repeatLabel ${reminder.time}" +
                        if (reminder.note.isNotBlank()) " · ${reminder.note}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "删除",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CountdownsListTab(
    countdowns: List<CountdownEntity>,
    onOpenAddCountdown: () -> Unit,
    onTogglePin: (CountdownEntity) -> Unit,
    onDelete: (CountdownEntity) -> Unit
) {
    val today = LocalDate.now()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 第 1 张插画：晨曦地平线沙漏横幅
        item(key = "countdown_banner") {
            IosArtworkBanner(
                imageRes = R.drawable.img_countdown_header,
                height = 104.dp,
                cornerRadius = 22.dp,
                scrimColors = listOf(
                    Color.White.copy(alpha = 0.25f),
                    Color.White.copy(alpha = 0.12f),
                    Color.White.copy(alpha = 0.35f)
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "时光倒数日",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1C1C1E)
                        )
                        Text(
                            "置顶重要日子，在首页展示并融入 AI 关怀",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF48484A)
                        )
                    }
                    Button(
                        onClick = onOpenAddCountdown,
                        shape = RoundedCornerShape(50),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("新建")
                    }
                }
            }
        }

        if (countdowns.isEmpty()) {
            // 第 2 张插画（仅在列表为空时出现，严格 <= 2 张）
            item(key = "countdown_empty") {
                IosEmptyStateCard(
                    imageRes = R.drawable.img_empty_spot,
                    title = "暂无倒数日",
                    subtitle = "添加考试、生日、纪念日或假期节点，置顶后将在首页醒目呈现"
                )
            }
        } else {
            items(countdowns, key = { it.id }) { item ->
                val target = runCatching { LocalDate.parse(item.targetDate) }.getOrDefault(today)
                val diff = ChronoUnit.DAYS.between(today, target)

                IosCard(
                    modifier = Modifier.animateItem(),
                    cornerRadius = 20.dp,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${item.category} · 目标日 ${item.targetDate}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            color = if (diff >= 0) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = when {
                                    diff > 0 -> "还有 $diff 天"
                                    diff == 0L -> "就是今天"
                                    else -> "已过 ${-diff} 天"
                                },
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (diff >= 0) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onTogglePin(item) }) {
                            Icon(
                                imageVector = if (item.isPinned) Icons.Filled.Star else Icons.Outlined.Star,
                                contentDescription = "置顶",
                                tint = if (item.isPinned) Color(0xFFFF9500)
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDelete(item) }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "删除",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddReminderDialog(
    initialDate: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(initialDate) }
    var time by remember { mutableStateOf("09:30") }
    var repeatMode by remember { mutableStateOf("ONCE") }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        DatePickerModal(
            initialDate = date,
            onDismiss = { showDatePicker = false },
            onConfirm = {
                date = it
                showDatePicker = false
            }
        )
    }

    if (showTimePicker) {
        TimePickerModal(
            title = "选择提醒时间",
            initialTime = time,
            onDismiss = { showTimePicker = false },
            onConfirm = {
                time = it
                showTimePicker = false
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("新建提醒", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("提醒标题（必填）") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("备注说明（可选）") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(date)
                    }
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(time)
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ONCE" to "单次", "DAILY" to "每天", "WEEKDAYS" to "工作日").forEach { (mode, label) ->
                        FilterChip(
                            selected = repeatMode == mode,
                            onClick = { repeatMode = mode },
                            shape = RoundedCornerShape(50),
                            label = { Text(label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(title, note, date, time, repeatMode) },
                enabled = title.isNotBlank()
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddCountdownDialog(
    initialDate: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, Boolean) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var targetDate by remember { mutableStateOf(initialDate) }
    var category by remember { mutableStateOf("重要日") }
    var isPinned by remember { mutableStateOf(true) }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        DatePickerModal(
            initialDate = targetDate,
            onDismiss = { showDatePicker = false },
            onConfirm = {
                targetDate = it
                showDatePicker = false
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("新建倒数日", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("事件名称（如：期末考试、生日、旅行）") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("目标日期：$targetDate（轻触选择）")
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("重要日", "考试", "生日", "纪念日", "假期", "项目").forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            shape = RoundedCornerShape(50),
                            label = { Text(cat) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("在首页醒目置顶", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isPinned, onCheckedChange = { isPinned = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(title, targetDate, category, isPinned) },
                enabled = title.isNotBlank()
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

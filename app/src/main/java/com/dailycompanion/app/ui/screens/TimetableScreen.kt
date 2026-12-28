package com.dailycompanion.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dailycompanion.app.R
import com.dailycompanion.app.data.local.CourseEntity
import com.dailycompanion.app.domain.TeachingCalendar
import com.dailycompanion.app.domain.TimetableImporter
import com.dailycompanion.app.ui.components.DatePickerModal
import com.dailycompanion.app.ui.components.IosCard
import com.dailycompanion.app.ui.components.IosEmptyStateCard
import com.dailycompanion.app.ui.components.TimePickerModal
import com.dailycompanion.app.ui.components.bouncyClick
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs

private val WEEKDAY_NAMES = mapOf(
    1 to "周一",
    2 to "周二",
    3 to "周三",
    4 to "周四",
    5 to "周五",
    6 to "周六",
    7 to "周日"
)

private val DAY_HEADERS = listOf(
    "周一" to "MON",
    "周二" to "TUE",
    "周三" to "WED",
    "周四" to "THU",
    "周五" to "FRI",
    "周六" to "SAT",
    "周日" to "SUN"
)

private val TIME_COL_WIDTH = 46.dp
private val DAY_COL_WIDTH = 100.dp
private val HOUR_HEIGHT = 48.dp
private val HEADER_HEIGHT = 42.dp
private const val GRID_HOURS = 14 // 07:00 - 21:00
private val GRID_HEIGHT = HOUR_HEIGHT * GRID_HOURS.toFloat()

/** Apple Calendar 风格柔和课程色块配色（高辨识度低饱和浅底 + 深色标题） */
private val COURSE_PALETTE: List<Pair<Color, Color>> = listOf(
    Color(0xFFE3F2FF) to Color(0xFF004C99),
    Color(0xFFE5F8EC) to Color(0xFF135E2E),
    Color(0xFFFFF0DB) to Color(0xFF804600),
    Color(0xFFEEE8FD) to Color(0xFF47278A),
    Color(0xFFFDE8EF) to Color(0xFF8A1F47),
    Color(0xFFE0F5F5) to Color(0xFF135C63),
    Color(0xFFF3EFE6) to Color(0xFF5A482D),
    Color(0xFFE8ECFC) to Color(0xFF283A8C),
    Color(0xFFEAF6E3) to Color(0xFF2E5E1E),
    Color(0xFFFCEBE3) to Color(0xFF7D3718)
)

private fun coursePalette(name: String): Pair<Color, Color> =
    COURSE_PALETTE[abs(name.hashCode()) % COURSE_PALETTE.size]

/**
 * 「我的课表」页（Apple 连续时间轴 + 阳光书桌插画头图 + 弹性点按课程块）
 * 图片数量预算：同屏严格 1~2 张（教学周阳光书桌头图 1 张 + 无课状态时最多 1 张空状态插画）。
 */
@Composable
fun TimetableScreen(
    courses: List<CourseEntity>,
    semesterStartDate: String,
    totalWeeks: Int,
    onAddCourse: (String, Int, String, String, String, String, Int, Int, String) -> Unit,
    onDeleteCourse: (CourseEntity) -> Unit,
    onClearAll: () -> Unit,
    onImportText: (String, Boolean) -> Unit,
    onPickImportFile: (Boolean) -> Unit,
    onUpdateCourse: (CourseEntity, Int, Int, String) -> Unit,
    onUpdateTeachingCalendar: (String, Int) -> Unit
) {
    val safeTotalWeeks = totalWeeks.coerceIn(1, 30)
    val computedWeek = remember(semesterStartDate, safeTotalWeeks) {
        TeachingCalendar.currentWeek(semesterStartDate, safeTotalWeeks)
    }
    var selectedWeek by remember { mutableIntStateOf(computedWeek) }
    LaunchedEffect(semesterStartDate, safeTotalWeeks) {
        selectedWeek = computedWeek
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showWeekSettings by remember { mutableStateOf(false) }
    var detailCourse by remember { mutableStateOf<CourseEntity?>(null) }
    var editingCourse by remember { mutableStateOf<CourseEntity?>(null) }
    var addPrefillDay by remember { mutableIntStateOf(LocalDate.now().dayOfWeek.value) }
    var addPrefillTime by remember { mutableStateOf("08:00") }
    var pendingConflict by remember { mutableStateOf<Pair<CourseEntity, CourseEntity>?>(null) }

    if (showAddDialog) {
        AddCourseDialog(
            initialDay = addPrefillDay,
            initialTime = addPrefillTime,
            totalWeeks = safeTotalWeeks,
            existing = editingCourse,
            onDismiss = {
                showAddDialog = false
                editingCourse = null
            },
            onConfirm = { name, day, start, end, loc, teacher, ws, we, wt ->
                val base = editingCourse
                val candidate = if (base != null) {
                    base.copy(
                        name = name.trim(),
                        dayOfWeek = day,
                        startTime = TimetableImporter.normalizeTime(start),
                        endTime = TimetableImporter.normalizeTime(end),
                        location = loc.trim(),
                        teacher = teacher.trim(),
                        weekStart = ws,
                        weekEnd = we,
                        weekType = wt
                    )
                } else {
                    CourseEntity(
                        name = name.trim(),
                        dayOfWeek = day,
                        startTime = TimetableImporter.normalizeTime(start),
                        endTime = TimetableImporter.normalizeTime(end),
                        location = loc.trim(),
                        teacher = teacher.trim(),
                        weekStart = ws,
                        weekEnd = we,
                        weekType = wt
                    )
                }
                showAddDialog = false
                val conflict = courses.firstOrNull { it.id != candidate.id && TeachingCalendar.overlaps(candidate, it) }
                if (conflict != null) {
                    pendingConflict = candidate to conflict
                } else {
                    if (base != null) onUpdateCourse(candidate, ws, we, wt)
                    else onAddCourse(name, day, start, end, loc, teacher, ws, we, wt)
                    editingCourse = null
                }
            }
        )
    }

    pendingConflict?.let { (candidate, conflict) ->
        val dayLabel = WEEKDAY_NAMES[candidate.dayOfWeek] ?: ""
        AlertDialog(
            onDismissRequest = { pendingConflict = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("课程时间冲突", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "「${candidate.name}」与「${conflict.name}」在 $dayLabel ${conflict.startTime}-${conflict.endTime} 时间重叠，且教学周有交集。仍要保存吗？",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingConflict = null
                    if (candidate.id > 0L) {
                        onUpdateCourse(candidate, candidate.weekStart, candidate.weekEnd, candidate.weekType)
                    } else {
                        onAddCourse(
                            candidate.name, candidate.dayOfWeek, candidate.startTime, candidate.endTime,
                            candidate.location, candidate.teacher,
                            candidate.weekStart, candidate.weekEnd, candidate.weekType
                        )
                    }
                    editingCourse = null
                }) { Text("仍然保存") }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingConflict = null
                    showAddDialog = true
                }) { Text("返回修改") }
            }
        )
    }

    if (showImportDialog) {
        ImportTimetableDialog(
            onDismiss = { showImportDialog = false },
            onPickFile = { replace ->
                showImportDialog = false
                onPickImportFile(replace)
            },
            onConfirmText = { raw, replace ->
                showImportDialog = false
                onImportText(raw, replace)
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("清空课表", fontWeight = FontWeight.Bold) },
            text = { Text("确定要清空当前所有课程吗？清空后可通过底部提示点击「撤销」恢复。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearAll()
                    }
                ) {
                    Text("确定清空", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("取消") }
            }
        )
    }

    if (showWeekSettings) {
        WeekSettingsDialog(
            startDate = semesterStartDate,
            totalWeeks = safeTotalWeeks,
            onDismiss = { showWeekSettings = false },
            onSave = { start, total ->
                showWeekSettings = false
                onUpdateTeachingCalendar(start, total)
            }
        )
    }

    detailCourse?.let { course ->
        CourseDetailDialog(
            course = course,
            onDismiss = { detailCourse = null },
            onEdit = {
                detailCourse = null
                editingCourse = course
                addPrefillDay = course.dayOfWeek
                addPrefillTime = course.startTime
                showAddDialog = true
            },
            onDelete = {
                detailCourse = null
                onDeleteCourse(course)
            }
        )
    }

    val activeCourses = remember(courses, selectedWeek) {
        courses.filter { TeachingCalendar.isActiveInWeek(it, selectedWeek) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. 教学周 + 阳光书桌插画头部与操作栏合体卡（界面第 1 张图片）
        item(key = "teaching_week_hero") {
            IosCard(contentPadding = PaddingValues(0.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(106.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_timetable_header),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.78f),
                                        Color.White.copy(alpha = 0.25f)
                                    )
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "第 $selectedWeek 周",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF007AFF)
                                )
                                if (selectedWeek == computedWeek) {
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color(0xFF007AFF).copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            "当前周",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF007AFF),
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (semesterStartDate.isNotBlank()) {
                                    "共 $safeTotalWeeks 周 · 第1周始于 $semesterStartDate"
                                } else {
                                    "共 $safeTotalWeeks 周 · 可在教学周设置开学日"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF48484A)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.88f),
                                modifier = Modifier.bouncyClick(
                                    enabled = selectedWeek > 1,
                                    scaleDown = 0.92f
                                ) {
                                    if (selectedWeek > 1) selectedWeek -= 1
                                }
                            ) {
                                Text(
                                    "‹ 上周",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selectedWeek > 1) Color(0xFF1C1C1E) else Color(0xFFAEAEB2),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.88f),
                                modifier = Modifier.bouncyClick(
                                    enabled = selectedWeek < safeTotalWeeks,
                                    scaleDown = 0.92f
                                ) {
                                    if (selectedWeek < safeTotalWeeks) selectedWeek += 1
                                }
                            ) {
                                Text(
                                    "下周 ›",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selectedWeek < safeTotalWeeks) Color(0xFF1C1C1E) else Color(0xFFAEAEB2),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { showImportDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("导入课表", style = MaterialTheme.typography.labelLarge)
                    }
                    FilledTonalButton(
                        onClick = {
                            editingCourse = null
                            showAddDialog = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("手动加课", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = { showWeekSettings = true },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text("教学周", style = MaterialTheme.typography.labelMedium)
                    }
                    if (courses.isNotEmpty()) {
                        IconButton(
                            onClick = { showClearConfirm = true },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "清空课表",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 2. 07:00 - 21:00 连续时间轴课表卡片
        item(key = "timetable_grid_card") {
            IosCard(
                animateSize = false,
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "第 $selectedWeek 周连续时间轴",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "${activeCourses.size} 门课",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(8.dp))
                TimetableGrid(
                    courses = activeCourses,
                    onCourseClick = { detailCourse = it },
                    onEmptyCellClick = { day, hourIndex ->
                        editingCourse = null
                        addPrefillDay = day
                        addPrefillTime = String.format(Locale.CHINA, "%02d:00", 7 + hourIndex)
                        showAddDialog = true
                    }
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "左右滑动查看完整周视图；轻触空白格可快速加课，轻触课程块可编辑或删除。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp)
                )
            }
        }

        // 3. 空状态提示卡（仅在无课时展示，界面第 2 张图片，严格 <= 2 张）
        if (courses.isEmpty()) {
            item(key = "timetable_empty_all") {
                IosEmptyStateCard(
                    imageRes = R.drawable.img_empty_spot,
                    title = "课表还是空白的",
                    subtitle = "轻触上方「导入课表」一键导入 .ics / JSON / CSV，或轻触时间轴空白格直接添加"
                )
            }
        } else if (activeCourses.isEmpty()) {
            item(key = "timetable_empty_week") {
                IosEmptyStateCard(
                    imageRes = R.drawable.img_empty_spot,
                    title = "第 $selectedWeek 周暂无排课",
                    subtitle = "可轻触右上角「上周 / 下周」切换教学周查看其他周次课程"
                )
            }
        }
    }
}

@Composable
private fun TimetableGrid(
    courses: List<CourseEntity>,
    onCourseClick: (CourseEntity) -> Unit,
    onEmptyCellClick: (Int, Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        Column {
            Row(
                modifier = Modifier.height(HEADER_HEIGHT),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.width(TIME_COL_WIDTH),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "时间",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DAY_HEADERS.forEach { (zh, en) ->
                    Column(
                        modifier = Modifier.width(DAY_COL_WIDTH),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            zh,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            en,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

            Row(modifier = Modifier.height(GRID_HEIGHT)) {
                Box(
                    modifier = Modifier
                        .width(TIME_COL_WIDTH)
                        .fillMaxHeight()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        repeat(GRID_HOURS) { hourIndex ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(HOUR_HEIGHT),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                Text(
                                    String.format(Locale.CHINA, "%02d:00", 7 + hourIndex),
                                    fontSize = 9.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        "21:00",
                        fontSize = 8.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }

                for (day in 1..7) {
                    DayColumn(
                        day = day,
                        courses = courses.filter { it.dayOfWeek == day },
                        onCourseClick = onCourseClick,
                        onEmptyCellClick = onEmptyCellClick
                    )
                }
            }
        }
    }
}

@Composable
private fun DayColumn(
    day: Int,
    courses: List<CourseEntity>,
    onCourseClick: (CourseEntity) -> Unit,
    onEmptyCellClick: (Int, Int) -> Unit
) {
    Box(
        modifier = Modifier
            .width(DAY_COL_WIDTH)
            .height(GRID_HEIGHT)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            repeat(GRID_HOURS) { index ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(HOUR_HEIGHT)
                        .background(
                            if (index % 2 == 0) {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f)
                            } else {
                                Color.Transparent
                            }
                        )
                        .clickable { onEmptyCellClick(day, index) }
                )
            }
        }

        courses.forEach { course ->
            val range = TeachingCalendar.clampToGrid(course.startTime, course.endTime) ?: return@forEach
            val (startMin, endMin) = range
            val topHours = (startMin - TeachingCalendar.GRID_START_MINUTES) / 60f
            val durationHours = (endMin - startMin) / 60f
            val durationMin = endMin - startMin
            val topOffset = HOUR_HEIGHT * topHours + 2.dp
            val blockHeight = maxOf(HOUR_HEIGHT * durationHours - 4.dp, 24.dp)
            val (blockBg, textColor) = coursePalette(course.name)

            Box(
                modifier = Modifier
                    .offset(y = topOffset)
                    .padding(horizontal = 3.dp)
                    .fillMaxWidth()
                    .height(blockHeight)
                    .clip(RoundedCornerShape(11.dp))
                    .background(blockBg)
                    .bouncyClick(scaleDown = 0.95f) { onCourseClick(course) }
                    .semantics {
                        contentDescription = "${course.name}，${WEEKDAY_NAMES[day] ?: ""} ${course.startTime} 到 ${course.endTime}，${TeachingCalendar.weeksLabel(course)}"
                    }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Text(
                        text = course.name,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = textColor,
                        maxLines = if (durationMin >= 90) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 13.sp
                    )
                    if (durationMin >= 70) {
                        if (course.teacher.isNotBlank()) {
                            Text(
                                text = course.teacher,
                                fontSize = 9.sp,
                                color = textColor.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (course.location.isNotBlank()) {
                            Text(
                                text = course.location,
                                fontSize = 9.sp,
                                color = textColor.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else if (durationMin >= 55) {
                        val sub = listOf(course.location, course.teacher).firstOrNull { it.isNotBlank() }.orEmpty()
                        if (sub.isNotBlank()) {
                            Text(
                                text = sub,
                                fontSize = 8.sp,
                                color = textColor.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (durationMin >= 100) {
                        Text(
                            text = "${TeachingCalendar.weeksLabel(course)} · ${course.startTime}-${course.endTime}",
                            fontSize = 8.sp,
                            color = textColor.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseDetailDialog(
    course: CourseEntity,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val durationMin = TeachingCalendar.durationMinutes(course.startTime, course.endTime)
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text(course.name, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "时间：${WEEKDAY_NAMES[course.dayOfWeek] ?: ""} ${course.startTime} - ${course.endTime}（${durationMin} 分钟）",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "教学周：${TeachingCalendar.weeksLabel(course)}",
                    style = MaterialTheme.typography.bodyMedium
                )
                if (course.location.isNotBlank()) {
                    Text("地点：${course.location}", style = MaterialTheme.typography.bodyMedium)
                }
                if (course.teacher.isNotBlank()) {
                    Text("教师：${course.teacher}", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = onEdit) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("编辑")
                }
                TextButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("删除课程", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeekSettingsDialog(
    startDate: String,
    totalWeeks: Int,
    onDismiss: () -> Unit,
    onSave: (String, Int) -> Unit
) {
    val today = LocalDate.now()
    val defaultMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString()
    var pickedDate by remember(startDate) { mutableStateOf(startDate.ifBlank { defaultMonday }) }
    var totalText by remember(totalWeeks) { mutableStateOf(totalWeeks.toString()) }
    var showDatePicker by remember { mutableStateOf(false) }

    val normalized = TeachingCalendar.normalizeStart(pickedDate)
    val total = totalText.toIntOrNull()?.takeIf { it in 1..30 }
    val valid = normalized != null && total != null

    if (showDatePicker) {
        DatePickerModal(
            initialDate = pickedDate,
            onDismiss = { showDatePicker = false },
            onConfirm = {
                pickedDate = it
                showDatePicker = false
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("教学周设置", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "选择第 1 周内的任意一天，系统会按所在周的周一自动对齐计算。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (normalized != null) "第1周周一：$normalized" else "选择开学第一周日期"
                    )
                }
                if (normalized == null) {
                    Text(
                        "日期格式应为 yyyy-MM-dd，请通过日期选择器重新选择。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                OutlinedTextField(
                    value = totalText,
                    onValueChange = { totalText = it.filter { c -> c.isDigit() }.take(2) },
                    label = { Text("总周数（1-30）") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(16, 18, 20).forEach { n ->
                        FilterChip(
                            selected = totalText == n.toString(),
                            onClick = { totalText = n.toString() },
                            shape = RoundedCornerShape(50),
                            label = { Text("${n}周") }
                        )
                    }
                }
                if (normalized != null && total != null) {
                    val preview = TeachingCalendar.currentWeek(normalized, total, today)
                    Text(
                        "按此设置，今天是第 $preview 周。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (normalized != null && total != null) onSave(normalized, total)
                },
                enabled = valid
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
private fun AddCourseDialog(
    initialDay: Int,
    initialTime: String,
    totalWeeks: Int,
    existing: CourseEntity?,
    onDismiss: () -> Unit,
    onConfirm: (String, Int, String, String, String, String, Int, Int, String) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var day by remember(existing) { mutableIntStateOf(existing?.dayOfWeek ?: initialDay) }
    var startTime by remember(existing) { mutableStateOf(existing?.startTime ?: initialTime) }
    var endTime by remember(existing) {
        mutableStateOf(existing?.endTime ?: defaultEndTime(initialTime))
    }
    var location by remember(existing) { mutableStateOf(existing?.location ?: "") }
    var teacher by remember(existing) { mutableStateOf(existing?.teacher ?: "") }
    var weekStartText by remember(existing) { mutableStateOf((existing?.weekStart ?: 1).toString()) }
    var weekEndText by remember(existing) { mutableStateOf((existing?.weekEnd ?: totalWeeks).toString()) }
    var weekType by remember(existing) { mutableStateOf(existing?.weekType ?: "ALL") }

    var pickStart by remember { mutableStateOf(false) }
    var pickEnd by remember { mutableStateOf(false) }

    val weekStart = weekStartText.toIntOrNull()
    val weekEnd = weekEndText.toIntOrNull()
    val weeksValid = weekStart != null && weekEnd != null &&
        weekStart in 1..totalWeeks && weekEnd in 1..totalWeeks && weekStart <= weekEnd

    if (pickStart) {
        TimePickerModal(
            title = "上课开始时间",
            initialTime = startTime,
            onDismiss = { pickStart = false },
            onConfirm = {
                startTime = it
                pickStart = false
            }
        )
    }

    if (pickEnd) {
        TimePickerModal(
            title = "下课结束时间",
            initialTime = endTime,
            onDismiss = { pickEnd = false },
            onConfirm = {
                endTime = it
                pickEnd = false
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text(if (existing == null) "手动添加课程" else "编辑课程", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("课程名称（必填）") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..7).forEach { d ->
                        FilterChip(
                            selected = day == d,
                            onClick = { day = d },
                            shape = RoundedCornerShape(50),
                            label = { Text(WEEKDAY_NAMES[d] ?: "") }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { pickStart = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("开始 $startTime")
                    }
                    OutlinedButton(
                        onClick = { pickEnd = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("结束 $endTime")
                    }
                }
                Text("上课教学周（共 $totalWeeks 周）", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = weekStartText,
                        onValueChange = { weekStartText = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("起始周") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = weekEndText,
                        onValueChange = { weekEndText = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("结束周") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALL" to "全部周", "ODD" to "单周", "EVEN" to "双周").forEach { (type, label) ->
                        FilterChip(
                            selected = weekType == type,
                            onClick = { weekType = type },
                            shape = RoundedCornerShape(50),
                            label = { Text(label) }
                        )
                    }
                }
                if (!weeksValid) {
                    Text(
                        "教学周需在 1-$totalWeeks 之间，且起始周不大于结束周。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("教室 / 地点（可选）") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = teacher,
                    onValueChange = { teacher = it },
                    label = { Text("教师 / 备注（可选）") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (weekStart != null && weekEnd != null) {
                        onConfirm(name, day, startTime, endTime, location, teacher, weekStart, weekEnd, weekType)
                    }
                },
                enabled = name.isNotBlank() && weeksValid
            ) {
                Text(if (existing == null) "保存" else "保存修改")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

private fun defaultEndTime(start: String): String {
    val total = (TeachingCalendar.toMinutes(start) + 45).coerceAtMost(23 * 60 + 59)
    return String.format(Locale.CHINA, "%02d:%02d", total / 60, total % 60)
}

@Composable
private fun ImportTimetableDialog(
    onDismiss: () -> Unit,
    onPickFile: (Boolean) -> Unit,
    onConfirmText: (String, Boolean) -> Unit
) {
    var rawText by remember { mutableStateOf("") }
    var replaceExisting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("课表数据导入接口", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "支持 3 种标准课表格式自动识别：\n1. iCalendar (.ics) 日历文件\n2. JSON 数组接口 (name, dayOfWeek, startTime, endTime, location，可选 weekStart/weekEnd/weekType)\n3. CSV 文本 (课程名,星期,开始时间,结束时间,地点,教师,起始周,结束周,单双周)",
                    style = MaterialTheme.typography.bodySmall
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { onPickFile(replaceExisting) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("选择本地文件")
                    }
                    OutlinedButton(
                        onClick = { rawText = TimetableImporter.SAMPLE_JSON },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("填入示例 JSON")
                    }
                }
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    label = { Text("或直接在此粘贴 JSON / ICS / CSV 数据") },
                    minLines = 5,
                    maxLines = 8,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = replaceExisting,
                        onCheckedChange = { replaceExisting = it }
                    )
                    Text("导入前清空现有课表", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirmText(rawText, replaceExisting) },
                enabled = rawText.isNotBlank()
            ) {
                Text("解析并导入")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        }
    )
}

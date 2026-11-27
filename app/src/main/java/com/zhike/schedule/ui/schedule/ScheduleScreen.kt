package com.zhike.schedule.ui.schedule

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhike.schedule.data.BgConfig
import com.zhike.schedule.data.CourseEntity
import com.zhike.schedule.data.formatWeekRange
import com.zhike.schedule.data.shiftDays
import com.zhike.schedule.ui.settings.BackgroundDialog
import com.zhike.schedule.ui.theme.ZhikeRadius
import com.zhike.schedule.ui.theme.ZhikeSpace
import com.zhike.schedule.ui.theme.ZhikeType
import com.zhike.schedule.ui.theme.appDarkTheme
import kotlinx.coroutines.delay
import java.util.Calendar

@Composable
fun ScheduleScreen(
    viewModel: ScheduleViewModel,
    onOpenBrowser: () -> Unit
) {
    val context = LocalContext.current
    val dark = appDarkTheme()

    val courses by viewModel.courses.collectAsState()
    val timeSlots by viewModel.timeSlots.collectAsState()
    val currentWeek by viewModel.week.collectAsState()
    val config by viewModel.config.collectAsState()
    val bgConfig by viewModel.bgConfig.collectAsState()

    var editorVisible by remember { mutableStateOf(false) }
    var editingCourse by remember { mutableStateOf<CourseEntity?>(null) }
    var presetDay by remember { mutableStateOf<Int?>(null) }
    var presetNode by remember { mutableStateOf<Int?>(null) }
    var detailCourse by remember { mutableStateOf<CourseEntity?>(null) }
    var bgDialogVisible by remember { mutableStateOf(false) }
    var weekJumpVisible by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val bytes = readBytesFrom(context, uri)
        if (bytes == null) {
            viewModel.notify("读取文件失败")
        } else {
            viewModel.openFile(displayNameOf(context, uri), bytes)
        }
    }

    // 背景图选择：拿持久化读权限，重启后仍可用
    val bgLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        viewModel.saveBackground(bgConfig.copy(uri = uri.toString()))
    }

    val maxNode = remember(timeSlots, courses) {
        maxOf(timeSlots.size, courses.maxOfOrNull { it.endNode } ?: 0, 1)
    }
    val slotByNode = remember(timeSlots) { timeSlots.associateBy { it.node } }

    val minuteOfDay = rememberMinuteOfDay()
    val todayIndex = remember(minuteOfDay) { todayWeekdayIndex() }
    val todayWeek = remember(config, minuteOfDay) {
        if (config.firstWeekStart > 0) {
            config.weekOfDay(System.currentTimeMillis()).coerceIn(1, config.totalWeeks)
        } else {
            1
        }
    }
    val isCurrentWeek = currentWeek == todayWeek

    val dayDates = remember(config, currentWeek) {
        val monday = config.mondayOf(currentWeek)
        List(7) { shiftDays(monday, it) }
    }
    val weekRangeText = remember(config, currentWeek) {
        val (start, end) = config.weekRange(currentWeek)
        formatWeekRange(start, end)
    }

    val moment = remember(courses, timeSlots, isCurrentWeek, todayIndex, currentWeek, minuteOfDay) {
        if (isCurrentWeek) {
            nextCourseMoment(courses, timeSlots, todayIndex, currentWeek, minuteOfDay)
        } else {
            null
        }
    }
    val nowOffset = remember(timeSlots, isCurrentWeek, minuteOfDay) {
        if (isCurrentWeek) {
            nowLineOffset(
                slots = timeSlots,
                minuteOfDay = minuteOfDay,
                rowHeight = GridMetrics.Standard.rowHeight,
                headerHeight = GridMetrics.Standard.dayHeaderHeight
            )
        } else {
            null
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingCourse = null
                    presetDay = null
                    presetNode = null
                    editorVisible = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Default.Add, contentDescription = "添加课程")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            ScheduleHeader(
                termName = config.termName,
                week = currentWeek,
                rangeText = weekRangeText,
                canPrevious = currentWeek > 1,
                canNext = currentWeek < config.totalWeeks,
                onPrevious = viewModel::previousWeek,
                onNext = viewModel::nextWeek,
                onToday = viewModel::jumpToToday,
                onOpenWeekPicker = { weekJumpVisible = true }
            )

            if (courses.isNotEmpty() && isCurrentWeek) {
                TodayBar(
                    moment = moment,
                    slots = slotByNode,
                    minuteOfDay = minuteOfDay,
                    onOpen = { detailCourse = it },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            if (courses.isEmpty()) {
                EmptyScheduleCard(
                    onOpenBrowser = onOpenBrowser,
                    onImportFile = { importLauncher.launch(arrayOf("*/*")) },
                    onAdd = {
                        editingCourse = null
                        presetDay = null
                        presetNode = null
                        editorVisible = true
                    }
                )
            }

            WeekGrid(
                courses = courses,
                slotByNode = slotByNode,
                maxNode = maxNode,
                week = currentWeek,
                dayDates = dayDates,
                todayIndex = todayIndex,
                dark = dark,
                bgConfig = bgConfig,
                nowOffset = nowOffset,
                onCourseClick = { detailCourse = it },
                onEmptyClick = { day, node ->
                    editingCourse = null
                    presetDay = day
                    presetNode = node
                    editorVisible = true
                },
                onLongPressGrid = { bgDialogVisible = true },
                onSwipeWeek = { direction ->
                    if (direction > 0) viewModel.nextWeek() else viewModel.previousWeek()
                },
                modifier = Modifier.weight(1f)
            )
        }
    }

    detailCourse?.let { course ->
        CourseDetailSheet(
            course = course,
            week = currentWeek,
            slots = slotByNode,
            dark = dark,
            onDismiss = { detailCourse = null },
            onEdit = {
                detailCourse = null
                editingCourse = course
                presetDay = null
                presetNode = null
                editorVisible = true
            },
            onDelete = {
                detailCourse = null
                viewModel.deleteWithUndo(course)
            }
        )
    }

    if (editorVisible) {
        CourseEditorDialog(
            initial = editingCourse,
            presetDay = presetDay,
            presetNode = presetNode,
            maxNode = maxNode,
            onDismiss = { editorVisible = false },
            onSave = {
                viewModel.save(it)
                editorVisible = false
            },
            onDelete = {
                viewModel.deleteWithUndo(it)
                editorVisible = false
            }
        )
    }

    if (bgDialogVisible) {
        BackgroundDialog(
            current = bgConfig,
            dark = dark,
            onDismiss = { bgDialogVisible = false },
            onPickImage = {
                bgDialogVisible = false
                bgLauncher.launch(arrayOf("image/*"))
            },
            onMaskChange = { viewModel.saveBackground(bgConfig.copy(mask = it)) },
            onClear = {
                viewModel.saveBackground(BgConfig(mask = bgConfig.mask))
                bgDialogVisible = false
            }
        )
    }

    if (weekJumpVisible) {
        WeekJumpPanel(
            totalWeeks = config.totalWeeks,
            current = currentWeek,
            onDismiss = { weekJumpVisible = false },
            onJump = {
                viewModel.jumpToWeek(it)
                weekJumpVisible = false
            }
        )
    }
}

@Composable
private fun ScheduleHeader(
    termName: String,
    week: Int,
    rangeText: String,
    canPrevious: Boolean,
    canNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onOpenWeekPicker: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 10.dp, top = 10.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onOpenWeekPicker)
        ) {
            Text(
                termName,
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "第 $week 周",
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Text(
                    "▾",
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp, top = 4.dp)
                )
            }
            Text(
                rangeText,
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 1.dp)
            )
        }

        IconButton(onClick = onPrevious, enabled = canPrevious) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "上一周")
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onToday)
        ) {
            Text(
                "今天",
                style = ZhikeType.label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        IconButton(onClick = onNext, enabled = canNext) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "下一周")
        }
    }
}

@Composable
private fun EmptyScheduleCard(
    onOpenBrowser: () -> Unit,
    onImportFile: () -> Unit,
    onAdd: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(ZhikeRadius.lg),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(modifier = Modifier.padding(ZhikeSpace.lg)) {
            Text("这张课表还是空的", style = ZhikeType.title)
            Text(
                "从教务网站导入、选一个课表文件，或手动添加第一门课。",
                style = ZhikeType.caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = ZhikeSpace.md),
                horizontalArrangement = Arrangement.spacedBy(ZhikeSpace.sm)
            ) {
                EmptyAction("教务网站", onOpenBrowser, Modifier.weight(1f))
                EmptyAction("课表文件", onImportFile, Modifier.weight(1f))
                EmptyAction("手动添加", onAdd, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun EmptyAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            label,
            style = ZhikeType.label,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp)
        )
    }
}

@Composable
private fun rememberMinuteOfDay(): Int {
    var minute by remember { mutableStateOf(currentMinuteOfDay()) }
    LaunchedEffect(Unit) {
        while (true) {
            val now = currentMinuteOfDay()
            if (now != minute) minute = now
            delay(30_000)
        }
    }
    return minute
}

private fun currentMinuteOfDay(): Int {
    val calendar = Calendar.getInstance()
    return calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
}

/** 1 = 周一 … 7 = 周日 */
private fun todayWeekdayIndex(): Int {
    val dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
    return if (dow == Calendar.SUNDAY) 7 else dow - 1
}

private fun readBytesFrom(context: Context, uri: Uri): ByteArray? = runCatching {
    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
}.getOrNull()

/** 取用户选中文件的显示名，用于在导入预览里回显「从哪个文件来的」 */
private fun displayNameOf(context: Context, uri: Uri): String = runCatching {
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
        if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
    }
}.getOrNull() ?: uri.lastPathSegment.orEmpty()

/**
 * 跳周面板：网格点选 + 滑动条 + 数字输入三种方式放在同一个面板里，
 * 状态实时互通。P3 会换成横向周次条。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeekJumpPanel(
    totalWeeks: Int,
    current: Int,
    onDismiss: () -> Unit,
    onJump: (Int) -> Unit
) {
    var selected by remember { mutableStateOf(current) }
    var input by remember { mutableStateOf(current.toString()) }

    fun syncFromInput(text: String) {
        input = text
        text.toIntOrNull()?.let { if (it in 1..totalWeeks) selected = it }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "跳转到指定周",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "当前第 $current 周",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            val rows = (totalWeeks + 5) / 6
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (row in 0 until rows) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (col in 0 until 6) {
                            val week = row * 6 + col + 1
                            if (week > totalWeeks) {
                                Spacer(modifier = Modifier.weight(1f))
                                continue
                            }
                            val isSelected = week == selected
                            val isCurrent = week == current
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = when {
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    isCurrent -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable {
                                        selected = week
                                        input = week.toString()
                                    }
                            ) {
                                Text(
                                    "$week",
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected || isCurrent) {
                                        FontWeight.SemiBold
                                    } else {
                                        FontWeight.Normal
                                    },
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else if (isCurrent) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 9.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Slider(
                value = selected.toFloat(),
                onValueChange = { value ->
                    val v = value.toInt().coerceIn(1, totalWeeks)
                    selected = v
                    input = v.toString()
                },
                valueRange = 1f..totalWeeks.toFloat(),
                steps = (totalWeeks - 2).coerceAtLeast(0)
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("第 1 周", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    "第 $totalWeeks 周",
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input,
                    onValueChange = ::syncFromInput,
                    singleLine = true,
                    label = { Text("周数") },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    modifier = Modifier.width(120.dp)
                )
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    selected = current
                    input = current.toString()
                }) {
                    Text("回到本周")
                }
                TextButton(
                    onClick = { onJump(selected) },
                    enabled = selected in 1..totalWeeks
                ) {
                    Text("跳转", fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

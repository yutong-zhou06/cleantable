package com.zhike.schedule.ui.schedule

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhike.schedule.data.BgConfig
import com.zhike.schedule.data.CourseEntity
import com.zhike.schedule.data.ScheduleViewMode
import com.zhike.schedule.data.UiPrefs
import com.zhike.schedule.data.formatDayNumber
import com.zhike.schedule.data.formatWeekRange
import com.zhike.schedule.data.shiftDays
import com.zhike.schedule.ui.common.Pill
import com.zhike.schedule.ui.common.SegmentedControl
import com.zhike.schedule.ui.settings.BackgroundDialog
import com.zhike.schedule.ui.theme.ZhikeRadius
import com.zhike.schedule.ui.theme.ZhikeSpace
import com.zhike.schedule.ui.theme.ZhikeType
import com.zhike.schedule.ui.theme.appDarkTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

private val WEEKDAY_LABELS = listOf("一", "二", "三", "四", "五", "六", "日")

@Composable
fun ScheduleScreen(
    viewModel: ScheduleViewModel,
    onOpenBrowser: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dark = appDarkTheme()

    val courses by viewModel.courses.collectAsState()
    val timeSlots by viewModel.timeSlots.collectAsState()
    val currentWeek by viewModel.week.collectAsState()
    val config by viewModel.config.collectAsState()
    val bgConfig by viewModel.bgConfig.collectAsState()

    var viewMode by remember { mutableStateOf(UiPrefs.viewMode(context)) }
    var showNonCurrent by remember { mutableStateOf(UiPrefs.showNonCurrent(context)) }

    var editorVisible by remember { mutableStateOf(false) }
    var editingCourse by remember { mutableStateOf<CourseEntity?>(null) }
    var presetDay by remember { mutableStateOf<Int?>(null) }
    var presetNode by remember { mutableStateOf<Int?>(null) }
    var detailCourse by remember { mutableStateOf<CourseEntity?>(null) }
    var bgDialogVisible by remember { mutableStateOf(false) }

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

    val pagerState = rememberPagerState(
        initialPage = (todayIndex - 1).coerceIn(0, 6),
        pageCount = { 7 }
    )
    val selectedDay = pagerState.currentPage + 1

    // 切到日视图时回到今天；周视图不干预用户当前周次
    LaunchedEffect(viewMode) {
        if (viewMode == ScheduleViewMode.DAY) {
            pagerState.scrollToPage((todayIndex - 1).coerceIn(0, 6))
        }
    }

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

    val showTodayBar = courses.isNotEmpty() &&
        isCurrentWeek &&
        (viewMode == ScheduleViewMode.WEEK || selectedDay == todayIndex)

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
                onToday = viewModel::jumpToToday
            )

            ViewControlsRow(
                viewMode = viewMode,
                onViewModeChange = {
                    viewMode = it
                    UiPrefs.saveViewMode(context, it)
                },
                showNonCurrent = showNonCurrent,
                onShowNonCurrentChange = {
                    showNonCurrent = it
                    UiPrefs.saveShowNonCurrent(context, it)
                }
            )

            WeekStrip(
                totalWeeks = config.totalWeeks,
                currentWeek = currentWeek,
                onSelect = viewModel::jumpToWeek
            )

            if (showTodayBar) {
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

            if (viewMode == ScheduleViewMode.WEEK) {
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
                    showNonCurrent = showNonCurrent,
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
            } else {
                DaySelector(
                    dates = dayDates,
                    todayIndex = todayIndex,
                    selectedDay = selectedDay,
                    onSelect = { day ->
                        scope.launch { pagerState.animateScrollToPage(day - 1) }
                    }
                )
                DaySchedulePager(
                    pagerState = pagerState,
                    courses = courses,
                    slots = slotByNode,
                    week = currentWeek,
                    showNonCurrent = showNonCurrent,
                    todayIndex = todayIndex,
                    isCurrentWeek = isCurrentWeek,
                    minuteOfDay = minuteOfDay,
                    dark = dark,
                    onCourseClick = { detailCourse = it },
                    modifier = Modifier.weight(1f)
                )
            }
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
    onToday: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 10.dp, top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                termName,
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "第 $week 周",
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 2.dp)
            )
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
private fun ViewControlsRow(
    viewMode: ScheduleViewMode,
    onViewModeChange: (ScheduleViewMode) -> Unit,
    showNonCurrent: Boolean,
    onShowNonCurrentChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SegmentedControl(
            options = listOf("周", "日"),
            selectedIndex = if (viewMode == ScheduleViewMode.WEEK) 0 else 1,
            onSelect = {
                onViewModeChange(
                    if (it == 0) ScheduleViewMode.WEEK else ScheduleViewMode.DAY
                )
            },
            modifier = Modifier.width(120.dp)
        )

        Spacer(Modifier.weight(1f))

        val onlyCurrent = !showNonCurrent
        Surface(
            shape = RoundedCornerShape(50),
            color = if (onlyCurrent) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable { onShowNonCurrentChange(!showNonCurrent) }
        ) {
            Text(
                "只看本周",
                style = ZhikeType.label,
                color = if (onlyCurrent) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun WeekStrip(
    totalWeeks: Int,
    currentWeek: Int,
    onSelect: (Int) -> Unit
) {
    val listState = rememberLazyListState()

    LaunchedEffect(currentWeek, totalWeeks) {
        val target = (currentWeek - 1).coerceIn(0, (totalWeeks - 1).coerceAtLeast(0))
        listState.animateScrollToItem(target)
    }

    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
    ) {
        items(weekNumbers(totalWeeks), key = { it }) { week ->
            Pill(
                text = "$week",
                selected = week == currentWeek,
                onClick = { onSelect(week) }
            )
        }
    }
}

@Composable
private fun DaySelector(
    dates: List<Long>,
    todayIndex: Int,
    selectedDay: Int,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        for (day in 1..7) {
            val selected = day == selectedDay
            val isToday = day == todayIndex
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelect(day) }
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        WEEKDAY_LABELS[day - 1],
                        style = ZhikeType.caption,
                        color = when {
                            selected -> MaterialTheme.colorScheme.onPrimary
                            isToday -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Text(
                        formatDayNumber(dates[day - 1]),
                        style = ZhikeType.label,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = when {
                            selected -> MaterialTheme.colorScheme.onPrimary
                            isToday -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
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

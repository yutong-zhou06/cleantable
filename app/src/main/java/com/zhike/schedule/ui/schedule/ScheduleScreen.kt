package com.zhike.schedule.ui.schedule

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhike.schedule.data.BgConfig
import com.zhike.schedule.data.CourseEntity
import com.zhike.schedule.data.UiPrefs
import com.zhike.schedule.data.formatWeekRange
import com.zhike.schedule.data.shiftDays
import com.zhike.schedule.ui.common.Pill
import com.zhike.schedule.ui.common.displayNameSafely
import com.zhike.schedule.ui.common.readBytesFromSafely
import com.zhike.schedule.ui.settings.BackgroundDialog
import com.zhike.schedule.ui.theme.ZhikeRadius
import com.zhike.schedule.ui.theme.ZhikeSpace
import com.zhike.schedule.ui.theme.ZhikeType
import com.zhike.schedule.ui.theme.appDarkTheme
import java.util.Calendar
import kotlin.math.abs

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

    var onlyCurrentWeek by remember { mutableStateOf(UiPrefs.onlyCurrentWeek(context)) }
    var weekStripVisible by remember { mutableStateOf(false) }

    var courseStyle by remember { mutableStateOf(UiPrefs.courseStyle(context)) }
    var density by remember { mutableStateOf(UiPrefs.scheduleDensity(context)) }
    var courseBlockInfo by remember { mutableStateOf(UiPrefs.courseBlockInfo(context)) }
    val metrics = remember(courseStyle, density) { gridMetrics(courseStyle, density) }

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
        val bytes = readBytesFromSafely(context, uri)
        if (bytes == null) {
            viewModel.notify("读取文件失败")
        } else {
            viewModel.openFile(displayNameSafely(context, uri), bytes)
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

    val todayIndex = remember { todayWeekdayIndex() }
    val todayWeek = remember(config) {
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

    val pullThresholdPx = with(LocalDensity.current) { 180.dp.toPx() }
    val hideThresholdPx = with(LocalDensity.current) { 80.dp.toPx() }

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
                weekStripVisible = weekStripVisible,
                onPrevious = viewModel::previousWeek,
                onNext = viewModel::nextWeek,
                onToday = viewModel::jumpToToday,
                onToggleWeekStrip = { weekStripVisible = !weekStripVisible }
            )

            FilterRow(
                onlyCurrentWeek = onlyCurrentWeek,
                onToggle = {
                    onlyCurrentWeek = it
                    UiPrefs.saveOnlyCurrentWeek(context, it)
                }
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .pointerInput(pullThresholdPx, hideThresholdPx) {
                        // Initial 阶段只观察、不消费：先于滚动和点击拿到位移，
                        // 所以不会被课程块/滚动容器吞掉，也不影响横滑和点击。
                        awaitEachGesture {
                            val down = awaitFirstDown(
                                requireUnconsumed = false,
                                pass = PointerEventPass.Initial
                            )
                            var dy = 0f
                            var dx = 0f
                            val pointerId = down.id
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == pointerId }
                                    ?: break
                                dy += change.positionChange().y
                                dx += change.positionChange().x
                                if (!change.pressed) break
                            }
                            when {
                                // 明显下拉，展开周次条
                                dy > pullThresholdPx && abs(dy) > abs(dx) * 2f -> {
                                    weekStripVisible = true
                                }

                                // 周次条展开时明显上滑，收起
                                weekStripVisible && dy < -hideThresholdPx &&
                                    abs(dy) > abs(dx) * 1.5f -> {
                                    weekStripVisible = false
                                }
                            }
                        }
                    }
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    AnimatedVisibility(
                        visible = weekStripVisible,
                        enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                        exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()
                    ) {
                        WeekStrip(
                            totalWeeks = config.totalWeeks,
                            currentWeek = currentWeek,
                            onSelect = {
                                viewModel.jumpToWeek(it)
                                weekStripVisible = false
                            }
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
                        todayIndex = if (isCurrentWeek) todayIndex else -1,
                        dark = dark,
                        courseStyle = courseStyle,
                        courseBlockInfo = courseBlockInfo,
                        bgConfig = bgConfig,
                        showNonCurrent = !onlyCurrentWeek,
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
                        modifier = Modifier.weight(1f),
                        metrics = metrics
                    )
                }
            }
        }
    }

    detailCourse?.let { course ->
        CourseDetailSheet(
            course = course,
            slots = slotByNode,
            dark = dark,
            courseStyle = courseStyle,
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
            courseBlockInfo = courseBlockInfo,
            onCourseBlockInfoChange = {
                courseBlockInfo = it
                UiPrefs.saveCourseBlockInfo(context, it)
            },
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
    weekStripVisible: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
    onToggleWeekStrip: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 10.dp, top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onToggleWeekStrip)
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(top = 2.dp)
                )
                Text(
                    if (weekStripVisible) "▴" else "▾",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp, top = 4.dp)
                )
            }
            Text(
                rangeText,
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 1.dp)
            )
        }

        IconButton(onClick = onPrevious, enabled = canPrevious) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "上一周")
        }
        Box(
            modifier = Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onToday),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    "今天",
                    style = ZhikeType.label,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
        IconButton(onClick = onNext, enabled = canNext) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "下一周")
        }
    }
}

@Composable
private fun FilterRow(
    onlyCurrentWeek: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 14.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .clip(RoundedCornerShape(50))
                .clickable { onToggle(!onlyCurrentWeek) },
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = if (onlyCurrentWeek) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                }
            ) {
                Text(
                    "只看本周",
                    style = ZhikeType.label,
                    color = if (onlyCurrentWeek) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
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

/** 1 = 周一 … 7 = 周日 */
private fun todayWeekdayIndex(): Int {
    val dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
    return if (dow == Calendar.SUNDAY) 7 else dow - 1
}

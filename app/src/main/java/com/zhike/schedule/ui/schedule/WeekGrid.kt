package com.zhike.schedule.ui.schedule

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhike.schedule.data.BgConfig
import com.zhike.schedule.data.CourseBlockInfo
import com.zhike.schedule.data.CourseEntity
import com.zhike.schedule.data.CourseStyle
import com.zhike.schedule.data.TimeSlotEntity
import com.zhike.schedule.data.formatDayNumber
import com.zhike.schedule.ui.theme.courseColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

private val WEEKDAY_LABELS = listOf("一", "二", "三", "四", "五", "六", "日")

/**
 * 周视图网格。
 *
 * 背景图只铺这片区域（星期表头 + 网格），顶部学期/周次区域保持干净。
 * 连堂用「游标推进」，重叠课程交给 groupByOverlap 分组后等宽分栏。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WeekGrid(
    courses: List<CourseEntity>,
    slotByNode: Map<Int, TimeSlotEntity>,
    maxNode: Int,
    week: Int,
    dayDates: List<Long>,
    todayIndex: Int,
    dark: Boolean,
    courseStyle: CourseStyle,
    courseBlockInfo: CourseBlockInfo,
    bgConfig: BgConfig,
    showNonCurrent: Boolean,
    onCourseClick: (CourseEntity) -> Unit,
    onEmptyClick: (day: Int, node: Int) -> Unit,
    onLongPressGrid: () -> Unit,
    onSwipeWeek: (direction: Int) -> Unit,
    modifier: Modifier = Modifier,
    metrics: GridMetrics = GridMetrics.Standard
) {
    val backdrop = rememberBackdropBitmap(bgConfig.uri)

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                // 水平累计拖动超过阈值判定为翻周；竖向滚动与课程块点击不受影响
                var totalDrag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onDragEnd = {
                        if (abs(totalDrag) > 60f) {
                            onSwipeWeek(if (totalDrag < 0) 1 else -1)
                        }
                    },
                    onHorizontalDrag = { _, amount -> totalDrag += amount }
                )
            }
    ) {
        if (backdrop != null) {
            Image(
                bitmap = backdrop.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            // 蒙层：浅色盖白、深色盖黑；低蒙层时额外垫一层基底色，
            // 保证滑到最淡时课程文字依然可读
            val baseMask = if (bgConfig.mask < 0.4f) 0.22f else 0f
            val maskColor = if (dark) Color.Black else Color.White
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(maskColor.copy(alpha = bgConfig.mask))
            )
            if (baseMask > 0f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(maskColor.copy(alpha = baseMask))
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .width(metrics.timeColumnWidth)
                                .height(metrics.dayHeaderHeight),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "时间",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        WEEKDAY_LABELS.forEachIndexed { index, label ->
                            val isToday = index + 1 == todayIndex
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(metrics.dayHeaderHeight),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    label,
                                    fontSize = 10.5.sp,
                                    color = if (isToday) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Text(
                                    formatDayNumber(dayDates[index]),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isToday) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.width(metrics.timeColumnWidth)) {
                            for (node in 1..maxNode) {
                                val slot = slotByNode[node]
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(metrics.rowHeight),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    if (slot != null && metrics.showTimeRange) {
                                        Text(
                                            slot.startTime,
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Text(
                                            slot.endTime,
                                            fontSize = 8.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    } else {
                                        Text(
                                            "$node",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        for (day in 1..7) {
                            DayColumn(
                                day = day,
                                week = week,
                                courses = courses,
                                maxNode = maxNode,
                                isToday = day == todayIndex,
                                dark = dark,
                                courseStyle = courseStyle,
                                courseBlockInfo = courseBlockInfo,
                                metrics = metrics,
                                showNonCurrent = showNonCurrent,
                                onCourseClick = onCourseClick,
                                onEmptyClick = onEmptyClick,
                                onLongPressGrid = onLongPressGrid,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(88.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DayColumn(
    day: Int,
    week: Int,
    courses: List<CourseEntity>,
    maxNode: Int,
    isToday: Boolean,
    dark: Boolean,
    courseStyle: CourseStyle,
    courseBlockInfo: CourseBlockInfo,
    metrics: GridMetrics,
    showNonCurrent: Boolean,
    onCourseClick: (CourseEntity) -> Unit,
    onEmptyClick: (day: Int, node: Int) -> Unit,
    onLongPressGrid: () -> Unit,
    modifier: Modifier = Modifier
) {
    val groups = remember(courses, day, week, maxNode, showNonCurrent) {
        courses
            .filter { it.dayOfWeek == day && (showNonCurrent || it.activeIn(week)) }
            .sortedBy { it.startNode }
            .groupByOverlap(maxNode)
    }

    Column(modifier = modifier) {
        var node = 1
        for (group in groups) {
            val groupStart = group.first().startNode
            while (node < groupStart) {
                EmptyCell(
                    height = metrics.rowHeight,
                    isToday = isToday,
                    description = "周${WEEKDAY_LABELS[day - 1]} 第 $node 节，添加课程",
                    onClick = { onEmptyClick(day, node) },
                    onLongClick = onLongPressGrid
                )
                node++
            }

            val groupEnd = group.maxOf { it.endNode.coerceAtMost(maxNode) }
            val span = groupEnd - groupStart + 1
            val blockHeight = metrics.rowHeight * span

            if (group.size == 1) {
                CourseBlock(
                    course = group.first(),
                    height = blockHeight,
                    dark = dark,
                    courseStyle = courseStyle,
                    courseBlockInfo = courseBlockInfo,
                    metrics = metrics,
                    ghost = !group.first().activeIn(week),
                    onClick = { onCourseClick(group.first()) },
                    onLongClick = onLongPressGrid
                )
            } else {
                SplitCourseBlock(
                    group = group,
                    height = blockHeight,
                    dark = dark,
                    courseStyle = courseStyle,
                    metrics = metrics,
                    week = week,
                    onCourseClick = onCourseClick,
                    onLongClick = onLongPressGrid
                )
            }

            node = groupStart + span
        }
        while (node <= maxNode) {
            EmptyCell(
                height = metrics.rowHeight,
                isToday = isToday,
                description = "周${WEEKDAY_LABELS[day - 1]} 第 $node 节，添加课程",
                onClick = { onEmptyClick(day, node) },
                onLongClick = onLongPressGrid
            )
            node++
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CourseBlock(
    course: CourseEntity,
    height: Dp,
    dark: Boolean,
    courseStyle: CourseStyle,
    courseBlockInfo: CourseBlockInfo,
    metrics: GridMetrics,
    ghost: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val colors = remember(course.colorArgb, dark, courseStyle) {
        courseColors(course.colorArgb, dark, courseStyle)
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = tween(120),
        label = "coursePress"
    )
    val highFontScale = LocalDensity.current.fontScale >= 1.4f
    val showDetails = !highFontScale && height.value >= metrics.rowHeight.value * 1.6f
    // 信息档位由用户在「外观 / 长按课表」里选择：
    // 简洁只留课程名；标准加教室；详细再含教师。
    // 教室在窄格里最多两行，宁可占高也不省略具体地点。
    // 单节块太矮，任何档位都只显示一行教室，避免把课程名挤没。
    // 教室可用行数：先按文字长度估算实际需要几行，再受块高限制。
    // 估算值偏小会让教室被裁；偏大会挤掉课程名，这里取实际渲染宽度保守估算。
    val roomLineCap = if (courseBlockInfo == CourseBlockInfo.DETAILED) 3 else 4
    val roomText = displayRoom(course.room)
    val roomLines = if (showDetails) {
        val screenWidthDp = LocalConfiguration.current.screenWidthDp.toFloat()
        val dayWidth = ((screenWidthDp - metrics.timeColumnWidth.value) / 7f)
            .coerceAtLeast(24f)
        val textWidth = (dayWidth - 11f).coerceAtLeast(16f)
        val estimated = estimateTextLines(roomText, textWidth, metrics.courseRoomSize.value)
        val byHeight = ((height.value - 6f - metrics.courseNameLineHeight.value * 2f) /
            metrics.courseRoomLineHeight.value)
            .toInt()
        estimated.coerceAtMost(byHeight).coerceIn(1, roomLineCap)
    } else {
        1
    }
    val metaLines: List<MetaLine> = when {
        highFontScale || courseBlockInfo == CourseBlockInfo.COMPACT -> emptyList()
        else -> buildList {
            if (course.room.isNotBlank()) {
                add(MetaLine(roomText, roomLines, autoFit = true))
            }
            if (showDetails &&
                courseBlockInfo == CourseBlockInfo.DETAILED &&
                course.teacher.isNotBlank()
            ) {
                add(MetaLine(course.teacher, 1, autoFit = false))
            }
        }
    }
    val metaHeight =
        (metrics.courseRoomLineHeight.value * metaLines.sumOf { it.maxLines }).dp
    val nameHeight = (height - metaHeight - 8.dp).coerceAtLeast(20.dp)
    // 名称统一字号，最多 8 个字；行数按剩余高度取整，至少一行。
    val nameMaxLines = (nameHeight.value / metrics.courseNameLineHeight.value)
        .toInt()
        .coerceIn(1, 4)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .padding(1.5.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .alpha(if (ghost) 0.45f else 1f)
            .clip(RoundedCornerShape(9.dp))
            .background(colors.container)
            .semantics(mergeDescendants = true) {
                contentDescription = describeCourse(course, ghost)
            }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = "查看课程详情",
                onLongClickLabel = "课表背景",
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(colors.accent)
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(start = 3.dp, end = 2.dp, top = 3.dp, bottom = 3.dp),
            verticalArrangement = Arrangement.Top
        ) {
            Text(
                text = truncateCourseName(course.name),
                fontSize = metrics.courseNameSize,
                lineHeight = metrics.courseNameLineHeight,
                fontWeight = FontWeight.SemiBold,
                color = colors.content,
                maxLines = nameMaxLines,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
            metaLines.forEach { line ->
                MetaText(
                    text = line.text,
                    maxLines = line.maxLines,
                    autoFit = line.autoFit,
                    preferredSize = metrics.courseRoomSize,
                    minSize = 8.sp,
                    lineHeight = metrics.courseRoomLineHeight,
                    color = colors.content.copy(alpha = 0.72f)
                )
            }
        }
    }
}

/** 课程块里的一行附加信息。maxLines 给较长的教室留行数，autoFit 允许在放不下时缩小字号。 */
private data class MetaLine(val text: String, val maxLines: Int, val autoFit: Boolean)

/**
 * 附加信息文本。教室（autoFit）在给定行数内先按首选字号排版，
 * 放不下就逐级缩小到 8sp，尽量避免把楼栋楼层省略掉。
 */
@Composable
private fun MetaText(
    text: String,
    maxLines: Int,
    autoFit: Boolean,
    preferredSize: TextUnit,
    minSize: TextUnit,
    lineHeight: TextUnit,
    color: Color
) {
    if (!autoFit) {
        Text(
            text,
            fontSize = preferredSize,
            lineHeight = lineHeight,
            color = color,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 1.dp)
        )
        return
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 1.dp)
    ) {
        val widthPx = with(LocalDensity.current) { maxWidth.toPx() }.toInt()
        val measurer = rememberTextMeasurer()
        var chosen = preferredSize
        var size = preferredSize.value
        while (size >= minSize.value) {
            val result = measurer.measure(
                text = AnnotatedString(text),
                style = TextStyle(fontSize = size.sp, lineHeight = lineHeight),
                overflow = TextOverflow.Ellipsis,
                maxLines = maxLines,
                constraints = Constraints(maxWidth = widthPx)
            )
            if (!result.hasVisualOverflow) {
                chosen = size.sp
                break
            }
            size -= 0.5f
        }
        Text(
            text = text,
            fontSize = chosen,
            lineHeight = lineHeight,
            color = color,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * 同一时段有 N 门课时，等宽并排。
 *
 * 块高取整组的跨度，组内各课按数量均分宽度 —— 这是刻意的简化：
 * 严格按各自的起止节次定位会出现错位，窄格子里反而更难看清。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SplitCourseBlock(
    group: List<CourseEntity>,
    height: Dp,
    dark: Boolean,
    courseStyle: CourseStyle,
    metrics: GridMetrics,
    week: Int,
    onCourseClick: (CourseEntity) -> Unit,
    onLongClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .padding(1.5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            for (course in group) {
                val colors = remember(course.colorArgb, dark, courseStyle) {
                    courseColors(course.colorArgb, dark, courseStyle)
                }
                val ghost = !course.activeIn(week)
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val scale by animateFloatAsState(
                    targetValue = if (pressed) 0.92f else 1f,
                    animationSpec = tween(120),
                    label = "splitPress"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .alpha(if (ghost) 0.45f else 1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(colors.container)
                        .semantics(mergeDescendants = true) {
                            contentDescription = describeCourse(course, ghost)
                        }
                        .combinedClickable(
                            interactionSource = interaction,
                            indication = null,
                            onClickLabel = "查看课程详情",
                            onLongClickLabel = "课表背景",
                            onClick = { onCourseClick(course) },
                            onLongClick = onLongClick
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(colors.accent)
                    )
                    Text(
                        truncateCourseName(course.name),
                        fontSize = metrics.courseNameSize,
                        lineHeight = metrics.courseNameLineHeight,
                        fontWeight = FontWeight.Medium,
                        color = colors.content,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 1.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.onSurface)
                .padding(horizontal = 4.dp, vertical = 1.dp)
                .clearAndSetSemantics { }
        ) {
            Text(
                "${group.size}",
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.surface
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EmptyCell(
    height: Dp,
    isToday: Boolean,
    description: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(
                if (isToday) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.045f)
                } else {
                    Color.Transparent
                }
            )
            .border(
                width = 0.4.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
            )
            .semantics { contentDescription = description }
            .combinedClickable(
                onClickLabel = "添加课程",
                onLongClickLabel = "课表背景",
                onClick = onClick,
                onLongClick = onLongClick
            )
    )
}

private fun describeCourse(course: CourseEntity, ghost: Boolean): String = buildString {
    append("周${WEEKDAY_LABELS[course.dayOfWeek.coerceIn(1, 7) - 1]}")
    append("，第 ${course.startNode} 到 ${course.endNode} 节")
    append("，${course.name}")
    if (course.room.isNotBlank()) append("，教室 ${course.room}")
    if (course.teacher.isNotBlank()) append("，教师 ${course.teacher}")
    if (ghost) append("，非本周")
}

/** 课程名最多 8 个字，超出补省略号；按码点计数，避免截断生僻字或 emoji。 */
private fun truncateCourseName(name: String): String {
    val points = name.codePoints().toArray()
    if (points.size <= 8) return name
    return String(points, 0, 8) + "…"
}

/**
 * 粗略估算文本在给定宽度下占几行：中文按一个字号宽，ASCII 按 0.56 个字号宽。
 * 只用于给教室预留高度，宁多勿少由调用方再受块高约束。
 */
private fun estimateTextLines(text: String, widthDp: Float, fontSp: Float): Int {
    if (widthDp <= 0f) return 1
    var lines = 1
    var used = 0f
    for (ch in text) {
        val w = if (ch.code < 128) fontSp * 0.56f else fontSp
        if (used + w > widthDp) {
            lines++
            used = w
        } else {
            used += w
        }
    }
    return lines
}

/**
 * 课程块里的地点只保留「楼栋 + 房间号」：去掉括号备注和后面的功能名，
 * 例如「2号教学楼C309计算机基础实验室（5）」显示为「2号教学楼C309」。
 * 详情页与读屏仍使用完整教室名。
 */
private fun displayRoom(room: String): String {
    val stripped = room.replace(Regex("[（(][^）)]*[）)]"), "").trim()
    if (stripped.length <= 12) return stripped
    val buildingAndCode = Regex("^(.{0,10}?(?:[A-Za-z]-?)?\\d{3,4})")
        .find(stripped)
        ?.groupValues
        ?.get(1)
    // 命中「楼栋 + 房间号」时已经是完整可用的地点，不再补省略号；
    // 命中不了才按字数硬截断。
    return buildingAndCode ?: (stripped.take(11) + "…")
}

/**
 * 加载背景图。采样到最长边 1440px，异步解码，URI 失效时静默回退纯色网格。
 */
@Composable
private fun rememberBackdropBitmap(uriString: String?): Bitmap? {
    val context = LocalContext.current
    var bitmap by remember(uriString) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(uriString) {
        if (uriString.isNullOrBlank()) {
            bitmap = null
            return@LaunchedEffect
        }
        bitmap = withContext(Dispatchers.IO) {
            runCatching {
                decodeSampled(context, Uri.parse(uriString))
            }.getOrNull()
        }
    }
    return bitmap
}

private fun decodeSampled(context: Context, uri: Uri, maxDim: Int = 1440): Bitmap? {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDim) sample *= 2

    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
}

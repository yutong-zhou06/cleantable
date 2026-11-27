package com.zhike.schedule.ui.schedule

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhike.schedule.data.CourseEntity
import com.zhike.schedule.data.TimeSlotEntity
import com.zhike.schedule.ui.theme.ZhikeRadius
import com.zhike.schedule.ui.theme.ZhikeSpace
import com.zhike.schedule.ui.theme.ZhikeType
import com.zhike.schedule.ui.theme.courseColors

/**
 * 日视图：按时间轴列出某一天的课，左右滑动切 7 天。
 *
 * 与周视图共用同一份课程和作息数据；非本周课程同样以半透明显示，
 * 「只看本周」开关由外层控制。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DaySchedulePager(
    pagerState: PagerState,
    courses: List<CourseEntity>,
    slots: Map<Int, TimeSlotEntity>,
    week: Int,
    showNonCurrent: Boolean,
    todayIndex: Int,
    isCurrentWeek: Boolean,
    minuteOfDay: Int,
    dark: Boolean,
    onCourseClick: (CourseEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    HorizontalPager(
        state = pagerState,
        modifier = modifier.fillMaxSize()
    ) { page ->
        val day = page + 1
        val items = remember(courses, day, week, showNonCurrent) {
            coursesForDay(
                courses = courses,
                dayOfWeek = day,
                week = week,
                includeNonCurrent = showNonCurrent
            )
        }

        if (items.isEmpty()) {
            EmptyDay()
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                items.forEach { course ->
                    val startSlot = slots[course.startNode]
                    val endSlot = slots[course.endNode]
                    val start = startSlot?.start?.totalMinutes
                    val end = endSlot?.end?.totalMinutes
                    val ongoing = isCurrentWeek &&
                        day == todayIndex &&
                        course.activeIn(week) &&
                        start != null &&
                        end != null &&
                        minuteOfDay in start until end

                    DayCourseRow(
                        course = course,
                        startText = startSlot?.startTime.orEmpty(),
                        endText = endSlot?.endTime.orEmpty(),
                        ghost = !course.activeIn(week),
                        ongoing = ongoing,
                        dark = dark,
                        onClick = { onCourseClick(course) }
                    )
                }
                Spacer(Modifier.height(80.dp))
            }
        }
    }
}

@Composable
private fun DayCourseRow(
    course: CourseEntity,
    startText: String,
    endText: String,
    ghost: Boolean,
    ongoing: Boolean,
    dark: Boolean,
    onClick: () -> Unit
) {
    val colors = remember(course.colorArgb, dark) { courseColors(course.colorArgb, dark) }
    val accent = MaterialTheme.colorScheme.primary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (ghost) 0.45f else 1f)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(
            modifier = Modifier
                .width(48.dp)
                .padding(top = 10.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                startText.ifBlank { "--:--" },
                style = ZhikeType.label,
                fontWeight = FontWeight.Medium
            )
            if (endText.isNotBlank()) {
                Text(
                    endText,
                    style = ZhikeType.caption,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.width(ZhikeSpace.md))

        Surface(
            shape = RoundedCornerShape(ZhikeRadius.md),
            color = if (ongoing) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            },
            border = BorderStroke(
                1.dp,
                if (ongoing) accent else MaterialTheme.colorScheme.outline
            ),
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(ZhikeRadius.md))
                .clickable(onClick = onClick)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = ZhikeSpace.md, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            course.name,
                            style = ZhikeType.bodyStrong,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (ongoing) {
                            DayTag("进行中", accent)
                        }
                        if (ghost) {
                            DayTag("非本周", MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    val meta = listOf(course.room, course.teacher)
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(
                            meta,
                            style = ZhikeType.caption,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
private fun DayTag(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text,
            style = ZhikeType.caption,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
        )
    }
}

@Composable
private fun EmptyDay() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("这天没有课", style = ZhikeType.title)
        Text(
            "点课表里的空白格可以快速添加",
            style = ZhikeType.caption,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

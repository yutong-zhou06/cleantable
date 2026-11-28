package com.zhike.schedule.ui.schedule

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhike.schedule.data.CourseEntity
import com.zhike.schedule.data.CourseStyle
import com.zhike.schedule.data.ScheduleDensity

/**
 * 课表网格的尺寸参数。
 *
 * 放在纯 Kotlin 文件里而不是直接写在 Composable 中，一是为了让课程样式和密度
 * 能整体切换，二是方便后续单测和截图回归时复用同一组数字。
 */
data class GridMetrics(
    val rowHeight: Dp = 50.dp,
    val timeColumnWidth: Dp = 40.dp,
    val dayHeaderHeight: Dp = 46.dp,
    val courseNameSize: TextUnit = 12.sp,
    val courseNameLineHeight: TextUnit = 14.sp,
    val courseRoomSize: TextUnit = 9.5.sp,
    val courseRoomLineHeight: TextUnit = 11.5.sp,
    val showRoom: Boolean = true,
    val showTimeRange: Boolean = true
) {
    companion object {
        val Standard = GridMetrics()
    }
}

/**
 * 根据课程样式与密度生成网格参数。
 *
 * 实色版行高 50dp、时间列 40dp，给课程更多横向空间；
 * 柔和版行高 48dp、时间列 42dp。密度在此基础上整体缩放。
 */
fun gridMetrics(style: CourseStyle, density: ScheduleDensity): GridMetrics {
    val base = when (style) {
        CourseStyle.SOLID -> GridMetrics(
            rowHeight = 50.dp,
            timeColumnWidth = 46.dp,
            courseNameSize = 12.sp,
            courseNameLineHeight = 14.sp,
            courseRoomSize = 9.5.sp,
            courseRoomLineHeight = 11.5.sp
        )

        CourseStyle.SOFT -> GridMetrics(
            rowHeight = 48.dp,
            timeColumnWidth = 46.dp,
            courseNameSize = 11.5.sp,
            courseNameLineHeight = 13.5.sp,
            courseRoomSize = 9.5.sp,
            courseRoomLineHeight = 11.5.sp
        )
    }

    return when (density) {
        ScheduleDensity.COMPACT -> base.copy(
            rowHeight = (base.rowHeight - 8.dp).coerceAtLeast(40.dp),
            courseNameSize = if (style == CourseStyle.SOLID) 11.5.sp else 11.sp,
            courseNameLineHeight = if (style == CourseStyle.SOLID) 13.5.sp else 13.sp,
            courseRoomSize = 9.sp,
            courseRoomLineHeight = 11.sp
        )

        ScheduleDensity.STANDARD -> base

        ScheduleDensity.COMFORTABLE -> base.copy(
            rowHeight = base.rowHeight + 8.dp,
            courseNameSize = if (style == CourseStyle.SOLID) 12.5.sp else 12.sp,
            courseNameLineHeight = if (style == CourseStyle.SOLID) 14.5.sp else 14.sp,
            courseRoomSize = 10.sp,
            courseRoomLineHeight = 12.sp
        )
    }
}

/**
 * 把一天内的课程按时间重叠分组成若干块。
 *
 * 采用「链式合并」：只要新课的开始节次不晚于当前组已覆盖到的最后一节，
 * 就并进同一组。这样 A 与 B 重叠、B 与 C 重叠时三节课会合并成一组统一分栏，
 * 避免出现宽度各不相同的碎片。
 *
 * 从 ScheduleScreen 提出来放在这里，是为了能用 JVM 单测守住这条规则 ——
 * 早期版本「先到先得」丢弃冲突课程，属于数据丢失级 bug，不能再退回去。
 */
fun List<CourseEntity>.groupByOverlap(maxNode: Int): List<List<CourseEntity>> {
    val groups = mutableListOf<MutableList<CourseEntity>>()
    var covered = -1
    for (course in this) {
        val end = course.endNode.coerceAtMost(maxNode)
        if (groups.isEmpty() || course.startNode > covered) {
            groups.add(mutableListOf(course))
            covered = end
        } else {
            groups.last().add(course)
            if (end > covered) covered = end
        }
    }
    return groups
}

/**
 * 当前周要显示的课程。
 *
 * [includeNonCurrent] 为 true 时保留非本周课程，供界面用半透明方式提示；
 * 为 false 时只返回本周真正要上的课。
 */
fun coursesForWeek(
    courses: List<CourseEntity>,
    week: Int,
    includeNonCurrent: Boolean
): List<CourseEntity> {
    if (includeNonCurrent) return courses
    return courses.filter { it.activeIn(week) }
}

/** 周次条的完整数据源，保证 1..total 连续且至少有一个值。 */
fun weekNumbers(totalWeeks: Int): List<Int> =
    (1..totalWeeks.coerceAtLeast(1)).toList()

/**
 * 课程页搜索：课程名、教师、教室任一命中即保留整门课的分节。
 *
 * 放在这里而不是 Composable 里，是为了让搜索规则可单测。
 */
fun filterCourseGroups(
    groups: List<Pair<String, List<CourseEntity>>>,
    query: String
): List<Pair<String, List<CourseEntity>>> {
    val keyword = query.trim()
    if (keyword.isEmpty()) return groups
    return groups.filter { (name, sections) ->
        name.contains(keyword, ignoreCase = true) ||
            sections.any {
                it.teacher.contains(keyword, ignoreCase = true) ||
                    it.room.contains(keyword, ignoreCase = true)
            }
    }
}

/**
 * 课程页按课程名聚合。
 *
 * 组内按星期、开始节次排序；组间按第一节课的星期排序，让课程列表与课表顺序一致。
 */
fun groupCoursesByName(
    courses: List<CourseEntity>
): List<Pair<String, List<CourseEntity>>> = courses
    .groupBy { it.name }
    .map { (name, sections) ->
        name to sections.sortedWith(compareBy({ it.dayOfWeek }, { it.startNode }))
    }
    .sortedWith(compareBy({ it.second.firstOrNull()?.dayOfWeek ?: 9 }, { it.first }))

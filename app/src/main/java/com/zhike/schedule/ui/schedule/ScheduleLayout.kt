package com.zhike.schedule.ui.schedule

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhike.schedule.data.CourseEntity
import com.zhike.schedule.data.TimeSlotEntity

/**
 * 课表网格的尺寸参数。
 *
 * 放在纯 Kotlin 文件里而不是直接写在 Composable 中，一是为了让「紧凑 / 标准 / 舒适」
 * 三档密度能整体切换，二是方便后续单测和截图回归时复用同一组数字。
 */
data class GridMetrics(
    val rowHeight: Dp = 56.dp,
    val timeColumnWidth: Dp = 46.dp,
    val dayHeaderHeight: Dp = 46.dp,
    val courseNameSize: TextUnit = 10.sp,
    val courseNameLineHeight: TextUnit = 12.sp,
    val courseRoomSize: TextUnit = 8.5.sp,
    val courseRoomLineHeight: TextUnit = 10.sp,
    val showRoom: Boolean = true,
    val showTimeRange: Boolean = true
) {
    companion object {
        val Standard = GridMetrics()
    }
}

enum class CourseDensity(val label: String) {
    COMPACT("紧凑"),
    STANDARD("标准"),
    COMFORTABLE("舒适")
}

fun GridMetrics.withDensity(density: CourseDensity): GridMetrics = when (density) {
    CourseDensity.COMPACT -> copy(
        rowHeight = 48.dp,
        courseNameSize = 9.sp,
        courseNameLineHeight = 11.sp,
        courseRoomSize = 8.sp,
        courseRoomLineHeight = 9.sp
    )

    CourseDensity.STANDARD -> this
    CourseDensity.COMFORTABLE -> copy(
        rowHeight = 64.dp,
        courseNameSize = 11.sp,
        courseNameLineHeight = 13.sp,
        courseRoomSize = 9.sp,
        courseRoomLineHeight = 11.sp
    )
}

/** 「当前正在上」或「下一节」，用于首页今日条。 */
sealed interface CourseMoment {
    data class Ongoing(val course: CourseEntity, val endMinute: Int) : CourseMoment
    data class Upcoming(val course: CourseEntity, val startMinute: Int) : CourseMoment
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

/**
 * 日视图某一天的课程，按开始节次排序。
 *
 * 与 [coursesForWeek] 的区别：这里已经限定到某一天，并且保证顺序稳定
 * （同节次再按课程名），避免日视图左右滑动时课程顺序跳动。
 */
fun coursesForDay(
    courses: List<CourseEntity>,
    dayOfWeek: Int,
    week: Int,
    includeNonCurrent: Boolean
): List<CourseEntity> = courses
    .filter { it.dayOfWeek == dayOfWeek && (includeNonCurrent || it.activeIn(week)) }
    .sortedWith(compareBy({ it.startNode }, { it.name }))

/**
 * 算出「现在正在上 / 接下来要上」的课。
 *
 * 规则：
 * - 只考虑 [dayOfWeek] 当天、第 [week] 周真正要上的课；
 * - 正在上：开始时间 <= 当前分钟 < 结束时间，多条重叠时取最晚开始的那条；
 * - 下一节：开始时间 > 当前分钟里最早的一条；
 * - 当天课程全部结束或作息缺失时返回 null，由界面显示「今天没有课了」。
 */
fun nextCourseMoment(
    courses: List<CourseEntity>,
    slots: List<TimeSlotEntity>,
    dayOfWeek: Int,
    week: Int,
    minuteOfDay: Int
): CourseMoment? {
    val slotByNode = slots.associateBy { it.node }
    val timed = courses.asSequence()
        .filter { it.dayOfWeek == dayOfWeek && it.activeIn(week) }
        .mapNotNull { course ->
            val start = slotByNode[course.startNode]?.start?.totalMinutes
                ?: return@mapNotNull null
            val end = slotByNode[course.endNode]?.end?.totalMinutes
                ?: return@mapNotNull null
            TimedCourse(course, start, end)
        }
        .toList()

    val ongoing = timed
        .filter { minuteOfDay >= it.start && minuteOfDay < it.end }
        .maxByOrNull { it.start }
    if (ongoing != null) return CourseMoment.Ongoing(ongoing.course, ongoing.end)

    val upcoming = timed
        .filter { it.start > minuteOfDay }
        .minByOrNull { it.start }
        ?: return null
    return CourseMoment.Upcoming(upcoming.course, upcoming.start)
}

/** 周次条的完整数据源，保证 1..total 连续且至少有一个值。 */
fun weekNumbers(totalWeeks: Int): List<Int> =
    (1..totalWeeks.coerceAtLeast(1)).toList()

/**
 * 当前时间线在网格中的纵向偏移（从星期表头下方算起，已包含表头高度）。
 *
 * 规则：
 * - 落在某一节的时间范围内 → 按分钟比例插在这节内部；
 * - 落在两节之间的空档 → 贴在上一节的底边；
 * - 第一节课之前、最后一节之后、或作息缺失 → 不画线（返回 null）。
 */
fun nowLineOffset(
    slots: List<TimeSlotEntity>,
    minuteOfDay: Int,
    rowHeight: Dp,
    headerHeight: Dp
): Dp? {
    val ordered = slots.sortedBy { it.node }
    for (slot in ordered) {
        val start = slot.start?.totalMinutes ?: continue
        val end = slot.end?.totalMinutes ?: continue
        if (minuteOfDay in start until end) {
            val fraction = if (end == start) 0f else (minuteOfDay - start).toFloat() / (end - start)
            return headerHeight + rowHeight * (slot.node - 1 + fraction)
        }
    }

    val before = ordered.lastOrNull { (it.end?.totalMinutes ?: -1) <= minuteOfDay }
    val after = ordered.firstOrNull { (it.start?.totalMinutes ?: Int.MAX_VALUE) > minuteOfDay }
    if (before != null && after != null && after.node == before.node + 1) {
        return headerHeight + rowHeight * before.node
    }
    return null
}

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

private data class TimedCourse(
    val course: CourseEntity,
    val start: Int,
    val end: Int
)

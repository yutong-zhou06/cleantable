package com.zhike.schedule.ui.schedule

import com.zhike.schedule.data.CourseEntity
import com.zhike.schedule.data.TimeSlotEntity
import com.zhike.schedule.data.WEEK_TYPE_EVEN
import com.zhike.schedule.data.WEEK_TYPE_ODD
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleLayoutTest {

    private fun course(
        id: Long,
        day: Int = 1,
        start: Int,
        step: Int = 2,
        startWeek: Int = 1,
        endWeek: Int = 16,
        weekType: Int = 0,
        name: String = "课程$id",
        teacher: String = "",
        room: String = ""
    ) = CourseEntity(
        id = id,
        name = name,
        teacher = teacher,
        room = room,
        dayOfWeek = day,
        startNode = start,
        step = step,
        startWeek = startWeek,
        endWeek = endWeek,
        weekType = weekType
    )

    private fun slot(node: Int, start: String, end: String) =
        TimeSlotEntity(node = node, startTime = start, endTime = end)

    private val slots = listOf(
        slot(1, "08:00", "08:45"),
        slot(2, "08:55", "09:40"),
        slot(3, "10:00", "10:45"),
        slot(4, "10:55", "11:40")
    )

    @Test
    fun groupByOverlap_keepsSeparateCourses() {
        val groups = listOf(
            course(1, start = 1),
            course(2, start = 3)
        ).groupByOverlap(12)

        assertEquals(2, groups.size)
        assertEquals(1, groups[0].size)
        assertEquals(1, groups[1].size)
    }

    @Test
    fun groupByOverlap_mergesChainedOverlaps() {
        val groups = listOf(
            course(1, start = 1),
            course(2, start = 2),
            course(3, start = 5)
        ).groupByOverlap(12)

        assertEquals(2, groups.size)
        assertEquals(2, groups[0].size)
        assertEquals(1, groups[1].size)
    }

    @Test
    fun groupByOverlap_clampsEndToMaxNode() {
        val groups = listOf(course(1, start = 3, step = 5)).groupByOverlap(4)

        assertEquals(1, groups.size)
        assertEquals(1, groups[0].size)
    }

    @Test
    fun coursesForWeek_keepsAllWhenNonCurrentIncluded() {
        val all = course(1, start = 1)
        val odd = course(2, start = 3, weekType = WEEK_TYPE_ODD)
        val even = course(3, start = 5, weekType = WEEK_TYPE_EVEN)

        val result = coursesForWeek(listOf(all, odd, even), week = 9, includeNonCurrent = true)

        assertEquals(3, result.size)
    }

    @Test
    fun coursesForWeek_filtersOddAndEven() {
        val all = course(1, start = 1)
        val odd = course(2, start = 3, weekType = WEEK_TYPE_ODD)
        val even = course(3, start = 5, weekType = WEEK_TYPE_EVEN)

        val oddWeek = coursesForWeek(listOf(all, odd, even), week = 9, includeNonCurrent = false)
        val evenWeek = coursesForWeek(listOf(all, odd, even), week = 10, includeNonCurrent = false)

        assertEquals(listOf(1L, 2L), oddWeek.map { it.id })
        assertEquals(listOf(1L, 3L), evenWeek.map { it.id })
    }

    @Test
    fun coursesForDay_filtersByDayAndNonCurrentSwitch() {
        val monday = course(1, day = 1, start = 1)
        val thursdayActive = course(2, day = 4, start = 1)
        val thursdayGhost = course(3, day = 4, start = 5, startWeek = 2, endWeek = 8)
        val all = listOf(monday, thursdayGhost, thursdayActive)

        val withGhost = coursesForDay(all, dayOfWeek = 4, week = 9, includeNonCurrent = true)
        val withoutGhost = coursesForDay(all, dayOfWeek = 4, week = 9, includeNonCurrent = false)

        assertEquals(listOf(2L, 3L), withGhost.map { it.id })
        assertEquals(listOf(2L), withoutGhost.map { it.id })
    }

    @Test
    fun coursesForDay_sortsSameStartByName() {
        val beta = course(1, day = 4, start = 1, name = "Beta")
        val alpha = course(2, day = 4, start = 1, name = "Alpha")

        val result = coursesForDay(listOf(beta, alpha), dayOfWeek = 4, week = 9, includeNonCurrent = true)

        assertEquals(listOf(2L, 1L), result.map { it.id })
    }

    @Test
    fun nextCourseMoment_returnsOngoingCourse() {
        val morning = course(1, day = 4, start = 1)
        val english = course(2, day = 4, start = 3)

        val moment = nextCourseMoment(
            courses = listOf(morning, english),
            slots = slots,
            dayOfWeek = 4,
            week = 9,
            minuteOfDay = 10 * 60 + 35
        )

        assertTrue(moment is CourseMoment.Ongoing)
        assertEquals(2L, (moment as CourseMoment.Ongoing).course.id)
    }

    @Test
    fun nextCourseMoment_returnsUpcomingCourseInGap() {
        val morning = course(1, day = 4, start = 1)
        val english = course(2, day = 4, start = 3)

        val moment = nextCourseMoment(
            courses = listOf(morning, english),
            slots = slots,
            dayOfWeek = 4,
            week = 9,
            minuteOfDay = 9 * 60 + 45
        )

        assertTrue(moment is CourseMoment.Upcoming)
        assertEquals(2L, (moment as CourseMoment.Upcoming).course.id)
        assertEquals(10 * 60, (moment as CourseMoment.Upcoming).startMinute)
    }

    @Test
    fun nextCourseMoment_returnsNullAfterLastCourse() {
        val english = course(2, day = 4, start = 3)

        val moment = nextCourseMoment(
            courses = listOf(english),
            slots = slots,
            dayOfWeek = 4,
            week = 9,
            minuteOfDay = 12 * 60
        )

        assertNull(moment)
    }

    @Test
    fun nextCourseMoment_ignoresOtherDaysAndOtherWeeks() {
        val monday = course(1, day = 1, start = 1)
        val evenOnly = course(2, day = 4, start = 1, weekType = WEEK_TYPE_EVEN)

        val wrongDay = nextCourseMoment(
            courses = listOf(monday),
            slots = slots,
            dayOfWeek = 4,
            week = 9,
            minuteOfDay = 8 * 60 + 10
        )
        val wrongWeek = nextCourseMoment(
            courses = listOf(evenOnly),
            slots = slots,
            dayOfWeek = 4,
            week = 9,
            minuteOfDay = 8 * 60 + 10
        )

        assertNull(wrongDay)
        assertNull(wrongWeek)
    }

    @Test
    fun nextCourseMoment_skipsCoursesWithoutSlots() {
        val missingSlot = course(1, day = 4, start = 9)

        val moment = nextCourseMoment(
            courses = listOf(missingSlot),
            slots = slots,
            dayOfWeek = 4,
            week = 9,
            minuteOfDay = 8 * 60
        )

        assertNull(moment)
    }

    @Test
    fun weekNumbers_alwaysStartsFromOne() {
        assertEquals(16, weekNumbers(16).size)
        assertEquals(1, weekNumbers(16).first())
        assertEquals(16, weekNumbers(16).last())
        assertEquals(listOf(1), weekNumbers(0))
    }

    @Test
    fun nowLineOffset_interpolatesInsideCurrentSlot() {
        val offset = nowLineOffset(
            slots = slots,
            minuteOfDay = 10 * 60 + 35,
            rowHeight = 56.dp,
            headerHeight = 46.dp
        )

        val expected = 46f + 56f * (2 + 35f / 45f)
        assertEquals(expected, offset!!.value, 0.01f)
    }

    @Test
    fun nowLineOffset_sitsAtBoundaryBetweenSlots() {
        val offset = nowLineOffset(
            slots = slots,
            minuteOfDay = 9 * 60 + 45,
            rowHeight = 56.dp,
            headerHeight = 46.dp
        )

        assertEquals(46f + 56f * 2, offset!!.value, 0.01f)
    }

    @Test
    fun nowLineOffset_isNullOutsideClassHours() {
        assertNull(
            nowLineOffset(slots, 7 * 60, rowHeight = 56.dp, headerHeight = 46.dp)
        )
        assertNull(
            nowLineOffset(slots, 12 * 60, rowHeight = 56.dp, headerHeight = 46.dp)
        )
    }

    @Test
    fun filterCourseGroups_matchesNameTeacherAndRoom() {
        val math = "高等数学" to listOf(
            course(1, start = 1, name = "高等数学", teacher = "张伟", room = "A101")
        )
        val english = "大学英语" to listOf(
            course(2, start = 3, name = "大学英语", teacher = "李娜", room = "B203")
        )
        val groups = listOf(math, english)

        assertEquals(1, filterCourseGroups(groups, "张").size)
        assertEquals(1, filterCourseGroups(groups, "b203").size)
        assertEquals(0, filterCourseGroups(groups, "不存在").size)
        assertEquals(2, filterCourseGroups(groups, "   ").size)
    }
}

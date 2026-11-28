package com.zhike.schedule.ui.schedule

import com.zhike.schedule.data.CourseEntity
import com.zhike.schedule.data.CourseStyle
import com.zhike.schedule.data.ScheduleDensity
import com.zhike.schedule.data.WEEK_TYPE_EVEN
import com.zhike.schedule.data.WEEK_TYPE_ODD
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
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
    fun weekNumbers_alwaysStartsFromOne() {
        assertEquals(16, weekNumbers(16).size)
        assertEquals(1, weekNumbers(16).first())
        assertEquals(16, weekNumbers(16).last())
        assertEquals(listOf(1), weekNumbers(0))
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

    @Test
    fun groupCoursesByName_sortsGroupsAndSections() {
        val beta = course(1, day = 2, start = 3, name = "Beta")
        val alphaLate = course(2, day = 1, start = 5, name = "Alpha")
        val alphaEarly = course(3, day = 1, start = 1, name = "Alpha")

        val groups = groupCoursesByName(listOf(beta, alphaLate, alphaEarly))

        assertEquals(listOf("Alpha", "Beta"), groups.map { it.first })
        assertEquals(listOf(3L, 2L), groups.first().second.map { it.id })
    }

    @Test
    fun gridMetrics_solidAndSoftHaveTheirOwnBaseSizes() {
        val solid = gridMetrics(CourseStyle.SOLID, ScheduleDensity.STANDARD)
        val soft = gridMetrics(CourseStyle.SOFT, ScheduleDensity.STANDARD)

        assertEquals(50.dp, solid.rowHeight)
        assertEquals(46.dp, solid.timeColumnWidth)
        assertEquals(48.dp, soft.rowHeight)
        assertEquals(46.dp, soft.timeColumnWidth)
    }

    @Test
    fun gridMetrics_densityScalesRowHeight() {
        val compact = gridMetrics(CourseStyle.SOLID, ScheduleDensity.COMPACT)
        val standard = gridMetrics(CourseStyle.SOLID, ScheduleDensity.STANDARD)
        val comfortable = gridMetrics(CourseStyle.SOLID, ScheduleDensity.COMFORTABLE)

        assertTrue(compact.rowHeight < standard.rowHeight)
        assertTrue(comfortable.rowHeight > standard.rowHeight)
    }
}

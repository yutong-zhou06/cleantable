package com.zhike.schedule.data

import android.content.Context

/**
 * 与课表外观相关、但不属于「某张课表数据」的轻量偏好。
 *
 * 存在 SharedPreferences 而不是 Room：换课表时这些显示偏好不应该重置，
 * 也不值得为它加一张表。键写在 `zhike_config` 里，与主题、背景同文件不同键。
 */
object UiPrefs {

    private const val PREFS = "zhike_config"
    private const val KEY_ONLY_CURRENT_WEEK = "only_current_week"
    private const val KEY_COURSE_STYLE = "course_style"
    private const val KEY_SCHEDULE_DENSITY = "schedule_density"
    private const val KEY_COURSE_BLOCK_INFO = "course_block_info"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 默认 true：只看本周，非本周课程不显示，避免课表里混入当前不上的课。 */
    fun onlyCurrentWeek(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ONLY_CURRENT_WEEK, true)

    fun saveOnlyCurrentWeek(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_ONLY_CURRENT_WEEK, value).apply()
    }

    /** 默认实色填充：课程块更满，避免格子显得空。 */
    fun courseStyle(context: Context): CourseStyle = runCatching {
        CourseStyle.valueOf(prefs(context).getString(KEY_COURSE_STYLE, null).orEmpty())
    }.getOrDefault(CourseStyle.SOLID)

    fun saveCourseStyle(context: Context, style: CourseStyle) {
        prefs(context).edit().putString(KEY_COURSE_STYLE, style.name).apply()
    }

    fun scheduleDensity(context: Context): ScheduleDensity = runCatching {
        ScheduleDensity.valueOf(prefs(context).getString(KEY_SCHEDULE_DENSITY, null).orEmpty())
    }.getOrDefault(ScheduleDensity.STANDARD)

    fun saveScheduleDensity(context: Context, density: ScheduleDensity) {
        prefs(context).edit().putString(KEY_SCHEDULE_DENSITY, density.name).apply()
    }

    /** 默认标准：课程名 + 教室 + 周次，不显示教师。 */
    fun courseBlockInfo(context: Context): CourseBlockInfo = runCatching {
        CourseBlockInfo.valueOf(prefs(context).getString(KEY_COURSE_BLOCK_INFO, null).orEmpty())
    }.getOrDefault(CourseBlockInfo.STANDARD)

    fun saveCourseBlockInfo(context: Context, info: CourseBlockInfo) {
        prefs(context).edit().putString(KEY_COURSE_BLOCK_INFO, info.name).apply()
    }
}

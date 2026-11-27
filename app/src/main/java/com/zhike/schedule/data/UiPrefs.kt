package com.zhike.schedule.data

import android.content.Context

/** 主课表的两种视图。 */
enum class ScheduleViewMode {
    WEEK,
    DAY
}

/**
 * 与课表外观相关、但不属于「某张课表数据」的轻量偏好。
 *
 * 存在 SharedPreferences 而不是 Room：换课表时视图模式和非本周显示不应该重置，
 * 也不值得为它加一张表。键写在 `zhike_config` 里，与主题、背景同文件不同键。
 */
object UiPrefs {

    private const val PREFS = "zhike_config"
    private const val KEY_VIEW_MODE = "schedule_view_mode"
    private const val KEY_SHOW_NON_CURRENT = "show_non_current"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun viewMode(context: Context): ScheduleViewMode =
        runCatching {
            ScheduleViewMode.valueOf(prefs(context).getString(KEY_VIEW_MODE, null).orEmpty())
        }.getOrDefault(ScheduleViewMode.WEEK)

    fun saveViewMode(context: Context, mode: ScheduleViewMode) {
        prefs(context).edit().putString(KEY_VIEW_MODE, mode.name).apply()
    }

    /** 默认 true：非本周课程以半透明方式显示，避免用户误以为课丢了。 */
    fun showNonCurrent(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SHOW_NON_CURRENT, true)

    fun saveShowNonCurrent(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_SHOW_NON_CURRENT, value).apply()
    }
}

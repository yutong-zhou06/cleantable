package com.zhike.schedule.data

/** 课程块视觉样式：实色填充 / 紧凑半透明。 */
enum class CourseStyle {
    SOLID,
    SOFT
}

/** 课表网格密度。 */
enum class ScheduleDensity(val label: String) {
    COMPACT("紧凑"),
    STANDARD("标准"),
    COMFORTABLE("舒适")
}

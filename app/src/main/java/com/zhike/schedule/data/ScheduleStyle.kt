package com.zhike.schedule.data

/** 课程块视觉样式：实色填充 / 紧凑半透明。 */
enum class CourseStyle {
    SOLID,
    SOFT
}

/** 课程块里显示多少附加信息。 */
enum class CourseBlockInfo(val label: String) {
    COMPACT("简洁"),
    STANDARD("标准"),
    DETAILED("详细")
}

/** 课表网格密度。 */
enum class ScheduleDensity(val label: String) {
    COMPACT("紧凑"),
    STANDARD("标准"),
    COMFORTABLE("舒适")
}

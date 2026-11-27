package com.zhike.schedule.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 间距 token。
 *
 * 只保留 4dp 的整数倍，新写的界面从这里取值；
 * 老界面在各自模块重构时再逐步替换，不为了统一而整文件重排。
 */
object ZhikeSpace {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
}

/**
 * 圆角 token。
 *
 * lg 取 18dp 是为了与 1.0.1 的设置卡片一致，先不改用户已经看惯的轮廓。
 */
object ZhikeRadius {
    val sm = 8.dp
    val md = 12.dp
    val lg = 18.dp
    val sheet = 22.dp
}

/**
 * 字号 token。
 *
 * 课程块里的 8.5sp / 10sp 属于网格专用尺寸，放在 GridMetrics 里，
 * 不混进这套通用文字层级。
 */
object ZhikeType {
    /** 辅助说明、设置项副标题 */
    val caption = TextStyle(fontSize = 11.sp, lineHeight = 15.sp)

    /** 分组标题、按钮文字 */
    val label = TextStyle(fontSize = 12.sp, lineHeight = 16.sp)

    /** 正文 */
    val body = TextStyle(fontSize = 14.sp, lineHeight = 20.sp)

    /** 需要一点强调的正文，例如设置项标题 */
    val bodyStrong = body.copy(fontWeight = FontWeight.Medium)

    /** 页面内标题 */
    val title = TextStyle(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold)

    /** 顶层页面标题 */
    val screenTitle = TextStyle(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold)

    /** 周次等大数字 */
    val metric = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold)
}

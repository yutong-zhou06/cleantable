package com.zhike.schedule.ui.schedule

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhike.schedule.data.CourseEntity
import com.zhike.schedule.data.TimeSlotEntity
import com.zhike.schedule.ui.theme.ZhikeRadius
import com.zhike.schedule.ui.theme.ZhikeSpace
import com.zhike.schedule.ui.theme.ZhikeType

/**
 * 课表顶部的「正在上 / 下一节」提示条。
 *
 * [moment] 为 null 表示今天已经没有课；[minuteOfDay] 用于显示剩余/倒计时分钟。
 */
@Composable
fun TodayBar(
    moment: CourseMoment?,
    slots: Map<Int, TimeSlotEntity>,
    minuteOfDay: Int,
    onOpen: (CourseEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val course = when (moment) {
        is CourseMoment.Ongoing -> moment.course
        is CourseMoment.Upcoming -> moment.course
        null -> null
    }
    val isOngoing = moment is CourseMoment.Ongoing
    val label = when (moment) {
        is CourseMoment.Ongoing -> "正在上"
        is CourseMoment.Upcoming -> "下一节"
        null -> "今天"
    }
    val detail = when (moment) {
        is CourseMoment.Ongoing -> {
            val start = slots[moment.course.startNode]?.startTime.orEmpty()
            val end = slots[moment.course.endNode]?.endTime.orEmpty()
            listOfNotNull(
                moment.course.room.ifBlank { null },
                if (start.isNotBlank() && end.isNotBlank()) "$start–$end" else null
            ).joinToString(" · ")
        }

        is CourseMoment.Upcoming -> {
            val start = slots[moment.course.startNode]?.startTime.orEmpty()
            listOfNotNull(
                start.ifBlank { null },
                moment.course.room.ifBlank { null }
            ).joinToString(" · ")
        }

        null -> "切到其他周看看，或添加一门课"
    }
    val badge = when (moment) {
        is CourseMoment.Ongoing -> "还剩 ${(moment.endMinute - minuteOfDay).coerceAtLeast(0)} 分钟"
        is CourseMoment.Upcoming -> "${(moment.startMinute - minuteOfDay).coerceAtLeast(0)} 分钟后"
        null -> null
    }

    Surface(
        shape = RoundedCornerShape(ZhikeRadius.lg),
        color = if (isOngoing) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ZhikeRadius.lg))
            .then(
                if (course != null) {
                    Modifier.clickable { onOpen(course) }
                } else {
                    Modifier
                }
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = ZhikeSpace.lg, vertical = ZhikeSpace.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(
                        if (isOngoing) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
            )
            Spacer(Modifier.width(ZhikeSpace.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    label,
                    style = ZhikeType.label,
                    color = if (isOngoing) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontWeight = FontWeight.Medium
                )
                Text(
                    course?.name ?: "今天没有课了",
                    style = ZhikeType.bodyStrong,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (detail.isNotBlank()) {
                    Text(
                        detail,
                        style = ZhikeType.caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (badge != null) {
                Text(
                    badge,
                    style = ZhikeType.caption,
                    color = if (isOngoing) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            } else if (course != null) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

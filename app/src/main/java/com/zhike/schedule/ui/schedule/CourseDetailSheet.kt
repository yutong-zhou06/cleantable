package com.zhike.schedule.ui.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zhike.schedule.data.CourseEntity
import com.zhike.schedule.data.TimeSlotEntity
import com.zhike.schedule.ui.theme.ZhikeRadius
import com.zhike.schedule.ui.theme.ZhikeSpace
import com.zhike.schedule.ui.theme.ZhikeType
import com.zhike.schedule.ui.theme.courseColors

private val WEEKDAY_LABELS = listOf("一", "二", "三", "四", "五", "六", "日")

/**
 * 课程详情 sheet：先看后改。
 *
 * 点课程块只进这里，不直接进编辑表单；需要改字段时再点「编辑」。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseDetailSheet(
    course: CourseEntity,
    week: Int,
    slots: Map<Int, TimeSlotEntity>,
    dark: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = courseColors(course.colorArgb, dark)
    val start = slots[course.startNode]?.startTime
    val end = slots[course.endNode]?.endTime
    val timeText = if (!start.isNullOrBlank() && !end.isNullOrBlank()) {
        "$start - $end"
    } else {
        "—"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = ZhikeSpace.xl)
                .padding(bottom = ZhikeSpace.xxl)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(colors.accent)
                )
                Text(
                    course.name,
                    style = ZhikeType.screenTitle,
                    modifier = Modifier.padding(start = ZhikeSpace.md)
                )
            }

            Row(
                modifier = Modifier.padding(top = ZhikeSpace.md),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Tag("周${WEEKDAY_LABELS[course.dayOfWeek.coerceIn(1, 7) - 1]}")
                Tag("第 ${course.startNode}-${course.endNode} 节")
                Tag(course.weekLabel())
                if (!course.activeIn(week)) {
                    Tag("非本周", accent = true)
                }
            }

            Spacer(Modifier.height(ZhikeSpace.md))

            DetailRow("教师", course.teacher.ifBlank { "—" })
            DetailRow("教室", course.room.ifBlank { "—" })
            DetailRow("时间", timeText)
            DetailRow("周次", course.weekLabel())

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = ZhikeSpace.xl),
                horizontalArrangement = Arrangement.spacedBy(ZhikeSpace.md)
            ) {
                OutlinedButton(
                    onClick = onDelete,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("删除")
                }
                Button(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("编辑")
                }
            }
        }
    }
}

@Composable
private fun Tag(text: String, accent: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text,
            style = ZhikeType.caption,
            color = if (accent) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            fontWeight = if (accent) FontWeight.Medium else FontWeight.Normal,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = ZhikeSpace.sm, vertical = 3.dp)
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = ZhikeType.caption,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.weight(1f))
        Text(value, style = ZhikeType.body)
    }
}

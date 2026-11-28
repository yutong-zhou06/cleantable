package com.zhike.schedule.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhike.schedule.data.BgConfig
import com.zhike.schedule.data.CourseBlockInfo
import com.zhike.schedule.data.CourseStyle
import com.zhike.schedule.data.ScheduleDensity
import com.zhike.schedule.data.UiPrefs
import com.zhike.schedule.ui.common.SegmentedControl
import com.zhike.schedule.ui.common.displayNameSafely
import com.zhike.schedule.ui.common.readBytesFromSafely
import com.zhike.schedule.ui.common.writeTextToSafely
import com.zhike.schedule.ui.legal.PrivacyConsent
import com.zhike.schedule.ui.schedule.ScheduleViewModel
import com.zhike.schedule.ui.theme.ThemeController
import com.zhike.schedule.ui.theme.ThemeMode
import com.zhike.schedule.ui.theme.appDarkTheme
import com.zhike.schedule.widget.WidgetRefreshResult
import com.zhike.schedule.widget.WidgetRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 设置页。设置按「这张课表」分组：学期、作息、背景都跟着当前课表走，
 * 换学期就是换课表，配置互不干扰。
 */
@Composable
fun SettingsScreen(
    viewModel: ScheduleViewModel,
    onBack: () -> Unit,
    onOpenBrowser: () -> Unit,
    showBack: Boolean = true
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val config by viewModel.config.collectAsState()
    val timetable by viewModel.activeTimetable.collectAsState()
    val timeSlots by viewModel.timeSlots.collectAsState()
    val courses by viewModel.courses.collectAsState()
    val bgConfig by viewModel.bgConfig.collectAsState()

    var semesterEditorVisible by remember { mutableStateOf(false) }
    var timeSlotEditorVisible by remember { mutableStateOf(false) }
    var bgDialogVisible by remember { mutableStateOf(false) }
    var widgetRefreshing by remember { mutableStateOf(false) }
    var widgetReport by remember { mutableStateOf<List<WidgetRefreshResult>?>(null) }
    // ThemeController.mode 是 Compose 状态：读它 → 保存后本页与全局同时重组
    val themeMode by ThemeController.mode
    var courseStyle by remember { mutableStateOf(UiPrefs.courseStyle(context)) }
    var scheduleDensity by remember { mutableStateOf(UiPrefs.scheduleDensity(context)) }
    var courseBlockInfo by remember { mutableStateOf(UiPrefs.courseBlockInfo(context)) }
    val maxNode = maxOf(timeSlots.size, courses.maxOfOrNull { it.endNode } ?: 0, 1)

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val bytes = readBytesFromSafely(context, uri)
        if (bytes == null) {
            viewModel.notify("读取文件失败")
        } else {
            viewModel.openFile(displayNameSafely(context, uri), bytes)
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = viewModel.exportText()
            val ok = writeTextToSafely(context, uri, text)
            viewModel.notify(if (ok) "课表已导出" else "导出失败")
        }
    }

    val bgLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        viewModel.saveBackground(bgConfig.copy(uri = uri.toString()))
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 4.dp, end = 8.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBack) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                } else {
                    Spacer(Modifier.size(12.dp))
                }
                Text("设置", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(4.dp))

            // 当前课表
            SectionCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "当前课表",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            timetable?.name ?: "—",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        Text(
                            "${config.termName} · ${config.totalWeeks} 周",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            SectionTitle("这张课表")
            SectionCard {
                SettingsRow(Icons.Default.DateRange, "学期设置", "第一周起始日 · 总周数") {
                    semesterEditorVisible = true
                }
                SettingsRow(Icons.AutoMirrored.Filled.List, "每节课时间", "${timeSlots.size} 节已配置") {
                    timeSlotEditorVisible = true
                }
            }

            SectionTitle("数据")
            SectionCard {
                SettingsRow(Icons.Default.Search, "从教务网站导入", "内置浏览器 · 正方教务") {
                    onOpenBrowser()
                }
                SettingsRow(Icons.Default.Add, "导入课表文件", "HTML / 备份文件") {
                    importLauncher.launch(arrayOf("*/*"))
                }
                SettingsRow(Icons.AutoMirrored.Filled.Send, "导出课表文件", "备份为 JSON") {
                    exportLauncher.launch("执课-课表备份.json")
                }
                SettingsRow(
                    Icons.Default.Refresh,
                    "更新桌面小组件",
                    if (widgetRefreshing) "正在重建…" else "强制重建并重新下发"
                ) {
                    if (!widgetRefreshing) {
                        widgetRefreshing = true
                        scope.launch {
                            widgetReport = withContext(Dispatchers.IO) {
                                WidgetRegistry.refreshAllForcedWithReport(context)
                            }
                            widgetRefreshing = false
                        }
                    }
                }
            }

            SectionTitle("外观")
            SectionCard {
                SettingsRow(
                    Icons.Default.Create,
                    "课表背景",
                    if (bgConfig.hasImage) "蒙层 ${(bgConfig.mask * 100).toInt()}%" else "未设置"
                ) {
                    bgDialogVisible = true
                }
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Text(
                        "课程样式",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        "实色更满；紧凑半透明更轻",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    SegmentedControl(
                        options = listOf("实色填充", "紧凑半透明"),
                        selectedIndex = if (courseStyle == CourseStyle.SOLID) 0 else 1,
                        onSelect = { index ->
                            val next = if (index == 0) CourseStyle.SOLID else CourseStyle.SOFT
                            courseStyle = next
                            UiPrefs.saveCourseStyle(context, next)
                        }
                    )
                }
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Text(
                        "课表密度",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        "只影响网格行高与字号，不改课程数据",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    SegmentedControl(
                        options = ScheduleDensity.entries.map { it.label },
                        selectedIndex = scheduleDensity.ordinal,
                        onSelect = { index ->
                            val next = ScheduleDensity.entries[index]
                            scheduleDensity = next
                            UiPrefs.saveScheduleDensity(context, next)
                        }
                    )
                }
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Text(
                        "课程块信息",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        "简洁只显示课程名；标准含教室和周次；详细再含教师",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    SegmentedControl(
                        options = CourseBlockInfo.entries.map { it.label },
                        selectedIndex = courseBlockInfo.ordinal,
                        onSelect = { index ->
                            val next = CourseBlockInfo.entries[index]
                            courseBlockInfo = next
                            UiPrefs.saveCourseBlockInfo(context, next)
                        }
                    )
                }
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Text(
                        "主题模式",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        "切换立即生效，全部页面统一变化",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ThemeMode.entries.forEach { candidate ->
                            val selected = themeMode == candidate
                            Text(
                                candidate.label,
                                fontSize = 12.5.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            androidx.compose.ui.graphics.Color.Transparent
                                        }
                                    )
                                    .clickable { ThemeController.save(context, candidate) }
                                    .padding(vertical = 7.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            }

            SectionTitle("关于")
            SectionCard {
                // 隐私政策必须能在应用内随时查看（商店审核要求），点开走系统浏览器
                SettingsRow(Icons.Default.Info, "隐私政策", "零收集 · 数据只存本机") {
                    PrivacyConsent.openPolicy(context)
                }
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Text("执课 v1.0", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "零广告 · 无账号 · 数据只保存在本机。\n内置浏览器导入时需要访问教务网站（唯一联网场景），" +
                            "登录密码不经过本应用，关闭导入页面即清除访问记录。",
                        fontSize = 11.5.sp,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (semesterEditorVisible) {
        SemesterSettingsDialog(
            initial = config,
            onDismiss = { semesterEditorVisible = false },
            onSave = {
                viewModel.saveConfig(it)
                semesterEditorVisible = false
            }
        )
    }

    if (timeSlotEditorVisible) {
        TimeSlotEditorDialog(
            initial = timeSlots,
            maxCourseNode = maxNode,
            timetableId = timetable?.id ?: 0L,
            onDismiss = { timeSlotEditorVisible = false },
            onSave = {
                viewModel.saveTimeSlots(it)
                timeSlotEditorVisible = false
            }
        )
    }

    if (bgDialogVisible) {
        BackgroundDialog(
            current = bgConfig,
            dark = appDarkTheme(),
            courseBlockInfo = courseBlockInfo,
            onCourseBlockInfoChange = {
                courseBlockInfo = it
                UiPrefs.saveCourseBlockInfo(context, it)
            },
            onDismiss = { bgDialogVisible = false },
            onPickImage = {
                bgDialogVisible = false
                bgLauncher.launch(arrayOf("image/*"))
            },
            onMaskChange = { viewModel.saveBackground(bgConfig.copy(mask = it)) },
            onClear = {
                viewModel.saveBackground(BgConfig(mask = bgConfig.mask))
                bgDialogVisible = false
            }
        )
    }

    if (widgetReport != null) {
        val report = widgetReport.orEmpty()
        AlertDialog(
            onDismissRequest = { widgetReport = null },
            title = { Text("桌面小组件更新结果") },
            text = {
                Column {
                    report.forEach { result ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(result.widget, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                when {
                                    !result.placed -> "未放置"
                                    result.ok -> "✓ 已重建"
                                    else -> "✗ 失败"
                                },
                                color = when {
                                    !result.placed -> MaterialTheme.colorScheme.onSurfaceVariant
                                    result.ok -> Color(0xFF1D9E75)
                                    else -> MaterialTheme.colorScheme.error
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        result.error?.let { err ->
                            Text(
                                "原因：$err",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                    }
                    if (report.all { it.ok }) {
                        Text(
                            "已强制重建并重新下发（列表由系统异步重新加载）。若 1～2 秒后桌面画面仍未变，" +
                                "问题就在桌面一侧 —— 启动器缓存了旧画面，或组件实例本身已失效：" +
                                "把组件删掉重新添加一次即可恢复。",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { widgetReport = null }) { Text("好") }
            }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 8.dp)
    )
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
    ) {
        Column { content() }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(7.dp)
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.height(18.dp)
            )
        }
        Spacer(Modifier.height(0.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp)
        ) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(
                subtitle,
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}


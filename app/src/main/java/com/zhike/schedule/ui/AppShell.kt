package com.zhike.schedule.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import com.zhike.schedule.browser.BrowserImportActivity
import com.zhike.schedule.ui.manage.CourseManageScreen
import com.zhike.schedule.ui.manage.ManageScreen
import com.zhike.schedule.ui.schedule.ImportPreviewDialog
import com.zhike.schedule.ui.schedule.ScheduleScreen
import com.zhike.schedule.ui.schedule.ScheduleViewModel
import com.zhike.schedule.ui.settings.SettingsScreen

/** 一级导航。顺序即底部栏从左到右的顺序。 */
enum class AppTab(val label: String) {
    SCHEDULE("课表"),
    COURSES("课程"),
    SETTINGS("设置")
}

/**
 * 小组件图标点击后希望落地哪个 Tab。
 *
 * 和原 PendingScreen 同一个思路：Activity 的 onNewIntent 与 Compose 组合
 * 不在同一时机触发，用 Compose 能观察到的状态中转一下。
 */
object PendingTab {
    val state = mutableStateOf<AppTab?>(null)

    fun request(tab: AppTab) {
        state.value = tab
    }
}

/**
 * 应用外壳：底部三 Tab + 二级页 + 全局 Snackbar / 导入预览。
 *
 * 这里只负责「在哪一屏」，不承载业务；周次、课程、导入等状态仍在 ViewModel。
 */
@Composable
fun AppShell(viewModel: ScheduleViewModel) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    // 用 rememberSaveable 顶住旋转 / 进程重建：回到用户离开时的那一屏
    var tab by rememberSaveable { mutableStateOf(AppTab.SCHEDULE) }
    var courseManageOpen by rememberSaveable { mutableStateOf(false) }

    val requestedTab by PendingTab.state
    LaunchedEffect(requestedTab) {
        requestedTab?.let {
            tab = it
            courseManageOpen = false
            PendingTab.state.value = null
        }
    }

    // 全局提示只在这里消费一次，避免各页面各弹一遍
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            val result = snackbarHostState.showSnackbar(
                message = event.text,
                actionLabel = event.actionLabel,
                withDismissAction = event.actionLabel == null,
                duration = if (event.actionLabel == null) {
                    SnackbarDuration.Short
                } else {
                    SnackbarDuration.Long
                }
            )
            if (result == SnackbarResult.ActionPerformed) event.onAction?.invoke()
        }
    }

    // 导入预览提到外壳层：任何 Tab 发起的导入都能弹出，不再强制切回课表
    val importPreview by viewModel.importPreview.collectAsState()

    BackHandler(enabled = courseManageOpen || tab != AppTab.SCHEDULE) {
        if (courseManageOpen) {
            courseManageOpen = false
        } else {
            tab = AppTab.SCHEDULE
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                AppTab.entries.forEach { candidate ->
                    NavigationBarItem(
                        selected = tab == candidate,
                        onClick = {
                            // 进入「课程」时总是先回到课表列表；
                            // 再次点「课程」也从课程详情退回列表，符合底部 Tab 的常见预期。
                            if (candidate == AppTab.COURSES) {
                                courseManageOpen = false
                            }
                            tab = candidate
                        },
                        icon = {
                            Icon(candidate.icon(), contentDescription = candidate.label)
                        },
                        label = { Text(candidate.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    fadeIn(tween(180)) togetherWith fadeOut(tween(150))
                },
                label = "tab"
            ) { target ->
                when (target) {
                    AppTab.SCHEDULE -> ScheduleScreen(
                        viewModel = viewModel,
                        onOpenManage = { tab = AppTab.COURSES },
                        onOpenSettings = { tab = AppTab.SETTINGS },
                        onOpenBrowser = { openBrowser(context) }
                    )

                    AppTab.COURSES -> if (courseManageOpen) {
                        CourseManageScreen(
                            viewModel = viewModel,
                            onBack = { courseManageOpen = false }
                        )
                    } else {
                        // P1 先复用现有的「课表管理」页；P4 再合并成真正的课程页
                        ManageScreen(
                            viewModel = viewModel,
                            onBack = {},
                            onOpenCourses = { courseManageOpen = true },
                            showBack = false
                        )
                    }

                    AppTab.SETTINGS -> SettingsScreen(
                        viewModel = viewModel,
                        onBack = {},
                        onOpenBrowser = { openBrowser(context) },
                        showBack = false
                    )
                }
            }
        }
    }

    importPreview?.let { preview ->
        ImportPreviewDialog(
            preview = preview,
            onDismiss = viewModel::dismissImportPreview,
            onConfirm = viewModel::confirmImport
        )
    }
}

private fun openBrowser(context: android.content.Context) {
    context.startActivity(Intent(context, BrowserImportActivity::class.java))
}

private fun AppTab.icon(): ImageVector = when (this) {
    AppTab.SCHEDULE -> Icons.Default.DateRange
    AppTab.COURSES -> Icons.AutoMirrored.Filled.List
    AppTab.SETTINGS -> Icons.Default.Settings
}

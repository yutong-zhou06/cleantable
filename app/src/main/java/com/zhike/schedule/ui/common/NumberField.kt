package com.zhike.schedule.ui.common

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * 只收数字的小输入框（节次、连堂、周次都用它）。
 *
 * 两条必须同时成立的要求，历史上各踩过一次坑：
 *
 * 1. **编辑过程中允许空**。早先这里把值直接当 Int 用（`value.toString()` 显示、
 *    `toIntOrNull() ?: 0` 回写），于是「删掉默认的 1」会立刻被填回 1 ——
 *    用户想输入 2 只能追加，结果变成 12，根本没法改成一个一位数。
 *    现在文本单独存一份，中途可以是空的，只在**失焦或按完成**时才钳到合法范围。
 *
 * 2. **输入要即时上报，不能只靠失焦**（v1.0.1 修的 bug）。之前只在上面的
 *    commit 里上报，而点「保存 / 应用」这类按钮**不会让输入框失焦**
 *    （Compose 的按钮在触摸模式下不抢焦点），于是刚输入的值留在本地文本里、
 *    外层状态还是旧值，弹窗拿旧值保存 —— 表现为「改完点保存，数值没变」。
 *    现在每输入一个可解析的数字就 `onChange` 一次；外层是弹窗内的临时状态，
 *    真正的写库动作仍在点按钮时发生，不会因此产生多余写入。
 *
 * 空文本不向上报：留空时沿用进来时的值，保证保存出来的数据始终有效。
 */
@Composable
fun NumberField(
    value: Int,
    label: String,
    range: IntRange,
    modifier: Modifier = Modifier,
    labelSize: TextUnit = 11.sp,
    onChange: (Int) -> Unit
) {
    var text by remember { mutableStateOf(value.toString()) }
    // 是否曾被聚焦过：首帧 onFocusChanged 会以 false 回调一次，
    // 没有这个标记就会在刚显示时跑一次 commit
    var focusedOnce by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    // 程序侧改动（重新打开弹窗、起止周互换、切换编辑对象）时跟随新值；
    // 正在输入时不打断，否则会把用户刚打的字覆盖掉
    LaunchedEffect(value) {
        if (!focused && text.toIntOrNull() != value) text = value.toString()
    }

    fun commit() {
        val settled = settleDigits(text, value, range)
        text = settled.toString()
        if (settled != value) onChange(settled)
    }

    val parsed = text.toIntOrNull() ?: -1

    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            // 只留数字、最多两位；这里不做范围校验，否则又变成「打不进一位数」
            val digits = digitsOf(raw)
            text = digits
            // 即时上报，保证点「保存」时外层拿到的是刚输入的值
            digits.toIntOrNull()?.let(onChange)
        },
        label = { Text(label, fontSize = labelSize) },
        singleLine = true,
        isError = parsed !in range,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Done
        ),
        keyboardActions = KeyboardActions(onDone = {
            commit()
            focusManager.clearFocus()
        }),
        modifier = modifier.onFocusChanged { state ->
            focused = state.isFocused
            if (state.isFocused) {
                focusedOnce = true
            } else if (focusedOnce) {
                commit()
            }
        }
    )
}

/** 只保留数字、最多两位。空串是合法的中间状态 */
internal fun digitsOf(raw: String): String = raw.filter { it.isDigit() }.take(2)

/**
 * 把输入文本落成合法整数：留空 / 非数字回落到 [fallback]，越界钳到 [range]。
 *
 * 抽成纯函数是为了能被 JVM 单测钉住 —— 这里是「保存出来的值到底对不对」的唯一出口。
 */
internal fun settleDigits(raw: String?, fallback: Int, range: IntRange): Int {
    val safeRange = if (range.isEmpty()) fallback..fallback else range
    return (raw?.trim()?.toIntOrNull() ?: fallback).coerceIn(safeRange)
}

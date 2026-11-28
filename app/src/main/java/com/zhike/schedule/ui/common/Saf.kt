package com.zhike.schedule.ui.common

import android.content.Context
import android.net.Uri

/**
 * 文件选择器 / 分享入口共用的 SAF 小工具。
 *
 * 放在这里是为了让课表页与设置页共用同一套读取、命名和写回逻辑，
 * 避免「导入」在两处各写一份、行为逐渐分叉。
 */
internal fun readBytesFromSafely(context: Context, uri: Uri): ByteArray? = runCatching {
    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
}.getOrNull()

internal fun writeTextToSafely(context: Context, uri: Uri, text: String): Boolean = runCatching {
    context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
    true
}.getOrDefault(false)

internal fun displayNameSafely(context: Context, uri: Uri): String = runCatching {
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
        if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
    }
}.getOrNull() ?: uri.lastPathSegment.orEmpty()

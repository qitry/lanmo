// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import java.io.File

internal val supportsWallpaperColors: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

internal val writerSans: FontFamily = FontFamily.Default
internal val writerSerif: FontFamily = FontFamily.Serif
internal val writerMono: FontFamily = FontFamily.Monospace

@Composable
internal fun rememberWriterStore(): WriterStore {
    val context = LocalContext.current.applicationContext
    return remember(context) { FileWriterStore(File(context.filesDir, "lanmo")) }
}

@Composable
internal fun rememberWriterPlatform(): WriterPlatform {
    val context = LocalContext.current
    return remember(context) { AndroidWriterPlatform(context) }
}

private class AndroidWriterPlatform(private val context: Context) : WriterPlatform {
    override val versionName: String
        get() = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: LanMoVersion

    override fun copyText(text: String): Boolean = runCatching {
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return false
        clipboard.setPrimaryClip(ClipData.newPlainText("蓝墨", text))
        true
    }.getOrDefault(false)

    override fun exportMarkdown(fileName: String, content: String): ExportResult = runCatching {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, fileName.removeSuffix(".md"))
            putExtra(Intent.EXTRA_TITLE, fileName)
            putExtra(Intent.EXTRA_TEXT, content)
        }
        val chooser = Intent.createChooser(send, "导出 Markdown").apply {
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        ExportResult.Saved
    }.getOrDefault(ExportResult.Failed)
}

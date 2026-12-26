// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.font.FontFamily

/**
 * 各平台共同实现的接口。
 *
 * 公共源码依赖以下由各平台源码集（`writer/src/main`、`writer-desktop/src/main`、`writer-web/src/wasmJsMain`）
 * 提供的顶层声明：
 *
 * - `@Composable fun rememberWriterStore(): WriterStore`
 * - `@Composable fun rememberWriterPlatform(): WriterPlatform`
 * - `@Composable fun rememberFolderPicker(onPicked: (String?) -> Unit): () -> Unit`
 * - `fun openFolderStore(reference: String): FolderStore?`
 * - `val supportsFolderMode: Boolean`
 * - `fun nowMillis(): Long`
 * - `fun formatUpdatedTime(millis: Long, now: Long): String`
 * - `fun timestampForFileName(millis: Long): String`
 * - `val supportsWallpaperColors: Boolean`
 * - `@Composable fun rememberWriterFonts(): WriterFonts`
 * - `@Composable fun rememberMarkdownFilePicker(onPicked: (String?, String?) -> Unit): () -> Unit`
 */

/** 三端各自的字体族。默认界面和编辑器都用鸿蒙黑体，也可以切到系统字体、衬线或等宽。 */
internal data class WriterFonts(
    val harmony: FontFamily,
    val system: FontFamily,
    val serif: FontFamily,
    val mono: FontFamily,
) {
    fun familyFor(choice: FontChoice): FontFamily = when (choice) {
        FontChoice.Harmony -> harmony
        FontChoice.System -> system
        FontChoice.Serif -> serif
        FontChoice.Mono -> mono
    }
}

internal val LocalWriterFonts = staticCompositionLocalOf {
    WriterFonts(FontFamily.Default, FontFamily.Default, FontFamily.Serif, FontFamily.Monospace)
}

/** 平台字体实现（安卓读取 assets，桌面端和网页端读取内置字体文件）。 */
internal interface WriterStore {
    fun read(name: String): String?
    fun write(name: String, value: String)
}

internal enum class ExportResult { Saved, Cancelled, Failed }

internal interface WriterPlatform {
    val versionName: String

    /** 把整篇文稿复制到系统剪贴板。 */
    fun copyText(text: String): Boolean

    /** 把 Markdown 导出成文件。用户取消时返回 [ExportResult.Cancelled]。 */
    fun exportMarkdown(fileName: String, content: String): ExportResult

    /** 下载 / 保存备份归档。网页端用它下载 zip，其他平台在文件模式下直接写入文件夹。 */
    fun saveBackup(fileName: String, bytes: ByteArray): ExportResult = ExportResult.Failed

    /** 读取 Markdown 预览里图片的网络地址或 data: 地址。相对路径由文件夹存储读取。 */
    suspend fun fetchBytes(url: String): ByteArray? = null
}

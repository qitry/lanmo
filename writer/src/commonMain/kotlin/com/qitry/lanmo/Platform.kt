// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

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
 * - `val writerSans: FontFamily` / `writerSerif: FontFamily` / `writerMono: FontFamily`
 */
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
}

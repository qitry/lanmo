// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import com.qitry.lanmo.resources.Res
import java.awt.FileDialog
import java.awt.Frame
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import kotlinx.coroutines.runBlocking

internal val supportsWallpaperColors: Boolean = false

private fun variableFamily(name: String, vararg weights: Int): FontFamily {
    val bytes by lazy { runBlocking { Res.readBytes("files/font/$name.ttf") } }
    return FontFamily(
        weights.map { weight ->
            Font(
                identity = "$name-$weight",
                getData = { bytes },
                weight = FontWeight(weight),
                variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
            )
        },
    )
}

internal val writerSans by lazy { variableFamily("noto_sans", 400, 500, 600, 700) }

internal val writerSerif by lazy { variableFamily("noto_serif", 400, 700) }

internal val writerMono by lazy {
    FontFamily(
        Font(
            identity = "noto_mono",
            getData = { runBlocking { Res.readBytes("files/font/noto_mono.otf") } },
        ),
    )
}

@Composable
internal fun rememberWriterStore(): WriterStore = remember {
    val custom = System.getProperty("lanmo.dataDir")
    val directory = if (custom != null) {
        File(custom)
    } else {
        File(System.getProperty("user.home") ?: ".", ".lanmo")
    }
    FileWriterStore(directory)
}

@Composable
internal fun rememberWriterPlatform(): WriterPlatform = remember { DesktopWriterPlatform() }

private class DesktopWriterPlatform : WriterPlatform {
    override val versionName: String = LanMoVersion

    override fun copyText(text: String): Boolean = runCatching {
        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
        true
    }.getOrDefault(false)

    override fun exportMarkdown(fileName: String, content: String): ExportResult = runCatching {
        val dialog = FileDialog(null as Frame?, "导出 Markdown", FileDialog.SAVE)
        dialog.file = fileName
        dialog.isVisible = true
        val chosenFile = dialog.file
        val directory = dialog.directory ?: System.getProperty("user.home") ?: "."
        dialog.dispose()
        if (chosenFile == null) return ExportResult.Cancelled
        File(directory, chosenFile).writeText(content, Charsets.UTF_8)
        ExportResult.Saved
    }.getOrDefault(ExportResult.Failed)
}

// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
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
import java.net.URI
import java.net.URL
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image

internal val supportsWallpaperColors: Boolean = false

internal val supportsFolderMode: Boolean = true

internal fun decodeImageBytes(bytes: ByteArray): ImageBitmap? =
    runCatching { Image.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull()

private fun staticFamily(name: String, file: String, weights: IntArray): FontFamily = FontFamily(
    weights.map { weight ->
        val bytes by lazy { runBlocking { Res.readBytes("files/font/$file") } }
        Font(
            identity = "$name-$weight",
            getData = { bytes },
            weight = FontWeight(weight),
        )
    },
)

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

private val desktopHarmony by lazy {
    FontFamily(
        Font(
            identity = "harmonyos-regular",
            getData = { runBlocking { Res.readBytes("files/font/harmonyos_regular.ttf") } },
            weight = FontWeight.Normal,
        ),
        Font(
            identity = "harmonyos-bold",
            getData = { runBlocking { Res.readBytes("files/font/harmonyos_bold.ttf") } },
            weight = FontWeight.Bold,
        ),
    )
}

private val desktopSerif by lazy { variableFamily("noto_serif", 400, 700) }

private val desktopMono by lazy { staticFamily("noto_mono", "noto_mono.otf", intArrayOf(400)) }

@Composable
internal fun rememberWriterFonts(): WriterFonts = remember {
    WriterFonts(
        harmony = desktopHarmony,
        system = FontFamily.Default,
        serif = desktopSerif,
        mono = desktopMono,
    )
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
internal fun LanMoBackHandler(
    enabled: Boolean = true,
    onProgress: (Float) -> Unit = {},
    onBack: () -> Unit,
) {
    androidx.compose.ui.backhandler.BackHandler(enabled, onBack)
}

@Composable
internal fun rememberMarkdownFilePicker(onPicked: (String?, String?) -> Unit): () -> Unit {
    val currentOnPicked by rememberUpdatedState(onPicked)
    return remember {
        {
            val chooser = JFileChooser()
            chooser.dialogTitle = "导入 Markdown"
            chooser.fileSelectionMode = JFileChooser.FILES_ONLY
            chooser.isMultiSelectionEnabled = false
            chooser.fileFilter = FileNameExtensionFilter("Markdown 文件 (*.md, *.markdown)", "md", "markdown")
            val result = chooser.showOpenDialog(null)
            if (result == JFileChooser.APPROVE_OPTION) {
                val file = chooser.selectedFile
                if (file != null && file.isFile) {
                    runCatching { file.readText(Charsets.UTF_8) }
                        .onSuccess { currentOnPicked(file.name, it) }
                        .onFailure { currentOnPicked(null, null) }
                } else {
                    currentOnPicked(null, null)
                }
            } else {
                currentOnPicked(null, null)
            }
        }
    }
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

@Composable
internal fun rememberFolderPicker(onPicked: (String?) -> Unit): () -> Unit {
    val currentOnPicked by rememberUpdatedState(onPicked)
    return remember {
        {
            val chooser = JFileChooser()
            chooser.dialogTitle = "选择文稿文件夹"
            chooser.fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
            chooser.isMultiSelectionEnabled = false
            val result = chooser.showOpenDialog(null)
            if (result == JFileChooser.APPROVE_OPTION) {
                currentOnPicked(chooser.selectedFile?.absolutePath)
            } else {
                currentOnPicked(null)
            }
        }
    }
}

internal fun openFolderStore(reference: String): FolderStore? =
    File(reference).takeIf { it.isDirectory }?.let { DesktopFolderStore(it) }

private class DesktopWriterPlatform : WriterPlatform {
    override val versionName: String = LanMoVersion

    override fun copyText(text: String): Boolean = runCatching {
        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
        true
    }.getOrDefault(false)

    override suspend fun fetchBytes(url: String): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            when {
                url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true) -> {
                    val connection = URL(url).openConnection()
                    connection.connectTimeout = 8000
                    connection.readTimeout = 12000
                    connection.getInputStream().use { it.readBytes() }
                }

                url.startsWith("file://") -> File(URI(url)).takeIf { it.isFile }?.readBytes()

                else -> null
            }
        }.getOrNull()
    }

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

/** 桌面端的文件夹存储：直接读写用户选中的本地目录。 */
private class DesktopFolderStore(private val root: File) : FolderStore {
    override val displayName: String get() = root.name.ifEmpty { root.absolutePath }

    override val reference: String get() = root.absolutePath

    private fun file(id: String): File? {
        if (id.contains('/') || id.contains('\\') || id == "." || id == "..") return null
        return File(root, id)
    }

    override fun listMarkdown(): List<FolderFile> =
        root.listFiles().orEmpty()
            .filter { it.isFile && it.name.endsWith(".md", ignoreCase = true) }
            .map { FolderFile(id = it.name, name = it.name, lastModified = it.lastModified()) }

    override fun read(id: String): String? = file(id)?.takeIf { it.isFile }?.let { target ->
        runCatching { target.readText(Charsets.UTF_8) }.getOrNull()
    }

    override fun create(fileName: String, content: String): FolderFile? {
        val target = File(root, fileName)
        if (target.exists()) return null
        return runCatching {
            target.writeText(content, Charsets.UTF_8)
            FolderFile(id = target.name, name = target.name, lastModified = target.lastModified())
        }.getOrNull()
    }

    override fun write(id: String, content: String): Boolean {
        val target = file(id)?.takeIf { it.isFile } ?: return false
        return runCatching {
            val temp = File(root, ".${target.name}.tmp")
            temp.writeText(content, Charsets.UTF_8)
            if (!temp.renameTo(target)) {
                target.writeText(content, Charsets.UTF_8)
                temp.delete()
            }
            true
        }.getOrDefault(false)
    }

    override fun rename(id: String, newName: String): FolderFile? {
        val source = file(id)?.takeIf { it.isFile } ?: return null
        val target = File(root, newName)
        if (target.exists() && target.name != source.name) return null
        return runCatching {
            if (!source.renameTo(target)) return null
            FolderFile(id = target.name, name = target.name, lastModified = target.lastModified())
        }.getOrNull()
    }

    override fun delete(id: String): Boolean = file(id)?.delete() == true

    override fun writeBackup(fileName: String, bytes: ByteArray): Boolean {
        val target = File(root, fileName)
        if (target.exists()) return false
        return runCatching {
            target.writeBytes(bytes)
            true
        }.getOrDefault(false)
    }

    override fun readBytes(relativePath: String): ByteArray? = runCatching {
        val normalized = relativePath.replace('\\', '/').trimStart('/')
        if (normalized.isEmpty()) return null
        val rootPath = root.canonicalFile
        val target = File(root, normalized).canonicalFile
        if (!target.path.startsWith(rootPath.path + File.separator) || !target.isFile) return null
        target.readBytes()
    }.getOrNull()
}

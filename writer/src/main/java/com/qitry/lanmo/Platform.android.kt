// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import java.io.File
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val supportsWallpaperColors: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

internal val supportsFolderMode: Boolean = true

internal fun decodeImageBytes(bytes: ByteArray): ImageBitmap? =
    runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()

@Composable
internal fun rememberWriterFonts(): WriterFonts {
    val assets = LocalContext.current.assets
    return remember(assets) {
        val harmony = FontFamily(
            Font(path = "fonts/harmonyos_regular.ttf", assetManager = assets, weight = FontWeight.Normal),
            Font(path = "fonts/harmonyos_bold.ttf", assetManager = assets, weight = FontWeight.Bold),
        )
        WriterFonts(
            harmony = harmony,
            system = FontFamily.Default,
            serif = FontFamily.Serif,
            mono = FontFamily.Monospace,
        )
    }
}

@Composable
internal fun LanMoBackHandler(
    enabled: Boolean = true,
    onProgress: (Float) -> Unit = {},
    onBack: () -> Unit,
) {
    val currentProgress by rememberUpdatedState(onProgress)
    val currentBack by rememberUpdatedState(onBack)
    PredictiveBackHandler(enabled = enabled) { events ->
        // 取消时 collect 被中断，只有手势提交或普通返回才真正切换状态。
        try {
            events.collect { currentProgress(it.progress.coerceIn(0f, 1f)) }
            currentBack()
        } finally {
            currentProgress(0f)
        }
    }
}

@Composable
internal fun rememberMarkdownFilePicker(onPicked: (String?, String?) -> Unit): () -> Unit {
    val context = LocalContext.current
    val owner = LocalActivityResultRegistryOwner.current ?: return remember { {} }
    val currentOnPicked by rememberUpdatedState(onPicked)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) {
            currentOnPicked(null, null)
        } else {
            val result = runCatching {
                val name = runCatching {
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    }
                }.getOrNull() ?: uri.lastPathSegment ?: "导入文稿.md"
                val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
                name to text
            }.getOrNull()
            if (result != null) currentOnPicked(result.first, result.second) else currentOnPicked(null, null)
        }
    }
    return remember(launcher) { { launcher.launch(arrayOf("*/*")) } }
}

private var lanMoAppContext: Context? = null

/** 在 Activity 创建时记下应用上下文，供恢复上次选择的 SAF 文件夹时使用。 */
internal fun initLanMoContext(context: Context) {
    lanMoAppContext = context.applicationContext
}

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

@Composable
internal fun rememberFolderPicker(onPicked: (String?) -> Unit): () -> Unit {
    val context = LocalContext.current
    val owner = LocalActivityResultRegistryOwner.current ?: return remember { {} }
    val currentOnPicked by rememberUpdatedState(onPicked)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) {
            currentOnPicked(null)
        } else {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            currentOnPicked(uri.toString())
        }
    }
    return remember(launcher) { { launcher.launch(null) } }
}

internal fun openFolderStore(reference: String): FolderStore? = runCatching {
    val context = lanMoAppContext ?: return null
    val uri = Uri.parse(reference)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        if (!DocumentsContract.isTreeUri(uri)) return null
    } else if (uri.pathSegments.firstOrNull() != "tree" || uri.pathSegments.size < 2) {
        return null
    }
    val granted = context.contentResolver.persistedUriPermissions.any {
        it.uri == uri && it.isReadPermission && it.isWritePermission
    }
    if (!granted) return null
    AndroidFolderStore(context, uri)
}.getOrNull()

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

    override suspend fun fetchBytes(url: String): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            when {
                url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true) -> {
                    val connection = URL(url).openConnection()
                    connection.connectTimeout = 8000
                    connection.readTimeout = 12000
                    connection.getInputStream().use { it.readBytes() }
                }

                url.startsWith("content://") -> {
                    context.contentResolver.openInputStream(Uri.parse(url))?.use { it.readBytes() }
                }

                url.startsWith("file://") -> File(Uri.parse(url).path ?: return@runCatching null).takeIf { it.isFile }?.readBytes()

                else -> null
            }
        }.getOrNull()
    }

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

/** 通过 Storage Access Framework 读写用户选中的文件夹，只列出一级目录里的 .md 文件。 */
private class AndroidFolderStore(
    private val context: Context,
    private val treeUri: Uri,
) : FolderStore {
    private val resolver get() = context.contentResolver
    private val treeDocumentId: String = DocumentsContract.getTreeDocumentId(treeUri)
    private val rootDocumentUri: Uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocumentId)

    override val reference: String get() = treeUri.toString()

    override val displayName: String by lazy {
        runCatching {
            resolver.query(
                rootDocumentUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull() ?: Uri.decode(treeUri.lastPathSegment ?: "文件夹")
            .substringAfterLast('/')
            .substringAfterLast(':')
            .ifEmpty { "文件夹" }
    }

    private fun documentUri(id: String): Uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id)

    override fun listMarkdown(): List<FolderFile> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocumentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        val result = ArrayList<FolderFile>()
        runCatching {
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: continue
                    val mime = cursor.getString(2)
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                    if (!name.endsWith(".md", ignoreCase = true)) continue
                    val modified = if (cursor.isNull(3)) 0L else cursor.getLong(3)
                    result += FolderFile(id = id, name = name, lastModified = modified)
                }
            }
        }
        return result
    }

    override fun read(id: String): String? = runCatching {
        resolver.openInputStream(documentUri(id))?.use { it.readBytes().toString(Charsets.UTF_8) }
    }.getOrNull()

    override fun create(fileName: String, content: String): FolderFile? = runCatching {
        val created = DocumentsContract.createDocument(resolver, rootDocumentUri, "text/markdown", fileName) ?: return null
        val id = DocumentsContract.getDocumentId(created)
        if (!write(id, content)) return null
        FolderFile(id = id, name = fileName, lastModified = nowMillis())
    }.getOrNull()

    override fun write(id: String, content: String): Boolean = runCatching {
        val uri = documentUri(id)
        val bytes = content.toByteArray(Charsets.UTF_8)
        val stream = runCatching { resolver.openOutputStream(uri, "wt") }.getOrNull()
            ?: resolver.openOutputStream(uri, "w")
            ?: return false
        stream.use { it.write(bytes) }
        true
    }.getOrDefault(false)

    override fun rename(id: String, newName: String): FolderFile? = runCatching {
        val renamed = DocumentsContract.renameDocument(resolver, documentUri(id), newName) ?: return null
        val newId = DocumentsContract.getDocumentId(renamed)
        FolderFile(id = newId, name = newName, lastModified = nowMillis())
    }.getOrNull()

    override fun delete(id: String): Boolean = runCatching {
        DocumentsContract.deleteDocument(resolver, documentUri(id))
    }.getOrDefault(false)

    override fun writeBackup(fileName: String, bytes: ByteArray): Boolean = runCatching {
        val created = DocumentsContract.createDocument(resolver, rootDocumentUri, "application/zip", fileName) ?: return false
        val stream = runCatching { resolver.openOutputStream(created, "wt") }.getOrNull()
            ?: resolver.openOutputStream(created, "w")
            ?: return false
        stream.use { it.write(bytes) }
        true
    }.getOrDefault(false)

    override fun readBytes(relativePath: String): ByteArray? = runCatching {
        val segments = relativePath.replace('\\', '/').split('/').filter { it.isNotEmpty() && it != "." }
        if (segments.isEmpty() || segments.any { it == ".." }) return null
        var parentId = treeDocumentId
        var documentId: String? = null
        for (segment in segments) {
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            )
            var found: String? = null
            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    if (cursor.getString(1) == segment) {
                        found = cursor.getString(0)
                        break
                    }
                }
            }
            if (found == null) return null
            documentId = found
            parentId = found!!
        }
        resolver.openInputStream(documentUri(documentId!!))?.use { it.readBytes() }
    }.getOrNull()
}

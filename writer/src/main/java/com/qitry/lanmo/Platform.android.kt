// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import java.io.File

internal val supportsWallpaperColors: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

internal val supportsFolderMode: Boolean = true

internal val writerSans: FontFamily = FontFamily.Default
internal val writerSerif: FontFamily = FontFamily.Serif
internal val writerMono: FontFamily = FontFamily.Monospace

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
    if (!DocumentsContract.isTreeUri(uri)) return null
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
}

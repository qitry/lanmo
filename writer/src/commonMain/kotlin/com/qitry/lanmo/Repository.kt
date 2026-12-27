// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal const val DocumentsFile = "documents.json"
internal const val SettingsFile = "settings.json"

private val RepositoryJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    encodeDefaults = true
}

internal fun loadWriterSettings(store: WriterStore): WriterSettings {
    val raw = runCatching { store.read(SettingsFile) }.getOrNull() ?: return WriterSettings()
    return runCatching { RepositoryJson.decodeFromString(WriterSettings.serializer(), raw) }.getOrElse { WriterSettings() }
}

/** 设置的内存状态。改动立即生效，落盘由调用方防抖后执行；网页端保存时会把主题恢复为默认值。 */
internal class SettingsState(private val store: WriterStore) {
    var value by mutableStateOf(loadWriterSettings(store))
        private set

    fun update(transform: (WriterSettings) -> WriterSettings) {
        value = transform(value)
    }

    fun persist() {
        val saved = if (supportsFolderMode) value else value.withDefaultTheme()
        runCatching { store.write(SettingsFile, RepositoryJson.encodeToString(WriterSettings.serializer(), saved)) }
    }
}

/**
 * 文稿的内存状态。
 *
 * - 网页端（[folder] 为 null）：文稿存在 [store] 的 JSON 里，标题和正文都在内存中维护。
 * - 客户端文件模式（[folder] 非 null）：每篇文稿对应文件夹里的一个 .md 文件，标题就是文件名主干，
 *   正文写入直接落到文件上。
 */
internal class DocumentRepository(
    private val store: WriterStore,
    private val folder: FolderStore? = null,
    private val now: () -> Long = ::nowMillis,
) {
    private val documentsSerializer = ListSerializer(Document.serializer())

    val isFileMode: Boolean get() = folder != null
    val folderName: String? get() = folder?.displayName
    val folderReference: String? get() = folder?.reference
    val storeFolder: FolderStore? get() = folder

    var documents by mutableStateOf(loadDocuments())
        private set

    private fun loadDocuments(): List<Document> {
        val folderStore = folder
        if (folderStore != null) {
            return folderStore.listMarkdown()
                .map { file ->
                    val body = runCatching { folderStore.read(file.id) }.getOrNull().orEmpty()
                    Document(
                        id = file.id,
                        title = titleFromFileName(file.name),
                        body = body,
                        createdAt = file.lastModified,
                        updatedAt = file.lastModified,
                        pinned = false,
                    )
                }
                .sortedByDescending { it.updatedAt }
        }
        val raw = runCatching { store.read(DocumentsFile) }.getOrNull()
        if (raw != null) {
            return runCatching { RepositoryJson.decodeFromString(documentsSerializer, raw) }.getOrElse { emptyList() }
        }
        val welcome = createWelcomeDocument(now())
        val initial = listOf(welcome)
        runCatching { store.write(DocumentsFile, RepositoryJson.encodeToString(documentsSerializer, initial)) }
        return initial
    }

    fun document(id: String): Document? = documents.firstOrNull { it.id == id }

    fun createDocument(): Document? {
        val timestamp = now()
        val folderStore = folder
        if (folderStore != null) {
            val existing = documents.map { it.title.lowercase() }.toSet()
            val title = uniqueTitle("未命名文稿", existing)
            val file = folderStore.create(markdownFileName(title), "") ?: return null
            val doc = Document(
                id = file.id,
                title = titleFromFileName(file.name),
                body = "",
                createdAt = timestamp,
                updatedAt = timestamp,
            )
            documents = listOf(doc) + documents
            return doc
        }
        val doc = Document(id = newDocumentId(timestamp), createdAt = timestamp, updatedAt = timestamp)
        documents = listOf(doc) + documents
        return doc
    }

    /** 更新正文（本地模式同时更新标题）。返回是否写入成功。 */
    fun updateContent(id: String, title: String, body: String): Boolean {
        val timestamp = now()
        val folderStore = folder
        if (folderStore != null) {
            val current = document(id) ?: return false
            val ok = folderStore.write(id, body)
            if (!ok) return false
            documents = documents.map { doc ->
                if (doc.id == id) doc.copy(title = current.title, body = body, updatedAt = timestamp) else doc
            }
            return true
        }
        documents = documents.map { doc ->
            if (doc.id == id && (doc.title != title || doc.body != body)) {
                doc.copy(title = title, body = body, updatedAt = timestamp)
            } else {
                doc
            }
        }
        return true
    }

    /** 文件模式下把标题改成新文件名；本地模式直接更新标题。 */
    fun renameDocument(id: String, newTitle: String): RenameResult {
        val current = document(id) ?: return RenameResult.Failed
        val folderStore = folder
        if (folderStore == null) {
            val clean = newTitle.trim().ifEmpty { "未命名文稿" }
            updateContent(id, clean, current.body)
            return RenameResult.Ok(id, clean)
        }
        val clean = sanitizeTitleForFileName(newTitle)
        if (clean == current.title) return RenameResult.Ok(current.id, current.title)
        if (documents.any { it.id != id && it.title.equals(clean, ignoreCase = true) }) {
            return RenameResult.Conflict(clean)
        }
        val renamed = folderStore.rename(id, markdownFileName(clean)) ?: return RenameResult.Failed
        val timestamp = now()
        val updated = current.copy(
            id = renamed.id,
            title = titleFromFileName(renamed.name),
            updatedAt = timestamp,
        )
        documents = documents.map { if (it.id == id) updated else it }
        return RenameResult.Ok(updated.id, updated.title)
    }

    fun togglePinned(id: String) {
        if (folder != null) return
        val timestamp = now()
        documents = documents.map { doc ->
            if (doc.id == id) doc.copy(pinned = !doc.pinned, updatedAt = timestamp) else doc
        }
    }

    fun duplicate(id: String): Document? {
        val source = document(id) ?: return null
        val timestamp = now()
        val folderStore = folder
        if (folderStore != null) {
            val existing = documents.map { it.title.lowercase() }.toSet()
            val title = uniqueTitle("${source.title} 副本", existing)
            val file = folderStore.create(markdownFileName(title), source.body) ?: return null
            val copy = Document(
                id = file.id,
                title = titleFromFileName(file.name),
                body = source.body,
                createdAt = timestamp,
                updatedAt = timestamp,
            )
            val index = documents.indexOfFirst { it.id == id }.coerceAtLeast(0)
            documents = documents.toMutableList().apply { add(index + 1, copy) }
            return copy
        }
        val title = if (source.title.isBlank()) "" else "${source.title} 副本"
        val copy = Document(
            id = newDocumentId(timestamp),
            title = title,
            body = source.body,
            createdAt = timestamp,
            updatedAt = timestamp,
        )
        val index = documents.indexOfFirst { it.id == id }.coerceAtLeast(0)
        documents = documents.toMutableList().apply { add(index + 1, copy) }
        return copy
    }

    fun delete(id: String): Boolean {
        val folderStore = folder
        if (folderStore != null && !folderStore.delete(id)) return false
        documents = documents.filterNot { it.id == id }
        return true
    }

    fun writeBackupFile(fileName: String, bytes: ByteArray): Boolean = folder?.writeBackup(fileName, bytes) ?: false

    /** 导入一个 .md 文件。标题取自文件名，重名时自动追加序号。 */
    fun importMarkdown(fileName: String, content: String): Document? {
        val timestamp = now()
        val baseName = fileName.substringAfterLast('/').substringAfterLast('\\')
        val existing = documents.map { it.title.lowercase() }.toSet()
        val title = uniqueTitle(titleFromFileName(baseName), existing)
        val folderStore = folder
        if (folderStore != null) {
            val file = folderStore.create(markdownFileName(title), content) ?: return null
            val doc = Document(
                id = file.id,
                title = titleFromFileName(file.name),
                body = content,
                createdAt = timestamp,
                updatedAt = timestamp,
            )
            documents = listOf(doc) + documents
            return doc
        }
        val doc = Document(
            id = newDocumentId(timestamp),
            title = title,
            body = content,
            createdAt = timestamp,
            updatedAt = timestamp,
        )
        documents = listOf(doc) + documents
        return doc
    }

    fun persistDocuments(): Boolean {
        if (folder != null) return true
        return runCatching { store.write(DocumentsFile, RepositoryJson.encodeToString(documentsSerializer, documents)) }.isSuccess
    }

    fun persistAll() {
        persistDocuments()
    }
}

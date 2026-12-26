// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

internal const val DocumentsFile = "documents.json"
internal const val SettingsFile = "settings.json"

/** 文稿与设置的内存状态。每次改动立即更新界面，落盘由调用方防抖后执行。 */
internal class DocumentRepository(
    private val store: WriterStore,
    private val now: () -> Long = ::nowMillis,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
    }
    private val documentsSerializer = ListSerializer(Document.serializer())

    var documents by mutableStateOf(loadDocuments())
        private set

    var settings by mutableStateOf(loadSettings())
        private set

    private fun loadDocuments(): List<Document> {
        val raw = runCatching { store.read(DocumentsFile) }.getOrNull()
        if (raw != null) {
            return runCatching { json.decodeFromString(documentsSerializer, raw) }.getOrElse { emptyList() }
        }
        val welcome = createWelcomeDocument(now())
        val initial = listOf(welcome)
        runCatching { store.write(DocumentsFile, json.encodeToString(documentsSerializer, initial)) }
        return initial
    }

    private fun loadSettings(): WriterSettings {
        val raw = runCatching { store.read(SettingsFile) }.getOrNull() ?: return WriterSettings()
        return runCatching { json.decodeFromString(WriterSettings.serializer(), raw) }.getOrElse { WriterSettings() }
    }

    fun document(id: String): Document? = documents.firstOrNull { it.id == id }

    fun createDocument(): Document {
        val timestamp = now()
        val doc = Document(id = newDocumentId(timestamp), createdAt = timestamp, updatedAt = timestamp)
        documents = listOf(doc) + documents
        return doc
    }

    fun updateContent(id: String, title: String, body: String) {
        val timestamp = now()
        documents = documents.map { doc ->
            if (doc.id == id && (doc.title != title || doc.body != body)) {
                doc.copy(title = title, body = body, updatedAt = timestamp)
            } else {
                doc
            }
        }
    }

    fun togglePinned(id: String) {
        val timestamp = now()
        documents = documents.map { doc ->
            if (doc.id == id) doc.copy(pinned = !doc.pinned, updatedAt = timestamp) else doc
        }
    }

    fun duplicate(id: String): Document? {
        val source = document(id) ?: return null
        val timestamp = now()
        val title = if (source.title.isBlank()) "" else "${source.title} 副本"
        val copy = Document(
            id = newDocumentId(timestamp),
            title = title,
            body = source.body,
            createdAt = timestamp,
            updatedAt = timestamp,
        )
        val index = documents.indexOfFirst { it.id == id }.coerceAtLeast(0)
        val next = documents.toMutableList().apply { add(index + 1, copy) }
        documents = next
        return copy
    }

    fun delete(id: String) {
        documents = documents.filterNot { it.id == id }
    }

    fun updateSettings(transform: (WriterSettings) -> WriterSettings) {
        settings = transform(settings)
    }

    fun persistDocuments() {
        runCatching { store.write(DocumentsFile, json.encodeToString(documentsSerializer, documents)) }
    }

    fun persistSettings() {
        runCatching { store.write(SettingsFile, json.encodeToString(WriterSettings.serializer(), settings)) }
    }

    fun persistAll() {
        persistDocuments()
        persistSettings()
    }
}

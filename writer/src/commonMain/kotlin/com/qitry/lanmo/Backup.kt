// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
internal data class BackupMeta(
    val version: Int = 1,
    val createdAt: Long,
    val mode: String,
    val documents: List<Document>,
    val settings: WriterSettings,
)

private val BackupJson = Json {
    encodeDefaults = true
    prettyPrint = true
    ignoreUnknownKeys = true
}

/**
 * 一键备份的内容：每篇文稿一个 .md 文件，再加一份含完整元数据的 lanmo-backup.json。
 * 文稿标题里的非法文件名字符会清理掉，重名时追加序号。
 */
internal fun buildBackupArchive(repository: DocumentRepository, createdAt: Long): ByteArray {
    val entries = ArrayList<Pair<String, ByteArray>>()
    val used = HashSet<String>()
    for (doc in repository.documents) {
        val base = uniqueTitle(sanitizeTitleForFileName(doc.displayTitle), used)
        used += base.lowercase()
        entries += "${base}.md" to markdownDocumentText(doc.title, doc.body).toByteArray(Charsets.UTF_8)
    }
    val meta = BackupMeta(
        createdAt = createdAt,
        mode = if (repository.isFileMode) "folder" else "local",
        documents = repository.documents,
        settings = repository.settings.copy(folderReference = ""),
    )
    entries += "lanmo-backup.json" to BackupJson.encodeToString(meta).toByteArray(Charsets.UTF_8)
    return buildZip(entries)
}

// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

/** 文件夹里的一个 Markdown 文件。[id] 是平台用来定位文件的标识，改名后可能变化。 */
internal data class FolderFile(val id: String, val name: String, val lastModified: Long)

/**
 * 客户端文件编辑模式下的文件夹存储：安卓用 SAF 目录树，桌面端用本地目录。
 * 网页端不启用文件模式。
 */
internal interface FolderStore {
    val displayName: String
    val reference: String

    fun listMarkdown(): List<FolderFile>
    fun read(id: String): String?
    fun create(fileName: String, content: String): FolderFile?
    fun write(id: String, content: String): Boolean
    fun rename(id: String, newName: String): FolderFile?
    fun delete(id: String): Boolean
    fun writeBackup(fileName: String, bytes: ByteArray): Boolean

    /** 读取文件夹里的二进制文件（例如 Markdown 引用的相对路径图片）。 */
    fun readBytes(relativePath: String): ByteArray? = null
}

/** 标题更新的结果。文件模式下改名会得到新的文件 id；重名或失败时由界面提示并恢复原标题。 */
internal sealed interface RenameResult {
    data class Ok(val id: String, val title: String) : RenameResult
    data class Conflict(val title: String) : RenameResult
    data object Failed : RenameResult
}

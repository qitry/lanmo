// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qitry.lanmo.Document
import com.qitry.lanmo.DocumentRepository
import com.qitry.lanmo.SettingsState
import com.qitry.lanmo.formatUpdatedTime
import com.qitry.lanmo.markdownExcerpt
import com.qitry.lanmo.nowMillis
import com.qitry.lanmo.rememberMarkdownFilePicker
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupDropdownItem
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiEmptyState
import ui.feice.mochi.basic.MochiIconDropdown
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiSearchBar
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.MochiToastState
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.effect.content.MochiRoomVisibility
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.rows
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.theme.MochiTheme

@Composable
internal fun HomeScreen(
    repository: DocumentRepository,
    settingsState: SettingsState,
    toast: MochiToastState,
    onSettings: (SettingsPage) -> Unit,
    onOpen: (String) -> Unit,
    onBackup: () -> Unit,
) {
    val tabs = remember {
        persistentListOf(
            MochiTabItem(
                label = "文稿",
                selectedIcon = { tint -> MochiLucideIcon("file-text", tint = tint, style = MochiIconStyle.Filled) },
            ) { tint -> MochiLucideIcon("file-text", tint = tint) },
            MochiTabItem(
                label = "设置",
                selectedIcon = { tint -> MochiLucideIcon("settings", tint = tint, style = MochiIconStyle.Filled) },
            ) { tint -> MochiLucideIcon("settings", tint = tint) },
        )
    }
    MochiTabScaffold(items = tabs) { index ->
        if (index == 0) {
            LibraryTab(repository, settingsState, toast, onOpen, onBackup)
        } else {
            SettingsMainScreen(repository, settingsState, onSettings)
        }
    }
}

@Composable
private fun LibraryTab(
    repository: DocumentRepository,
    settingsState: SettingsState,
    toast: MochiToastState,
    onOpen: (String) -> Unit,
    onBackup: () -> Unit,
) {
    val documents = repository.documents
    val fileMode = repository.isFileMode
    val settings = settingsState.value
    var query by rememberSaveable { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }
    val fileActions = remember {
        persistentListOf(
            MochiItem("导入 Markdown", icon = { MochiLucideIcon("file-down", tint = it, size = 18.dp) }),
            MochiItem("备份全部文稿", icon = { MochiLucideIcon("archive", tint = it, size = 18.dp) }),
        )
    }
    var pendingDelete by remember { mutableStateOf<Document?>(null) }

    val sortedDocuments = remember(documents) {
        documents.sortedWith(
            compareByDescending<Document> { it.pinned }.thenByDescending { it.updatedAt },
        )
    }
    val filtered = remember(sortedDocuments, query) {
        val keyword = query.trim()
        if (keyword.isEmpty()) {
            sortedDocuments
        } else {
            sortedDocuments.filter { document ->
                document.title.contains(keyword, ignoreCase = true) ||
                    document.body.contains(keyword, ignoreCase = true)
            }
        }
    }

    val createDocument = {
        val doc = repository.createDocument()
        if (doc != null) {
            repository.persistDocuments()
            onOpen(doc.id)
        } else {
            toast.show("无法创建文稿")
        }
    }
    val emptyAction: (@Composable () -> Unit)? = if (query.isBlank()) {
        {
            MochiButton(onClick = createDocument) {
                Text("新建文稿")
            }
        }
    } else {
        null
    }
    val pickMarkdown = rememberMarkdownFilePicker { name, content ->
        if (name != null && content != null) {
            val imported = repository.importMarkdown(name, content)
            if (imported != null) {
                repository.persistDocuments()
                toast.show("已导入「${imported.displayTitle}」")
            } else {
                toast.show("导入失败")
            }
        }
    }

    MochiLazyLargeTitleScaffold(
        title = "文稿",
        subtitle = repository.folderName,
        titleActions = {
            MochiRoomVisibility(visible = query.isNotBlank()) {
                MochiCounterText(
                    value = filtered.size.toLong(),
                    style = MochiTheme.textStyles.subhead,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                    format = { "$it 篇" },
                )
            }
        },
        actions = {
            MochiBarGroup(navId = "library.actions") {
                MochiBarGroupDropdownItem(
                    expanded = menuOpen,
                    onExpandedChange = { menuOpen = it },
                    items = fileActions,
                    onItemClick = { if (it == 0) pickMarkdown() else onBackup() },
                    navId = "library.files",
                    contentKey = "ellipsis",
                    width = 44.dp,
                ) {
                    MochiLucideIcon("ellipsis", contentDescription = "导入与备份")
                }
                MochiBarGroupItem(
                    onClick = createDocument,
                    navId = "library.new",
                    contentKey = "plus",
                    width = 44.dp,
                ) {
                    MochiLucideIcon("plus", contentDescription = "新建文稿")
                }
            }
        },
        searchBar = {
            MochiSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "搜索标题和正文",
                height = 44.dp,
            )
        },
    ) {
        if (filtered.isEmpty()) {
            item(key = "empty") {
                MochiEmptyState(
                    title = when {
                        query.isNotBlank() -> "没有找到相关文稿"
                        fileMode -> "这个文件夹里还没有文稿"
                        else -> "还没有文稿"
                    },
                    icon = { MochiLucideIcon(if (query.isBlank()) "feather" else "search", size = 40.dp) },
                    action = emptyAction,
                )
            }
        } else {
            mochiListSection(key = "documents") {
                rows(filtered, key = { it.id }) { doc ->
                    DocumentRow(
                        document = doc,
                        fileMode = fileMode,
                        showExcerpt = settings.showExcerpt,
                        onOpen = { onOpen(doc.id) },
                        onTogglePin = {
                            repository.togglePinned(doc.id)
                            repository.persistDocuments()
                        },
                        onDuplicate = {
                            val copy = repository.duplicate(doc.id)
                            if (copy != null) {
                                repository.persistDocuments()
                                toast.show("已创建副本")
                            } else {
                                toast.show("无法创建副本")
                            }
                        },
                        onDelete = { pendingDelete = doc },
                    )
                }
            }
        }
    }

    val deleteTarget = pendingDelete
    MochiDialog(
        visible = deleteTarget != null,
        onDismissRequest = { pendingDelete = null },
        title = "删除这篇文稿？",
        message = deleteTarget?.let {
            if (fileMode) "「${it.displayTitle}」会从文件夹里删除，无法恢复。" else "「${it.displayTitle}」删除后无法恢复。"
        },
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel),
            MochiDialogAction("删除", MochiDialogActionRole.Destructive) {
                deleteTarget?.let {
                    if (repository.delete(it.id)) {
                        repository.persistDocuments()
                        toast.show("已删除文稿")
                    } else {
                        toast.show("删除失败")
                    }
                }
            },
        ),
    )
}

@Composable
private fun DocumentRow(
    document: Document,
    fileMode: Boolean,
    showExcerpt: Boolean,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val menuItems = remember(fileMode, document.pinned) {
        val actions = persistentListOf(
            MochiItem("创建副本", icon = { MochiLucideIcon("copy", tint = it, size = 18.dp) }),
            MochiItem("删除", destructive = true, divider = true, icon = { MochiLucideIcon("trash", tint = it, size = 18.dp) }),
        )
        if (fileMode) actions else actions.add(
            0,
            MochiItem(
                label = if (document.pinned) "取消置顶" else "置顶",
                icon = { MochiLucideIcon(if (document.pinned) "pin-off" else "pin", tint = it, size = 18.dp) },
            ),
        )
    }
    val excerpt = remember(showExcerpt, document.body, document.title) {
        if (showExcerpt) markdownExcerpt(document.body, title = document.displayTitle).ifBlank { null } else null
    }
    MochiListRow(
        title = document.displayTitle,
        subtitle = excerpt,
        value = if (document.updatedAt > 0L) formatUpdatedTime(document.updatedAt, nowMillis()) else null,
        onClick = onOpen,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!fileMode) {
                    MochiRoomVisibility(document.pinned) {
                        MochiLucideIcon(
                            "pin",
                            style = MochiIconStyle.Filled,
                            tint = MochiTheme.colorScheme.primary,
                            size = 16.dp,
                            contentDescription = "置顶",
                            modifier = Modifier.padding(end = 4.dp),
                        )
                    }
                }
                MochiIconDropdown(
                    expanded = menuOpen,
                    onExpandedChange = { menuOpen = it },
                    items = menuItems,
                    onItemClick = { index ->
                        when (menuItems.lastIndex - index) {
                            0 -> onDelete()
                            1 -> onDuplicate()
                            else -> onTogglePin()
                        }
                    },
                    size = 44.dp,
                ) {
                    MochiLucideIcon("ellipsis", size = 18.dp, contentDescription = "文稿操作")
                }
            }
        },
    )
}

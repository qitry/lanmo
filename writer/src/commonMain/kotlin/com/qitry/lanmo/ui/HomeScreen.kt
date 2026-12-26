// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qitry.lanmo.Appearance
import com.qitry.lanmo.Document
import com.qitry.lanmo.DocumentRepository
import com.qitry.lanmo.EditorFont
import com.qitry.lanmo.EditorFontSize
import com.qitry.lanmo.LanMoVersion
import com.qitry.lanmo.formatUpdatedTime
import com.qitry.lanmo.markdownExcerpt
import com.qitry.lanmo.nowMillis
import com.qitry.lanmo.supportsWallpaperColors
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiEmptyState
import ui.feice.mochi.basic.MochiIconDropdown
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiSearchBar
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.MochiToastState
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListPickerRow
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListStatusChip
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.rows
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.navigation.MochiTabScaffold

@Composable
internal fun HomeScreen(
    repository: DocumentRepository,
    toast: MochiToastState,
    onOpen: (String) -> Unit,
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
            LibraryTab(repository, toast, onOpen)
        } else {
            SettingsTab(repository)
        }
    }
}

@Composable
private fun LibraryTab(
    repository: DocumentRepository,
    toast: MochiToastState,
    onOpen: (String) -> Unit,
) {
    val documents = repository.documents
    var query by rememberSaveable { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<Document?>(null) }

    val filtered = remember(documents, query) {
        val keyword = query.trim()
        val sorted = documents.sortedWith(
            compareByDescending<Document> { it.pinned }.thenByDescending { it.updatedAt },
        )
        if (keyword.isEmpty()) {
            sorted
        } else {
            sorted.filter { it.title.contains(keyword, ignoreCase = true) || it.body.contains(keyword, ignoreCase = true) }
        }
    }

    val createDocument = {
        val doc = repository.createDocument()
        repository.persistDocuments()
        onOpen(doc.id)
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

    MochiLazyLargeTitleScaffold(
        title = "文稿",
        actions = {
            MochiBarIconButton(
                onClick = createDocument,
                navId = "lanmo.new",
                contentKey = "plus",
            ) {
                MochiLucideIcon("plus", contentDescription = "新建文稿")
            }
        },
        searchBar = {
            MochiSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "搜索标题和正文",
            )
        },
    ) {
        if (filtered.isEmpty()) {
            item(key = "empty") {
                MochiEmptyState(
                    title = if (query.isBlank()) "还没有文稿" else "没有找到相关文稿",
                    message = if (query.isBlank()) "新建一篇，开始写作。" else "换个关键词试试。",
                    icon = { MochiLucideIcon(if (query.isBlank()) "feather" else "search", size = 40.dp) },
                    action = emptyAction,
                )
            }
        } else {
            mochiListSection(key = "documents") {
                rows(filtered, key = { it.id }) { doc ->
                    DocumentRow(
                        document = doc,
                        onOpen = { onOpen(doc.id) },
                        onTogglePin = { repository.togglePinned(doc.id) },
                        onDuplicate = {
                            repository.duplicate(doc.id)
                            toast.show("已创建副本")
                        },
                        onDelete = { pendingDelete = doc },
                    )
                }
            }
            item(key = "bottom-space") {
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    val deleteTarget = pendingDelete
    MochiDialog(
        visible = deleteTarget != null,
        onDismissRequest = { pendingDelete = null },
        title = "删除这篇文稿？",
        message = deleteTarget?.let { "「${it.displayTitle}」删除后无法恢复。" },
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel),
            MochiDialogAction("删除", MochiDialogActionRole.Destructive) {
                deleteTarget?.let {
                    repository.delete(it.id)
                    repository.persistDocuments()
                    toast.show("已删除文稿")
                }
            },
        ),
    )
}

@Composable
private fun DocumentRow(
    document: Document,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val menuItems = remember(document.pinned) {
        persistentListOf(
            MochiItem(
                label = if (document.pinned) "取消置顶" else "置顶",
                icon = { tint -> MochiLucideIcon(if (document.pinned) "pin-off" else "pin", tint = tint, size = 18.dp) },
            ),
            MochiItem(
                label = "创建副本",
                icon = { tint -> MochiLucideIcon("copy", tint = tint, size = 18.dp) },
            ),
            MochiItem(
                label = "删除",
                destructive = true,
                divider = true,
                icon = { tint -> MochiLucideIcon("trash", tint = tint, size = 18.dp) },
            ),
        )
    }
    val excerpt = remember(document.body) { markdownExcerpt(document.body) }
    val statusSlot: (@Composable () -> Unit)? = if (document.pinned) {
        {
            MochiListStatusChip(
                text = "置顶",
                icon = { tint -> MochiLucideIcon("pin", style = MochiIconStyle.Filled, tint = tint, size = 14.dp) },
            )
        }
    } else {
        null
    }
    MochiListRow(
        title = document.displayTitle,
        subtitle = excerpt.ifEmpty { "还没有内容" },
        value = formatUpdatedTime(document.updatedAt, nowMillis()),
        status = statusSlot,
        onClick = onOpen,
        trailing = {
            MochiIconDropdown(
                expanded = menuOpen,
                onExpandedChange = { menuOpen = it },
                items = menuItems,
                onItemClick = { index ->
                    when (index) {
                        0 -> onTogglePin()
                        1 -> onDuplicate()
                        else -> onDelete()
                    }
                },
                size = 36.dp,
            ) {
                MochiLucideIcon("ellipsis", size = 18.dp, contentDescription = "文稿操作")
            }
        },
    )
}

@Composable
private fun SettingsTab(repository: DocumentRepository) {
    val settings = repository.settings
    val appearanceOptions = remember { persistentListOf("跟随系统", "浅色", "深色") }
    val fontSizeOptions = remember { EditorFontSize.entries.map { it.label }.toImmutableList() }
    val fontOptions = remember { EditorFont.entries.map { it.label }.toImmutableList() }

    MochiCompactTitleScaffold(title = "设置") {
        MochiListSection(header = "外观") {
            MochiListPickerRow(
                title = "颜色模式",
                options = appearanceOptions,
                selectedIndex = settings.appearance.ordinal,
                onSelect = { index ->
                    repository.updateSettings { it.copy(appearance = Appearance.entries[index]) }
                },
            )
            if (supportsWallpaperColors) {
                MochiListRow(
                    title = "壁纸取色",
                    subtitle = "主题色跟随系统壁纸变化",
                    trailing = {
                        MochiSwitch(
                            checked = settings.monet,
                            onCheckedChange = { checked ->
                                repository.updateSettings { it.copy(monet = checked) }
                            },
                        )
                    },
                )
            }
        }
        MochiListSection(header = "写作") {
            MochiListPickerRow(
                title = "正文字号",
                options = fontSizeOptions,
                selectedIndex = settings.fontSize.ordinal,
                onSelect = { index ->
                    repository.updateSettings { it.copy(fontSize = EditorFontSize.entries[index]) }
                },
            )
            MochiListPickerRow(
                title = "编辑器字体",
                options = fontOptions,
                selectedIndex = settings.editorFont.ordinal,
                onSelect = { index ->
                    repository.updateSettings { it.copy(editorFont = EditorFont.entries[index]) }
                },
            )
        }
        MochiListSection(header = "关于", footer = "界面组件来自 Mochi Compose，遵循 Apache 2.0 许可。") {
            MochiListRow(title = "版本", value = LanMoVersion)
            MochiListRow(title = "文稿数量", value = "${repository.documents.size} 篇")
        }
    }
}

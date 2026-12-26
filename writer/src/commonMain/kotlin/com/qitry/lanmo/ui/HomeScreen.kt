// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.qitry.lanmo.Appearance
import com.qitry.lanmo.Document
import com.qitry.lanmo.DocumentRepository
import com.qitry.lanmo.DefaultToolbarActions
import com.qitry.lanmo.EditorFontSize
import com.qitry.lanmo.FontChoice
import com.qitry.lanmo.LanMoVersion
import com.qitry.lanmo.PaletteChoice
import com.qitry.lanmo.SettingsState
import com.qitry.lanmo.ThemeStyle
import com.qitry.lanmo.ToolbarAction
import com.qitry.lanmo.TopBarEdge
import com.qitry.lanmo.WriterSettings
import com.qitry.lanmo.formatUpdatedTime
import com.qitry.lanmo.markdownExcerpt
import com.qitry.lanmo.nowMillis
import com.qitry.lanmo.supportsFolderMode
import com.qitry.lanmo.supportsWallpaperColors
import com.qitry.lanmo.rememberMarkdownFilePicker
import com.qitry.lanmo.toPaletteStyle
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupItem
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
import ui.feice.mochi.list.MochiListSectionFooter
import ui.feice.mochi.list.MochiListSliderRow
import ui.feice.mochi.list.MochiListStatusChip
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.rows
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.picker.MochiSeedPalette
import ui.feice.mochi.theme.MochiTheme

@Composable
internal fun HomeScreen(
    repository: DocumentRepository,
    settingsState: SettingsState,
    toast: MochiToastState,
    onPickFolder: () -> Unit,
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
            LibraryTab(repository, toast, onOpen, onBackup)
        } else {
            SettingsTab(repository, settingsState, onPickFolder, onBackup)
        }
    }
}

@Composable
private fun LibraryTab(
    repository: DocumentRepository,
    toast: MochiToastState,
    onOpen: (String) -> Unit,
    onBackup: () -> Unit,
) {
    val documents = repository.documents
    val fileMode = repository.isFileMode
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
        subtitle = repository.folderName?.let { "文件夹：$it" },
        titleActions = {
            MochiBarGroup(navId = "library.actions") {
                MochiBarGroupItem(
                    onClick = onBackup,
                    navId = "library.backup",
                    contentKey = "archive",
                ) {
                    MochiLucideIcon("archive", contentDescription = "备份全部文稿")
                }
                MochiBarGroupItem(
                    onClick = pickMarkdown,
                    navId = "library.import",
                    contentKey = "import",
                ) {
                    MochiLucideIcon("file-down", contentDescription = "导入 Markdown")
                }
                MochiBarGroupItem(
                    onClick = createDocument,
                    navId = "library.new",
                    contentKey = "plus",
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
                    message = when {
                        query.isNotBlank() -> "换个关键词试试。"
                        fileMode -> "新建一篇，会保存成 .md 文件放在这个文件夹里。"
                        else -> "新建一篇，开始写作。"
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
                        onOpen = { onOpen(doc.id) },
                        onTogglePin = { repository.togglePinned(doc.id) },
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
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val menuItems = remember(fileMode, document.pinned) {
        if (fileMode) {
            persistentListOf(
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
        } else {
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
    }
    val excerpt = remember(document.body) { markdownExcerpt(document.body) }
    val statusSlot: (@Composable () -> Unit)? = if (!fileMode && document.pinned) {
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
        value = if (document.updatedAt > 0L) formatUpdatedTime(document.updatedAt, nowMillis()) else null,
        status = statusSlot,
        onClick = onOpen,
        trailing = {
            MochiIconDropdown(
                expanded = menuOpen,
                onExpandedChange = { menuOpen = it },
                items = menuItems,
                onItemClick = { index ->
                    if (fileMode) {
                        if (index == 0) onDuplicate() else onDelete()
                    } else {
                        when (index) {
                            0 -> onTogglePin()
                            1 -> onDuplicate()
                            else -> onDelete()
                        }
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
private fun SettingsTab(
    repository: DocumentRepository,
    settingsState: SettingsState,
    onPickFolder: () -> Unit,
    onBackup: () -> Unit,
) {
    val settings = settingsState.value
    val update: ((WriterSettings) -> WriterSettings) -> Unit = { transform -> settingsState.update(transform) }
    var glassDialog by remember { mutableStateOf(false) }

    val colorModeOptions = remember(supportsWallpaperColors) {
        if (supportsWallpaperColors) persistentListOf("跟随系统", "浅色", "深色", "系统取色") else persistentListOf("跟随系统", "浅色", "深色")
    }
    val fontSizeOptions = remember { EditorFontSize.entries.map { it.label }.toImmutableList() }
    val fontOptions = remember { FontChoice.entries.map { it.label }.toImmutableList() }
    val toolbarAll = remember { ToolbarAction.entries.toList() }
    val toolbarPresetOptions = remember { persistentListOf("常用功能", "全部功能", "自定义") }
    val paletteOptions = remember { PaletteChoice.entries.map { it.label }.toImmutableList() }
    val topBarOptions = remember { TopBarEdge.entries.map { it.label }.toImmutableList() }
    val glassOptions = remember { persistentListOf("折射", "毛玻璃") }
    val styleOptions = remember { persistentListOf("Mochi", "iOS") }

    MochiCompactTitleScaffold(title = "设置") {
        MochiListSection(
            header = "文稿",
            footer = if (repository.isFileMode) "文稿以 .md 文件保存在这个文件夹里。" else "网页版的文稿保存在浏览器本地存储里。",
        ) {
            if (repository.isFileMode) {
                MochiListRow(
                    title = "文稿文件夹",
                    value = repository.folderName,
                    chevron = true,
                    onClick = onPickFolder,
                )
            }
            MochiListRow(
                title = "备份全部文稿",
                subtitle = if (repository.isFileMode) "打包成 zip 存到当前文件夹" else "下载包含全部文稿的 zip",
                onClick = onBackup,
            )
        }

        MochiListSection(header = "主题") {
            MochiListPickerRow(
                title = "主题风格",
                options = styleOptions,
                selectedIndex = settings.themeStyle.ordinal,
                onSelect = { index -> update { it.copy(themeStyle = ThemeStyle.entries[index]) } },
            )
            if (settings.themeStyle == ThemeStyle.Mochi) {
                MochiListRow(
                    title = "Nothing 配色",
                    subtitle = "使用 Nothing 风格的黑白红配色",
                    trailing = {
                        MochiSwitch(
                            checked = settings.nothingPalette,
                            onCheckedChange = { checked -> update { it.copy(nothingPalette = checked) } },
                        )
                    },
                )
            }
        }

        val colorModeIndex = if (settings.monet && supportsWallpaperColors) 3 else settings.appearance.ordinal
        MochiListSection(header = "配色") {
            MochiListPickerRow(
                title = "颜色模式",
                options = colorModeOptions,
                selectedIndex = colorModeIndex,
                onSelect = { index ->
                    if (index == 3) {
                        update { it.copy(monet = true) }
                    } else {
                        update { it.copy(monet = false, appearance = Appearance.entries[index]) }
                    }
                },
            )
            if (settings.themeStyle == ThemeStyle.Mochi && !settings.nothingPalette) {
                MochiListPickerRow(
                    title = "取色算法",
                    options = paletteOptions,
                    selectedIndex = settings.palette.ordinal,
                    onSelect = { index -> update { it.copy(palette = PaletteChoice.entries[index]) } },
                )
                MochiListSliderRow(
                    value = settings.contrastLevel,
                    onValueChange = { value -> update { it.copy(contrastLevel = value) } },
                    title = "对比度",
                    valueText = "${(settings.contrastLevel * 100).roundToInt()}",
                    valueRange = -1f..1f,
                    supportingText = "0 为标准对比度，负值更柔和，正值更清晰。",
                )
            }
            MochiListRow(
                title = "纯黑背景",
                subtitle = "深色模式下将页面背景设为纯黑",
                trailing = {
                    MochiSwitch(
                        checked = settings.pureBlackDark,
                        onCheckedChange = { checked -> update { it.copy(pureBlackDark = checked) } },
                    )
                },
            )
        }

        if (settings.themeStyle == ThemeStyle.Mochi && !settings.nothingPalette) {
            MochiListSection(
                header = "主题色",
                footer = if (supportsWallpaperColors) {
                    "选择色块后，「系统取色」换成同样明暗的静态配色。"
                } else {
                    "选择主题的种子色，配色由取色算法生成。"
                },
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    MochiSeedPalette(
                        selected = if (settings.monet && supportsWallpaperColors) null else settings.keyColor,
                        onSelect = { color ->
                            update { it.copy(keyColorArgb = color.toArgb(), monet = false) }
                        },
                        style = settings.palette.toPaletteStyle(),
                    )
                }
            }
        }

        MochiListSection(header = "材质") {
            MochiListRow(
                title = "液态玻璃",
                subtitle = "栏、菜单和面板使用实时折射与模糊",
                trailing = {
                    MochiSwitch(
                        checked = settings.glass,
                        onCheckedChange = { checked ->
                            if (checked) glassDialog = true else update { it.copy(glass = false) }
                        },
                    )
                },
            )
            if (settings.glass) {
                MochiListPickerRow(
                    title = "玻璃光学",
                    options = glassOptions,
                    selectedIndex = if (settings.frostedGlass) 1 else 0,
                    onSelect = { index -> update { it.copy(frostedGlass = index == 1) } },
                )
            }
            MochiListSliderRow(
                value = settings.glassBlur,
                onValueChange = { value -> update { it.copy(glassBlur = value) } },
                title = "模糊度",
                valueText = "${(settings.glassBlur * 100).roundToInt()}%",
                valueRange = 0f..2f,
                supportingText = "同时作用于顶栏模糊与液态玻璃，0 为关闭模糊。",
            )
            MochiListPickerRow(
                title = "顶栏样式",
                options = topBarOptions,
                selectedIndex = settings.topBarEdge.ordinal,
                onSelect = { index -> update { it.copy(topBarEdge = TopBarEdge.entries[index]) } },
            )
        }

        MochiListSection(header = "写作") {
            MochiListPickerRow(
                title = "正文字号",
                options = fontSizeOptions,
                selectedIndex = settings.fontSize.ordinal,
                onSelect = { index -> update { it.copy(fontSize = EditorFontSize.entries[index]) } },
            )
            MochiListPickerRow(
                title = "界面字体",
                options = fontOptions,
                selectedIndex = settings.uiFontChoice.ordinal,
                onSelect = { index -> update { it.copy(uiFontChoice = FontChoice.entries[index]) } },
            )
            MochiListPickerRow(
                title = "编辑器与预览字体",
                options = fontOptions,
                selectedIndex = settings.editorFontChoice.ordinal,
                onSelect = { index -> update { it.copy(editorFontChoice = FontChoice.entries[index]) } },
            )
        }

        val selectedActions = settings.toolbarActions.toSet()
        val presetIndex = when {
            settings.toolbarActions == DefaultToolbarActions -> 0
            selectedActions.size == toolbarAll.size -> 1
            else -> 2
        }
        MochiListSection(
            header = "编辑器快捷栏",
            footer = "选择编辑页底部快捷栏显示的操作，默认是常用功能。",
        ) {
            MochiListPickerRow(
                title = "快捷栏预设",
                options = toolbarPresetOptions,
                selectedIndex = presetIndex,
                onSelect = { index ->
                    when (index) {
                        0 -> update { it.copy(toolbarActions = DefaultToolbarActions) }
                        1 -> update { it.copy(toolbarActions = toolbarAll) }
                        else -> Unit
                    }
                },
            )
            toolbarAll.forEach { action ->
                MochiListRow(
                    title = action.label,
                    leading = { MochiLucideIcon(action.icon, size = 20.dp) },
                    trailing = {
                        MochiSwitch(
                            checked = action in selectedActions,
                            onCheckedChange = { checked ->
                                update { current ->
                                    val next = if (checked) {
                                        (current.toolbarActions + action).distinct().sortedBy { it.ordinal }
                                    } else {
                                        current.toolbarActions.filterNot { it == action }
                                    }
                                    current.copy(toolbarActions = next)
                                }
                            },
                        )
                    },
                )
            }
            MochiListRow(
                title = "恢复默认快捷栏",
                chevron = true,
                onClick = { update { it.copy(toolbarActions = DefaultToolbarActions) } },
            )
        }

        MochiListSection(header = "关于", footer = "界面组件来自 Mochi Compose，遵循 Apache 2.0 许可。") {
            MochiListRow(title = "版本", value = LanMoVersion)
            MochiListRow(title = "文稿数量", value = "${repository.documents.size} 篇")
            MochiListRow(
                title = "重新打开引导",
                chevron = true,
                onClick = { update { it.copy(onboarded = false) } },
            )
        }

        if (!supportsFolderMode) {
            MochiListSectionFooter("网页版的主题设置仅在本次打开期间生效，刷新后恢复默认的蓝白配色。")
        }
    }

    MochiDialog(
        visible = glassDialog,
        onDismissRequest = { glassDialog = false },
        title = "启用液态玻璃？",
        message = "开启后每一帧会执行实时折射与模糊渲染，耗电量更高。",
        icon = { MochiLucideIcon("triangle-exclamation-point", tint = MochiTheme.colorScheme.error, size = 44.dp) },
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel),
            MochiDialogAction("启用", MochiDialogActionRole.Primary) {
                update { it.copy(glass = true) }
            },
        ),
    )
}

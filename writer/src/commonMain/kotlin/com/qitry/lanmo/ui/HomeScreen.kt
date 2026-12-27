// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qitry.lanmo.Appearance
import com.qitry.lanmo.DefaultToolbarActions
import com.qitry.lanmo.Document
import com.qitry.lanmo.DocumentRepository
import com.qitry.lanmo.EditorFontSize
import com.qitry.lanmo.EditorPadding
import com.qitry.lanmo.FontChoice
import com.qitry.lanmo.LanMoBackHandler
import com.qitry.lanmo.LanMoVersion
import com.qitry.lanmo.LineSpacing
import com.qitry.lanmo.PaletteChoice
import com.qitry.lanmo.SettingsState
import com.qitry.lanmo.ThemeStyle
import com.qitry.lanmo.ToolbarAction
import com.qitry.lanmo.TopBarEdge
import com.qitry.lanmo.WriterSettings
import com.qitry.lanmo.formatUpdatedTime
import com.qitry.lanmo.markdownExcerpt
import com.qitry.lanmo.nowMillis
import com.qitry.lanmo.rememberMarkdownFilePicker
import com.qitry.lanmo.supportsFolderMode
import com.qitry.lanmo.supportsWallpaperColors
import com.qitry.lanmo.withDefaultTheme
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiAlign
import ui.feice.mochi.basic.MochiDropdown
import ui.feice.mochi.basic.MochiDropdownDefaults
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
import ui.feice.mochi.list.MochiListIconTile
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListSectionFooter
import ui.feice.mochi.list.MochiListSliderRow
import ui.feice.mochi.list.MochiListStatusChip
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.rows
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.picker.MochiSeedPalette
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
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
    var settingsPage by rememberSaveable { mutableStateOf("main") }
    var previousPage by rememberSaveable { mutableStateOf("main") }
    val openPage: (String) -> Unit = { target ->
        previousPage = settingsPage
        settingsPage = target
    }
    val backPage: () -> Unit = { settingsPage = previousPage.ifEmpty { "main" } }
    // 系统返回键：在设置子页面里先回到上一级，而不是退出应用
    LanMoBackHandler(enabled = settingsPage != "main") { backPage() }
    Box(Modifier.fillMaxSize()) {
        // 上滑时底栏不再收缩，始终完整显示
        MochiTabScaffold(items = tabs, collapseOnScroll = false) { index ->
            if (index == 0) {
                LibraryTab(repository, settingsState, toast, onOpen, onBackup)
            } else {
                SettingsMainScreen(repository, settingsState, onOpen = openPage)
            }
        }
        // 子页面全屏覆盖，不显示底栏
        if (settingsPage != "main") {
            Box(Modifier.fillMaxSize().background(MochiDefaults.groupedBackground())) {
                when (settingsPage) {
                    "theme" -> ThemeSettingsScreen(settingsState, onBack = backPage)
                    "editor" -> EditorSettingsScreen(settingsState, onBack = backPage)
                    "general" -> GeneralSettingsScreen(
                        repository = repository,
                        settingsState = settingsState,
                        onPickFolder = onPickFolder,
                        onBackup = onBackup,
                        onOpenAbout = { openPage("about") },
                        onBack = backPage,
                    )
                    "about" -> AboutScreen(onBack = backPage)
                }
            }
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
                        showExcerpt = settings.showExcerpt,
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
    showExcerpt: Boolean,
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
        subtitle = if (showExcerpt) excerpt.ifEmpty { "还没有内容" } else null,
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

// ---------- 设置与子页面 ----------

@Composable
private fun SettingsMainScreen(
    repository: DocumentRepository,
    settingsState: SettingsState,
    onOpen: (String) -> Unit,
) {
    val settings = settingsState.value
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val update: ((WriterSettings) -> WriterSettings) -> Unit = { transform -> settingsState.update(transform) }
    val themeSummary = buildString {
        append(if (settings.themeStyle == ThemeStyle.Ios) "iOS" else if (settings.nothingPalette) "Nothing" else "Mochi")
        append(" · ")
        append(settings.appearance.label())
    }
    MochiCompactTitleScaffold(title = "设置") {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LanMoLogo(Modifier.size(64.dp))
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    text = "蓝墨",
                    style = ts.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = cs.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "本地 Markdown 写作 · v$LanMoVersion",
                    style = ts.footnote,
                    color = cs.onSurfaceVariant,
                )
            }
        }
        MochiListSection(header = "全局") {
            MochiListRow(
                title = "深色模式",
                subtitle = "切换应用明暗模式",
                leading = { MochiLucideIcon("moon", size = 22.dp, tint = cs.primary) },
                trailing = {
                    MochiSwitch(
                        checked = settings.effectiveDark(isSystemInDarkTheme()),
                        onCheckedChange = { dark ->
                            update {
                                it.copy(
                                    appearance = if (dark) Appearance.Dark else Appearance.Light,
                                    monet = false,
                                )
                            }
                        },
                    )
                },
            )
            MochiListRow(
                title = "液态玻璃",
                subtitle = "栏、菜单和面板使用实时玻璃",
                leading = { MochiLucideIcon("sparkles", size = 22.dp, tint = cs.primary) },
                trailing = {
                    MochiSwitch(
                        checked = settings.glass,
                        onCheckedChange = { checked -> update { it.copy(glass = checked) } },
                    )
                },
            )
            MochiListRow(
                title = "顶栏透明模糊",
                subtitle = settings.topBarEdge.label,
                leading = { MochiLucideIcon("layers", size = 22.dp, tint = cs.primary) },
                trailing = {
                    MochiSwitch(
                        checked = settings.topBarEdge == TopBarEdge.TransparentBlur,
                        onCheckedChange = { checked ->
                            update {
                                it.copy(
                                    topBarEdge = if (checked) TopBarEdge.TransparentBlur else TopBarEdge.Frosted,
                                )
                            }
                        },
                    )
                },
            )
            MochiListRow(
                title = "编辑器行线",
                subtitle = "正文显示作业本式横向行线",
                leading = { MochiLucideIcon("ruler", size = 22.dp, tint = cs.primary) },
                trailing = {
                    MochiSwitch(
                        checked = settings.showDivider,
                        onCheckedChange = { checked -> update { it.copy(showDivider = checked) } },
                    )
                },
            )
        }
        MochiListSection(header = "设置") {
            SettingsNavRow("主题设置", themeSummary, "palette") { onOpen("theme") }
            SettingsNavRow("编辑器设置", "字号、字体、行线与快捷栏", "sliders-horizontal") { onOpen("editor") }
            SettingsNavRow("通用设置", "文稿文件夹、备份、显示", "settings") { onOpen("general") }
            SettingsNavRow("关于蓝墨", "作者与联系方式", "info") { onOpen("about") }
        }
        if (!supportsFolderMode) {
            MochiListSectionFooter("网页版的主题设置仅在本次打开期间生效，刷新后恢复默认的蓝白配色。")
        }
    }
}

@Composable
private fun SettingsNavRow(
    title: String,
    subtitle: String,
    icon: String,
    onClick: () -> Unit,
) {
    val cs = MochiTheme.colorScheme
    MochiListRow(
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        chevron = true,
        leadingStyle = MochiListLeadingStyle.Tile,
        leadingSize = 40.dp,
        leading = {
            MochiListIconTile(
                containerColor = cs.primaryContainer,
                contentColor = cs.onPrimaryContainer,
                size = 40.dp,
            ) {
                MochiLucideIcon(icon, size = 23.dp)
            }
        },
    )
}

@Composable
private fun ThemeSettingsScreen(settingsState: SettingsState, onBack: () -> Unit) {
    val settings = settingsState.value
    val update: ((WriterSettings) -> WriterSettings) -> Unit = { transform -> settingsState.update(transform) }
    var glassDialog by remember { mutableStateOf(false) }
    val cs = MochiTheme.colorScheme
    val colorModeOptions = remember(supportsWallpaperColors) {
        if (supportsWallpaperColors) persistentListOf("跟随系统", "浅色", "深色", "系统取色") else persistentListOf("跟随系统", "浅色", "深色")
    }
    val paletteOptions = remember { persistentListOf("Tonal", "Expressive", "Vibrant", "Neutral") }
    val glassOptions = remember { persistentListOf("折射", "毛玻璃") }
    val topBarOptions = remember { TopBarEdge.entries.map { it.label }.toImmutableList() }
    val colorModeIndex = when {
        settings.monet && supportsWallpaperColors -> 3
        settings.appearance == Appearance.Light -> 1
        settings.appearance == Appearance.Dark -> 2
        else -> 0
    }
    val paletteIndex = when (settings.palette) {
        PaletteChoice.Expressive -> 1
        PaletteChoice.Vibrant -> 2
        PaletteChoice.Neutral -> 3
        else -> 0
    }
    MochiCompactTitleScaffold(
        title = "主题设置",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        MochiListSection(header = "主题") {
            MochiListPickerRow(
                title = "主题风格",
                options = persistentListOf("Mochi", "iOS"),
                selectedIndex = if (settings.themeStyle == ThemeStyle.Ios) 1 else 0,
                onSelect = { index -> update { it.copy(themeStyle = if (index == 1) ThemeStyle.Ios else ThemeStyle.Mochi) } },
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
        ThemePreview(settings)
        MochiListSection(header = "配色") {
            MochiListRow(
                title = "颜色模式",
                subtitle = settings.appearance.label(),
                trailing = {
                    ModeDropdown(
                        selectedIndex = colorModeIndex,
                        options = colorModeOptions,
                        onSelect = { index ->
                            update {
                                when (index) {
                                    1 -> it.copy(appearance = Appearance.Light, monet = false)
                                    2 -> it.copy(appearance = Appearance.Dark, monet = false)
                                    3 -> it.copy(monet = true)
                                    else -> it.copy(appearance = Appearance.System, monet = false)
                                }
                            }
                        },
                    )
                },
            )
            if (settings.themeStyle == ThemeStyle.Mochi && !settings.nothingPalette) {
                MochiListPickerRow(
                    title = "取色算法",
                    options = paletteOptions,
                    selectedIndex = paletteIndex,
                    onSelect = { index ->
                        val choice = when (index) {
                            1 -> PaletteChoice.Expressive
                            2 -> PaletteChoice.Vibrant
                            3 -> PaletteChoice.Neutral
                            else -> PaletteChoice.Tonal
                        }
                        update { it.copy(palette = choice) }
                    },
                )
            }
            MochiListSliderRow(
                value = settings.contrastLevel,
                onValueChange = { value -> update { it.copy(contrastLevel = value) } },
                title = "对比度",
                valueText = settings.contrastLevel.formatContrast(),
                valueRange = -1f..1f,
                supportingText = "0 为标准对比度，负值更柔和，正值更清晰。",
            )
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
                footer = "选择色块后，「系统取色」换成同样明暗的静态配色。",
            ) {
                MochiSeedPalette(
                    selected = settings.keyColor,
                    onSelect = { color ->
                        update {
                            it.copy(
                                keyColorArgb = color.toArgb(),
                                monet = if (it.monet) false else it.monet,
                            )
                        }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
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
                valueRange = 0f..1f,
                supportingText = "同时作用于顶栏、底栏、快捷栏与液态玻璃，0 为关闭模糊。",
            )
            MochiListPickerRow(
                title = "顶栏样式",
                options = topBarOptions,
                selectedIndex = settings.topBarEdge.ordinal,
                onSelect = { index -> update { it.copy(topBarEdge = TopBarEdge.entries[index]) } },
            )
        }
        MochiListSection {
            MochiListRow(
                title = "恢复默认主题",
                subtitle = "蓝白配色、透明模糊、关闭液态玻璃",
                chevron = true,
                onClick = { update { it.withDefaultTheme() } },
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
        icon = { MochiLucideIcon("triangle-exclamation-point", tint = cs.error, size = 44.dp) },
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel),
            MochiDialogAction("启用", MochiDialogActionRole.Primary) {
                update { it.copy(glass = true) }
            },
        ),
    )
}

@Composable
private fun ThemePreview(settings: WriterSettings) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    MochiListSection(header = "预览") {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(32.dp).clip(MochiRoundedRectangle(10.dp)).background(cs.primary))
                Column(Modifier.weight(1f)) {
                    Text("蓝墨", style = ts.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = cs.onSurface)
                    Text("写作与阅读的界面预览", style = ts.footnote, color = cs.onSurfaceVariant)
                }
                Box(Modifier.size(24.dp).clip(MochiRoundedRectangle(8.dp)).background(cs.secondaryContainer))
            }
            Text("正文预览", style = ts.body, color = cs.onSurface)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.height(28.dp).weight(1f).clip(MochiCapsule).background(cs.primaryContainer))
                Box(Modifier.height(28.dp).weight(1f).clip(MochiCapsule).background(cs.secondaryContainer))
                Box(Modifier.height(28.dp).weight(1f).clip(MochiCapsule).background(cs.tertiaryContainer))
            }
        }
    }
}

@Composable
private fun ModeDropdown(
    selectedIndex: Int,
    options: List<String>,
    onSelect: (Int) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val items = remember(options) { options.map { MochiItem(it) }.toImmutableList() }
    val cs = MochiTheme.colorScheme
    MochiDropdown(
        expanded = open,
        onExpandedChange = { open = it },
        items = items,
        onItemClick = onSelect,
        selectedIndex = selectedIndex,
        buttonMinHeight = 34.dp,
        buttonPadding = PaddingValues(start = 12.dp, end = 10.dp),
        colors = MochiDropdownDefaults.dropdownColors(
            buttonColor = cs.surfaceContainerHigh,
            buttonContentColor = cs.onSurface,
        ),
        behavior = MochiDropdownDefaults.behavior(
            align = MochiAlign.End,
            liquidCover = false,
        ),
    ) {
        Text(
            options.getOrElse(selectedIndex) { "" },
            style = MochiTheme.textStyles.body,
            maxLines = 1,
        )
        Spacer(Modifier.width(6.dp))
        MochiLucideIcon("chevrons-up-down", size = 14.dp, tint = cs.onSurfaceVariant)
    }
}

@Composable
private fun EditorSettingsScreen(settingsState: SettingsState, onBack: () -> Unit) {
    val settings = settingsState.value
    val update: ((WriterSettings) -> WriterSettings) -> Unit = { transform -> settingsState.update(transform) }
    val fontSizeOptions = remember { EditorFontSize.entries.map { it.label }.toImmutableList() }
    val fontOptions = remember { FontChoice.entries.map { it.label }.toImmutableList() }
    val lineSpacingOptions = remember { LineSpacing.entries.map { it.label }.toImmutableList() }
    val editorPaddingOptions = remember { EditorPadding.entries.map { it.label }.toImmutableList() }
    val toolbarAll = remember { ToolbarAction.entries.toList() }
    val toolbarPresetOptions = remember { persistentListOf("常用功能", "自定义") }
    val selectedActions = settings.toolbarActions.toSet()
    val presetIndex = if (settings.toolbarActions == DefaultToolbarActions) 0 else 1
    MochiCompactTitleScaffold(
        title = "编辑器设置",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        MochiListSection(header = "排版") {
            MochiListPickerRow(
                title = "正文字号",
                options = fontSizeOptions,
                selectedIndex = settings.fontSize.ordinal,
                onSelect = { index -> update { it.copy(fontSize = EditorFontSize.entries[index]) } },
            )
            MochiListPickerRow(
                title = "行距",
                options = lineSpacingOptions,
                selectedIndex = settings.lineSpacing.ordinal,
                onSelect = { index -> update { it.copy(lineSpacing = LineSpacing.entries[index]) } },
            )
            MochiListPickerRow(
                title = "编辑器内边距",
                options = editorPaddingOptions,
                selectedIndex = settings.editorPadding.ordinal,
                onSelect = { index -> update { it.copy(editorPadding = EditorPadding.entries[index]) } },
            )
            MochiListRow(
                title = "编辑器行线",
                subtitle = "正文显示类似数学作业本的横向行线",
                trailing = {
                    MochiSwitch(
                        checked = settings.showDivider,
                        onCheckedChange = { checked -> update { it.copy(showDivider = checked) } },
                    )
                },
            )
            MochiListRow(
                title = "显示行号",
                subtitle = "在编辑器正文左侧显示行号",
                trailing = {
                    MochiSwitch(
                        checked = settings.showLineNumbers,
                        onCheckedChange = { checked -> update { it.copy(showLineNumbers = checked) } },
                    )
                },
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
        MochiListSection(
            header = "编辑器快捷栏",
            footer = "选择编辑页底部快捷栏显示的操作；一次最多显示 12 个功能，移动端快捷栏更宽。",
        ) {
            MochiListPickerRow(
                title = "快捷栏预设",
                options = toolbarPresetOptions,
                selectedIndex = presetIndex,
                onSelect = { index ->
                    if (index == 0) update { it.copy(toolbarActions = DefaultToolbarActions) }
                },
            )
            toolbarAll.forEach { action ->
                MochiListRow(
                    title = action.label,
                    leading = { MochiLucideIcon(action.icon, size = 20.dp) },
                    trailing = {
                        val checked = action in selectedActions
                        MochiSwitch(
                            checked = checked,
                            enabled = checked || selectedActions.size < 12,
                            onCheckedChange = { value ->
                                update { current ->
                                    val next = if (value) {
                                        if (current.toolbarActions.size >= 12 && action !in current.toolbarActions) {
                                            current.toolbarActions
                                        } else {
                                            (current.toolbarActions + action).distinct().sortedBy { it.ordinal }
                                        }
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
    }
}

@Composable
private fun GeneralSettingsScreen(
    repository: DocumentRepository,
    settingsState: SettingsState,
    onPickFolder: () -> Unit,
    onBackup: () -> Unit,
    onOpenAbout: () -> Unit,
    onBack: () -> Unit,
) {
    val settings = settingsState.value
    val update: ((WriterSettings) -> WriterSettings) -> Unit = { transform -> settingsState.update(transform) }
    MochiCompactTitleScaffold(
        title = "通用设置",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        MochiListSection(
            header = "文稿",
            footer = if (repository.isFileMode) "文稿以 .md 文件保存在这个文件夹里。" else "网页端的文稿保存在浏览器本地存储里。",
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
                subtitle = if (repository.isFileMode) "打包成 zip 存到当前文件夹" else "打包成 zip 并下载",
                chevron = true,
                onClick = onBackup,
            )
            MochiListRow(title = "文稿数量", value = "${repository.documents.size} 篇")
        }
        MochiListSection(header = "显示") {
            MochiListRow(
                title = "首页显示摘要",
                subtitle = "在文稿列表里显示正文开头",
                trailing = {
                    MochiSwitch(
                        checked = settings.showExcerpt,
                        onCheckedChange = { checked -> update { it.copy(showExcerpt = checked) } },
                    )
                },
            )
            MochiListRow(
                title = "显示字数与阅读时间",
                subtitle = "在预览页标题下方显示统计",
                trailing = {
                    MochiSwitch(
                        checked = settings.showWordCount,
                        onCheckedChange = { checked -> update { it.copy(showWordCount = checked) } },
                    )
                },
            )
        }
        MochiListSection(header = "其他") {
            MochiListRow(
                title = "重新打开引导",
                chevron = true,
                onClick = { update { it.copy(onboarded = false) } },
            )
            MochiListRow(
                title = "关于蓝墨",
                value = "v$LanMoVersion",
                chevron = true,
                onClick = onOpenAbout,
            )
        }
        MochiListSectionFooter("界面组件来自 Mochi Compose，遵循 Apache 2.0 许可。")
    }
}

private fun Appearance.label(): String = when (this) {
    Appearance.Light -> "浅色"
    Appearance.Dark -> "深色"
    Appearance.System -> "跟随系统"
}

private fun Float.formatContrast(): String {
    val rounded = (this * 10).roundToInt()
    return if (rounded == 0) "0" else if (rounded > 0) "+${rounded / 10.0}" else "${rounded / 10.0}"
}

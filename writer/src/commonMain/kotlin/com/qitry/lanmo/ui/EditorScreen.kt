// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.qitry.lanmo.DocumentRepository
import com.qitry.lanmo.EditorHistory
import com.qitry.lanmo.ExportResult
import com.qitry.lanmo.LanMoBackHandler
import com.qitry.lanmo.MarkdownAction
import com.qitry.lanmo.MaxToolbarActions
import com.qitry.lanmo.RenameResult
import com.qitry.lanmo.SettingsState
import com.qitry.lanmo.ToolbarAction
import com.qitry.lanmo.WriterPlatform
import com.qitry.lanmo.applyMarkdownAction
import com.qitry.lanmo.continueList
import com.qitry.lanmo.exportFileName
import com.qitry.lanmo.findMatches
import com.qitry.lanmo.markdownDocumentText
import com.qitry.lanmo.nowMillis
import com.qitry.lanmo.replaceAllMatches
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupDropdownItem
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDialogDismissReason
import ui.feice.mochi.basic.MochiFloatingToolbar
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetContent
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiSheetPresentation
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.MochiToastState
import ui.feice.mochi.basic.MochiToolbarScaffold
import ui.feice.mochi.basic.MochiTooltip
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiSheetBackdrop
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurTransitions
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.content.MochiRoomVisibility
import ui.feice.mochi.effect.content.mochiShift
import ui.feice.mochi.effect.mask.mochiScrollEdgeBlur
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiScrollEdgeDefaults
import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.navigation.MochiTitleBarDefaults
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

@Composable
internal fun EditorScreen(
    documentId: String,
    repository: DocumentRepository,
    settingsState: SettingsState,
    platform: WriterPlatform,
    toast: MochiToastState,
    onBack: () -> Unit,
) {
    val initialDocument = remember(documentId) { repository.document(documentId) }
    if (initialDocument == null) {
        LaunchedEffect(documentId) { onBack() }
        return
    }

    // 编辑状态留在页面顶层：切到预览再回来、文件改名换 id 都不丢光标、选区和撤销历史。
    var currentId by remember(documentId) { mutableStateOf(initialDocument.id) }
    var titleValue by remember(documentId) { mutableStateOf(TextFieldValue(initialDocument.title)) }
    var bodyValue by remember(documentId) { mutableStateOf(TextFieldValue(initialDocument.body)) }
    var savedBody by remember(documentId) { mutableStateOf(initialDocument.body) }
    var saveFailed by remember(documentId) { mutableStateOf(false) }
    val history = remember(documentId) { EditorHistory() }
    var canUndo by remember(documentId) { mutableStateOf(false) }
    var canRedo by remember(documentId) { mutableStateOf(false) }
    var previewMode by rememberSaveable(documentId) { mutableStateOf(false) }
    var searchOpen by rememberSaveable(documentId) { mutableStateOf(false) }
    var searchQuery by rememberSaveable(documentId) { mutableStateOf("") }
    var replaceText by rememberSaveable(documentId) { mutableStateOf("") }
    var useRegex by rememberSaveable(documentId) { mutableStateOf(false) }
    var currentMatch by rememberSaveable(documentId) { mutableStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var savedTitle by remember(documentId) { mutableStateOf(initialDocument.title) }
    var deleted by remember(documentId) { mutableStateOf(false) }

    val settings = settingsState.value
    val fileMode = repository.isFileMode
    val colorScheme = MochiTheme.colorScheme
    var focusMode by rememberSaveable(documentId) { mutableStateOf(settings.startInFocus) }
    val sheet = rememberMochiSheetState()

    fun syncHistoryFlags() {
        canUndo = history.canUndo
        canRedo = history.canRedo
    }
    fun commitBody(next: TextFieldValue, coalesceMillis: Long) {
        if (bodyValue.text != next.text) {
            history.record(bodyValue, next, nowMillis(), coalesceMillis)
            syncHistoryFlags()
        }
        bodyValue = next
    }
    fun applyRestored(restored: TextFieldValue) {
        bodyValue = restored
        syncHistoryFlags()
    }
    fun undo() {
        applyRestored(history.undo(bodyValue) ?: return)
    }
    fun redo() {
        applyRestored(history.redo(bodyValue) ?: return)
    }
    fun format(action: MarkdownAction) {
        commitBody(applyMarkdownAction(bodyValue, action), coalesceMillis = 0)
    }
    fun runToolbarAction(action: ToolbarAction) {
        when (action) {
            ToolbarAction.SearchReplace -> {
                previewMode = false
                searchOpen = true
            }
            ToolbarAction.Undo -> undo()
            ToolbarAction.Redo -> redo()
            ToolbarAction.Heading -> format(MarkdownAction.Heading)
            ToolbarAction.Bold -> format(MarkdownAction.Bold)
            ToolbarAction.Italic -> format(MarkdownAction.Italic)
            ToolbarAction.Strikethrough -> format(MarkdownAction.Strikethrough)
            ToolbarAction.Quote -> format(MarkdownAction.Quote)
            ToolbarAction.BulletList -> format(MarkdownAction.BulletList)
            ToolbarAction.OrderedList -> format(MarkdownAction.OrderedList)
            ToolbarAction.TaskList -> format(MarkdownAction.TaskList)
            ToolbarAction.Code -> format(MarkdownAction.Code)
            ToolbarAction.CodeBlock -> format(MarkdownAction.CodeBlock)
            ToolbarAction.Link -> format(MarkdownAction.Link)
            ToolbarAction.Image -> format(MarkdownAction.Image)
            ToolbarAction.Table -> format(MarkdownAction.Table)
            ToolbarAction.Divider -> format(MarkdownAction.Divider)
        }
    }

    // 正文与浏览器存储只在停笔后更新，移动光标不触发整库更新。
    fun saveContent(): Boolean {
        if (deleted) return true
        if (!saveFailed && bodyValue.text == savedBody && (fileMode || titleValue.text == savedTitle)) return true
        val ok = repository.updateContent(currentId, titleValue.text, bodyValue.text) && repository.persistDocuments()
        saveFailed = !ok
        if (ok) {
            savedBody = bodyValue.text
            if (!fileMode) savedTitle = titleValue.text
        } else {
            toast.show("保存失败，请重试或导出文稿")
        }
        return ok
    }
    fun rename() {
        if (!fileMode || deleted || titleValue.text == savedTitle) return
        when (val result = repository.renameDocument(currentId, titleValue.text)) {
            is RenameResult.Ok -> {
                currentId = result.id
                savedTitle = result.title
            }
            is RenameResult.Conflict -> toast.show("已有同名文稿「${result.title}」")
            RenameResult.Failed -> toast.show("重命名失败")
        }
        if (savedTitle != titleValue.text) titleValue = TextFieldValue(savedTitle, TextRange(savedTitle.length))
    }
    LaunchedEffect(bodyValue.text, if (fileMode) null else titleValue.text) {
        delay(350)
        saveContent()
    }
    LaunchedEffect(titleValue.text) {
        if (!fileMode || titleValue.text == savedTitle) return@LaunchedEffect
        delay(650)
        if (saveContent()) rename()
    }
    DisposableEffect(documentId) {
        onDispose { if (saveContent()) rename() }
    }
    fun back() {
        when {
            focusMode -> focusMode = false
            previewMode -> previewMode = false
            saveContent() -> {
                rename()
                onBack()
            }
        }
    }

    val menuItems = remember {
        persistentListOf(
            MochiItem("写作设置", icon = { MochiLucideIcon("sliders-horizontal", tint = it, size = 18.dp) }),
            MochiItem("搜索替换", icon = { MochiLucideIcon("search", tint = it, size = 18.dp) }),
            MochiItem(
                label = "导出 Markdown",
                divider = true,
                icon = { tint -> MochiLucideIcon("download", tint = tint, size = 18.dp) },
            ),
            MochiItem(
                label = "复制全文",
                icon = { tint -> MochiLucideIcon("copy", tint = tint, size = 18.dp) },
            ),
            MochiItem(
                label = "删除文稿",
                destructive = true,
                divider = true,
                icon = { tint -> MochiLucideIcon("trash", tint = tint, size = 18.dp) },
            ),
        )
    }
    fun onMenuItemClick(index: Int) {
        when (index) {
            0 -> sheet.show()
            1 -> runToolbarAction(ToolbarAction.SearchReplace)
            2 -> {
                val result = platform.exportMarkdown(
                    fileName = exportFileName(titleValue.text),
                    content = markdownDocumentText(titleValue.text, bodyValue.text),
                )
                when (result) {
                    ExportResult.Saved -> toast.show("已导出 Markdown")
                    ExportResult.Cancelled -> Unit
                    ExportResult.Failed -> toast.show("导出失败")
                }
            }
            3 -> {
                val copied = platform.copyText(markdownDocumentText(titleValue.text, bodyValue.text))
                toast.show(if (copied) "已复制全文" else "复制失败")
            }
            else -> confirmDelete = true
        }
    }

    val resultRanges = remember(searchOpen, bodyValue.text, searchQuery, useRegex) {
        if (searchOpen) findMatches(bodyValue.text, searchQuery, useRegex) else emptyList()
    }
    val matches = resultRanges.orEmpty()
    val searchInvalid = resultRanges == null
    LaunchedEffect(searchOpen, searchQuery, useRegex, matches.size) {
        if (searchOpen && matches.isNotEmpty()) {
            val index = currentMatch.takeIf { it in matches.indices } ?: 0
            currentMatch = index
            if (bodyValue.selection != matches[index]) {
                bodyValue = bodyValue.copy(selection = matches[index])
            }
        }
    }
    fun moveMatch(delta: Int) {
        if (matches.isEmpty()) return
        currentMatch = (currentMatch + delta).modIndex(matches.size)
        bodyValue = bodyValue.copy(selection = matches[currentMatch])
        previewMode = false
    }
    fun replaceAll() {
        val result = replaceAllMatches(bodyValue.text, searchQuery, replaceText, useRegex)
        if (result == null) {
            toast.show("搜索表达式无效")
            return
        }
        if (result.replacements == 0) {
            toast.show("没有可替换的内容")
            return
        }
        commitBody(TextFieldValue(result.text, result.selection), coalesceMillis = 0)
        currentMatch = 0
        toast.show("已替换 ${result.replacements} 处")
    }

    val controlsActive = !confirmDelete && !searchOpen && !sheet.isVisible && !menuOpen
    val gesture = remember { mutableStateOf(0f) }
    LanMoBackHandler(
        enabled = controlsActive && (focusMode || previewMode || saveFailed),
        onProgress = { gesture.value = it },
        onBack = ::back,
    )
    val focusProgress = modeProgress(focusMode, gesture)
    val previewProgress = modeProgress(previewMode, gesture)
    val showEditor by remember { derivedStateOf { previewProgress.value < 1f } }
    val showPreview by remember { derivedStateOf { previewProgress.value > 0f } }
    val focusManager = LocalFocusManager.current
    val editList = rememberLazyListState()
    val previewList = rememberLazyListState()
    val inset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + MochiTitleBarDefaults.Height
    val actions = settings.toolbarActions
    val showTools = !previewMode && actions.isNotEmpty() && (!focusMode || settings.focusKeepToolbar)
    val returning by remember { derivedStateOf { gesture.value > 0f } }
    val activeList = if (previewMode) previewList else editList
    val edge = MochiScrollEdgeDefaults.progress(activeList)
    val title = titleValue.text.trim().ifEmpty { "无标题" }
    val bodyStyle = writingStyle(settings)
    BoxWithConstraints(
        Modifier.fillMaxSize().mochiSheetBackdrop(sheet)
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .onPreviewKeyEvent { event ->
                if (!controlsActive || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val shortcut = event.isCtrlPressed || event.isMetaPressed
                when {
                    event.key == Key.Escape && (focusMode || previewMode) -> back()
                    !shortcut || previewMode -> return@onPreviewKeyEvent false
                    event.key == Key.F && event.isShiftPressed -> focusMode = !focusMode
                    event.key == Key.F -> runToolbarAction(ToolbarAction.SearchReplace)
                    else -> return@onPreviewKeyEvent false
                }
                true
            },
    ) {
        val wide = maxWidth >= 840.dp
        val split = wide && settings.splitPreview && !focusMode && !previewMode && !showPreview
        val modeIcon = when {
            previewMode -> "pencil"
            split -> "panel-right-close"
            wide -> "columns-2"
            else -> "eye"
        }
        val modeLabel = when {
            previewMode -> "编辑"
            split -> "关闭分栏"
            wide -> "分栏预览"
            else -> "预览"
        }
        MochiToolbarScaffold(
            toolbar = {
                MochiTitleBar(
                    title = if (focusMode) "" else title,
                    titleProgress = {
                        if (activeList.firstVisibleItemIndex > 0) 1f else {
                            val height = activeList.layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: 0
                            if (height == 0) 0f else (activeList.firstVisibleItemScrollOffset * 2f / height - 1f).coerceIn(0f, 1f)
                        }
                    },
                    backgroundProgress = edge,
                    navigationIcon = {
                        if (saveFailed) {
                            MochiTooltip("重试保存") {
                                MochiBarIconButton(onClick = { if (saveContent()) rename() }) {
                                    MochiLucideIcon("triangle-exclamation-point", tint = colorScheme.error, contentDescription = "重试保存")
                                }
                            }
                        } else {
                            MochiBlurVisibility(!focusMode || returning) {
                                Box(Modifier.graphicsLayer { alpha = 1f - focusProgress.value }) {
                                    MochiBackButton(onClick = ::back)
                                }
                            }
                        }
                    },
                    actions = {
                        MochiBarGroup(navId = "editor.actions") {
                            MochiRoomVisibility(!previewMode) {
                                val focusLabel = if (focusMode) "退出沉浸写作" else "沉浸写作"
                                MochiTooltip(focusLabel) {
                                    MochiBarGroupItem(
                                        onClick = { focusMode = !focusMode },
                                        width = 44.dp,
                                        navId = "editor.focus",
                                        contentKey = if (focusMode) "minimize-2" else "maximize-2",
                                    ) {
                                        MochiBlurCrossfade(focusMode) { active ->
                                            MochiLucideIcon(if (active) "minimize-2" else "maximize-2", contentDescription = focusLabel)
                                        }
                                    }
                                }
                            }
                            MochiRoomVisibility(!focusMode) {
                                Row {
                                    MochiTooltip(modeLabel) {
                                        MochiBarGroupItem(
                                            onClick = {
                                                if (wide && !previewMode) {
                                                    settingsState.update { it.copy(splitPreview = !it.splitPreview) }
                                                } else {
                                                    focusManager.clearFocus()
                                                    previewMode = !previewMode
                                                }
                                            },
                                            width = 44.dp,
                                            navId = "editor.mode",
                                            contentKey = modeIcon,
                                        ) {
                                            MochiBlurCrossfade(modeIcon) { MochiLucideIcon(it, contentDescription = modeLabel) }
                                        }
                                    }
                                    MochiBarGroupDropdownItem(
                                        expanded = menuOpen,
                                        onExpandedChange = { menuOpen = it },
                                        items = menuItems,
                                        onItemClick = ::onMenuItemClick,
                                        width = 44.dp,
                                        navId = "editor.more",
                                        contentKey = "ellipsis",
                                    ) { MochiLucideIcon("ellipsis", contentDescription = "更多") }
                                }
                            }
                        }
                    },
                )
                MochiBlurVisibility(
                    visible = showTools || (returning && actions.isNotEmpty() && focusMode),
                    modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(if (split) 0.5f else 1f).mochiShift()
                        .graphicsLayer {
                            if (!settings.focusKeepToolbar) {
                                alpha = 1f - focusProgress.value
                                translationY = size.height * focusProgress.value
                            }
                        },
                ) {
                    MochiFloatingToolbar(windowInsets = WindowInsets(0, 0, 0, 0)) {
                        Row(Modifier.horizontalScroll(rememberScrollState())) {
                            actions.take(MaxToolbarActions).forEach { action ->
                                val enabled = when (action) {
                                    ToolbarAction.Undo -> canUndo
                                    ToolbarAction.Redo -> canRedo
                                    else -> true
                                }
                                MochiTooltip(action.label) {
                                    MochiBarGroupItem(onClick = { runToolbarAction(action) }, width = 44.dp, enabled = enabled) {
                                        MochiLucideIcon(action.icon, size = 20.dp, contentDescription = action.label)
                                    }
                                }
                            }
                        }
                    }
                }
            },
        ) {
            Box(Modifier.fillMaxSize().clipToBounds().mochiScrollEdgeBlur(inset, edge)) {
                if (showEditor) {
                    val toolbarSpace = if (showTools) MochiButtonDefaults.BarItemSize + 16.dp else 0.dp
                    EditorPane(
                        title = titleValue,
                        onTitleChange = { titleValue = it },
                        body = bodyValue,
                        onBodyChange = { next ->
                            val adjusted = if (settings.continueLists) continueList(bodyValue, next) else next
                            commitBody(adjusted, if (adjusted === next) 700 else 0)
                        },
                        settings = settings,
                        bodyStyle = bodyStyle,
                        focusMode = focusMode,
                        focusProgress = focusProgress,
                        list = editList,
                        topInset = inset,
                        modifier = Modifier.fillMaxWidth(if (split) 0.5f else 1f).padding(bottom = toolbarSpace)
                            .graphicsLayer {
                                val progress = previewProgress.value
                                alpha = 1f - 0.35f * progress
                                translationX = -size.width * 0.15f * progress
                            },
                    )
                }
                val preview: @Composable (Boolean) -> Unit = { sideBySide ->
                    PreviewPane(
                        title = title,
                        body = bodyValue.text,
                        bodyStyle = bodyStyle,
                        settings = settings,
                        split = sideBySide,
                        platform = platform,
                        toast = toast,
                        folder = repository.storeFolder,
                        list = previewList,
                        topInset = inset,
                    )
                }
                MochiBlurVisibility(
                    visible = split,
                    transition = MochiBlurTransitions.Depth,
                    modifier = Modifier.align(Alignment.TopEnd).fillMaxWidth(0.5f),
                ) { preview(true) }
                if (showPreview) {
                    Box(Modifier.fillMaxSize().graphicsLayer {
                        translationX = size.width * (1f - previewProgress.value)
                        clip = true
                    }.background(MochiDefaults.groupedBackground())) { preview(false) }
                }
            }
        }
        MochiSheet(state = sheet, presentation = MochiSheetPresentation.Adaptive) {
            MochiSheetHeader(title = "写作设置", actions = {
                MochiBarIconButton(onClick = { sheet.hide() }) {
                    MochiLucideIcon("check", contentDescription = "完成")
                }
            })
            MochiSheetContent {
                TypographySection(settingsState)
                FocusSection(settingsState)
                EditingSection(settingsState)
            }
        }
        MochiDialog(
            visible = searchOpen,
            onDismiss = { if (it != MochiDialogDismissReason.Action) searchOpen = false },
            dismissOnOutsideTap = true,
            title = "搜索替换",
            actions = persistentListOf(
                MochiDialogAction("上一个", enabled = matches.isNotEmpty()) { moveMatch(-1) },
                MochiDialogAction("下一个", enabled = matches.isNotEmpty()) { moveMatch(1) },
                MochiDialogAction("全部替换", MochiDialogActionRole.Primary, enabled = matches.isNotEmpty()) { replaceAll() },
                MochiDialogAction("完成", MochiDialogActionRole.Cancel) { searchOpen = false },
            ),
        ) {
            MochiTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    currentMatch = 0
                },
                placeholder = "搜索正文",
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { moveMatch(1) }),
                error = if (searchInvalid) "正则表达式无效" else null,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            MochiTextField(
                value = replaceText,
                onValueChange = { replaceText = it },
                placeholder = if (useRegex) "替换为（支持 $1 分组）" else "替换为",
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MochiSwitch(
                    checked = useRegex,
                    onCheckedChange = {
                        useRegex = it
                        currentMatch = 0
                    },
                )
                Text("正则表达式", style = MochiTheme.textStyles.body, color = colorScheme.onSurface)
                Spacer(Modifier.weight(1f))
                Text(
                    text = when {
                        searchQuery.isEmpty() -> "0 处"
                        searchInvalid -> "表达式无效"
                        matches.isEmpty() -> "0 处"
                        else -> "${currentMatch.modIndex(matches.size) + 1} / ${matches.size}"
                    },
                    style = MochiTheme.textStyles.footnote,
                    color = if (searchInvalid) colorScheme.error else colorScheme.onSurfaceVariant,
                )
            }
        }

        MochiDialog(
            visible = confirmDelete,
            onDismissRequest = { confirmDelete = false },
            title = "删除这篇文稿？",
            message = if (fileMode) {
                "「${titleValue.text.trim().ifEmpty { "无标题" }}」会从文件夹里删除，无法恢复。"
            } else {
                "「${titleValue.text.trim().ifEmpty { "无标题" }}」删除后无法恢复。"
            },
            actions = persistentListOf(
                MochiDialogAction("取消", MochiDialogActionRole.Cancel),
                MochiDialogAction("删除", MochiDialogActionRole.Destructive) {
                    if (repository.delete(currentId)) {
                        deleted = true
                        repository.persistAll()
                        toast.show("已删除文稿")
                        onBack()
                    } else {
                        toast.show("删除失败")
                    }
                },
            ),
        )
    }
}

private fun Int.modIndex(size: Int): Int = if (size <= 0) 0 else ((this % size) + size) % size

/** 拖动时直接跟手，提交或取消后从当前进度收尾。动画值只在绘制时读取。 */
@Composable
private fun modeProgress(active: Boolean, gesture: State<Float>): State<Float> {
    val progress = remember { Animatable(if (active) 1f else 0f) }
    val reduce = mochiReduceMotion()
    LaunchedEffect(active, reduce) {
        val target = if (active) 1f else 0f
        if (reduce) {
            progress.snapTo(target)
        } else if (!active) {
            progress.animateTo(0f, MochiMotionTokens.Page)
        } else {
            snapshotFlow { gesture.value }.collectLatest { drag ->
                if (drag > 0f) progress.snapTo(1f - drag.coerceAtMost(0.99f))
                else progress.animateTo(1f, MochiMotionTokens.Page)
            }
        }
    }
    return progress.asState()
}

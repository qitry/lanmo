// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qitry.lanmo.DocumentRepository
import com.qitry.lanmo.EditorHistory
import com.qitry.lanmo.ExportResult
import com.qitry.lanmo.FolderStore
import com.qitry.lanmo.LocalWriterFonts
import com.qitry.lanmo.MarkdownAction
import com.qitry.lanmo.RenameResult
import com.qitry.lanmo.SettingsState
import com.qitry.lanmo.ToolbarAction
import com.qitry.lanmo.WriterPlatform
import com.qitry.lanmo.WriterSettings
import com.qitry.lanmo.applyMarkdownAction
import com.qitry.lanmo.exportFileName
import com.qitry.lanmo.markdownDocumentText
import com.qitry.lanmo.nowMillis
import com.qitry.lanmo.wordCountLabel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupDropdownItem
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.MochiBarIconDropdown
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiTabBar
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.MochiToastState
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.content.mochiBlurReveal
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.MochiGlassSurface
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBarBackdrop
import ui.feice.mochi.effect.mask.mochiScrollEdgeBlur
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiScrollEdgeDefaults
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiRoundedRectangle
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
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var lastActionIndex by rememberSaveable { mutableStateOf(0) }
    var editTitleHeightPx by remember { mutableStateOf(0) }
    var previewTitleHeightPx by remember { mutableStateOf(0) }

    val settings = settingsState.value
    val fileMode = repository.isFileMode
    val colorScheme = MochiTheme.colorScheme
    val groupedBackground = MochiDefaults.groupedBackground()
    val paperColor = MochiDefaults.groupedContainer()

    fun syncHistoryFlags() {
        canUndo = history.canUndo
        canRedo = history.canRedo
    }
    fun commitTitle(next: TextFieldValue) {
        if (next == titleValue) return
        titleValue = next
        if (!fileMode) {
            val ok = repository.updateContent(currentId, next.text, bodyValue.text)
            saveFailed = !ok
            if (ok) savedBody = bodyValue.text
        }
    }
    fun commitBody(next: TextFieldValue, coalesceMillis: Long) {
        if (next == bodyValue) return
        history.record(bodyValue, next, nowMillis(), coalesceMillis)
        syncHistoryFlags()
        bodyValue = next
        if (!fileMode) {
            val ok = repository.updateContent(currentId, titleValue.text, next.text)
            saveFailed = !ok
            if (ok) savedBody = next.text
        }
    }
    fun applyRestored(restored: TextFieldValue) {
        syncHistoryFlags()
        bodyValue = restored
        if (!fileMode) {
            val ok = repository.updateContent(currentId, titleValue.text, restored.text)
            saveFailed = !ok
            if (ok) savedBody = restored.text
        }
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
    fun runToolbarAction(index: Int, action: ToolbarAction) {
        lastActionIndex = index
        when (action) {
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

    // 文件模式：正文停手 350ms 后写入文件。
    LaunchedEffect(bodyValue.text, currentId, fileMode) {
        if (!fileMode || bodyValue.text == savedBody) return@LaunchedEffect
        delay(350)
        val ok = repository.updateContent(currentId, titleValue.text, bodyValue.text)
        saveFailed = !ok
        if (ok) savedBody = bodyValue.text
    }

    // 文件模式：标题停手 650ms 后把文件改名；重名或失败时恢复原标题。
    LaunchedEffect(titleValue.text, currentId, fileMode) {
        if (!fileMode) return@LaunchedEffect
        val currentDoc = repository.document(currentId) ?: return@LaunchedEffect
        val wanted = titleValue.text.trim().ifEmpty { "未命名文稿" }
        if (wanted == currentDoc.title) return@LaunchedEffect
        delay(650)
        if (bodyValue.text != savedBody) {
            val saved = repository.updateContent(currentId, titleValue.text, bodyValue.text)
            if (saved) savedBody = bodyValue.text else saveFailed = true
        }
        when (val result = repository.renameDocument(currentId, titleValue.text)) {
            is RenameResult.Ok -> {
                currentId = result.id
                if (result.title != titleValue.text) {
                    titleValue = TextFieldValue(result.title, TextRange(result.title.length))
                }
            }
            is RenameResult.Conflict -> {
                toast.show("已有同名文稿「${result.title}」")
                val oldTitle = repository.document(currentId)?.title.orEmpty()
                titleValue = TextFieldValue(oldTitle, TextRange(oldTitle.length))
            }
            RenameResult.Failed -> {
                toast.show("重命名失败")
                val oldTitle = repository.document(currentId)?.title.orEmpty()
                titleValue = TextFieldValue(oldTitle, TextRange(oldTitle.length))
            }
        }
    }

    val latestId by rememberUpdatedState(currentId)
    val latestTitle by rememberUpdatedState(titleValue.text)
    val latestBody by rememberUpdatedState(bodyValue.text)
    val latestSaved by rememberUpdatedState(savedBody)
    DisposableEffect(documentId) {
        onDispose {
            if (fileMode && latestBody != latestSaved) {
                repository.updateContent(latestId, latestTitle, latestBody)
            }
            repository.persistAll()
        }
    }

    val menuItems = remember {
        persistentListOf(
            MochiItem(
                label = "导出 Markdown",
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
            0 -> {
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
            1 -> {
                val copied = platform.copyText(markdownDocumentText(titleValue.text, bodyValue.text))
                toast.show(if (copied) "已复制全文" else "复制失败")
            }
            else -> confirmDelete = true
        }
    }

    val fonts = LocalWriterFonts.current
    val baseBodyStyle = MochiTheme.textStyles.body
    val baseTitleStyle = MochiTheme.textStyles.largeTitle
    val bodyFontFamily = remember(fonts, settings.editorFontChoice) { fonts.familyFor(settings.editorFontChoice) }
    val bodyFontSize = settings.fontSize.sizeSp.sp
    val lineHeightMultiplier = settings.lineSpacing.multiplier
    val bodyStyle = remember(baseBodyStyle, bodyFontFamily, bodyFontSize, lineHeightMultiplier, colorScheme.onSurface) {
        baseBodyStyle.copy(
            fontFamily = bodyFontFamily,
            fontSize = bodyFontSize,
            lineHeight = (bodyFontSize.value * lineHeightMultiplier).sp,
            letterSpacing = 0.sp,
            color = colorScheme.onSurface,
        )
    }
    val titleStyle = remember(baseTitleStyle, colorScheme.onSurface, bodyFontFamily) {
        baseTitleStyle.copy(color = colorScheme.onSurface, fontFamily = bodyFontFamily)
    }

    val currentDocument = repository.document(currentId)
    val titlePending = fileMode && currentDocument != null &&
        titleValue.text.trim().ifEmpty { "未命名文稿" } != currentDocument.title
    val saving = bodyValue.text != savedBody || titlePending
    val statusLabel = when {
        saveFailed -> "保存失败"
        saving -> "保存中…"
        else -> "已保存"
    }

    val editListState = rememberLazyListState()
    val previewListState = rememberLazyListState()
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val barHeight = 50.dp
    val quickBarHeight = 68.dp

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val expanded = maxWidth >= 840.dp
        val contentBackground = if (expanded) groupedBackground else paperColor
        val backdrop = rememberMochiBarBackdrop(contentBackground)
        val activeList = if (!expanded && previewMode) previewListState else editListState
        val edgeProgress = MochiScrollEdgeDefaults.progress(activeList)

        Box(Modifier.fillMaxSize().background(contentBackground)) {
            Box(
                Modifier
                    .fillMaxSize()
                    .mochiBackdropSource(backdrop)
                    .mochiScrollEdgeBlur(topInset + barHeight, edgeProgress),
            ) {
                if (expanded) {
                    Row(
                        Modifier
                            .fillMaxSize()
                            .padding(top = topInset + barHeight + 6.dp, start = 16.dp, end = 16.dp, bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        PaperPane(Modifier.weight(1f).fillMaxHeight(), paperColor) {
                            EditorPane(
                                titleValue = titleValue,
                                onTitleChange = ::commitTitle,
                                bodyValue = bodyValue,
                                onBodyChange = { commitBody(it, coalesceMillis = 700) },
                                titleStyle = titleStyle,
                                bodyStyle = bodyStyle,
                                listState = editListState,
                                topPadding = 20.dp,
                                bottomPadding = 120.dp,
                                onTitleSize = { editTitleHeightPx = it },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        PaperPane(Modifier.weight(1f).fillMaxHeight(), paperColor) {
                            PreviewPane(
                                title = titleValue.text,
                                body = bodyValue.text,
                                settings = settings,
                                platform = platform,
                                toast = toast,
                                folder = repository.storeFolder,
                                listState = previewListState,
                                topPadding = 20.dp,
                                bottomPadding = 120.dp,
                                onTitleSize = { previewTitleHeightPx = it },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                } else if (previewMode) {
                    PreviewPane(
                        title = titleValue.text,
                        body = bodyValue.text,
                        settings = settings,
                        platform = platform,
                        toast = toast,
                        folder = repository.storeFolder,
                        listState = previewListState,
                        topPadding = topInset + barHeight + 12.dp,
                        bottomPadding = 36.dp,
                        onTitleSize = { previewTitleHeightPx = it },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    EditorPane(
                        titleValue = titleValue,
                        onTitleChange = ::commitTitle,
                        bodyValue = bodyValue,
                        onBodyChange = { commitBody(it, coalesceMillis = 700) },
                        titleStyle = titleStyle,
                        bodyStyle = bodyStyle,
                        listState = editListState,
                        topPadding = topInset + barHeight + 12.dp,
                        bottomPadding = quickBarHeight + 150.dp,
                        onTitleSize = { editTitleHeightPx = it },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            // 悬浮的顶栏按钮：不画实色底，背后内容由全局顶栏样式（默认纯透明渐进模糊）处理
            val titleHeightPx = if (!expanded && previewMode) previewTitleHeightPx else editTitleHeightPx
            val barTitleAlpha by remember(activeList, titleHeightPx) {
                derivedStateOf {
                    if (activeList.firstVisibleItemIndex > 0) return@derivedStateOf 1f
                    val threshold = titleHeightPx * 0.8f
                    if (threshold <= 0f) 0f else (activeList.firstVisibleItemScrollOffset / threshold).coerceIn(0f, 1f)
                }
            }
            val animatedTitleAlpha by animateFloatAsState(barTitleAlpha, label = "editorBarTitle")
            val barTitle = titleValue.text.trim().ifEmpty { "无标题" }
            CompositionLocalProvider(LocalMochiBackdrop provides backdrop) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(barHeight),
                ) {
                    Row(
                        Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MochiBackButton(history = { "文稿" }, onClick = onBack)
                    }
                    if (animatedTitleAlpha > 0.01f) {
                        BasicText(
                            text = barTitle,
                            style = MochiTheme.textStyles.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                color = MochiTheme.colorScheme.onSurface,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .fillMaxWidth()
                                .padding(horizontal = 84.dp)
                                .graphicsLayer { alpha = animatedTitleAlpha }
                                .mochiBlurReveal({ animatedTitleAlpha }, blur = 6.dp),
                        )
                    }
                    Row(
                        Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (expanded) {
                            MochiBarIconDropdown(
                                expanded = menuOpen,
                                onExpandedChange = { menuOpen = it },
                                items = menuItems,
                                onItemClick = ::onMenuItemClick,
                                navId = "editor.more",
                                contentKey = "more",
                            ) {
                                MochiLucideIcon("ellipsis", contentDescription = "更多")
                            }
                        } else {
                            MochiBarGroup(navId = "editor.actions") {
                                MochiBarGroupItem(
                                    onClick = { previewMode = !previewMode },
                                    navId = "editor.mode",
                                    contentKey = if (previewMode) "pencil" else "eye",
                                ) {
                                    MochiLucideIcon(
                                        name = if (previewMode) "pencil" else "eye",
                                        contentDescription = if (previewMode) "编辑" else "预览",
                                    )
                                }
                                MochiBarGroupDropdownItem(
                                    expanded = menuOpen,
                                    onExpandedChange = { menuOpen = it },
                                    items = menuItems,
                                    onItemClick = ::onMenuItemClick,
                                    navId = "editor.more",
                                    contentKey = "more",
                                ) {
                                    MochiLucideIcon("ellipsis", contentDescription = "更多")
                                }
                            }
                        }
                    }
                }

                // 底部快捷栏：与首页底栏同一个 MochiTabBar 组件，操作项由设置决定
                if (!expanded && !previewMode) {
                    Column(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        StatusPill(statusLabel)
                        if (settings.toolbarActions.isNotEmpty()) {
                            QuickBar(
                                actions = settings.toolbarActions,
                                selectedIndex = lastActionIndex,
                                onAction = { index -> runToolbarAction(index, settings.toolbarActions[index]) },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                } else if (expanded && settings.toolbarActions.isNotEmpty()) {
                    Column(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        QuickBar(
                            actions = settings.toolbarActions,
                            selectedIndex = lastActionIndex,
                            onAction = { index -> runToolbarAction(index, settings.toolbarActions[index]) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                }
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

@Composable
private fun QuickBar(
    actions: List<ToolbarAction>,
    selectedIndex: Int,
    onAction: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (actions.isEmpty()) return
    val cs = MochiTheme.colorScheme
    val glass = MochiTheme.materials.bar
    val selectedBg = cs.secondaryContainer
    val selectedFg = cs.onSecondaryContainer
    val borderColor = cs.outlineVariant.copy(alpha = 0.8f)
    val shape = MochiCapsule
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val cell = 44.dp
        val gap = 4.dp
        val horizontalPad = 12.dp
        val available = (maxWidth - horizontalPad * 2).coerceAtLeast(cell)
        val maxPerRow = (((available + gap) / (cell + gap)).toInt()).coerceAtLeast(1)
        val rowCount = (actions.size + maxPerRow - 1) / maxPerRow
        val perRow = (actions.size + rowCount - 1) / rowCount
        val container = Modifier
            .shadow(10.dp, shape, clip = false)
            .clip(shape)
            .border(1.dp, borderColor, shape)
            .then(if (glass == null) Modifier.background(cs.surfaceContainerHigh) else Modifier)
        val content: @Composable () -> Unit = {
            Column(
                Modifier.padding(horizontal = horizontalPad, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(gap),
            ) {
                var index = 0
                while (index < actions.size) {
                    val end = (index + perRow).coerceAtMost(actions.size)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        for (i in index until end) {
                            val action = actions[i]
                            val selected = i == selectedIndex.coerceIn(0, actions.lastIndex)
                            MochiIconButton(
                                onClick = { onAction(i) },
                                style = MochiButtonStyle.Text,
                                size = cell,
                                modifier = Modifier.then(
                                    if (selected) Modifier.background(selectedBg, CircleShape) else Modifier,
                                ),
                            ) {
                                MochiLucideIcon(
                                    name = action.icon,
                                    size = 20.dp,
                                    tint = if (selected) selectedFg else cs.onSurfaceVariant,
                                    contentDescription = action.label,
                                )
                            }
                        }
                    }
                    index = end
                }
            }
        }
        if (glass != null) {
            Box(container) {
                MochiGlassSurface(
                    material = glass,
                    cornerRadius = null,
                    contentAlignment = Alignment.Center,
                ) {
                    content()
                }
            }
        } else {
            Box(container) { content() }
        }
    }
}

@Composable
private fun StatusPill(statusLabel: String) {
    val colorScheme = MochiTheme.colorScheme
    Row(
        Modifier
            .padding(top = 4.dp)
            .clip(RoundedCornerShape(50))
            .background(colorScheme.surfaceContainerHigh)
            .border(1.dp, colorScheme.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        MochiLucideIcon("circle-check", size = 12.dp, tint = colorScheme.onSurfaceVariant)
        Text(
            text = statusLabel,
            style = MochiTheme.textStyles.footnote,
            color = colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PaperPane(modifier: Modifier, color: Color, content: @Composable () -> Unit) {
    Box(modifier.clip(MochiRoundedRectangle(28.dp)).background(color)) {
        content()
    }
}

@Composable
private fun EditorPane(
    titleValue: TextFieldValue,
    onTitleChange: (TextFieldValue) -> Unit,
    bodyValue: TextFieldValue,
    onBodyChange: (TextFieldValue) -> Unit,
    titleStyle: TextStyle,
    bodyStyle: TextStyle,
    listState: LazyListState,
    topPadding: Dp,
    bottomPadding: Dp,
    onTitleSize: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MochiTheme.colorScheme
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = topPadding, bottom = bottomPadding),
    ) {
        item(key = "title") {
            BasicTextField(
                value = titleValue,
                onValueChange = onTitleChange,
                textStyle = titleStyle,
                singleLine = true,
                cursorBrush = SolidColor(colorScheme.primary),
                modifier = Modifier.fillMaxWidth().onSizeChanged { onTitleSize(it.height) },
                decorationBox = { innerTextField ->
                    Box {
                        if (titleValue.text.isEmpty()) {
                            Text(
                                text = "无标题",
                                style = titleStyle,
                                color = colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                maxLines = 1,
                            )
                        }
                        innerTextField()
                    }
                },
            )
        }
        item(key = "body") {
            Spacer(Modifier.height(12.dp))
            BasicTextField(
                value = bodyValue,
                onValueChange = onBodyChange,
                textStyle = bodyStyle,
                cursorBrush = SolidColor(colorScheme.primary),
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 260.dp),
                decorationBox = { innerTextField ->
                    Box {
                        if (bodyValue.text.isEmpty()) {
                            Text(
                                text = "开始写作…",
                                style = bodyStyle,
                                color = colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                            )
                        }
                        innerTextField()
                    }
                },
            )
        }
    }
}

@Composable
private fun PreviewPane(
    title: String,
    body: String,
    settings: WriterSettings,
    platform: WriterPlatform,
    toast: MochiToastState,
    folder: FolderStore?,
    listState: LazyListState,
    topPadding: Dp,
    bottomPadding: Dp,
    onTitleSize: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MochiTheme.colorScheme
    val fonts = LocalWriterFonts.current
    val fontFamily = remember(fonts, settings.editorFontChoice) { fonts.familyFor(settings.editorFontChoice) }
    val bodyFontSize = settings.fontSize.sizeSp.sp
    val baseBodyStyle = MochiTheme.textStyles.body
    val previewLineHeight = bodyFontSize.value * settings.lineSpacing.multiplier
    val bodyStyle = remember(baseBodyStyle, fontFamily, bodyFontSize, previewLineHeight, colorScheme.onSurface) {
        baseBodyStyle.copy(
            fontFamily = fontFamily,
            fontSize = bodyFontSize,
            lineHeight = previewLineHeight.sp,
            letterSpacing = 0.sp,
            color = colorScheme.onSurface,
        )
    }
    SelectionContainer {
        LazyColumn(
            state = listState,
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = topPadding, bottom = bottomPadding),
        ) {
            item(key = "title") {
                Text(
                    text = title.trim().ifEmpty { "无标题" },
                    style = MochiTheme.textStyles.largeTitle,
                    color = colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 6.dp).onSizeChanged { onTitleSize(it.height) },
                )
            }
            if (settings.showWordCount) {
                item(key = "meta") {
                    Text(
                        text = wordCountLabel(body),
                        style = MochiTheme.textStyles.footnote,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 18.dp),
                    )
                }
            }
            item(key = "content") {
                if (body.isNotBlank()) {
                    RichMarkdown(
                        text = body,
                        bodyStyle = bodyStyle,
                        folder = folder,
                        platform = platform,
                        onCopyCode = { code ->
                            val copied = platform.copyText(code)
                            toast.show(if (copied) "已复制代码" else "复制失败")
                        },
                    )
                } else {
                    Text(
                        text = "回到编辑写下第一句。",
                        style = MochiTheme.textStyles.body,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }
            item(key = "bottom-space") {
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

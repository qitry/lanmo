// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qitry.lanmo.DocumentRepository
import com.qitry.lanmo.EditorFont
import com.qitry.lanmo.EditorHistory
import com.qitry.lanmo.ExportResult
import com.qitry.lanmo.MarkdownAction
import com.qitry.lanmo.RenameResult
import com.qitry.lanmo.SettingsState
import com.qitry.lanmo.WriterPlatform
import com.qitry.lanmo.WriterSettings
import com.qitry.lanmo.applyMarkdownAction
import com.qitry.lanmo.exportFileName
import com.qitry.lanmo.markdownDocumentText
import com.qitry.lanmo.nowMillis
import com.qitry.lanmo.wordCountLabel
import com.qitry.lanmo.writerMono
import com.qitry.lanmo.writerSans
import com.qitry.lanmo.writerSerif
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupDropdownItem
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.MochiBarIconDropdown
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiToastState
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.mask.mochiScrollFadeMask
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.markdown.MochiMarkdownDefaults
import ui.feice.mochi.markdown.MochiMarkdownDocument
import ui.feice.mochi.markdown.mochiMarkdown
import ui.feice.mochi.markdown.parseMochiMarkdown
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiTitleBar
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
    val document = repository.document(documentId)
    if (document == null) {
        LaunchedEffect(documentId) { onBack() }
        return
    }

    // 编辑状态留在页面顶层：切到预览再回来，光标、选区和撤销历史都不丢。
    var currentId by remember(documentId) { mutableStateOf(document.id) }
    var titleValue by remember(documentId) { mutableStateOf(TextFieldValue(document.title)) }
    var bodyValue by remember(documentId) { mutableStateOf(TextFieldValue(document.body)) }
    var savedBody by remember(documentId) { mutableStateOf(document.body) }
    var saveFailed by remember(documentId) { mutableStateOf(false) }
    val history = remember(documentId) { EditorHistory() }
    var canUndo by remember(documentId) { mutableStateOf(false) }
    var canRedo by remember(documentId) { mutableStateOf(false) }
    var previewMode by rememberSaveable(documentId) { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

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

    val baseBodyStyle = MochiTheme.textStyles.body
    val baseTitleStyle = MochiTheme.textStyles.largeTitle
    val bodyFontFamily = remember(settings.editorFont) {
        when (settings.editorFont) {
            EditorFont.Sans -> writerSans
            EditorFont.Serif -> writerSerif
            EditorFont.Mono -> writerMono
        }
    }
    val bodyFontSize = settings.fontSize.sizeSp.sp
    val bodyStyle = remember(baseBodyStyle, bodyFontFamily, bodyFontSize, colorScheme.onSurface) {
        baseBodyStyle.copy(
            fontFamily = bodyFontFamily,
            fontSize = bodyFontSize,
            lineHeight = (bodyFontSize.value * 1.7f).sp,
            letterSpacing = 0.sp,
            color = colorScheme.onSurface,
        )
    }
    val titleStyle = remember(baseTitleStyle, colorScheme.onSurface) {
        baseTitleStyle.copy(color = colorScheme.onSurface)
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

    BoxWithConstraints(Modifier.fillMaxSize().background(groupedBackground)) {
        val expanded = maxWidth >= 840.dp

        Column(Modifier.fillMaxSize()) {
            MochiTitleBar(
                title = titleValue.text.trim().ifEmpty { "无标题" },
                navigationIcon = { MochiBackButton(history = { "文稿" }) },
                actions = {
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
                },
                background = groupedBackground,
            )

            if (expanded) {
                Row(
                    Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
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
                            canUndo = canUndo,
                            canRedo = canRedo,
                            onUndo = ::undo,
                            onRedo = ::redo,
                            onFormat = ::format,
                            statusLabel = statusLabel,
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
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(paperColor)
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
                ) {
                    if (previewMode) {
                        PreviewPane(
                            title = titleValue.text,
                            body = bodyValue.text,
                            settings = settings,
                            platform = platform,
                            toast = toast,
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
                            canUndo = canUndo,
                            canRedo = canRedo,
                            onUndo = ::undo,
                            onRedo = ::redo,
                            onFormat = ::format,
                            statusLabel = statusLabel,
                            modifier = Modifier.fillMaxSize(),
                        )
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
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onFormat: (MarkdownAction) -> Unit,
    statusLabel: String,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MochiTheme.colorScheme
    Column(modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp)) {
            BasicTextField(
                value = titleValue,
                onValueChange = onTitleChange,
                textStyle = titleStyle,
                singleLine = true,
                cursorBrush = SolidColor(colorScheme.primary),
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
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
            Spacer(Modifier.height(12.dp))
            BasicTextField(
                value = bodyValue,
                onValueChange = onBodyChange,
                textStyle = bodyStyle,
                cursorBrush = SolidColor(colorScheme.primary),
                modifier = Modifier.fillMaxWidth().weight(1f).padding(bottom = 8.dp),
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
        EditorStatusRow(text = bodyValue.text, statusLabel = statusLabel)
        EditorToolbar(
            canUndo = canUndo,
            canRedo = canRedo,
            onUndo = onUndo,
            onRedo = onRedo,
            onFormat = onFormat,
        )
    }
}

@Composable
private fun EditorStatusRow(text: String, statusLabel: String) {
    val colorScheme = MochiTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = wordCountLabel(text),
            style = MochiTheme.textStyles.footnote,
            color = colorScheme.onSurfaceVariant,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            MochiLucideIcon("circle-check", size = 14.dp, tint = colorScheme.onSurfaceVariant)
            Text(
                text = statusLabel,
                style = MochiTheme.textStyles.footnote,
                color = colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EditorToolbar(
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onFormat: (MarkdownAction) -> Unit,
) {
    val colorScheme = MochiTheme.colorScheme
    val scrollState = rememberScrollState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colorScheme.surfaceContainerLow)
            .mochiScrollFadeMask(scrollState, vertical = false)
            .horizontalScroll(scrollState)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        ToolbarButton("undo-2", "撤销", enabled = canUndo, onClick = onUndo)
        ToolbarButton("redo-2", "重做", enabled = canRedo, onClick = onRedo)
        ToolbarDivider()
        ToolbarButton("heading-2", "标题", onClick = { onFormat(MarkdownAction.Heading) })
        ToolbarButton("bold", "粗体", onClick = { onFormat(MarkdownAction.Bold) })
        ToolbarButton("italic", "斜体", onClick = { onFormat(MarkdownAction.Italic) })
        ToolbarButton("quote", "引用", onClick = { onFormat(MarkdownAction.Quote) })
        ToolbarButton("list", "无序列表", onClick = { onFormat(MarkdownAction.BulletList) })
        ToolbarButton("list-ordered", "有序列表", onClick = { onFormat(MarkdownAction.OrderedList) })
        ToolbarButton("code", "行内代码", onClick = { onFormat(MarkdownAction.Code) })
        ToolbarButton("link", "链接", onClick = { onFormat(MarkdownAction.Link) })
    }
}

@Composable
private fun ToolbarButton(
    icon: String,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = MochiButtonDefaults.colors(MochiButtonStyle.Text)
        .copy(content = MochiTheme.colorScheme.onSurfaceVariant)
    MochiIconButton(
        onClick = onClick,
        enabled = enabled,
        style = MochiButtonStyle.Text,
        colors = colors,
        size = 44.dp,
    ) {
        MochiLucideIcon(icon, size = 20.dp, contentDescription = label)
    }
}

@Composable
private fun ToolbarDivider() {
    Spacer(Modifier.width(4.dp))
    Box(
        Modifier
            .width(1.dp)
            .height(20.dp)
            .background(MochiTheme.colorScheme.outlineVariant),
    )
    Spacer(Modifier.width(4.dp))
}

@Composable
private fun PreviewPane(
    title: String,
    body: String,
    settings: WriterSettings,
    platform: WriterPlatform,
    toast: MochiToastState,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MochiTheme.colorScheme
    val immediate = remember(body) {
        if (body.length <= 2000) parseMochiMarkdown(body) else null
    }
    val document by produceState<MochiMarkdownDocument?>(initialValue = immediate, body) {
        value = immediate ?: withContext(Dispatchers.Default) { parseMochiMarkdown(body) }
    }

    val baseStyle = MochiMarkdownDefaults.style(codeHighlight = true)
    val fontFamily = remember(settings.editorFont) {
        when (settings.editorFont) {
            EditorFont.Sans -> writerSans
            EditorFont.Serif -> writerSerif
            EditorFont.Mono -> writerMono
        }
    }
    val bodyFontSize = settings.fontSize.sizeSp.sp
    val previewStyle = remember(baseStyle, fontFamily, bodyFontSize) {
        baseStyle.copy(
            text = baseStyle.text.copy(
                fontFamily = fontFamily,
                fontSize = bodyFontSize,
                lineHeight = (bodyFontSize.value * 1.65f).sp,
            ),
        )
    }

    SelectionContainer {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
        ) {
            item(key = "title") {
                Text(
                    text = title.trim().ifEmpty { "无标题" },
                    style = MochiTheme.textStyles.largeTitle,
                    color = colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            item(key = "meta") {
                Text(
                    text = wordCountLabel(body),
                    style = MochiTheme.textStyles.footnote,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 18.dp),
                )
            }
            val parsed = document
            if (parsed != null && !parsed.isEmpty) {
                mochiMarkdown(
                    document = parsed,
                    style = previewStyle,
                    onCopyCode = { code ->
                        val copied = platform.copyText(code)
                        toast.show(if (copied) "已复制代码" else "复制失败")
                    },
                )
            } else if (body.isNotBlank()) {
                item(key = "parsing") {
                    Text(
                        text = "正在排版…",
                        style = MochiTheme.textStyles.footnote,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                item(key = "empty") {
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

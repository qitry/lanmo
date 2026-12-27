// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qitry.lanmo.FolderStore
import com.qitry.lanmo.LocalWriterFonts
import com.qitry.lanmo.WriterPlatform
import com.qitry.lanmo.WriterSettings
import com.qitry.lanmo.wordCountLabel
import kotlinx.coroutines.delay
import ui.feice.mochi.basic.MochiToastState
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

private fun Modifier.writingColumn(settings: WriterSettings): Modifier = this
    .widthIn(max = settings.writingWidth.maxDp?.dp ?: Dp.Infinity)
    .fillMaxSize()

private fun WriterSettings.pagePadding(topInset: Dp): PaddingValues {
    val horizontal = editorPadding.horizontalDp.dp
    return PaddingValues(start = horizontal, end = horizontal, top = topInset + 18.dp, bottom = MochiDefaults.StageSpacing)
}

@Composable
internal fun EditorPane(
    title: TextFieldValue,
    onTitleChange: (TextFieldValue) -> Unit,
    body: TextFieldValue,
    onBodyChange: (TextFieldValue) -> Unit,
    settings: WriterSettings,
    bodyStyle: TextStyle,
    focusMode: Boolean,
    focusProgress: State<Float>,
    list: LazyListState,
    topInset: Dp,
    modifier: Modifier = Modifier,
) {
    val colors = MochiTheme.colorScheme
    val titleStyle = MochiTheme.textStyles.largeTitle.copy(fontFamily = bodyStyle.fontFamily, color = colors.onSurface)
    val focus = LocalFocusManager.current
    Box(modifier, contentAlignment = Alignment.TopCenter) {
        LazyColumn(state = list, modifier = Modifier.writingColumn(settings), contentPadding = settings.pagePadding(topInset)) {
            item(key = "title") {
                BasicTextField(
                    value = title,
                    onValueChange = onTitleChange,
                    textStyle = titleStyle,
                    singleLine = true,
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp).graphicsLayer {
                        alpha = 1f - focusProgress.value * 0.28f
                    },
                    decorationBox = { inner ->
                        Box {
                            if (title.text.isEmpty()) Text("无标题", style = titleStyle, color = colors.onSurfaceVariant)
                            inner()
                        }
                    },
                )
            }
            item(key = "body") {
                BodyField(body, onBodyChange, settings, bodyStyle, focusMode, focusProgress, list)
            }
        }
    }
}

/** 逻辑行只在换行符处递增；排版产生的折行不占行号。 */
internal fun lineStarts(text: String): IntArray {
    var starts = IntArray(64)
    var count = 1
    var offset = text.indexOf('\n')
    while (offset >= 0) {
        if (count == starts.size) starts = starts.copyOf(count * 2)
        starts[count++] = offset + 1
        offset = text.indexOf('\n', offset + 1)
    }
    return starts.copyOf(count)
}

@Composable
private fun BodyField(
    value: TextFieldValue,
    onChange: (TextFieldValue) -> Unit,
    settings: WriterSettings,
    style: TextStyle,
    focusMode: Boolean,
    focusProgress: State<Float>,
    list: LazyListState,
) {
    val text = value.text
    val selection = value.selection
    val colors = MochiTheme.colorScheme
    val page = MochiDefaults.groupedBackground()
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val numbers = settings.showLineNumbers && !focusMode
    val lines = settings.showDivider && !focusMode
    val starts = remember(text, numbers) { if (numbers) lineStarts(text).asList() else null }
    val numberStyle = MochiTheme.textStyles.footnote.copy(
        fontFamily = LocalWriterFonts.current.mono,
        fontSize = (style.fontSize.value * 0.72f).sp,
        color = colors.onSurfaceVariant,
    )
    val gutter = if (starts == null) 0.dp else {
        val digits = starts.size.toString().length.coerceAtLeast(2)
        val width = remember(digits, numberStyle, measurer) { measurer.measure("0".repeat(digits), numberStyle).size.width }
        with(density) { width.toDp() } + 12.dp
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var focused by remember { mutableStateOf(false) }

    // 只在光标或文字变化时校正位置，不打断手动滚动。顶部要额外避开悬浮顶栏。
    LaunchedEffect(selection, text, focused, layout) {
        if (!focused && selection.collapsed) return@LaunchedEffect
        val result = layout?.takeIf { it.layoutInput.text.text == text } ?: return@LaunchedEffect
        val info = list.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.key == "body" } ?: return@LaunchedEffect
        val caret = result.getCursorRect(selection.end).translate(Offset(0f, item.offset.toFloat()))
        val bottom = info.viewportEndOffset - with(density) { 12.dp.toPx() }
        when {
            caret.top < 0f -> list.scrollBy(caret.top)
            caret.bottom > bottom -> list.scrollBy(caret.bottom - bottom)
        }
    }

    BasicTextField(
        value = value,
        onValueChange = onChange,
        textStyle = style,
        cursorBrush = SolidColor(colors.primary),
        onTextLayout = { layout = it },
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 260.dp)
            .onFocusChanged { focused = it.isFocused }
            .drawWithContent {
                val result = layout
                val dim = settings.focusParagraph && focusProgress.value > 0f
                if (result == null || result.layoutInput.text.text != text || result.lineCount == 0 ||
                    (!lines && starts == null && !dim && !settings.highlightCurrentLine)
                ) {
                    drawContent()
                    return@drawWithContent
                }
                val info = list.layoutInfo
                val item = info.visibleItemsInfo.firstOrNull { it.key == "body" }
                if (item == null) {
                    drawContent()
                    return@drawWithContent
                }
                val left = gutter.toPx()
                val active = result.getLineForOffset(selection.end)
                if (settings.highlightCurrentLine && focused) {
                    val top = result.getLineTop(active)
                    drawRect(colors.primary.copy(alpha = 0.08f), Offset(left, top), Size(size.width - left, result.getLineBottom(active) - top))
                }
                if (lines || starts != null) {
                    val first = result.getLineForVerticalPosition((info.viewportStartOffset - item.offset).toFloat())
                    val last = result.getLineForVerticalPosition((info.viewportEndOffset - item.offset).toFloat())
                    // 只查一次首个可见逻辑行，之后顺序匹配，遇到折行不递增。
                    val index = starts?.binarySearch(result.getLineStart(first)) ?: 0
                    var logical = if (index < 0) -index - 1 else index
                    for (line in first..last) {
                        val y = result.getLineBottom(line)
                        if (lines) drawLine(colors.outlineVariant.copy(alpha = 0.45f), Offset(left, y), Offset(size.width, y), 1f)
                        if (starts != null && starts.getOrNull(logical) == result.getLineStart(line)) {
                            logical++
                            val label = measurer.measure(logical.toString(), numberStyle)
                            val x = left - 12.dp.toPx() - label.size.width
                            drawText(label, topLeft = Offset(x, result.getLineBaseline(line) - label.firstBaseline))
                        }
                    }
                }
                drawContent()
                // 在文字上覆盖同色遮罩，移动选区时不用重建带样式的整篇文本。
                if (dim && text.isNotEmpty()) {
                    val start = text.lastIndexOf('\n', selection.min - 1) + 1
                    val end = text.indexOf('\n', (selection.max - 1).coerceAtLeast(selection.min)).let { if (it < 0) text.length else it }
                    val top = result.getLineTop(result.getLineForOffset(start))
                    val bottom = result.getLineBottom(result.getLineForOffset(end))
                    val veil = page.copy(alpha = 0.55f * focusProgress.value)
                    if (top > 0f) drawRect(veil, size = Size(size.width, top))
                    if (bottom < size.height) drawRect(veil, Offset(0f, bottom), Size(size.width, size.height - bottom))
                }
            }.padding(start = gutter),
        decorationBox = { inner ->
            Box {
                if (text.isEmpty()) Text("开始写作…", style = style, color = colors.onSurfaceVariant)
                inner()
            }
        },
    )
}

@Composable
internal fun PreviewPane(
    title: String,
    body: String,
    bodyStyle: TextStyle,
    settings: WriterSettings,
    split: Boolean,
    platform: WriterPlatform,
    toast: MochiToastState,
    folder: FolderStore?,
    list: LazyListState,
    topInset: Dp,
    modifier: Modifier = Modifier,
) {
    var snapshot by remember { mutableStateOf(body) }
    if (split) {
        LaunchedEffect(body) {
            delay(200)
            snapshot = body
        }
    }
    val text = if (split) snapshot else body
    val count = remember(text, settings.showWordCount) { if (settings.showWordCount) wordCountLabel(text) else null }
    val surface = if (split) Modifier.padding(top = topInset).background(MochiDefaults.groupedContainer()) else Modifier
    Box(modifier.then(surface), contentAlignment = Alignment.TopCenter) {
        RichMarkdown(
            text = text,
            title = title,
            bodyStyle = bodyStyle,
            modifier = Modifier.writingColumn(settings),
            list = list,
            padding = settings.pagePadding(if (split) 0.dp else topInset),
            header = {
                Text(title, style = MochiTheme.textStyles.largeTitle.copy(fontFamily = bodyStyle.fontFamily), color = MochiTheme.colorScheme.onSurface)
                if (count != null) {
                    Text(count, style = MochiTheme.textStyles.footnote, color = MochiTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                }
            },
            folder = folder,
            platform = platform,
            onCopyCode = { toast.show(if (platform.copyText(it)) "已复制代码" else "复制失败") },
        )
    }
}

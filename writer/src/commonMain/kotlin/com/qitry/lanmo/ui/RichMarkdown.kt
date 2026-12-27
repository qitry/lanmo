// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.qitry.lanmo.FolderStore
import com.qitry.lanmo.LanMoBlue
import com.qitry.lanmo.LocalWriterFonts
import com.qitry.lanmo.WriterPlatform
import com.qitry.lanmo.WriterFonts
import com.qitry.lanmo.decodeBase64
import com.qitry.lanmo.decodeImageBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.ast.findChildOfType
import org.intellij.markdown.ast.getTextInNode
import org.intellij.markdown.flavours.gfm.GFMElementTypes
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.flavours.gfm.GFMTokenTypes
import org.intellij.markdown.html.HtmlGenerator
import org.intellij.markdown.parser.CancellationToken
import org.intellij.markdown.parser.LinkMap
import org.intellij.markdown.parser.MarkdownParser
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiCheckbox
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.ColorSchemeMode
import ui.feice.mochi.theme.LocalMochiControlPalette
import ui.feice.mochi.theme.MochiColorScheme
import ui.feice.mochi.theme.MochiHostTheme
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.ThemeController

/** 预览区里的数学公式。 */
private data class MathItem(val tex: String, val display: Boolean)

private class ExtractedMarkdown(val source: String, val math: List<MathItem>)

private const val MathOpen = '\uE000'
private const val MathClose = '\uE001'
private val MathTokenPattern = Regex("\uE000(\\d+)\uE001")

private fun mathToken(index: Int): String = "$MathOpen$index$MathClose"

/** 把 `$...$`、`$$...$$`、`\(...\)`、`\[...\]` 抽成占位符，避免下划线被当作强调、星号被当作列表。 */
private fun extractMath(source: String): ExtractedMarkdown {
    val normalized = source.replace("\r\n", "\n").replace('\r', '\n')
    val lines = normalized.split('\n')
    val out = ArrayList<String>()
    val items = ArrayList<MathItem>()
    var fence: String? = null
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trimStart()
        if (fence == null) {
            val fenceMatch = Regex("^(`{3,}|~{3,})").find(trimmed)
            if (fenceMatch != null) {
                fence = fenceMatch.value
                out += line
                i++
                continue
            }
        } else {
            out += line
            val marker = fence!![0]
            if (trimmed.startsWith(marker.toString().repeat(fence!!.length)) && trimmed.trimEnd().all { it == marker }) fence = null
            i++
            continue
        }
        val t = line.trim()
        if (t.startsWith("$$") && (t.length == 2 || t.endsWith("$$"))) {
            if (t.length > 4 && t.endsWith("$$")) {
                val inner = t.substring(2, t.length - 2).trim()
                if (inner.isNotEmpty()) {
                    out += mathToken(items.size)
                    items += MathItem(inner, display = true)
                    i++
                    continue
                }
            } else if (t == "$$") {
                val body = StringBuilder()
                var j = i + 1
                var closed = false
                while (j < lines.size) {
                    val current = lines[j]
                    val close = current.indexOf("$$")
                    if (close >= 0) {
                        body.append('\n').append(current.substring(0, close))
                        closed = true
                        j++
                        break
                    }
                    if (body.isNotEmpty()) body.append('\n')
                    body.append(current)
                    j++
                }
                if (closed) {
                    val inner = body.toString().trim()
                    if (inner.isNotEmpty()) {
                        out += mathToken(items.size)
                        items += MathItem(inner, display = true)
                        i = j
                        continue
                    }
                }
            }
        }
        if (t.startsWith("\\[") && t.endsWith("\\]") && t.length > 4) {
            val inner = t.substring(2, t.length - 2).trim()
            if (inner.isNotEmpty()) {
                out += mathToken(items.size)
                items += MathItem(inner, display = true)
                i++
                continue
            }
        }
        if (t == "\\[") {
            val body = StringBuilder()
            var j = i + 1
            var closed = false
            while (j < lines.size) {
                val current = lines[j]
                val close = current.indexOf("\\]")
                if (close >= 0) {
                    body.append('\n').append(current.substring(0, close))
                    closed = true
                    j++
                    break
                }
                if (body.isNotEmpty()) body.append('\n')
                body.append(current)
                j++
            }
            if (closed) {
                val inner = body.toString().trim()
                if (inner.isNotEmpty()) {
                    out += mathToken(items.size)
                    items += MathItem(inner, display = true)
                    i = j
                    continue
                }
            }
        }
        out += processInlineMath(line, items)
        i++
    }
    return ExtractedMarkdown(out.joinToString("\n"), items)
}

private fun processInlineMath(line: String, items: MutableList<MathItem>): String {
    val out = StringBuilder()
    var i = 0
    while (i < line.length) {
        val c = line[i]
        if (c == '\\' && i + 1 < line.length) {
            val next = line[i + 1]
            if (next == '(' || next == '[') {
                val close = if (next == '(') "\\)" else "\\]"
                val end = line.indexOf(close, i + 2)
                if (end > i + 2) {
                    val inner = line.substring(i + 2, end).trim()
                    if (inner.isNotEmpty()) {
                        out.append(mathToken(items.size))
                        items += MathItem(inner, display = next == '[')
                        i = end + 2
                        continue
                    }
                }
            }
            out.append(c).append(next)
            i += 2
            continue
        }
        if (c == '`') {
            var run = 0
            while (i + run < line.length && line[i + run] == '`') run++
            val delimiter = "`".repeat(run)
            val end = line.indexOf(delimiter, i + run)
            if (end >= 0) {
                out.append(line, i, end + run)
                i = end + run
            } else {
                out.append(line, i, i + run)
                i += run
            }
            continue
        }
        if (c == '$') {
            if (i + 1 < line.length && line[i + 1] == '$') {
                val end = line.indexOf("$$", i + 2)
                if (end > i + 2) {
                    val inner = line.substring(i + 2, end).trim()
                    if (inner.isNotEmpty()) {
                        out.append(mathToken(items.size))
                        items += MathItem(inner, display = true)
                        i = end + 2
                        continue
                    }
                }
                out.append("$$")
                i += 2
                continue
            }
            // 行内公式：$ 后紧跟非空白，结束 $ 前非空白且后面不是数字
            if (i + 1 < line.length && !line[i + 1].isWhitespace()) {
                var j = i + 1
                var found = -1
                while (j < line.length) {
                    if (line[j] == '\\') {
                        j += 2
                        continue
                    }
                    if (line[j] == '$' && !line[j - 1].isWhitespace() && (j + 1 >= line.length || !line[j + 1].isDigit())) {
                        found = j
                        break
                    }
                    j++
                }
                if (found > i + 1) {
                    val inner = line.substring(i + 1, found).trim()
                    if (inner.isNotEmpty()) {
                        out.append(mathToken(items.size))
                        items += MathItem(inner, display = false)
                        i = found + 1
                        continue
                    }
                }
            }
            out.append(c)
            i++
            continue
        }
        out.append(c)
        i++
    }
    return out.toString()
}

private val GfmFlavour = GFMFlavourDescriptor(
    useSafeLinks = true,
    absolutizeAnchorLinks = false,
    makeHttpsAutoLinks = true,
    useTagFilter = false,
)

private sealed interface InlineSegment {
    data class Text(val text: AnnotatedString) : InlineSegment
    data class Code(val text: String) : InlineSegment
    data class Image(val url: String, val alt: String) : InlineSegment
    data class Math(val item: MathItem) : InlineSegment
}

private data class InlineStyle(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val strike: Boolean = false,
    val code: Boolean = false,
    val link: String? = null,
)

private class InlineWalker(
    private val source: String,
    private val definitions: Map<String, String>,
    private val math: List<MathItem>,
    private val codeStyle: SpanStyle,
    private val linkColor: Color,
) {
    private enum class Break { None, Space, Soft, Hard }

    private val segments = ArrayList<InlineSegment>()
    private var run = AnnotatedString.Builder()
    private var runLength = 0
    private var pending = Break.None
    private var lastChar: Char? = null

    fun build(nodes: List<ASTNode>): List<InlineSegment> {
        visitChildren(nodes, InlineStyle(), 0)
        flushRun()
        return segments
    }

    private fun slice(node: ASTNode): String = node.getTextInNode(source).toString()

    private fun flushRun() {
        if (runLength > 0) {
            segments += InlineSegment.Text(run.toAnnotatedString())
            run = AnnotatedString.Builder()
            runLength = 0
            lastChar = null
        }
    }

    private fun flushPending(next: Char) {
        if (pending == Break.None || runLength == 0) {
            pending = Break.None
            return
        }
        val previous = lastChar
        val separator = when {
            pending == Break.Hard -> '\n'
            pending == Break.Soft && previous != null && previous.isCjk() && next.isCjk() -> null
            else -> ' '
        }
        if (separator != null) {
            run.append(separator)
            runLength++
            lastChar = separator
        }
        pending = Break.None
    }

    private fun Char.isCjk(): Boolean = this in '\u2E80'..'\u9FFF' || this in '\uF900'..'\uFAFF' || this in '\uFF00'..'\uFFEF'

    private fun spanStyle(style: InlineStyle): SpanStyle {
        var result = SpanStyle()
        if (style.bold) result = result.copy(fontWeight = FontWeight.Bold)
        if (style.italic) result = result.copy(fontStyle = FontStyle.Italic)
        if (style.strike) result = result.copy(textDecoration = TextDecoration.LineThrough)
        if (style.code) result = result.merge(codeStyle)
        return result
    }

    private fun appendText(value: String, style: InlineStyle) {
        var i = 0
        while (i < value.length) {
            if (value[i] == MathOpen) {
                val match = MathTokenPattern.matchAt(value, i)
                if (match != null) {
                    val index = match.groupValues[1].toIntOrNull()
                    if (index != null && index in math.indices) {
                        flushPending(' ')
                        flushRun()
                        segments += InlineSegment.Math(math[index])
                        pending = Break.None
                        i = match.range.last + 1
                        continue
                    }
                }
            }
            val c = value[i]
            when {
                c == '\n' -> {
                    pending = Break.Soft
                    i++
                    continue
                }
                c == ' ' || c == '\t' -> {
                    if (pending < Break.Space) pending = Break.Space
                    i++
                    continue
                }
                else -> {
                    flushPending(c)
                    val start = runLength
                    run.append(c)
                    runLength++
                    lastChar = c
                    val span = spanStyle(style)
                    if (span != SpanStyle()) run.addStyle(span, start, runLength)
                    if (style.link != null && style.link.isNotBlank()) {
                        run.addLink(
                            LinkAnnotation.Url(
                                url = style.link,
                                styles = TextLinkStyles(style = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)),
                            ),
                            start,
                            runLength,
                        )
                    }
                    i++
                }
            }
        }
    }

    private fun visitChildren(nodes: List<ASTNode>, style: InlineStyle, depth: Int) {
        nodes.forEach { visit(it, style, depth) }
    }

    private fun List<ASTNode>.inside(count: Int): List<ASTNode> = if (size >= count * 2) subList(count, size - count) else this

    private fun label(node: ASTNode): ASTNode? = node.findChildOfType(MarkdownElementTypes.LINK_TEXT)
        ?: node.findChildOfType(MarkdownElementTypes.LINK_LABEL)

    private fun definition(node: ASTNode): String? {
        val label = node.findChildOfType(MarkdownElementTypes.LINK_LABEL) ?: return null
        return definitions[LinkMap.normalizeLabel(slice(label)).toString()]
    }

    private fun destination(node: ASTNode): String? {
        val dest = node.findChildOfType(MarkdownElementTypes.LINK_DESTINATION) ?: return null
        return cleanDestination(slice(dest))
    }

    private fun image(node: ASTNode, style: InlineStyle, depth: Int) {
        val target = node.children.firstOrNull {
            it.type == MarkdownElementTypes.INLINE_LINK ||
                it.type == MarkdownElementTypes.FULL_REFERENCE_LINK ||
                it.type == MarkdownElementTypes.SHORT_REFERENCE_LINK
        }
        val url = when {
            target == null -> null
            target.type == MarkdownElementTypes.INLINE_LINK -> destination(target)
            else -> definition(target)
        }
        val altNode = target?.let { label(it) }
        val alt = altNode?.let { altText(it.children.inside(1)) }.orEmpty()
        if (url.isNullOrBlank()) {
            appendText(alt.ifEmpty { "图片" }, style)
            return
        }
        flushPending(' ')
        flushRun()
        segments += InlineSegment.Image(url, alt)
        pending = Break.None
    }

    private fun altText(nodes: List<ASTNode>): String = nodes.joinToString("") { node ->
        if (node.children.isEmpty()) {
            val raw = slice(node)
            if (raw == "!" || raw == "[" || raw == "]") "" else decodeHtmlEntities(raw)
        } else {
            altText(node.children)
        }
    }

    private fun visit(node: ASTNode, style: InlineStyle, depth: Int) {
        if (depth > 64) {
            appendText(decodeHtmlEntities(slice(node)), style)
            return
        }
        when (node.type) {
            MarkdownElementTypes.STRONG -> visitChildren(node.children.inside(2), style.copy(bold = true), depth + 1)
            MarkdownElementTypes.EMPH -> visitChildren(node.children.inside(1), style.copy(italic = true), depth + 1)
            GFMElementTypes.STRIKETHROUGH -> {
                val tildes = node.children.takeWhile { it.type == GFMTokenTypes.TILDE }.size
                visitChildren(node.children.inside(tildes), style.copy(strike = true), depth + 1)
            }
            MarkdownElementTypes.CODE_SPAN -> {
                val raw = node.children.inside(1).joinToString("") { slice(it) }.replace('\n', ' ')
                val code = if (raw.isBlank()) raw else raw.removeSurrounding(" ")
                if (code.isNotEmpty()) {
                    flushPending(' ')
                    flushRun()
                    segments += InlineSegment.Code(code)
                    pending = Break.None
                }
            }
            MarkdownElementTypes.INLINE_LINK -> {
                val url = destination(node)
                val textNode = node.findChildOfType(MarkdownElementTypes.LINK_TEXT)
                val nextStyle = if (!url.isNullOrBlank()) style.copy(link = url) else style
                if (textNode != null) visitChildren(textNode.children.inside(1), nextStyle, depth + 1)
            }
            MarkdownElementTypes.FULL_REFERENCE_LINK, MarkdownElementTypes.SHORT_REFERENCE_LINK -> {
                val url = definition(node)
                val textNode = label(node)
                val nextStyle = if (!url.isNullOrBlank()) style.copy(link = url) else style
                if (textNode != null) visitChildren(textNode.children.inside(1), nextStyle, depth + 1) else visitChildren(node.children, style, depth + 1)
            }
            MarkdownElementTypes.IMAGE -> image(node, style, depth)
            MarkdownElementTypes.AUTOLINK -> {
                val address = slice(node).removeSurrounding("<", ">")
                val url = if (address.startsWith("www.", ignoreCase = true)) "https://$address" else address
                appendText(address, style.copy(link = url))
            }
            GFMTokenTypes.GFM_AUTOLINK -> {
                val raw = slice(node)
                val end = raw.indexOfFirst { it in "，。；：！？、（）《》「」『』【】“”‘’…" }.let { if (it < 0) raw.length else it }
                val address = raw.substring(0, end)
                val url = if ("://" in address) address else "https://$address"
                appendText(address, style.copy(link = url))
                if (end < raw.length) appendText(raw.substring(end), style)
            }
            MarkdownTokenTypes.EMAIL_AUTOLINK -> {
                val address = slice(node)
                appendText(address, style.copy(link = "mailto:$address"))
            }
            MarkdownTokenTypes.HTML_TAG -> if (slice(node).startsWith("<br", ignoreCase = true)) pending = Break.Hard
            MarkdownTokenTypes.EOL -> if (pending < Break.Soft) pending = Break.Soft
            MarkdownTokenTypes.HARD_LINE_BREAK -> pending = Break.Hard
            MarkdownTokenTypes.BLOCK_QUOTE -> Unit
            else -> {
                if (node.children.isEmpty()) {
                    val raw = slice(node)
                    if (raw.isNotEmpty()) appendText(decodeHtmlEntities(raw), style)
                } else {
                    visitChildren(node.children, style, depth + 1)
                }
            }
        }
    }
}

private fun cleanDestination(raw: String): String {
    val trimmed = raw.trim()
    return if (trimmed.startsWith("<") && trimmed.endsWith(">")) trimmed.substring(1, trimmed.length - 1) else trimmed
}

private fun decodeHtmlEntities(text: String): String = text
    .replace("&amp;", "&")
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&quot;", "\"")
    .replace("&#39;", "'")
    .replace("&apos;", "'")
    .replace("&nbsp;", " ")

private class RenderContext(
    val source: String,
    val math: List<MathItem>,
    val definitions: Map<String, String>,
    val body: TextStyle,
    val baseSize: Float,
    val fonts: WriterFonts,
    val colors: MochiColorScheme,
    val folder: FolderStore?,
    val platform: WriterPlatform?,
    val onCopyCode: (String) -> Unit,
) {
    val codeStyle: TextStyle = body.copy(
        fontFamily = fonts.mono,
        fontSize = (baseSize * 0.88f).sp,
        lineHeight = (baseSize * 0.88f * 1.55f).sp,
        color = colors.onSurface,
    )
    val codeInlineStyle: SpanStyle = SpanStyle(
        fontFamily = fonts.mono,
        fontSize = (baseSize * 0.9f).sp,
        background = colors.surfaceContainerHigh,
        color = colors.onSurface,
    )
    val headingStyles: List<TextStyle> = listOf(
        body.copy(fontSize = (baseSize * 1.75f).sp, lineHeight = (baseSize * 1.75f * 1.3f).sp, fontWeight = FontWeight.Bold, color = colors.onSurface),
        body.copy(fontSize = (baseSize * 1.42f).sp, lineHeight = (baseSize * 1.42f * 1.32f).sp, fontWeight = FontWeight.Bold, color = colors.onSurface),
        body.copy(fontSize = (baseSize * 1.2f).sp, lineHeight = (baseSize * 1.2f * 1.36f).sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface),
        body.copy(fontSize = (baseSize * 1.08f).sp, lineHeight = (baseSize * 1.08f * 1.4f).sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface),
        body.copy(fontWeight = FontWeight.SemiBold, color = colors.onSurface),
        body.copy(fontWeight = FontWeight.SemiBold, color = colors.onSurfaceVariant),
    )
}

/**
 * 完整的 GFM 预览：标题、段落、强调、删除线、链接、引用、列表、任务列表、表格、分隔线、代码块（高亮与复制）、
 * 图片（网络、data: 与文件夹相对路径）、数学公式与 Mermaid 图表。
 */
@Composable
internal fun RichMarkdown(
    text: String,
    title: String,
    bodyStyle: TextStyle,
    list: LazyListState,
    padding: PaddingValues,
    header: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    folder: FolderStore? = null,
    platform: WriterPlatform? = null,
    onCopyCode: (String) -> Unit = {},
) {
    val fonts = LocalWriterFonts.current
    // Markdown 渲染固定使用蓝墨默认色板，只跟随明暗；iOS / Nothing 等主题模式不影响正文效果。
    val themeIsDark = MochiTheme.colorScheme.isDark
    val fixedController = remember { ThemeController(colorSchemeMode = ColorSchemeMode.System, keyColor = LanMoBlue) }
    val colors = fixedController.colorScheme(themeIsDark)
    val fixedBodyStyle = remember(bodyStyle, colors) { bodyStyle.copy(color = colors.onSurface) }
    val baseSize = if (bodyStyle.fontSize.isSp) bodyStyle.fontSize.value else 17f
    val parsed = remember(text) {
        val extracted = runCatching { extractMath(text) }.getOrElse { ExtractedMarkdown(text, emptyList()) }
        val root = runCatching {
            MarkdownParser(GfmFlavour, assertionsEnabled = false, cancellationToken = CancellationToken.NonCancellable)
                .buildMarkdownTreeFromString(extracted.source)
        }.getOrNull()
        root to extracted
    }
    val root = parsed.first
    val extracted = parsed.second
    val blocks = remember(root, title) {
        val nodes = root?.children.orEmpty().filterNot {
            it.type == MarkdownTokenTypes.EOL ||
                it.type == MarkdownElementTypes.LINK_DEFINITION
        }
        val first = nodes.firstOrNull()
        val heading = first?.findChildOfType(MarkdownTokenTypes.ATX_CONTENT)
        if (heading != null && heading.getTextInNode(extracted.source).toString().trim() == title) {
            nodes.drop(1)
        } else {
            nodes
        }
    }
    val definitions = remember(root) { if (root == null) emptyMap() else linkDefinitions(root, extracted.source) }
    val context = remember(extracted, fixedBodyStyle, fonts, colors, folder, platform) {
        RenderContext(
            source = extracted.source,
            math = extracted.math,
            definitions = definitions,
            body = fixedBodyStyle,
            baseSize = baseSize,
            fonts = fonts,
            colors = colors,
            folder = folder,
            platform = platform,
            onCopyCode = onCopyCode,
        )
    }
    // 固定使用蓝墨默认色板，并把 Mochi 控件（复选框、复制按钮、Mermaid 图表）一并隔离在固定色板里，
    // 避免 iOS / Nothing 的配色和控件调色板渗入 Markdown 正文。
    CompositionLocalProvider(LocalMochiControlPalette provides null) {
        MochiHostTheme(
            colors = colors,
            textStyles = MochiTheme.textStyles,
            shapes = MochiTheme.shapes,
            motionScheme = MochiTheme.motionScheme,
            materials = MochiTheme.materials,
            shadows = MochiTheme.shadows,
        ) {
            SelectionContainer {
                LazyColumn(
                    modifier = modifier,
                    state = list,
                    contentPadding = padding,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "title") { Column(Modifier.fillMaxWidth()) { header() } }
                    if (root == null) {
                        item { BasicText(text, style = fixedBodyStyle, modifier = Modifier.fillMaxWidth()) }
                    } else {
                        items(blocks, contentType = { it.type }) { node -> RichBlock(node, context, depth = 0) }
                    }
                }
            }
        }
    }
}

private fun linkDefinitions(root: ASTNode, source: String): Map<String, String> {
    val found = HashMap<String, String>()
    val pending = ArrayDeque(root.children)
    while (pending.isNotEmpty()) {
        val node = pending.removeFirst()
        if (node.type == MarkdownElementTypes.LINK_DEFINITION) {
            val label = node.findChildOfType(MarkdownElementTypes.LINK_LABEL) ?: continue
            val target = node.findChildOfType(MarkdownElementTypes.LINK_DESTINATION) ?: continue
            val key = LinkMap.normalizeLabel(label.getTextInNode(source).toString()).toString()
            if (key !in found) found[key] = cleanDestination(target.getTextInNode(source).toString())
        } else if (node.type != MarkdownElementTypes.PARAGRAPH) {
            pending.addAll(node.children)
        }
    }
    return found
}

private val HeadingLevels: Map<org.intellij.markdown.IElementType, Int> = mapOf(
    MarkdownElementTypes.ATX_1 to 1,
    MarkdownElementTypes.ATX_2 to 2,
    MarkdownElementTypes.ATX_3 to 3,
    MarkdownElementTypes.ATX_4 to 4,
    MarkdownElementTypes.ATX_5 to 5,
    MarkdownElementTypes.ATX_6 to 6,
    MarkdownElementTypes.SETEXT_1 to 1,
    MarkdownElementTypes.SETEXT_2 to 2,
)

@Composable
private fun RichBlocks(
    nodes: List<ASTNode>,
    ctx: RenderContext,
    depth: Int,
    spacing: Dp = 12.dp,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing)) {
        for (node in nodes) RichBlock(node, ctx, depth)
    }
}

@Composable
private fun RichBlock(node: ASTNode, ctx: RenderContext, depth: Int) {
    val colors = ctx.colors
    val level = HeadingLevels[node.type]
    when {
        level != null -> {
            val content = node.findChildOfType(MarkdownTokenTypes.ATX_CONTENT)
                ?: node.findChildOfType(MarkdownTokenTypes.SETEXT_CONTENT)
            if (content != null) {
                val segments = inlineSegments(content.children, ctx)
                if (segments.isNotEmpty()) {
                    InlineSegmentsView(
                        segments = segments,
                        style = ctx.headingStyles[(level - 1).coerceIn(0, 5)],
                        ctx = ctx,
                        modifier = Modifier.fillMaxWidth().padding(top = if (level <= 2) 8.dp else 4.dp),
                    )
                }
            }
        }

        node.type == MarkdownElementTypes.PARAGRAPH -> {
            val segments = inlineSegments(node.children, ctx)
            if (segments.isEmpty()) return
            if (segments.size == 1) {
                when (val only = segments[0]) {
                    is InlineSegment.Image -> {
                        MarkdownImage(only.url, only.alt, ctx, Modifier.fillMaxWidth())
                        return
                    }
                    is InlineSegment.Math -> {
                        if (only.item.display) {
                            MathFormula(only.item.tex, display = true, color = colors.onSurface, baseStyle = ctx.body)
                            return
                        }
                    }
                    else -> Unit
                }
            }
            InlineSegmentsView(segments, ctx.body, ctx, Modifier.fillMaxWidth())
        }

        node.type == MarkdownElementTypes.CODE_FENCE -> {
            val language = fenceLanguage(node, ctx.source)
            val code = fencedCode(node, ctx.source)
            when (language) {
                "mermaid" -> MermaidDiagram(code)
                "math", "latex", "tex", "katex" -> MathFormula(code, display = true, color = colors.onSurface, baseStyle = ctx.body)
                else -> CodeBlockView(code, language, ctx)
            }
        }

        node.type == MarkdownElementTypes.CODE_BLOCK -> CodeBlockView(indentedCode(node, ctx.source), null, ctx)

        node.type == MarkdownTokenTypes.HORIZONTAL_RULE -> Box(
            Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(colors.outlineVariant),
        )

        node.type == GFMElementTypes.TABLE -> TableView(node, ctx)

        node.type == MarkdownElementTypes.UNORDERED_LIST || node.type == MarkdownElementTypes.ORDERED_LIST -> ListView(node, ctx, depth)

        node.type == MarkdownElementTypes.BLOCK_QUOTE || node.type == GFMElementTypes.ALERT -> QuoteView(node, ctx, depth)

        node.type == MarkdownElementTypes.HTML_BLOCK -> {
            val text = htmlBlockText(node, ctx.source)
            if (text.isNotBlank()) {
                BasicText(text.trim(), style = ctx.body.copy(color = colors.onSurfaceVariant), modifier = Modifier.fillMaxWidth())
            }
        }

        node.type == MarkdownElementTypes.LINK_DEFINITION -> Unit

        node.type == MarkdownElementTypes.MARKDOWN_FILE -> RichBlocks(node.children, ctx, depth)

        node.children.isNotEmpty() -> RichBlocks(node.children, ctx, depth, spacing = 6.dp)
    }
}

private fun inlineSegments(nodes: List<ASTNode>, ctx: RenderContext): List<InlineSegment> =
    InlineWalker(ctx.source, ctx.definitions, ctx.math, ctx.codeInlineStyle, ctx.colors.primary).build(nodes)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InlineSegmentsView(
    segments: List<InlineSegment>,
    style: TextStyle,
    ctx: RenderContext,
    modifier: Modifier = Modifier,
) {
    val colors = ctx.colors
    val hasRichInline = segments.any { it is InlineSegment.Image || it is InlineSegment.Math || it is InlineSegment.Code }
    if (!hasRichInline) {
        val annotated = remember(segments) {
            buildAnnotatedString {
                segments.forEach { segment ->
                    if (segment is InlineSegment.Text) append(segment.text)
                }
            }
        }
        BasicText(text = annotated, style = style, modifier = modifier)
        return
    }
    val parts = remember(segments) { buildFlowParts(segments) }
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.Start,
        verticalArrangement = Arrangement.Center,
    ) {
        parts.forEach { part ->
            when (val segment = part.segment) {
                is InlineSegment.Text -> {
                    val annotated = remember(segment.text, part.suffix) {
                        buildAnnotatedString {
                            append(segment.text)
                            append(part.suffix)
                        }
                    }
                    BasicText(text = annotated, style = style)
                }
                is InlineSegment.Code -> {
                    val content: @Composable () -> Unit = { InlineCodeView(segment.text, ctx, style) }
                    if (part.suffix.isEmpty()) {
                        content()
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            content()
                            BasicText(part.suffix, style = style)
                        }
                    }
                }
                is InlineSegment.Image -> MarkdownImage(
                    url = segment.url,
                    alt = segment.alt,
                    ctx = ctx,
                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp).width(180.dp),
                    compact = true,
                )
                is InlineSegment.Math -> {
                    val content: @Composable () -> Unit = {
                        MathFormula(
                            tex = segment.item.tex,
                            display = false,
                            color = colors.onSurface,
                            baseStyle = style,
                            modifier = Modifier.padding(horizontal = 2.dp),
                        )
                    }
                    if (part.suffix.isEmpty()) {
                        content()
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            content()
                            BasicText(part.suffix, style = style)
                        }
                    }
                }
            }
        }
    }
}

private const val CLOSING_PUNCTUATION = "，。、；：！？）》」』】”’…,.;:!?)]}"

private data class FlowPart(val segment: InlineSegment, val suffix: String = "")

/** 把紧跟行内代码或公式的收尾标点并进同一项，避免标点单独折到下一行行首。 */
private fun buildFlowParts(segments: List<InlineSegment>): List<FlowPart> {
    val parts = ArrayList<FlowPart>()
    for (segment in segments) {
        if (segment is InlineSegment.Text) {
            val text = segment.text.text
            var cut = 0
            while (cut < text.length && text[cut] in CLOSING_PUNCTUATION) cut++
            if (cut > 0 && parts.isNotEmpty() && parts.last().segment !is InlineSegment.Image) {
                val last = parts.removeAt(parts.lastIndex)
                parts.add(last.copy(suffix = last.suffix + text.substring(0, cut)))
                val rest = text.substring(cut)
                if (rest.isNotEmpty()) parts.add(FlowPart(InlineSegment.Text(AnnotatedString(rest))))
                continue
            }
        }
        parts.add(FlowPart(segment))
    }
    return parts
}

@Composable
private fun QuoteView(node: ASTNode, ctx: RenderContext, depth: Int) {
    val colors = ctx.colors
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(
            Modifier
                .width(3.dp)
                .fillMaxHeight()
                .clip(MochiRoundedRectangle(2.dp))
                .background(colors.primary.copy(alpha = 0.45f)),
        )
        Column(
            Modifier
                .weight(1f)
                .padding(start = 14.dp),
        ) {
            node.children.firstOrNull { it.type == GFMTokenTypes.ALERT_TITLE }?.let { title ->
                val raw = title.getTextInNode(ctx.source).toString().trim('[', ']', '!', ' ')
                if (raw.isNotBlank()) {
                    BasicText(
                        raw.replaceFirstChar { it.uppercaseChar() },
                        style = ctx.body.copy(fontWeight = FontWeight.Bold, color = colors.primary),
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
            }
            val children = node.children.filter { it.type != GFMTokenTypes.ALERT_TITLE }
            RichBlocks(children, ctx, depth + 1, spacing = 8.dp)
        }
    }
}

@Composable
private fun ListView(node: ASTNode, ctx: RenderContext, depth: Int) {
    val colors = ctx.colors
    val items = node.children.filter { it.type == MarkdownElementTypes.LIST_ITEM }
    val ordered = node.type == MarkdownElementTypes.ORDERED_LIST
    val firstNumber = items.firstOrNull()?.findChildOfType(MarkdownTokenTypes.LIST_NUMBER)
        ?.getTextInNode(ctx.source)?.toString()?.trim().orEmpty()
    val start = firstNumber.takeWhile { it.isDigit() }.toIntOrNull() ?: 1
    val delimiter = firstNumber.lastOrNull()?.takeIf { it == ')' } ?: '.'
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEachIndexed { index, item ->
            val checkBox = item.findChildOfType(GFMTokenTypes.CHECK_BOX)?.getTextInNode(ctx.source)?.toString()?.trim()
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                when {
                    checkBox != null -> Box(Modifier.width(24.dp).padding(top = 2.dp)) {
                        MochiCheckbox(
                            checked = checkBox.getOrNull(1)?.lowercaseChar() == 'x',
                            onCheckedChange = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    else -> BasicText(
                        text = if (ordered) "${start + index}$delimiter" else if (depth % 2 == 0) "•" else "◦",
                        style = ctx.body.copy(color = colors.onSurfaceVariant),
                        modifier = Modifier.width(24.dp),
                    )
                }
                Column(Modifier.weight(1f)) {
                    RichBlocks(item.children, ctx, depth + 1, spacing = 6.dp)
                }
            }
        }
    }
}

@Composable
private fun TableView(node: ASTNode, ctx: RenderContext) {
    val colors = ctx.colors
    val separator = node.findChildOfType(GFMTokenTypes.TABLE_SEPARATOR) ?: return
    val alignments = separator.getTextInNode(ctx.source).toString().split('|')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .map {
            when {
                it.startsWith(":") && it.endsWith(":") -> TextAlign.Center
                it.endsWith(":") -> TextAlign.End
                else -> TextAlign.Start
            }
        }
    val rows = node.children.filter { it.type == GFMElementTypes.HEADER || it.type == GFMElementTypes.ROW }
    if (rows.isEmpty()) return
    val columns = alignments.size.coerceAtLeast(1)
    val scroll = rememberScrollState()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val tableWidth = maxOf(maxWidth, (columns * 110).dp)
        Box(Modifier.fillMaxWidth().horizontalScroll(scroll)) {
            Column(
                Modifier
                    .width(tableWidth)
                    .clip(MochiRoundedRectangle(12.dp))
                    .background(colors.surfaceContainerLow),
            ) {
                rows.forEachIndexed { rowIndex, row ->
                    val cells = row.children.filter { it.type == GFMTokenTypes.CELL }
                    val isHeader = row.type == GFMElementTypes.HEADER
                    Row(Modifier.fillMaxWidth().background(if (isHeader) colors.surfaceContainerHigh else Color.Transparent)) {
                        for (column in 0 until columns) {
                            val cell = cells.getOrNull(column)
                            val align = alignments.getOrNull(column) ?: TextAlign.Start
                            Box(
                                Modifier
                                    .weight(1f)
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                            ) {
                                if (cell != null) {
                                    val segments = inlineSegments(cell.children, ctx)
                                    val style = if (isHeader) {
                                        ctx.body.copy(fontWeight = FontWeight.SemiBold, textAlign = align, color = colors.onSurface)
                                    } else {
                                        ctx.body.copy(textAlign = align, color = colors.onSurface)
                                    }
                                    InlineSegmentsView(segments, style, ctx)
                                }
                            }
                        }
                    }
                    if (rowIndex < rows.lastIndex) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.outlineVariant.copy(alpha = 0.6f)))
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeBlockView(code: String, language: String?, ctx: RenderContext) {
    val colors = ctx.colors
    val scroll = rememberScrollState()
    val highlighted = remember(code, language, colors) { highlightRichCode(code, language, colors) }
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1400)
            copied = false
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MochiRoundedRectangle(14.dp))
            .background(colors.surfaceContainerHigh),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = language?.takeIf { it.isNotBlank() } ?: "代码",
                style = ctx.body.copy(fontSize = 12.sp, color = colors.onSurfaceVariant, fontFamily = ctx.fonts.mono),
                modifier = Modifier.weight(1f),
            )
            MochiButton(
                onClick = {
                    ctx.onCopyCode(code)
                    copied = true
                },
                style = MochiButtonStyle.Text,
                minHeight = 32.dp,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) {
                BasicText(
                    text = if (copied) "已复制" else "复制",
                    style = TextStyle(
                        fontFamily = ctx.fonts.harmony,
                        fontSize = 12.sp,
                        color = if (copied) colors.primary else colors.onSurfaceVariant,
                    ),
                )
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(scroll)
                .padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 12.dp),
        ) {
            BasicText(text = highlighted, style = ctx.codeStyle, softWrap = false)
        }
    }
}

private fun fenceLanguage(node: ASTNode, source: String): String? {
    val firstLine = node.getTextInNode(source).toString().substringBefore('\n').trimStart()
    val info = when {
        firstLine.startsWith("```") -> firstLine.trimStart('`')
        firstLine.startsWith("~~~") -> firstLine.trimStart('~')
        else -> return null
    }
    return info.trim().substringBefore(' ').substringBefore('\t').lowercase().takeIf { it.isNotEmpty() }
}

private fun fencedCode(node: ASTNode, source: String): String {
    val text = node.getTextInNode(source).toString()
    val indent = text.takeWhile { it == ' ' }.length
    var started = false
    val code = buildString {
        for (child in node.children) {
            when (child.type) {
                MarkdownTokenTypes.EOL -> if (started) append('\n') else started = true
                MarkdownTokenTypes.CODE_FENCE_CONTENT -> append(HtmlGenerator.trimIndents(child.getTextInNode(source).toString(), indent))
            }
        }
    }
    return code.removeSuffix("\n").replace("\t", "    ")
}

private fun indentedCode(node: ASTNode, source: String): String {
    val code = buildString {
        for (child in node.children) {
            when (child.type) {
                MarkdownTokenTypes.EOL -> append('\n')
                MarkdownTokenTypes.CODE_LINE -> append(HtmlGenerator.trimIndents(child.getTextInNode(source).toString(), 4))
            }
        }
    }
    return code.trimEnd().replace("\t", "    ")
}

private fun htmlBlockText(node: ASTNode, source: String): String {
    val html = buildString {
        for (child in node.children) {
            when (child.type) {
                MarkdownTokenTypes.EOL -> append('\n')
                MarkdownTokenTypes.HTML_BLOCK_CONTENT -> append(child.getTextInNode(source).toString())
            }
        }
    }
    return html.replace(Regex("<[^>]+>"), "").trim()
}

@Composable
private fun InlineCodeView(text: String, ctx: RenderContext, style: TextStyle) {
    val codeStyle = style.copy(
        fontFamily = ctx.fonts.mono,
        fontSize = (ctx.baseSize * 0.88f).sp,
        lineHeight = (ctx.baseSize * 0.88f * 1.25f).sp,
        letterSpacing = 0.sp,
        color = ctx.colors.onSurface,
    )
    Box(
        Modifier
            .padding(horizontal = 1.dp)
            .clip(MochiRoundedRectangle(5.dp))
            .background(ctx.colors.surfaceContainerHigh)
            .padding(horizontal = 4.dp, vertical = 1.dp),
    ) {
        BasicText(text = text, style = codeStyle, softWrap = false)
    }
}

/** 预览里的图片：支持网络地址、data: base64 和文稿文件夹里的相对路径。 */
@Composable
private fun MarkdownImage(
    url: String,
    alt: String,
    ctx: RenderContext,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val colors = ctx.colors
    val immediate = remember(url) { if (url.startsWith("data:", ignoreCase = true)) decodeDataUri(url) else null }
    val bitmap by produceState<ImageBitmap?>(initialValue = immediate, url, ctx.folder) {
        if (value == null) {
            value = withContext(Dispatchers.Default) {
                runCatching {
                    val bytes: ByteArray? = when {
                        url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true) ||
                            url.startsWith("file://", ignoreCase = true) || url.startsWith("content://", ignoreCase = true) -> {
                            ctx.platform?.fetchBytes(url)
                        }
                        url.startsWith("data:", ignoreCase = true) -> null
                        else -> {
                            val path = url.substringBefore('?').substringBefore('#').removePrefix("./").replace("%20", " ")
                            ctx.folder?.readBytes(path)
                        }
                    }
                    bytes?.let { decodeImageBytes(it) }
                }.getOrNull()
            }
        }
    }
    if (bitmap == null) {
        Column(
            modifier
                .clip(MochiRoundedRectangle(14.dp))
                .background(colors.surfaceContainer)
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MochiLucideIcon("image", size = 18.dp, tint = colors.onSurfaceVariant)
                BasicText(
                    text = alt.ifBlank { "图片" },
                    style = ctx.body.copy(fontSize = 13.sp, color = colors.onSurfaceVariant),
                )
            }
            if (!compact) {
                BasicText(
                    text = if (url.startsWith("data:", ignoreCase = true)) "图片数据无法解码" else url,
                    style = ctx.body.copy(fontSize = 11.sp, color = colors.onSurfaceVariant.copy(alpha = 0.75f), fontFamily = ctx.fonts.mono),
                )
            }
        }
        return
    }
    val image = bitmap!!
    val ratio = image.width.toFloat() / image.height.toFloat().coerceAtLeast(1f)
    if (compact) {
        Image(
            bitmap = image,
            contentDescription = alt,
            modifier = modifier
                .heightIn(max = 120.dp)
                .clip(MochiRoundedRectangle(10.dp)),
            contentScale = ContentScale.Fit,
        )
    } else {
        BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
            val maxW = maxWidth
            val maxH = 420.dp
            var width = maxW
            var height = width / ratio
            if (height > maxH) {
                height = maxH
                width = height * ratio
            }
            Image(
                bitmap = image,
                contentDescription = alt,
                modifier = Modifier
                    .width(width)
                    .height(height)
                    .clip(MochiRoundedRectangle(14.dp)),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

private fun decodeDataUri(url: String): ImageBitmap? {
    if (!url.startsWith("data:", ignoreCase = true)) return null
    val comma = url.indexOf(',')
    if (comma <= 0) return null
    val header = url.substring(0, comma)
    if (!header.contains(";base64", ignoreCase = true)) return null
    val bytes = decodeBase64(url.substring(comma + 1)) ?: return null
    return runCatching { decodeImageBytes(bytes) }.getOrNull()
}

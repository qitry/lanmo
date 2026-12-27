// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/** 编辑工具栏能做的 Markdown 格式操作。 */
internal enum class MarkdownAction { Bold, Italic, Strikethrough, Code, Link, Heading, Quote, BulletList, OrderedList, TaskList, CodeBlock, Image, Table, Divider }

/** 字数：去掉空白后的字符数，中文标点也算一个字符。 */
internal fun wordCount(text: String): Int = text.count { !it.isWhitespace() }

/** 预计阅读时间，按每分钟 400 字估算，空文稿返回 0。 */
internal fun readingMinutes(count: Int): Int = if (count <= 0) 0 else (count + 399) / 400

internal fun wordCountLabel(text: String): String {
    val count = wordCount(text)
    return if (count == 0) "0 字" else "$count 字，约 ${readingMinutes(count)} 分钟"
}

internal fun applyMarkdownAction(value: TextFieldValue, action: MarkdownAction): TextFieldValue {
    val text = value.text
    val start = value.selection.min.coerceIn(0, text.length)
    val end = value.selection.max.coerceIn(0, text.length)
    return when (action) {
        MarkdownAction.Bold -> toggleWrap(text, start, end, "**")
        MarkdownAction.Italic -> toggleWrap(text, start, end, "*")
        MarkdownAction.Strikethrough -> toggleWrap(text, start, end, "~~")
        MarkdownAction.Code -> toggleWrap(text, start, end, "`")
        MarkdownAction.Link -> applyLink(text, start, end)
        MarkdownAction.Heading -> toggleLinePrefix(text, start, end, LinePrefixKind.Heading)
        MarkdownAction.Quote -> toggleLinePrefix(text, start, end, LinePrefixKind.Quote)
        MarkdownAction.BulletList -> toggleLinePrefix(text, start, end, LinePrefixKind.Bullet)
        MarkdownAction.OrderedList -> toggleLinePrefix(text, start, end, LinePrefixKind.Ordered)
        MarkdownAction.TaskList -> toggleLinePrefix(text, start, end, LinePrefixKind.Task)
        MarkdownAction.CodeBlock -> insertBlockSnippet(text, start, end, "```\n", "\n```")
        MarkdownAction.Image -> applyImage(text, start, end)
        MarkdownAction.Table -> insertTemplate(text, start, end)
        MarkdownAction.Divider -> insertDivider(text, start, end)
    }
}

private fun applyImage(text: String, start: Int, end: Int): TextFieldValue {
    if (start == end) {
        val snippet = "![图片描述](https://)"
        val next = text.substring(0, start) + snippet + text.substring(start)
        return TextFieldValue(next, TextRange(start + 2, start + 6))
    }
    val selected = text.substring(start, end)
    val url = "https://"
    val next = text.substring(0, start) + "![" + selected + "](" + url + ")" + text.substring(end)
    val urlStart = start + 2 + selected.length + 2
    return TextFieldValue(next, TextRange(urlStart, urlStart + url.length))
}

private fun insertBlockSnippet(text: String, start: Int, end: Int, before: String, after: String): TextFieldValue {
    val selected = text.substring(start, end)
    val next = text.substring(0, start) + before + selected + after + text.substring(end)
    return TextFieldValue(next, TextRange(start + before.length, start + before.length + selected.length))
}

private fun insertTemplate(text: String, start: Int, end: Int): TextFieldValue {
    val prefix = if (start == 0 || text[start - 1] == '\n') "" else "\n\n"
    val suffix = if (end == text.length || text[end] == '\n') "" else "\n"
    val snippet = "| 列 1 | 列 2 |\n| --- | --- |\n| 内容 | 内容 |"
    val next = text.substring(0, start) + prefix + snippet + suffix + text.substring(end)
    val firstCell = start + prefix.length + 2
    return TextFieldValue(next, TextRange(firstCell, firstCell + 3))
}

private fun insertDivider(text: String, start: Int, end: Int): TextFieldValue {
    val prefix = if (start == 0 || text[start - 1] == '\n') "" else "\n\n"
    val suffix = if (end == text.length || text[end] == '\n') "\n" else "\n\n"
    val snippet = "---"
    val next = text.substring(0, start) + prefix + snippet + suffix + text.substring(end)
    val cursor = start + prefix.length + snippet.length
    return TextFieldValue(next, TextRange(cursor))
}

private fun toggleWrap(text: String, start: Int, end: Int, marker: String): TextFieldValue {
    val len = marker.length
    if (start == end) {
        val next = text.substring(0, start) + marker + marker + text.substring(start)
        return TextFieldValue(next, TextRange(start + len))
    }
    val selected = text.substring(start, end)
    if (selected.length >= len * 2 && selected.startsWith(marker) && selected.endsWith(marker)) {
        val inner = selected.substring(len, selected.length - len)
        val next = text.substring(0, start) + inner + text.substring(end)
        return TextFieldValue(next, TextRange(start, start + inner.length))
    }
    if (start >= len && end + len <= text.length &&
        text.regionMatches(start - len, marker, 0, len) &&
        text.regionMatches(end, marker, 0, len)
    ) {
        val next = text.substring(0, start - len) + selected + text.substring(end + len)
        return TextFieldValue(next, TextRange(start - len, end - len))
    }
    val next = text.substring(0, start) + marker + selected + marker + text.substring(end)
    return TextFieldValue(next, TextRange(start + len, end + len))
}

private fun applyLink(text: String, start: Int, end: Int): TextFieldValue {
    if (start == end) {
        val snippet = "[文字](https://)"
        val next = text.substring(0, start) + snippet + text.substring(start)
        // 选中「文字」，直接输入即可替换
        return TextFieldValue(next, TextRange(start + 1, start + 3))
    }
    val selected = text.substring(start, end)
    val url = "https://"
    val next = text.substring(0, start) + "[" + selected + "](" + url + ")" + text.substring(end)
    val urlStart = start + 1 + selected.length + 2
    return TextFieldValue(next, TextRange(urlStart, urlStart + url.length))
}

private enum class LinePrefixKind { Heading, Quote, Bullet, Ordered, Task }

private val HeadingPattern = Regex("^#{1,6} +")
private val OrderedPattern = Regex("^\\d+\\. +")
private val ListMarker = Regex("^([ \\t]*)(?:([-*+]) (\\[[ xX]\\] )?|(\\d{1,9})([.)]) )")

/** 只接管行尾单次回车，不改粘贴、输入法组词、选区替换或代码围栏内的文本。 */
internal fun continueList(before: TextFieldValue, next: TextFieldValue): TextFieldValue {
    val at = before.selection.start
    val text = before.text
    if (before.composition != null || next.composition != null || !before.selection.collapsed ||
        next.selection != TextRange(at + 1) || next.text.length != text.length + 1 ||
        next.text[at] != '\n' || (at < text.length && text[at] != '\n') ||
        !text.regionMatches(0, next.text, 0, at) || !text.regionMatches(at, next.text, at + 1, text.length - at)
    ) return next

    val start = text.lastIndexOf('\n', at - 1) + 1
    val line = text.substring(start, at)
    val match = ListMarker.find(line) ?: return next
    var fence: String? = null
    var offset = 0
    while (offset < start) {
        val end = text.indexOf('\n', offset)
        while (offset < end && text[offset].isWhitespace()) offset++
        val first = offset
        offset = end + 1
        if (text[first] != '`' && text[first] != '~') continue
        val trimmed = text.substring(first, end)
        val active = fence
        if (active != null) {
            if (trimmed.startsWith(active) && trimmed.dropWhile { it == active[0] }.isBlank()) fence = null
        } else if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
            fence = trimmed.takeWhile { it == trimmed[0] }
        }
    }
    if (fence != null) return next
    if (line.drop(match.value.length).isBlank()) {
        return TextFieldValue(text.removeRange(start, at), TextRange(start))
    }
    val (indent, bullet, task, number, separator) = match.destructured
    val marker = when {
        task.isNotEmpty() -> "$bullet [ ] "
        bullet.isNotEmpty() -> "$bullet "
        else -> "${number.toInt() + 1}$separator "
    }
    val insert = "\n$indent$marker"
    return TextFieldValue(text.replaceRange(at, at, insert), TextRange(at + insert.length))
}

private fun toggleLinePrefix(text: String, start: Int, end: Int, kind: LinePrefixKind): TextFieldValue {
    val blockStart = if (start == 0) 0 else text.lastIndexOf('\n', start - 1) + 1
    val searchFrom = if (end > start && end > 0 && text[end - 1] == '\n') end - 1 else end
    val newlineAfter = text.indexOf('\n', searchFrom)
    val blockEnd = if (newlineAfter < 0) text.length else newlineAfter
    val block = text.substring(blockStart, blockEnd)
    val lines = block.split('\n')
    val targets = BooleanArray(lines.size) { lines[it].isNotEmpty() }
    if (targets.none { it }) {
        targets[locate(lines, start - blockStart).first] = true
    }
    val targetLines = lines.filterIndexed { index, _ -> targets[index] }
    val removeAll = when (kind) {
        LinePrefixKind.Heading -> targetLines.all { it.startsWith("## ") }
        LinePrefixKind.Quote -> targetLines.all { it.startsWith("> ") }
        LinePrefixKind.Bullet -> targetLines.all { it.startsWith("- ") }
        LinePrefixKind.Ordered -> targetLines.all { OrderedPattern.containsMatchIn(it) }
        LinePrefixKind.Task -> targetLines.all { it.startsWith("- [ ] ") || it.startsWith("- [x] ") }
    }
    val newLines = ArrayList<String>(lines.size)
    val removeLens = IntArray(lines.size)
    val addLens = IntArray(lines.size)
    var number = 1
    for (index in lines.indices) {
        val line = lines[index]
        if (!targets[index]) {
            newLines += line
            continue
        }
        var removeLen = 0
        var addText = ""
        when (kind) {
            LinePrefixKind.Heading -> if (removeAll) {
                removeLen = 3
            } else {
                removeLen = HeadingPattern.find(line)?.value?.length ?: 0
                addText = "## "
            }
            LinePrefixKind.Quote -> if (removeAll) removeLen = 2 else addText = "> "
            LinePrefixKind.Bullet -> if (removeAll) removeLen = 2 else addText = "- "
            LinePrefixKind.Ordered -> {
                val match = OrderedPattern.find(line)
                if (removeAll) {
                    removeLen = match!!.value.length
                } else {
                    removeLen = match?.value?.length ?: 0
                    addText = "$number. "
                    number++
                }
            }
            LinePrefixKind.Task -> if (removeAll) {
                removeLen = if (line.startsWith("- [x] ")) 6 else 6
            } else {
                addText = "- [ ] "
            }
        }
        removeLens[index] = removeLen
        addLens[index] = addText.length
        newLines += addText + line.substring(removeLen)
    }
    val newBlock = newLines.joinToString("\n")
    val (startLine, startCol) = locate(lines, start - blockStart)
    val (endLine, endCol) = locate(lines, end - blockStart)
    fun mapCol(line: Int, col: Int): Int {
        if (!targets[line]) return col
        return if (col <= removeLens[line]) addLens[line] else col - removeLens[line] + addLens[line]
    }
    fun offsetOf(line: Int, col: Int): Int {
        var offset = 0
        for (i in 0 until line) offset += newLines[i].length + 1
        return offset + col.coerceIn(0, newLines[line].length)
    }
    val newStart = blockStart + offsetOf(startLine, mapCol(startLine, startCol))
    val newEnd = blockStart + offsetOf(endLine, mapCol(endLine, endCol))
    val next = text.substring(0, blockStart) + newBlock + text.substring(blockEnd)
    return TextFieldValue(next, TextRange(newStart, newEnd))
}

private fun locate(lines: List<String>, offset: Int): Pair<Int, Int> {
    var start = 0
    for (index in lines.indices) {
        val end = start + lines[index].length
        if (offset <= end || index == lines.lastIndex) {
            return index to (offset - start).coerceIn(0, lines[index].length)
        }
        start = end + 1
    }
    return 0 to 0
}

/** 编辑器撤销 / 重做栈。连续输入在时间窗口内合并成一步，格式操作单独成步。 */
internal class EditorHistory(private val capacity: Int = 100) {
    private val undoStack = ArrayDeque<TextFieldValue>()
    private val redoStack = ArrayDeque<TextFieldValue>()
    private var lastRecordedAt = 0L
    private var lastText: String? = null

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun record(before: TextFieldValue, after: TextFieldValue, now: Long, coalesceMillis: Long = 700) {
        if (before.text == after.text) return
        redoStack.clear()
        val coalesce = coalesceMillis > 0 && undoStack.isNotEmpty() && now - lastRecordedAt <= coalesceMillis && lastText == before.text
        if (!coalesce) {
            undoStack.addLast(before)
            if (undoStack.size > capacity) undoStack.removeFirst()
        }
        if (coalesceMillis > 0) {
            lastRecordedAt = now
            lastText = after.text
        } else {
            lastRecordedAt = 0
            lastText = null
        }
    }

    fun undo(current: TextFieldValue): TextFieldValue? {
        val previous = undoStack.removeLastOrNull() ?: return null
        redoStack.addLast(current)
        lastText = null
        lastRecordedAt = 0
        return previous
    }

    fun redo(current: TextFieldValue): TextFieldValue? {
        val next = redoStack.removeLastOrNull() ?: return null
        undoStack.addLast(current)
        lastText = null
        lastRecordedAt = 0
        return next
    }
}

/** 一次搜索替换的结果；replacements 是替换后的全文，selection 指向最后一个匹配。 */
internal data class SearchReplaceResult(
    val text: String,
    val selection: TextRange,
    val replacements: Int,
)

/** 查找所有匹配位置。regex 为 true 时 pattern 按正则解释，语法错误返回 null。 */
internal fun findMatches(text: String, pattern: String, regex: Boolean): List<TextRange>? {
    if (pattern.isEmpty()) return emptyList()
    return runCatching {
        if (regex) {
            Regex(pattern).findAll(text).map { TextRange(it.range.first, it.range.last + 1) }.toList()
        } else {
            val matches = ArrayList<TextRange>()
            var from = 0
            while (from <= text.length) {
                val at = text.indexOf(pattern, from)
                if (at < 0) break
                matches += TextRange(at, at + pattern.length)
                from = at + pattern.length.coerceAtLeast(1)
            }
            matches
        }
    }.getOrNull()
}

/** 替换全部匹配。regex 为 true 时 replacement 支持 $1 等分组引用。 */
internal fun replaceAllMatches(
    text: String,
    pattern: String,
    replacement: String,
    regex: Boolean,
): SearchReplaceResult? {
    if (pattern.isEmpty()) return SearchReplaceResult(text, TextRange(text.length), 0)
    return runCatching {
        if (regex) {
            val compiled = Regex(pattern)
            val count = compiled.findAll(text).count()
            val next = compiled.replace(text, replacement)
            SearchReplaceResult(next, TextRange(next.length), count)
        } else {
            val matches = findMatches(text, pattern, regex = false).orEmpty()
            if (matches.isEmpty()) return SearchReplaceResult(text, TextRange(text.length), 0)
            val builder = StringBuilder(text.length)
            var from = 0
            matches.forEach { range ->
                builder.append(text, from, range.start)
                builder.append(replacement)
                from = range.end
            }
            builder.append(text, from, text.length)
            val last = matches.last()
            val start = last.start + (matches.size - 1) * (replacement.length - pattern.length)
            SearchReplaceResult(builder.toString(), TextRange(start, start + replacement.length), matches.size)
        }
    }.getOrNull()
}

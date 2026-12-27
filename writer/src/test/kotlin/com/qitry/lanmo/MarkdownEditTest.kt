// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.qitry.lanmo.ui.lineStarts
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownEditTest {
    private fun value(text: String, start: Int = text.length, end: Int = start) =
        TextFieldValue(text, TextRange(start, end))

    @Test
    fun boldWrapsAndUnwrapsSelection() {
        val wrapped = applyMarkdownAction(value("hello", 0, 5), MarkdownAction.Bold)
        assertEquals("**hello**", wrapped.text)
        assertEquals(TextRange(2, 7), wrapped.selection)

        val unwrapped = applyMarkdownAction(wrapped, MarkdownAction.Bold)
        assertEquals("hello", unwrapped.text)
        assertEquals(TextRange(0, 5), unwrapped.selection)
    }

    @Test
    fun boldRemovesSurroundingMarkers() {
        val result = applyMarkdownAction(value("**hello**", 2, 7), MarkdownAction.Bold)
        assertEquals("hello", result.text)
        assertEquals(TextRange(0, 5), result.selection)
    }

    @Test
    fun collapsedBoldPlacesCursorInsideMarkers() {
        val result = applyMarkdownAction(value("hi", 2, 2), MarkdownAction.Bold)
        assertEquals("hi****", result.text)
        assertEquals(TextRange(4, 4), result.selection)
    }

    @Test
    fun italicAndCodeWrapSelection() {
        assertEquals("*ab*", applyMarkdownAction(value("ab", 0, 2), MarkdownAction.Italic).text)
        assertEquals("`ab`", applyMarkdownAction(value("ab", 0, 2), MarkdownAction.Code).text)
    }

    @Test
    fun linkWrapsSelectionAndSelectsUrl() {
        val result = applyMarkdownAction(value("蓝墨", 0, 2), MarkdownAction.Link)
        assertEquals("[蓝墨](https://)", result.text)
        assertEquals("https://", result.text.substring(result.selection.min, result.selection.max))
    }

    @Test
    fun collapsedLinkInsertsSnippetAndSelectsPlaceholder() {
        val result = applyMarkdownAction(value("", 0, 0), MarkdownAction.Link)
        assertEquals("[文字](https://)", result.text)
        assertEquals("文字", result.text.substring(result.selection.min, result.selection.max))
    }

    @Test
    fun headingAddsAndRemovesPrefix() {
        val added = applyMarkdownAction(value("标题", 2, 2), MarkdownAction.Heading)
        assertEquals("## 标题", added.text)
        assertEquals(TextRange(5, 5), added.selection)

        val removed = applyMarkdownAction(added, MarkdownAction.Heading)
        assertEquals("标题", removed.text)
        assertEquals(TextRange(2, 2), removed.selection)
    }

    @Test
    fun headingOnEmptyLinePlacesCursorAfterPrefix() {
        val result = applyMarkdownAction(value("", 0, 0), MarkdownAction.Heading)
        assertEquals("## ", result.text)
        assertEquals(TextRange(3, 3), result.selection)
    }

    @Test
    fun headingReplacesLowerLevelHeading() {
        val result = applyMarkdownAction(value("# 标题", 0, 0), MarkdownAction.Heading)
        assertEquals("## 标题", result.text)
    }

    @Test
    fun bulletListPrefixesEverySelectedLine() {
        val result = applyMarkdownAction(value("第一行\n第二行", 0, 7), MarkdownAction.BulletList)
        assertEquals("- 第一行\n- 第二行", result.text)
        assertEquals("第一行\n- 第二行", result.text.substring(result.selection.min, result.selection.max))
    }

    @Test
    fun bulletListTogglesOff() {
        val result = applyMarkdownAction(value("- 第一行\n- 第二行", 0, 11), MarkdownAction.BulletList)
        assertEquals("第一行\n第二行", result.text)
    }

    @Test
    fun orderedListNumbersSelectedLines() {
        val result = applyMarkdownAction(value("甲\n乙\n丙", 0, 5), MarkdownAction.OrderedList)
        assertEquals("1. 甲\n2. 乙\n3. 丙", result.text)
        val toggled = applyMarkdownAction(result.copy(selection = TextRange(0, result.text.length)), MarkdownAction.OrderedList)
        assertEquals("甲\n乙\n丙", toggled.text)
    }

    @Test
    fun quoteSkipsEmptyLines() {
        val result = applyMarkdownAction(value("甲\n\n乙", 0, 4), MarkdownAction.Quote)
        assertEquals("> 甲\n\n> 乙", result.text)
    }

    @Test
    fun wordCountIgnoresWhitespace() {
        assertEquals(0, wordCount("  \n\t"))
        assertEquals(6, wordCount("你好，世界！"))
        assertEquals(10, wordCount("hello world"))
        assertEquals(0, readingMinutes(0))
        assertEquals(1, readingMinutes(400))
        assertEquals(2, readingMinutes(401))
        assertEquals("0 字", wordCountLabel(""))
        assertEquals("6 字，约 1 分钟", wordCountLabel("你好，世界！"))
    }

    @Test
    fun excerptStripsMarkdownSyntax() {
        assertEquals("标题", markdownExcerpt("# 标题\n\n正文"))
        assertEquals("正文", markdownExcerpt("## 标题\n\n正文", title = "标题"))
        assertEquals("粗体 和 代码", markdownExcerpt("- **粗体** 和 `代码`"))
        assertEquals("操作 位置", markdownExcerpt("| 操作 | 位置 |\n| --- | --- |"))
        assertEquals("链接", markdownExcerpt("[链接](https://example.com)"))
        assertEquals("val a = 1", markdownExcerpt("```kotlin\nval a = 1\n```"))
        assertEquals(11, markdownExcerpt("一二三四五六七八九十十一", limit = 10).length)
    }

    @Test
    fun exportFileNameCleansInvalidCharacters() {
        assertEquals("未命名文稿.md", exportFileName("   "))
        assertEquals("我的 文稿 1.md", exportFileName("我的/文稿: 1?"))
        assertEquals("蓝墨.md", exportFileName("蓝墨"))
    }

    @Test
    fun documentTextAddsTitleHeadingWhenMissing() {
        assertEquals("# 标题\n\n正文", markdownDocumentText("标题", "正文"))
        assertEquals("# 标题\n", markdownDocumentText("标题", ""))
        assertEquals("# 已有\n\n正文", markdownDocumentText("标题", "# 已有\n\n正文"))
        assertEquals("正文", markdownDocumentText("  ", "正文"))
    }

    @Test
    fun historyCoalescesTypingAndSupportsUndoRedo() {
        val history = EditorHistory()
        val a = value("a")
        val ab = value("ab")
        val abc = value("abc")
        history.record(a, ab, now = 1000)
        history.record(ab, abc, now = 1300)
        assertTrue(history.canUndo)
        assertFalse(history.canRedo)

        val undone = history.undo(abc)
        assertEquals(a, undone)
        assertFalse(history.canUndo)
        assertTrue(history.canRedo)

        val redone = history.redo(a)
        assertEquals(abc, redone)
        assertTrue(history.canUndo)
        assertFalse(history.canRedo)
    }

    @Test
    fun historySeparatesPausesAndFormatActions() {
        val history = EditorHistory()
        val a = value("a")
        val ab = value("ab")
        val ac = value("ac")
        history.record(a, ab, now = 1000)
        history.record(ab, ac, now = 5000)
        assertEquals(ab, history.undo(ac))
        assertEquals(a, history.undo(ab))
        assertNull(history.undo(a))

        val history2 = EditorHistory()
        history2.record(a, ab, now = 1000, coalesceMillis = 0)
        history2.record(ab, ac, now = 1000)
        assertEquals(ab, history2.undo(ac))
        assertEquals(a, history2.undo(ab))
    }

    @Test
    fun findAndReplaceSupportsPlainTextAndRegex() {
        assertEquals(listOf(TextRange(0, 2), TextRange(5, 7)), findMatches("蓝墨 和 蓝墨", "蓝墨", regex = false))
        assertEquals(listOf(TextRange(0, 2), TextRange(5, 7)), findMatches("蓝墨 和 蓝墨", "蓝.", regex = true))
        assertEquals(listOf(TextRange(2)), findMatches("蓝墨", "$", regex = true))
        assertNull(findMatches("蓝墨", "[", regex = true))

        val plain = replaceAllMatches("a-b-a", "a", "x", regex = false)!!
        assertEquals("x-b-x", plain.text)
        assertEquals(2, plain.replacements)
        assertEquals(TextRange(4, 5), plain.selection)

        val regex = replaceAllMatches("2025-12-27", "(\\d{4})-(\\d{2})-(\\d{2})", "$3/$2/$1", regex = true)!!
        assertEquals("27/12/2025", regex.text)
        assertEquals(1, regex.replacements)
        assertEquals(TextRange(10, 10), regex.selection)
    }

    @Test
    fun enterContinuesListsAndEndsEmptyItems() {
        fun enter(line: String) = continueList(value(line), value("$line\n"))
        assertEquals(value("  - [x] 完成\n  - [ ] "), enter("  - [x] 完成"))
        assertEquals(value("9. 甲\n10. "), enter("9. 甲"))
        assertEquals(value("+ 甲\n+ "), enter("+ 甲"))
        assertEquals(value("前文\n"), enter("前文\n- [ ] "))
        assertEquals(value("```md\n- 示例\n"), enter("```md\n- 示例"))
        assertEquals(value("- 甲\n乙", 4), continueList(value("- 甲乙", 3), value("- 甲\n乙", 4)))
    }

    @Test
    fun logicalLinesKeepEmptyAndTrailingRows() {
        assertArrayEquals(intArrayOf(0), lineStarts(""))
        assertArrayEquals(intArrayOf(0, 2, 3, 6), lineStarts("甲\n\n乙丙\n"))
        assertArrayEquals(IntArray(1001) { it * 2 }, lineStarts("a\n".repeat(1000)))
    }
}

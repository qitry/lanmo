// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import androidx.compose.ui.graphics.Color
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** 一篇 Markdown 文稿。本地模式保存在设置存储里，文件模式对应文件夹里的一个 .md 文件。 */
@Serializable
internal data class Document(
    val id: String,
    val title: String = "",
    val body: String = "",
    val createdAt: Long,
    val updatedAt: Long,
    val pinned: Boolean = false,
) {
    val displayTitle: String
        get() = title.trim().ifEmpty { "无标题" }
}

@Serializable
internal enum class Appearance { System, Light, Dark }

@Serializable
internal enum class EditorFontSize(val label: String, val sizeSp: Float) {
    Small("小", 15f),
    Standard("标准", 17f),
    Large("大", 19f),
    ExtraLarge("特大", 22f),
}

@Serializable
internal enum class EditorPadding(val label: String, val horizontalDp: Float) {
    Compact("紧凑", 16f),
    Standard("标准", 24f),
    Relaxed("宽松", 36f),
}

@Serializable
internal enum class WritingWidth(val label: String, val maxDp: Int?) {
    Narrow("窄幅", 560),
    Standard("标准", 720),
    Wide("宽幅", 920),
    Full("铺满", null),
}

@Serializable
internal enum class LineSpacing(val label: String, val multiplier: Float) {
    Compact("紧凑", 1.5f),
    Standard("标准", 1.7f),
    Relaxed("宽松", 2.0f),
}

@Serializable
internal enum class FontChoice(val label: String) {
    Harmony("鸿蒙黑体"),
    System("系统字体"),
    Serif("衬线"),
    Mono("等宽"),
}

/** 编辑器底部快捷栏可以放置的操作，默认显示常用功能。 */
@Serializable
internal enum class ToolbarAction(val label: String, val icon: String) {
    SearchReplace("搜索替换", "search"),
    Undo("撤销", "undo-2"),
    Redo("重做", "redo-2"),
    Heading("标题", "heading-2"),
    Bold("粗体", "bold"),
    Italic("斜体", "italic"),
    Strikethrough("删除线", "strikethrough"),
    Quote("引用", "quote"),
    BulletList("无序列表", "list"),
    OrderedList("有序列表", "list-ordered"),
    TaskList("任务列表", "list-checks"),
    Code("行内代码", "code"),
    CodeBlock("代码块", "file-code"),
    Link("链接", "link"),
    Image("图片", "image"),
    Table("表格", "table"),
    Divider("分隔线", "minus"),
}

internal const val MaxToolbarActions: Int = 12

internal val DefaultToolbarActions: List<ToolbarAction> = listOf(
    ToolbarAction.SearchReplace,
    ToolbarAction.Undo,
    ToolbarAction.Redo,
    ToolbarAction.Heading,
    ToolbarAction.Bold,
    ToolbarAction.Italic,
    ToolbarAction.Quote,
    ToolbarAction.BulletList,
    ToolbarAction.OrderedList,
    ToolbarAction.Code,
    ToolbarAction.Link,
)

@Serializable
internal enum class ThemeStyle { Mochi, Ios }

@Serializable
internal enum class PaletteChoice(val label: String) {
    Tonal("Tonal"),
    Expressive("Expressive"),
    Vibrant("Vibrant"),
    Neutral("Neutral"),
    Content("Content"),
    Fidelity("Fidelity"),
}

@Serializable
internal enum class TopBarEdge(val label: String) {
    TransparentBlur("透明模糊"),
    Frosted("毛玻璃"),
    GradientBlur("渐变模糊"),
    SolidFade("实色渐隐"),
    TranslucentFade("半透明渐隐"),
}

internal const val DefaultKeyColorArgb: Int = 0xFF2563EB.toInt()

/**
 * 应用设置。默认是蓝白配色、不开启壁纸取色（莫奈）；主题设置支持 Mochi 的静态主题色板、
 * iOS 外观、Nothing 配色、纯黑背景与液态玻璃。web 端只持久化写作设置和引导状态，主题仅在本次会话生效。
 */
@Serializable
internal data class WriterSettings(
    val appearance: Appearance = Appearance.System,
    val monet: Boolean = false,
    val fontSize: EditorFontSize = EditorFontSize.Standard,
    val uiFontChoice: FontChoice = FontChoice.Harmony,
    val editorFontChoice: FontChoice = FontChoice.Harmony,
    val themeStyle: ThemeStyle = ThemeStyle.Mochi,
    val nothingPalette: Boolean = false,
    val keyColorArgb: Int = DefaultKeyColorArgb,
    val palette: PaletteChoice = PaletteChoice.Tonal,
    val contrastLevel: Float = 0f,
    val pureBlackDark: Boolean = false,
    val glass: Boolean = false,
    val frostedGlass: Boolean = false,
    val glassBlur: Float = 0.2f,
    val topBarEdge: TopBarEdge = TopBarEdge.TransparentBlur,
    val toolbarActions: List<ToolbarAction> = DefaultToolbarActions,
    val lineSpacing: LineSpacing = LineSpacing.Standard,
    val editorPadding: EditorPadding = EditorPadding.Standard,
    val writingWidth: WritingWidth = WritingWidth.Standard,
    val splitPreview: Boolean = true,
    val startInFocus: Boolean = false,
    val focusParagraph: Boolean = true,
    val focusKeepToolbar: Boolean = false,
    val highlightCurrentLine: Boolean = false,
    val continueLists: Boolean = false,
    val showDivider: Boolean = true,
    val showLineNumbers: Boolean = false,
    val showExcerpt: Boolean = true,
    val showWordCount: Boolean = true,
    val onboarded: Boolean = false,
    val folderReference: String = "",
) {
    val keyColor: Color get() = Color(keyColorArgb)
}

/** web 端不保存主题设置：恢复成默认的蓝白配色，写作设置与引导状态保留。 */
internal fun WriterSettings.withDefaultTheme(): WriterSettings = copy(
    appearance = Appearance.System,
    monet = false,
    themeStyle = ThemeStyle.Mochi,
    nothingPalette = false,
    keyColorArgb = DefaultKeyColorArgb,
    palette = PaletteChoice.Tonal,
    contrastLevel = 0f,
    pureBlackDark = false,
    glass = false,
    frostedGlass = false,
    glassBlur = 0.2f,
    topBarEdge = TopBarEdge.TransparentBlur,
)

internal fun newDocumentId(timestamp: Long): String {
    val suffix = Random.nextInt(0, Int.MAX_VALUE).toString(36)
    return "${timestamp.toString(36)}-$suffix"
}

/** 标题转成安全的文件名主干：去掉路径分隔符等非法字符，空标题回退到「未命名文稿」。 */
internal fun sanitizeTitleForFileName(title: String): String {
    val cleaned = title.trim().ifEmpty { "未命名文稿" }
        .map { if (it in "/\\:*?\"<>|\n\r\t") ' ' else it }
        .joinToString("")
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(60)
        .trim()
        .ifEmpty { "未命名文稿" }
    return cleaned
}

internal fun markdownFileName(title: String): String = sanitizeTitleForFileName(title) + ".md"

internal fun titleFromFileName(name: String): String =
    if (name.endsWith(".md", ignoreCase = true)) name.dropLast(3).trim().ifEmpty { "未命名文稿" } else name.trim().ifEmpty { "未命名文稿" }

/** 在已有标题里找一个不重名的名字：先试 [base]，重名时依次追加 2、3…… */
internal fun uniqueTitle(base: String, existingLowercase: Set<String>): String {
    val clean = sanitizeTitleForFileName(base)
    if (clean.lowercase() !in existingLowercase) return clean
    var number = 2
    while ("$clean $number".lowercase() in existingLowercase) number++
    return "$clean $number"
}

/** 文件名里不能出现的字符统一换成空格，空标题回退到「未命名文稿」。 */
internal fun exportFileName(title: String): String = sanitizeTitleForFileName(title) + ".md"

internal fun backupFileName(stamp: String): String = "蓝墨备份-$stamp.zip"

/** 导出的完整文档：标题不为空且正文还没有一级标题时，把标题补成一级标题。 */
internal fun markdownDocumentText(title: String, body: String): String {
    val heading = title.trim()
    return when {
        heading.isEmpty() -> body
        body.trimStart().startsWith("# ") -> body
        body.isEmpty() -> "# $heading\n"
        else -> "# $heading\n\n$body"
    }
}

/** 列表行里展示的正文摘要：跳过空行和代码围栏，去掉常见 Markdown 标记。 */
internal fun markdownExcerpt(body: String, limit: Int = 56, title: String = ""): String {
    val line = body.lineSequence()
        .map { it.trim() }
        .filterNot { it.startsWith('#') && it.trimStart('#').trimStart() == title }
        .firstOrNull { it.isNotEmpty() && !it.startsWith("```") && it != "---" && it != "***" }
        ?: return ""
    var plain = line
    if (plain.startsWith("|")) {
        plain = plain.trim('|').split('|').joinToString(" ") { it.trim() }
    }
    plain = plain.trimStart('#', '>', '-', '*', '+', ' ')
    plain = plain.replace(Regex("^\\d+\\.\\s+"), "")
    plain = plain.replace("**", "").replace("__", "").replace("~~", "").replace("*", "").replace("`", "")
    plain = plain.replace(Regex("!?\\[([^\\]]*)]\\([^)]*\\)"), "$1")
    plain = plain.trim()
    return if (plain.length > limit) plain.take(limit) + "…" else plain
}

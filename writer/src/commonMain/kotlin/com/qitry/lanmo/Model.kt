// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import kotlin.random.Random
import kotlinx.serialization.Serializable

/** 一篇 Markdown 文稿。标题和正文分开保存，导出时再拼成完整文档。 */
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
internal enum class EditorFont(val label: String) {
    Sans("无衬线"),
    Serif("衬线"),
    Mono("等宽"),
}

/** 应用设置。默认不开启壁纸取色（莫奈），使用蓝白配色。 */
@Serializable
internal data class WriterSettings(
    val appearance: Appearance = Appearance.System,
    val monet: Boolean = false,
    val fontSize: EditorFontSize = EditorFontSize.Standard,
    val editorFont: EditorFont = EditorFont.Sans,
)

internal fun newDocumentId(timestamp: Long): String {
    val suffix = Random.nextInt(0, Int.MAX_VALUE).toString(36)
    return "${timestamp.toString(36)}-$suffix"
}

/** 文件名里不能出现的字符统一换成空格，空标题回退到「未命名文稿」。 */
internal fun exportFileName(title: String): String {
    val cleaned = title.trim().ifEmpty { "未命名文稿" }
        .map { if (it in "/\\:*?\"<>|\n\r\t") ' ' else it }
        .joinToString("")
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(48)
        .trim()
        .ifEmpty { "未命名文稿" }
    return "$cleaned.md"
}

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
internal fun markdownExcerpt(body: String, limit: Int = 56): String {
    val line = body.lineSequence()
        .map { it.trim() }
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

// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.markdown

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle

internal enum class CodeTokenKind { Keyword, String, Comment, Number, Function }

internal data class CodeToken(val start: Int, val end: Int, val kind: CodeTokenKind)

/**
 * 给代码块加一层轻量的语法着色。只在 [MochiMarkdownStyle.codeHighlight] 打开且语言能识别时返回带样式的文字，
 * 其余情况原样返回。解析失败不会抛出异常，最多是不着色。
 */
internal fun highlightMarkdownCode(code: String, language: String?, style: MochiMarkdownStyle): AnnotatedString {
    if (!style.codeHighlight) return AnnotatedString(code)
    val spec = languageSpec(language) ?: return AnnotatedString(code)
    val tokens = runCatching { tokenizeCode(code, spec) }.getOrElse { return AnnotatedString(code) }
    if (tokens.isEmpty()) return AnnotatedString(code)
    return buildAnnotatedString {
        append(code)
        for (token in tokens) {
            val color = when (token.kind) {
                CodeTokenKind.Keyword -> style.codeKeyword
                CodeTokenKind.String -> style.codeString
                CodeTokenKind.Comment -> style.codeComment
                CodeTokenKind.Number -> style.codeNumber
                CodeTokenKind.Function -> style.codeFunction
            }
            if (color == Color.Unspecified) continue
            addStyle(
                SpanStyle(
                    color = color,
                    fontStyle = if (token.kind == CodeTokenKind.Comment) FontStyle.Italic else null,
                ),
                token.start,
                token.end,
            )
        }
    }
}

private class LanguageSpec(
    val keywords: Set<String>,
    val lineComments: List<String> = emptyList(),
    val blockComments: List<Pair<String, String>> = emptyList(),
    val strings: List<String> = listOf("\"", "'"),
    val caseInsensitive: Boolean = false,
    val jsonKeys: Boolean = false,
    val dollarIdentifier: Boolean = false,
)

private fun isIdentifierStart(c: Char, spec: LanguageSpec): Boolean = c.isLetter() || c == '_' || (spec.dollarIdentifier && c == '$')

private fun isIdentifierPart(c: Char, spec: LanguageSpec): Boolean = c.isLetterOrDigit() || c == '_' || (spec.dollarIdentifier && c == '$')

private fun tokenizeCode(code: String, spec: LanguageSpec): List<CodeToken> {
    val tokens = ArrayList<CodeToken>()
    val n = code.length
    var i = 0
    while (i < n) {
        val c = code[i]
        var matched = false
        for ((open, close) in spec.blockComments) {
            if (code.startsWith(open, i)) {
                val end = code.indexOf(close, i + open.length).let { if (it < 0) n else it + close.length }
                tokens += CodeToken(i, end, CodeTokenKind.Comment)
                i = end
                matched = true
                break
            }
        }
        if (matched) continue
        for (marker in spec.lineComments) {
            if (code.startsWith(marker, i)) {
                val end = code.indexOf('\n', i).let { if (it < 0) n else it }
                tokens += CodeToken(i, end, CodeTokenKind.Comment)
                i = end
                matched = true
                break
            }
        }
        if (matched) continue
        for (quote in spec.strings) {
            if (code.startsWith(quote, i)) {
                val triple = quote.length == 1 && code.startsWith(quote.repeat(3), i)
                val delimiter = if (triple) quote.repeat(3) else quote
                var j = i + delimiter.length
                while (j < n) {
                    if (!triple && code[j] == '\\') {
                        j += 2
                        continue
                    }
                    if (code.startsWith(delimiter, j)) {
                        j += delimiter.length
                        break
                    }
                    if (!triple && code[j] == '\n') break
                    j++
                }
                val end = j.coerceAtMost(n)
                var kind = CodeTokenKind.String
                if (spec.jsonKeys) {
                    var k = end
                    while (k < n && code[k].isWhitespace()) k++
                    if (k < n && code[k] == ':') kind = CodeTokenKind.Keyword
                }
                tokens += CodeToken(i, end, kind)
                i = end
                matched = true
                break
            }
        }
        if (matched) continue
        if (c.isDigit() && (i == 0 || !isIdentifierPart(code[i - 1], spec))) {
            var j = i + 1
            while (j < n && (code[j].isLetterOrDigit() || code[j] == '_' || code[j] == '.')) j++
            tokens += CodeToken(i, j, CodeTokenKind.Number)
            i = j
            continue
        }
        if (isIdentifierStart(c, spec)) {
            var j = i + 1
            while (j < n && isIdentifierPart(code[j], spec)) j++
            val word = code.substring(i, j)
            val key = if (spec.caseInsensitive) word.lowercase() else word
            when {
                key in spec.keywords -> tokens += CodeToken(i, j, CodeTokenKind.Keyword)
                isCallFollows(code, j) -> tokens += CodeToken(i, j, CodeTokenKind.Function)
            }
            i = j
            continue
        }
        i++
    }
    return tokens
}

private fun isCallFollows(code: String, from: Int): Boolean {
    var k = from
    while (k < code.length && code[k].isWhitespace()) k++
    return k < code.length && code[k] == '('
}

private val KotlinKeywords = setOf(
    "abstract", "actual", "annotation", "as", "break", "by", "catch", "class", "companion", "const", "constructor", "continue",
    "crossinline", "data", "do", "else", "enum", "expect", "external", "false", "final", "finally", "for", "fun", "get", "if",
    "import", "in", "infix", "init", "inline", "inner", "interface", "internal", "is", "lateinit", "noinline", "null", "object",
    "open", "operator", "out", "override", "package", "private", "protected", "public", "reified", "return", "sealed", "set",
    "super", "suspend", "tailrec", "this", "throw", "true", "try", "typealias", "typeof", "val", "var", "vararg", "when", "where", "while",
)

private val JavaKeywords = setOf(
    "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class", "const", "continue", "default", "do", "double",
    "else", "enum", "extends", "final", "finally", "float", "for", "goto", "if", "implements", "import", "instanceof", "int", "interface",
    "long", "native", "new", "package", "private", "protected", "public", "return", "short", "static", "strictfp", "super", "switch",
    "synchronized", "this", "throw", "throws", "transient", "try", "void", "volatile", "while", "true", "false", "null", "var", "record", "sealed", "permits", "yield",
)

private val CKeywords = setOf(
    "auto", "break", "case", "char", "const", "continue", "default", "do", "double", "else", "enum", "extern", "float", "for", "goto", "if",
    "inline", "int", "long", "register", "restrict", "return", "short", "signed", "sizeof", "static", "struct", "switch", "typedef", "union",
    "unsigned", "void", "volatile", "while", "class", "namespace", "template", "typename", "public", "private", "protected", "virtual",
    "override", "new", "delete", "this", "true", "false", "nullptr", "using", "constexpr", "bool", "include", "define", "ifdef", "ifndef", "endif",
)

private val JsKeywords = setOf(
    "async", "await", "break", "case", "catch", "class", "const", "continue", "debugger", "default", "delete", "do", "else", "export", "extends",
    "false", "finally", "for", "from", "function", "get", "if", "import", "in", "instanceof", "let", "new", "null", "of", "return", "set", "static",
    "super", "switch", "this", "throw", "true", "try", "typeof", "undefined", "var", "void", "while", "with", "yield", "interface", "type", "enum",
    "implements", "private", "protected", "public", "readonly", "as", "namespace", "declare", "abstract",
)

private val PythonKeywords = setOf(
    "False", "None", "True", "and", "as", "assert", "async", "await", "break", "class", "continue", "def", "del", "elif", "else", "except",
    "finally", "for", "from", "global", "if", "import", "in", "is", "lambda", "nonlocal", "not", "or", "pass", "raise", "return", "try", "while", "with", "yield", "match", "case",
)

private val RustKeywords = setOf(
    "as", "async", "await", "break", "const", "continue", "crate", "dyn", "else", "enum", "extern", "false", "fn", "for", "if", "impl", "in", "let",
    "loop", "match", "mod", "move", "mut", "pub", "ref", "return", "self", "Self", "static", "struct", "super", "trait", "true", "type", "unsafe", "use", "where", "while",
    "i32", "i64", "u32", "u64", "usize", "isize", "String", "Vec", "Option", "Result", "Some", "None", "Ok", "Err",
)

private val GoKeywords = setOf(
    "break", "case", "chan", "const", "continue", "default", "defer", "else", "fallthrough", "for", "func", "go", "goto", "if", "import",
    "interface", "map", "package", "range", "return", "select", "struct", "switch", "type", "var", "true", "false", "nil", "int", "int64", "string", "bool", "byte", "rune", "error",
)

private val SwiftKeywords = setOf(
    "associatedtype", "class", "deinit", "enum", "extension", "fileprivate", "func", "import", "init", "inout", "internal", "let", "open", "operator",
    "private", "protocol", "public", "rethrows", "static", "struct", "subscript", "typealias", "var", "break", "case", "continue", "default", "defer",
    "do", "else", "fallthrough", "for", "guard", "if", "in", "repeat", "return", "switch", "where", "while", "as", "Any", "catch", "false", "is", "nil", "super", "self", "Self", "throw", "throws", "true", "try",
)

private val SqlKeywords = setOf(
    "select", "from", "where", "insert", "into", "values", "update", "set", "delete", "create", "table", "drop", "alter", "add", "index", "on",
    "join", "left", "right", "inner", "outer", "group", "by", "order", "having", "limit", "offset", "as", "and", "or", "not", "null", "is", "in",
    "like", "between", "distinct", "union", "all", "case", "when", "then", "else", "end", "primary", "key", "foreign", "references", "default", "constraint", "unique",
    "count", "sum", "avg", "min", "max",
)

private val ShellKeywords = setOf(
    "if", "then", "else", "elif", "fi", "for", "while", "until", "do", "done", "case", "esac", "in", "function", "select", "time",
    "export", "local", "readonly", "return", "exit", "source", "alias", "echo", "cd", "set", "unset", "shift",
)

private val RubyKeywords = setOf(
    "def", "end", "class", "module", "if", "elsif", "else", "unless", "while", "until", "for", "do", "begin", "rescue", "ensure",
    "return", "yield", "require", "include", "extend", "true", "false", "nil", "self", "super", "and", "or", "not", "in", "then", "case", "when",
)

private val PhpKeywords = setOf(
    "function", "class", "interface", "trait", "extends", "implements", "public", "private", "protected", "static", "final", "abstract",
    "const", "return", "if", "else", "elseif", "endif", "for", "foreach", "while", "do", "switch", "case", "break", "continue", "new",
    "echo", "print", "require", "require_once", "include", "include_once", "use", "namespace", "true", "false", "null", "array", "isset", "unset", "empty", "fn", "match",
)

private val LuaKeywords = setOf(
    "and", "break", "do", "else", "elseif", "end", "false", "for", "function", "goto", "if", "in", "local", "nil", "not", "or",
    "repeat", "return", "then", "true", "until", "while",
)

private val YamlKeywords = setOf("true", "false", "null", "yes", "no", "on", "off")

private val JsonKeywords = setOf("true", "false", "null")

private fun languageSpec(language: String?): LanguageSpec? {
    val lang = language?.trim()?.lowercase()?.substringBefore(' ').orEmpty()
    return when (lang) {
        "kotlin", "kt", "kts" -> LanguageSpec(KotlinKeywords, lineComments = listOf("//"), blockComments = listOf("/*" to "*/"))
        "java" -> LanguageSpec(JavaKeywords, lineComments = listOf("//"), blockComments = listOf("/*" to "*/"))
        "c", "h", "cpp", "c++", "cc", "hpp", "cxx", "objc", "objective-c", "csharp", "cs", "dart", "zig" ->
            LanguageSpec(CKeywords, lineComments = listOf("//"), blockComments = listOf("/*" to "*/"))
        "javascript", "js", "jsx", "typescript", "ts", "tsx", "mjs", "cjs" ->
            LanguageSpec(JsKeywords, lineComments = listOf("//"), blockComments = listOf("/*" to "*/"), strings = listOf("\"", "'", "`"), dollarIdentifier = true)
        "python", "py", "python3" -> LanguageSpec(PythonKeywords, lineComments = listOf("#"), strings = listOf("\"", "'"))
        "shell", "bash", "sh", "zsh", "console", "shellscript", "fish" ->
            LanguageSpec(ShellKeywords, lineComments = listOf("#"), strings = listOf("\"", "'"), dollarIdentifier = true)
        "rust", "rs" -> LanguageSpec(RustKeywords, lineComments = listOf("//"), blockComments = listOf("/*" to "*/"))
        "go", "golang" -> LanguageSpec(GoKeywords, lineComments = listOf("//"), blockComments = listOf("/*" to "*/"), strings = listOf("\"", "`"))
        "swift" -> LanguageSpec(SwiftKeywords, lineComments = listOf("//"), blockComments = listOf("/*" to "*/"))
        "sql", "mysql", "postgresql", "sqlite" ->
            LanguageSpec(SqlKeywords, lineComments = listOf("--"), blockComments = listOf("/*" to "*/"), caseInsensitive = true)
        "ruby", "rb" -> LanguageSpec(RubyKeywords, lineComments = listOf("#"))
        "php" -> LanguageSpec(PhpKeywords, lineComments = listOf("//", "#"), blockComments = listOf("/*" to "*/"), dollarIdentifier = true)
        "lua" -> LanguageSpec(LuaKeywords, lineComments = listOf("--"), blockComments = listOf("--[[" to "]]"))
        "yaml", "yml" -> LanguageSpec(YamlKeywords, lineComments = listOf("#"))
        "json", "jsonc", "json5" -> LanguageSpec(
            JsonKeywords,
            lineComments = if (lang == "json") emptyList() else listOf("//"),
            blockComments = if (lang == "json") emptyList() else listOf("/*" to "*/"),
            strings = listOf("\""),
            jsonKeys = true,
        )
        "xml", "html", "svg", "xhtml", "vue" -> LanguageSpec(emptySet(), blockComments = listOf("<!--" to "-->"))
        "css", "scss", "less" -> LanguageSpec(emptySet(), blockComments = listOf("/*" to "*/"))
        else -> null
    }
}

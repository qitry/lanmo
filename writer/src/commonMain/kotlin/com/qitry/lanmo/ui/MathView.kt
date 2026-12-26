// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.qitry.lanmo.LocalWriterFonts

private sealed interface MathNode {
    data class Row(val children: List<MathNode>) : MathNode
    data class Symbol(val text: String, val italic: Boolean = false) : MathNode
    data class Text(val text: String, val bold: Boolean = false) : MathNode
    data class Fraction(val numerator: MathNode, val denominator: MathNode) : MathNode
    data class Sqrt(val body: MathNode) : MathNode
    data class Script(val base: MathNode, val sup: MathNode? = null, val sub: MathNode? = null) : MathNode
    data class Accent(val base: MathNode, val accent: String) : MathNode
    data object Space : MathNode
}

private val GreekAndSymbols: Map<String, String> = mapOf(
    "alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ", "epsilon" to "ϵ", "varepsilon" to "ε",
    "zeta" to "ζ", "eta" to "η", "theta" to "θ", "vartheta" to "ϑ", "iota" to "ι", "kappa" to "κ",
    "lambda" to "λ", "mu" to "μ", "nu" to "ν", "xi" to "ξ", "pi" to "π", "varpi" to "ϖ",
    "rho" to "ρ", "sigma" to "σ", "tau" to "τ", "upsilon" to "υ", "phi" to "ϕ", "varphi" to "φ",
    "chi" to "χ", "psi" to "ψ", "omega" to "ω",
    "Gamma" to "Γ", "Delta" to "Δ", "Theta" to "Θ", "Lambda" to "Λ", "Xi" to "Ξ", "Pi" to "Π",
    "Sigma" to "Σ", "Upsilon" to "Υ", "Phi" to "Φ", "Psi" to "Ψ", "Omega" to "Ω",
    "times" to "×", "cdot" to "·", "div" to "÷", "pm" to "±", "mp" to "∓", "ast" to "∗",
    "le" to "≤", "leq" to "≤", "ge" to "≥", "geq" to "≥", "ne" to "≠", "neq" to "≠",
    "approx" to "≈", "equiv" to "≡", "sim" to "∼", "simeq" to "≃", "propto" to "∝",
    "infty" to "∞", "partial" to "∂", "nabla" to "∇", "forall" to "∀", "exists" to "∃",
    "in" to "∈", "notin" to "∉", "ni" to "∋", "subset" to "⊂", "subseteq" to "⊆", "supset" to "⊃",
    "supseteq" to "⊇", "cup" to "∪", "cap" to "∩", "setminus" to "∖", "emptyset" to "∅", "varnothing" to "∅",
    "to" to "→", "rightarrow" to "→", "leftarrow" to "←", "gets" to "←", "leftrightarrow" to "↔",
    "Rightarrow" to "⇒", "Leftarrow" to "⇐", "Leftrightarrow" to "⇔", "implies" to "⟹", "iff" to "⟺",
    "mapsto" to "↦", "uparrow" to "↑", "downarrow" to "↓", "updownarrow" to "↕",
    "sum" to "∑", "prod" to "∏", "int" to "∫", "iint" to "∬", "iiint" to "∭", "oint" to "∮",
    "ldots" to "…", "dots" to "…", "cdots" to "⋯", "vdots" to "⋮", "ddots" to "⋱",
    "angle" to "∠", "perp" to "⊥", "parallel" to "∥", "degree" to "°", "prime" to "′",
    "langle" to "⟨", "rangle" to "⟩", "lfloor" to "⌊", "rfloor" to "⌋", "lceil" to "⌈", "rceil" to "⌉",
    "vert" to "|", "Vert" to "‖", "mid" to "|", "aleph" to "ℵ", "hbar" to "ℏ", "ell" to "ℓ",
    "Re" to "ℜ", "Im" to "ℑ", "wp" to "℘", "checkmark" to "✓",
)

private val FunctionNames = setOf(
    "sin", "cos", "tan", "cot", "sec", "csc", "arcsin", "arccos", "arctan",
    "sinh", "cosh", "tanh", "log", "ln", "lg", "exp", "lim", "limsup", "liminf",
    "max", "min", "sup", "inf", "det", "gcd", "deg", "dim", "ker", "arg", "mod",
)

private class MathParser(private val source: String) {
    private var pos = 0

    fun parse(): MathNode = parseRow(untilBrace = false)

    private fun skipSpaces() {
        while (pos < source.length && source[pos].isWhitespace()) pos++
    }

    private fun parseRow(untilBrace: Boolean): MathNode {
        val nodes = ArrayList<MathNode>()
        while (true) {
            skipSpaces()
            if (pos >= source.length) break
            if (source[pos] == '}') {
                if (untilBrace) break
                pos++
                continue
            }
            if (source[pos] == '^' || source[pos] == '_') {
                val mark = source[pos]
                pos++
                val script = parseScriptArgument()
                if (nodes.isEmpty()) {
                    nodes += if (mark == '^') MathNode.Script(MathNode.Row(emptyList()), sup = script)
                    else MathNode.Script(MathNode.Row(emptyList()), sub = script)
                } else {
                    val base = nodes.removeAt(nodes.lastIndex)
                    val combined = if (base is MathNode.Script) {
                        if (mark == '^') base.copy(sup = script) else base.copy(sub = script)
                    } else {
                        if (mark == '^') MathNode.Script(base, sup = script) else MathNode.Script(base, sub = script)
                    }
                    nodes += combined
                }
                continue
            }
            val atom = parseAtom()
            if (atom != null) nodes += atom
        }
        return when (nodes.size) {
            0 -> MathNode.Row(emptyList())
            1 -> nodes[0]
            else -> MathNode.Row(nodes)
        }
    }

    private fun parseScriptArgument(): MathNode {
        skipSpaces()
        if (pos >= source.length) return MathNode.Row(emptyList())
        return if (source[pos] == '{') {
            pos++
            val inner = parseRow(untilBrace = true)
            if (pos < source.length && source[pos] == '}') pos++
            inner
        } else {
            parseAtom() ?: MathNode.Row(emptyList())
        }
    }

    private fun parseGroup(): MathNode {
        skipSpaces()
        if (pos < source.length && source[pos] == '{') {
            pos++
            val inner = parseRow(untilBrace = true)
            if (pos < source.length && source[pos] == '}') pos++
            return inner
        }
        return parseAtom() ?: MathNode.Row(emptyList())
    }

    private fun readRawGroup(): String {
        skipSpaces()
        if (pos >= source.length || source[pos] != '{') return ""
        pos++
        var depth = 1
        val out = StringBuilder()
        while (pos < source.length && depth > 0) {
            val ch = source[pos++]
            when (ch) {
                '{' -> {
                    depth++
                    if (depth > 1) out.append(ch)
                }
                '}' -> {
                    depth--
                    if (depth > 0) out.append(ch)
                }
                else -> out.append(ch)
            }
        }
        return out.toString()
    }

    private fun parseCommand(): MathNode? {
        // source[pos] == '\\'
        pos++
        if (pos >= source.length) return null
        val start = pos
        if (source[pos].isLetter()) {
            while (pos < source.length && source[pos].isLetter()) pos++
        } else {
            pos++
        }
        val name = source.substring(start, pos)
        return when (name) {
            "frac", "dfrac", "tfrac", "cfrac" -> {
                val numerator = parseGroup()
                val denominator = parseGroup()
                MathNode.Fraction(numerator, denominator)
            }
            "sqrt" -> {
                skipSpaces()
                if (pos < source.length && source[pos] == '[') {
                    while (pos < source.length && source[pos] != ']') pos++
                    if (pos < source.length) pos++
                }
                MathNode.Sqrt(parseGroup())
            }
            "text", "textrm", "textnormal", "mbox", "operatorname" -> MathNode.Text(readRawGroup())
            "textbf", "mathbf", "bm", "boldsymbol" -> MathNode.Text(readRawGroup(), bold = true)
            "mathit", "textit" -> MathNode.Row(listOf(MathNode.Symbol(readRawGroup(), italic = true)))
            "mathrm", "mathsf", "mathtt", "mathbb", "mathcal", "mathscr", "mathfrak" -> MathNode.Text(readRawGroup())
            "left", "right", "middle", "bigl", "bigr", "Bigl", "Bigr", "biggl", "biggr", "Biggl", "Biggr", "big", "Big", "bigg", "Bigg" -> {
                skipSpaces()
                if (pos >= source.length) return null
                if (source[pos] == '\\') {
                    val save = pos
                    pos++
                    if (pos < source.length && !source[pos].isLetter()) {
                        val delimiter = source[pos++]
                        MathNode.Symbol(delimiterText(delimiter))
                    } else {
                        pos = save
                        parseCommand()
                    }
                } else {
                    val ch = source[pos++]
                    if (ch == '.') null else MathNode.Symbol(ch.toString())
                }
            }
            "overline", "bar" -> MathNode.Accent(parseGroup(), "‾")
            "underline" -> MathNode.Accent(parseGroup(), "‗")
            "vec" -> MathNode.Accent(parseGroup(), "→")
            "hat", "widehat" -> MathNode.Accent(parseGroup(), "^")
            "tilde", "widetilde" -> MathNode.Accent(parseGroup(), "~")
            "dot" -> MathNode.Accent(parseGroup(), "˙")
            "ddot" -> MathNode.Accent(parseGroup(), "¨")
            "quad", "qquad", "enspace", "space" -> MathNode.Space
            ",", ";", ":", "!", " ", ">", "hspace", "vspace", "limits", "nolimits", "displaystyle", "textstyle", "scriptstyle", "bigskip", "medskip", "smallskip", "\\" -> MathNode.Space
            "(", ")", "[", "]" -> null
            in GreekAndSymbols -> MathNode.Symbol(GreekAndSymbols.getValue(name), italic = false)
            in FunctionNames -> MathNode.Symbol(name, italic = false)
            else -> MathNode.Symbol("\\$name", italic = false)
        }
    }

    private fun delimiterText(ch: Char): String = when (ch) {
        '{' -> "{"
        '}' -> "}"
        '|' -> "‖"
        else -> ch.toString()
    }

    private fun parseAtom(): MathNode? {
        skipSpaces()
        if (pos >= source.length) return null
        val ch = source[pos]
        return when {
            ch == '{' -> {
                pos++
                val inner = parseRow(untilBrace = true)
                if (pos < source.length && source[pos] == '}') pos++
                inner
            }
            ch == '\\' -> parseCommand()
            ch.isDigit() -> {
                val start = pos
                while (pos < source.length && (source[pos].isDigit() || (source[pos] == '.' && pos + 1 < source.length && source[pos + 1].isDigit()))) pos++
                MathNode.Symbol(source.substring(start, pos))
            }
            ch.isLetter() -> {
                val start = pos
                while (pos < source.length && source[pos].isLetter()) pos++
                val word = source.substring(start, pos)
                if (word.length == 1) MathNode.Symbol(word, italic = true) else MathNode.Symbol(word, italic = true)
            }
            ch == '-' -> {
                pos++
                MathNode.Symbol("−")
            }
            ch == '*' -> {
                pos++
                MathNode.Symbol("∗")
            }
            ch == '\'' -> {
                pos++
                MathNode.Symbol("′")
            }
            ch == '&' -> {
                pos++
                MathNode.Space
            }
            ch == '~' -> {
                pos++
                MathNode.Space
            }
            ch == '}' -> null
            else -> {
                pos++
                MathNode.Symbol(ch.toString())
            }
        }
    }
}

/** 渲染一段 TeX 数学公式。display 为 true 时独占一行并居中，否则作为行内公式。 */
@Composable
internal fun MathFormula(
    tex: String,
    display: Boolean,
    color: Color,
    baseStyle: TextStyle,
    modifier: Modifier = Modifier,
) {
    val node = remember(tex) { MathParser(tex).parse() }
    val fonts = LocalWriterFonts.current
    val rawSize = if (baseStyle.fontSize.isSp) baseStyle.fontSize.value else 17f
    val baseSize = rawSize * if (display) 1.25f else 1f
    val lineHeight = if (display) {
        (baseSize * 1.35f).sp
    } else if (baseStyle.lineHeight.isSp) {
        baseStyle.lineHeight
    } else {
        (baseSize * 1.45f).sp
    }
    val base = remember(baseStyle, color, fonts, baseSize, lineHeight) {
        baseStyle.copy(
            color = color,
            fontSize = baseSize.sp,
            lineHeight = lineHeight,
            fontFamily = fonts.serif,
        )
    }
    if (display) {
        Box(modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.horizontalScroll(rememberScrollState())) {
                MathNodeView(node, base, baseSize)
            }
        }
    } else {
        MathNodeView(node, base, baseSize, modifier)
    }
}

@Composable
private fun MathNodeView(node: MathNode, style: TextStyle, size: Float, modifier: Modifier = Modifier) {
    when (node) {
        is MathNode.Row -> {
            if (node.children.isEmpty()) {
                BasicText("", style = style, modifier = modifier)
            } else {
                Row(modifier, verticalAlignment = Alignment.CenterVertically) {
                    node.children.forEach { MathNodeView(it, style, size) }
                }
            }
        }

        is MathNode.Symbol -> BasicText(
            text = node.text,
            style = style.copy(
                fontStyle = if (node.italic) FontStyle.Italic else FontStyle.Normal,
                letterSpacing = if (node.italic && node.text.length > 1) (-0.02).em else 0.em,
            ),
            modifier = modifier.padding(horizontal = if (node.text.length == 1 && !node.text[0].isLetterOrDigit()) 1.dp else 0.dp),
        )

        is MathNode.Text -> BasicText(
            text = node.text,
            style = style.copy(
                fontFamily = LocalWriterFonts.current.harmony,
                fontWeight = if (node.bold) FontWeight.Bold else FontWeight.Normal,
                fontStyle = FontStyle.Normal,
            ),
            modifier = modifier,
        )

        MathNode.Space -> Spacer(modifier.width((size * 0.28f).dp))

        is MathNode.Fraction -> Column(
            modifier.width(IntrinsicSize.Max),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            MathNodeView(node.numerator, style.copy(fontSize = (size * 0.88f).sp), size * 0.88f)
            Box(Modifier.fillMaxWidth().height(1.dp).background(style.color))
            MathNodeView(node.denominator, style.copy(fontSize = (size * 0.88f).sp), size * 0.88f)
        }

        is MathNode.Sqrt -> Row(modifier.width(IntrinsicSize.Max), verticalAlignment = Alignment.CenterVertically) {
            BasicText("√", style = style.copy(fontSize = (size * 1.1f).sp, fontStyle = FontStyle.Normal))
            Column {
                Box(Modifier.fillMaxWidth().height(1.dp).background(style.color))
                MathNodeView(node.body, style, size)
            }
        }

        is MathNode.Script -> Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            MathNodeView(node.base, style, size)
            Column(verticalArrangement = Arrangement.Center) {
                if (node.sup != null) {
                    MathNodeView(node.sup, style.copy(fontSize = (size * 0.66f).sp), size * 0.66f)
                }
                if (node.sub != null) {
                    MathNodeView(node.sub, style.copy(fontSize = (size * 0.66f).sp), size * 0.66f)
                }
            }
        }

        is MathNode.Accent -> Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText(node.accent, style = style.copy(fontSize = (size * 0.75f).sp, fontStyle = FontStyle.Normal))
            MathNodeView(node.base, style, size)
        }
    }
}

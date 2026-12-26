// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qitry.lanmo.LocalWriterFonts
import com.qitry.lanmo.ui.MermaidKind.Fallback
import com.qitry.lanmo.ui.MermaidKind.Flow
import com.qitry.lanmo.ui.MermaidKind.Pie
import com.qitry.lanmo.ui.MermaidKind.Sequence
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import ui.feice.mochi.theme.MochiTheme

internal enum class MermaidKind { Flow, Sequence, Pie, Fallback }

private enum class NodeShape { Rect, Round, Stadium, Diamond, Circle }

private data class FlowNode(val id: String, var label: String, var shape: NodeShape = NodeShape.Rect)

private data class FlowEdge(val from: String, val to: String, val label: String?, val dashed: Boolean)

private data class FlowGraph(
    val leftToRight: Boolean,
    val reverse: Boolean,
    val nodes: List<FlowNode>,
    val edges: List<FlowEdge>,
)

private data class SequenceMessage(val from: String, val to: String, val text: String, val dashed: Boolean)

private data class SequenceDiagram(val participants: List<Pair<String, String>>, val messages: List<SequenceMessage>)

private data class PieSlice(val label: String, val value: Float)

private data class PieChart(val title: String?, val slices: List<PieSlice>)

internal fun mermaidKind(code: String): MermaidKind {
    val first = code.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() && !it.startsWith("%%") }.orEmpty()
    return when {
        first.startsWith("flowchart", ignoreCase = true) || first.startsWith("graph", ignoreCase = true) -> Flow
        first.startsWith("sequenceDiagram", ignoreCase = true) -> Sequence
        first.startsWith("pie", ignoreCase = true) -> Pie
        else -> Fallback
    }
}

@Composable
internal fun MermaidDiagram(code: String, modifier: Modifier = Modifier) {
    val kind = remember(code) { mermaidKind(code) }
    val cs = MochiTheme.colorScheme
    when (kind) {
        Flow -> {
            val graph = remember(code) { parseFlowchart(code) }
            if (graph != null && graph.nodes.isNotEmpty()) FlowChartView(graph, modifier) else MermaidFallback(code, modifier)
        }
        Sequence -> {
            val diagram = remember(code) { parseSequence(code) }
            if (diagram != null && diagram.messages.isNotEmpty()) SequenceView(diagram, modifier) else MermaidFallback(code, modifier)
        }
        Pie -> {
            val chart = remember(code) { parsePie(code) }
            if (chart != null && chart.slices.isNotEmpty()) PieChartView(chart, modifier) else MermaidFallback(code, modifier)
        }
        Fallback -> MermaidFallback(code, modifier)
    }
}

@Composable
private fun MermaidFallback(code: String, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(cs.surfaceContainer).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BasicText(
            "Mermaid 图表",
            style = TextStyle(fontFamily = LocalWriterFonts.current.harmony, fontSize = 12.sp, color = cs.onSurfaceVariant),
        )
        BasicText(
            code.trim(),
            style = TextStyle(fontFamily = LocalWriterFonts.current.mono, fontSize = 12.sp, color = cs.onSurface, lineHeight = 18.sp),
        )
    }
}

// ---------- 解析 ----------

private fun cleanLabel(raw: String): String =
    raw.trim().removeSurrounding("\"").removeSurrounding("'").replace("<br/>", "\n").replace("<br>", "\n")

private fun parseNodeToken(token: String, nodes: LinkedHashMap<String, FlowNode>): FlowNode? {
    val text = token.trim().trimEnd(';')
    if (text.isEmpty()) return null
    val idMatch = Regex("^([A-Za-z0-9_\\-]+)").find(text) ?: return null
    val id = idMatch.groupValues[1]
    val rest = text.substring(idMatch.range.last + 1).trim()
    var label = id
    var shape = NodeShape.Rect
    if (rest.isNotEmpty()) {
        val inner: String
        when {
            rest.startsWith("(((") && rest.endsWith(")))") -> { inner = rest.substring(3, rest.length - 3); shape = NodeShape.Circle }
            rest.startsWith("((") && rest.endsWith("))") -> { inner = rest.substring(2, rest.length - 2); shape = NodeShape.Circle }
            rest.startsWith("([") && rest.endsWith("])") -> { inner = rest.substring(2, rest.length - 2); shape = NodeShape.Stadium }
            rest.startsWith("[[") && rest.endsWith("]]") -> { inner = rest.substring(2, rest.length - 2); shape = NodeShape.Rect }
            rest.startsWith("[") && rest.endsWith("]") -> { inner = rest.substring(1, rest.length - 1); shape = NodeShape.Rect }
            rest.startsWith("{") && rest.endsWith("}") -> { inner = rest.substring(1, rest.length - 1); shape = NodeShape.Diamond }
            rest.startsWith("(") && rest.endsWith(")") -> { inner = rest.substring(1, rest.length - 1); shape = NodeShape.Round }
            rest.startsWith(">") && rest.endsWith("]") -> { inner = rest.substring(1, rest.length - 1); shape = NodeShape.Rect }
            else -> inner = rest
        }
        label = cleanLabel(inner).ifEmpty { id }
    }
    val existing = nodes[id]
    if (existing != null) {
        if (rest.isNotEmpty()) {
            existing.label = label
            existing.shape = shape
        }
        return existing
    }
    val node = FlowNode(id, label, shape)
    nodes[id] = node
    return node
}

private fun parseFlowchart(code: String): FlowGraph? {
    val lines = code.replace("\r\n", "\n").lines()
    var header = ""
    var startIndex = 0
    for ((index, raw) in lines.withIndex()) {
        val line = raw.trim()
        if (line.isEmpty() || line.startsWith("%%")) continue
        header = line
        startIndex = index + 1
        break
    }
    if (header.isEmpty()) return null
    val direction = header.substringAfter(' ', "").trim().uppercase()
    val leftToRight = direction.startsWith("LR") || direction.startsWith("RL")
    val reverse = direction.startsWith("RL") || direction.startsWith("BT")
    val nodes = LinkedHashMap<String, FlowNode>()
    val edges = ArrayList<FlowEdge>()
    val arrowPattern = Regex("\\s*(-->|---|==>|-\\.->)\\s*")

    for (raw in lines.drop(startIndex)) {
        var line = raw.trim()
        if (line.isEmpty() || line.startsWith("%%")) continue
        if (line.startsWith("classDef ") || line.startsWith("class ") || line.startsWith("style ") ||
            line.startsWith("linkStyle ") || line.startsWith("click ") || line.startsWith("subgraph") ||
            line == "end" || line.startsWith("direction ")
        ) {
            continue
        }
        // 把 `A -- 文本 --> B` 统一成 `A -->|文本| B`
        line = Regex("\\s+--\\s+([^->|]+?)\\s+-->\\s*").replace(line) { " -->|${it.groupValues[1]}| " }
        line = Regex("\\s+--\\s+([^->|]+?)\\s+---\\s*").replace(line) { " ---|${it.groupValues[1]}| " }
        val arrowMatches = arrowPattern.findAll(line).toList()
        if (arrowMatches.isEmpty()) {
            parseNodeToken(line.trimEnd(';'), nodes)
            continue
        }
        var cursor = 0
        var previous: FlowNode? = null
        var pendingLabel: String? = null
        for ((i, match) in arrowMatches.withIndex()) {
            val token = line.substring(cursor, match.range.first)
            var tokenText = token.trim()
            if (tokenText.startsWith("|")) {
                val end = tokenText.indexOf('|', 1)
                if (end > 1) {
                    pendingLabel = tokenText.substring(1, end).trim()
                    tokenText = tokenText.substring(end + 1).trim()
                }
            }
            val node = parseNodeToken(tokenText, nodes)
            if (previous != null && node != null) {
                edges += FlowEdge(previous.id, node.id, pendingLabel, match.groupValues[1].startsWith("-."))
            }
            pendingLabel = null
            // 箭头后面的 |label| 属于这条边
            val arrowEnd = match.range.last + 1
            val rest = line.substring(arrowEnd)
            if (rest.trimStart().startsWith("|")) {
                val start = arrowEnd + rest.indexOf('|')
                val end = line.indexOf('|', start + 1)
                if (end > start) pendingLabel = line.substring(start + 1, end).trim()
            }
            previous = node
            cursor = arrowEnd
            // 跳过紧跟的 |label|
            val afterArrow = line.substring(cursor)
            val trimmedStart = afterArrow.indexOfFirst { !it.isWhitespace() }
            if (trimmedStart >= 0 && afterArrow[trimmedStart] == '|') {
                val close = line.indexOf('|', cursor + trimmedStart + 1)
                if (close > 0) cursor = close + 1
            }
        }
    }
    if (nodes.isEmpty()) return null
    // 清理未使用的 pending 逻辑后，确保每条边的 label 都在解析时被记录
    val fixedEdges = fixEdgeLabels(edges, lines)
    return FlowGraph(leftToRight, reverse, nodes.values.toList(), fixedEdges)
}

private fun fixEdgeLabels(edges: List<FlowEdge>, @Suppress("UNUSED_PARAMETER") lines: List<String>): List<FlowEdge> = edges

private fun parseSequence(code: String): SequenceDiagram? {
    val participants = LinkedHashMap<String, String>()
    val messages = ArrayList<SequenceMessage>()
    val messagePattern = Regex("^([A-Za-z0-9_\\-]+)\\s*(-?>>?|--?x|--?\\))\\s*([A-Za-z0-9_\\-]+)\\s*:\\s*(.*)$")
    for (raw in code.replace("\r\n", "\n").lines().drop(1)) {
        val line = raw.trim()
        if (line.isEmpty() || line.startsWith("%%") || line.startsWith("sequenceDiagram")) continue
        when {
            line.startsWith("participant ") || line.startsWith("actor ") -> {
                val body = line.substringAfter(' ').trim()
                val id = body.substringBefore(" as ").trim()
                val label = if (" as " in body) body.substringAfter(" as ").trim() else id
                if (id !in participants) participants[id] = cleanLabel(label)
            }
            line.startsWith("Note ") || line.startsWith("loop ") || line.startsWith("alt ") ||
                line.startsWith("else") || line.startsWith("end") || line.startsWith("opt ") ||
                line.startsWith("rect ") || line.startsWith("activate ") || line.startsWith("deactivate ") -> Unit
            else -> {
                val match = messagePattern.find(line)
                if (match != null) {
                    val from = match.groupValues[1]
                    val arrow = match.groupValues[2]
                    val to = match.groupValues[3]
                    val text = match.groupValues[4].trim()
                    if (from !in participants) participants[from] = from
                    if (to !in participants) participants[to] = to
                    messages += SequenceMessage(from, to, text, arrow.startsWith("--"))
                }
            }
        }
    }
    if (messages.isEmpty()) return null
    return SequenceDiagram(participants.map { it.key to it.value }, messages)
}

private fun parsePie(code: String): PieChart? {
    var title: String? = null
    val slices = ArrayList<PieSlice>()
    val slicePattern = Regex("^\"?([^\":]+)\"?\\s*:\\s*([0-9]+(?:\\.[0-9]+)?)")
    for (raw in code.replace("\r\n", "\n").lines().drop(1)) {
        val line = raw.trim()
        if (line.isEmpty() || line.startsWith("%%")) continue
        if (line.startsWith("title ")) {
            title = line.substringAfter("title ").trim()
            continue
        }
        val match = slicePattern.find(line)
        if (match != null) {
            val value = match.groupValues[2].toFloatOrNull() ?: continue
            slices += PieSlice(cleanLabel(match.groupValues[1]), value)
        }
    }
    if (slices.isEmpty()) return null
    return PieChart(title, slices)
}

// ---------- 渲染：流程图 ----------

@Composable
private fun FlowChartView(graph: FlowGraph, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    val fonts = LocalWriterFonts.current
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelStyle = remember(fonts, cs) {
        TextStyle(fontFamily = fonts.harmony, fontSize = 13.sp, lineHeight = 18.sp, color = cs.onSurface)
    }
    val edgeLabelStyle = remember(fonts, cs) {
        TextStyle(fontFamily = fonts.harmony, fontSize = 11.sp, lineHeight = 15.sp, color = cs.onSurfaceVariant)
    }

    val layout = remember(graph, labelStyle, cs) {
        val maxLabelWidth = with(density) { 180.dp.roundToPx() }
        val padH = with(density) { 16.dp.roundToPx() }
        val padV = with(density) { 10.dp.roundToPx() }
        val minW = with(density) { 64.dp.roundToPx() }
        val minH = with(density) { 40.dp.roundToPx() }
        val layerGap = with(density) { 46.dp.roundToPx() }
        val nodeGap = with(density) { 20.dp.roundToPx() }

        val measured = graph.nodes.associate { node ->
            val result = measurer.measure(AnnotatedString(node.label), labelStyle, constraints = Constraints(maxWidth = maxLabelWidth))
            node.id to Triple(result, max(minW, result.size.width + padH * 2), max(minH, result.size.height + padV * 2))
        }
        val layers = HashMap<String, Int>()
        graph.nodes.forEach { layers[it.id] = 0 }
        val orderedEdges = graph.edges.filter { it.from in layers && it.to in layers }
        repeat(graph.nodes.size) {
            var changed = false
            for (edge in orderedEdges) {
                val next = (layers.getValue(edge.from) + 1).coerceAtMost(graph.nodes.size)
                if (next > layers.getValue(edge.to)) {
                    layers[edge.to] = next
                    changed = true
                }
            }
            if (!changed) return@repeat
        }
        val layerCount = (layers.values.maxOrNull() ?: 0) + 1
        val byLayer = List(layerCount) { layer -> graph.nodes.filter { layers[it.id] == layer } }

        val positions = HashMap<String, FloatArray>()
        var totalWidth = 0f
        var totalHeight = 0f
        if (!graph.leftToRight) {
            val rowWidths = byLayer.map { row ->
                row.sumOf { measured.getValue(it.id).let { m -> m.second.toFloat() } } + nodeGap * (row.size - 1).coerceAtLeast(0)
            }
            totalWidth = rowWidths.maxOrNull() ?: 0f
            var y = 0f
            for ((layer, row) in byLayer.withIndex()) {
                val rowWidth = rowWidths[layer]
                var x = (totalWidth - rowWidth) / 2f
                val rowHeight = row.maxOfOrNull { measured.getValue(it.id).third.toFloat() } ?: 0f
                for (node in row) {
                    val (_, w, h) = measured.getValue(node.id)
                    positions[node.id] = floatArrayOf(x, y + (rowHeight - h) / 2f, w.toFloat(), h.toFloat())
                    x += w + nodeGap
                }
                y += rowHeight + layerGap
            }
            totalHeight = (y - layerGap).coerceAtLeast(0f)
        } else {
            val columnHeights = byLayer.map { column ->
                column.sumOf { measured.getValue(it.id).let { m -> m.third.toFloat() } } + nodeGap * (column.size - 1).coerceAtLeast(0)
            }
            totalHeight = columnHeights.maxOrNull() ?: 0f
            var x = 0f
            for ((layer, column) in byLayer.withIndex()) {
                val columnHeight = columnHeights[layer]
                var y = (totalHeight - columnHeight) / 2f
                val columnWidth = column.maxOfOrNull { measured.getValue(it.id).second.toFloat() } ?: 0f
                for (node in column) {
                    val (_, w, h) = measured.getValue(node.id)
                    positions[node.id] = floatArrayOf(x + (columnWidth - w) / 2f, y, w.toFloat(), h.toFloat())
                    y += h + nodeGap
                }
                x += columnWidth + layerGap
            }
            totalWidth = (x - layerGap).coerceAtLeast(0f)
        }
        FlowLayout(measured.mapValues { it.value.first }, positions, orderedEdges, totalWidth, totalHeight)
    }

    val widthDp = with(density) { layout.width.toDp() }
    val heightDp = with(density) { layout.height.toDp() }
    val inset = 12.dp
    Box(modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(widthDp + inset * 2, heightDp + inset * 2)) {
                    val ox = inset.toPx()
                    val oy = inset.toPx()
                    val corner = 10.dp.toPx()
                    // 先画连线
                    for (edge in layout.edges) {
                        val from = layout.positions[edge.from] ?: continue
                        val to = layout.positions[edge.to] ?: continue
                        val fromLayer = layout.layerOf(edge.from)
                        val toLayer = layout.layerOf(edge.to)
                        val start: Offset
                        val end: Offset
                        if (!graph.leftToRight) {
                            val down = toLayer >= fromLayer
                            start = Offset(ox + from[0] + from[2] / 2f, oy + if (down) from[1] + from[3] else from[1])
                            end = Offset(ox + to[0] + to[2] / 2f, oy + if (down) to[1] else to[1] + to[3])
                        } else {
                            val forward = toLayer >= fromLayer
                            start = Offset(ox + if (forward) from[0] + from[2] else from[0], oy + from[1] + from[3] / 2f)
                            end = Offset(ox + if (forward) to[0] else to[0] + to[2], oy + to[1] + to[3] / 2f)
                        }
                        drawMermaidArrow(start, end, cs.outline, edge.dashed, !graph.leftToRight, graph.reverse)
                        if (!edge.label.isNullOrBlank()) {
                            val labelResult = measurer.measure(AnnotatedString(edge.label), edgeLabelStyle)
                            val mid = Offset((start.x + end.x) / 2f, (start.y + end.y) / 2f)
                            val lw = labelResult.size.width.toFloat()
                            val lh = labelResult.size.height.toFloat()
                            drawRoundRect(
                                cs.surfaceContainerLowest,
                                Offset(mid.x - lw / 2f - 4.dp.toPx(), mid.y - lh / 2f - 2.dp.toPx()),
                                Size(lw + 8.dp.toPx(), lh + 4.dp.toPx()),
                                CornerRadius(4.dp.toPx()),
                            )
                            drawText(labelResult, topLeft = Offset(mid.x - lw / 2f, mid.y - lh / 2f))
                        }
                    }
                    // 再画节点
                    for (node in graph.nodes) {
                        val rect = layout.positions[node.id] ?: continue
                        val left = ox + rect[0]
                        val top = oy + rect[1]
                        val w = rect[2]
                        val h = rect[3]
                        val shape = node.shape
                        if (shape == NodeShape.Diamond) {
                            val path = Path().apply {
                                moveTo(left + w / 2f, top)
                                lineTo(left + w, top + h / 2f)
                                lineTo(left + w / 2f, top + h)
                                lineTo(left, top + h / 2f)
                                close()
                            }
                            drawPath(path, cs.primaryContainer)
                            drawPath(path, cs.outlineVariant, style = Stroke(1.dp.toPx()))
                        } else {
                            val radius = when (shape) {
                                NodeShape.Circle -> h / 2f
                                NodeShape.Round, NodeShape.Stadium -> min(h / 2f, corner * 1.6f)
                                else -> corner
                            }
                            drawRoundRect(cs.surfaceContainerHigh, Offset(left, top), Size(w, h), CornerRadius(radius))
                            drawRoundRect(cs.outlineVariant, Offset(left, top), Size(w, h), CornerRadius(radius), style = Stroke(1.dp.toPx()))
                        }
                        val text = layout.measured[node.id]
                        if (text != null) {
                            drawText(
                                text,
                                topLeft = Offset(left + (w - text.size.width) / 2f, top + (h - text.size.height) / 2f),
                            )
                        }
                    }
                }
            }
        }
    }
}

private class FlowLayout(
    val measured: Map<String, androidx.compose.ui.text.TextLayoutResult>,
    val positions: Map<String, FloatArray>,
    val edges: List<FlowEdge>,
    val width: Float,
    val height: Float,
) {
    private val layerMap: Map<String, Int> = run {
        val result = HashMap<String, Int>()
        positions.keys.forEach { result[it] = 0 }
        repeat(positions.size + 1) {
            var changed = false
            for (edge in edges) {
                val next = (result[edge.from] ?: 0) + 1
                if (next > (result[edge.to] ?: 0)) {
                    result[edge.to] = next
                    changed = true
                }
            }
            if (!changed) return@run result
        }
        result
    }

    fun layerOf(id: String): Int = layerMap[id] ?: 0
}

private fun DrawScope.drawMermaidArrow(
    start: Offset,
    end: Offset,
    color: Color,
    dashed: Boolean,
    vertical: Boolean,
    reverse: Boolean,
) {
    val actualStart = if (reverse) end else start
    val actualEnd = if (reverse) start else end
    val path = Path().apply {
        moveTo(actualStart.x, actualStart.y)
        if (vertical) {
            val midY = (actualStart.y + actualEnd.y) / 2f
            cubicTo(actualStart.x, midY, actualEnd.x, midY, actualEnd.x, actualEnd.y)
        } else {
            val midX = (actualStart.x + actualEnd.x) / 2f
            cubicTo(midX, actualStart.y, midX, actualEnd.y, actualEnd.x, actualEnd.y)
        }
    }
    drawPath(
        path,
        color,
        style = Stroke(
            width = 1.6.dp.toPx(),
            pathEffect = if (dashed) androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 8f)) else null,
        ),
    )
    // 箭头
    val head = 7.dp.toPx()
    val dx = actualEnd.x - actualStart.x
    val dy = actualEnd.y - actualStart.y
    val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
    val ux = dx / len
    val uy = dy / len
    val px = -uy
    val py = ux
    val arrow = Path().apply {
        moveTo(actualEnd.x, actualEnd.y)
        lineTo(actualEnd.x - ux * head + px * head * 0.55f, actualEnd.y - uy * head + py * head * 0.55f)
        lineTo(actualEnd.x - ux * head - px * head * 0.55f, actualEnd.y - uy * head - py * head * 0.55f)
        close()
    }
    drawPath(arrow, color)
}

// ---------- 渲染：时序图 ----------

@Composable
private fun SequenceView(diagram: SequenceDiagram, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    val fonts = LocalWriterFonts.current
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val nameStyle = remember(fonts, cs) {
        TextStyle(fontFamily = fonts.harmony, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
    }
    val messageStyle = remember(fonts, cs) {
        TextStyle(fontFamily = fonts.harmony, fontSize = 12.sp, color = cs.onSurface)
    }
    val layout = remember(diagram, nameStyle, cs) {
        val colWidth = with(density) { 112.dp.roundToPx() }
        val boxHeight = with(density) { 36.dp.roundToPx() }
        val headerTop = with(density) { 6.dp.roundToPx() }
        val firstMessageY = with(density) { 78.dp.roundToPx() }
        val messageGap = with(density) { 44.dp.roundToPx() }
        val bottomPad = with(density) { 18.dp.roundToPx() }
        val index = diagram.participants.mapIndexed { i, pair -> pair.first to i }.toMap()
        val centers = diagram.participants.mapIndexed { i, pair ->
            val text = measurer.measure(AnnotatedString(pair.second), nameStyle, constraints = Constraints(maxWidth = colWidth - 16))
            i to text
        }
        val width = (colWidth * diagram.participants.size).coerceAtLeast(with(density) { 260.dp.roundToPx() })
        val height = firstMessageY + messageGap * diagram.messages.size + bottomPad
        SeqLayout(index, centers.toMap(), colWidth, boxHeight, headerTop, firstMessageY, messageGap, width, height)
    }
    val widthDp = with(density) { layout.width.toDp() }
    val heightDp = with(density) { layout.height.toDp() }
    Box(modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(widthDp, heightDp)) {
                    val n = diagram.participants.size
                    val colW = layout.colWidth.toFloat()
                    // 生命线
                    for (i in 0 until n) {
                        val cx = colW * i + colW / 2f
                        drawLine(
                            cs.outlineVariant,
                            Offset(cx, layout.boxHeight + layout.headerTop.toFloat()),
                            Offset(cx, layout.height.toFloat()),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 8f)),
                        )
                    }
                    // 参与者
                    for (i in 0 until n) {
                        val cx = colW * i + colW / 2f
                        val boxW = colW - 16.dp.toPx()
                        val left = cx - boxW / 2f
                        drawRoundRect(cs.primaryContainer, Offset(left, layout.headerTop.toFloat()), Size(boxW, layout.boxHeight.toFloat()), CornerRadius(10.dp.toPx()))
                        val text = layout.names[i]
                        if (text != null) {
                            drawText(
                                text,
                                topLeft = Offset(left + (boxW - text.size.width) / 2f, layout.headerTop + (layout.boxHeight - text.size.height) / 2f),
                            )
                        }
                    }
                    // 消息
                    diagram.messages.forEachIndexed { i, message ->
                        val from = layout.index[message.from] ?: return@forEachIndexed
                        val to = layout.index[message.to] ?: return@forEachIndexed
                        val y = layout.firstMessageY + layout.messageGap * i + layout.messageGap * 0.25f
                        val x1 = colW * from + colW / 2f
                        val x2 = colW * to + colW / 2f
                        val dir = if (x2 >= x1) 1f else -1f
                        val startX = x1 + dir * 6.dp.toPx()
                        val endX = if (from == to) x1 + 28.dp.toPx() else x2 - dir * 6.dp.toPx()
                        if (from == to) {
                            // 自己发给自己：画一个小回环
                            val path = Path().apply {
                                moveTo(x1, y)
                                lineTo(x1 + 30.dp.toPx(), y)
                                lineTo(x1 + 30.dp.toPx(), y + 16.dp.toPx())
                                lineTo(x1 + 4.dp.toPx(), y + 16.dp.toPx())
                            }
                            drawPath(
                                path,
                                cs.outline,
                                style = Stroke(
                                    1.6.dp.toPx(),
                                    pathEffect = if (message.dashed) androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 6f)) else null,
                                ),
                            )
                        } else {
                            drawLine(
                                cs.outline,
                                Offset(startX, y),
                                Offset(endX, y),
                                strokeWidth = 1.6.dp.toPx(),
                                pathEffect = if (message.dashed) androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 6f)) else null,
                            )
                            drawMermaidArrow(Offset(endX, y), Offset(endX + dir * 1f, y), cs.outline, dashed = false, vertical = false, reverse = false)
                        }
                        val label = measurer.measure(AnnotatedString(message.text), messageStyle, constraints = Constraints(maxWidth = (colW * 2.2f).toInt()))
                        val mid = if (from == to) x1 + 36.dp.toPx() else (startX + endX) / 2f
                        val lw = label.size.width.toFloat()
                        val lh = label.size.height.toFloat()
                        val left = if (from == to) mid + 6.dp.toPx() else mid - lw / 2f
                        drawRoundRect(
                            cs.surfaceContainerLowest,
                            Offset(left - 4.dp.toPx(), y - lh - 5.dp.toPx()),
                            Size(lw + 8.dp.toPx(), lh + 4.dp.toPx()),
                            CornerRadius(4.dp.toPx()),
                        )
                        drawText(label, topLeft = Offset(left, y - lh - 3.dp.toPx()))
                    }
                }
            }
        }
    }
}

private class SeqLayout(
    val index: Map<String, Int>,
    val names: Map<Int, androidx.compose.ui.text.TextLayoutResult>,
    val colWidth: Int,
    val boxHeight: Int,
    val headerTop: Int,
    val firstMessageY: Int,
    val messageGap: Int,
    val width: Int,
    val height: Int,
)

// ---------- 渲染：饼图 ----------

@Composable
private fun PieChartView(chart: PieChart, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    val fonts = LocalWriterFonts.current
    val palette = listOf(cs.primary, cs.tertiary, cs.secondary, cs.error, cs.primary.copy(alpha = 0.65f), cs.tertiary.copy(alpha = 0.65f))
    val total = chart.slices.sumOf { it.value.toDouble() }.coerceAtLeast(0.0001)
    Column(modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!chart.title.isNullOrBlank()) {
            BasicText(
                chart.title!!,
                style = TextStyle(
                    fontFamily = fonts.harmony,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    textAlign = TextAlign.Center,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(150.dp)) {
                var startAngle = -90f
                chart.slices.forEachIndexed { index, slice ->
                    val sweep = (slice.value / total * 360.0).toFloat()
                    drawArc(
                        color = palette[index % palette.size],
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = true,
                    )
                    startAngle += sweep
                }
                drawCircle(cs.surfaceContainerLowest, radius = size.minDimension * 0.26f)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                chart.slices.forEachIndexed { index, slice ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(palette[index % palette.size]))
                        BasicText(
                            "${slice.label}  ${((slice.value / total) * 100).toInt()}%",
                            style = TextStyle(fontFamily = fonts.harmony, fontSize = 12.sp, color = cs.onSurface),
                        )
                    }
                }
            }
        }
    }
}

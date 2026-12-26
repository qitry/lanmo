// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.MochiIconProvider

/**
 * Lucide 1.86 的内置列表里没有 bold，这里补上同一套 24 网格的图标。
 * 其余名称返回 null，回退到 mochi-icons 内置图标。
 */
internal val LanMoIcons = MochiIconProvider { key, filled ->
    if (key == "bold" && !filled) rememberBoldIcon() else null
}

@Composable
private fun rememberBoldIcon(): ImageVector = remember { buildBoldIcon() }

private fun buildBoldIcon(): ImageVector {
    val nodes = PathParser()
        .parsePathString("M6 12h9a4 4 0 0 1 0 8H7a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1h7a4 4 0 0 1 0 8")
        .toNodes()
    return ImageVector.Builder(
        name = "bold",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = nodes,
        fill = null,
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ).build()
}

// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser

/** 蓝墨的应用图标：蓝色渐变底上的白色羽毛笔、金色笔尖、墨迹与墨滴。 */
@Composable
internal fun LanMoLogo(modifier: Modifier = Modifier) {
    val paths = remember { LanMoLogoPaths }
    Canvas(modifier) {
        val unit = size.minDimension / 108f
        scale(unit, unit, pivot = Offset.Zero) {
            val tile = Path().apply {
                addRoundRect(RoundRect(0f, 0f, 108f, 108f, CornerRadius(24f, 24f)))
            }
            clipPath(tile) {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF60A5FA), Color(0xFF2563EB), Color(0xFF1E3A8A)),
                        start = Offset(0f, 0f),
                        end = Offset(108f, 108f),
                    ),
                    size = Size(108f, 108f),
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x8CBFDBFE), Color(0x00BFDBFE)),
                        center = Offset(108f * 0.78f, 108f * 0.18f),
                        radius = 108f * 0.55f,
                    ),
                    size = Size(108f, 108f),
                )
                drawPath(
                    paths.arc,
                    color = Color.White.copy(alpha = 0.14f),
                    style = Stroke(width = 1.2f, cap = StrokeCap.Round),
                )
                drawCircle(Color.White.copy(alpha = 0.35f), radius = 1.4f, center = Offset(20f, 40f))
                drawPath(paths.wave1, color = Color(0xFF1E3A8A).copy(alpha = 0.55f))
                drawPath(paths.wave2, color = Color(0xFF60A5FA).copy(alpha = 0.30f))
                drawPath(paths.wave3, color = Color(0xFFDBEAFE).copy(alpha = 0.14f))
                drawCircle(Color.White.copy(alpha = 0.09f), radius = 27f, center = Offset(55f, 50f))
                drawCircle(
                    Color(0xFFBFDBFE).copy(alpha = 0.22f),
                    radius = 27f,
                    center = Offset(55f, 50f),
                    style = Stroke(width = 0.8f),
                )
                drawPath(
                    paths.ink,
                    brush = Brush.linearGradient(
                        colors = listOf(Color.White, Color(0xFF7DD3FC)),
                        start = Offset(31f, 80f),
                        end = Offset(85f, 71f),
                    ),
                    style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawPath(
                    paths.inkHighlight,
                    color = Color.White.copy(alpha = 0.35f),
                    style = Stroke(width = 1f, cap = StrokeCap.Round),
                )
                drawPath(
                    paths.drop,
                    brush = Brush.linearGradient(
                        colors = listOf(Color.White, Color(0xFF93C5FD)),
                        start = Offset(88f, 60f),
                        end = Offset(88f, 80f),
                    ),
                )
                drawOval(
                    color = Color.White.copy(alpha = 0.7f),
                    topLeft = Offset(84.4f, 69f),
                    size = Size(3.6f, 6f),
                )
                withTransform({
                    translate(left = 34f, top = 74f)
                    rotate(41.5f, pivot = Offset.Zero)
                }) {
                    drawPath(
                        paths.vane,
                        brush = Brush.linearGradient(
                            colors = listOf(Color.White, Color(0xFFE0F2FE), Color(0xFFBAE6FD)),
                            start = Offset(0f, -58f),
                            end = Offset(8f, 0f),
                        ),
                    )
                    drawPath(paths.vaneShade, color = Color(0xFF93C5FD).copy(alpha = 0.28f))
                    drawPath(
                        paths.barbs,
                        color = Color(0xFF60A5FA).copy(alpha = 0.55f),
                        style = Stroke(width = 0.8f, cap = StrokeCap.Round),
                    )
                    drawPath(
                        paths.spine,
                        color = Color(0xFF1D4ED8).copy(alpha = 0.55f),
                        style = Stroke(width = 1.1f, cap = StrokeCap.Round),
                    )
                    drawPath(
                        paths.nib,
                        brush = Brush.linearGradient(
                            colors = listOf(Color(0xFFFDE68A), Color(0xFFF59E0B)),
                            start = Offset(0f, -2f),
                            end = Offset(0f, 10f),
                        ),
                    )
                    drawPath(
                        paths.nibLine,
                        color = Color(0xFFB45309).copy(alpha = 0.6f),
                        style = Stroke(width = 0.6f, cap = StrokeCap.Round),
                    )
                }
                drawPath(paths.sparkleLarge, color = Color.White.copy(alpha = 0.9f))
                drawPath(paths.sparkleSmall, color = Color(0xFFBAE6FD).copy(alpha = 0.9f))
                drawCircle(Color.White.copy(alpha = 0.55f), radius = 1.2f, center = Offset(29f, 34f))
                drawCircle(Color.White.copy(alpha = 0.6f), radius = 1.1f, center = Offset(78f, 25f))
            }
        }
    }
}

private fun parsePath(data: String): Path = PathParser().parsePathString(data).toPath()

private object LanMoLogoPaths {
    val arc = parsePath("M8 34 C 26 12, 52 10, 74 20")
    val wave1 = parsePath("M-6 86 C 18 72, 38 96, 62 84 C 82 74, 96 82, 114 72 L114 112 L-6 112 Z")
    val wave2 = parsePath("M-6 95 C 20 84, 42 102, 68 91 C 86 83, 100 89, 114 83 L114 112 L-6 112 Z")
    val wave3 = parsePath("M-6 102 C 22 95, 46 106, 72 99 C 90 94, 102 98, 114 95 L114 112 L-6 112 Z")
    val ink = parsePath("M31 80 C 40 90, 55 91, 66 82 C 72 77, 79 76, 85 71")
    val inkHighlight = parsePath("M38 84 C 47 90, 59 89, 68 81 C 72 77, 78 75, 82 73")
    val drop = parsePath("M88 60 C 92 66, 95 69, 95 73 A 7 7 0 1 1 81 73 C 81 69, 84 66, 88 60 Z")
    val vane = parsePath(
        "M0 -58 C 11 -46, 14 -33, 12 -24 L 6.5 -27.5 L 10.5 -18.5 C 8.5 -11, 4 -5, 1.5 -2 L 0 -2 " +
            "C -6 -8, -11 -18, -11.5 -27 L -6.5 -24 L -11.5 -35 C -9 -46, -3 -54, 0 -58 Z",
    )
    val vaneShade = parsePath("M0 -57 C 8 -46, 11 -35, 10 -26 C 7 -18, 4 -9, 1 -3 Z")
    val barbs = parsePath(
        "M0 -46 L -7.5 -50 M0 -46 L 8.5 -51 " +
            "M0 -37 L -8 -41 M0 -37 L 9 -42 " +
            "M0 -28 L -6.5 -31 M0 -28 L 8 -33 " +
            "M0 -19 L -5.5 -22 M0 -19 L 6.5 -23 " +
            "M0 -11 L -4 -13.5 M0 -11 L 4.5 -14.5",
    )
    val spine = parsePath("M0 -56 L 0 -2")
    val nib = parsePath("M-1.8 -2 L 1.8 -2 L 0 10 Z")
    val nibLine = parsePath("M0 -1 L 0 6")
    val sparkleLarge = parsePath("M22 24 L 23.1 27.4 L 26.5 28.5 L 23.1 29.6 L 22 33 L 20.9 29.6 L 17.5 28.5 L 20.9 27.4 Z")
    val sparkleSmall = parsePath("M84 34 L 84.8 36.5 L 87.3 37.3 L 84.8 38.1 L 84 40.6 L 83.2 38.1 L 80.7 37.3 L 83.2 36.5 Z")
}

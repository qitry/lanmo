// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.awt.Dimension

fun main() = application {
    val state = rememberWindowState(size = DpSize(1180.dp, 800.dp))
    Window(
        onCloseRequest = ::exitApplication,
        state = state,
        title = "蓝墨",
    ) {
        window.minimumSize = Dimension(360, 520)
        LanMoApp()
    }
}

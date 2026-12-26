// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import kotlinx.browser.document
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import ui.feice.mochi.icons.MochiLucide
import ui.feice.mochi.platform.MochiViewport
import ui.feice.mochi.platform.loadWebResource
import ui.feice.mochi.platform.preloadWebResources

/** 绘制前要准备好的图标表与字体。 */
private val startupResources = listOf(
    "mochi-icons/lucide.txt",
    "mochi-icons/lucide-index.txt",
    "mochi-icons/lucide-aliases.txt",
    "mochi-icons/lucide-zh.txt",
    "files/font/noto_sans.ttf",
    "files/font/noto_serif.ttf",
    "files/font/noto_mono.otf",
    "font/noto_sans_common.ttf",
)

fun main() {
    MainScope().launch {
        preloadWebResources(startupResources)
        MochiLucide.preload()
        MochiViewport("lanmo") {
            LoadCommonHanzi()
            LanMoApp()
        }
        document.getElementById("loading")?.remove()
    }
}

/** 自带字体只收了界面用到的字，其余常用字在界面出现后补载，访客输入的内容才不会显示成空白。 */
@Composable
private fun LoadCommonHanzi() {
    val resolver = LocalFontFamilyResolver.current
    LaunchedEffect(resolver) {
        val bytes = loadWebResource("font/noto_sans_common.ttf")
        resolver.preload(FontFamily(Font(identity = "noto_sans_common", getData = { bytes })))
    }
}

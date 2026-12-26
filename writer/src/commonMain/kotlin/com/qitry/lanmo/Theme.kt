// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import ui.feice.mochi.theme.ColorSchemeMode
import ui.feice.mochi.theme.MochiTextStyles
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.PaletteStyle
import ui.feice.mochi.theme.ThemeController
import ui.feice.mochi.theme.defaultTextStyles

/** 蓝墨的种子色：默认用静态蓝色生成蓝白配色，不读取系统壁纸色。 */
internal val LanMoBlue = Color(0xFF2563EB)

internal const val LanMoVersion = "1.0.0"

/**
 * 应用字阶：大标题和阅读标题用衬线，界面文字用无衬线。
 * 桌面端与网页端自带 Noto 字体，安卓端使用系统字体。
 */
internal fun lanMoTextStyles(): MochiTextStyles = with(defaultTextStyles()) {
    copy(
        displayLarge = displayLarge.copy(fontFamily = writerSerif),
        displayMedium = displayMedium.copy(fontFamily = writerSerif),
        displaySmall = displaySmall.copy(fontFamily = writerSerif),
        headlineLarge = headlineLarge.copy(fontFamily = writerSerif),
        headlineMedium = headlineMedium.copy(fontFamily = writerSerif),
        headlineSmall = headlineSmall.copy(fontFamily = writerSerif),
        titleLarge = titleLarge.copy(fontFamily = writerSerif),
        largeTitle = largeTitle.copy(fontFamily = writerSerif),
        titleMedium = titleMedium.copy(fontFamily = writerSans),
        titleSmall = titleSmall.copy(fontFamily = writerSans),
        bodyLarge = bodyLarge.copy(fontFamily = writerSans),
        bodyMedium = bodyMedium.copy(fontFamily = writerSans),
        bodySmall = bodySmall.copy(fontFamily = writerSans),
        labelLarge = labelLarge.copy(fontFamily = writerSans),
        labelMedium = labelMedium.copy(fontFamily = writerSans),
        labelSmall = labelSmall.copy(fontFamily = writerSans),
        navTitle = navTitle.copy(fontFamily = writerSans),
        body = body.copy(fontFamily = writerSans),
        subhead = subhead.copy(fontFamily = writerSans),
        footnote = footnote.copy(fontFamily = writerSans),
    )
}

@Composable
internal fun LanMoTheme(settings: WriterSettings, content: @Composable () -> Unit) {
    val controller = remember {
        ThemeController(
            colorSchemeMode = settings.colorSchemeMode(),
            keyColor = LanMoBlue,
            paletteStyle = PaletteStyle.TonalSpot,
        )
    }
    LaunchedEffect(settings.appearance, settings.monet) {
        controller.colorSchemeMode = settings.colorSchemeMode()
    }
    val textStyles = remember { lanMoTextStyles() }
    MochiTheme(controller = controller, textStyles = textStyles, content = content)
}

internal fun WriterSettings.colorSchemeMode(): ColorSchemeMode {
    val useMonet = monet && supportsWallpaperColors
    return when (appearance) {
        Appearance.Light -> if (useMonet) ColorSchemeMode.MonetLight else ColorSchemeMode.Light
        Appearance.Dark -> if (useMonet) ColorSchemeMode.MonetDark else ColorSchemeMode.Dark
        Appearance.System -> if (useMonet) ColorSchemeMode.MonetSystem else ColorSchemeMode.System
    }
}

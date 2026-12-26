// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import ui.feice.mochi.ios.iosColorScheme
import ui.feice.mochi.ios.iosControlPalette
import ui.feice.mochi.nothing.nothingColorScheme
import ui.feice.mochi.nothing.nothingControlPalette
import ui.feice.mochi.theme.ColorSchemeMode
import ui.feice.mochi.theme.LocalMochiControlPalette
import ui.feice.mochi.theme.MochiColorScheme
import ui.feice.mochi.theme.MochiControlPalette
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassDefaults
import ui.feice.mochi.theme.MochiGlassStyle
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiScrollEdge
import ui.feice.mochi.theme.MochiTextStyles
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiTopBarStyle
import ui.feice.mochi.theme.PaletteStyle
import ui.feice.mochi.theme.ThemeController
import ui.feice.mochi.theme.animateMochiColorScheme
import ui.feice.mochi.theme.defaultTextStyles
import ui.feice.mochi.theme.isDark
import ui.feice.mochi.theme.mochiGlassMaterials

/** 蓝墨的默认种子色：静态蓝色生成蓝白配色，不读取系统壁纸色。 */
internal val LanMoBlue = Color(DefaultKeyColorArgb)

internal const val LanMoVersion = "1.0.0"

/**
 * 应用字阶：大标题和阅读标题默认用衬线，界面文字用无衬线。
 * 桌面端与网页端自带 Noto 字体，安卓端使用系统字体。
 */
internal fun lanMoTextStyles(serifTitles: Boolean): MochiTextStyles = with(defaultTextStyles()) {
    val display = if (serifTitles) writerSerif else writerSans
    copy(
        displayLarge = displayLarge.copy(fontFamily = display),
        displayMedium = displayMedium.copy(fontFamily = display),
        displaySmall = displaySmall.copy(fontFamily = display),
        headlineLarge = headlineLarge.copy(fontFamily = display),
        headlineMedium = headlineMedium.copy(fontFamily = display),
        headlineSmall = headlineSmall.copy(fontFamily = display),
        titleLarge = titleLarge.copy(fontFamily = display),
        largeTitle = largeTitle.copy(fontFamily = display),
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
    val systemDark = isSystemInDarkTheme()
    val controller = remember {
        ThemeController(
            colorSchemeMode = settings.colorSchemeMode(),
            keyColor = settings.keyColor,
            paletteStyle = settings.palette.toPaletteStyle(),
            contrastLevel = settings.contrastLevel.toDouble(),
            pureBlackDark = settings.pureBlackDark,
        )
    }
    LaunchedEffect(
        settings.appearance,
        settings.monet,
        settings.keyColorArgb,
        settings.palette,
        settings.contrastLevel,
        settings.pureBlackDark,
    ) {
        controller.colorSchemeMode = settings.colorSchemeMode()
        controller.keyColor = settings.keyColor
        controller.paletteStyle = settings.palette.toPaletteStyle()
        controller.contrastLevel = settings.contrastLevel.toDouble()
        controller.pureBlackDark = settings.pureBlackDark
    }

    val dark = settings.effectiveDark(systemDark)
    val baseColors: MochiColorScheme = when {
        settings.themeStyle == ThemeStyle.Ios -> iosColorScheme(dark, pureBlackDark = settings.pureBlackDark)
        settings.nothingPalette -> nothingColorScheme(dark, pureBlackDark = settings.pureBlackDark)
        else -> controller.colorScheme(dark, pureBlackDark = settings.pureBlackDark)
    }
    val colors = animateMochiColorScheme(baseColors)
    val controlPalette: MochiControlPalette? = remember(settings.themeStyle, settings.nothingPalette, dark) {
        when {
            settings.themeStyle == ThemeStyle.Ios -> iosControlPalette(dark)
            settings.nothingPalette -> nothingControlPalette(dark)
            else -> null
        }
    }
    val textStyles = remember(settings.serifTitles) { lanMoTextStyles(settings.serifTitles) }
    val materials = remember(settings.glass, settings.frostedGlass, settings.topBarEdge) {
        val edge = MochiScrollEdge.of(settings.topBarEdge.toTopBarStyle())
        if (!settings.glass) {
            MochiMaterials(scrollEdge = edge)
        } else {
            val glass = if (settings.frostedGlass) {
                MochiGlass(style = MochiGlassStyle.Frosted)
            } else {
                MochiGlassDefaults.Regular
            }
            mochiGlassMaterials(glass, scrollEdge = edge)
        }
    }
    CompositionLocalProvider(LocalMochiControlPalette provides controlPalette) {
        MochiTheme(
            colors = colors,
            textStyles = textStyles,
            materials = materials,
            content = content,
        )
    }
}

internal fun WriterSettings.colorSchemeMode(): ColorSchemeMode {
    val useMonet = monet && supportsWallpaperColors
    return when (appearance) {
        Appearance.Light -> if (useMonet) ColorSchemeMode.MonetLight else ColorSchemeMode.Light
        Appearance.Dark -> if (useMonet) ColorSchemeMode.MonetDark else ColorSchemeMode.Dark
        Appearance.System -> if (useMonet) ColorSchemeMode.MonetSystem else ColorSchemeMode.System
    }
}

internal fun WriterSettings.effectiveDark(systemDark: Boolean): Boolean =
    if (themeStyle == ThemeStyle.Ios) {
        when (appearance) {
            Appearance.Light -> false
            Appearance.Dark -> true
            Appearance.System -> systemDark
        }
    } else {
        colorSchemeMode().isDark(systemDark)
    }

internal fun PaletteChoice.toPaletteStyle(): PaletteStyle = when (this) {
    PaletteChoice.Tonal -> PaletteStyle.TonalSpot
    PaletteChoice.Expressive -> PaletteStyle.Expressive
    PaletteChoice.Vibrant -> PaletteStyle.Vibrant
    PaletteChoice.Neutral -> PaletteStyle.Neutral
    PaletteChoice.Content -> PaletteStyle.Content
    PaletteChoice.Fidelity -> PaletteStyle.Fidelity
}

internal fun TopBarEdge.toTopBarStyle(): MochiTopBarStyle = when (this) {
    TopBarEdge.Frosted -> MochiTopBarStyle.Frosted
    TopBarEdge.GradientBlur -> MochiTopBarStyle.GradientBlur
    TopBarEdge.SolidFade -> MochiTopBarStyle.SolidFade
    TopBarEdge.TranslucentFade -> MochiTopBarStyle.TranslucentFade
}

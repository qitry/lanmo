// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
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
import ui.feice.mochi.theme.MochiGraphics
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

internal const val LanMoVersion = "1.3.1"

/**
 * 应用字阶：界面文字统一使用用户选择的界面字体，默认是鸿蒙黑体。
 */
internal fun lanMoTextStyles(fonts: WriterFonts, choice: FontChoice): MochiTextStyles = with(defaultTextStyles()) {
    val family = fonts.familyFor(choice)
    copy(
        displayLarge = displayLarge.copy(fontFamily = family),
        displayMedium = displayMedium.copy(fontFamily = family),
        displaySmall = displaySmall.copy(fontFamily = family),
        headlineLarge = headlineLarge.copy(fontFamily = family),
        headlineMedium = headlineMedium.copy(fontFamily = family),
        headlineSmall = headlineSmall.copy(fontFamily = family),
        titleLarge = titleLarge.copy(fontFamily = family),
        largeTitle = largeTitle.copy(fontFamily = family),
        titleMedium = titleMedium.copy(fontFamily = family),
        titleSmall = titleSmall.copy(fontFamily = family),
        bodyLarge = bodyLarge.copy(fontFamily = family),
        bodyMedium = bodyMedium.copy(fontFamily = family),
        bodySmall = bodySmall.copy(fontFamily = family),
        labelLarge = labelLarge.copy(fontFamily = family),
        labelMedium = labelMedium.copy(fontFamily = family),
        labelSmall = labelSmall.copy(fontFamily = family),
        navTitle = navTitle.copy(fontFamily = family),
        body = body.copy(fontFamily = family),
        subhead = subhead.copy(fontFamily = family),
        footnote = footnote.copy(fontFamily = family),
    )
}

@Composable
internal fun LanMoTheme(settings: WriterSettings, content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val fonts = rememberWriterFonts()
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
    val textStyles = remember(fonts, settings.uiFontChoice) { lanMoTextStyles(fonts, settings.uiFontChoice) }
    // 模糊度滑块 0%–100%，默认 20%；20% 对应基础模糊强度，100% 时顶栏模糊为 5 倍、玻璃模糊为 2.5 倍
    val blurValue = settings.glassBlur.coerceIn(0f, 1f)
    val blurFactor = blurValue / 0.2f
    SideEffect { MochiGraphics.glassBlurScale = (blurFactor * 0.5f).coerceIn(0f, 3f) }
    val glassFallback = colors.surfaceContainerHigh
    val materials = remember(settings.glass, settings.frostedGlass, settings.topBarEdge, blurFactor, glassFallback) {
        val edge = when (settings.topBarEdge) {
            // 纯透明模糊：只要从上到下逐渐减弱的模糊，不叠加任何底色
            TopBarEdge.TransparentBlur -> MochiScrollEdge(
                blur = 20.dp * blurFactor,
                fill = 0f,
                fillDark = 0f,
                style = MochiTopBarStyle.GradientBlur,
                extent = 24.dp,
                softness = 28.dp,
                inset = 1.dp,
                softnessBottom = 28.dp,
                insetBottom = (-1).dp,
            )

            else -> MochiScrollEdge.of(settings.topBarEdge.toTopBarStyle()).let { it.copy(blur = it.blur * blurFactor) }
        }
        if (!settings.glass) {
            MochiMaterials(scrollEdge = edge)
        } else {
            val glass = if (settings.frostedGlass) {
                MochiGlass(style = MochiGlassStyle.Frosted, fallback = glassFallback)
            } else {
                MochiGlassDefaults.Regular.copy(fallback = glassFallback)
            }
            mochiGlassMaterials(glass, scrollEdge = edge)
        }
    }
    CompositionLocalProvider(
        LocalMochiControlPalette provides controlPalette,
        LocalWriterFonts provides fonts,
    ) {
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
    TopBarEdge.TransparentBlur -> MochiTopBarStyle.GradientBlur
    TopBarEdge.Frosted -> MochiTopBarStyle.Frosted
    TopBarEdge.GradientBlur -> MochiTopBarStyle.GradientBlur
    TopBarEdge.SolidFade -> MochiTopBarStyle.SolidFade
    TopBarEdge.TranslucentFade -> MochiTopBarStyle.TranslucentFade
}

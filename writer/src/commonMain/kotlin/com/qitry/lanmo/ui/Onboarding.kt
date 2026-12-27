// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.qitry.lanmo.Appearance
import com.qitry.lanmo.ThemeStyle
import com.qitry.lanmo.WriterSettings
import com.qitry.lanmo.supportsFolderMode
import com.qitry.lanmo.toPaletteStyle
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiPageControl
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiRoomAxis
import ui.feice.mochi.effect.content.MochiRoomVisibility
import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.navigation.MochiTitleBarDefaults
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.picker.MochiSeedPalette
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized

private enum class OnboardingPage(val title: String) {
    Welcome("欢迎使用蓝墨"), Folder("文稿文件夹"), Appearance("外观"), Ready("准备就绪"),
}

private val modes = persistentListOf("跟随系统", "浅色", "深色")

@Composable
internal fun OnboardingFlow(
    settings: WriterSettings,
    onUpdateSettings: ((WriterSettings) -> WriterSettings) -> Unit,
    folderName: String?,
    onPickFolder: () -> Unit,
    onFinish: () -> Unit,
    folderMode: Boolean = supportsFolderMode,
) {
    val pages = remember(folderMode) { OnboardingPage.entries.filter { folderMode || it != OnboardingPage.Folder } }
    val nav = rememberMochiNavigator(pages.first().name)
    val page = OnboardingPage.valueOf(nav.current)
    val step = pages.indexOf(page)
    val needsFolder = page == OnboardingPage.Folder && folderName == null
    val position = animateFloatAsState(
        targetValue = step.toFloat(),
        animationSpec = if (mochiReduceMotion()) snap() else MochiMotionTokens.Page,
        label = "onboardingStep",
    )

    fun select(index: Int) {
        if (nav.current != page.name || index == step) return
        when {
            index < step -> nav.popTo(index)
            needsFolder -> onPickFolder()
            index > pages.lastIndex -> onFinish()
            // 拖动页码也逐步前进，不能越过文件夹授权。
            else -> nav.push(pages[step + 1].name)
        }
    }

    Column(
        Modifier.fillMaxSize().background(MochiDefaults.groupedBackground()).navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MochiNavHost(nav, Modifier.weight(1f).fillMaxWidth(), predictiveBack = true) { route ->
            val current = OnboardingPage.valueOf(route)
            Column(Modifier.fillMaxSize().background(MochiDefaults.groupedBackground())) {
                MochiTitleBar(
                    title = "",
                    navigationIcon = {
                        if (current != OnboardingPage.Welcome) {
                            MochiBackButton(history = { OnboardingPage.valueOf(it).title }, onClick = { nav.pop() })
                        }
                    },
                    actions = {
                        if (current != OnboardingPage.Ready) {
                            MochiBarIconButton(onClick = onFinish, navId = "onboarding.skip", contentKey = "x") {
                                MochiLucideIcon("x", contentDescription = "跳过引导")
                            }
                        }
                    },
                )
                when (current) {
                    OnboardingPage.Welcome -> WelcomePage(folderMode, page == current || nav.isTransitioning)
                    OnboardingPage.Folder -> FolderPage(folderName, onPickFolder)
                    OnboardingPage.Appearance -> AppearancePage(settings, onUpdateSettings)
                    OnboardingPage.Ready -> ReadyPage(settings, folderName)
                }
            }
        }
        MochiPageControl(
            pageCount = pages.size,
            position = { position.value },
            onPageSelect = ::select,
            modifier = Modifier.height(44.dp),
        )
        MochiButton(
            onClick = { select(step + 1) },
            modifier = Modifier.padding(horizontal = MochiDefaults.PageHorizontalPadding, vertical = 12.dp).widthIn(min = 164.dp),
            minHeight = 54.dp,
        ) {
            MochiBlurText(
                text = when {
                    page == OnboardingPage.Ready -> "开始使用"
                    needsFolder -> "选择文件夹"
                    else -> "继续"
                },
                style = MochiTheme.textStyles.bodyLarge.emphasized(),
                contentAlignment = Alignment.Center,
            )
        }
    }
}

@Composable
private fun CenteredPage(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        LazyColumn(
            modifier = Modifier.widthIn(max = MochiTitleBarDefaults.MaxContentWidth).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = MochiDefaults.PageHorizontalPadding, vertical = 12.dp),
            verticalArrangement = Arrangement.Center,
            flingBehavior = MochiScrollDefaults.flingBehavior(),
        ) {
            item {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) { content() }
            }
        }
    }
}

@Composable
private fun PageHeading(title: String, detail: String? = null) {
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    Text(title, style = styles.titleLarge.emphasized().copy(textAlign = TextAlign.Center), color = colors.onSurface)
    if (detail != null) {
        Text(
            detail,
            style = styles.body.copy(textAlign = TextAlign.Center),
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp).padding(top = 10.dp),
        )
    }
}

@Composable
private fun WelcomePage(folderMode: Boolean, visible: Boolean) {
    CenteredPage {
        LanMoLogo(Modifier.size(128.dp))
        if (visible && !mochiReduceMotion()) {
            Spacer(Modifier.height(20.dp))
            HandwrittenHello(color = MochiTheme.colorScheme.primary, modifier = Modifier.fillMaxWidth().height(88.dp))
        }
        Spacer(Modifier.height(MochiDefaults.SectionSpacing))
        PageHeading(
            OnboardingPage.Welcome.title,
            if (folderMode) "文稿以 .md 文件保存在你选择的文件夹里。" else "文稿保存在本机浏览器中。",
        )
    }
}

@Composable
private fun FolderPage(folderName: String?, onPickFolder: () -> Unit, gate: Boolean = false) {
    CenteredPage {
        MochiLucideIcon("folder-open", size = 64.dp, tint = MochiTheme.colorScheme.primary)
        Spacer(Modifier.height(MochiDefaults.SectionSpacing))
        PageHeading("选择文稿文件夹", "编辑、重命名和删除会直接更改文件夹里的 .md 文件。")
        MochiRoomVisibility(visible = folderName != null, axis = MochiRoomAxis.Vertical) {
            MochiListSection(modifier = Modifier.padding(top = MochiDefaults.SectionSpacing), animateHeight = false) {
                MochiListRow(title = "当前文件夹", value = folderName, chevron = true, onClick = onPickFolder)
            }
        }
        if (gate) {
            Spacer(Modifier.height(MochiDefaults.SectionSpacing))
            MochiButton(onClick = onPickFolder) { Text("选择文件夹") }
        }
    }
}

@Composable
private fun AppearancePage(settings: WriterSettings, onUpdate: ((WriterSettings) -> WriterSettings) -> Unit) {
    CenteredPage {
        PageHeading(OnboardingPage.Appearance.title)
        Spacer(Modifier.height(MochiDefaults.SectionSpacing))
        MochiSegmentedControl(
            selectedIndex = settings.appearance.ordinal,
            onSelect = { index -> onUpdate { it.copy(appearance = Appearance.entries[index]) } },
            items = modes,
            modifier = Modifier.fillMaxWidth(),
        )
        if (settings.themeStyle == ThemeStyle.Mochi && !settings.nothingPalette) {
            Spacer(Modifier.height(MochiDefaults.SectionSpacing))
            MochiListSection(header = "主题色") {
                MochiSeedPalette(
                    selected = if (settings.monet) null else settings.keyColor,
                    onSelect = { color -> onUpdate { it.copy(keyColorArgb = color.toArgb(), monet = false) } },
                    modifier = Modifier.padding(16.dp),
                    style = settings.palette.toPaletteStyle(),
                )
            }
        }
    }
}

@Composable
private fun ReadyPage(settings: WriterSettings, folderName: String?) {
    CenteredPage {
        MochiLucideIcon("circle-check", size = 64.dp, tint = MochiTheme.colorScheme.primary)
        Spacer(Modifier.height(MochiDefaults.SectionSpacing))
        PageHeading(OnboardingPage.Ready.title)
        Spacer(Modifier.height(MochiDefaults.SectionSpacing))
        MochiListSection {
            MochiListRow(title = "存储位置", value = folderName ?: "本机浏览器")
            MochiListRow(title = "明暗模式", value = modes[settings.appearance.ordinal])
        }
    }
}

@Composable
internal fun FolderGateScreen(onPickFolder: () -> Unit) {
    Box(Modifier.fillMaxSize().background(MochiDefaults.groupedBackground()).systemBarsPadding()) {
        FolderPage(folderName = null, onPickFolder = onPickFolder, gate = true)
    }
}

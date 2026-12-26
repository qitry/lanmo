// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qitry.lanmo.Appearance
import com.qitry.lanmo.WriterSettings
import com.qitry.lanmo.supportsFolderMode
import com.qitry.lanmo.toPaletteStyle
import kotlin.math.abs
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiPageControl
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiTitleBarDefaults
import ui.feice.mochi.picker.MochiSeedPalette
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized

private enum class OnboardingPage { Welcome, Folder, Appearance, Ready }

/**
 * 首次启动的全屏引导，仿照 Mochi 示例应用的引导：顶部返回与关闭，中间分页滑动，底部页码和主按钮。
 * 客户端包含选择文件夹页，网页端跳过这一页。
 */
@Composable
internal fun OnboardingFlow(
    settings: WriterSettings,
    onUpdateSettings: ((WriterSettings) -> WriterSettings) -> Unit,
    folderName: String?,
    onPickFolder: () -> Unit,
    onFinish: () -> Unit,
) {
    val pages = remember {
        if (supportsFolderMode) {
            listOf(OnboardingPage.Welcome, OnboardingPage.Folder, OnboardingPage.Appearance, OnboardingPage.Ready)
        } else {
            listOf(OnboardingPage.Welcome, OnboardingPage.Appearance, OnboardingPage.Ready)
        }
    }
    var step by rememberSaveable { mutableIntStateOf(0) }
    val pager = remember { Animatable(0f) }
    LaunchedEffect(step) {
        pager.animateTo(step.toFloat(), spring(dampingRatio = 0.92f, stiffness = 240f))
    }
    val pageCount = pages.size
    Column(
        Modifier
            .fillMaxSize()
            .background(MochiDefaults.groupedBackground())
            .systemBarsPadding(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(MochiTitleBarDefaults.Height)
                .padding(horizontal = MochiButtonDefaults.BarHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                if (step > 0) {
                    MochiBackButton(onClick = { step-- })
                }
            }
            if (step < pageCount - 1) {
                MochiBarIconButton(onClick = onFinish) {
                    MochiLucideIcon("x", contentDescription = "跳过引导")
                }
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            val width = constraints.maxWidth.toFloat()
            for (index in pages.indices) {
                val present by remember { derivedStateOf { abs(index - pager.value) < 1.01f } }
                if (present) {
                    key(index) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val d = index - pager.value
                                    translationX = if (d >= 0f) d * width else d * width * 0.3f
                                    val s = if (d < 0f) 1f + d * 0.05f else 1f
                                    scaleX = s
                                    scaleY = s
                                    alpha = if (d >= 0f) 1f else (1f + d).coerceIn(0f, 1f)
                                },
                        ) {
                            when (pages[index]) {
                                OnboardingPage.Welcome -> WelcomePage()
                                OnboardingPage.Folder -> FolderPage(folderName, onPickFolder)
                                OnboardingPage.Appearance -> AppearancePage(settings, onUpdateSettings)
                                OnboardingPage.Ready -> ReadyPage(settings, folderName)
                            }
                        }
                    }
                }
            }
        }
        MochiPageControl(
            pageCount = pageCount,
            position = { pager.value },
            onPageSelect = { step = it },
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Spacer(Modifier.height(12.dp))
        MochiButton(
            onClick = {
                when {
                    step < pageCount - 1 && pages[step] == OnboardingPage.Folder && folderName == null -> onPickFolder()
                    step < pageCount - 1 -> step++
                    else -> onFinish()
                }
            },
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(horizontal = 24.dp),
            minHeight = 54.dp,
        ) {
            MochiBlurText(
                text = when {
                    step == pageCount - 1 -> "开始使用"
                    pages[step] == OnboardingPage.Folder && folderName == null -> "选择文件夹"
                    else -> "继续"
                },
                style = MochiTheme.textStyles.bodyLarge.emphasized(),
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun PageColumn(content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(scroll, flingBehavior = MochiScrollDefaults.flingBehavior())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

@Composable
private fun CenteredPage(content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll, flingBehavior = MochiScrollDefaults.flingBehavior())
                .heightIn(min = maxHeight)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            content = content,
        )
    }
}

@Composable
private fun WelcomePage() {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    CenteredPage {
        Box(
            Modifier.size(112.dp).clip(MochiRoundedRectangle(28.dp)).background(cs.primary),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "墨",
                style = ts.largeTitle.copy(fontSize = 58.sp, lineHeight = 64.sp),
                color = cs.onPrimary,
            )
        }
        Spacer(Modifier.height(28.dp))
        Text("欢迎使用蓝墨", style = ts.largeTitle, color = cs.onSurface)
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (supportsFolderMode) {
                "本地 Markdown 写作。\n文稿以 .md 文件保存在你选择的文件夹里。"
            } else {
                "浏览器里的 Markdown 写作。\n文稿保存在本机浏览器中。"
            },
            style = ts.bodyLarge.copy(textAlign = TextAlign.Center),
            color = cs.onSurfaceVariant,
        )
        Spacer(Modifier.height(28.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FeatureLine("pencil", "Markdown 编辑与实时预览")
            FeatureLine("code", "代码块高亮与一键复制")
            FeatureLine("archive", "一键备份全部文稿")
        }
    }
}

@Composable
private fun FeatureLine(icon: String, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MochiLucideIcon(icon, size = 20.dp, tint = MochiTheme.colorScheme.primary)
        Text(text, style = MochiTheme.textStyles.body, color = MochiTheme.colorScheme.onSurface)
    }
}

@Composable
private fun FolderPage(folderName: String?, onPickFolder: () -> Unit) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    PageColumn {
        Spacer(Modifier.height(20.dp))
        Box(
            Modifier.size(88.dp).clip(MochiRoundedRectangle(24.dp)).background(cs.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            MochiLucideIcon("folder-open", size = 40.dp, tint = cs.onPrimaryContainer)
        }
        Spacer(Modifier.height(24.dp))
        Text("选择文稿文件夹", style = ts.titleLarge.emphasized().copy(textAlign = TextAlign.Center), color = cs.onSurface)
        Spacer(Modifier.height(8.dp))
        Text(
            text = "蓝墨会列出文件夹里的 .md 文件。之后新建、编辑、重命名和删除都在这个文件夹里完成。",
            style = ts.bodyLarge.copy(textAlign = TextAlign.Center),
            color = cs.onSurfaceVariant,
        )
        Spacer(Modifier.height(28.dp))
        MochiListSection(header = if (folderName != null) "已选择" else null) {
            if (folderName != null) {
                MochiListRow(
                    title = folderName,
                    leading = { MochiLucideIcon("folder-open") },
                    value = "可读写",
                )
                MochiListRow(title = "重新选择文件夹", onClick = onPickFolder, chevron = true)
            } else {
                MochiListRow(
                    title = "选择文件夹",
                    onClick = onPickFolder,
                    chevron = true,
                    leading = { MochiLucideIcon("folder-open") },
                )
            }
        }
        Text(
            text = "文件夹里还没有文稿时，进入后点右上角的新建按钮。",
            style = ts.footnote.copy(textAlign = TextAlign.Center),
            color = cs.onSurfaceVariant,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}

@Composable
private fun AppearancePage(
    settings: WriterSettings,
    onUpdate: ((WriterSettings) -> WriterSettings) -> Unit,
) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val modes = remember { persistentListOf("跟随系统", "浅色", "深色") }
    PageColumn {
        Spacer(Modifier.height(12.dp))
        Text("外观", style = ts.largeTitle, color = cs.onSurface)
        Spacer(Modifier.height(6.dp))
        Text(
            text = "选择明暗和主题色，之后可以在设置里修改。",
            style = ts.bodyLarge.copy(textAlign = TextAlign.Center),
            color = cs.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        MochiSegmentedControl(
            selectedIndex = settings.appearance.ordinal,
            onSelect = { index ->
                onUpdate { it.copy(appearance = Appearance.entries[index], monet = false) }
            },
            items = modes,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(20.dp))
        MochiListSection(header = "主题色", footer = "选择色块会关闭壁纸取色，使用静态配色。") {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                MochiSeedPalette(
                    selected = if (settings.monet) null else settings.keyColor,
                    onSelect = { color ->
                        onUpdate { it.copy(keyColorArgb = color.toArgb(), monet = false) }
                    },
                    style = settings.palette.toPaletteStyle(),
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        MochiListSection {
            MochiListRow(
                title = "衬线体标题",
                subtitle = "标题使用衬线字体",
                trailing = {
                    MochiSwitch(
                        checked = settings.serifTitles,
                        onCheckedChange = { checked -> onUpdate { it.copy(serifTitles = checked) } },
                    )
                },
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun ReadyPage(settings: WriterSettings, folderName: String?) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    CenteredPage {
        Box(
            Modifier.size(96.dp).clip(CircleShape).background(cs.primary),
            contentAlignment = Alignment.Center,
        ) {
            MochiLucideIcon("check", size = 48.dp, tint = cs.onPrimary)
        }
        Spacer(Modifier.height(24.dp))
        Text("准备就绪", style = ts.largeTitle, color = cs.onSurface)
        Spacer(Modifier.height(10.dp))
        val modeLabel = when (settings.appearance) {
            Appearance.System -> "跟随系统"
            Appearance.Light -> "浅色"
            Appearance.Dark -> "深色"
        }
        Text(
            text = "$modeLabel，${if (settings.monet) "壁纸取色" else "自选主题色"}",
            style = ts.bodyLarge.emphasized().copy(textAlign = TextAlign.Center),
            color = cs.primary,
        )
        if (folderName != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "文稿文件夹：$folderName",
                style = ts.body.copy(textAlign = TextAlign.Center),
                color = cs.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "这些设置之后都可以在「设置」里修改。",
            style = ts.bodyMedium.copy(textAlign = TextAlign.Center),
            color = cs.onSurfaceVariant,
        )
    }
}

/** 客户端还没选择文稿文件夹时的入口页。 */
@Composable
internal fun FolderGateScreen(onPickFolder: () -> Unit) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    Box(
        Modifier
            .fillMaxSize()
            .background(MochiDefaults.groupedBackground())
            .systemBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(96.dp).clip(MochiRoundedRectangle(26.dp)).background(cs.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                MochiLucideIcon("folder-open", size = 44.dp, tint = cs.onPrimaryContainer)
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = "选择文稿文件夹",
                style = ts.largeTitle.copy(textAlign = TextAlign.Center),
                color = cs.onSurface,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "蓝墨用文件夹里的 .md 文件保存文稿，新建、编辑、重命名和删除都在这个文件夹里完成。",
                style = ts.bodyLarge.copy(textAlign = TextAlign.Center),
                color = cs.onSurfaceVariant,
            )
            Spacer(Modifier.height(28.dp))
            MochiButton(onClick = onPickFolder, minHeight = 52.dp) {
                Text("选择文件夹")
            }
        }
    }
}

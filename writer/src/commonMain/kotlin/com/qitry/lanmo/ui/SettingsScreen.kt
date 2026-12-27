// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qitry.lanmo.Appearance
import com.qitry.lanmo.DefaultToolbarActions
import com.qitry.lanmo.DocumentRepository
import com.qitry.lanmo.EditorFontSize
import com.qitry.lanmo.EditorPadding
import com.qitry.lanmo.FontChoice
import com.qitry.lanmo.LanMoVersion
import com.qitry.lanmo.LineSpacing
import com.qitry.lanmo.LocalWriterFonts
import com.qitry.lanmo.MaxToolbarActions
import com.qitry.lanmo.PaletteChoice
import com.qitry.lanmo.SettingsState
import com.qitry.lanmo.ThemeStyle
import com.qitry.lanmo.ToolbarAction
import com.qitry.lanmo.TopBarEdge
import com.qitry.lanmo.WriterSettings
import com.qitry.lanmo.WritingWidth
import com.qitry.lanmo.supportsFolderMode
import com.qitry.lanmo.supportsWallpaperColors
import com.qitry.lanmo.toTopBarStyle
import com.qitry.lanmo.withDefaultTheme
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListButton
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListIconTile
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListPickerRow
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListSliderRow
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.rows
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.navigation.mochiNavSource
import ui.feice.mochi.picker.MochiSeedPalette
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

internal enum class SettingsPage(val title: String, val icon: String, val sourceKey: String? = null) {
    Editor("编辑器设置", "pen-line"),
    Toolbar("快捷栏", "panel-bottom", "settings.toolbar"),
    Theme("主题设置", "palette"),
    General("通用设置", "settings-2"),
    About("关于蓝墨", "info", "settings.about");

    val route = "settings/$name"
}

@Composable
private fun SettingsCard(page: SettingsPage, content: @Composable () -> Unit) {
    MochiListCard(
        modifier = Modifier.mochiNavSource(
            key = requireNotNull(page.sourceKey),
            cornerRadius = MochiListDefaults.SectionCorner,
            color = MochiDefaults.groupedContainer(),
        ),
        content = content,
    )
}

private val themeNames = persistentListOf("Mochi", "Nothing", "iOS")
private val WriterSettings.themeIndex: Int
    get() = when {
        themeStyle == ThemeStyle.Ios -> 2
        nothingPalette -> 1
        else -> 0
    }

@Composable
internal fun SettingsMainScreen(repository: DocumentRepository, state: SettingsState, onOpen: (SettingsPage) -> Unit) {
    val settings = state.value
    val colors = MochiTheme.colorScheme
    MochiLazyCompactTitleScaffold(title = "设置") {
        item {
            Row(
                Modifier.padding(horizontal = MochiDefaults.PageHorizontalPadding, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                LanMoLogo(Modifier.size(64.dp))
                Column {
                    Text("蓝墨", style = MochiTheme.textStyles.titleLarge, color = colors.onSurface)
                    Text("v$LanMoVersion", style = MochiTheme.textStyles.footnote, color = colors.onSurfaceVariant)
                }
            }
        }
        item {
            MochiListSection {
                DirectoryRow(SettingsPage.Editor, settings.editorFontChoice.label, colors.primary, colors.onPrimary, onOpen)
                DirectoryRow(SettingsPage.Theme, themeNames[settings.themeIndex], colors.tertiary, colors.onTertiary, onOpen)
                DirectoryRow(SettingsPage.General, "${repository.documents.size} 篇", colors.secondary, colors.onSecondary, onOpen)
            }
        }
        item(key = "about") {
            SettingsCard(SettingsPage.About) {
                DirectoryRow(SettingsPage.About, null, colors.surfaceContainerHigh, colors.onSurface, onOpen)
            }
        }
    }
}

@Composable
private fun DirectoryRow(page: SettingsPage, value: String?, background: Color, foreground: Color, onOpen: (SettingsPage) -> Unit) {
    MochiListRow(
        title = page.title,
        value = value,
        chevron = true,
        onClick = { onOpen(page) },
        leadingStyle = MochiListLeadingStyle.Tile,
        leading = {
            MochiListIconTile(containerColor = background, contentColor = foreground) {
                MochiLucideIcon(page.icon, size = 21.dp)
            }
        },
    )
}

@Composable
internal fun SettingsScreen(
    page: SettingsPage,
    repository: DocumentRepository,
    settingsState: SettingsState,
    onPickFolder: () -> Unit,
    onBackup: () -> Unit,
    onOpen: (SettingsPage) -> Unit,
    onBack: () -> Unit,
) {
    when (page) {
        SettingsPage.Theme -> ThemeSettings(settingsState, onBack)
        SettingsPage.Editor -> EditorSettings(settingsState, onBack) { onOpen(SettingsPage.Toolbar) }
        SettingsPage.Toolbar -> ToolbarSettings(settingsState, onBack)
        SettingsPage.General -> GeneralSettings(repository, settingsState, onPickFolder, onBackup, onBack)
        SettingsPage.About -> AboutScreen(onBack)
    }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    MochiListRow(
        title = title,
        onClick = { onChange(!checked) },
        trailing = { MochiSwitch(checked, onChange) },
    )
}

private val fontLabels = FontChoice.entries.map { it.label }.toImmutableList()
private val sizes = EditorFontSize.entries.map { it.label }.toImmutableList()
private val spacing = LineSpacing.entries.map { it.label }.toImmutableList()
private val margins = EditorPadding.entries.map { it.label }.toImmutableList()
private val widths = WritingWidth.entries.map { it.label }.toImmutableList()

@Composable
internal fun writingStyle(settings: WriterSettings): TextStyle {
    val fonts = LocalWriterFonts.current
    val size = settings.fontSize.sizeSp
    return MochiTheme.textStyles.body.copy(
        fontFamily = fonts.familyFor(settings.editorFontChoice),
        fontSize = size.sp,
        lineHeight = (size * settings.lineSpacing.multiplier).sp,
        letterSpacing = 0.sp,
        color = MochiTheme.colorScheme.onSurface,
    )
}

@Composable
internal fun TypographySection(state: SettingsState) {
    val s = state.value
    MochiListSection(header = "正文排版") {
        MochiListPickerRow("字体", fontLabels, s.editorFontChoice.ordinal, onSelect = { i ->
            state.update { it.copy(editorFontChoice = FontChoice.entries[i]) }
        })
        MochiListPickerRow("字号", sizes, s.fontSize.ordinal, onSelect = { i ->
            state.update { it.copy(fontSize = EditorFontSize.entries[i]) }
        })
        MochiListPickerRow("行距", spacing, s.lineSpacing.ordinal, onSelect = { i ->
            state.update { it.copy(lineSpacing = LineSpacing.entries[i]) }
        })
        MochiListPickerRow("左右留白", margins, s.editorPadding.ordinal, onSelect = { i ->
            state.update { it.copy(editorPadding = EditorPadding.entries[i]) }
        })
        MochiListPickerRow("最大栏宽", widths, s.writingWidth.ordinal, onSelect = { i ->
            state.update { it.copy(writingWidth = WritingWidth.entries[i]) }
        })
    }
}

@Composable
internal fun FocusSection(state: SettingsState) {
    val s = state.value
    MochiListSection(header = "沉浸写作") {
        SwitchRow("打开文稿时进入沉浸模式", s.startInFocus) { v -> state.update { it.copy(startInFocus = v) } }
        SwitchRow("淡化其他段落", s.focusParagraph) { v -> state.update { it.copy(focusParagraph = v) } }
        SwitchRow("保留快捷栏", s.focusKeepToolbar) { v -> state.update { it.copy(focusKeepToolbar = v) } }
    }
}

@Composable
internal fun EditingSection(state: SettingsState) {
    val s = state.value
    MochiListSection(header = "编辑与预览") {
        SwitchRow("回车续写列表", s.continueLists) { v -> state.update { it.copy(continueLists = v) } }
        SwitchRow("高亮当前行", s.highlightCurrentLine) { v -> state.update { it.copy(highlightCurrentLine = v) } }
        SwitchRow("显示行线", s.showDivider) { v -> state.update { it.copy(showDivider = v) } }
        SwitchRow("显示行号", s.showLineNumbers) { v -> state.update { it.copy(showLineNumbers = v) } }
        SwitchRow("宽屏分栏预览", s.splitPreview) { v -> state.update { it.copy(splitPreview = v) } }
        SwitchRow("预览显示字数与阅读时间", s.showWordCount) { v -> state.update { it.copy(showWordCount = v) } }
    }
}

@Composable
private fun TypographyPreview(settings: WriterSettings) {
    val preview = remember(settings.editorFontChoice, settings.fontSize, settings.lineSpacing, settings.editorPadding, settings.writingWidth) {
        settings
    }
    MochiBlurCrossfade(preview, modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) { sample ->
        val maxWidth = sample.writingWidth.maxDp?.dp ?: Dp.Infinity
        // 标题骨架已预留页边距，这里只补齐与编辑器的差值。
        val margin = (sample.editorPadding.horizontalDp.dp - MochiDefaults.PageHorizontalPadding).coerceAtLeast(0.dp)
        Box(Modifier.widthIn(max = maxWidth).fillMaxWidth().padding(horizontal = margin, vertical = 8.dp)) {
            Text(
                text = "明月几时有？把酒问青天。\n不知天上宫阙，今夕是何年。",
                style = writingStyle(sample),
                color = MochiTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun EditorSettings(state: SettingsState, onBack: () -> Unit, onToolbar: () -> Unit) {
    val s = state.value
    MochiLazyCompactTitleScaffold(title = SettingsPage.Editor.title, navigationIcon = { MochiBackButton(onClick = onBack) }) {
        item { TypographyPreview(s) }
        item { TypographySection(state) }
        item { FocusSection(state) }
        item(key = "toolbar") {
            SettingsCard(SettingsPage.Toolbar) {
                MochiListRow(
                    title = SettingsPage.Toolbar.title,
                    leading = { MochiLucideIcon(SettingsPage.Toolbar.icon) },
                    value = if (s.toolbarActions.isEmpty()) "已隐藏" else "${s.toolbarActions.size} 项",
                    chevron = true,
                    onClick = onToolbar,
                )
            }
        }
        item { EditingSection(state) }
    }
}

@Composable
private fun ToolbarSettings(state: SettingsState, onBack: () -> Unit) {
    val actions = state.value.toolbarActions
    MochiLazyCompactTitleScaffold(
        title = SettingsPage.Toolbar.title,
        navigationIcon = { MochiBackButton(onClick = onBack) },
        actions = {
            MochiCounterText(
                value = actions.size.toLong(),
                style = MochiTheme.textStyles.subhead,
                color = MochiTheme.colorScheme.onSurfaceVariant,
                format = { "$it / $MaxToolbarActions" },
            )
        },
    ) {
        item {
            MochiListSection {
                MochiListRow(
                    title = "恢复默认快捷栏",
                    enabled = actions != DefaultToolbarActions,
                    onClick = { state.update { it.copy(toolbarActions = DefaultToolbarActions) } },
                )
            }
        }
        mochiListSection(key = "tools", header = "快捷操作") {
            rows(ToolbarAction.entries, key = { it.name }) { action ->
                val checked = action in actions
                val enabled = checked || actions.size < MaxToolbarActions
                val select: (Boolean) -> Unit = { selected ->
                    state.update { current ->
                        val next = if (selected) {
                            (current.toolbarActions + action).distinct().take(MaxToolbarActions).sortedBy { it.ordinal }
                        } else {
                            current.toolbarActions - action
                        }
                        current.copy(toolbarActions = next)
                    }
                }
                MochiListRow(
                    title = action.label,
                    enabled = enabled,
                    onClick = { select(!checked) },
                    leading = { MochiLucideIcon(action.icon, size = 20.dp) },
                    trailing = { MochiSwitch(checked, enabled = enabled, onCheckedChange = select) },
                )
            }
        }
    }
}

@Composable
private fun ThemeSettings(state: SettingsState, onBack: () -> Unit) {
    val s = state.value
    var confirmGlass by rememberSaveable { mutableStateOf(false) }
    val edges = remember { TopBarEdge.entries.distinctBy { it.toTopBarStyle() } }
    val paletteNames = remember { PaletteChoice.entries.map { it.label }.toImmutableList() }
    val edgeNames = remember { edges.map { it.label }.toImmutableList() }
    MochiLazyCompactTitleScaffold(title = SettingsPage.Theme.title, navigationIcon = { MochiBackButton(onClick = onBack) }) {
        item {
            MochiListSection(header = "外观") {
                MochiListPickerRow("主题风格", themeNames, s.themeIndex, { index ->
                    state.update { it.copy(themeStyle = if (index == 2) ThemeStyle.Ios else ThemeStyle.Mochi, nothingPalette = index == 1) }
                })
                MochiListPickerRow("明暗模式", persistentListOf("跟随系统", "浅色", "深色"), s.appearance.ordinal, { i ->
                    state.update { it.copy(appearance = Appearance.entries[i]) }
                })
                SwitchRow("深色时使用纯黑背景", s.pureBlackDark) { v -> state.update { it.copy(pureBlackDark = v) } }
                MochiListPickerRow("界面字体", fontLabels, s.uiFontChoice.ordinal, { i -> state.update { it.copy(uiFontChoice = FontChoice.entries[i]) } })
            }
        }
        if (s.themeIndex == 0) {
            item(key = "palette") {
                MochiListSection(header = "主题色") {
                    if (supportsWallpaperColors) {
                        SwitchRow("从壁纸取色", s.monet) { v -> state.update { it.copy(monet = v) } }
                    }
                    if (!supportsWallpaperColors || !s.monet) {
                        MochiSeedPalette(
                            selected = s.keyColor,
                            onSelect = { color -> state.update { it.copy(keyColorArgb = color.toArgb(), monet = false) } },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                        MochiListPickerRow("取色算法", paletteNames, s.palette.ordinal, { i -> state.update { it.copy(palette = PaletteChoice.entries[i]) } })
                        MochiListSliderRow(
                            value = s.contrastLevel,
                            onValueChange = { v -> state.update { it.copy(contrastLevel = v) } },
                            title = "对比度",
                            valueText = "${(s.contrastLevel * 100).roundToInt()}%",
                            valueRange = -1f..1f,
                            origin = 0f,
                        )
                    }
                }
            }
        }
        item(key = "materials") {
            MochiListSection(header = "栏与面板") {
                SwitchRow("液态玻璃", s.glass) { checked ->
                    if (checked) confirmGlass = true else state.update { it.copy(glass = false) }
                }
                if (s.glass) {
                    MochiListPickerRow("玻璃效果", persistentListOf("折射", "毛玻璃"), if (s.frostedGlass) 1 else 0, { i ->
                        state.update { it.copy(frostedGlass = i == 1) }
                    })
                }
                MochiListPickerRow("顶栏样式", edgeNames, edges.indexOfFirst { it.toTopBarStyle() == s.topBarEdge.toTopBarStyle() }, { i ->
                    state.update { it.copy(topBarEdge = edges[i]) }
                })
                MochiListSliderRow(
                    value = s.glassBlur,
                    onValueChange = { v -> state.update { it.copy(glassBlur = v) } },
                    title = "模糊度",
                    valueText = "${(s.glassBlur * 100).roundToInt()}%",
                )
            }
        }
        item(key = "reset") {
            MochiListSection(footer = if (supportsFolderMode) null else "刷新网页后主题将恢复默认。") {
                MochiListButton("恢复默认主题", centered = true, onClick = { state.update { it.withDefaultTheme() } })
            }
        }
    }
    MochiDialog(
        visible = confirmGlass,
        onDismissRequest = { confirmGlass = false },
        title = "启用液态玻璃？",
        message = "实时折射与模糊可能增加耗电。",
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel),
            MochiDialogAction("启用", MochiDialogActionRole.Primary) { state.update { it.copy(glass = true) } },
        ),
    )
}

@Composable
private fun GeneralSettings(
    repository: DocumentRepository,
    state: SettingsState,
    onPickFolder: () -> Unit,
    onBackup: () -> Unit,
    onBack: () -> Unit,
) {
    MochiLazyCompactTitleScaffold(title = SettingsPage.General.title, navigationIcon = { MochiBackButton(onClick = onBack) }) {
        item {
            MochiListSection(header = "文稿库") {
                if (repository.isFileMode) {
                    MochiListRow("文稿文件夹", value = repository.folderName, chevron = true, onClick = onPickFolder)
                } else {
                    MochiListRow("存储位置", value = "本机浏览器")
                }
                MochiListRow("文稿数量", value = "${repository.documents.size} 篇")
                SwitchRow("首页显示摘要", state.value.showExcerpt) { v -> state.update { it.copy(showExcerpt = v) } }
            }
        }
        item {
            MochiListSection {
                MochiListRow("备份全部文稿", subtitle = if (repository.isFileMode) "保存 ZIP 到当前文件夹" else "下载 ZIP 到本机",
                    leading = { MochiLucideIcon("archive") }, onClick = onBackup)
                MochiListRow("重新打开引导", leading = { MochiLucideIcon("book-open") },
                    onClick = { state.update { it.copy(onboarded = false) } })
            }
        }
    }
}

// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qitry.lanmo.LanMoVersion
import ui.feice.mochi.basic.Text
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized

/** 关于页：排版参考 Mochi Demo App 的关于页。 */
@Composable
internal fun AboutScreen(onBack: () -> Unit) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val uriHandler = LocalUriHandler.current
    val openUrl: (String) -> Unit = { url -> runCatching { uriHandler.openUri(url) } }

    MochiCompactTitleScaffold(
        title = "关于",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        Column(
            Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LanMoLogo(Modifier.size(136.dp))
            Text(
                text = "蓝墨",
                style = ts.largeTitle,
                color = cs.onSurface,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                text = "LanMo",
                style = ts.titleMedium.emphasized(),
                color = cs.primary,
            )
            Text(
                text = "基于 Mochi Compose 的 Markdown 写作应用",
                style = ts.subhead.copy(textAlign = TextAlign.Center),
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            Box(
                Modifier
                    .padding(top = 12.dp)
                    .clip(MochiCapsule)
                    .background(cs.surfaceContainerHigh)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "v$LanMoVersion",
                    style = ts.footnote,
                    color = cs.onSurfaceVariant,
                )
            }
        }

        MochiListSection(
            header = "开发者",
            footer = "蓝墨由燕随YanSui开发维护。",
        ) {
            MochiListRow(
                title = "燕随YanSui",
                subtitle = "作者",
                leadingStyle = MochiListLeadingStyle.Tile,
                leading = {
                    Box(
                        Modifier
                            .size(MochiListDefaults.LeadingSize)
                            .clip(MochiRoundedRectangle(MochiListDefaults.LeadingCorner))
                            .background(cs.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "燕",
                            style = ts.titleMedium.emphasized(),
                            color = cs.onPrimaryContainer,
                        )
                    }
                },
            )
            AboutLinkRow("GitHub", value = "qitry", icon = "code") { openUrl("https://github.com/qitry") }
            AboutLinkRow("邮箱", value = "lyl518@outlook.com", icon = "mail") { openUrl("mailto:lyl518@outlook.com") }
            AboutLinkRow(
                title = "合作预约",
                value = null,
                subtitle = "muse-pl2d@muse.ai",
                icon = "mail",
            ) { openUrl("mailto:muse-pl2d@muse.ai") }
        }

        MochiListSection(
            header = "开放源代码",
            footer = "蓝墨基于 Apache-2.0 许可开源，完整第三方许可见仓库的 THIRD_PARTY_NOTICES.md。",
        ) {
            AboutLinkRow("蓝墨源码", value = "qitry/lanmo", subtitle = "本项目 · Apache-2.0", icon = "code") {
                openUrl("https://github.com/qitry/lanmo")
            }
            AboutSourceRow("Mochi Compose", "Apache-2.0 · 界面组件与主题")
            AboutSourceRow("JetBrains Markdown", "Apache-2.0 · GFM 解析")
            AboutSourceRow("Compose Multiplatform", "Apache-2.0 · 跨平台界面")
            AboutSourceRow("Kotlin · Coroutines · Serialization", "Apache-2.0 · 语言与基础库")
            AboutSourceRow("Lucide Icons", "ISC · 图标")
            AboutSourceRow("Noto 字体", "SIL OFL 1.1 · 衬线与等宽字体")
            AboutSourceRow("HarmonyOS Sans SC", "华为免费字体 · 默认字体")
        }

        Text(
            text = "基于 Mochi Compose，遵循 Apache-2.0 许可",
            style = ts.footnote.copy(textAlign = TextAlign.Center),
            color = cs.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
    }
}

@Composable
private fun AboutLinkRow(
    title: String,
    value: String?,
    icon: String,
    subtitle: String? = null,
    onClick: () -> Unit,
) {
    val cs = MochiTheme.colorScheme
    MochiListRow(
        title = title,
        value = value,
        subtitle = subtitle,
        onClick = onClick,
        chevron = true,
        leadingStyle = MochiListLeadingStyle.Tile,
        leading = {
            Box(
                Modifier
                    .size(MochiListDefaults.LeadingSize)
                    .clip(MochiRoundedRectangle(MochiListDefaults.LeadingCorner))
                    .background(cs.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                MochiLucideIcon(icon, size = 20.dp, tint = cs.onSurface)
            }
        },
    )
}

@Composable
private fun AboutSourceRow(title: String, subtitle: String) {
    val cs = MochiTheme.colorScheme
    MochiListRow(
        title = title,
        subtitle = subtitle,
        leadingStyle = MochiListLeadingStyle.Tile,
        leading = {
            Box(
                Modifier
                    .size(MochiListDefaults.LeadingSize)
                    .clip(MochiRoundedRectangle(MochiListDefaults.LeadingCorner))
                    .background(cs.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                MochiLucideIcon("file-text", size = 20.dp, tint = cs.onSurface)
            }
        },
    )
}

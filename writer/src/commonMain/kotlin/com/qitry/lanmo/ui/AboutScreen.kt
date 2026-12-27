// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.qitry.lanmo.LanMoVersion
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.rows
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.theme.MochiTheme

private val licenses = listOf(
    "Mochi Compose" to "Apache-2.0",
    "JetBrains Markdown" to "Apache-2.0",
    "Compose Multiplatform" to "Apache-2.0",
    "Kotlin、Coroutines 和 Serialization" to "Apache-2.0",
    "Lucide Icons" to "ISC / MIT",
    "Noto 字体" to "SIL OFL 1.1",
    "HarmonyOS Sans SC" to "华为免费字体",
)

@Composable
internal fun AboutScreen(onBack: () -> Unit) {
    val colors = MochiTheme.colorScheme
    val styles = MochiTheme.textStyles
    val uriHandler = LocalUriHandler.current
    val toast = rememberMochiToastState()
    fun open(url: String) {
        runCatching { uriHandler.openUri(url) }.onFailure { toast.show("没有可打开此链接的应用") }
    }

    MochiLazyCompactTitleScaffold(
        title = "关于蓝墨",
        navigationIcon = { MochiBackButton(onClick = onBack) },
    ) {
        item(key = "version") {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LanMoLogo(Modifier.size(112.dp))
                Text("蓝墨 LanMo", style = styles.titleLarge, color = colors.onSurface, modifier = Modifier.padding(top = 12.dp))
                Text("v$LanMoVersion", style = styles.subhead, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            }
        }
        mochiListSection(key = "developer", header = "开发者") {
            row { MochiListRow("作者", value = "燕随YanSui", leading = { MochiLucideIcon("user") }) }
            row { LinkRow("GitHub", "qitry", "code") { open("https://github.com/qitry") } }
            row { LinkRow("邮箱", "lyl518@outlook.com", "mail") { open("mailto:lyl518@outlook.com") } }
            row { LinkRow("合作预约", "muse-pl2d@muse.ai", "mail") { open("mailto:muse-pl2d@muse.ai") } }
        }
        mochiListSection(key = "project", header = "开放源代码") {
            row { LinkRow("蓝墨源码", "qitry/lanmo", "code") { open("https://github.com/qitry/lanmo") } }
            row { LinkRow("项目许可", "Apache-2.0", "file-text") { open("https://github.com/qitry/lanmo/blob/HEAD/LICENSE") } }
        }
        mochiListSection(key = "licenses", header = "第三方许可") {
            rows(licenses, key = { it.first }) { (project, license) -> MochiListRow(project, value = license) }
            row {
                LinkRow("查看完整声明", null, "external-link") {
                    open("https://github.com/qitry/lanmo/blob/HEAD/THIRD_PARTY_NOTICES.md")
                }
            }
        }
    }
    MochiToastHost(toast)
}

@Composable
private fun LinkRow(title: String, value: String?, icon: String, onClick: () -> Unit) {
    MochiListRow(
        title = title,
        value = value,
        onClick = onClick,
        chevron = true,
        leading = { MochiLucideIcon(icon) },
    )
}

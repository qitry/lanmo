// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import ui.feice.mochi.theme.MochiDefaults

/** 预热最多占用的时间。慢的设备到点就进入界面，不为预热一直等。 */
private const val WarmUpMillis = 4000L

/** 依次打开的页面，合起来用到大部分控件和着色器。 */
private val warmUpRoutes = listOf("button", "segmented", "slider", "dropdown", "list")

/**
 * 在加载画面后面先走一遍常用操作。浏览器第一次执行一段代码、编译一个着色器都要额外花时间，
 * 不预热的话，访客第一次打开页面或滚动时会明显停顿。
 */
@Composable
internal fun WarmUp(onFinished: () -> Unit) {
    val finished = rememberUpdatedState(onFinished)
    val ready = remember { CompletableDeferred<DemoNavigation>() }
    LaunchedEffect(ready) {
        val navigation = ready.await()
        // 第一帧要编译一批着色器，可能占用两秒，不算在预热时间里
        frames(4)
        withTimeoutOrNull(WarmUpMillis) {
            repeat(12) {
                wheelCanvas(if (it < 6) 120.0 else -120.0)
                frames(2)
            }
            frames(10)
            for (route in warmUpRoutes) {
                navigation.open(route, from = route)
                frames(24)
                navigation.back()
                frames(16)
            }
        }
        finished.value()
    }
    val appearance = rememberDemoAppearance()
    val layout = appearance.layoutOverride ?: detectedLayout(appearance.widthOverride ?: systemSmallestWidth())
    DemoViewport(layout, appearance.widthOverride) {
        DemoTheme(appearance) {
            CompositionLocalProvider(LocalDemoNavigationListener provides { ready.complete(it) }) {
                Box(Modifier.fillMaxSize().background(MochiDefaults.groupedBackground())) {
                    DemoApp(controller = appearance.controller, shortcutsEnabled = false)
                }
            }
        }
    }
}

private suspend fun frames(count: Int) = repeat(count) { withFrameNanos { } }

private fun wheelCanvas(deltaY: Double) {
    js(
        """{
            const find = node => {
                if (node.tagName === 'CANVAS') return node;
                for (const child of [...node.children, ...(node.shadowRoot ? node.shadowRoot.children : [])]) {
                    const canvas = find(child);
                    if (canvas) return canvas;
                }
                return null;
            };
            const canvas = find(document.getElementById('mochi'));
            if (canvas) canvas.dispatchEvent(new WheelEvent('wheel', {
                deltaY: deltaY, clientX: innerWidth * 0.6, clientY: innerHeight * 0.6, bubbles: true, cancelable: true
            }));
        }""",
    )
}

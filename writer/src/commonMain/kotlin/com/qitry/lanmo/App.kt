// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.qitry.lanmo.ui.EditorScreen
import com.qitry.lanmo.ui.HomeScreen
import kotlinx.coroutines.delay
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.theme.ProvideMochiIcons

internal const val HomeRoute = "home"
internal const val EditorRoutePrefix = "editor/"

@Composable
internal fun LanMoApp(
    store: WriterStore = rememberWriterStore(),
    platform: WriterPlatform = rememberWriterPlatform(),
    startRoute: String = HomeRoute,
) {
    val repository = remember(store) { DocumentRepository(store) }
    val settings = repository.settings
    LanMoTheme(settings) {
        ProvideMochiIcons(LanMoIcons) {
            ProvideMochiOverscroll {
                val nav = rememberMochiNavigator(startRoute)
                val toast = rememberMochiToastState()

                // 改动先在内存里生效，停手一小会儿再写盘；离开页面或应用时立即保存。
                LaunchedEffect(repository.documents) {
                    delay(350)
                    repository.persistDocuments()
                }
                LaunchedEffect(settings) {
                    delay(200)
                    repository.persistSettings()
                }
                DisposableEffect(repository) {
                    onDispose { repository.persistAll() }
                }

                MochiNavHost(nav, Modifier.fillMaxSize()) { route ->
                    val documentId = route.removePrefix(EditorRoutePrefix)
                        .takeIf { route.startsWith(EditorRoutePrefix) }
                    if (documentId == null) {
                        HomeScreen(
                            repository = repository,
                            toast = toast,
                            onOpen = { id -> nav.push(EditorRoutePrefix + id) },
                        )
                    } else {
                        EditorScreen(
                            documentId = documentId,
                            repository = repository,
                            platform = platform,
                            toast = toast,
                            onBack = { nav.pop() },
                        )
                    }
                }
                MochiToastHost(toast)
            }
        }
    }
}

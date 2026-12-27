// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.qitry.lanmo.ui.EditorScreen
import com.qitry.lanmo.ui.FolderGateScreen
import com.qitry.lanmo.ui.HomeScreen
import com.qitry.lanmo.ui.OnboardingFlow
import com.qitry.lanmo.ui.SettingsPage
import com.qitry.lanmo.ui.SettingsScreen
import kotlinx.coroutines.delay
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiPageTransition
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.theme.ProvideMochiIcons

internal const val HomeRoute = "home"
internal const val EditorRoutePrefix = "editor/"

@Composable
internal fun LanMoApp(
    store: WriterStore = rememberWriterStore(),
    platform: WriterPlatform = rememberWriterPlatform(),
    startRoute: String = HomeRoute,
    folderMode: Boolean = supportsFolderMode,
    initialFolder: FolderStore? = null,
) {
    val settingsState = remember(store) { SettingsState(store) }
    val settings = settingsState.value
    var folderStore by remember(store) {
        mutableStateOf(
            when {
                !folderMode -> null
                initialFolder != null -> initialFolder
                else -> settings.folderReference.takeIf { it.isNotBlank() }?.let(::openFolderStore)
            },
        )
    }
    val repository = remember(store, folderStore, folderMode) {
        if (folderMode && folderStore == null) null else DocumentRepository(store, if (folderMode) folderStore else null)
    }
    val toast = rememberMochiToastState()
    val pickFolder = rememberFolderPicker { reference ->
        if (!reference.isNullOrBlank()) {
            val opened = openFolderStore(reference)
            if (opened != null) {
                settingsState.update { it.copy(folderReference = opened.reference) }
                settingsState.persist()
                folderStore = opened
            } else {
                toast.show("无法打开所选文件夹")
            }
        }
    }

    LaunchedEffect(settings) {
        delay(250)
        settingsState.persist()
    }
    DisposableEffect(settingsState) {
        onDispose { settingsState.persist() }
    }
    if (repository != null) {
        DisposableEffect(repository) {
            onDispose { repository.persistAll() }
        }
    }

    fun backupAll() {
        val repo = repository ?: return
        val timestamp = nowMillis()
        val bytes = buildBackupArchive(repo, settings, timestamp)
        val fileName = backupFileName(timestampForFileName(timestamp))
        if (repo.isFileMode) {
            val ok = repo.writeBackupFile(fileName, bytes)
            toast.show(if (ok) "已备份到当前文件夹：$fileName" else "备份失败")
        } else {
            when (platform.saveBackup(fileName, bytes)) {
                ExportResult.Saved -> toast.show("已下载备份：$fileName")
                ExportResult.Cancelled -> Unit
                ExportResult.Failed -> toast.show("备份失败")
            }
        }
    }

    LanMoTheme(settings) {
        ProvideMochiIcons(LanMoIcons) {
            ProvideMochiOverscroll {
                when {
                    !settings.onboarded -> {
                        OnboardingFlow(
                            settings = settings,
                            onUpdateSettings = { transform -> settingsState.update(transform) },
                            folderName = folderStore?.displayName,
                            folderMode = folderMode,
                            onPickFolder = pickFolder,
                            onFinish = {
                                settingsState.update { it.copy(onboarded = true) }
                                settingsState.persist()
                            },
                        )
                        MochiToastHost(toast)
                    }

                    folderMode && folderStore == null -> {
                        FolderGateScreen(onPickFolder = pickFolder)
                        MochiToastHost(toast)
                    }

                    repository != null -> {
                        val nav = rememberMochiNavigator(startRoute)
                        val openSettings: (SettingsPage) -> Unit = { page ->
                            if (page.sourceKey == null) nav.push(page.route)
                            else nav.push(page.route, MochiPageTransition.MochiCardLift, from = page.sourceKey)
                        }
                        MochiNavHost(
                            nav,
                            Modifier.fillMaxSize(),
                            predictiveBack = true,
                            // 转场期间共享顶栏从各页取样，避免窗口录制结束后整页空白。静止后浮层仍取样完整窗口。
                            windowGlass = !settings.glass || !nav.isTransitioning,
                        ) { route ->
                            val page = SettingsPage.entries.firstOrNull { it.route == route }
                            if (page != null) {
                                SettingsScreen(
                                    page = page,
                                    repository = repository,
                                    settingsState = settingsState,
                                    onPickFolder = pickFolder,
                                    onBackup = ::backupAll,
                                    onOpen = openSettings,
                                    onBack = { nav.pop() },
                                )
                            } else if (route == HomeRoute) {
                                HomeScreen(
                                    repository = repository,
                                    settingsState = settingsState,
                                    toast = toast,
                                    onSettings = openSettings,
                                    onOpen = { id -> nav.push(EditorRoutePrefix + id) },
                                    onBackup = ::backupAll,
                                )
                            } else {
                                EditorScreen(
                                    documentId = route.removePrefix(EditorRoutePrefix),
                                    repository = repository,
                                    settingsState = settingsState,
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
    }
}

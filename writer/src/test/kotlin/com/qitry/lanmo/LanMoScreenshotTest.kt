// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 蓝墨主要页面的截图。CI 跑 :writer:recordRoborazziDebug 生成 PNG，
 * 用来核对配色、导航、主题设置、文件夹模式和代码高亮的排版，也顺带覆盖页面打开与按钮点击。
 * 客户端截图走文件夹模式，网页端截图走本地存储模式。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xhdpi")
class LanMoScreenshotTest {
    private companion object {
        val Options = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.005f))
    }

    @get:Rule
    val rule = createComposeRule()

    private lateinit var dispatcher: OnBackPressedDispatcher

    private fun startBack() {
        rule.runOnIdle {
            dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 320f, 0f, BackEventCompat.EDGE_LEFT))
            dispatcher.dispatchOnBackProgressed(BackEventCompat(320f, 320f, 0.6f, BackEventCompat.EDGE_LEFT))
        }
        rule.waitForIdle()
    }

    private fun capture(
        name: String,
        dark: Boolean = false,
        web: Boolean = false,
        folderMode: Boolean = !web,
        openFolder: Boolean = true,
        fixture: SeededFixture = if (web) localFixture(dark) else folderFixture(dark),
        route: (SeededFixture) -> String = { HomeRoute },
        manualClock: Boolean = false,
        configure: ((SeededFixture) -> Unit)? = null,
        interact: (SeededFixture) -> Unit = {},
    ) {
        val fixture = fixture
        configure?.invoke(fixture)
        if (manualClock) rule.mainClock.autoAdvance = false
        rule.setContent {
            dispatcher = LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
            LanMoApp(
                store = fixture.store,
                platform = FakePlatform,
                startRoute = route(fixture),
                folderMode = folderMode,
                initialFolder = if (folderMode && openFolder) fixture.folder else null,
            )
        }
        if (manualClock) {
            rule.mainClock.advanceTimeBy(3600)
            interact(fixture)
            rule.mainClock.advanceTimeBy(600)
        } else {
            rule.waitForIdle()
            interact(fixture)
            rule.waitForIdle()
            rule.mainClock.advanceTimeBy(1500)
        }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png", Options)
    }

    @Test
    fun libraryLight() {
        capture("library-light")
    }

    @Test
    fun libraryDark() {
        capture("library-dark", dark = true)
    }

    @Test
    @Config(qualifiers = "w1180dp-h800dp-mdpi")
    fun libraryWideLight() {
        capture("library-wide-light")
    }

    @Test
    fun webLibraryLight() {
        capture("web-library-light", web = true)
    }

    @Test
    fun onboardingWelcomeLight() {
        capture("onboarding-welcome-light", fixture = folderFixture(onboarded = false), manualClock = true)
    }

    @Test
    fun onboardingFolderLight() {
        capture("onboarding-folder-light", fixture = folderFixture(onboarded = false)) {
            rule.onNodeWithText("继续").performClick()
        }
    }

    @Test
    fun onboardingAppearanceLight() {
        capture("onboarding-appearance-light", fixture = folderFixture(onboarded = false)) {
            rule.onNodeWithText("继续").performClick()
            rule.waitForIdle()
            rule.onNodeWithText("继续").performClick()
        }
    }

    @Test
    fun onboardingReadyLight() {
        capture("onboarding-ready-light", fixture = folderFixture(onboarded = false)) {
            rule.onNodeWithText("继续").performClick()
            rule.waitForIdle()
            rule.onNodeWithText("继续").performClick()
            rule.waitForIdle()
            rule.onNodeWithText("继续").performClick()
        }
    }

    @Test
    fun webOnboardingWelcomeLight() {
        capture(
            "web-onboarding-welcome-light",
            web = true,
            fixture = localFixture(onboarded = false),
            manualClock = true,
        )
    }

    @Test
    fun folderGateLight() {
        capture("folder-gate-light", openFolder = false)
    }

    @Test
    fun settingsLight() {
        capture("settings-light") {
            rule.onNodeWithContentDescription("设置").performClick()
        }
    }

    @Test
    @Config(qualifiers = "w393dp-h2400dp-xhdpi")
    fun settingsTallLight() {
        capture("settings-tall-light") {
            rule.onNodeWithContentDescription("设置").performClick()
        }
    }

    @Test
    fun settingsThemeLight() {
        capture("settings-theme-light") {
            rule.onNodeWithContentDescription("设置").performClick()
            rule.waitForIdle()
            rule.onNodeWithText("主题设置").performClick()
        }
    }

    @Test
    fun settingsGeneralLight() {
        capture("settings-general-light") {
            rule.onNodeWithContentDescription("设置").performClick()
            rule.waitForIdle()
            rule.onNodeWithText("通用设置").performClick()
        }
    }

    @Test
    @Config(qualifiers = "w393dp-h2400dp-xhdpi")
    fun settingsEditorTallLight() {
        capture("settings-editor-tall-light") {
            rule.onNodeWithContentDescription("设置").performClick()
            rule.waitForIdle()
            rule.onNodeWithText("编辑器设置").performClick()
        }
    }

    @Test
    fun toolbarBackReturnsThroughEditorSettings() {
        capture("settings-toolbar-light") {
            rule.onNodeWithContentDescription("设置").performClick()
            rule.onNodeWithText("编辑器设置").performClick()
            rule.onNodeWithText("快捷栏").performScrollTo().performClick()
            rule.onNodeWithText("恢复默认快捷栏").assertExists()
        }
        startBack()
        rule.runOnIdle { dispatcher.onBackPressed() }
        rule.onNodeWithText("淡化其他段落").assertExists()
        startBack()
        rule.runOnIdle { dispatcher.onBackPressed() }
        rule.onNodeWithText("关于蓝墨").assertExists()
    }

    @Test
    fun libraryEditorBackCanCancelAndCommit() {
        capture("library-editor-return") {
            rule.onNodeWithText("周末读书笔记").performClick()
            rule.onNodeWithContentDescription("预览").assertExists()
            startBack()
        }
        rule.runOnIdle { dispatcher.dispatchOnBackCancelled() }
        rule.onNodeWithContentDescription("预览").assertExists()
        startBack()
        rule.runOnIdle { dispatcher.onBackPressed() }
        rule.onNodeWithContentDescription("新建文稿").assertExists()
        rule.onNodeWithContentDescription("预览").assertDoesNotExist()
    }

    @Test
    fun aboutLight() {
        capture("about-light") {
            rule.onNodeWithContentDescription("设置").performClick()
            rule.waitForIdle()
            rule.onNodeWithText("关于蓝墨").performClick()
        }
    }

    @Test
    fun editorLongTitleLight() {
        capture("editor-long-title-light", route = { "${EditorRoutePrefix}${it.longId}" }) {
            rule.onNodeWithContentDescription("预览").performClick()
            rule.waitForIdle()
            rule.onAllNodes(hasScrollAction())[0].performTouchInput { swipeUp() }
        }
    }

    @Test
    fun editorLineNumbersLight() {
        capture(
            "editor-line-numbers-light",
            route = { "${EditorRoutePrefix}${it.pinnedId}" },
            configure = { fixture ->
                SettingsState(fixture.store).apply {
                    update { it.copy(showLineNumbers = true, editorPadding = EditorPadding.Compact) }
                    persist()
                }
            },
        )
    }

    @Test
    fun nothingHomeLight() {
        capture(
            "nothing-home-light",
            configure = { fixture ->
                SettingsState(fixture.store).apply {
                    update { it.copy(appearance = Appearance.Light, nothingPalette = true, glass = true, onboarded = true) }
                    persist()
                }
            },
        )
    }

    @Test
    fun nothingEditorLight() {
        capture(
            "nothing-editor-light",
            route = { "${EditorRoutePrefix}${it.pinnedId}" },
            configure = { fixture ->
                SettingsState(fixture.store).apply {
                    update { it.copy(appearance = Appearance.Light, nothingPalette = true, glass = true, onboarded = true) }
                    persist()
                }
            },
        )
    }

    @Test
    fun editorRichPreviewNothingLight() {
        capture(
            "editor-rich-preview-nothing-light",
            route = { "${EditorRoutePrefix}${it.richId}" },
            configure = { fixture ->
                SettingsState(fixture.store).apply {
                    update { it.copy(appearance = Appearance.Light, nothingPalette = true, onboarded = true) }
                    persist()
                }
            },
        ) {
            rule.onNodeWithContentDescription("预览").performClick()
        }
    }

    @Test
    fun editorRichPreviewIosLight() {
        capture(
            "editor-rich-preview-ios-light",
            route = { "${EditorRoutePrefix}${it.richId}" },
            configure = { fixture ->
                SettingsState(fixture.store).apply {
                    update { it.copy(appearance = Appearance.Light, themeStyle = ThemeStyle.Ios, onboarded = true) }
                    persist()
                }
            },
        ) {
            rule.onNodeWithContentDescription("预览").performClick()
        }
    }

    @Test
    fun editorRichPreviewNothingDark() {
        capture(
            "editor-rich-preview-nothing-dark",
            dark = true,
            route = { "${EditorRoutePrefix}${it.richId}" },
            configure = { fixture ->
                SettingsState(fixture.store).apply {
                    update { it.copy(appearance = Appearance.Dark, nothingPalette = true, onboarded = true) }
                    persist()
                }
            },
        ) {
            rule.onNodeWithContentDescription("预览").performClick()
        }
    }

    @Test
    fun settingsDark() {
        capture("settings-dark", dark = true) {
            rule.onNodeWithContentDescription("设置").performClick()
        }
    }

    @Test
    fun editorEditLight() {
        capture("editor-edit-light", route = { "${EditorRoutePrefix}${it.pinnedId}" })
    }

    @Test
    fun editorEditDark() {
        capture("editor-edit-dark", dark = true, route = { "${EditorRoutePrefix}${it.pinnedId}" })
    }

    @Test
    fun focusBackCanCancelAndKeepsHistory() {
        capture("editor-focus-light", route = { "${EditorRoutePrefix}${it.pinnedId}" }) {
            rule.onNodeWithContentDescription("撤销").assertIsNotEnabled()
            rule.onNodeWithContentDescription("标题").performClick()
            rule.onNodeWithContentDescription("沉浸写作").performClick()
            rule.waitForIdle()
            rule.onNodeWithContentDescription("退出沉浸写作").assertExists()
            startBack()
            rule.runOnIdle { dispatcher.dispatchOnBackCancelled() }
            rule.onNodeWithContentDescription("退出沉浸写作").assertExists()
        }
        startBack()
        rule.runOnIdle { dispatcher.onBackPressed() }
        rule.onNodeWithContentDescription("撤销").assertIsEnabled().performClick()
        rule.onNodeWithContentDescription("重做").assertIsEnabled()
    }

    @Test
    fun previewBackRevealsEditorBeforeCommit() {
        capture("editor-preview-return", route = { "${EditorRoutePrefix}${it.codeId}" }) {
            rule.onNodeWithContentDescription("预览").performClick()
            rule.waitForIdle()
            startBack()
        }
        rule.runOnIdle { dispatcher.dispatchOnBackCancelled() }
        rule.onNodeWithContentDescription("编辑").assertExists()
        startBack()
        rule.runOnIdle { dispatcher.onBackPressed() }
        rule.onNodeWithContentDescription("预览").assertExists()
    }

    @Test
    fun editorPreviewLight() {
        capture("editor-preview-light", route = { "${EditorRoutePrefix}${it.codeId}" }) {
            rule.onNodeWithContentDescription("预览").performClick()
        }
    }

    @Test
    fun editorScrolledTitleLight() {
        capture("editor-scrolled-title-light", route = { "${EditorRoutePrefix}${it.pinnedId}" }) {
            rule.onAllNodes(hasScrollAction())[0].performTouchInput { swipeUp() }
        }
    }

    @Test
    fun editorRichScrolledLight() {
        capture("editor-rich-scrolled-light", route = { "${EditorRoutePrefix}${it.richId}" }) {
            rule.onNodeWithContentDescription("预览").performClick()
            rule.waitForIdle()
            rule.onAllNodes(hasScrollAction())[0].performTouchInput { swipeUp() }
        }
    }

    @Test
    fun editorRichPreviewLight() {
        capture("editor-rich-preview-light", route = { "${EditorRoutePrefix}${it.richId}" }) {
            rule.onNodeWithContentDescription("预览").performClick()
        }
    }

    @Test
    @Config(qualifiers = "w1180dp-h800dp-mdpi")
    fun editorSplitLight() {
        capture("editor-split-light", route = { "${EditorRoutePrefix}${it.codeId}" })
    }

    @Test
    @Config(qualifiers = "w1180dp-h800dp-mdpi")
    fun toggleSplitKeepsHistory() {
        capture("editor-wide-single", route = { "${EditorRoutePrefix}${it.pinnedId}" }) {
            rule.onNodeWithContentDescription("标题").performClick()
            rule.onNodeWithContentDescription("关闭分栏").performClick()
            rule.onNodeWithContentDescription("分栏预览").assertExists()
        }
        rule.onNodeWithContentDescription("撤销").assertIsEnabled().performClick()
        rule.onNodeWithContentDescription("分栏预览").performClick()
        rule.onNodeWithContentDescription("重做").assertIsEnabled()
    }

    @Test
    @Config(qualifiers = "w1180dp-h800dp-mdpi")
    fun editorSplitDark() {
        capture("editor-split-dark", dark = true, route = { "${EditorRoutePrefix}${it.pinnedId}" })
    }
}

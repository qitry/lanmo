// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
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
 * 用来核对蓝白配色、编辑器和预览的排版，也顺带覆盖页面打开与按钮点击。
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

    private fun capture(
        name: String,
        dark: Boolean = false,
        route: (SeededFixture) -> String = { HomeRoute },
        interact: (SeededFixture) -> Unit = {},
    ) {
        val fixture = seededFixture(dark)
        rule.setContent {
            LanMoApp(
                store = fixture.store,
                platform = FakePlatform,
                startRoute = route(fixture),
            )
        }
        rule.waitForIdle()
        interact(fixture)
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1200)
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
    fun settingsLight() {
        capture("settings-light") {
            rule.onNodeWithText("设置").performClick()
        }
    }

    @Test
    fun settingsDark() {
        capture("settings-dark", dark = true) {
            rule.onNodeWithText("设置").performClick()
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
    fun editorPreviewLight() {
        capture("editor-preview-light", route = { "${EditorRoutePrefix}${it.welcomeId}" }) {
            rule.onNodeWithContentDescription("预览").performClick()
        }
    }

    @Test
    @Config(qualifiers = "w1180dp-h800dp-mdpi")
    fun editorSplitLight() {
        capture("editor-split-light", route = { "${EditorRoutePrefix}${it.welcomeId}" })
    }

    @Test
    @Config(qualifiers = "w1180dp-h800dp-mdpi")
    fun editorSplitDark() {
        capture("editor-split-dark", dark = true, route = { "${EditorRoutePrefix}${it.pinnedId}" })
    }

    @Test
    @Config(qualifiers = "w1180dp-h800dp-mdpi")
    fun libraryWideLight() {
        capture("library-wide-light")
    }
}

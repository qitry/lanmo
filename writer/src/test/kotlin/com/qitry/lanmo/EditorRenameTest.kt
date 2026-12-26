// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextReplacement
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 文件模式下改标题会重命名文件，但编辑器不能因此退出。 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xhdpi")
class EditorRenameTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun renamingTitleKeepsEditorOpen() {
        val fixture = folderFixture()
        val folder = fixture.folder!!
        rule.setContent {
            LanMoApp(
                store = fixture.store,
                platform = FakePlatform,
                startRoute = "${EditorRoutePrefix}${fixture.pinnedId}",
                folderMode = true,
                initialFolder = folder,
            )
        }
        rule.waitForIdle()
        rule.onAllNodes(hasSetTextAction())[0].performTextReplacement("新的标题")
        rule.mainClock.advanceTimeBy(1200)
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1200)
        rule.waitForIdle()
        // 编辑器仍在：预览按钮还在
        rule.onNodeWithContentDescription("预览").assertExists()
        // 文件已经改名，内容保留
        assertNotNull(folder.contentOf("新的标题.md"))
        assertTrue(folder.contentOf("新的标题.md")!!.contains("置身事内"))
    }
}

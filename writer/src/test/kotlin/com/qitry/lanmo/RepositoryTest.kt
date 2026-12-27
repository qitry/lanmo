// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import java.util.zip.ZipInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RepositoryTest {
    private var clock = 1_800_000_000_000L
    private val store = MemoryStore()

    private fun repository() = DocumentRepository(store, now = { clock })

    @Test
    fun firstRunSeedsWelcomeDocumentAndDefaultsToBlueWhiteTheme() {
        val repo = repository()
        assertEquals(1, repo.documents.size)
        assertEquals("欢迎使用蓝墨", repo.documents.first().title)
        val settings = SettingsState(store).value
        assertEquals(Appearance.System, settings.appearance)
        assertFalse(settings.monet)
        assertEquals(ThemeStyle.Mochi, settings.themeStyle)
        assertEquals(PaletteChoice.Tonal, settings.palette)
        assertEquals(DefaultKeyColorArgb, settings.keyColorArgb)
        assertEquals(FontChoice.Harmony, settings.uiFontChoice)
        assertEquals(FontChoice.Harmony, settings.editorFontChoice)
        assertEquals(EditorFontSize.Standard, settings.fontSize)
        assertFalse(settings.glass)
        assertEquals(0.2f, settings.glassBlur)
        assertEquals(TopBarEdge.TransparentBlur, settings.topBarEdge)
        assertEquals(DefaultToolbarActions, settings.toolbarActions)
        assertEquals(LineSpacing.Standard, settings.lineSpacing)
        assertEquals(EditorPadding.Standard, settings.editorPadding)
        assertTrue(settings.showDivider)
        assertFalse(settings.showLineNumbers)
        assertTrue(settings.showExcerpt)
        assertTrue(settings.showWordCount)
        assertFalse(settings.onboarded)
    }

    @Test
    fun writingPreferencesUpgradeAndSurviveThemeReset() {
        store.write(SettingsFile, """{"showDivider":false,"onboarded":true}""")
        val state = SettingsState(store)
        assertFalse(state.value.showDivider)
        assertFalse(state.value.startInFocus)
        assertTrue(state.value.splitPreview)
        state.update {
            it.copy(startInFocus = true, focusParagraph = false, focusKeepToolbar = true,
                splitPreview = false, writingWidth = WritingWidth.Narrow, continueLists = true, highlightCurrentLine = true)
        }
        state.persist()
        assertEquals(state.value, SettingsState(store).value.withDefaultTheme())
    }

    @Test
    fun documentsPersistAcrossReload() {
        val repo = repository()
        val created = repo.createDocument()
        assertNotNull(created)
        assertTrue(repo.updateContent(created!!.id, "新文稿", "正文"))
        repo.togglePinned(created.id)
        repo.persistAll()

        val reloaded = repository()
        val restored = reloaded.document(created.id)
        assertNotNull(restored)
        assertEquals("新文稿", restored?.title)
        assertEquals("正文", restored?.body)
        assertTrue(restored?.pinned == true)
        assertEquals(2, reloaded.documents.size)
    }

    @Test
    fun duplicateInsertsCopyAfterSource() {
        val repo = repository()
        val welcome = repo.documents.first()
        val copy = repo.duplicate(welcome.id)
        assertNotNull(copy)
        assertTrue(copy!!.id != welcome.id)
        assertEquals("欢迎使用蓝墨 副本", copy.title)
        assertEquals(welcome.body, copy.body)
        assertEquals(welcome.id, repo.documents[0].id)
        assertEquals(copy.id, repo.documents[1].id)
    }

    @Test
    fun deleteRemovesDocument() {
        val repo = repository()
        val welcome = repo.documents.first()
        assertTrue(repo.delete(welcome.id))
        assertNull(repo.document(welcome.id))
        assertTrue(repo.documents.isEmpty())
    }

    @Test
    fun settingsPersistAcrossReload() {
        val settings = SettingsState(store)
        settings.update {
            it.copy(
                appearance = Appearance.Dark,
                monet = true,
                fontSize = EditorFontSize.Large,
                uiFontChoice = FontChoice.Serif,
                editorFontChoice = FontChoice.Mono,
                themeStyle = ThemeStyle.Ios,
                nothingPalette = true,
                keyColorArgb = 0xFFB33A3A.toInt(),
                palette = PaletteChoice.Vibrant,
                contrastLevel = 0.4f,
                pureBlackDark = true,
                glass = true,
                frostedGlass = true,
                glassBlur = 0.6f,
                topBarEdge = TopBarEdge.GradientBlur,
                toolbarActions = listOf(ToolbarAction.Bold, ToolbarAction.Table),
                lineSpacing = LineSpacing.Relaxed,
                showExcerpt = false,
                showWordCount = false,
                onboarded = true,
                folderReference = "/tmp/notes",
            )
        }
        settings.persist()

        val reloaded = SettingsState(store).value
        assertEquals(Appearance.Dark, reloaded.appearance)
        assertTrue(reloaded.monet)
        assertEquals(EditorFontSize.Large, reloaded.fontSize)
        assertEquals(FontChoice.Serif, reloaded.uiFontChoice)
        assertEquals(FontChoice.Mono, reloaded.editorFontChoice)
        assertEquals(ThemeStyle.Ios, reloaded.themeStyle)
        assertTrue(reloaded.nothingPalette)
        assertEquals(0xFFB33A3A.toInt(), reloaded.keyColorArgb)
        assertEquals(PaletteChoice.Vibrant, reloaded.palette)
        assertEquals(0.4f, reloaded.contrastLevel)
        assertTrue(reloaded.pureBlackDark)
        assertTrue(reloaded.glass)
        assertTrue(reloaded.frostedGlass)
        assertEquals(0.6f, reloaded.glassBlur)
        assertEquals(TopBarEdge.GradientBlur, reloaded.topBarEdge)
        assertEquals(listOf(ToolbarAction.Bold, ToolbarAction.Table), reloaded.toolbarActions)
        assertEquals(LineSpacing.Relaxed, reloaded.lineSpacing)
        assertFalse(reloaded.showExcerpt)
        assertFalse(reloaded.showWordCount)
        assertTrue(reloaded.onboarded)
        assertEquals("/tmp/notes", reloaded.folderReference)
    }

    @Test
    fun webResetClearsThemeButKeepsWritingPreferences() {
        val settings = WriterSettings(
            appearance = Appearance.Dark,
            monet = true,
            themeStyle = ThemeStyle.Ios,
            nothingPalette = true,
            keyColorArgb = 0xFFB33A3A.toInt(),
            palette = PaletteChoice.Vibrant,
            contrastLevel = 0.6f,
            pureBlackDark = true,
            glass = true,
            frostedGlass = true,
            glassBlur = 0.8f,
            topBarEdge = TopBarEdge.SolidFade,
            toolbarActions = listOf(ToolbarAction.Heading, ToolbarAction.TaskList),
            lineSpacing = LineSpacing.Relaxed,
            showExcerpt = false,
            showWordCount = false,
            fontSize = EditorFontSize.ExtraLarge,
            uiFontChoice = FontChoice.Serif,
            editorFontChoice = FontChoice.Mono,
            onboarded = true,
        )
        val reset = settings.withDefaultTheme()
        assertEquals(Appearance.System, reset.appearance)
        assertFalse(reset.monet)
        assertEquals(ThemeStyle.Mochi, reset.themeStyle)
        assertFalse(reset.nothingPalette)
        assertEquals(DefaultKeyColorArgb, reset.keyColorArgb)
        assertEquals(PaletteChoice.Tonal, reset.palette)
        assertEquals(0f, reset.contrastLevel)
        assertFalse(reset.pureBlackDark)
        assertFalse(reset.glass)
        assertFalse(reset.frostedGlass)
        assertEquals(0.2f, reset.glassBlur)
        assertEquals(TopBarEdge.TransparentBlur, reset.topBarEdge)
        // 写作设置与引导状态保留
        assertEquals(EditorFontSize.ExtraLarge, reset.fontSize)
        assertEquals(FontChoice.Serif, reset.uiFontChoice)
        assertEquals(FontChoice.Mono, reset.editorFontChoice)
        assertEquals(listOf(ToolbarAction.Heading, ToolbarAction.TaskList), reset.toolbarActions)
        assertEquals(LineSpacing.Relaxed, reset.lineSpacing)
        assertFalse(reset.showExcerpt)
        assertFalse(reset.showWordCount)
        assertTrue(reset.onboarded)
    }

    @Test
    fun corruptDataFallsBackGracefully() {
        store.write(DocumentsFile, "not json")
        store.write(SettingsFile, "{broken")
        val repo = repository()
        assertTrue(repo.documents.isEmpty())
        assertEquals(WriterSettings(), SettingsState(store).value)
    }

    @Test
    fun folderModeLoadsMarkdownFilesAndEditsFiles() {
        val folder = MemoryFolderStore(clock = { clock })
        folder.create("第一篇.md", "你好")
        folder.create("图片.png", "not markdown")
        val repo = DocumentRepository(store, folder = folder, now = { clock })
        assertTrue(repo.isFileMode)
        assertEquals(listOf("第一篇"), repo.documents.map { it.title })

        assertTrue(repo.updateContent("第一篇.md", "ignored", "新的正文"))
        assertEquals("新的正文", folder.contentOf("第一篇.md"))

        val created = repo.createDocument()
        assertNotNull(created)
        assertEquals("未命名文稿", created!!.title)
        assertEquals("", folder.contentOf("未命名文稿.md"))
        val second = repo.createDocument()
        assertEquals("未命名文稿 2", second!!.title)
        assertEquals("", folder.contentOf("未命名文稿 2.md"))

        val duplicate = repo.duplicate(created.id)
        assertNotNull(duplicate)
        assertEquals("未命名文稿 副本", duplicate!!.title)
        assertEquals("", folder.contentOf("未命名文稿 副本.md"))

        assertTrue(repo.delete(created.id))
        assertNull(folder.contentOf("未命名文稿.md"))
    }

    @Test
    fun folderModeRenamesFileAndDetectsConflicts() {
        val folder = MemoryFolderStore(clock = { clock })
        folder.create("甲.md", "甲的内容")
        folder.create("乙.md", "乙的内容")
        val repo = DocumentRepository(store, folder = folder, now = { clock })

        val renamed = repo.renameDocument("甲.md", "新的甲")
        assertTrue(renamed is RenameResult.Ok)
        renamed as RenameResult.Ok
        assertEquals("新的甲.md", renamed.id)
        assertEquals("新的甲", renamed.title)
        assertNull(folder.contentOf("甲.md"))
        assertEquals("甲的内容", folder.contentOf("新的甲.md"))
        assertNotNull(repo.document("新的甲.md"))
        assertNull(repo.document("甲.md"))

        val conflict = repo.renameDocument("新的甲.md", "乙")
        assertTrue(conflict is RenameResult.Conflict)
        assertEquals("乙", (conflict as RenameResult.Conflict).title)
        assertEquals("甲的内容", folder.contentOf("新的甲.md"))

        val same = repo.renameDocument("新的甲.md", "新的甲")
        assertEquals(RenameResult.Ok("新的甲.md", "新的甲"), same)
    }

    @Test
    fun backupArchiveContainsMarkdownAndMetadata() {
        val folder = MemoryFolderStore(clock = { clock })
        folder.create("第一篇.md", "正文一")
        folder.create("第二篇.md", "正文二")
        val repo = DocumentRepository(store, folder = folder, now = { clock })

        val bytes = buildBackupArchive(repo, SettingsState(store).value, createdAt = 1_800_000_000_000L)
        val entries = readZip(bytes)
        assertTrue(entries.containsKey("第一篇.md"))
        assertTrue(entries.containsKey("第二篇.md"))
        assertTrue(entries.containsKey("lanmo-backup.json"))
        assertEquals("# 第一篇\n\n正文一", entries["第一篇.md"]?.toString(Charsets.UTF_8))
        val meta = entries["lanmo-backup.json"]?.toString(Charsets.UTF_8).orEmpty()
        assertTrue(meta.contains("\"mode\": \"folder\""))
        assertTrue(meta.contains("第一篇"))

        assertTrue(repo.writeBackupFile("蓝墨备份-test.zip", bytes))
        assertTrue(folder.backups.containsKey("蓝墨备份-test.zip"))
    }

    @Test
    fun importMarkdownAddsDocumentWithUniqueTitle() {
        val repo = repository()
        val imported = repo.importMarkdown("外部笔记.md", "导入的正文")
        assertNotNull(imported)
        assertEquals("外部笔记", imported!!.title)
        assertEquals("导入的正文", imported.body)
        assertEquals(imported.id, repo.documents.first().id)
        val second = repo.importMarkdown("外部笔记.md", "第二份")
        assertEquals("外部笔记 2", second!!.title)
        assertEquals("第二份", second.body)
    }

    @Test
    fun folderModeImportWritesMarkdownFile() {
        val folder = MemoryFolderStore(clock = { clock })
        folder.create("已有.md", "已有内容")
        val repo = DocumentRepository(store, folder = folder, now = { clock })
        val imported = repo.importMarkdown("已有.md", "导入内容")
        assertNotNull(imported)
        assertEquals("已有 2", imported!!.title)
        assertEquals("已有 2.md", imported.id)
        assertEquals("导入内容", folder.contentOf("已有 2.md"))
        assertEquals(2, repo.documents.size)
    }

    @Test
    fun localBackupArchiveUsesDocumentTitles() {
        val repo = repository()
        val doc = repo.createDocument()!!
        repo.updateContent(doc.id, "我的/文稿", "正文")
        val entries = readZip(buildBackupArchive(repo, SettingsState(store).value, createdAt = 1L))
        assertTrue(entries.containsKey("欢迎使用蓝墨.md"))
        assertTrue(entries.containsKey("我的 文稿.md"))
        val text = entries["我的 文稿.md"]?.toString(Charsets.UTF_8).orEmpty()
        assertTrue(text.startsWith("# 我的/文稿"))
        assertTrue(entries.containsKey("lanmo-backup.json"))
    }

    private fun readZip(bytes: ByteArray): Map<String, ByteArray> {
        val result = LinkedHashMap<String, ByteArray>()
        ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                result[entry.name] = zip.readBytes()
                zip.closeEntry()
            }
        }
        return result
    }
}

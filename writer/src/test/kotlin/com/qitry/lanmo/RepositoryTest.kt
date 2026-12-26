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
        assertEquals(EditorFont.Sans, settings.editorFont)
        assertEquals(EditorFontSize.Standard, settings.fontSize)
        assertTrue(settings.serifTitles)
        assertFalse(settings.glass)
        assertFalse(settings.onboarded)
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
                editorFont = EditorFont.Serif,
                themeStyle = ThemeStyle.Ios,
                nothingPalette = true,
                keyColorArgb = 0xFFB33A3A.toInt(),
                palette = PaletteChoice.Vibrant,
                contrastLevel = 0.4f,
                pureBlackDark = true,
                serifTitles = false,
                glass = true,
                frostedGlass = true,
                topBarEdge = TopBarEdge.GradientBlur,
                onboarded = true,
                folderReference = "/tmp/notes",
            )
        }
        settings.persist()

        val reloaded = SettingsState(store).value
        assertEquals(Appearance.Dark, reloaded.appearance)
        assertTrue(reloaded.monet)
        assertEquals(EditorFontSize.Large, reloaded.fontSize)
        assertEquals(EditorFont.Serif, reloaded.editorFont)
        assertEquals(ThemeStyle.Ios, reloaded.themeStyle)
        assertTrue(reloaded.nothingPalette)
        assertEquals(0xFFB33A3A.toInt(), reloaded.keyColorArgb)
        assertEquals(PaletteChoice.Vibrant, reloaded.palette)
        assertEquals(0.4f, reloaded.contrastLevel)
        assertTrue(reloaded.pureBlackDark)
        assertFalse(reloaded.serifTitles)
        assertTrue(reloaded.glass)
        assertTrue(reloaded.frostedGlass)
        assertEquals(TopBarEdge.GradientBlur, reloaded.topBarEdge)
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
            serifTitles = false,
            glass = true,
            frostedGlass = true,
            topBarEdge = TopBarEdge.SolidFade,
            fontSize = EditorFontSize.ExtraLarge,
            editorFont = EditorFont.Mono,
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
        assertTrue(reset.serifTitles)
        assertFalse(reset.glass)
        assertFalse(reset.frostedGlass)
        assertEquals(TopBarEdge.Frosted, reset.topBarEdge)
        // 写作设置与引导状态保留
        assertEquals(EditorFontSize.ExtraLarge, reset.fontSize)
        assertEquals(EditorFont.Mono, reset.editorFont)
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

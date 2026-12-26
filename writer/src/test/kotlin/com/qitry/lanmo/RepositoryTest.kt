// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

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
        assertEquals(Appearance.System, repo.settings.appearance)
        assertFalse(repo.settings.monet)
        assertEquals(EditorFont.Sans, repo.settings.editorFont)
        assertEquals(EditorFontSize.Standard, repo.settings.fontSize)
    }

    @Test
    fun documentsPersistAcrossReload() {
        val repo = repository()
        val created = repo.createDocument()
        repo.updateContent(created.id, "新文稿", "正文")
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
        repo.delete(welcome.id)
        assertNull(repo.document(welcome.id))
        assertTrue(repo.documents.isEmpty())
    }

    @Test
    fun settingsPersistAcrossReload() {
        val repo = repository()
        repo.updateSettings {
            it.copy(appearance = Appearance.Dark, monet = true, fontSize = EditorFontSize.Large, editorFont = EditorFont.Serif)
        }
        repo.persistAll()

        val reloaded = repository()
        assertEquals(Appearance.Dark, reloaded.settings.appearance)
        assertTrue(reloaded.settings.monet)
        assertEquals(EditorFontSize.Large, reloaded.settings.fontSize)
        assertEquals(EditorFont.Serif, reloaded.settings.editorFont)
    }

    @Test
    fun corruptDataFallsBackGracefully() {
        store.write(DocumentsFile, "not json")
        store.write(SettingsFile, "{broken")
        val repo = repository()
        assertTrue(repo.documents.isEmpty())
        assertEquals(WriterSettings(), repo.settings)
    }
}

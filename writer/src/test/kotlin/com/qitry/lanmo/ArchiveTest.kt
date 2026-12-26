// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

import java.util.Base64
import java.util.zip.ZipInputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchiveTest {
    @Test
    fun crc32MatchesKnownVector() {
        assertEquals(0xCBF43926L, crc32("123456789".toByteArray()))
        assertEquals(0L, crc32(ByteArray(0)))
    }

    @Test
    fun base64MatchesJdk() {
        assertEquals("", encodeBase64(ByteArray(0)))
        assertEquals("Zg==", encodeBase64("f".toByteArray()))
        assertEquals("Zm8=", encodeBase64("fo".toByteArray()))
        assertEquals("Zm9v", encodeBase64("foo".toByteArray()))
        assertEquals("Zm9vYg==", encodeBase64("foob".toByteArray()))
        assertEquals("Zm9vYmE=", encodeBase64("fooba".toByteArray()))
        assertEquals("Zm9vYmFy", encodeBase64("foobar".toByteArray()))
        val sample = ByteArray(257) { (it * 37 + 11).toByte() }
        assertEquals(Base64.getEncoder().encodeToString(sample), encodeBase64(sample))
    }

    @Test
    fun zipStoresUtf8NamesAndContents() {
        val entries = listOf(
            "中文文稿.md" to "# 标题\n\n正文".toByteArray(Charsets.UTF_8),
            "empty.md" to ByteArray(0),
            "lanmo-backup.json" to "{\"version\":1}".toByteArray(),
        )
        val zipBytes = buildZip(entries)
        val restored = LinkedHashMap<String, ByteArray>()
        ZipInputStream(zipBytes.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                restored[entry.name] = zip.readBytes()
                zip.closeEntry()
            }
        }
        assertEquals(entries.map { it.first }, restored.keys.toList())
        for ((name, data) in entries) {
            assertArrayEquals(data, restored[name])
        }
    }

    @Test
    fun fileNamesAreSanitizedAndDeduplicated() {
        assertEquals("未命名文稿", sanitizeTitleForFileName("   "))
        assertEquals("我的 文稿 1", sanitizeTitleForFileName("我的/文稿: 1?"))
        assertEquals("我的 文稿.md", markdownFileName("我的/文稿"))
        assertEquals("周末读书笔记", titleFromFileName("周末读书笔记.md"))
        assertEquals("周末读书笔记", titleFromFileName("周末读书笔记.MD"))
        assertEquals("未命名文稿", titleFromFileName(".md"))
        assertEquals("笔记", uniqueTitle("笔记", emptySet()))
        assertEquals("笔记 2", uniqueTitle("笔记", setOf("笔记")))
        assertEquals("笔记 4", uniqueTitle("笔记", setOf("笔记", "笔记 2", "笔记 3")))
        assertEquals("蓝墨备份-20261226-083000.zip", backupFileName("20261226-083000"))
        assertTrue(exportFileName("标题").endsWith(".md"))
    }
}

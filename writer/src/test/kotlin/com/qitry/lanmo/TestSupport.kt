// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

internal class MemoryStore : WriterStore {
    val values = HashMap<String, String>()
    override fun read(name: String): String? = values[name]
    override fun write(name: String, value: String) {
        values[name] = value
    }
}

internal object FakePlatform : WriterPlatform {
    override val versionName: String = LanMoVersion
    override fun copyText(text: String): Boolean = true
    override fun exportMarkdown(fileName: String, content: String): ExportResult = ExportResult.Saved
}

internal class SeededFixture(
    val store: MemoryStore,
    val welcomeId: String,
    val pinnedId: String,
    val thirdId: String,
)

/** 三篇文稿：一篇置顶的读书笔记、一篇写作计划和首次启动的欢迎文稿。 */
internal fun seededFixture(dark: Boolean = false): SeededFixture {
    val store = MemoryStore()
    var clock = 1_800_000_000_000L
    val repo = DocumentRepository(store, now = { clock })
    val welcome = repo.documents.first()

    clock += 60_000
    val pinned = repo.createDocument()
    repo.updateContent(
        pinned.id,
        "周末读书笔记",
        """
            ## 《置身事内》

            - 地方政府与经济发展
            - 土地财政的来龙去脉

            > 理解现实，才能更好地选择。

            ### 摘录

            1. 制度决定行为
            2. 激励影响选择
        """.trimIndent(),
    )

    clock += 60_000
    val third = repo.createDocument()
    repo.updateContent(
        third.id,
        "写作计划",
        "这个月写完三篇长文：\n\n- [x] 编辑器体验\n- [ ] 离线同步\n- [ ] 导出 PDF",
    )
    repo.togglePinned(pinned.id)
    repo.updateSettings {
        it.copy(appearance = if (dark) Appearance.Dark else Appearance.Light)
    }
    repo.persistAll()
    return SeededFixture(store, welcome.id, pinned.id, third.id)
}

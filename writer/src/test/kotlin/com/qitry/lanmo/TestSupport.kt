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

/** 内存里的文件夹存储，模拟客户端的文件编辑模式。id 与文件名相同。 */
internal class MemoryFolderStore(
    override val displayName: String = "我的文稿",
    private val clock: () -> Long = { 1_800_000_000_000L },
) : FolderStore {
    private val files = LinkedHashMap<String, FolderFile>()
    private val contents = HashMap<String, String>()
    val backups = LinkedHashMap<String, ByteArray>()

    override val reference: String = "memory://$displayName"

    override fun listMarkdown(): List<FolderFile> = files.values.filter { it.name.endsWith(".md", ignoreCase = true) }

    override fun read(id: String): String? = contents[id]

    override fun create(fileName: String, content: String): FolderFile? {
        if (files.values.any { it.name.equals(fileName, ignoreCase = true) }) return null
        val file = FolderFile(id = fileName, name = fileName, lastModified = clock())
        files[file.id] = file
        contents[file.id] = content
        return file
    }

    override fun write(id: String, content: String): Boolean {
        if (id !in files) return false
        contents[id] = content
        return true
    }

    override fun rename(id: String, newName: String): FolderFile? {
        val old = files[id] ?: return null
        if (newName != old.name && files.values.any { it.name.equals(newName, ignoreCase = true) }) return null
        files.remove(id)
        contents.remove(id)?.let { contents[newName] = it }
        val renamed = FolderFile(id = newName, name = newName, lastModified = clock())
        files[renamed.id] = renamed
        return renamed
    }

    override fun delete(id: String): Boolean {
        contents.remove(id)
        return files.remove(id) != null
    }

    override fun writeBackup(fileName: String, bytes: ByteArray): Boolean {
        if (fileName in backups) return false
        backups[fileName] = bytes
        return true
    }

    fun contentOf(fileName: String): String? = contents[fileName]
}

internal object FakePlatform : WriterPlatform {
    override val versionName: String = LanMoVersion
    override fun copyText(text: String): Boolean = true
    override fun exportMarkdown(fileName: String, content: String): ExportResult = ExportResult.Saved
    override fun saveBackup(fileName: String, bytes: ByteArray): ExportResult = ExportResult.Saved
}

internal class SeededFixture(
    val store: MemoryStore,
    val welcomeId: String,
    val pinnedId: String,
    val thirdId: String,
    val codeId: String,
    val folder: MemoryFolderStore?,
) {
    val folderMode: Boolean get() = folder != null
}

private const val PinnedNote = """## 《置身事内》

- 地方政府与经济发展
- 土地财政的来龙去脉

> 理解现实，才能更好地选择。

### 摘录

1. 制度决定行为
2. 激励影响选择"""

private const val PlanNote = "这个月写完三篇长文：\n\n- [x] 编辑器体验\n- [ ] 离线同步\n- [ ] 导出 PDF"

private const val CodeSample = """# 代码示例

行内公式 ${'$'}E = mc^2${'$'}，行内代码 `let answer = 42`。

${'$'}${'$'}
\frac{a+b}{2} \ge \sqrt{ab}
${'$'}${'$'}

```kotlin
fun greet(name: String): String {
    // 拼接问候语
    val message = "你好，${'$'}name"
    return message
}
```

| 快捷键 | 作用 |
| --- | --- |
| Ctrl+B | 粗体 |

```mermaid
flowchart LR
    A[开始] --> B{检查}
    B -->|通过| C[发布]
```
"""

/** 网页端（本地存储）的三篇文稿：一篇置顶的读书笔记、一篇写作计划和欢迎文稿。 */
internal fun localFixture(dark: Boolean = false, onboarded: Boolean = true): SeededFixture {
    val store = MemoryStore()
    val settings = SettingsState(store)
    settings.update { it.copy(appearance = if (dark) Appearance.Dark else Appearance.Light, onboarded = onboarded) }
    settings.persist()
    var clock = 1_800_000_000_000L
    val repo = DocumentRepository(store, now = { clock })
    val welcome = repo.documents.first()
    clock += 60_000
    val pinned = repo.createDocument()!!
    repo.updateContent(pinned.id, "周末读书笔记", PinnedNote)
    clock += 60_000
    val third = repo.createDocument()!!
    repo.updateContent(third.id, "写作计划", PlanNote)
    clock += 60_000
    val code = repo.createDocument()!!
    repo.updateContent(code.id, "代码示例", CodeSample)
    repo.togglePinned(pinned.id)
    repo.persistDocuments()
    return SeededFixture(store, welcome.id, pinned.id, third.id, code.id, folder = null)
}

/** 客户端文件模式的三篇文稿，保存在内存文件夹里。 */
internal fun folderFixture(dark: Boolean = false, onboarded: Boolean = true): SeededFixture {
    val store = MemoryStore()
    val settings = SettingsState(store)
    settings.update { it.copy(appearance = if (dark) Appearance.Dark else Appearance.Light, onboarded = onboarded) }
    settings.persist()
    var clock = 1_800_000_000_000L
    val folder = MemoryFolderStore(displayName = "我的文稿") { clock }
    folder.create("欢迎使用蓝墨.md", WELCOME_MARKDOWN)
    clock += 60_000
    folder.create("周末读书笔记.md", PinnedNote)
    clock += 60_000
    folder.create("写作计划.md", PlanNote)
    clock += 60_000
    folder.create("代码示例.md", CodeSample)
    return SeededFixture(
        store = store,
        welcomeId = "欢迎使用蓝墨.md",
        pinnedId = "周末读书笔记.md",
        thirdId = "写作计划.md",
        codeId = "代码示例.md",
        folder = folder,
    )
}

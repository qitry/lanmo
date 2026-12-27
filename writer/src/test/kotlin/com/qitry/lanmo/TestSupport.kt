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
    val richId: String,
    val longId: String,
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

private const val RichSample = """## 公式与图表

行内公式 ${'$'}E = mc^2${'$'}，连续空格：`a   b    c`，二次方程求根公式：

${'$'}${'$'}
x = \frac{-b \pm \sqrt{b^2 - 4ac}}{2a}
${'$'}${'$'}

![蓝墨写作](data:image/png;base64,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)

| 功能 | 状态 |
| --- | --- |
| 数学公式 | 完成 |
| Mermaid | 完成 |

- [x] 任务列表

```mermaid
flowchart LR
    A[开始] --> B{检查}
    B -->|通过| C[发布]
```

```mermaid
sequenceDiagram
    participant A as 作者
    participant B as 编辑器
    A->>B: 写下标题
    B-->>A: 自动保存
```
"""

private const val LongTitle = "这是一个非常非常长的文章标题用来验证居中标题省略号显示效果不会向右溢出"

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
    clock += 60_000
    val rich = repo.createDocument()!!
    repo.updateContent(rich.id, "公式与图表", RichSample)
    clock += 60_000
    val long = repo.createDocument()!!
    repo.updateContent(long.id, LongTitle, RichSample)
    repo.togglePinned(pinned.id)
    repo.persistDocuments()
    return SeededFixture(store, welcome.id, pinned.id, third.id, code.id, rich.id, long.id, folder = null)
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
    clock += 60_000
    folder.create("公式与图表.md", RichSample)
    clock += 60_000
    folder.create("$LongTitle.md", RichSample)
    return SeededFixture(
        store = store,
        welcomeId = "欢迎使用蓝墨.md",
        pinnedId = "周末读书笔记.md",
        thirdId = "写作计划.md",
        codeId = "代码示例.md",
        richId = "公式与图表.md",
        longId = "$LongTitle.md",
        folder = folder,
    )
}

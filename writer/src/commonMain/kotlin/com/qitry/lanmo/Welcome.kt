// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

package com.qitry.lanmo

/** 首次打开时创建的示例文稿，顺带演示支持的 Markdown 语法。 */
internal fun createWelcomeDocument(timestamp: Long): Document = Document(
    id = newDocumentId(timestamp),
    title = "欢迎使用蓝墨",
    body = WELCOME_MARKDOWN,
    createdAt = timestamp,
    updatedAt = timestamp,
)

internal val WELCOME_MARKDOWN = """
    这里是一篇可以直接修改的示例文稿。宽屏时左边编辑、右边实时预览；手机上点右上角的预览按钮切换。

    ## 排版

    - **粗体**、*斜体*、~~删除线~~和 `行内代码`
    - [链接](https://example.com)、引用和分割线
    - 有序列表、无序列表和任务列表

    > 先把想法写下来，再慢慢改好。

    ## 代码

    ```kotlin
    fun main() {
        println("你好，蓝墨")
    }
    ```

    ## 表格

    | 操作 | 位置 |
    | --- | --- |
    | 预览 | 右上角 |
    | 导出 Markdown | 右上角菜单 |
    | 撤销与重做 | 底部工具栏 |

    ## 待办

    - [x] 写下第一篇文稿
    - [ ] 试试底部的格式按钮
    - [ ] 在设置里调整字号和字体
""".trimIndent()

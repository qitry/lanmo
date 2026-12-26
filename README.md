# 蓝墨

基于 [Mochi Compose](https://github.com/feice11/mochi-compose) 的 Markdown 写作应用，支持安卓、桌面端（Windows、Linux）和网页；macOS 需要自行构建。

- 在线使用：<https://qitry.github.io/lanmo/>
- 安装包下载：[Releases](https://github.com/qitry/lanmo/releases/latest)（安卓 APK，Windows、Linux 桌面端）；每次构建的产物也能在 GitHub Actions 的 `LanMo` 工作流里下载。

## 平台支持

| 平台 | 用法 |
| --- | --- |
| Android | 安装 Release 里的 APK |
| Windows、Linux | 下载对应桌面端压缩包，解压后运行 `LanMo` |
| macOS | 暂不提供预构建包：GitHub 免费 macOS runner 排队不稳定，macOS 用户需要在本机自行构建（见下方「构建」） |
| 网页、iPhone、iPad | 打开 <https://qitry.github.io/lanmo/>；Safari 里「添加到主屏幕」后以独立窗口运行，首次打开后支持离线 |
| 鸿蒙 | HarmonyOS 4 及更早版本可直接安装安卓 APK；HarmonyOS NEXT 在浏览器打开网页版并添加到桌面 |

目前没有原生 iOS 与 HarmonyOS NEXT 安装包，也没有 macOS 预构建包（缺少稳定的 macOS runner）。Mochi Compose 只提供 Android 与桌面端目标，iOS 需要先补齐组件库的平台实现；HarmonyOS NEXT 不运行安卓应用。网页版已带 manifest 与离线缓存，可以先在这两个平台上使用。

## 功能

- **开屏引导**：首次打开走引导流程。客户端依次是欢迎、选择文稿文件夹、外观、完成；网页端三步，跳过文件夹。
- **文件编辑模式（客户端）**：安卓与桌面端默认以你选择的文件夹作为文稿库，列出其中所有 `.md` 文件。新建、编辑、重命名、删除都直接落在这个文件夹里，标题就是文件名。可以在引导里或设置里更换文件夹。
- **文稿（网页端）**：文稿保存在浏览器本地存储里，支持新建、搜索、置顶、创建副本、删除。
- **编辑**：Markdown 源码编辑，底部工具栏支持撤销、重做、标题、粗体、斜体、引用、无序列表、有序列表、行内代码和链接。
- **预览**：按主题渲染标题、列表、任务列表、引用、代码块、表格和链接。代码块支持语法高亮和一键复制。宽度达到 840dp 时自动左右分栏，窄屏用右上角按钮切换编辑与预览。
- **主题设置**：接近 Mochi Demo App 的完整外观设置——主题风格（Mochi / iOS）、Nothing 配色、衬线体标题、颜色模式（跟随系统 / 浅色 / 深色，安卓 12 及以上可开启系统取色）、取色算法（Tonal / Expressive / Vibrant / Neutral）、对比度、纯黑背景、主题色色块、液态玻璃材质与顶栏样式。默认蓝白配色，不开启莫奈取色。网页端可以体验全部主题设置，但只在本次打开期间生效，刷新后恢复默认。
- **写作设置**：正文字号（小、标准、大、特大）与编辑器字体（无衬线、衬线、等宽）。
- **一键备份**：把全部文稿打包成 zip，每篇文稿是一个 `.md` 文件，另附 `lanmo-backup.json` 元数据。客户端备份存到当前文件夹，网页端直接下载。
- **导出与复制**：右上角菜单可以导出 Markdown 文件或复制全文。

## 截图

| 引导：欢迎 | 引导：选择文件夹 | 引导：外观 | 引导：完成 |
| --- | --- | --- | --- |
| ![引导欢迎](docs/lanmo/onboarding-welcome-light.jpg) | ![引导选择文件夹](docs/lanmo/onboarding-folder-light.jpg) | ![引导外观](docs/lanmo/onboarding-appearance-light.jpg) | ![引导完成](docs/lanmo/onboarding-ready-light.jpg) |

| 文稿（文件模式） | 编辑 | 预览（代码高亮） |
| --- | --- | --- |
| ![文稿](docs/lanmo/library-light.jpg) | ![编辑](docs/lanmo/editor-edit-light.jpg) | ![预览](docs/lanmo/editor-preview-light.jpg) |

| 宽屏分栏（浅色） | 宽屏分栏（深色） |
| --- | --- |
| ![宽屏分栏浅色](docs/lanmo/editor-split-light.jpg) | ![宽屏分栏深色](docs/lanmo/editor-split-dark.jpg) |

| 深色文稿 | 设置（浅色） | 设置（深色） |
| --- | --- | --- |
| ![深色文稿](docs/lanmo/library-dark.jpg) | ![设置](docs/lanmo/settings-light.jpg) | ![深色设置](docs/lanmo/settings-dark.jpg) |

| 网页端文稿 | 选择文件夹 |
| --- | --- |
| ![网页端](docs/lanmo/web-library-light.jpg) | ![选择文件夹](docs/lanmo/folder-gate-light.jpg) |

## 代码位置

- `writer/src/commonMain/kotlin/com/qitry/lanmo`：三端共用的界面与数据层
  - `ui/HomeScreen.kt`：文稿列表与主题设置页
  - `ui/Onboarding.kt`：开屏引导与选择文件夹页
  - `ui/EditorScreen.kt`：编辑器、预览、状态栏与格式工具栏
  - `MarkdownEdit.kt`：Markdown 格式操作、字数统计与撤销栈
  - `Repository.kt`、`Model.kt`：文稿与设置模型、文件夹模式与本地读写
  - `FolderStore.kt`、`Backup.kt`、`Zip.kt`：文件夹接口、一键备份与纯 Kotlin ZIP / Base64
  - `Theme.kt`：Mochi / iOS / Nothing 主题接线
  - `App.kt`：导航、引导、主题、备份与自动保存
- `writer/src/main`：安卓入口、SAF 文件夹与平台实现
- `writer-desktop`：桌面端入口与平台实现
- `writer-web`：网页端入口与平台实现
- `.github/workflows/lanmo.yml`、`.github/workflows/lanmo-web.yml`：CI 测试、截图、安装包与网页部署

## 构建

构建全部在 GitHub Actions 中完成：

- `LanMo`：运行单元测试与 Robolectric / Roborazzi 截图，构建 debug APK，并打包 Linux、Windows 桌面端。
- `LanMo Web`：编译 WebAssembly 版本并部署到 GitHub Pages。

本地命令（需要 JDK 21 与 Android SDK）：

```bash
./gradlew :writer:recordRoborazziDebug        # 单元测试与界面截图
./gradlew :writer:assembleDebug               # 安卓 debug APK
./gradlew :writer-desktop:createDistributable # 当前系统的桌面端（macOS 用户在 macOS 上执行这条即可）
./gradlew -Pmochi.web :writer-web:wasmJsBrowserDistribution # 网页端
```

界面组件来自 Mochi Compose（Apache 2.0 许可）；桌面端与网页端内置 Noto 字体（SIL OFL 许可）。

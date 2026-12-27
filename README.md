# 蓝墨

基于 [Mochi Compose](https://github.com/feice11/mochi-compose) 的 Markdown 写作应用，支持安卓、桌面端（Windows、Linux）和网页；macOS 需要自行构建。应用图标是蓝色渐变底上的白色羽毛笔、金色笔尖、墨迹与墨滴，启动器、网页 PWA、开屏引导、设置页和关于页使用同一套图标。

- 在线使用：<https://qitry.github.io/lanmo/>
- 安装包下载：[Releases](https://github.com/qitry/lanmo/releases/latest)（安卓 APK，Windows、Linux 桌面端）；每次构建的产物也能在 GitHub Actions 的 `LanMo` 工作流里下载。

## 平台支持

| 平台 | 用法 |
| --- | --- |
| Android | 安装 Release 里的 APK |
| Windows、Linux | 下载对应桌面端压缩包，解压后运行 `LanMo` |
| 网页、iPhone、iPad | 打开 <https://qitry.github.io/lanmo/>；Safari 里「添加到主屏幕」后以独立窗口运行，首次打开后支持离线 |
| 鸿蒙 | HarmonyOS 4 及更早版本可直接安装安卓 APK；HarmonyOS NEXT 在浏览器打开网页版并添加到桌面 |
| macOS | 暂不提供预构建包：GitHub 免费 macOS runner 排队不稳定，macOS 用户需要在本机自行构建（见下方「构建」） |

目前没有原生 iOS 与 HarmonyOS NEXT 安装包，也没有 macOS 预构建包（缺少稳定的 macOS runner）。Mochi Compose 只提供 Android 与桌面端目标，iOS 需要先补齐组件库的平台实现；HarmonyOS NEXT 不运行安卓应用。网页版已带 manifest 与离线缓存，可以先在这两个平台上使用。

## 功能

- **开屏引导**：首次打开走引导流程。欢迎页带品牌标记、手写「你好 / hello」动画，排版参考 Mochi Demo App；之后是选择文稿文件夹、外观和完成。网页端三步，跳过文件夹。
- **文件编辑模式（客户端）**：安卓与桌面端默认以你选择的文件夹作为文稿库，列出其中所有 `.md` 文件。新建、编辑、重命名、删除和导入都直接落在这个文件夹里，标题就是文件名。可以在引导里或设置里更换文件夹。
- **文稿（网页端）**：文稿保存在浏览器本地存储里，支持新建、搜索、置顶、创建副本、删除。
- **文稿首页**：标题行右侧悬浮备份、导入 `.md` 和新建按钮，与标题高度对齐；上滑时底栏保持完整显示，不再收缩。
- **编辑**：Markdown 源码编辑，标题随正文一起滚动；标题滚出屏幕后顶栏居中显示文章标题，超长时显示省略号且不会被按钮遮挡，并带渐进模糊过渡。文件模式下修改标题会重命名文件但不会退出编辑器。顶栏按钮悬浮，背景跟随全局顶栏设置。底部快捷栏与底栏风格一致，图标密度固定，单行最多显示 12 个功能，宽屏分栏时显示在左侧编辑器底部；默认显示常用功能，可在设置里增删操作（最多同时开启 12 个）：搜索替换、撤销、重做、标题、粗体、斜体、删除线、引用、无序列表、有序列表、任务列表、行内代码、代码块、链接、图片、表格、分隔线。搜索替换支持正则表达式、逐项跳转和全部替换。
- **预览**：完整 GFM 渲染——标题、段落、强调、删除线、链接、自动链接、引用、嵌套列表、任务列表、表格、分隔线、代码块（语法高亮与一键复制）、图片（网络地址、data URI 与文稿文件夹里的相对路径）。行内代码使用小圆角底色并保留连续空格。另外支持数学公式（行内 `$...$` 与块级 `$$...$$` / `\[...\]`，行内公式与文字基线对齐，包含分数、根号、上下标、希腊字母与常用运算符）和 Mermaid 图表（`flowchart` / `graph`、`sequenceDiagram`、`pie`，其他类型回退显示源码）。Markdown 渲染固定使用蓝墨默认色板，只跟随明暗模式，不受 Nothing / iOS 主题与控件配色影响。宽度达到 840dp 时自动左右分栏，窄屏用右上角按钮切换编辑与预览。
- **主题设置**：主题风格（Mochi / iOS）、Nothing 配色、颜色模式（跟随系统 / 浅色 / 深色，安卓 12 及以上可开启系统取色）、取色算法（Tonal / Expressive / Vibrant / Neutral）、对比度、纯黑背景、主题色色块。默认蓝白配色，不开启莫奈取色。网页端可以体验全部主题设置，但只在本次打开期间生效，刷新后恢复默认。
- **材质**：液态玻璃（折射 / 毛玻璃）与模糊度（0–100%，默认 20%，同时作用于顶栏、底栏、快捷栏与玻璃内部模糊）。顶栏样式包括默认的「透明模糊」（渐进模糊）、毛玻璃、渐变模糊、实色渐隐和半透明渐隐。底栏、快捷栏和悬浮按钮带细描边与对比底色，在浅色、深色、Nothing 两色模式和液态玻璃下都能与背景区分。
- **字体与写作设置**：界面字体与编辑器/预览字体分开选择，默认均为鸿蒙黑体，也可以切到系统字体、衬线或等宽；正文字号支持小、标准、大、特大，行距支持紧凑、标准、宽松。
- **设置**：设置首页顶部左侧显示应用 Logo，右侧两行显示名字和简介与版本；主题设置、编辑器设置、通用设置和关于蓝墨收纳进各自全屏子页面（不显示底栏），并支持系统返回键逐级返回。编辑器设置支持正文字号、行距、编辑器内边距、作业本式横向行线、显示行号、界面字体、编辑器与预览字体和快捷栏配置；通用设置里可以开关首页摘要、字数与阅读时间，以及备份、更换文件夹、重新打开引导；主题设置里可以一键恢复默认主题。
- **一键备份**：把全部文稿打包成 zip，每篇文稿是一个 `.md` 文件，另附 `lanmo-backup.json` 元数据。客户端备份存到当前文件夹，网页端直接下载。
- **导出与复制**：右上角菜单可以导出 Markdown 文件或复制全文。
- **关于蓝墨**：排版参考 Mochi Demo App 的关于页，展示应用信息与开发者联系方式（作者：燕随YanSui，GitHub：qitry，邮箱：lyl518@outlook.com，合作预约邮箱：muse-pl2d@muse.ai），以及开放源代码说明（本项目 Apache-2.0 开源与引用的开源项目列表）。系统返回键会先关闭设置子页面、编辑器或引导的上一页，而不是直接退出应用。
- **图片加载**：安卓端已声明网络权限并允许明文 HTTP，网络图片、data URI 和文稿文件夹相对路径图片都可以在预览中显示。

## 截图

| 引导：欢迎 | 引导：选择文件夹 | 引导：外观 | 引导：完成 |
| --- | --- | --- | --- |
| ![引导欢迎](docs/lanmo/onboarding-welcome-light.jpg) | ![引导选择文件夹](docs/lanmo/onboarding-folder-light.jpg) | ![引导外观](docs/lanmo/onboarding-appearance-light.jpg) | ![引导完成](docs/lanmo/onboarding-ready-light.jpg) |

| 文稿（文件模式） | 编辑（单行快捷栏） | 预览（代码高亮） |
| --- | --- | --- |
| ![文稿](docs/lanmo/library-light.jpg) | ![编辑](docs/lanmo/editor-edit-light.jpg) | ![预览](docs/lanmo/editor-preview-light.jpg) |

| 预览（公式、图片、表格、Mermaid） | 滚动后顶栏居中标题与透明模糊 |
| --- | --- |
| ![富文本预览](docs/lanmo/editor-rich-preview-light.jpg) | ![滚动后的顶栏](docs/lanmo/editor-rich-scrolled-light.jpg) |

| Nothing 配色下的 Markdown 预览 | iOS 风格下的 Markdown 预览 | Nothing 深色预览 |
| --- | --- | --- |
| ![Nothing 预览](docs/lanmo/editor-rich-preview-nothing-light.jpg) | ![iOS 预览](docs/lanmo/editor-rich-preview-ios-light.jpg) | ![Nothing 深色预览](docs/lanmo/editor-rich-preview-nothing-dark.jpg) |

| 宽屏分栏（浅色） | 宽屏分栏（深色） |
| --- | --- |
| ![宽屏分栏浅色](docs/lanmo/editor-split-light.jpg) | ![宽屏分栏深色](docs/lanmo/editor-split-dark.jpg) |

| 设置 | 主题设置 | 通用设置 |
| --- | --- | --- |
| ![设置](docs/lanmo/settings-light.jpg) | ![主题设置](docs/lanmo/settings-theme-light.jpg) | ![通用设置](docs/lanmo/settings-general-light.jpg) |

| 编辑器设置 | 关于 | 深色设置 |
| --- | --- | --- |
| ![编辑器设置](docs/lanmo/settings-editor-tall-light.jpg) | ![关于](docs/lanmo/about-light.jpg) | ![深色设置](docs/lanmo/settings-dark.jpg) |

| 长标题居中省略号 | 行号、分割线与内边距 |
| --- | --- |
| ![长标题](docs/lanmo/editor-long-title-light.jpg) | ![行号](docs/lanmo/editor-line-numbers-light.jpg) |

| Nothing 两色模式（液态玻璃）首页 | Nothing 两色模式（液态玻璃）编辑器 |
| --- | --- |
| ![Nothing 首页](docs/lanmo/nothing-home-light.jpg) | ![Nothing 编辑器](docs/lanmo/nothing-editor-light.jpg) |

| 深色文稿 | 网页端文稿 | 选择文件夹 |
| --- | --- | --- |
| ![深色文稿](docs/lanmo/library-dark.jpg) | ![网页端](docs/lanmo/web-library-light.jpg) | ![选择文件夹](docs/lanmo/folder-gate-light.jpg) |

## 代码位置

- `writer/src/commonMain/kotlin/com/qitry/lanmo`：三端共用的界面与数据层
  - `ui/HomeScreen.kt`：文稿列表、导入与设置首页 / 主题 / 编辑器 / 通用设置子页
  - `ui/AboutScreen.kt`：关于页
  - `ui/Onboarding.kt`、`ui/HelloInk.kt`：开屏引导与手写「你好」动画
  - `ui/EditorScreen.kt`：悬浮顶栏、居中标题、多行快捷栏、编辑器与预览
  - `ui/RichMarkdown.kt`、`ui/MathView.kt`、`ui/MermaidView.kt`、`ui/RichCodeHighlight.kt`：GFM 渲染、数学公式、Mermaid 图表与代码高亮
  - `MarkdownEdit.kt`：Markdown 格式操作、字数统计与撤销栈
  - `Repository.kt`、`Model.kt`：文稿与设置模型、文件夹模式、导入与本地读写
  - `FolderStore.kt`、`Backup.kt`、`Zip.kt`：文件夹接口、一键备份与纯 Kotlin ZIP / Base64
  - `Theme.kt`：Mochi / iOS / Nothing 主题、字体与顶栏材质接线
  - `App.kt`：导航、引导、主题、备份与自动保存
- `writer/src/main`：安卓入口、SAF 文件夹、字体与平台实现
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

界面组件来自 Mochi Compose（Apache 2.0 许可）；桌面端与网页端内置 Noto 字体（SIL OFL 许可）和鸿蒙黑体（HarmonyOS Sans SC，华为免费字体）。

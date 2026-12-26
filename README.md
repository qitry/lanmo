# 蓝墨

基于 [Mochi Compose](https://github.com/feice11/mochi-compose) 的 Markdown 写作应用，支持安卓、桌面端（Windows、macOS、Linux）和网页。

- 在线使用：<https://qitry.github.io/lanmo/>
- 安装包下载：[Releases](https://github.com/qitry/lanmo/releases/latest)（安卓 APK，Windows、macOS、Linux 桌面端）；每次构建的产物也能在 GitHub Actions 的 `LanMo` 工作流里下载。

## 平台支持

| 平台 | 用法 |
| --- | --- |
| Android | 安装 `lanmo-apk` 里的 APK |
| Windows、macOS、Linux | 下载对应桌面端压缩包，解压后运行 `LanMo` |
| 网页、iPhone、iPad | 打开 <https://qitry.github.io/lanmo/>；Safari 里「添加到主屏幕」后以独立窗口运行，首次打开后支持离线 |
| 鸿蒙 | HarmonyOS 4 及更早版本可直接安装安卓 APK；HarmonyOS NEXT 在浏览器打开网页版并添加到桌面 |

目前没有原生 iOS 与 HarmonyOS NEXT 安装包。Mochi Compose 只提供 Android 与桌面端目标，iOS 需要先补齐组件库的平台实现；HarmonyOS NEXT 不运行安卓应用。网页版已带 manifest 与离线缓存，可以先在这两个平台上使用。

## 功能

- **文稿**：新建、搜索、置顶、创建副本、删除；列表显示正文摘要和更新时间。
- **编辑**：Markdown 源码编辑，底部工具栏支持撤销、重做、标题、粗体、斜体、引用、无序列表、有序列表、行内代码和链接。
- **预览**：按主题渲染标题、列表、任务列表、引用、代码块、表格和链接。宽度达到 840dp 时自动左右分栏，窄屏用右上角按钮切换编辑与预览。
- **自动保存**：停手后写入本机。安卓保存在应用私有目录，桌面端保存在 `~/.lanmo`，网页保存在浏览器本地存储。
- **外观**：默认蓝白配色，不开启莫奈取色；可选跟随系统、浅色、深色。安卓 12 及以上可以在设置里手动开启壁纸取色，默认关闭。
- **写作设置**：正文字号（小、标准、大、特大）与编辑器字体（无衬线、衬线、等宽）。
- **导出与复制**：右上角菜单可以导出 Markdown 文件或复制全文。

## 截图

| 文稿 | 编辑 | 预览 |
| --- | --- | --- |
| ![文稿](docs/lanmo/library-light.jpg) | ![编辑](docs/lanmo/editor-edit-light.jpg) | ![预览](docs/lanmo/editor-preview-light.jpg) |

| 宽屏分栏（浅色） | 宽屏分栏（深色） |
| --- | --- |
| ![宽屏分栏浅色](docs/lanmo/editor-split-light.jpg) | ![宽屏分栏深色](docs/lanmo/editor-split-dark.jpg) |

| 深色文稿 | 设置 |
| --- | --- |
| ![深色文稿](docs/lanmo/library-dark.jpg) | ![设置](docs/lanmo/settings-light.jpg) |

## 代码位置

- `writer/src/commonMain/kotlin/com/qitry/lanmo`：三端共用的界面与数据层
  - `ui/HomeScreen.kt`：文稿列表与设置页
  - `ui/EditorScreen.kt`：编辑器、预览、状态栏与格式工具栏
  - `MarkdownEdit.kt`：Markdown 格式操作、字数统计与撤销栈
  - `Repository.kt`、`Model.kt`：文稿与设置模型、本地读写
  - `Theme.kt`：蓝白主题与字阶
  - `App.kt`：导航、提示条、主题与自动保存接线
- `writer/src/main`：安卓入口与平台实现
- `writer-desktop`：桌面端入口与平台实现
- `writer-web`：网页端入口与平台实现
- `.github/workflows/lanmo.yml`、`.github/workflows/lanmo-web.yml`：CI 测试、截图、安装包与网页部署

## 构建

构建全部在 GitHub Actions 中完成：

- `LanMo`：运行单元测试与 Robolectric / Roborazzi 截图，构建 debug APK，并打包 Linux、Windows、macOS 桌面端。
- `LanMo Web`：编译 WebAssembly 版本并部署到 GitHub Pages。

本地命令（需要 JDK 21 与 Android SDK）：

```bash
./gradlew :writer:recordRoborazziDebug        # 单元测试与界面截图
./gradlew :writer:assembleDebug               # 安卓 debug APK
./gradlew :writer-desktop:createDistributable # 当前系统的桌面端
./gradlew -Pmochi.web :writer-web:wasmJsBrowserDistribution # 网页端
```

界面组件来自 Mochi Compose（Apache 2.0 许可）；桌面端与网页端内置 Noto 字体（SIL OFL 许可）。

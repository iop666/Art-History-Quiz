# 艺术史刷题 · ArtHistoryQuiz

面向美术史学习与备考的离线优先安卓应用，使用 **Kotlin + Jetpack Compose** 开发，界面与动效遵循 iOS 27 / Liquid Glass 设计语言。

v0.1.0 完成完整应用框架与示例题库：多维刷题（考试 / 书目 / 单元 / 跨书同模块）、逐条可溯源的解析引用、错题本、收藏、学习统计、深色模式、学习数据导出，以及从 GitHub 或本地导入单本书目包。

## 功能概览

- **多维练习对象**：日常刷题、考研、教师资格考试、美术教师招聘；整本书、单元/章节；同模块跨书联刷；随机组卷与每日一题。
- **完整答题闭环**：单选/多选/判断，选项乱序、自动判题、答错入错题本、答对移出、进度保存与恢复、错题重练。
- **逐条可溯源解析**：每道题的每条关键解析都必须标注引用（书目 + 编/章/节级定位），支持引用多本书目，点击引用可查看解析依据。
- **设计系统与动效**：基于 iOS 27 组件库的玻璃材质、胶囊按钮、分段控件、悬浮标签栏、Sheet、弹窗、开关、滑块、进度环；弹簧动效、极光背景、结果页彩带，完整深色模式。
- **默认书目与示例题库**：内置 4 本默认书目、40 道示例题（含 16 幅公版配图）。
- **书目包导入**：支持 `arthistory.book-package/1` 规范的 GitHub 仓库、Release ZIP、raw 链接、任意 HTTPS JSON/ZIP 与本地文件导入；导入前全量校验，配图离线保存，更新保留同 ID 题目进度。
- **数据与隐私**：全部学习数据保存在本机 SQLite；支持导出 JSON 备份；网络仅用于导入书目包。

## 界面与设计

设计 Token 提取自 iOS 27 / Liquid Glass 组件库：Light/Dark 语义色、SF Pro 字号层级（Android 使用系统 Sans 映射）、圆角、玻璃表面、弹簧动效。

- 设计系统说明：[docs/DESIGN_SYSTEM.md](docs/DESIGN_SYSTEM.md)
- 示例配图来源与授权：[docs/ARTWORK_CREDITS.md](docs/ARTWORK_CREDITS.md)

## 快速开始

环境要求：JDK 17+（推荐 Android Studio 自带 JBR）、Android SDK Platform 36、Build-Tools 36。

```bash
# 配置 Android SDK 路径（local.properties，不提交）
# sdk.dir=/path/to/Android/Sdk

./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

设备端完整流程测试位于 `app/src/androidTest/java/com/arthistoryquiz/app/DeviceFlowTest.kt`（UiAutomator，运行前会自动重置学习数据与设置）。

APK 输出：`app/build/outputs/apk/debug/app-debug.apk`。

> 依赖版本固定在 `gradle/libs.versions.toml`（AGP 9.1.0、Gradle 9.3.1、Kotlin 2.2.10、Compose BOM 2026.03.01）。`compileSdk` 为 36，请勿直接升级到要求 compileSdk 37 的 AndroidX 版本。

## 项目结构

```text
app/src/main/java/com/arthistoryquiz/app/
├─ data/                 # 模型、JSON 书目包解析与校验、SQLite 仓库、设置、导入安装器
├─ domain/               # 选题器 PracticePlanner、统计 StatsCalculator（纯逻辑）
├─ ui/theme/             # 颜色 / 文字 / 动效 Token 与主题
├─ ui/components/        # Liquid Glass 组件库、图表、图片、题目视图、Sheet
├─ ui/home|library|practice|records|settings/  # 页面
└─ ui/AppRoot.kt         # 根导航、标签栏、全局提示与导入面板

app/src/main/assets/
├─ default-bank/         # 4 个内置书目包（01–04 顺序加载）
└─ artworks/             # 压缩后的示例配图（1280px JPEG q80）

samples/book-package/    # 可直接导入的示例书目包（JSON + 配图）
tools/compress_artworks.py  # 配图批量压缩脚本
docs/                    # 软件计划、功能清单、设计系统、书目包规范、配图版权
```

## 题库与书目包

- 详细格式、校验规则与 GitHub 发布教程：[docs/book-package-format.md](docs/book-package-format.md)
- 可运行示例：[samples/book-package/book-package.json](samples/book-package/book-package.json)
- 核心要求：每题必须包含 `explanation`，每条解析必须包含 `citations`；引用可指向本书单元，也可跨书引用其他书目章节。

内置默认书目（示例题仅用于功能测试，正式内容可通过书目包持续扩充）：

| 书目 | 版本信息 |
| --- | --- |
| 《中国美术简史》 | 新修订本，中央美术学院美术史系中国美术史教研室 编著，中国青年出版社，2010 |
| 《外国美术简史》 | 彩插增订版，中央美术学院人文学院美术史系外国美术史教研室 编著，中国青年出版社，2014 |
| 《艺术学概论》 | 第5版，彭吉象 著，北京大学出版社，2019 |
| 《义务教育艺术课程标准》 | 2022年版，中华人民共和国教育部 制定，北京师范大学出版社，2022 |

## 文档

- [详细软件计划](docs/SOFTWARE_PLAN.md)
- [功能计划与完成清单](docs/FEATURE_CHECKLIST.md)
- [设计系统说明](docs/DESIGN_SYSTEM.md)
- [书目包格式规范](docs/book-package-format.md)
- [示例配图版权与来源](docs/ARTWORK_CREDITS.md)

## 素材与授权说明

- 示例配图来自公有领域 / CC0 / 馆方开放数据，详见 `docs/ARTWORK_CREDITS.md`。
- 示例题目依据公开出版教材的通行学科知识编写，解析仅标注书目与章节主题；正式题库扩充时应按原书页码与原文逐条复核。
- 本项目不包含任何 Apple 专有字体文件；界面字体使用 Android 系统 Sans。

## v0.1.0 更新内容

- 完成首页、题库（考试/书目/模块）、书目详情、答题、成绩、记录、设置与导入界面
- 实现 iOS 27 / Liquid Glass 设计系统与弹簧/彩带/进度动效
- 实现 SQLite 持久化、错题本、收藏、统计、备份导出
- 内置 4 本默认书目与 40 道带逐条引用解析的示例题（16 幅配图）
- 实现 `arthistory.book-package/1` 校验、本地 ZIP 与 GitHub/HTTPS 单书目包导入

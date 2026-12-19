# 艺术史刷题 · Art-History-Quiz

面向美术史学习与备考的离线优先安卓应用，使用 Kotlin 与 Jetpack Compose 开发。界面与动效遵循 iOS 27 / Liquid Glass 组件库的设计规范。

v0.2.3 优化刷题进度区、左右滑动切题、题型化总览、错题与全题解析页、历史测试记录、单题统计和收藏状态，并完善 0.2.2 的软件交互。

## 功能概览

- **多维练习对象**：日常刷题、考研、整本书、单元、章节、同模块跨书联刷和自定义组卷；教师资格考试、教师招聘保留入口但暂未开放。
- **完整答题闭环**：即时解析、延后判分、背题模式、字号切换、倒计时跳过、题目总览跳转、无尽模式，以及切后台后恢复逐题进度。
- **自定义组卷**：按书目单元或知识点筛选范围，配置单选、多选、判断题量与先后顺序。
- **逐条可溯源解析**：每道题的解析都标注书目与编、章、节定位，点击引用可查看解析依据。
- **学习记录**：错题本、收藏、学习统计和跨会话进度恢复，统一支持书目目录与知识点模块筛选。
- **双时间模型**：每题倒计时只作跳过提示；整卷时间独立设置，时间到后统一收卷并冻结作答。
- **设计系统与动效**：遵循组件库的系统色、字号、分组背景、半透明材质、胶囊按钮、分段控件、悬浮标签栏、Sheet、开关和滑块；Dock 与选项栏支持跟手拖动、边界约束和弹簧吸附。
- **真实基础书目**：内置《中国美术简史》《外国美术简史》，共 482 道题、174 个知识点、41 幅公版作品配图。
- **知识体系**：知识点包含编、章、节目录，重点等级、难度、关键词、要点、教材原文、相关知识点与可追溯题目引用；每个知识点至少 1 题，并按难度补充标准、进阶、难题和挖坑式变体。
- **Art-Books 在线书库**：支持从私有 GitHub 仓库读取分类索引、封面、书目包和配图；也可导入本地 JSON 或 ZIP 书目包。
- **数据与隐私**：学习进度保存在本机 SQLite；支持 JSON 备份、导入和缺失书目提示；GitHub Token 仅保存在本机。

## 界面与设计

设计 Token 提取自 iOS 27 / Liquid Glass 组件库：Light、Dark 语义色、系统字号层级、圆角、半透明材质、分组内容与弹簧动效。Android 使用系统 Sans 映射组件库字体。

- 设计系统说明：[docs/DESIGN_SYSTEM.md](docs/DESIGN_SYSTEM.md)
- 配图来源与授权：[docs/ARTWORK_CREDITS.md](docs/ARTWORK_CREDITS.md)
- 书目包规范：[docs/book-package-format.md](docs/book-package-format.md)

## 快速开始

环境要求：JDK 17+（推荐 Android Studio 自带 JBR）、Android SDK Platform 36、Build-Tools 36。

~~~bash
# 在 local.properties 中配置 Android SDK 路径，该文件不提交
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest
~~~

调试 APK 输出到 app/build/outputs/apk/debug/app-debug.apk。

## 项目结构

~~~text
app/src/main/java/com/arthistoryquiz/app/
├─ data/        # 模型、书目包解析与校验、SQLite、设置、安装器、Art-Books 客户端
├─ domain/      # 选题与统计逻辑
├─ ui/theme/    # 颜色、文字、形状和动效 Token
├─ ui/components/ # 系统组件与题目、图片、图表组件
└─ ui/          # 首页、题库、刷题、记录、设置与导航

app/src/main/assets/
├─ default-bank/ # 两本真实教材书目包
├─ covers/       # 书目封面
└─ artworks/     # 公版作品配图

tools/           # OCR 清洗、知识点与书目包构建、配图压缩
docs/            # 设计系统、功能清单、书目包与知识提取规范
~~~

## 内置书目

| 书目 | 版本信息 |
| --- | --- |
| 《中国美术简史》 | 新修订本，中央美术学院美术史系中国美术史教研室 编著，中国青年出版社，2010 |
| 《外国美术简史》 | 彩插增订版，中央美术学院人文学院美术史系外国美术史教研室 编著，中国青年出版社，2014 |

题库可持续扩充，并通过 Art-Books 书目包更新。

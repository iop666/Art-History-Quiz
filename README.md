<p align="center">
  <img src="docs/assets/app-icon.png" width="168" alt="艺术史刷题应用图标">
</p>

# 艺术史刷题 · Art-History-Quiz

面向美术史学习与备考的离线优先 Android 应用，使用 Kotlin 与 Jetpack Compose 开发。应用围绕教材知识体系组织练习，提供章节和跨书目刷题、知识点检视、错题与收藏、学习统计以及标准化书题包导入。

[下载最新 APK](https://github.com/iop666/Art-History-Quiz/releases/latest) · [问题反馈](https://github.com/iop666/Art-History-Quiz/issues) · [Art-Books 书题包仓库](https://github.com/iop666/Art-Books)

## 功能简介

- **标准题库与知识体系**：内置《艺术学概论》《中国美术简史》《外国美术简史》，知识点按编、章、节和主题分层，并与题目解析关联。
- **多种刷题方式**：支持单选练习、客观题与主观题专项、日常刷题、考研、整书、章节、模块和自定义组卷。
- **完整答题体验**：支持一题一页、纵向整卷分页、即时解析、提交后解析、背题模式、提示计时和整卷计时。
- **学习记录**：提供错题本、收藏、学习统计、章节掌握、题目指数榜和跨会话进度恢复，并按书目与知识目录归类。
- **书题包管理**：默认连接公开的 Art-Books 仓库，也可添加其他公开 GitHub 书库，或导入 JSON、ZIP 与 Release 直链。
- **本地优先**：学习数据保存在本机 SQLite，支持备份与恢复；应用不要求 GitHub 账号或 Token。

## 界面预览

<!-- 实机截图放入 docs/assets/screenshots/，替换下方 src 后删除对应占位图即可。 -->

<table>
  <tr>
    <td align="center"><img src="docs/assets/screenshots/screenshot-placeholder.svg" width="220" alt="首页实机截图预留位置"><br><sub>首页</sub></td>
    <td align="center"><img src="docs/assets/screenshots/screenshot-placeholder.svg" width="220" alt="题库实机截图预留位置"><br><sub>题库</sub></td>
    <td align="center"><img src="docs/assets/screenshots/screenshot-placeholder.svg" width="220" alt="刷题实机截图预留位置"><br><sub>刷题</sub></td>
  </tr>
</table>

## 内置书目

应用内置三套**标准题库**，不内置 AI 生成题库。

| 书目 | 版本信息 | 题量 | 知识结构 |
| --- | --- | ---: | --- |
| 《艺术学概论》 | 第5版，彭吉象 著，北京大学出版社，2019 | 1181 | 3 编 12 章 37 节、195 个知识主题 |
| 《中国美术简史》 | 新修订本，中央美术学院美术史系中国美术史教研室 编著，中国青年出版社，2010 | 2457 | 33 章、134 个节级知识点、182 个知识主题 |
| 《外国美术简史》 | 彩插增订版，中央美术学院人文学院美术史系外国美术史教研室 编著，中国青年出版社，2014 | 2085 | 8 章 40 节、40 个节级知识点、144 个知识主题 |

书目包可通过 Art-Books 独立更新。格式见 [书目包规范](docs/book-package-format.md) 与 [知识提取流程](docs/KNOWLEDGE_EXTRACTION_WORKFLOW.md)。

## 安装

系统要求：Android 8.0（API 26）及以上。

从 [Releases](https://github.com/iop666/Art-History-Quiz/releases) 下载 APK 后安装即可。首次安装不需要账号；后续更新请保留同一签名。

## 开发与构建

环境要求：JDK 17、Android SDK Platform 36、Build-Tools 36。

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
```

Debug APK 输出到 `app/build/outputs/apk/debug/app-debug.apk`。`local.properties`、签名文件、构建缓存、日志和本地制作资料不会进入仓库。

## 项目结构

```text
app/src/main/java/com/arthistoryquiz/app/
├─ data/            # 数据模型、书题包解析、SQLite、设置与安装器
├─ domain/          # 组卷、题目指数、统计和每日学习策略
├─ ui/theme/        # 语义颜色、字号、形状和动效 Token
├─ ui/components/   # 控件、题目、图表、图片和弹层组件
└─ ui/              # 首页、题库、刷题、记录、设置与导航

app/src/main/assets/
├─ default-bank/    # 三套内置标准题库
├─ covers/          # 内置书目封面
└─ artworks/        # 公有领域或开放许可作品配图

docs/               # 格式、设计和来源说明
tools/              # 书目包与配图处理工具
```

## 数据与许可

- **软件源码**采用 [Apache License 2.0](LICENSE)。
- **内置书题包、封面、知识整理内容与项目文档**的权利边界见 [NOTICE.md](NOTICE.md)；贡献者有权许可的原创内容按 CC BY-NC-SA 4.0 提供，第三方教材事实、试题文字与既有作品不因收录而改变权利归属。
- **作品配图**仅使用公有领域、CC0 或馆方开放许可资料，来源和许可记录见 [ARTWORK_CREDITS.md](docs/ARTWORK_CREDITS.md)。
- **Art-Books 仓库**的总体规范与许可见 [iop666/Art-Books](https://github.com/iop666/Art-Books)。

构建或分发应用时，请同时保留许可证、NOTICE、配图来源说明以及所引入书题包自身的权利声明。

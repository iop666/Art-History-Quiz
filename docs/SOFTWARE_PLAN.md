# 艺术史刷题 ArtHistoryQuiz · 详细软件计划

> 版本：0.1.0（框架完整版）  
> 本轮目标：完成可运行的安卓端完整框架、设计系统与动效、刷题/错题/收藏/统计闭环、逐条可溯源的示例题库、默认书目与 GitHub 单书目包导入能力。题库本轮仅内置 40 道示例题（16 道配图），等待后续导入完整书目知识点清单后扩充。

## 1. 产品定位

「艺术史刷题」是一款离线优先的安卓端美术史学习与备考工具，面向：

- **日常刷题**：碎片时间按章节、随机或每日一题积累；
- **考研**：按美术史脉络、作品、流派、画论与理论名词组织练习；
- **教师资格考试 / 美术教师招聘**：覆盖学科知识、课程标准、核心素养与教学情境判断；
- **单本书目专项**：围绕一本教材的整书、某个单元/模块刷题；
- **同模块跨书联刷**：把多本教材对同一知识模块的题目放在一起，进行对比与迁移训练。

设计上要求“以图证史、以书为据”：题目尽量配公版作品图，每条关键解析都必须标注出处（书目 + 编/章/节级定位），且数据模型为后续导入更细的书目知识点清单（页码、原文摘录、多书共提）预留能力。

## 2. 设计依据：本地 Figma 组件库

设计规范来源：iOS 27 / Liquid Glass 组件库的 Figma 源文件及其 SVG 导出；解析 `.fig` 源文件提取了真实设计变量（颜色 Light/Dark、文字样式 SF Pro 层级、圆角、Liquid Glass 参数）。另有一套偏 Web 的 `HiUI 5.0`，本项目未采用。

### 2.1 从 Figma 提取的核心 Token

| 类别 | 规范 |
| --- | --- |
| 强调蓝 | Light `#0088FF` / Dark `#0091FF`，另有橙/紫/绿/红可切换强调色 |
| 语义色 | Red `#FF383C/#FF4245`、Green `#34C759/#30D158`、Orange `#FF8D28/#FF9230`、Yellow `#FFCC00/#FFD60A` 等 |
| 文字色 | Primary `#000/#FFF`、Secondary `rgba(60,60,67,.6)`、Tertiary `.3`、Quaternary `.18`（Dark 按 Figma 变量 `#EBEBF5` 系列） |
| 背景 | Primary `#FFF/#000`、Grouped Primary `#F2F2F7/#000`、Grouped Secondary `#FFF/#1C1C1E`、Tertiary `#F2F2F7/#2C2C2E` |
| Fills | Primary `.2`、Secondary `.16`、Tertiary `.12`、Quaternary `.08`（`#787880` 系） |
| 字体层级 | LargeTitle 34/41 Bold、Title1 28/34 Bold、Title2 22/28 Bold、Title3 20/25 Semibold、Headline 17/22 Semibold、Body 17/22 Regular、Callout 16/21、Subheadline 15/20、Footnote 13/18、Caption1 12/16、Caption2 11/13 |
| 圆角 | 卡片 28–34dp、选项 22dp、胶囊全圆角、Sheet 顶部 38dp |
| 材质 | 半透明填充 + 顶部/底部高光描边 + 柔和环境阴影；Light/Dark 两套玻璃透明度 |
| 动效 | 弹簧主导：按压回弹、分段控件滑块、标签栏选中胶囊、进度环/进度条、Sheet 弹入、结果页彩带；标准缓动 `CubicBezier(0.22,1,0.36,1)` |

> 字体说明：SF Pro 仅限 Apple 平台授权，Android 端使用系统 Sans（Roboto / Noto Sans CJK）映射同一字号、行高与字重；不打包任何 Apple 字体文件。

### 2.2 组件映射与缺失组件派生（已确认）

用户确认：Figma 中缺失的业务组件基于 iOS 27 现有组件派生。

| 业务组件 | 派生依据（Figma 现有组件） |
| --- | --- |
| `ArtButton` / `ArtIconButton` | Buttons：胶囊实心/着色/玻璃按钮，42–54dp 高度，按压回弹 |
| `SegmentedControl` | Segmented Controls：胶囊轨道 + 弹性滑块指示器 |
| `FloatingTabBar` | Tab Bars - iPhone：悬浮玻璃胶囊 + 选中胶囊 + 图标 + 文字 |
| `GlassCard` / `GlassListRow` / `GlassDivider` | Materials + Lists/Row：玻璃卡片与内嵌分组列表 |
| `ArtBottomSheet` | Sheets - iPhone：38dp 顶部圆角、抓手、遮罩 |
| `ArtAlertDialog` | Alerts：居中弹窗 + 纵向主/取消按钮 |
| `ArtSwitch` / `ArtSlider` | Toggles + Sliders：52×32 开关、白色圆形滑块 |
| `ArtTextField` / `ArtSearchField` | Text Fields：圆角填充 + 聚焦描边 |
| `MasteryRing` / `LinearProgressBar` | Progress Indicators：圆环/线性进度与弹簧动画 |
| `PillTag` / `BookCoverArt` | Colors 语义色板 + 圆角几何装饰（缺失组件，派生设计） |
| 题目卡片 / 选项卡片 | Lists/Row + Liquid Glass + Alerts 按钮层级（派生） |
| 作品图卡 / 大图查看 | Materials 圆角卡片 + Float 玻璃放大按钮（派生） |
| 成绩环 / 统计图 / 彩带 | Progress Indicators + 自定义 Canvas 动效（派生） |
| 导入进度 / 校验错误 | 内嵌分组卡片 + 语义红绿（派生） |

## 3. 技术选型与性能策略

### 3.1 选型

| 层 | 方案 | 理由 |
| --- | --- | --- |
| 语言/UI | **Kotlin + Jetpack Compose** | 原生 Android、Skia/硬件加速渲染、声明式状态、共享元素/弹簧动效成熟，包体与启动性能优于跨平台方案 |
| 构建 | AGP 9.1.0（内置 Kotlin 2.2.10）+ Gradle 9.3.1 + Compose BOM 2026.03.01（Compose 1.10.6 / Material3 1.4.0） | 与本机 Android Studio 2026.1 / SDK 36 匹配；依赖版本固定且已验证 |
| 架构 | 单 Activity + Compose Navigation + 单向数据流（UDF） | 页面切换/动效可控；`QuizRepository` 作为单一数据源，`StateFlow` 驱动 UI |
| 存储 | **SQLite（SQLiteOpenHelper 手写 DAO）+ DataStore Preferences** | 零注解处理器/KSP，构建稳定；结构化查询与事务清晰；设置项独立持久化 |
| JSON | `org.json`（Android 内置） | 书目包解析/序列化无需额外编译器插件；JVM 测试引入真实实现 |
| 网络 | OkHttp 4.12 | 仅用于 GitHub 书目包与配图下载；HTTPS 校验、超时、大小限制 |
| 图片 | 本地压缩 JPEG + `ArtworkLoader`（`LruCache` + 后台采样解码） | 不依赖网络图片库；离线可用；按字节上限缓存，避免列表滚动抖动 |
| 测试 | JUnit4 + Robolectric 4.18.1（Native Graphics）+ Compose UI Test + Roborazzi 1.82.0 + MockWebServer | JVM 上真实启动 Activity、渲染页面截图、执行完整答题流程；无需模拟器 |

### 3.2 性能与流畅度策略

1. **最小化重组**：背景极光只让 Canvas 绘制阶段读取动画相位（`draw` 阶段重绘而非重组）；列表项稳定 key；搜索/筛选结果 `remember` 缓存。
2. **动效只改绘制层**：按压反馈用 `graphicsLayer` 缩放；分段滑块、标签栏胶囊用弹簧动画 DP 偏移；进度环用 `drawArc`；避免逐帧修改布局尺寸引起重排。
3. **图片内存可控**：示例图统一压缩到最长边 1280px、JPEG q80（16 张合计约 2.5MB，源文件约 45MB）；解码为 `inSampleSize` 采样并放入 6% 堆内存上限的 `LruCache`。
4. **零重度全屏模糊**：不采用逐帧全屏 RenderEffect/AGSL 卷积；玻璃感由半透明填充 + 渐变高光描边 + 阴影 + 极光背景实现；底部标签栏使用高不透明度磨砂，避免文字透底干扰可读性。后续如需真背景模糊，可在 Android 12+ 以 Haze/RenderEffect 作为可选增强而不影响低端机。
5. **数据访问**：SQLite 事务批量写入；书目包安装一次性事务替换并清理孤儿记录；内存 `StateFlow` 快照避免重复查询。
6. **包体与启动**：Release 开启 R8 + 资源压缩；无 Hilt/KSP/Room 注解处理；图片体积受控；首启仅解析 4 个默认书目包（40 题）与复制/读取资源。
7. **可访问性**：44–54dp 触控目标；图标按钮带 `contentDescription`；开关/分段/滑块带语义角色；文本支持系统字体缩放（关键卡片留自适应高度）；对比度遵循 Light/Dark 语义色。

## 4. 信息架构

底部为 4 个一级页面（悬浮玻璃标签栏）：

1. **首页 `home`**：连续天数、今日目标 Hero / 继续上次练习、四个快捷入口、每日一题（配图）、按考试刷题、书目进度；
2. **题库 `library`**：搜索、导入入口；三个分段：
   - **考试**：随机组卷 + 日常刷题 / 考研 / 教资 / 教招；
   - **书目**：默认 + 导入书目卡片，进入书目详情；
   - **模块**：按覆盖书目数/题量排序的知识模块，支持“同模块跨书联刷”；
3. **记录 `records`**：统计 / 错题本 / 收藏；统计含正确率环、累计作答、连续天数、近 7 天柱状图、学习概览、章节掌握、最近作答；
4. **设置 `settings`**：主题模式、强调色、每日目标、自动下一题、选项乱序、触感反馈、导入书目包、导出备份、恢复内置书目、清除学习记录、关于。

二级/流程页面：

- **书目详情 `book/{bookId}`**：渐变 Hero + 学习进度环、整书练习、单元列表（单元练习入口）、覆盖模块（跨书联刷入口）、书目信息；导入书目可删除；
- **练习设置 Sheet**：题量（10/20/全部）、出题顺序（随机/顺序）；
- **答题页 `practice/{sessionId}`**：题号进度、收藏、作者/出处标签、题干、作品图（可点开大图缩放）、选项卡片、提交/下一题、答题反馈 + 逐条解析与引用、解析出处弹窗、退出确认；
- **成绩页 `result/{sessionId}`**：正确率环、评语、答对/答错/用时、错题回顾（含依据书目摘要，可打开题目详情）、重练错题、返回首页；正确率 ≥75% 触发彩带；
- **弹层**：题目详情 Sheet、出处详情 Sheet、作品大图 Dialog、导入书目包 Sheet、确认弹窗、全局玻璃 Toast。

## 5. 核心数据模型

### 5.1 关系结构

```text
Book (书目)
  └─ BookUnit (编/章/单元) ── modules: [moduleId]
ArtModule (跨书知识模块)
KnowledgePoint (知识点，标注书目与模块)
Question (题目，主归属一本书 + 一个单元)
  ├─ examTypes: [daily, postgraduate, teacher_qualification, teacher_recruitment]
  ├─ modules: [moduleId]             # 模块联刷依据
  ├─ knowledgePoints: [localKpId]
  └─ explanation: [ { text, citations: [ { bookId, bookTitle, unitId?, locator, note? } ] } ]
QuestionProgress (作答聚合：attempts / correctCount / lastCorrect / lastAnsweredAt / totalTimeMs)
Attempt (每次作答明细：sessionId / mode / selected / isCorrect / elapsedMs)
Favorite (收藏)
PracticeSession (可恢复会话：questionUids / currentIndex / correctCount / status)
Meta (内置题库版本等)
```

### 5.2 练习对象（Scope）与选题算法

`PracticeScope(kind, id, secondaryId, title, subtitle)`，`ScopeKind`：

| 类型 | 筛选逻辑 |
| --- | --- |
| `EXAM` | 题目的 `examTypes` 包含所选考试 |
| `BOOK` | 题目主归属 `bookId` |
| `UNIT` | 题目主归属 `bookId` 且 `unitId` 匹配 |
| `MODULE` | 题目的 `modules` 包含所选模块 → **天然覆盖多本书** |
| `RANDOM` | 全部题目 |
| `WRONG` | `progress.lastCorrect == false`，按最近答错时间倒序 |
| `FAVORITES` | 收藏集合内题目，按收藏时间倒序 |
| `DAILY` | 当日确定性题目：优先从含配图的题目池按 `epochDay % pool.size` 选取 |

排序与抽取：`PracticePlanner.selectQuestions` 纯函数；支持随机（带种子）或顺序，按题量截断；每日一题固定 1 题。纯函数已用单元测试覆盖。

选项顺序：VM 内按 `question.uid + sessionId` 种子稳定洗牌（判断题除外）；正确答案按选项 ID 比对，不受洗牌影响；讲解中的“正确答案”显示选项文本而非字母。

### 5.3 逐条可溯源解析模型

- 每道题必须包含 `explanation[]`，至少 1 条；
- `explanation[]` 每一项是一條“关键解析”，**必须**带 `citations[]`，不允许空引用；
- 引用字段：
  - `bookId`（缺省为本书）、`bookTitle`（缺省为当前书名）；
  - `unitId`（本书内单元时校验存在，可自动生成 `书名 · 单元名` 定位）；
  - `locator`（人类可读出处位置，如“第四编 五代宋元美术 · 郭熙与《林泉高致》”）；
  - `note`（可选补充说明）；
- UI：答题反馈/题目详情逐条编号展示，每条解析下方显示引用药丸（书名 + 出处位置）；点击可打开「解析依据」面板，展示书目作者、出版信息与定位；
- 跨书解析：支持 `bookId` 指向其他书目（内置示例中已有多处《中国美术简史》↔《艺术学概论》↔《外国美术简史》↔《义务教育艺术课程标准》互证）；
- 未来扩展：可在不改变题目结构的前提下，把 `locator` 细化到页码/节，把 `quote` 原文摘录与知识点清单条目关联；同一知识点跨书命中时可自动生成“多书共提”汇总。

## 6. 书目包与 GitHub 导入设计

- 规范标识：`arthistory.book-package/1`（单本书一个 JSON 清单，图片可随 ZIP 打包或通过 HTTPS 下载）。
- 发布方式（应用均支持）：
  1. GitHub 仓库根目录（或 `/tree/<branch>/<path>` 目录）放置 `book-package.json`（兼容 `manifest.json`）；
  2. 上述仓库没有描述文件时，自动读取最新 Release 中的 ZIP 资产；
  3. GitHub Release 标签页链接、Release 资源直链（`/releases/download/...zip`）、`blob` 源码链接；
  4. `raw.githubusercontent.com/.../book-package.json` 或任意 HTTPS 的 `.json` / `.zip` 地址；
  5. 本地文件导入：`.zip`（推荐，可含配图）或 `.json`（图片必须为绝对 HTTPS 地址）。
- 导入流程：解析链接 → 下载清单/压缩包 → 全量校验（schema、ID、选项、答案、考试类型、单元、模块、解析引用）→ 配图下载/校验并写入 `filesDir/packages/<bookId>/` → SQLite 事务替换书目、单元、模块、知识点、题目 → 清理孤儿进度 → 刷新 UI → 展示结果并跳转书目详情。
- 安全与稳健性：仅允许 HTTPS（测试构造器可放开 HTTP 用于本地 MockWebServer）；清单 ≤5MB、ZIP ≤100MB、解压后 ≤150MB/≤2500 文件、单图 ≤8MB；拒绝 `..`/绝对路径/盘符/空字符 ZIP 路径；不执行任何代码；不能覆盖内置书目 ID；单本书重新导入时保留同 ID 题目的作答进度、错题与收藏；删除导入书目同步清理题目数据、学习记录与配图目录。
- 详细格式与发布教程见 `docs/book-package-format.md`，可运行示例见 `samples/book-package/`。

## 7. 默认书目与示例题库（本轮测试用）

内置默认书目（`app/src/main/assets/default-bank/` 按 01–04 顺序加载；每本都是一个合法的 `arthistory.book-package/1` 包）：

| 顺序 | book.id | 书目 | 版本信息 | 示例单元/题量 |
| --- | --- | --- | --- | --- |
| 01 | `cn-art-brief` | 《中国美术简史》 | 新修订本，中央美术学院美术史系中国美术史教研室 编著，中国青年出版社，2010 | 4 单元 / 12 题 / 6 图 |
| 02 | `world-art-brief` | 《外国美术简史》 | 彩插增订版，中央美术学院人文学院美术史系外国美术史教研室 编著，中国青年出版社，2014 | 5 单元 / 14 题 / 10 图 |
| 03 | `art-intro-peng` | 《艺术学概论》 | 第5版，彭吉象 著，北京大学出版社，2019 | 5 单元 / 8 题 |
| 04 | `arts-curriculum-2022` | 《义务教育艺术课程标准》 | 2022年版，中华人民共和国教育部 制定，北京师范大学出版社，2022 | 2 单元 / 6 题 |

示例题统计（共 40 题）：

- 题型：单选 22、多选 12、判断 6；
- 考试覆盖：日常刷题 40、教师资格 28、考研 27、美术教师招聘 25；
- 配图：16 题（16 幅公版作品，来自本地 Art-Archive 美术作品库，等比压缩至最长边 1280px / JPEG q80 / 总大小约 2.5MB；来源与授权见 `docs/ARTWORK_CREDITS.md`）；
- 引用：全部 40 题、全部关键解析条目均带 ≥1 条引用；共 16 个知识模块，其中 9 个覆盖 ≥2 本书（跨书联刷）：`song-yuan-art`、`renaissance-art`、`art-origin`、`ming-qing-art`、`plastic-arts`、`art-appreciation`、`art-function`、`curriculum-literacy`、`wei-jin-tang-art`；
- 说明：示例内容为功能测试用，书目定位采用“编/章 + 主题”级，不含虚构页码；后续以用户提供的书目知识点清单为准进行勘误与扩充。

> 版权与引用提示：示例题依据公开出版教材的通行学科知识编写，引用仅标注书目与章节主题；正式题库扩充时建议逐条对照原书页码/原文并由人工复核。

## 8. 后续接入完整图片与书目知识点清单（预留工作流）

1. **图片侧**：继续使用 `tools/compress_artworks.py`（或扩展批量清单），从 Art-Archive manifest 读取路径/授权，统一输出 1280px q80 JPEG 与 credits 表；也可作为书目包 `images/` 随 GitHub 发布。
2. **知识点侧**：将书目单元/章节拆分为 `BookUnit`，把知识点清单映射为 `KnowledgePoint`（含 modules、keywords，可扩展 page/quote 字段）；题目关联知识点，每条解析引用具体知识点条目或章节定位。
3. **题目侧**：按 `arthistory.book-package/1` 拆成单书 JSON 包（或整包发布在 GitHub），校验器会阻塞“无出处解析/无效答案/未知考试类型”等问题。
4. **多书共提**：同一 `moduleId` 下汇总各书知识点与题目，即可在「模块」页看到覆盖书目与跨书联刷；后续可在出处面板展示“本书目第 X 章 + 其他书目第 Y 章也提及”的共引列表。
5. **数据迁移**：`BookUnit` / `Question` / `Citation` 模型可增量扩展字段（如 page、quote、kpRefs），旧书目包保持向后兼容。

## 9. 测试与验收

- **纯逻辑单测**（20 项）：书目包解析与校验（含内置 4 本书与示例包、缺失引用、答案非法、schema 错误、未知单元/考试类型）、选题器（考试/书目/单元/模块/错题/收藏/随机/每日）、统计计算（连续天数、最佳连续、周柱状、正确率、时长格式）。
- **导入测试**（Robolectric + MockWebServer）：本地 ZIP 安装+图片落盘+重新导入保留进度、ZIP 路径穿越拦截、内置书目 ID 冲突拦截、远程 JSON 相对图片下载、远程 ZIP 安装/更新、纯 HTTP 拦截、示例包合法。
- **界面流程测试**（Robolectric Native Graphics + Compose UI Test + Roborazzi）：真实启动 → 首页/题库/书目/模块/记录/设置截图；完整答题流程（顺序单元 5 题：单选配图、单选、多选答错、判断、成绩页 80%、错题本 1 题、收藏 1 题）；解析出处弹窗；题目详情；深色模式；导入面板与帮助展开。
- **真机验证（Android 17）**：通过 UiAutomator 无障碍操作在真机执行完整流程（书目 → 单元练习 → 配图题/多选题/判断题 → 解析与出处弹层 → 成绩页 → 记录/错题/收藏 → 浅色切换 → 导入面板），全部通过；冷启动约 0.55s，全流程 50/90/95/99 分位帧耗时 8/10/14/36 ms、Janky 帧 0.04%，正常启动 PSS 约 169MB。
- **构建验证**：`assembleDebug` 生成 23 MB 调试 APK；`assembleRelease`（R8 + 资源压缩）生成 4.3 MB 未签名发布 APK 并通过 lintVital；29 项本地自动化测试与真机全流程测试全部通过。

## 10. 迭代路线（后续版本建议）

| 阶段 | 内容 |
| --- | --- |
| v0.2（内容接入） | 导入完整书目知识点清单与高清压缩图；题目扩充；页码/原文摘录级引用；多书共提汇总；答案/解析人工校验流程 |
| v0.3（学习增强） | 艾宾浩斯复习队列、收藏/错题笔记、搜索历史、模拟考试模式（计时交卷）、题目报错反馈导出 |
| v0.4（同步与生态） | 学习数据导入（备份恢复）、书目包版本更新提示与一键更新、GitHub 仓库订阅、书目包制作辅助工具（Markdown/Excel → JSON） |
| v1.0（发布） | Baseline Profile、Macrobenchmark 性能基线、无障碍精修、平板/横屏布局、签名发布与 GitHub Release |

> 注：v0.2 之后的范围需等待用户提供完整图片与书目知识点清单后再细化排期。

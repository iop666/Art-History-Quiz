# 书目包格式规范 v1.3（`arthistory.book-package/1`）

> 适用范围：ArtHistoryQuiz（安卓端）内置书目、本地导入、GitHub 书目包，以及公开仓库 `iop666/Art-Books` 发布的所有书籍。
> 兼容性：`schema` 仍为 `"arthistory.book-package/1"`；v1.1/v1.2/v1.3 仅新增可选字段、索引与显示约定，旧版 v1 书目包可正常导入。

「艺术史刷题」以**单本书**为一个书目包单位。一个书目包是一份 `book-package.json`（或 `manifest.json`）描述文件，可附带 `cover.jpg` 与 `images/` 配图目录，通过 ZIP、GitHub 链接或在线书库（Art-Books）发布与导入。

- 可运行示例：`samples/book-package/`（含配图与跨书引用）
- 内置默认书目固定为三本：`00-art-theory.json`（《艺术学概论》标准题库与知识基座）、`01-cn-art-brief-standard.json`（《中国美术简史》标准题库）、`03-world-art-brief.json`（《外国美术简史》标准题库）。APK 不再内置任何 AI 题库包。
- 构建工具：`tools/build_art_books.py`（从 OCR 底本 + 题库 JSON 生成并校验书目包与 Art-Books 仓库）

## 1. 顶层结构

```json
{
  "schema": "arthistory.book-package/1",
  "book": { "...": "书目元信息，见第 2 节" },
  "modules": [ { "id": "landscape-nature", "title": "山水与自然", "description": "跨教材共享模块", "order": 0 } ],
  "units": [ {
    "id": "cn-p4-c1",
    "title": "第一章 五代两宋的绘画艺术",
    "order": 16,
    "part": "第四编 五代宋元美术",
    "summary": "本章共 5 节……",
    "modules": ["landscape-nature", "portrait-art"],
    "sections": ["第一节 五代绘画的承前启后", "第二节 宋代绘画的繁荣兴盛"]
  } ],
  "knowledgePoints": [ {
    "id": "cn-p4-c1-s4",
    "title": "宋代山水画家和作品",
    "unitId": "cn-p4-c1",
    "summary": "……",
    "content": "核心概述：……\n\n关键要点：\n1. ……",
    "keywords": ["郭熙", "林泉高致", "三远法"],
    "modules": ["landscape-nature"],
    "difficultyIndex": 58
  } ],
  "knowledgeDirectory": [ {
    "id": "kb-p1-p1-kp01",
    "sourceId": "cn-book::kp::p1::p1-kp01",
    "title": "史前美术的起源、实用与审美",
    "partId": "p1",
    "partTitle": "第一编 史前及先秦美术",
    "chapterIds": ["cn-p1-c1"],
    "chapterTitles": ["第一章 史前及先秦美术"],
    "sectionTitles": ["第一节 旧石器的造型与发展", "第二节 旧石器时代晚期的装饰品和刻画艺术品"],
    "summary": "……",
    "keyPoints": ["……"],
    "commonConfusions": ["……"],
    "evidenceBoundaries": "……",
    "details": [{ "title": "背景", "text": "……" }],
    "atomCount": 12,
    "sortOrder": 0,
    "modules": ["origins-art", "chinese-craft"]
  } ],
  "questions": [ { "...": "见第 5 节" } ]
}
```

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `schema` | 是 | 固定为 `"arthistory.book-package/1"`，其他值直接拒绝 |
| `book` | 是 | 书目元信息对象 |
| `modules` | 建议 | 本书涉及的模块目录和本书归属；未声明但被引用的模块会以 `id` 作为标题占位 |
| `units` | 是 | 0–300 个章节/单元；AI 占位空包允许为 0 |
| `knowledgePoints` | 建议 | 0–2000 个知识点；推荐每个小节至少 1 条 |
| `knowledgeDirectory` | 否 | 面向阅读与跳转的层级知识目录（编→章→节→知识主题）；旧包缺省时 App 回退到 `knowledgePoints` 分组 |
| `questions` | 是 | 0–5000 道题；AI 占位空包允许为 0 |

## 2. `book` 字段

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `id` | 是 | 全局唯一书目 ID，正则 `^[A-Za-z0-9][A-Za-z0-9_-]{0,63}$`。内置书目 `cn-art-brief`、`world-art-brief` 受保护，外部导入不得覆盖 |
| `title` | 是 | **只写书名**，如“中国美术简史”；不得把“标准题库”“AI题库”拼进主书名 |
| `subtitle` | 否 | 次级说明，如版次副标题或“标准题库”“AI题库”；界面显示层级必须低于主书名 |
| `authors` | 建议 | 字符串数组，如 `["中央美术学院美术史系中国美术史教研室 编著"]` |
| `publisher` / `year` | 建议 | 出版社、出版年份（用于出处面板与详情页），以**最新版次版权页**为准 |
| `edition` | 否 | 版次与印次说明，如 `2010年6月第2版（2012年7月第18次印刷）`；App 与出版社、年份一起显示 |
| `isbn` | 否 | ISBN（带连字符），如 `978-7-5006-4650-1` |
| `category` | 否 | 分类中文名，如“中国美术史”“外国美术史” |
| `bankType` | 否 | 题库类型：`standard` 标准题库、`ai` AI 题库；旧混合包仅兼容使用 `mixed`。App 将其渲染为低于书名的次级标签，不写入解析依据书名 |
| `seriesId` | 否 | 同一本教材拆分题库时的系列键，如 `cn-art-brief`；每个子包仍使用独立 `book.id`，模块页按系列统计教材数 |
| `description` | 否 | 书目简介（显示在详情页与在线书库） |
| `cover` | 否 | `{ "from": "#124C9C", "to": "#6FB4FF" }`，无封面图时的渐变兜底 |
| `coverImage` | 否 | 封面图路径，见第 2.1 节 |
| `version` | 否 | 书目包版本号（语义化版本，内容/题目变更时递增） |
| `updatedAt` | 推荐 | 内容最后更新日期，格式 `YYYY-MM-DD`，用于区分新旧包并在 App 内展示 |
| `repoUrl` | 否 | 发布仓库地址；通过 GitHub 链接导入时自动记录 |

### 2.0 题库来源拆分规则（内置包只保留标准/知识内容）

包格式继续兼容来源拆分，但应用内置目录不再携带 AI 题库。外部导入时仍可按题目来源拆分：

- **标准题库**：只收录用户提供的真题、官方测试题、公开标准题或整理题库（例如《中国美术简史·客观题精炼》），设置 `book.bankType = "standard"`，`book.title` 仍只写书名，“标准题库”作为次级标签显示；每道题应尽量保留 `sourceRef` 等来源信息。
- **AI 题库（仅外部可选）**：只收录模型生成的练习题、变式题与跨章节题，设置 `book.bankType = "ai"`；该类型可由用户自行导入，但不再随 APK 内置。
- 两个子包使用不同 `book.id`（如 `cn-art-brief-standard`、`cn-art-brief-ai`）和同一个 `seriesId`（如 `cn-art-brief`），以便书目库成组展示和后续统计。
- 两个子包各自维护自己的 `units`、`knowledgePoints` 与 `questions`；解析引用（`citations[].bookId`）必须指向本包自己的 `book.id`，不得继续引用旧合并包 ID。
- 旧版 `mixed` 合并包仅作向后兼容读取，不再作为新生产目标。

### 2.1 封面图 `coverImage`

| 写法 | 适用场景 | 行为 |
| --- | --- | --- |
| `asset://covers/<id>.jpg` | 仅内置默认书目 | 读取 APK assets；外部包禁止 |
| `cover.jpg` 或 `covers/xxx.jpg`（相对路径） | 在线书库 / ZIP / GitHub | 相对 `book-package.json` 所在目录解析并下载/解压到书目私有目录，离线可用 |
| `https://...` | 本地 JSON 或 GitHub | 下载并以 `remote/<sha1>.<ext>` 保存后改写为相对路径 |

封面规格：480×640（3:4）竖版 JPEG，建议 quality 80–85、≤150KB；详情页与书库卡片按 3:4 圆角显示，缺省时回退 `cover` 渐变色封面。

## 3. `modules` / `units` / `knowledgePoints`

### 3.1 `modules[]`

```json
{
  "id": "religious-art",
  "title": "宗教美术",
  "description": "本书中的宗教美术专题",
  "order": 4
}
```

- **模块（module）是跨教材联刷的核心键**：不同教材只要使用相同的 `module.id`，就会在「题库 → 模块」中归并，并把多套教材的题目放在一起练习。
- 书目包内的 `modules[]` 同时声明“本书包含哪些模块”。App 内部保存两层接口：全局 `ArtModule` 保存共享 id/title/description/order；本书 `BookModule` 保存 `bookId → moduleId` 归属及本书展示信息，不能用全局表代替书目归属。
- `description` 与 `order` 可选；只写字符串 `"landscape-nature"` 也兼容为仅声明归属。App 会按 `order` 展示本册模块，并按 `module.id` 聚合跨教材模块。
- 模块归属由 `modules[]`、`units[].modules`、`knowledgePoints[].modules`、`knowledgeDirectory[].modules` 和 `questions[].modules` 共同补齐；任一位置引用但顶层未登记时，App 会回退注册。
- 同一教材拆成标准题库/AI 题库时，两包用相同 `book.seriesId`；模块页按 `seriesId` 统计“教材套数”，不会把同一本教材的两个题库误算成两本书。不同教材共享同一模块 ID 才显示“多书联刷”。
- 模块 ID 使用稳定英文 slug。内置三本教材已使用的共享模块：

| 模块 ID | 中文标题 |
| --- | --- |
| `origins-art` | 艺术起源与原始美术 |
| `ancient-civilizations` | 古代文明美术 |
| `sculpture-art` | 雕塑与公共艺术 |
| `portrait-art` | 人物画与肖像 |
| `religious-art` | 宗教美术 |
| `art-theory` | 美术理论与鉴赏 |
| `landscape-nature` | 山水与自然 |
| `printmaking-art` | 版画与印刷图像 |
| `modern-art` | 现代与当代美术 |
| `craft-design` | 工艺与设计 |
| `chinese-craft` | 中国工艺美术 |
| `chinese-painting` | 中国绘画 |
| `chinese-calligraphy` | 中国书法 |
| `chinese-architecture` | 中国建筑 |
| `medieval-art` | 中世纪美术 |
| `renaissance-art` | 文艺复兴美术 |
| `baroque-art` | 17–18 世纪美术 |
| `19c-art` | 19 世纪美术 |
| `asian-art` | 亚洲美术 |
| `african-american-art` | 非洲与拉丁美洲美术 |
| `aesthetic-education` | 美育与艺术教育 |
| `art-categories` | 艺术分类与门类 |
| `practical-art` | 实用艺术 |
| `visual-art` | 造型艺术 |
| `expressive-art` | 表情艺术 |
| `composite-art` | 综合艺术 |
| `literature-art` | 语言艺术 |
| `art-creation` | 艺术创作 |
| `art-works` | 艺术作品 |
| `art-appreciation` | 艺术鉴赏与批评 |

新增模块请先在规范中登记，再在书目包中使用。

App 统一查询接口：

- `bookModulesOfBook(bookId)`：本书声明/使用的模块顺序与本书标题；
- `moduleIdsOfBook(bookId)`：由模块归属、单元、知识点、知识主题和题目合并出的稳定列表；
- `booksForModule(moduleId)` / `moduleSeriesKeys(moduleId)`：跨教材覆盖范围；
- `questionsOfBookModule(bookId, moduleId)`：本书模块题量；
- `knowledgeTopicsOfModule(moduleId)` / `knowledgeOverviewCountOfModule(moduleId)`：模块关联的知识主题数；
- `PracticeScope(MODULE, id, secondaryId = bookId)`：模块练习可按单书收窄，`secondaryId` 为空时进行跨教材联刷。

### 3.2 `units[]`

```json
{
  "id": "w-c2",
  "title": "第二章 欧洲中世纪美术",
  "order": 2,
  "part": "",
  "summary": "本章共 5 节。……",
  "modules": ["religious-art", "medieval-art"],
  "sections": ["第一节 早期基督教美术", "第二节 拜占庭美术", "第三节 蛮族艺术和加洛林文艺复兴", "第四节 罗马式美术", "第五节 哥特式美术"]
}
```

- `id`：书目内唯一 slug（内置规则：中国美术史 `cn-p{编}-c{章}`，外国美术史 `w-c{章}`）。
- `title` 必填；`order` 默认按数组顺序；`summary` 显示在章节卡片。
- `part`：所属编/部标题（中国美术史为“第X编 …”，外国美术史留空）。
- `sections`：该章**完整小节目录**（含“第X节”），数组下标 + 1 对应小节序号；用于章节卡片目录预览、题目引用定位以及知识点 ID 对齐。
- `modules` 可选；题目未写 `modules` 时继承所属单元的 `modules`。

### 3.3 `knowledgePoints[]`

```json
{
  "id": "cn-p4-c1-s4",
  "title": "宋代山水画家和作品",
  "unitId": "cn-p4-c1",
  "summary": "北宋山水以荆浩、关仝、李成、范宽、郭熙等为代表……",
  "content": "核心概述：……\n\n关键要点：\n1. ……\n2. ……\n\n易混辨析：……",
  "keywords": ["郭熙", "林泉高致", "三远法"],
  "modules": ["landscape-nature"],
  "difficultyIndex": 58,
  "path": ["第四编 五代宋元美术", "第一章 五代两宋的绘画艺术", "第四节 宋代山水画家和作品"],
  "importance": "重点",
  "priority": 2,
  "keyPoints": ["北宋山水以荆浩、关仝、李成、范宽、郭熙等为代表……"],
  "sourceExcerpt": "教材原文摘录，最多 1200 字……",
  "relatedKnowledgePoints": ["cn-p4-c1-s3", "cn-p4-c2-s1"]
}
```

| 字段 | 必填 | 规则 |
| --- | --- | --- |
| `id` | 是 | 书目内唯一；推荐 `{unitId}-s{小节序号}`，与目录小节一一对应 |
| `title` | 是 | 小节标题（去掉“第X节”前缀，如“宋代山水画家和作品”） |
| `unitId` | 否 | 所属单元 ID；用于按章节聚合、关联题目与难度统计 |
| `summary` | 是 | 1–2 句核心摘要，显示在卡片折叠态 |
| `content` | 否 | 完整知识点正文（`summary` 缺省时回退为它）；展开态显示 |
| `keywords` | 否 | 2–8 个检索关键词/人名/作品名，参与搜索 |
| `modules` | 否 | 继承所属单元的 `modules` |
| `difficultyIndex` | 否 | 0–100 整数，0 表示按无指数处理；评分标准见《知识点提取与难度评级规范》 |
| `path` | 推荐 | 从编、章到节的规范目录路径 |
| `importance` / `priority` | 推荐 | 重点等级与 1–3 优先级：拓展、基础、重点、核心重点 |
| `keyPoints` | 推荐 | 展开后逐条展示的重点要点 |
| `sourceExcerpt` | 推荐 | 与知识点对应的教材原文摘录 |
| `relatedKnowledgePoints` | 推荐 | 可能关联的本书知识点 ID，用于横向比较与跳转 |

### 3.4 `knowledgeDirectory[]`（可选，推荐）

`knowledgePoints` 继续承担题目过滤、引用和作答统计的稳定节级 ID；`knowledgeDirectory` 承担知识基座产出的阅读型目录。两者并存，旧书目包无需迁移。

| 字段 | 必填 | 规则 |
| --- | --- | --- |
| `id` | 是 | 包内唯一安全 ID（字母、数字、`-`、`_`） |
| `sourceId` | 推荐 | 知识基座中的原始 ID，保留外部可追溯性 |
| `title` | 是 | 知识主题名称 |
| `partId` / `partTitle` | 推荐 | 编级定位；App 目录第一层 |
| `chapterIds` / `chapterTitles` | 推荐 | 章级定位；App 目录第二层 |
| `sectionTitles` | 推荐 | 小节名称；展开主题时逐条显示，不得把所有小节拼成一段 |
| `level` | 否 | `part_level` / `cross_chapter` 等知识基座级别 |
| `summary` | 推荐 | 折叠态摘要 |
| `keyPoints` | 推荐 | 核心要点 |
| `commonConfusions` | 推荐 | 易混点 |
| `evidenceBoundaries` | 推荐 | 证据边界 |
| `details` | 推荐 | `[{ "title": "背景", "text": "……" }]` 的结构化展开内容 |
| `atomCount` | 否 | 对应知识原子数量 |
| `sortOrder` | 否 | 目录排序 |
| `modules` | 推荐 | 关联的模块 ID 数组；App 用于模块页知识主题统计与模块筛选。缺省时可按 `chapterIds` 对应单元的 `modules` 回退推导 |

App 约定：

1. 有 `knowledgeDirectory` 时，知识点总览按“编→章→知识主题”显示，默认只展开第一编且章节收起；顶部提供可点击的编/章跳转目录。外层只保留目录，点击主题进入独立详情子页，不在总览内展开摘要、详解和证据正文。
2. 没有该字段时，回退为按 `units.part → units.title → knowledgePoints` 分组，仍保持层级。
3. 题目的 `explanation[].citations[].bookTitle` 只允许书名；解析依据 UI 不显示“标准题库/AI题库”等题库类型词。
4. “每日知识了解”优先从有内容的 `knowledgeDirectory` 主题中按 06:00 周期稳定抽取，并跳转到知识主题详情；书目没有该字段时才回退节级 `knowledgePoints`。

## 4. 答案与选项顺序规则（强约束）

> **题目选项不得以固定顺序存储、展示或依赖位置判分。**

- `options[].id` 使用**无语义不透明 ID**（推荐 `o1`、`o2`……），禁止使用 `A/B/C/D` 等字母作为 ID，禁止在题干/解析中以“选项 A”指代答案。
- `answer` 存正确选项的 ID 数组，不存下标；单选/判断恰好 1 个，多选至少 2 个，全部必须存在于 `options[].id`。
- App 每次加载题目时按 `hash(uid + sessionId)` 稳定乱序展示选项，同一题在不同会话中的顺序不同；解析中的“正确答案”直接显示正确选项文本。
- 判断题固定 `options = [{"id":"o1","text":"正确"},{"id":"o2","text":"错误"}]`，`answer` 仍按 ID 判定；展示顺序同样会被打乱。

## 5. `questions[]`

```json
{
  "id": "cn-017",
  "type": "single",
  "stem": "如图为北宋画家郭熙的《树色平远图》。下列画论著作中，最能集中体现其山水画创作主张的是？",
  "image": {
    "src": "images/guo-xi-shuse-pingyuan.jpg",
    "alt": "郭熙《树色平远图》",
    "caption": "郭熙《树色平远图》，绢本水墨，北宋，美国大都会艺术博物馆藏",
    "credit": "Public Domain / CC0 (The Met Open Access)",
    "sourceUrl": "https://www.metmuseum.org/art/collection/search/39668"
  },
  "options": [
    { "id": "o1", "text": "《林泉高致》" },
    { "id": "o2", "text": "《画云台山记》" },
    { "id": "o3", "text": "《历代名画记》" },
    { "id": "o4", "text": "《苦瓜和尚画语录》" }
  ],
  "answer": ["o1"],
  "difficulty": 2,
  "difficultyIndex": 56,
  "examTypes": ["daily", "postgraduate", "teacher_qualification"],
  "unitId": "cn-p4-c1",
  "modules": ["landscape-nature", "art-theory"],
  "knowledgePoints": ["cn-p4-c1-s4"],
  "explanation": [
    {
      "text": "《林泉高致》由郭熙之子郭思整理成书，提出“三远法”……",
      "citations": [
        { "unitId": "cn-p4-c1", "knowledgePointId": "cn-p4-c1-s4", "locator": "第四编 五代宋元美术 · 第一章 五代两宋的绘画艺术 · 第四节 宋代山水画家和作品" }
      ]
    }
  ],
  "tip": "郭熙 = 《林泉高致》 + 三远法。"
}
```

| 字段 | 必填 | 规则 |
| --- | --- | --- |
| `id` | 是 | 书目内唯一 slug（内置：中国 `cn-001`…，外国 `w-001`…）；应用内 UID 为 `<book.id>::<id>` |
| `type` | 是 | `single` 单选 / `multiple` 多选 / `true_false` 判断 / `fill_blank` 填空 / `term_definition` 名词解释 / `short_answer` 简答 / `essay` 论述 |
| `stem` | 是 | 题干，≤2000 字；配图题统一使用“如图”，多图使用“图一、图二”；禁止使用上、下、左、右图 |
| `image` / `images` | 否 | 支持单图对象或图片数组；`src` 必填，`alt`/`caption`/`credit`/`sourceUrl` 可选。作答前隐藏注释，答案/背题模式显示；App 按真实比例在 120–380dp 高度内完整显示 |
| `options` | 是 | 2–8 个 `{id,text}`，`id` 唯一且 ≤16 字符；遵循第 4 节不透明 ID 规则 |
| `answer` | 是 | 正确选项 ID 数组 |
| `difficulty` | 否 | 1 基础 / 2 进阶（默认）/ 3 挑战 |
| `difficultyIndex` | 否 | 0–100 整数；0 时按 `difficulty` 映射为 35/55/75 |
| `variant` | 推荐 | `standard` 标准问法、`advanced` 进阶辨析、`hard` 难问法、`trap` 挖坑判断 |
| `examTypes` | 是 | 多值考试/真题形式标签，至少 1 个：`daily` 日常刷题、`postgraduate` 考研、`teacher_qualification` 教师资格考试、`teacher_recruitment` 美术教师招聘。允许多个值并存，例如同一题同时为 `["postgraduate","teacher_qualification"]`；新增考试形式只追加独立代码，不覆盖旧值。只有确有对应考试归属或真题来源时才可加 `postgraduate` 等真实考试标签，不能因为“适合某考试”而加标签。该字段与记录学校年份的 `examSource` 分离。 |
| `unitId` | 是 | 必须引用本书 `units` 中存在的 `id` |
| `modules` | 否 | 缺省继承单元 `modules`；为空回退 `[unit.id]` |
| `knowledgePoints` | 否 | 引用本书 `knowledgePoints[].id` 列表 |
| `explanation` | 是 | 至少 1 条；每条必须有非空 `text` 与非空 `citations`；引用应带 `knowledgePointId`，便于查看要点与原文 |
| `referenceAnswer` | 填空题必填；主观题当前可暂缺 | 填空题的标准答案、主观题的参考答案；`fill_blank` 不得再携带 `options` 或选项 ID `answer`。主观题答案质量复核期间允许先接入题干、教材定位解析与知识点关系，通过审核后再补入参考答案 |
| `scoringPoints` | 否 | 主观题评分要点或填空题可接受答案变体 |
| `examSource` | 推荐 | 固定真题出处记录，例如“成都大学2022年；扬州大学2020年”或“考前押题模拟试卷一（模拟试题）”；App 在答案解析下方以“真题出处”标签显示，不混入题干 |
| `tip` | 否 | 记忆提示，显示在解析底部提示卡 |

### 5.1 引用（citations）——每题每条解析必须可溯源

```json
{
  "bookId": "cn-art-brief",
  "bookTitle": "中国美术简史",
  "unitId": "cn-p4-c1",
  "locator": "第四编 五代宋元美术 · 第一章 五代两宋的绘画艺术 · 第四节 宋代山水画家和作品"
}
```

- **强制规则**：`explanation[]` 的每一项都必须有至少 1 条 citation；缺失会直接导致整包校验失败。
- `bookId` 省略时默认当前书目；`bookTitle` 省略时自动取当前书名。引用本书时只需写 `unitId` + `locator`。
- 引用其他书目（跨书互证）：填写 `bookId` + `bookTitle`，并提供 `locator`。目标书目未安装时，界面仍显示 `bookTitle + locator` 并提示未安装。
- `locator` 统一格式：
  - 中国美术史：`第X编 … · 第X章 … · 第X节 …`
  - 外国美术史：`第X章 … · 第X节 …`
- **不得编造页码、原文字句或版本**；所有引用以底本目录与实际正文为准。

## 6. 图片来源与处理规则

| `src` 形式 | 适用场景 | 导入行为 |
| --- | --- | --- |
| 相对路径 `images/xxx.jpg` | 在线书库 / GitHub / ZIP | 相对 `book-package.json` 目录解析下载或从 ZIP 解压；保存到 `filesDir/packages/<bookId>/images/...`，离线可用 |
| 绝对 HTTPS 链接 | 本地 JSON / GitHub | 下载并保存后改写为相对路径 |
| `asset://...` | 仅内置默认书目 | 外部书目包**禁止**使用，会报错 |

- 单张图片 ≤8MB；清单 ≤5MB；ZIP ≤100MB（解压后 ≤150MB 且 ≤2500 文件）。
- 移动端配图建议最长边 1280px、JPEG quality 80、单张 ≤400KB；App 以 4:3 固定比例占位、`Fit` 完整显示，点击可查看大图，作答前隐藏注释文字。
- 仅使用公有领域 / CC0 / 开放许可图片，`image.credit` 与 `image.sourceUrl` 必须标注来源与授权。
- 路径不得为绝对路径，不得包含 `..`、`.`、盘符、`:`、空字符；ZIP 内路径同样校验。

## 7. Art-Books 在线书库目录结构

公开仓库 `iop666/Art-Books`（默认分支 `main`）作为应用内「在线书库」数据源：

```text
Art-Books/
├─ index.json                              # 分类与书目索引（arthistory.art-books-index/1）
├─ README.md
├─ docs/
│  ├─ book-package-format.md               # 本规范
│  └─ KNOWLEDGE_EXTRACTION_WORKFLOW.md     # 知识点提取与题库制作规范
└─ books/<category>/<book-id>/
   ├─ book-package.json                    # schema = arthistory.book-package/1
   ├─ cover.jpg                            # 480×640 封面
   └─ images/*.jpg                         # 仅随包携带本题库实际引用的压缩配图
```

分类目录：`chinese-art-history`（中国美术史）、`world-art-history`（外国美术史），后续可扩展。

### 7.1 `index.json`（`arthistory.art-books-index/1`）

```json
{
  "schema": "arthistory.art-books-index/1",
  "repo": "iop666/Art-Books",
  "branch": "main",
  "updatedAt": "2026-12-20",
  "categories": [
    {
      "id": "chinese-art-history",
      "title": "中国美术史",
      "description": "中国美术通史、断代史与专题书目",
      "books": [
        {
          "id": "cn-art-brief",
          "title": "中国美术简史",
          "subtitle": "新修订本",
          "authors": ["中央美术学院美术史系中国美术史教研室 编著"],
          "authorsText": "中央美术学院美术史系中国美术史教研室 编著",
          "publisher": "中国青年出版社",
          "year": "2010",
          "isbn": "978-7-5006-4650-1",
          "description": "……",
          "cover": "books/chinese-art-history/cn-art-brief/cover.jpg",
          "packagePath": "books/chinese-art-history/cn-art-brief/book-package.json",
          "version": "2.1.0",
          "updatedAt": "2026-12-20",
          "questionCount": 41,
          "knowledgePointCount": 134,
          "unitCount": 33,
          "moduleCount": 14,
          "difficultyIndex": 48,
          "knowledgePoints": ["旧石器的造型与发展", "……"]
        }
      ]
    }
  ]
}
```

- `categories[].books[]` 必填：`id`、`title`、`packagePath`、`cover`；推荐填写 `questionCount`、`knowledgePointCount`、`unitCount`、`moduleCount`、`difficultyIndex`、`version`、`knowledgePoints`（标题数组，供书库外展示所含知识点）。
- 客户端优先从公开仓库的 raw 文件地址读取索引、书目包、封面与配图，并以 GitHub Contents API 或 Release 资源作兼容回退。公开书库不需要用户配置 Token 或 GitHub 账号。
- 单文件需 ≤1MB（GitHub Contents API 直出原始内容的上限）；大型配图请保持当前压缩规范（单张 ≤400KB），更大文件请改用 ZIP Release 发布。
- `coverVersion`、`description` 等为可选展示字段；加载失败时保留应用内置书目。

## 8. 发布与导入流程

1. **生成**：在项目根目录运行
   ```bash
   python tools/build_art_books.py --ocr-dir "<OCR语料目录>" --repo-out "<Art-Books 工作副本目录>"
   ```
   同时更新内置默认题库 `app/src/main/assets/default-bank/`、封面 `assets/covers/`，并生成 Art-Books 仓库布局。
2. **校验**：脚本会强制校验每题题型、选项数、答案索引、引用小节存在性、难度指数范围、模块合法性、配图 slug 存在性，并输出每本书的单元/小节/知识点/题目/配图统计；有章节无题目或空知识点会告警。
3. **发布**：将生成目录提交到 `Art-Books`（遵循 GitHub 上传审查规范，不提交本机路径、草稿与临时文件）；更新 `index.json` 的 `updatedAt`、`version`、题量与知识点数量。
4. **导入**：
   - GitHub 书目库：在统一导入页面读取默认公开书库，也可添加其他公开 GitHub 仓库；书目录、封面与配图可直接下载安装或更新；
   - GitHub：仓库根目录、子目录链接、raw 链接、Release ZIP/资产直链；
   - 本地 ZIP/JSON：详见下文。
5. **更新与保护**：相同 `book.id` 再次导入会替换该书目的目录/知识点/题目/配图，`<book.id>::<question.id>` 不变的题目保留作答进度、错题与收藏；内置书目受保护不可删除、不可被外部包覆盖。
6. **删除导入书目**：在书目详情页删除，同时清理该书目题目、作答记录、错题/收藏、会话与 `filesDir/packages/<bookId>/` 配图。
7. **安全**：仅允许 HTTPS；OkHttp 超时 20s/35s；跟随重定向；不执行书目包中任何代码；ZIP 拒绝路径穿越、绝对路径、盘符、NUL，限制文件数与解压体积。

## 9. 最小可用示例

```json
{
  "schema": "arthistory.book-package/1",
  "book": {
    "id": "my-book",
    "title": "我的书目",
    "authors": ["作者"],
    "cover": { "from": "#334155", "to": "#94A3B8" }
  },
  "modules": [{ "id": "my-module", "title": "我的模块" }],
  "units": [{
    "id": "u1",
    "title": "第一章 示例",
    "sections": ["第一节 示例小节"],
    "modules": ["my-module"]
  }],
  "knowledgePoints": [{
    "id": "u1-s1",
    "title": "示例小节",
    "unitId": "u1",
    "summary": "示例知识点摘要。",
    "content": "核心概述：……\n关键要点：\n1. ……",
    "keywords": ["示例"],
    "modules": ["my-module"],
    "difficultyIndex": 45
  }],
  "questions": [{
    "id": "q1",
    "type": "single",
    "stem": "示例题干",
    "options": [{ "id": "o1", "text": "甲" }, { "id": "o2", "text": "乙" }],
    "answer": ["o1"],
    "difficulty": 1,
    "difficultyIndex": 35,
    "examTypes": ["daily"],
    "unitId": "u1",
    "modules": ["my-module"],
    "knowledgePoints": ["u1-s1"],
    "explanation": [{
      "text": "示例解析",
      "citations": [{ "unitId": "u1", "locator": "第一章 示例 · 第一节 示例小节" }]
    }]
  }]
}
```

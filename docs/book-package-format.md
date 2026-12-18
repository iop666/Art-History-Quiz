# 书目包格式规范 `arthistory.book-package/1`

「艺术史刷题」以**单本书**为一个书目包单位。一个书目包是一份 `book-package.json`（或 `manifest.json`）描述文件，可附带 `images/` 配图目录，通过 ZIP 或 GitHub 发布与导入。

- 可运行示例：`samples/book-package/`（`book-package.json` + `images/guo-xi-shuse-pingyuan.jpg`）
- 内置 4 本默认书目也是该格式的合法实例：`app/src/main/assets/default-bank/01-*.json` – `04-*.json`

## 1. 顶层结构

```json
{
  "schema": "arthistory.book-package/1",
  "book": { "...": "书目元信息" },
  "modules": [ { "id": "song-yuan-art", "title": "五代宋元美术" } ],
  "units": [ { "id": "u1", "title": "第四编 五代宋元美术", "order": 4, "summary": "", "modules": ["song-yuan-art"] } ],
  "knowledgePoints": [ { "id": "kp1", "title": "郭熙与《林泉高致》", "summary": "", "modules": ["song-yuan-art"], "keywords": ["郭熙"] } ],
  "questions": [ { "...": "见下文" } ]
}
```

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `schema` | 是 | 固定为 `"arthistory.book-package/1"`，其他值直接拒绝 |
| `book` | 是 | 书目元信息对象 |
| `modules` | 否（推荐） | 本书涉及的模块目录；题目/单元引用了但未在此声明的模块会自动以 `id` 作为标题占位 |
| `units` | 是 | 至少 1 个单元，最多 300 个 |
| `knowledgePoints` | 否 | 知识点定义，供后续知识图谱与关联展示使用 |
| `questions` | 是 | 1–5000 道题 |

## 2. `book` 字段

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `id` | 是 | 全局唯一书目 ID，正则 `^[A-Za-z0-9][A-Za-z0-9_-]{0,63}$`。不能与内置书目冲突（`cn-art-brief`、`world-art-brief`、`art-intro-peng`、`arts-curriculum-2022`） |
| `title` | 是 | 书目名称，如“中国美术简史” |
| `subtitle` | 否 | 版本副标题（如“新修订本”“第5版”“2022年版”） |
| `authors` | 建议 | 字符串数组（或单个字符串），如 `["中央美术学院美术史系中国美术史教研室 编著"]` |
| `publisher` / `year` | 建议 | 出版社、出版年份，用于出处面板展示 |
| `description` | 否 | 书目简介（显示在详情页） |
| `cover` | 否 | `{ "from": "#124C9C", "to": "#6FB4FF" }`，`#RRGGBB` 或 `#AARRGGBB`；缺省按 book id 自动选取渐变 |
| `version` | 否 | 书目包版本号（用于呈现/后续更新判断） |
| `repoUrl` | 否 | 书目包发布仓库地址；通过 GitHub 链接导入时也会自动记录 |

## 3. `modules` / `units` / `knowledgePoints`

### modules[]

```json
{ "id": "renaissance-art", "title": "文艺复兴美术", "description": "意大利与北方文艺复兴" }
```

- **模块（module）是跨书联刷的核心键**：不同书目只要使用相同的 `module.id`，就会在「题库 → 模块」中归并为同一模块，并把多本书的题目放在一起练习。
- 建议采用稳定的英文 slug（如 `song-yuan-art`、`renaissance-art`、`art-origin`），标题可本地化。
- 内置示例已使用的模块 ID：`pre-qin-art`、`wei-jin-tang-art`、`song-yuan-art`、`ming-qing-art`、`ancient-world-art`、`renaissance-art`、`baroque-art`、`19c-art`、`asian-art`、`art-origin`、`art-function`、`plastic-arts`、`art-creation`、`art-appreciation`、`curriculum-literacy`、`curriculum-content`。导入书目复用这些 ID 即可自动与内置题目联刷。

### units[]

```json
{
  "id": "wudai-song-yuan",
  "title": "第四编 五代宋元美术",
  "order": 4,
  "summary": "荆关董巨、北宋山水、南宋四家与元四家。",
  "modules": ["song-yuan-art"]
}
```

- `id`：书目内唯一 slug；`title` 必填；`order` 默认按数组顺序；`summary` 显示在单元卡片。
- `modules` 可选；题目未写 `modules` 时会继承所属单元的 `modules`；若单元也没有，则回退为 `[unit.id]`。

### knowledgePoints[]

```json
{
  "id": "kp-yijing",
  "title": "意境与气韵",
  "summary": "中国传统美学重视气韵生动与意境营造……",
  "modules": ["art-appreciation", "plastic-arts"],
  "keywords": ["意境", "气韵生动", "林泉高致"]
}
```

- `knowledgePoints[].id` 为书目内唯一 slug；题目通过 `knowledgePoints: ["kp-yijing"]` 关联。
- 关键词参与搜索匹配；知识点用于答题解析下方“关联知识点”和后续知识图谱扩展。

## 4. `questions[]`

```json
{
  "id": "CN-004",
  "type": "single",
  "stem": "右图为北宋画家郭熙的《树色平远图》。下列画论著作中，最能集中体现其山水画创作主张的是？",
  "image": {
    "src": "images/guo-xi-shuse-pingyuan.jpg",
    "alt": "郭熙《树色平远图》总览",
    "caption": "郭熙《树色平远图》卷（总览），绢本水墨设色，北宋，美国大都会艺术博物馆藏",
    "credit": "The Met Open Access · Public Domain",
    "sourceUrl": "https://www.metmuseum.org/art/collection/search/39668"
  },
  "options": [
    { "id": "A", "text": "《林泉高致》" },
    { "id": "B", "text": "《画云台山记》" }
  ],
  "answer": ["A"],
  "difficulty": 2,
  "examTypes": ["daily", "postgraduate", "teacher_qualification", "teacher_recruitment"],
  "unitId": "wudai-song-yuan",
  "modules": ["song-yuan-art"],
  "knowledgePoints": ["kp-guoxi-linquan"],
  "explanation": [
    {
      "text": "郭熙是北宋神宗朝画院重要山水画家……《林泉高致》提出“三远法”。",
      "citations": [
        { "unitId": "wudai-song-yuan", "locator": "第四编 五代宋元美术 · 郭熙与《林泉高致》" }
      ]
    }
  ],
  "tip": "郭熙 = 《林泉高致》 + 三远法。"
}
```

| 字段 | 必填 | 规则 |
| --- | --- | --- |
| `id` | 是 | 书目内唯一 slug；应用内题目 UID 为 `<book.id>::<id>` |
| `type` | 是 | `single`（单选）/ `multiple`（多选）/ `true_false`（判断） |
| `stem` | 是 | 题干，≤2000 字；配图题建议以“右图……”开头 |
| `image` | 否 | 对象或字符串；对象字段：`src` 必填，`alt`/`caption`/`credit`/`sourceUrl` 可选 |
| `options` | 是 | 2–8 个 `{ "id", "text" }`；`id` 唯一且 ≤16 字符。判断题建议 `T`=“正确”、`F`=“错误” |
| `answer` | 是 | 正确选项 `id` 数组。单选/判断必须恰好 1 个；多选至少 2 个；全部必须在 `options` 中 |
| `difficulty` | 否 | 1（基础）/ 2（进阶，默认）/ 3（挑战） |
| `examTypes` | 是 | 至少 1 个：`daily` 日常刷题、`postgraduate` 考研、`teacher_qualification` 教师资格考试、`teacher_recruitment` 美术教师招聘 |
| `unitId` | 是 | 必须引用本书 `units` 中存在的 `id` |
| `modules` | 否 | 缺省继承单元 `modules`；为空则回退 `[unit.id]` |
| `knowledgePoints` | 否 | 引用本书 `knowledgePoints[].id` 列表 |
| `explanation` | 是 | 至少 1 条；每条必须有非空 `text` 与非空 `citations` |
| `tip` | 否 | 记忆提示，显示在解析底部黄色提示卡 |

### 4.1 引用（citations）——每题每条解析必须可溯源

```json
{
  "bookId": "cn-art-brief",
  "bookTitle": "中国美术简史",
  "unitId": "wudai-song-yuan",
  "locator": "第四编 五代宋元美术 · 郭熙与《林泉高致》",
  "note": "可选补充说明"
}
```

- **强制规则**：`explanation[]` 的每一项都必须有至少 1 条 citation；缺失会直接导致整包校验失败并报错“每条关键解析都必须注明依据”。
- `bookId` 省略时默认是当前书目；`bookTitle` 省略时自动取当前书名。
- 引用本书单元：只写 `unitId` 即可，系统会自动生成 `书名 · 单元标题` 定位；也可以额外给 `locator` 细化到节/主题。
- 引用其他书目（跨书互证）：填写 `bookId` + `bookTitle`，并提供 `locator`（或 `note`）说明具体章节主题。目标书目未安装时，界面仍显示 `bookTitle + locator`。
- 建议 `locator` 采用“编/章 + 主题/节”层级，如 `第四编 五代宋元美术 · 郭熙与《林泉高致》`；后续可与知识点清单对接细化到页码与原文摘录。**不要编造页码。**

## 5. 图片来源与处理规则

支持三种写法：

| `src` 形式 | 适用场景 | 导入行为 |
| --- | --- | --- |
| 相对路径，如 `images/guo-xi.jpg` | ZIP 书目包或 GitHub 清单 | GitHub：相对清单所在目录解析 URL 下载；ZIP：从压缩包内复制。最终保存到应用私有目录 `filesDir/packages/<bookId>/images/...`，离线可用 |
| 绝对 HTTPS 链接 | 本地 JSON 或 GitHub 清单 | 下载并以 `remote/<sha1>.<ext>` 保存到书目包私有目录，`src` 自动改写为相对路径 |
| `asset://...` | 仅内置默认书目 | 外部书目包**禁止**使用，会报错 |

限制与建议：

- 单张图片 ≤8MB；远程清单 ≤5MB；ZIP ≤100MB（解压后 ≤150MB 且 ≤2500 个文件）。
- 移动端刷题建议最长边 1024–1280px、JPEG quality 80，单张 80–300KB；竖幅/横幅都按居中裁剪展示，点击可看完整大图。
- 请只使用公有领域 / CC0 / 开放许可或你有权使用的图片，并在 `image.credit` 与 `sourceUrl` 标注来源与授权。
- 路径不得为绝对路径，不得包含 `..`、`.`、盘符、`:` 或空字符；ZIP 内路径同样校验。

## 6. 发布到 GitHub 的推荐方式

### 方式 A：仓库根目录（最简单）

```text
your-repo/
├─ book-package.json
└─ images/
   ├─ artwork-1.jpg
   └─ artwork-2.jpg
```

在应用「导入书目包」粘贴 `https://github.com/你的用户名/你的仓库`。应用会：

1. 通过 GitHub API 获取默认分支（失败时尝试 `main` / `master`）；
2. 依次尝试 `book-package.json`、`manifest.json`；
3. 下载清单并按相对路径下载配图。

### 方式 B：Release ZIP（适合图片多或打包版本）

把 `book-package.json` 与 `images/` 放在 ZIP 根目录（或单一顶层文件夹内），上传为 GitHub Release 资产（`.zip`）：

- 若仓库根目录没有 `book-package.json`，应用会自动读取最新 Release 中的第一个 `.zip`；
- 也可直接粘贴 Release 页面链接（`.../releases/tag/v1.0.0`）或资产直链（`.../releases/download/v1.0.0/book.zip`）。

生成示例 ZIP（在 `samples/book-package/` 目录内）：

```powershell
Compress-Archive -Path book-package.json, images -DestinationPath ..\..\book-package-sample.zip -Force
```

### 方式 C：直接链接

- `https://raw.githubusercontent.com/<owner>/<repo>/<branch>/book-package.json`
- 任意 HTTPS 的 `.json` 或 `.zip`
- GitHub 子目录：`https://github.com/<owner>/<repo>/tree/<branch>/<path>`

## 7. 本地导入

- **ZIP（推荐）**：根目录或单层子目录包含 `book-package.json`（或 `manifest.json`），相对路径配图随包提供。
- **JSON**：可直接导入；相对路径配图无法从本地 JSON 获取（请改用 ZIP 或 GitHub 链接），绝对 HTTPS 配图会自动下载。

## 8. 导入行为、更新与安全

- **先校验后写入**：所有错误聚合返回（最多展示前 6 条 + 其余数量），校验不通过不会修改现有题库。
- **更新已有导入书目**：相同 `book.id` 再次导入会替换该书目的单元/知识点/题目/配图；`<book.id>::<question.id>` 不变的题目会保留作答进度、错题与收藏。
- **内置书目保护**：`book.id` 不能与内置四本书冲突；内置书目标记为不可删除。
- **删除导入书目**：在书目详情页删除，会同时清理该书目题目、相关作答/错题/收藏/会话及 `filesDir/packages/<bookId>/` 配图。
- **网络限制**：仅允许 HTTPS（防降级）；OkHttp 超时 20s/35s；跟随重定向；不执行书目包中的任何代码。
- **ZIP 安全**：拒绝路径穿越、绝对路径、盘符、NUL；限制文件数与总解压体积。

## 9. 最小可用示例

```json
{
  "schema": "arthistory.book-package/1",
  "book": { "id": "my-book", "title": "我的书目" },
  "units": [{ "id": "u1", "title": "第一单元", "modules": ["my-module"] }],
  "questions": [
    {
      "id": "q1",
      "type": "single",
      "stem": "示例题干",
      "options": [{ "id": "A", "text": "甲" }, { "id": "B", "text": "乙" }],
      "answer": ["A"],
      "examTypes": ["daily"],
      "unitId": "u1",
      "modules": ["my-module"],
      "explanation": [
        { "text": "示例解析", "citations": [{ "unitId": "u1", "locator": "第一单元 · 第一节" }] }
      ]
    }
  ]
}
```

完整可导入文件（含配图、多选、跨书引用）见 `samples/book-package/book-package.json`。

# 设计系统说明 · iOS 27 / Liquid Glass（Android 实现）

来源：iOS 27 / Liquid Glass 组件库的 Figma 源文件与 SVG 导出。通过解析 `.fig` 的 `canvas.fig` 读取了真实变量（Light/Dark 颜色、文字样式、Liquid Glass 参数），并核对了 Buttons、Segmented Controls、Tab Bars、Materials、Alerts、Sheets、Lists、Toggles、Text Fields、Sliders、Progress Indicators 等组件。`HiUI 5.0` 为偏 Web 的组件库，未用于本项目。

## 1. 颜色 Token

实现位置：`ui/theme/Tokens.kt`（`buildArtColors`）。Light/Dark 两套完整映射。

| Token | Light | Dark |
| --- | --- | --- |
| `accent`（默认海湾蓝） | `#0088FF` | `#0091FF` |
| `accentStrong`（渐变/按压） | `#0066D6` | `#0073E6` |
| `background` | `#F2F2F7` | `#000000` |
| `groupedSecondary` | `#FFFFFF` | `#1C1C1E` |
| `groupedTertiary` | `#F2F2F7` | `#2C2C2E` |
| `labelPrimary` | `#000000` | `#FFFFFF` |
| `labelSecondary` | `rgba(60,60,67,.60)` | `rgba(235,235,245,.60)` |
| `labelTertiary` | `rgba(60,60,67,.30)` | `rgba(235,235,245,.30)` |
| `labelQuaternary` | `rgba(60,60,67,.18)` | `rgba(235,235,245,.18)` |
| `fillPrimary` | `rgba(120,120,128,.20)` | `rgba(120,120,128,.24)` |
| `fillSecondary` | `rgba(120,120,128,.16)` | `rgba(120,120,128,.18)` |
| `fillTertiary` | `rgba(118,118,128,.12)` | `rgba(118,118,128,.14)` |
| `fillQuaternary` | `rgba(116,116,128,.08)` | `rgba(116,116,128,.10)` |
| `separator` | `rgba(0,0,0,.12)` | `rgba(255,255,255,.17)` |
| `separatorOpaque` | `#C6C6C8` | `#38383A` |
| `red` | `#FF383C` | `#FF4245` |
| `green` | `#34C759` | `#30D158` |
| `orange` | `#FF8D28` | `#FF9230` |
| `yellow` | `#FFCC00` | `#FFD60A` |
| `purple` | `#CB30E0` | `#DB34F0` |
| `pink` | `#FF2D55` | `#FF3760` |
| `cyan` | `#00C0E8` | `#3CD3FE` |
| `teal` | `#00B8AA` | `#2CD4C5` |
| `indigo` | `#6161F5` | `#7C7CFF` |
| `brown` | `#AC7F5E` | `#B78A63` |
| `glassFillTop` / `Bottom` | `rgba(255,255,255,.88/.65)` | `rgba(255,255,255,.15/.07)` |
| `glassStrokeTop` / `Bottom` | `rgba(255,255,255,.95/.35)` | `rgba(255,255,255,.26/.08)` |
| `sheetBackground` | `#F9F9FB` | `#1C1C1E` |
| `tabBarFill` | `#F9F9FB`（近不透明磨砂） | `#1C1C1E` |
| `tabSelectedFill` | `#FFFFFF` | `rgba(255,255,255,.18)` |

可切换强调色（`AccentChoice`）：海湾蓝、暖阳橙 `#FF8D28/#FF9230`、鸢尾紫 `#CB30E0/#DB34F0`、松石绿 `#1FAE5A/#30D158`、朱砂红 `#FF383C/#FF4245`，均带 Light/Dark 对应值。

> 与 Figma 的偏差说明：设计稿中 Liquid Glass 使用真实背景模糊/折射；Android 在页面标题栏保留渐进式背景模糊，底部 Dock 为优先保证首帧与逐帧流畅度，改用不透明渐变底板与 Figma Tab Bars 同源的轻量外围阴影，不设高亮描边；选中胶囊预合成不透明渐变与描边，不再捕获正文或执行高斯模糊。

## 2. 文字层级（SF Pro → Android 系统 Sans）

实现位置：`ui/theme/Type.kt`。字号/行高/字重遵循 Figma：

| Token | 字号/行高 | 字重 | 典型用途 |
| --- | --- | --- | --- |
| LargeTitle | 34/41 | Bold | 一级页大标题（艺术史刷题/题库/记录/设置） |
| Title1 | 28/34 | Bold | 书目详情 Hero、弹窗强调 |
| Title2 | 22/28 | Bold | Sheet 标题、Hero 标题 |
| Title3 | 20/25 | Semibold | 分段标题、题干、卡片标题 |
| Headline | 17/22 | Semibold | 列表主标题、强调行 |
| Body | 17/24 | Regular | 选项、输入框 |
| Callout | 16/22 | Regular | 弹窗正文 |
| Subheadline | 15/20 | Regular | 次级正文、说明 |
| Footnote | 13/18 | Regular | 辅助说明、元信息 |
| Caption1 / Caption2 | 12/16、11/13 | Regular/Medium | 标签、计数、角标 |
| Eyebrow | 11/13，字距 1.4 | Semibold | 英文小标题（ART HISTORY QUIZ 等） |
| Metric / MetricSmall | 34/38、24/28，等宽数字 | Bold | 统计数字 |

说明：未使用/未打包 SF Pro（Apple 专有字体）；系统中文回退为 Noto Sans CJK，英文/数字为 Roboto，视觉比例与设计稿一致。

## 3. 形状、间距与材质

- 形状（`ArtShapes`）：卡片 28dp、大卡片 34dp、小卡片 20dp、选项 22dp、输入 22dp、胶囊 100dp、Sheet 顶部 38dp、作品图 24dp。
- 材质表面（`Modifier.glassSurface`）：`clip` + 单层半透明填充 + 低对比度 1dp 描边；仅在需要表达层级时使用轻量环境阴影，不使用装饰性渐变或彩色投影。
- 按压动效（`Modifier.pressScale`）：`spring(dampingRatio=0.62, stiffness=640)`，缩放 0.90–0.985，按控件尺寸区分。
- 背景（`SystemBackground`）：严格使用 Figma 组件库的系统分组背景色；不在内容后添加漂移光斑、渐变或装饰动画。

## 4. 动效规范

实现位置：`ui/theme/Tokens.kt` 的 `ArtMotion`。

| 场景 | 动效 |
| --- | --- |
| 按钮/图标/选项/卡片按压 | 弹簧缩放 `0.90–0.985`，damping 0.62，stiffness 600–720 |
| 分段控件滑块 | DP 弹簧位移 damping 0.82 / stiffness 420，文字颜色 180ms |
| Dock / 选项拖动 | 选中胶囊跟手位移并限制在轨道内；瞬时点击不缩放，长按或拖动时横向收窄、纵向挤压，松手弹簧回弹；端点继续拖动时以挤压反馈代替越界位移 |
| 主页面标题栏 | 只保留中文标题；无副标题时栏高由 68dp 收至 52dp，带副标题的子页面由 96dp 收至 52dp；背景使用渐进式高斯模糊，顶部强度高、向底部降至零，展开态过渡区 32dp、收起态 40dp，不可用时回退五段渐隐 |
| 常驻标题栏分段 | 题库三项与记录四项固定使用 32dp 高紧凑分段控件，始终位于标题和搜索按钮之间，不随展开、收起或搜索切换 |
| 题库/记录分页 | 横向拖动实时跟手，松手按位置与速度吸附相邻页；标题栏选中胶囊读取分页连续位置并在拖动中同步移动，点击时平滑滚动到目标页 |
| 标题栏恢复条件 | 仅当正文已到最顶部且下拉位移未被列表消费时恢复展开；中途向下滚动只移动正文，不带动标题栏，静止展开态不显示额外模糊带 |
| 题库/记录搜索 | 点击右上角搜索打开带抓手的 Bottom Sheet，输入框与结果列表均在 Sheet 内滚动，页面标题栏保持当前展开或收起状态 |
| 题目总览 | 按题型分模块，模块标题显示题型与数量，下方自适应多列题号网格在常见手机宽度显示五列、宽屏自动增列，并保持“单选 1 / 多选 1”等题型内序号；成绩复盘的两个入口均可打开该总览 |
| 番茄/整卷计时 | 每题提示只影响跳过入口；整卷时间到后由状态机冻结答题并统一收卷 |
| 标签栏选中胶囊 | DP 弹簧位移，配 4dp 阴影；标签栏进出 `slideInVertically + fadeIn` |
| 底部 Dock 材质 | 不透明纵向渐变底板、无描边，采用 Figma Tab Bars 导出的柔和下投影（亮色黑 2% / 暗色黑 4%），不做背景模糊；选中胶囊以预合成不透明渐变与不透明描边还原原半透明外观，并保留 4dp 阴影与受边界约束的果冻挤压回弹 |
| 分段内容切换 | fade + 水平 1/12 位移动画 220–260ms |
| 页面转场 | 一级页 fade + scale(0.992)；二级页 slide 1/5 + fade 320ms；返回反向 300ms |
| 弹窗 | 缩放入场 0.92→1，damping 0.72 / stiffness 420 + 淡入 |
| Sheet | Material3 ModalBottomSheet 默认弹簧滑入 + 遮罩淡入 |
| 进度环/进度条 | `spring(damping 0.82, stiffness 220–300)` |
| 周柱状图 | 逐柱 42ms 错峰，520ms FastOutSlowIn 入场 |
| 答题反馈 | 反馈卡 `fadeIn + expandVertically` 320ms，自动滚动约 260ms 后执行 |
| 题间切换 | `AnimatedContent`：新题右侧 1/5 滑入 + 淡入，旧题左移 + 淡出 |
| 结果页 | 正确率环 1 秒数字滚动；彩带 52 粒子 Canvas 物理动画 1.9 秒（正确率 ≥75%） |
| 全局 Toast | 顶部滑入 + 淡入 2.5 秒自动消失 |

## 5. 组件清单与派生关系

见 `docs/SOFTWARE_PLAN.md` 第 2.2 节组件映射表。核心文件：

```text
ui/theme/Tokens.kt        # 颜色/形状/动效 Token
ui/theme/Type.kt          # 文字层级
ui/theme/Theme.kt         # ArtHistoryTheme、系统栏图标同步、Material 映射
ui/components/Surfaces.kt # glassSurface、pressScale、GlassCard、SystemBackground、IconTile、categoryTone
ui/components/Buttons.kt  # ArtButton、ArtIconButton、GlassToast
ui/components/Controls.kt # SegmentedControl、ArtSwitch、ArtSlider、PillTag、LinearProgressBar、MasteryRing
ui/components/Lists.kt    # LargeHeader、SectionHeader、GlassListRow、GlassDivider、MetricBlock、SettingIcon
ui/components/TextFields.kt # ArtTextField、ArtSearchField
ui/components/TabBar.kt   # FloatingTabBar、系统栏 inset 工具
ui/components/CollapsingHeader.kt # 四个主页面共用的上滑折叠标题栏与底部过渡
docs/COMPONENT_USAGE_GUIDE.md # Bottom Sheet、标题栏、筛选、输入、计时与入口配置规范
ui/components/Sheets.kt   # ArtBottomSheet、SheetHeader、ArtAlertDialog
ui/components/QuestionViews.kt # QuestionMetaTags、CitationPill、ExplanationSection、CitationDetailSheet、QuestionDetailSheet
ui/components/PracticeSetupSheet.kt # 题量/顺序设置
ui/components/Artwork.kt  # ArtworkLoader、ArtworkImage、ArtworkLightbox
ui/components/Charts.kt   # WeeklyBarChart、ConfettiBurst
ui/components/BookViews.kt # BookCoverArt
ui/components/EmptyState.kt # EmptyState、LoadingState
ui/components/Haptics.kt  # 触感反馈
```

## 6. 无障碍与适配

- 所有图标按钮/头像式入口均提供 `contentDescription`；分段与标签栏使用 `Role.Tab`；开关 `Role.Switch`；滑块提供 `progressBarRangeInfo` 与 label。
- 触控目标：按钮 36–54dp 高（小按钮 36dp 为次要操作），图标按钮 42–46dp，选项卡片 ≥58dp，列表行 ≥54dp。
- 文本缩放：卡片/行采用 `heightIn` / 自适应高度，避免固定高度截断；书写系统字体缩放时布局自动延展。
- 边缘到边缘：`enableEdgeToEdge` + 各页面 `statusBarsPadding` / `navigationBarsPadding`，底部标签栏与内容安全区分离。
- 深色模式：系统栏图标由 `ArtHistoryTheme` 根据实际主题同步；截图测试覆盖首页/题库/设置/导入面板。

## 7. 视觉验收方式

界面验收由 Robolectric Native Graphics + Compose UI Test + Roborazzi 在 JVM 上真实渲染 412×915dp 设备配置完成，覆盖浅色与深色下的首页、题库（考试/书目/模块）、书目详情、练习设置 Sheet、答题页（配图题与解析）、解析依据 Sheet、成绩页、记录（统计/错题/收藏）、设置、导入面板。截图输出到构建目录（不纳入版本控制）；运行 `./gradlew :app:testDebugUnitTest` 可重新生成并执行完整交互流程验证。真机动效与字体渲染以实际设备为准。

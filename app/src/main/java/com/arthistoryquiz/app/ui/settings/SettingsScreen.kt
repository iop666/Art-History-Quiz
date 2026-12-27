package com.arthistoryquiz.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import com.arthistoryquiz.app.BuildConfig
import com.arthistoryquiz.app.data.SettingsRepository
import com.arthistoryquiz.app.data.model.AccentChoice
import com.arthistoryquiz.app.data.model.AnswerMode
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.ThemeMode
import com.arthistoryquiz.app.data.model.UserSettings
import com.arthistoryquiz.app.data.model.bankLabel
import com.arthistoryquiz.app.data.model.displayTitle
import com.arthistoryquiz.app.ui.components.ArtBottomSheet
import com.arthistoryquiz.app.ui.components.ArtAlertDialog
import com.arthistoryquiz.app.ui.components.ArtButton
import com.arthistoryquiz.app.ui.components.ArtButtonStyle
import com.arthistoryquiz.app.ui.components.ArtSlider
import com.arthistoryquiz.app.ui.components.ArtSwitch
import com.arthistoryquiz.app.ui.components.CollapsingHeader
import com.arthistoryquiz.app.ui.components.SystemBackground
import com.arthistoryquiz.app.ui.components.collapsingHeaderScroll
import com.arthistoryquiz.app.ui.components.GlassCard
import com.arthistoryquiz.app.ui.components.GlassDivider
import com.arthistoryquiz.app.ui.components.GlassListRow
import com.arthistoryquiz.app.ui.components.IconTile
import com.arthistoryquiz.app.ui.components.LargeHeader
import com.arthistoryquiz.app.ui.components.PillTag
import com.arthistoryquiz.app.ui.components.SectionHeader
import com.arthistoryquiz.app.ui.components.SegmentedControl
import com.arthistoryquiz.app.ui.components.SheetHeader
import com.arthistoryquiz.app.ui.components.SettingIcon
import com.arthistoryquiz.app.ui.components.navigationBarBottomPadding
import com.arthistoryquiz.app.ui.components.rememberCollapsingHeaderState
import com.arthistoryquiz.app.ui.components.statusBarTopPadding
import com.arthistoryquiz.app.ui.theme.AccentPalette
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import com.arthistoryquiz.app.ui.theme.ButtonSize
import com.arthistoryquiz.app.domain.QuestionIndexScorer
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: UserSettings,
    data: BankData,
    settingsRepository: SettingsRepository,
    onOpenImport: () -> Unit,
    onImportBackup: () -> Unit,
    onExportBackup: () -> Unit,
    onHistoryLimitChange: (Int) -> Unit,
    onClearData: () -> Unit,
    onResetQuestionIndices: (Set<String>) -> Unit,
    onResetDefaults: () -> Unit,
) {
    val colors = ArtTheme.colors
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    var showClearDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showIndexResetSheet by remember { mutableStateOf(false) }
    var showIndexResetConfirm by remember { mutableStateOf(false) }
    var showAccentPicker by remember { mutableStateOf(false) }
    var selectedIndexBookIds by remember { mutableStateOf(emptySet<String>()) }
    var goalSlider by remember { mutableFloatStateOf(settings.dailyGoal.toFloat()) }
    val headerState = rememberCollapsingHeaderState()
    val hazeState = rememberHazeState()
    LaunchedEffect(settings.dailyGoal) { goalSlider = settings.dailyGoal.toFloat() }

    SystemBackground(modifier = Modifier.collapsingHeaderScroll(headerState)) {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().hazeSource(hazeState),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = statusBarTopPadding() + 76.dp,
                    bottom = navigationBarBottomPadding() + 104.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {

            item { SectionHeader(title = "外观") }
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 12.dp, padding = PaddingValues(16.dp)) {
                    Text("主题模式", style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary)
                    Spacer(Modifier.height(10.dp))
                    SegmentedControl(
                        items = ThemeMode.entries.map { it.label },
                        selectedIndex = ThemeMode.entries.indexOf(settings.themeMode).coerceAtLeast(0),
                        onSelect = { index ->
                            scope.launch { settingsRepository.setThemeMode(ThemeMode.entries[index]) }
                        },
                    )
                    Spacer(Modifier.height(16.dp))
                    GlassDivider(inset = 0.dp)
                    Spacer(Modifier.height(14.dp))
                    Text("强调色", style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        AccentChoice.presets.forEach { choice ->
                            val selected = choice.key == settings.accentKey
                            val swatch = AccentPalette.accent(choice, colors.dark)
                            AccentChoiceSwatch(
                                label = choice.label,
                                color = swatch,
                                selected = selected,
                                onClick = { scope.launch { settingsRepository.setAccent(choice.key) } },
                            )
                        }
                        val customColor = AccentPalette.accent(
                            choice = AccentChoice.CUSTOM,
                            dark = colors.dark,
                            customHex = settings.customAccentHex,
                        )
                        AccentChoiceSwatch(
                            label = "自定义",
                            color = customColor,
                            selected = AccentChoice.fromKey(settings.accentKey).isCustom,
                            custom = true,
                            onClick = { showAccentPicker = true },
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(2.dp)) }
            item { SectionHeader(title = "练习") }
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 12.dp, padding = PaddingValues(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("日常刷题题量", style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary)
                        Spacer(Modifier.weight(1f))
                        Text("${goalSlider.roundToInt()} 题 / 轮", style = ArtType.Headline, color = colors.accent)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "同时作为每日目标进度和“日常刷题”每轮固定题量，默认 20 题。",
                        style = ArtType.Caption1,
                        color = colors.labelSecondary,
                    )
                    Spacer(Modifier.height(6.dp))
                    ArtSlider(
                        value = goalSlider,
                        onValueChange = { newValue ->
                            goalSlider = newValue
                            val snapped = newValue.roundToInt().coerceIn(10, 60)
                            if (snapped != settings.dailyGoal) {
                                scope.launch { settingsRepository.setDailyGoal(snapped) }
                            }
                        },
                        valueRange = 10f..60f,
                        step = 5f,
                        label = "日常刷题题量",
                    )
                    Row {
                        Text("10 题", style = ArtType.Caption2, color = colors.labelTertiary)
                        Spacer(Modifier.weight(1f))
                        Text("建议 20–30 题", style = ArtType.Caption2, color = colors.labelTertiary)
                        Spacer(Modifier.weight(1f))
                        Text("60 题", style = ArtType.Caption2, color = colors.labelTertiary)
                    }
                    Spacer(Modifier.height(12.dp))
                    GlassDivider(inset = 0.dp)
                    Spacer(Modifier.height(12.dp))
                    ToggleRow(
                        title = "选项乱序",
                        subtitle = "单选、多选题的选项顺序随机打乱；判断题保持“正确 / 错误”顺序",
                        checked = settings.shuffleOptions,
                        onChange = { scope.launch { settingsRepository.setShuffleOptions(it) } },
                    )
                    Spacer(Modifier.height(12.dp))
                    GlassDivider(inset = 0.dp)
                    Spacer(Modifier.height(12.dp))
                    ToggleRow(
                        title = "触感反馈",
                        subtitle = "提交答案后，答对与答错使用不同的系统触感提示",
                        checked = settings.haptics,
                        onChange = { scope.launch { settingsRepository.setHaptics(it) } },
                    )
                    Spacer(Modifier.height(12.dp))
                    GlassDivider(inset = 0.dp)
                    Spacer(Modifier.height(14.dp))
                    Text("刷题字号", style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text("答题过程中也可点击右上角“Aa”随时调整，实时保存", style = ArtType.Caption1, color = colors.labelSecondary)
                    Spacer(Modifier.height(8.dp))
                    val fontOptions = listOf(0.88f to "小", 1.0f to "标准", 1.16f to "大", 1.32f to "特大")
                    SegmentedControl(
                        items = fontOptions.map { it.second },
                        selectedIndex = fontOptions.indices.minByOrNull { kotlin.math.abs(fontOptions[it].first - settings.practiceFontScale) } ?: 1,
                        onSelect = { index -> scope.launch { settingsRepository.setPracticeFontScale(fontOptions[index].first) } },
                    )
                    Spacer(Modifier.height(14.dp))
                    GlassDivider(inset = 0.dp)
                    Spacer(Modifier.height(14.dp))
                    Text("历史测试记录", style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text("选择成绩历史最多保留并展示的场次；题库作答统计不受此设置影响", style = ArtType.Caption1, color = colors.labelSecondary)
                    Spacer(Modifier.height(8.dp))
                    val historyOptions = listOf(0, 10, 20, 50, 100, -1)
                    SegmentedControl(
                        items = listOf("不记录", "10", "20", "50", "100", "无限制"),
                        selectedIndex = historyOptions.indexOf(settings.historyLimit).coerceAtLeast(0),
                        onSelect = { onHistoryLimitChange(historyOptions[it]) },
                    )
                }
            }

            item { Spacer(Modifier.height(2.dp)) }
            item { SectionHeader(title = "题库与数据") }
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 12.dp, padding = PaddingValues(0.dp)) {
                    GlassListRow(
                        title = "导入 GitHub 书目包",
                        subtitle = "默认连接 iop666/Art-Books，可添加其他 GitHub 仓库、直链或本地文件",
                        leading = { SettingIcon(Icons.Rounded.Download, colors.accent) },
                        showChevron = true,
                        onClick = onOpenImport,
                    )
                    GlassDivider(inset = 62.dp)
                    GlassListRow(
                        title = "导入学习数据",
                        subtitle = "从 JSON 备份恢复进度、错题、收藏与练习，自动检测缺失书目",
                        leading = { SettingIcon(Icons.Rounded.Upload, colors.teal) },
                        showChevron = true,
                        onClick = onImportBackup,
                    )
                    GlassDivider(inset = 62.dp)
                    GlassListRow(
                        title = "导出学习数据",
                        subtitle = "生成 JSON 备份并通过系统分享保存",
                        detail = "${data.attempts.size} 条作答",
                        leading = { SettingIcon(Icons.Rounded.Share, colors.indigo) },
                        showChevron = true,
                        onClick = onExportBackup,
                    )
                    GlassDivider(inset = 62.dp)
                    GlassListRow(
                        title = "重置题目指数",
                        subtitle = "按书题包重置做过次数指数与对错表现指数，保留作答记录与正确率",
                        leading = { SettingIcon(Icons.Rounded.Restore, colors.orange) },
                        showChevron = true,
                        onClick = {
                            selectedIndexBookIds = emptySet()
                            showIndexResetSheet = true
                        },
                    )
                    GlassDivider(inset = 62.dp)
                    GlassListRow(
                        title = "恢复内置书目",
                        subtitle = "重载 3 本内置书目，不影响导入书目与做题进度",
                        leading = { SettingIcon(Icons.Rounded.Restore, colors.orange) },
                        showChevron = true,
                        onClick = { showResetDialog = true },
                    )
                    GlassDivider(inset = 62.dp)
                    GlassListRow(
                        title = "清除学习记录",
                        subtitle = "清空作答、错题、收藏与练习进度，保留题库",
                        leading = { SettingIcon(Icons.Rounded.Delete, colors.red) },
                        destructive = true,
                        showChevron = true,
                        onClick = { showClearDialog = true },
                    )
                }
            }

            item { Spacer(Modifier.height(2.dp)) }
            item { SectionHeader(title = "关于") }
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 12.dp, padding = PaddingValues(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(color = colors.accent, size = 50.dp, shape = RoundedCornerShape(16.dp)) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, tint = colors.accent, modifier = Modifier.size(26.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("艺术史刷题", style = ArtType.Title3, color = colors.labelPrimary)
                            Spacer(Modifier.height(2.dp))
                            Text("ArtHistoryQuiz · v${BuildConfig.VERSION_NAME}", style = ArtType.Caption1, color = colors.labelSecondary)
                        }
                        PillTag(text = "Liquid Glass", color = colors.accent)
                    }
                    Spacer(Modifier.height(14.dp))
                    GlassDivider(inset = 0.dp)
                    Spacer(Modifier.height(10.dp))
                    AboutLine("设计规范", "iOS 27 · Liquid Glass")
                    AboutLine("数据存储", "全部学习数据仅保存在本机 SQLite")
                    AboutLine("题库格式", "arthistory.book-package/1")
                    AboutLinkLine(
                        label = "软件仓库",
                        value = "github.com/iop666/Art-History-Quiz",
                        onClick = { uriHandler.openUri("https://github.com/iop666/Art-History-Quiz") },
                    )
                    AboutLinkLine(
                        label = "书题包仓库",
                        value = "github.com/iop666/Art-Books",
                        onClick = { uriHandler.openUri("https://github.com/iop666/Art-Books") },
                    )
                    AboutLinkLine(
                        label = "软件更新",
                        value = "在 GitHub Releases 查看最新版本",
                        onClick = { uriHandler.openUri("https://github.com/iop666/Art-History-Quiz/releases") },
                    )
                    val overviewCount = data.knowledgeDirectory.size.takeIf { it > 0 } ?: data.knowledgePoints.size
                    AboutLine("当前题库", "${data.books.size} 本书目 · ${data.units.size} 个章节 · ${data.questions.size} 道题 · $overviewCount 个知识主题 · ${data.modules.size} 个模块")
                }
            }
            item {
                Text(
                    text = "解析均关联书目知识点、要点与教材原文；题库可随书目包更新持续扩充。",
                    style = ArtType.Caption1,
                    color = colors.labelTertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            }
            CollapsingHeader(
                title = "设置",
                progress = { headerState.progress },
                hazeState = hazeState,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }

    if (showAccentPicker) {
        AccentColorPickerSheet(
            initialHex = settings.customAccentHex,
            onDismiss = { showAccentPicker = false },
            onConfirm = { rgb ->
                showAccentPicker = false
                scope.launch { settingsRepository.setCustomAccent(rgb) }
            },
        )
    }

    if (showClearDialog) {
        ArtAlertDialog(
            title = "清除学习记录？",
            message = "将清空全部作答记录、错题本、收藏和未完成练习；题库、导入书目与个人设置会保留。此操作不可撤销。",
            confirmText = "清除学习记录",
            onConfirm = {
                showClearDialog = false
                onClearData()
            },
            onDismiss = { showClearDialog = false },
            destructive = true,
            icon = Icons.Rounded.Delete,
        )
    }

    if (showResetDialog) {
        ArtAlertDialog(
            title = "恢复内置书目？",
            message = "将重新载入应用内置的三本书目并覆盖其内容；导入的书目会保留，ID 相同的题目会保留作答进度。",
            confirmText = "恢复默认书目",
            onConfirm = {
                showResetDialog = false
                onResetDefaults()
            },
            onDismiss = { showResetDialog = false },
            icon = Icons.Rounded.Restore,
        )
    }

    if (showIndexResetSheet) {
        val options = remember(data.books, data.questions, data.progress) {
            data.books.map { book ->
                val objectiveQuestions = data.questionsOfBook(book.id).filter { it.type.isObjective }
                IndexResetBookOption(
                    bookId = book.id,
                    title = book.displayTitle,
                    bankLabel = book.bankLabel,
                    objectiveCount = objectiveQuestions.size,
                    indexedCount = objectiveQuestions.count { question ->
                        val progress = data.progress[question.uid]
                        progress != null && (
                            progress.appearanceIndex != QuestionIndexScorer.INITIAL_APPEARANCE_INDEX ||
                                progress.mistakeIndex != 0 ||
                                progress.unresolvedWrongCount != 0
                            )
                    },
                )
            }
        }
        val selectable = options.filter { it.objectiveCount > 0 }
        val allSelected = selectable.isNotEmpty() && selectable.all { it.bookId in selectedIndexBookIds }
        val selectedOptions = options.filter { it.bookId in selectedIndexBookIds }
        val selectedQuestionCount = selectedOptions.sumOf { it.objectiveCount }
        ArtBottomSheet(onDismissRequest = { showIndexResetSheet = false }, scrollable = true) {
            SheetHeader(
                title = "重置题目指数",
                subtitle = "只重置客观题的抽题指数，不会清除作答次数、正确率、错题本、收藏或历史成绩。",
                trailing = {
                    ArtButton(
                        text = if (allSelected) "取消全选" else "全选",
                        onClick = {
                            selectedIndexBookIds = if (allSelected) emptySet() else selectable.map { it.bookId }.toSet()
                        },
                        style = ArtButtonStyle.GLASS,
                        size = ButtonSize.SMALL,
                        enabled = selectable.isNotEmpty(),
                    )
                },
            )
            if (options.isEmpty()) {
                Text("当前还没有可重置的书题包。", style = ArtType.Footnote, color = colors.labelSecondary)
            } else {
                GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 8.dp, padding = PaddingValues(0.dp)) {
                    options.forEachIndexed { index, option ->
                        if (index > 0) GlassDivider(inset = 62.dp)
                        val selected = option.bookId in selectedIndexBookIds
                        GlassListRow(
                            title = listOf(option.title, option.bankLabel).filter { it.isNotBlank() }.joinToString(" · "),
                            subtitle = "${option.objectiveCount} 道客观题 · ${option.indexedCount} 道已有指数",
                            enabled = option.objectiveCount > 0,
                            onClick = if (option.objectiveCount > 0) {
                                {
                                    selectedIndexBookIds = if (selected) {
                                        selectedIndexBookIds - option.bookId
                                    } else {
                                        selectedIndexBookIds + option.bookId
                                    }
                                }
                            } else null,
                            leading = {
                                SettingIcon(
                                    Icons.Rounded.Book,
                                    if (selected) colors.accent else colors.labelTertiary,
                                )
                            },
                            trailing = { SelectionMark(selected = selected, enabled = option.objectiveCount > 0) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "重置后：做过次数指数恢复为 100，对错表现指数恢复为 0，本轮错误次数恢复为 0。",
                style = ArtType.Footnote,
                color = colors.labelSecondary,
            )
            Spacer(Modifier.height(12.dp))
            ArtButton(
                text = if (selectedQuestionCount > 0) "重置已选 $selectedQuestionCount 道题" else "请选择书题包",
                onClick = { showIndexResetConfirm = true },
                modifier = Modifier.fillMaxWidth(),
                style = ArtButtonStyle.PRIMARY,
                size = ButtonSize.MEDIUM,
                enabled = selectedQuestionCount > 0,
            )
        }
    }

    if (showIndexResetConfirm) {
        val selectedOptions = data.books.filter { it.id in selectedIndexBookIds }
        val selectedQuestionCount = selectedOptions.sumOf { book ->
            data.questionsOfBook(book.id).count { it.type.isObjective }
        }
        ArtAlertDialog(
            title = "重置题目指数？",
            message = "将重置已选的 ${selectedOptions.size} 个书题包，共 $selectedQuestionCount 道客观题的题目指数。作答次数、正确率、错题本、收藏和历史成绩不会改变。",
            confirmText = "确认重置",
            onConfirm = {
                val ids = selectedIndexBookIds
                showIndexResetConfirm = false
                showIndexResetSheet = false
                selectedIndexBookIds = emptySet()
                onResetQuestionIndices(ids)
            },
            onDismiss = { showIndexResetConfirm = false },
            icon = Icons.Rounded.Restore,
        )
    }
}

@Composable
private fun AccentChoiceSwatch(
    label: String,
    color: Color,
    selected: Boolean,
    custom: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = ArtTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 3.dp, vertical = 2.dp),
    ) {
        if (custom) {
            val rainbow = Brush.sweepGradient(
                listOf(
                    Color(0xFFFF3B30),
                    Color(0xFFFFCC00),
                    Color(0xFF34C759),
                    Color(0xFF00C7BE),
                    Color(0xFF007AFF),
                    Color(0xFFAF52DE),
                    Color(0xFFFF2D55),
                    Color(0xFFFF3B30),
                ),
            )
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(rainbow)
                    .padding(3.dp)
                    .clip(CircleShape)
                    .background(colors.sheetBackground)
                    .padding(3.dp)
                    .clip(CircleShape)
                    .background(color)
                    .then(if (selected) Modifier.border(2.dp, colors.labelPrimary.copy(alpha = 0.72f), CircleShape) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                val content = if (color.luminance() > 0.62f) Color.Black.copy(alpha = 0.72f) else Color.White
                Icon(
                    imageVector = if (selected) Icons.Rounded.Check else Icons.Rounded.Palette,
                    contentDescription = if (selected) "已选中自定义强调色" else "打开自定义调色盘",
                    tint = content,
                    modifier = Modifier.size(16.dp),
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (selected) color.copy(alpha = 0.18f) else Color.Transparent)
                    .border(if (selected) 2.dp else 1.dp, if (selected) color else colors.separator, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(color),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "已选中",
                            tint = if (color.luminance() > 0.62f) Color.Black.copy(alpha = 0.7f) else Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = label,
            style = ArtType.Caption2.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
            color = if (selected) colors.labelPrimary else colors.labelSecondary,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

private data class IndexResetBookOption(
    val bookId: String,
    val title: String,
    val bankLabel: String,
    val objectiveCount: Int,
    val indexedCount: Int,
)

@Composable
private fun SelectionMark(selected: Boolean, enabled: Boolean) {
    val colors = ArtTheme.colors
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(
                when {
                    selected -> colors.accent
                    enabled -> colors.fillQuaternary
                    else -> colors.fillQuaternary.copy(alpha = 0.5f)
                },
            )
            .border(1.dp, if (selected) colors.accent else colors.separator, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = "已选择", tint = Color.White, modifier = Modifier.size(15.dp))
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val colors = ArtTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary)
            Spacer(Modifier.height(3.dp))
            Text(subtitle, style = ArtType.Caption1, color = colors.labelSecondary)
        }
        Spacer(Modifier.width(12.dp))
        ArtSwitch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun AboutLine(label: String, value: String) {
    val colors = ArtTheme.colors
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
        Text(label, style = ArtType.Footnote, color = colors.labelSecondary, modifier = Modifier.width(78.dp))
        Text(value, style = ArtType.Footnote, color = colors.labelPrimary, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun AboutLinkLine(
    label: String,
    value: String,
    onClick: () -> Unit,
) {
    val colors = ArtTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(label, style = ArtType.Footnote, color = colors.labelSecondary, modifier = Modifier.width(78.dp))
        Text(value, style = ArtType.Footnote, color = colors.accent, modifier = Modifier.weight(1f))
    }
}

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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.arthistoryquiz.app.BuildConfig
import com.arthistoryquiz.app.data.SettingsRepository
import com.arthistoryquiz.app.data.model.AccentChoice
import com.arthistoryquiz.app.data.model.AnswerMode
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.ThemeMode
import com.arthistoryquiz.app.data.model.UserSettings
import com.arthistoryquiz.app.ui.components.ArtAlertDialog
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
import com.arthistoryquiz.app.ui.components.SettingIcon
import com.arthistoryquiz.app.ui.components.navigationBarBottomPadding
import com.arthistoryquiz.app.ui.components.rememberCollapsingHeaderState
import com.arthistoryquiz.app.ui.components.statusBarTopPadding
import com.arthistoryquiz.app.ui.theme.AccentPalette
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: UserSettings,
    data: BankData,
    settingsRepository: SettingsRepository,
    onOpenImport: () -> Unit,
    onOpenArtBooks: () -> Unit,
    onImportBackup: () -> Unit,
    onExportBackup: () -> Unit,
    onClearData: () -> Unit,
    onResetDefaults: () -> Unit,
) {
    val colors = ArtTheme.colors
    val scope = rememberCoroutineScope()
    var showClearDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var goalSlider by remember { mutableFloatStateOf(settings.dailyGoal.toFloat()) }
    val headerState = rememberCollapsingHeaderState()
    LaunchedEffect(settings.dailyGoal) { goalSlider = settings.dailyGoal.toFloat() }

    SystemBackground(modifier = Modifier.collapsingHeaderScroll(headerState)) {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = statusBarTopPadding() + 124.dp,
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
                        AccentChoice.entries.forEach { choice ->
                            val selected = choice.key == settings.accentKey
                            val swatch = AccentPalette.accent(choice, colors.dark)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(role = Role.Button) {
                                        scope.launch { settingsRepository.setAccent(choice.key) }
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) swatch.copy(alpha = 0.18f) else Color.Transparent)
                                        .border(if (selected) 2.dp else 1.dp, if (selected) swatch else colors.separator, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(swatch),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (selected) {
                                            Icon(Icons.Rounded.Check, contentDescription = "已选中", tint = Color.White, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                                Spacer(Modifier.height(5.dp))
                                Text(
                                    text = choice.label,
                                    style = ArtType.Caption2.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
                                    color = if (selected) swatch else colors.labelSecondary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(2.dp)) }
            item { SectionHeader(title = "练习") }
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 12.dp, padding = PaddingValues(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("每日目标", style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary)
                        Spacer(Modifier.weight(1f))
                        Text("${goalSlider.roundToInt()} 题 / 天", style = ArtType.Headline, color = colors.accent)
                    }
                    Spacer(Modifier.height(4.dp))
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
                        label = "每日目标",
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
                        title = "答对后自动下一题",
                        subtitle = "答对后停留约 1.7 秒展示解析，再自动进入下一题（答错时不会自动跳转）",
                        checked = settings.autoNext,
                        onChange = { scope.launch { settingsRepository.setAutoNext(it) } },
                    )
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
                    Text("默认答题模式", style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary)
                    Spacer(Modifier.height(8.dp))
                    SegmentedControl(
                        items = AnswerMode.entries.map { it.shortLabel },
                        selectedIndex = settings.defaultAnswerMode.ordinal.coerceIn(0, AnswerMode.entries.lastIndex),
                        onSelect = { scope.launch { settingsRepository.setDefaultAnswerMode(AnswerMode.entries[it]) } },
                    )
                    Spacer(Modifier.height(14.dp))
                    GlassDivider(inset = 0.dp)
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("默认每题倒计时", style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary)
                            Text("超时未选择时底部提示并可跳过当前题目", style = ArtType.Caption1, color = colors.labelSecondary)
                        }
                        Text(
                            text = if (settings.timerSeconds == 0) "关闭" else "${settings.timerSeconds} 秒",
                            style = ArtType.Headline,
                            color = colors.accent,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    val timerOptions = (listOf(0, 10, 15, 30, 60) + settings.timerSeconds).distinct().sortedWith(compareBy({ if (it == 0) -1 else it }))
                    SegmentedControl(
                        items = timerOptions.map { if (it == 0) "关闭" else "${it}秒" },
                        selectedIndex = timerOptions.indexOf(settings.timerSeconds).coerceAtLeast(0),
                        onSelect = { scope.launch { settingsRepository.setTimerSeconds(timerOptions[it]) } },
                    )
                }
            }

            item { Spacer(Modifier.height(2.dp)) }
            item { SectionHeader(title = "题库与数据") }
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 12.dp, padding = PaddingValues(0.dp)) {
                    GlassListRow(
                        title = "Art-Books 在线书库",
                        subtitle = "内置私有书库目录：按分类浏览，一键下载并导入/更新书目包",
                        detail = if (settings.githubToken.isNotBlank()) "Token 已配置" else "未配置 Token",
                        leading = { SettingIcon(Icons.Rounded.Book, colors.purple) },
                        showChevron = true,
                        onClick = onOpenArtBooks,
                    )
                    GlassDivider(inset = 62.dp)
                    GlassListRow(
                        title = "导入书目包",
                        subtitle = "GitHub 仓库 / raw 链接 / Release ZIP / 本地文件",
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
                        title = "恢复内置书目",
                        subtitle = "重载 2 本内置基础书目，不影响导入书目与做题进度",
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
                            Text("以图证史 · 以书为据", style = ArtType.Caption1, color = colors.labelSecondary)
                        }
                        PillTag(text = "Liquid Glass", color = colors.accent)
                    }
                    Spacer(Modifier.height(14.dp))
                    GlassDivider(inset = 0.dp)
                    Spacer(Modifier.height(10.dp))
                    AboutLine("设计规范", "iOS 27 · Liquid Glass（本地 Figma 组件库）")
                    AboutLine("数据存储", "全部学习数据仅保存在本机 SQLite")
                    AboutLine("题库格式", "arthistory.book-package/1")
                    AboutLine("当前题库", "${data.books.size} 本书目 · ${data.units.size} 个章节 · ${data.questions.size} 道题 · ${data.knowledgePoints.size} 个知识点 · ${data.modules.size} 个模块")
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
                eyebrow = "SETTINGS",
                subtitle = "外观、练习与题库数据",
                progress = headerState.progress,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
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
            message = "将重新载入应用内置的两本基础书目并覆盖其内容；导入的书目会保留，ID 相同的题目会保留作答进度。",
            confirmText = "恢复默认书目",
            onConfirm = {
                showResetDialog = false
                onResetDefaults()
            },
            onDismiss = { showResetDialog = false },
            icon = Icons.Rounded.Restore,
        )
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

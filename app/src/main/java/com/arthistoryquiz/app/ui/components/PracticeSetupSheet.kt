package com.arthistoryquiz.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import com.arthistoryquiz.app.data.model.AnswerMode
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.ExamType
import com.arthistoryquiz.app.data.model.PracticeOptions
import com.arthistoryquiz.app.data.model.PracticeScope
import com.arthistoryquiz.app.data.model.QuestionDisplayMode
import com.arthistoryquiz.app.data.model.ScopeKind
import com.arthistoryquiz.app.domain.PracticePlanner
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import com.arthistoryquiz.app.ui.theme.ButtonSize

private data class CountOption(val label: String, val value: Int?)

private fun countOptions(total: Int): List<CountOption> {
    val options = mutableListOf<CountOption>()
    when {
        total > 20 -> {
            options += CountOption("10 题", 10)
            options += CountOption("20 题", 20)
            options += CountOption("全部 $total 题", null)
        }
        total > 10 -> {
            options += CountOption("10 题", 10)
            options += CountOption("全部 $total 题", null)
        }
        else -> options += CountOption("全部 $total 题", null)
    }
    return options
}

@Composable
fun PracticeSetupSheet(
    scope: PracticeScope,
    data: BankData,
    onDismiss: () -> Unit,
    onStart: (count: Int?, shuffle: Boolean, options: PracticeOptions) -> Unit,
    defaultAnswerMode: AnswerMode = AnswerMode.DEFERRED,
    defaultTimerSeconds: Int = 0,
    defaultCount: Int? = 20,
    defaultShuffle: Boolean = true,
    defaultTotalTimeMinutes: Int = 0,
    defaultAutoNextOnSelect: Boolean = false,
    defaultPrioritizeUnseen: Boolean = true,
    defaultBoostWrongQuestions: Boolean = true,
    defaultDisplayMode: QuestionDisplayMode = QuestionDisplayMode.ONE_PER_PAGE,
    defaultExamTypeFilter: Set<ExamType> = emptySet(),
    onTimerSecondsChange: (Int) -> Unit = {},
    onOpenCustomBuilder: (() -> Unit)? = null,
    onBlockedMessage: ((String) -> Unit)? = null,
) {
    val colors = ArtTheme.colors
    val scopeTotal = remember(scope, data) { PracticePlanner.countQuestions(data, scope) }
    val postgraduateInScope = remember(scope, data) {
        PracticePlanner.countQuestions(data, scope, examTypeFilter = setOf(ExamType.POSTGRADUATE))
    }
    val postgraduateScope = scope.kind == ScopeKind.EXAM && scope.id == ExamType.POSTGRADUATE.key
    var selectedExamFilter by remember(scope, defaultExamTypeFilter) {
        mutableStateOf<ExamType?>(
            if (postgraduateScope || ExamType.POSTGRADUATE in defaultExamTypeFilter) {
                ExamType.POSTGRADUATE
            } else {
                null
            },
        )
    }
    val examTypeFilter = selectedExamFilter?.let(::setOf).orEmpty()
    val total = remember(scope, data, examTypeFilter) {
        PracticePlanner.countQuestions(data, scope, examTypeFilter = examTypeFilter)
    }
    val options = remember(total) { countOptions(total) }
    var countIndex by remember(scope, total, defaultCount) {
        mutableIntStateOf(options.indices.firstOrNull { options[it].value == defaultCount } ?: 0)
    }
    var orderIndex by remember(scope, defaultShuffle) { mutableIntStateOf(if (defaultShuffle) 0 else 1) }
    var answerMode by remember(defaultAnswerMode) { mutableStateOf(defaultAnswerMode) }
    val initialTimer = defaultTimerSeconds.coerceIn(0, 300)
    var timerEnabled by remember(scope) { mutableStateOf(initialTimer > 0) }
    var timerSeconds by remember(scope) {
        mutableIntStateOf(if (initialTimer > 0) initialTimer else 20)
    }
    var timerInput by remember(scope) {
        mutableStateOf(if (initialTimer > 0) initialTimer.toString() else "20")
    }
    var totalMinutesInput by remember(scope, defaultTotalTimeMinutes) { mutableStateOf(defaultTotalTimeMinutes.coerceIn(0, 600).toString()) }
    var endless by remember(scope) { mutableStateOf(false) }
    var autoNextOnSelect by remember(scope, defaultAutoNextOnSelect) { mutableStateOf(defaultAutoNextOnSelect) }
    var prioritizeUnseen by remember(scope, defaultPrioritizeUnseen) { mutableStateOf(defaultPrioritizeUnseen) }
    var boostWrongQuestions by remember(scope, defaultBoostWrongQuestions) { mutableStateOf(defaultBoostWrongQuestions) }
    var displayMode by remember(scope, defaultDisplayMode) { mutableStateOf(defaultDisplayMode) }
    val selectedOption = options.getOrNull(countIndex.coerceIn(0, options.lastIndex)) ?: CountOption("全部 $total 题", null)
    val bookCount = remember(scope, data, examTypeFilter) {
        PracticePlanner.filterQuestions(data, scope, examTypeFilter = examTypeFilter).map { it.bookId }.distinct().size
    }
    val displayModeEnabled = answerMode == AnswerMode.DEFERRED
    val effectiveDisplayMode = if (displayModeEnabled) displayMode else QuestionDisplayMode.ONE_PER_PAGE
    val canEndless = answerMode != AnswerMode.RECITE && effectiveDisplayMode == QuestionDisplayMode.ONE_PER_PAGE
    val modeIndex = answerMode.ordinal

    ArtBottomSheet(onDismissRequest = onDismiss, scrollable = true) {
        SheetHeader(
            title = scope.title,
            subtitle = if (examTypeFilter.isNotEmpty()) {
                "只做考研真题 · 共 $total 题"
            } else {
                scope.subtitle.ifBlank {
                    when (scope.kind) {
                        ScopeKind.MODULE -> "覆盖 $bookCount 本书 · 共 $total 题"
                        else -> "共 $total 题"
                    }
                }
            },
        )
        if (scopeTotal == 0) {
            EmptyState(
                icon = Icons.Rounded.PlayArrow,
                title = "这里暂时没有题目",
                message = "可以切换其他章节或考试范围，或前往设置导入新的书目包。",
                actionText = "返回",
                onAction = onDismiss,
            )
            return@ArtBottomSheet
        }
        Text(
            "真题来源",
            style = ArtType.Caption1Medium,
            color = colors.labelSecondary,
            modifier = Modifier.padding(start = 4.dp, bottom = 7.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(com.arthistoryquiz.app.ui.theme.ArtShapes.cardSmall, elevation = 4.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "只做考研真题",
                        style = ArtType.SubheadlineMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                        color = colors.labelPrimary,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        when {
                            postgraduateScope -> "当前已是考研专项，题池只包含考研真题"
                            postgraduateInScope == 0 -> "当前练习范围内暂无带考研标签的题目"
                            selectedExamFilter == ExamType.POSTGRADUATE ->
                                "已限制题池：本题范围内共 $postgraduateInScope 道考研真题"
                            else -> "仅保留带“考研真题”标签的题目；本题范围内有 $postgraduateInScope 道"
                        },
                        style = ArtType.Caption1,
                        color = colors.labelSecondary,
                    )
                }
                Spacer(Modifier.width(10.dp))
                ArtSwitch(
                    checked = postgraduateScope || selectedExamFilter == ExamType.POSTGRADUATE,
                    onCheckedChange = { enabled ->
                        selectedExamFilter = if (enabled) ExamType.POSTGRADUATE else null
                    },
                    enabled = !postgraduateScope && postgraduateInScope > 0,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().alpha(0.55f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "只做教师资格考试真题",
                        style = ArtType.SubheadlineMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                        color = colors.labelPrimary,
                    )
                    Text(
                        "暂未开放 · 独立考试标签，题库接入后开放",
                        style = ArtType.Caption1,
                        color = colors.labelSecondary,
                    )
                }
                ArtSwitch(checked = false, onCheckedChange = {}, enabled = false)
            }
            Row(
                modifier = Modifier.fillMaxWidth().alpha(0.55f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "只做美术教师招聘真题",
                        style = ArtType.SubheadlineMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                        color = colors.labelPrimary,
                    )
                    Text(
                        "暂未开放 · 与教师资格、考研标签并行记录，互不覆盖",
                        style = ArtType.Caption1,
                        color = colors.labelSecondary,
                    )
                }
                ArtSwitch(checked = false, onCheckedChange = {}, enabled = false)
            }
        }
        Spacer(Modifier.height(16.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(com.arthistoryquiz.app.ui.theme.ArtShapes.cardSmall, elevation = 4.dp)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("练习范围", style = ArtType.Caption1Medium, color = colors.labelSecondary)
                Spacer(Modifier.weight(1f))
                Text("共 $total 题", style = ArtType.Caption1Medium, color = colors.accent)
            }
            Text(
                text = when (scope.kind) {
                    ScopeKind.EXAM -> "按考试类型筛选真题风格练习，每题附逐条出处解析。"
                    ScopeKind.SINGLE -> "只练习单选题，覆盖三套内置标准题库中的全部单选题。"
                    ScopeKind.OBJECTIVE -> "集中练习客观题：单选、多选、判断与填空题。"
                    ScopeKind.SUBJECTIVE -> "集中练习主观题：名词解释、简答题与论述题。"
                    ScopeKind.BOOK -> "覆盖整本书的已收录题目，适合系统回顾。"
                    ScopeKind.UNIT -> "聚焦单个章节或单元，逐题巩固知识点。"
                    ScopeKind.MODULE -> "同一知识模块跨书联刷，对比不同教材的表述与共同考点。"
                    ScopeKind.WRONG -> "重做最近一次作答错误的题目，答对后自动移出错题本。"
                    ScopeKind.FAVORITES -> "集中练习已收藏的题目，查漏补缺。"
                    else -> "开始一组新的练习。"
                },
                style = ArtType.Footnote,
                color = colors.labelSecondary,
            )
        }
        Spacer(Modifier.height(16.dp))
        Text("题量", style = ArtType.Caption1Medium, color = colors.labelSecondary, modifier = Modifier.padding(start = 4.dp, bottom = 7.dp))
        SegmentedControl(
            items = options.map { it.label },
            selectedIndex = countIndex.coerceIn(0, options.lastIndex),
            onSelect = { countIndex = it },
        )
        Spacer(Modifier.height(16.dp))
        Text("出题顺序", style = ArtType.Caption1Medium, color = colors.labelSecondary, modifier = Modifier.padding(start = 4.dp, bottom = 7.dp))
        SegmentedControl(
            items = listOf("随机顺序", "顺序练习"),
            selectedIndex = orderIndex,
            onSelect = { orderIndex = it },
        )
        Spacer(Modifier.height(16.dp))
        Text("答题模式", style = ArtType.Caption1Medium, color = colors.labelSecondary, modifier = Modifier.padding(start = 4.dp, bottom = 7.dp))
        SegmentedControl(
            items = AnswerMode.entries.map { it.shortLabel },
            selectedIndex = modeIndex.coerceIn(0, AnswerMode.entries.lastIndex),
            onSelect = { index ->
                answerMode = AnswerMode.entries[index]
                if (answerMode == AnswerMode.RECITE) endless = false
                if (answerMode != AnswerMode.DEFERRED) displayMode = QuestionDisplayMode.ONE_PER_PAGE
            },
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = answerMode.description,
            style = ArtType.Footnote,
            color = colors.labelSecondary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Spacer(Modifier.height(14.dp))
        Text("题目展示", style = ArtType.Caption1Medium, color = colors.labelSecondary, modifier = Modifier.padding(start = 4.dp, bottom = 7.dp))
        SegmentedControl(
            items = QuestionDisplayMode.entries.map { it.label },
            selectedIndex = effectiveDisplayMode.ordinal,
            onSelect = { index ->
                displayMode = QuestionDisplayMode.entries[index]
                if (displayMode == QuestionDisplayMode.ALL_PAGED) endless = false
            },
            enabled = displayModeEnabled,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (displayModeEnabled) {
                effectiveDisplayMode.description
            } else {
                "仅“提交后解析”支持纵向全部展示；其他答题模式固定为一题一页。"
            },
            style = ArtType.Footnote,
            color = colors.labelSecondary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text("抽题策略", style = ArtType.Caption1Medium, color = colors.labelSecondary, modifier = Modifier.padding(start = 4.dp, bottom = 7.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(com.arthistoryquiz.app.ui.theme.ArtShapes.cardSmall, elevation = 4.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "优先未做过的题目",
                        style = ArtType.SubheadlineMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                        color = colors.labelPrimary,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "开启做过次数指数：客观题初始为 100，每次出现略降，答对再降；关闭后该指数不参与随机抽题，但仍继续记录。",
                        style = ArtType.Caption1,
                        color = colors.labelSecondary,
                    )
                }
                Spacer(Modifier.width(10.dp))
                ArtSwitch(checked = prioritizeUnseen, onCheckedChange = { prioritizeUnseen = it })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "提高错题权重",
                        style = ArtType.SubheadlineMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                        color = colors.labelPrimary,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "开启对错表现指数：错误越多权重越高，反复错持续加码；答对逐步降低，正确率达到 85% 且最近答对才归零。",
                        style = ArtType.Caption1,
                        color = colors.labelSecondary,
                    )
                }
                Spacer(Modifier.width(10.dp))
                ArtSwitch(checked = boostWrongQuestions, onCheckedChange = { boostWrongQuestions = it })
            }
        }
        if (answerMode != AnswerMode.RECITE) {
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "每题计时提示",
                        style = ArtType.SubheadlineMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                        color = colors.labelPrimary,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (effectiveDisplayMode == QuestionDisplayMode.ALL_PAGED) {
                            "纵向全部展示不使用逐题提示计时；整卷时间仍然生效"
                        } else if (timerEnabled) {
                            "到时只提示可跳过，不锁定作答；修改后自动保存"
                        } else {
                            "默认关闭，开启后默认 20 秒"
                        },
                        style = ArtType.Caption1,
                        color = colors.labelSecondary,
                    )
                }
                ArtSwitch(
                    checked = timerEnabled && effectiveDisplayMode == QuestionDisplayMode.ONE_PER_PAGE,
                    enabled = effectiveDisplayMode == QuestionDisplayMode.ONE_PER_PAGE,
                    onCheckedChange = { enabled ->
                        timerEnabled = enabled
                        if (enabled) {
                            val seconds = timerInput.toIntOrNull()?.coerceIn(1, 300) ?: 20
                            timerSeconds = seconds
                            timerInput = seconds.toString()
                            onTimerSecondsChange(seconds)
                        } else {
                            onTimerSecondsChange(0)
                        }
                    },
                )
            }
            Spacer(Modifier.height(8.dp))
            ArtNumberField(
                value = timerInput,
                onValueChange = {
                    timerInput = it
                    val seconds = it.toIntOrNull()?.coerceIn(1, 300) ?: 1
                    timerSeconds = seconds
                    onTimerSecondsChange(seconds)
                },
                suffix = "秒",
                placeholder = "20",
                maxDigits = 3,
                enabled = timerEnabled && effectiveDisplayMode == QuestionDisplayMode.ONE_PER_PAGE,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                "整卷时间",
                style = ArtType.SubheadlineMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                color = colors.labelPrimary,
            )
            Spacer(Modifier.height(6.dp))
            ArtNumberField(
                value = totalMinutesInput,
                onValueChange = { totalMinutesInput = it },
                suffix = "分钟",
                placeholder = "0",
                maxDigits = 3,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "整卷时间填 0 表示不限时，时间到后统一收卷；每题计时提示始终不影响继续作答。",
                style = ArtType.Footnote,
                color = colors.labelSecondary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "自动下一题",
                        style = ArtType.SubheadlineMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                        color = colors.labelPrimary,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "开启后：即时解析答对后自动进入下一题；提交后解析的单选、判断题选中后自动进入下一题。统一延迟 0.2 秒。",
                        style = ArtType.Caption1,
                        color = colors.labelSecondary,
                    )
                }
                Spacer(Modifier.width(10.dp))
                ArtSwitch(
                    checked = autoNextOnSelect && effectiveDisplayMode == QuestionDisplayMode.ONE_PER_PAGE,
                    onCheckedChange = { autoNextOnSelect = it },
                    enabled = effectiveDisplayMode == QuestionDisplayMode.ONE_PER_PAGE,
                )
            }
        }
        if (canEndless) {
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("无尽模式", style = ArtType.SubheadlineMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = colors.labelPrimary)
                    Spacer(Modifier.height(2.dp))
                    Text("题池用完后自动补充新一轮乱序题，可在总览中结束并查看成绩", style = ArtType.Caption1, color = colors.labelSecondary)
                }
                Spacer(Modifier.width(10.dp))
                ArtSwitch(checked = endless, onCheckedChange = { endless = it })
            }
        }
        if (scope.kind == ScopeKind.WRONG) {
            Spacer(Modifier.height(12.dp))
            Text(
                "错题按最近答错时间排列；重新答对后，该题会从错题本移出并计入掌握进度。",
                style = ArtType.Footnote,
                color = colors.labelSecondary,
            )
        }
        if (onOpenCustomBuilder != null) {
            Spacer(Modifier.height(14.dp))
            ArtButton(
                text = "自定义题型、题量与知识点范围",
                onClick = onOpenCustomBuilder,
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Rounded.Tune,
                style = ArtButtonStyle.GLASS,
                size = ButtonSize.MEDIUM,
            )
        }
        Spacer(Modifier.height(18.dp))
        ArtButton(
            text = "开始练习 · ${if (endless) "无尽" else selectedOption.label}",
            onClick = {
                if (total == 0) {
                    onBlockedMessage?.invoke("该范围暂无题目")
                } else {
                    onStart(
                        selectedOption.value,
                        orderIndex == 0,
                        PracticeOptions(
                            answerMode = answerMode,
                            timerSeconds = if (answerMode == AnswerMode.RECITE || !timerEnabled) 0 else timerSeconds.coerceIn(1, 300),
                            endless = endless && canEndless,
                            autoNextOnSelect = autoNextOnSelect && answerMode != AnswerMode.RECITE && effectiveDisplayMode == QuestionDisplayMode.ONE_PER_PAGE,
                            totalTimeMinutes = totalMinutesInput.toIntOrNull()?.coerceIn(0, 600) ?: 0,
                            prioritizeUnseen = prioritizeUnseen,
                            boostWrongQuestions = boostWrongQuestions,
                            displayMode = effectiveDisplayMode,
                            examTypeFilter = examTypeFilter,
                        ),
                    )
                }
            },
            icon = Icons.Rounded.PlayArrow,
            modifier = Modifier.fillMaxWidth(),
            size = ButtonSize.LARGE,
        )
    }
}

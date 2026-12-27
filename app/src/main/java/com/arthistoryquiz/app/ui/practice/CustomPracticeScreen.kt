package com.arthistoryquiz.app.ui.practice

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arthistoryquiz.app.data.model.AnswerMode
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.Book
import com.arthistoryquiz.app.data.model.BookUnit
import com.arthistoryquiz.app.data.model.ExamType
import com.arthistoryquiz.app.data.model.KnowledgePoint
import com.arthistoryquiz.app.data.model.PracticeOptions
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionDisplayMode
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.data.model.UserSettings
import com.arthistoryquiz.app.data.model.bankLabel
import com.arthistoryquiz.app.data.model.displayTitle
import com.arthistoryquiz.app.domain.CustomPracticePlanner
import com.arthistoryquiz.app.domain.CustomPracticeSpec
import com.arthistoryquiz.app.domain.CustomScopeType
import com.arthistoryquiz.app.ui.components.ArtButton
import com.arthistoryquiz.app.ui.components.ArtButtonStyle
import com.arthistoryquiz.app.ui.components.ArtIconButton
import com.arthistoryquiz.app.ui.components.ArtNumberField
import com.arthistoryquiz.app.ui.components.ArtSwitch
import com.arthistoryquiz.app.ui.components.CollapsingHeader
import com.arthistoryquiz.app.ui.components.SystemBackground
import com.arthistoryquiz.app.ui.components.collapsingHeaderScroll
import com.arthistoryquiz.app.ui.components.GlassCard
import com.arthistoryquiz.app.ui.components.GlassDivider
import com.arthistoryquiz.app.ui.components.PillTag
import com.arthistoryquiz.app.ui.components.SectionHeader
import com.arthistoryquiz.app.ui.components.SegmentedControl
import com.arthistoryquiz.app.ui.components.glassSurface
import com.arthistoryquiz.app.ui.components.navigationBarBottomPadding
import com.arthistoryquiz.app.ui.components.rememberCollapsingHeaderState
import com.arthistoryquiz.app.ui.components.shortUnitTitle
import com.arthistoryquiz.app.ui.components.statusBarTopPadding
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import com.arthistoryquiz.app.ui.theme.ButtonSize
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomPracticeScreen(
    data: BankData,
    settings: UserSettings,
    onBack: () -> Unit,
    onStart: (
        questions: List<Question>,
        pool: List<Question>,
        options: PracticeOptions,
        summary: String,
    ) -> Unit,
    onSaveTimerSeconds: (Int) -> Unit,
) {
    val colors = ArtTheme.colors
    BackHandler(onBack = onBack)

    val allUnitKeys = remember(data.units) { data.units.map { "${it.bookId}::${it.id}" }.toSet() }
    val allKpKeys = remember(data.knowledgePoints) { data.knowledgePoints.map { "${it.bookId}::${it.id}" }.toSet() }
    var scopeType by remember { mutableStateOf(CustomScopeType.ALL) }
    var selectedUnits by remember(data.units) { mutableStateOf(allUnitKeys) }
    var selectedKps by remember(data.knowledgePoints) { mutableStateOf(allKpKeys) }
    var order by remember { mutableStateOf(QuestionType.entries.toList()) }
    var enabled by remember {
        mutableStateOf(QuestionType.entries.associateWith { true })
    }
    val initialAvailable = remember(data.questions) {
        QuestionType.entries.associateWith(data::questionCountOfType)
    }
    var rawCounts by remember {
        mutableStateOf(QuestionType.entries.associateWith { type -> initialAvailable.getValue(type).coerceIn(0, 10).coerceAtLeast(if (initialAvailable.getValue(type) > 0) 1 else 0) })
    }
    var shuffleWithinType by remember { mutableStateOf(true) }
    var prioritizeUnseen by remember { mutableStateOf(true) }
    var boostWrongQuestions by remember { mutableStateOf(true) }
    var onlyPostgraduate by remember { mutableStateOf(false) }
    var answerMode by remember(settings.defaultAnswerMode) { mutableStateOf(settings.defaultAnswerMode) }
    var displayMode by remember { mutableStateOf(QuestionDisplayMode.ONE_PER_PAGE) }
    val initialTimer = settings.timerSeconds.coerceIn(0, 300)
    var timerEnabled by remember { mutableStateOf(initialTimer > 0) }
    var timerSeconds by remember { mutableIntStateOf(if (initialTimer > 0) initialTimer else 20) }
    var timerInput by remember { mutableStateOf(if (initialTimer > 0) initialTimer.toString() else "20") }
    var totalMinutesInput by remember { mutableStateOf("0") }
    var endless by remember { mutableStateOf(false) }
    var autoNextOnSelect by remember(settings.autoNext) { mutableStateOf(settings.autoNext) }
    val headerState = rememberCollapsingHeaderState()
    val displayModeEnabled = answerMode == AnswerMode.DEFERRED
    val effectiveDisplayMode = if (displayModeEnabled) displayMode else QuestionDisplayMode.ONE_PER_PAGE
    val canEndless = answerMode != AnswerMode.RECITE && effectiveDisplayMode == QuestionDisplayMode.ONE_PER_PAGE
    val examTypeFilter = if (onlyPostgraduate) setOf(ExamType.POSTGRADUATE) else emptySet()

    val baseSpec = CustomPracticeSpec(
        scopeType = scopeType,
        unitKeys = selectedUnits,
        knowledgePointKeys = selectedKps,
        orderedTypes = order.filter { enabled[it] == true },
        typeCounts = emptyMap(),
        endless = endless && canEndless,
        shuffleWithinType = shuffleWithinType,
        examTypeFilter = examTypeFilter,
    )
    val unfilteredPool = remember(data, scopeType, selectedUnits, selectedKps) {
        CustomPracticePlanner.filterScope(data, baseSpec.copy(examTypeFilter = emptySet()))
    }
    val postgraduateInScope = remember(unfilteredPool) {
        unfilteredPool.count { ExamType.POSTGRADUATE in it.examTypes }
    }
    val available = remember(data, scopeType, selectedUnits, selectedKps, onlyPostgraduate) {
        CustomPracticePlanner.availableCounts(data, baseSpec)
    }
    val scopePool = remember(data, scopeType, selectedUnits, selectedKps, onlyPostgraduate) {
        CustomPracticePlanner.filterScope(data, baseSpec)
    }
    val effectiveCounts = order.associateWith { type ->
        val avail = available[type] ?: 0
        when {
            avail <= 0 -> 0
            endless && canEndless -> avail
            else -> (rawCounts[type] ?: 0).coerceIn(1, avail)
        }
    }
    val enabledOrdered = order.filter { enabled[it] == true && (available[it] ?: 0) > 0 }
    val previewTotal = if (endless && canEndless) scopePool.count { it.type in enabledOrdered } else enabledOrdered.sumOf { effectiveCounts[it] ?: 0 }
    val summaryOrder = enabledOrdered.joinToString(" → ") { type -> "${type.label.removeSuffix("题")} ${effectiveCounts[type] ?: 0}" }

    fun currentSpec(): CustomPracticeSpec = CustomPracticeSpec(
        scopeType = scopeType,
        unitKeys = selectedUnits,
        knowledgePointKeys = selectedKps,
        orderedTypes = enabledOrdered,
        typeCounts = effectiveCounts,
        endless = endless && canEndless,
        shuffleWithinType = shuffleWithinType,
        examTypeFilter = examTypeFilter,
    )

    SystemBackground(modifier = Modifier.collapsingHeaderScroll(headerState)) {
        Column(modifier = Modifier.fillMaxSize()) {
            CollapsingHeader(
                title = "自定义组卷",
                progress = { headerState.progress },
                showBottomFade = false,
                leading = {
                    ArtIconButton(
                        icon = Icons.Rounded.ArrowBack,
                        contentDescription = "返回",
                        onClick = onBack,
                        style = ArtButtonStyle.GLASS,
                        size = 40.dp,
                        iconSize = 18.dp,
                    )
                },
            )

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { SectionHeader(title = "1 · 真题来源", subtitle = "考试标签与题目来源分开记录，同一题可保留多个标签") }
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 10.dp, padding = PaddingValues(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("只做考研真题", style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    when {
                                        onlyPostgraduate && postgraduateInScope == 0 -> "当前范围没有考研真题，关闭后可按当前范围继续组卷"
                                        postgraduateInScope == 0 -> "当前范围内暂无带考研标签的题目"
                                        onlyPostgraduate -> "已限制题池：当前范围共 $postgraduateInScope 道考研真题"
                                        else -> "仅保留带“考研真题”标签的题目；当前范围有 $postgraduateInScope 道"
                                    },
                                    style = ArtType.Caption1,
                                    color = colors.labelSecondary,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            ArtSwitch(
                                checked = onlyPostgraduate,
                                onCheckedChange = { onlyPostgraduate = it },
                                enabled = onlyPostgraduate || postgraduateInScope > 0,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        GlassDivider(inset = 0.dp)
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth().alpha(0.55f), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("只做教师资格考试真题", style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary)
                                Text("暂未开放 · 独立考试标签，题库接入后开放", style = ArtType.Caption1, color = colors.labelSecondary)
                            }
                            ArtSwitch(checked = false, onCheckedChange = {}, enabled = false)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth().alpha(0.55f), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("只做美术教师招聘真题", style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary)
                                Text("暂未开放 · 与教师资格、考研标签并行记录，互不覆盖", style = ArtType.Caption1, color = colors.labelSecondary)
                            }
                            ArtSwitch(checked = false, onCheckedChange = {}, enabled = false)
                        }
                    }
                }
                item { SectionHeader(title = "2 · 范围筛选", subtitle = "全部题库 / 按书目单元 / 按知识点（跨书）") }
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 10.dp, padding = PaddingValues(14.dp)) {
                        SegmentedControl(
                            items = CustomScopeType.entries.map { it.label },
                            selectedIndex = scopeType.ordinal,
                            onSelect = { scopeType = CustomScopeType.entries[it] },
                        )
                        Spacer(Modifier.height(10.dp))
                        when (scopeType) {
                            CustomScopeType.ALL -> Text(
                                "将使用全部 ${data.questions.size} 道题，可在下方按题型控制题量与顺序。",
                                style = ArtType.Footnote,
                                color = colors.labelSecondary,
                            )
                            CustomScopeType.BOOKS -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("已选 ${selectedUnits.size} / ${allUnitKeys.size} 个单元", style = ArtType.Caption1Medium, color = colors.labelSecondary, modifier = Modifier.weight(1f))
                                    SmallTextAction("全选", onClick = { selectedUnits = allUnitKeys })
                                    Spacer(Modifier.width(10.dp))
                                    SmallTextAction("清空", onClick = { selectedUnits = emptySet() })
                                }
                                Spacer(Modifier.height(8.dp))
                                data.books.forEachIndexed { bookIndex, book ->
                                    if (bookIndex > 0) {
                                        Spacer(Modifier.height(10.dp))
                                        GlassDivider(inset = 0.dp)
                                        Spacer(Modifier.height(10.dp))
                                    }
                                    val units = data.unitsOfBook(book.id)
                                    val keys = units.map { "${book.id}::${it.id}" }
                                    val selectedInBook = keys.count { it in selectedUnits }
                                    val allInBook = keys.isNotEmpty() && selectedInBook == keys.size
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(book.displayTitle, style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary)
                                            Text(
                                                listOfNotNull(
                                                    book.bankLabel.takeIf { it.isNotBlank() },
                                                    "$selectedInBook / ${keys.size} 个单元",
                                                ).joinToString(" · "),
                                                style = ArtType.Caption1,
                                                color = colors.labelSecondary,
                                            )
                                        }
                                        ArtSwitch(
                                            checked = allInBook,
                                            onCheckedChange = { checked ->
                                                selectedUnits = if (checked) selectedUnits + keys else selectedUnits - keys.toSet()
                                            },
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        units.forEach { unit ->
                                            val key = "${book.id}::${unit.id}"
                                            val selected = key in selectedUnits
                                            FilterChip(
                                                text = shortUnitTitle(unit.title),
                                                selected = selected,
                                                onClick = {
                                                    selectedUnits = if (selected) selectedUnits - key else selectedUnits + key
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                            CustomScopeType.KNOWLEDGE_POINTS -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("已选 ${selectedKps.size} / ${allKpKeys.size} 个知识点", style = ArtType.Caption1Medium, color = colors.labelSecondary, modifier = Modifier.weight(1f))
                                    SmallTextAction("全选", onClick = { selectedKps = allKpKeys })
                                    Spacer(Modifier.width(10.dp))
                                    SmallTextAction("清空", onClick = { selectedKps = emptySet() })
                                }
                                Spacer(Modifier.height(8.dp))
                                if (data.knowledgePoints.isEmpty()) {
                                    Text("当前书目包没有知识点数据。", style = ArtType.Footnote, color = colors.labelSecondary)
                                }
                                data.books.forEach { book ->
                                    val kps = data.knowledgePoints.filter { it.bookId == book.id }
                                    if (kps.isNotEmpty()) {
                                        HierarchicalKnowledgeFilter(
                                            book = book,
                                            units = data.unitsOfBook(book.id),
                                            kps = kps,
                                            selectedKps = selectedKps,
                                            onToggleKp = { key ->
                                                selectedKps = if (key in selectedKps) selectedKps - key else selectedKps + key
                                            },
                                        )
                                        Spacer(Modifier.height(10.dp))
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "当前范围内可用：${scopePool.size} 道题",
                            style = ArtType.Caption1,
                            color = colors.accent,
                        )
                    }
                }

                item { SectionHeader(title = "3 · 题型、题量与顺序", subtitle = "题量不超过可用数量；上下箭头调整出题先后顺序") }
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 10.dp, padding = PaddingValues(14.dp)) {
                        order.forEachIndexed { index, type ->
                            if (index > 0) {
                                Spacer(Modifier.height(10.dp))
                                GlassDivider(inset = 0.dp)
                                Spacer(Modifier.height(10.dp))
                            }
                            val avail = available[type] ?: 0
                            val isEnabled = enabled[type] == true && avail > 0
                            val effective = effectiveCounts[type] ?: 0
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(if (isEnabled) colors.accent.copy(alpha = 0.16f) else colors.fillQuaternary),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "${index + 1}",
                                            style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.Bold),
                                            color = if (isEnabled) colors.accent else colors.labelTertiary,
                                        )
                                    }
                                    Spacer(Modifier.width(9.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(type.label, style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = if (avail > 0) colors.labelPrimary else colors.labelTertiary)
                                        Text("可用 $avail 题", style = ArtType.Caption1, color = colors.labelSecondary)
                                    }
                                    ArtIconButton(
                                        icon = Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = "上移${type.label}",
                                        onClick = {
                                            if (index > 0) {
                                                val mutable = order.toMutableList()
                                                val tmp = mutable[index - 1]
                                                mutable[index - 1] = mutable[index]
                                                mutable[index] = tmp
                                                order = mutable
                                            }
                                        },
                                        style = ArtButtonStyle.PLAIN,
                                        size = 30.dp,
                                        iconSize = 18.dp,
                                        enabled = index > 0,
                                        tint = colors.labelSecondary,
                                    )
                                    ArtIconButton(
                                        icon = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "下移${type.label}",
                                        onClick = {
                                            if (index < order.lastIndex) {
                                                val mutable = order.toMutableList()
                                                val tmp = mutable[index + 1]
                                                mutable[index + 1] = mutable[index]
                                                mutable[index] = tmp
                                                order = mutable
                                            }
                                        },
                                        style = ArtButtonStyle.PLAIN,
                                        size = 30.dp,
                                        iconSize = 18.dp,
                                        enabled = index < order.lastIndex,
                                        tint = colors.labelSecondary,
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    ArtSwitch(
                                        checked = enabled[type] == true && avail > 0,
                                        onCheckedChange = { checked ->
                                            enabled = enabled + (type to checked)
                                        },
                                        enabled = avail > 0,
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 35.dp)) {
                                    ArtIconButton(
                                        icon = Icons.Rounded.Remove,
                                        contentDescription = "减少${type.label}题量",
                                        onClick = {
                                            if (avail > 0) rawCounts = rawCounts + (type to (effective - 1).coerceAtLeast(1))
                                        },
                                        style = ArtButtonStyle.TINTED,
                                        size = 32.dp,
                                        iconSize = 16.dp,
                                        enabled = isEnabled && !(endless && canEndless) && effective > 1,
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = when {
                                            avail == 0 -> "暂无题目"
                                            endless && canEndless -> "全部 $avail 题（无尽循环）"
                                            else -> "$effective 题"
                                        },
                                        style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isEnabled) colors.labelPrimary else colors.labelTertiary,
                                        modifier = Modifier.width(118.dp),
                                    )
                                    ArtIconButton(
                                        icon = Icons.Rounded.Add,
                                        contentDescription = "增加${type.label}题量",
                                        onClick = {
                                            if (avail > 0) rawCounts = rawCounts + (type to (effective + 1).coerceAtMost(avail))
                                        },
                                        style = ArtButtonStyle.TINTED,
                                        size = 32.dp,
                                        iconSize = 16.dp,
                                        enabled = isEnabled && !(endless && canEndless) && effective < avail,
                                    )
                                    Spacer(Modifier.weight(1f))
                                    if (isEnabled) {
                                        PillTag(text = if (endless && canEndless) "循环" else "第 ${index + 1} 组", color = colors.accent)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        GlassDivider(inset = 0.dp)
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("同题型内随机顺序", style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary)
                                Text("关闭后按题库原始顺序出题；题型之间始终按上面的先后顺序排列", style = ArtType.Caption1, color = colors.labelSecondary)
                            }
                            Spacer(Modifier.width(10.dp))
                            ArtSwitch(checked = shuffleWithinType, onCheckedChange = { shuffleWithinType = it })
                        }
                        if (shuffleWithinType) {
                            Spacer(Modifier.height(12.dp))
                            GlassDivider(inset = 0.dp)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "抽题策略",
                                style = ArtType.Caption1Medium,
                                color = colors.labelSecondary,
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("优先未做过的题目", style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary)
                                    Text("开启做过次数指数；关闭只停止影响抽题，仍继续记录", style = ArtType.Caption1, color = colors.labelSecondary)
                                }
                                Spacer(Modifier.width(10.dp))
                                ArtSwitch(checked = prioritizeUnseen, onCheckedChange = { prioritizeUnseen = it })
                            }
                            Spacer(Modifier.height(12.dp))
                            GlassDivider(inset = 0.dp)
                            Spacer(Modifier.height(12.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("提高错题权重", style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary)
                                    Text("开启对错表现指数；反复错持续加码，正确率达到 85% 且最近答对才归零", style = ArtType.Caption1, color = colors.labelSecondary)
                                }
                                Spacer(Modifier.width(10.dp))
                                ArtSwitch(checked = boostWrongQuestions, onCheckedChange = { boostWrongQuestions = it })
                            }
                        }
                    }
                }

                item { SectionHeader(title = "4 · 答题设置", subtitle = "答题模式、整卷时间、自动跳题、展示与无尽模式") }
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 10.dp, padding = PaddingValues(14.dp)) {
                        Text("答题模式", style = ArtType.Caption1Medium, color = colors.labelSecondary)
                        Spacer(Modifier.height(7.dp))
                        SegmentedControl(
                            items = AnswerMode.entries.map { it.shortLabel },
                            selectedIndex = answerMode.ordinal,
                            onSelect = {
                                answerMode = AnswerMode.entries[it]
                                if (answerMode == AnswerMode.RECITE) endless = false
                                if (answerMode != AnswerMode.DEFERRED) displayMode = QuestionDisplayMode.ONE_PER_PAGE
                            },
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(answerMode.description, style = ArtType.Footnote, color = colors.labelSecondary)
                        Spacer(Modifier.height(14.dp))
                        Text("题目展示", style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary)
                        Spacer(Modifier.height(6.dp))
                        SegmentedControl(
                            items = QuestionDisplayMode.entries.map { it.label },
                            selectedIndex = effectiveDisplayMode.ordinal,
                            onSelect = { index ->
                                displayMode = QuestionDisplayMode.entries[index]
                                if (displayMode == QuestionDisplayMode.ALL_PAGED) endless = false
                            },
                            enabled = displayModeEnabled,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (displayModeEnabled) effectiveDisplayMode.description else "仅“提交后解析”支持纵向全部展示；其他答题模式固定为一题一页。",
                            style = ArtType.Caption1,
                            color = colors.labelSecondary,
                        )
                        if (answerMode != AnswerMode.RECITE) {
                            Spacer(Modifier.height(14.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("每题计时提示", style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary)
                                    Text(
                                        when {
                                            effectiveDisplayMode == QuestionDisplayMode.ALL_PAGED -> "纵向全部展示不使用逐题提示计时；整卷时间仍然生效"
                                            timerEnabled -> "到时只提示可跳过，修改后自动保存"
                                            else -> "默认关闭，开启后默认 20 秒"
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
                                            onSaveTimerSeconds(seconds)
                                        } else {
                                            onSaveTimerSeconds(0)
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
                                    onSaveTimerSeconds(seconds)
                                },
                                suffix = "秒",
                                maxDigits = 3,
                                enabled = timerEnabled && effectiveDisplayMode == QuestionDisplayMode.ONE_PER_PAGE,
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                "整卷时间",
                                style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.labelPrimary,
                            )
                            Spacer(Modifier.height(6.dp))
                            ArtNumberField(
                                value = totalMinutesInput,
                                onValueChange = { totalMinutesInput = it },
                                suffix = "分钟",
                                maxDigits = 3,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text("整卷时间到后统一收卷，0 表示不限时；每题提示不锁定作答。", style = ArtType.Caption1, color = colors.labelSecondary)
                            Spacer(Modifier.height(14.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("自动下一题", style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary)
                                    Text(
                                        "即时解析答对后自动进入下一题；提交后解析的单选、判断题选中后自动进入下一题，统一延迟 0.2 秒。",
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
                            GlassDivider(inset = 0.dp)
                            Spacer(Modifier.height(12.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("无尽模式", style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary)
                                    Text("忽略题量上限，题池用完后自动补充新一轮乱序题；可在总览结束并查看成绩", style = ArtType.Caption1, color = colors.labelSecondary)
                                }
                                Spacer(Modifier.width(10.dp))
                                ArtSwitch(checked = endless, onCheckedChange = { endless = it })
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(64.dp)) }
            }

            // Bottom summary bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassSurface(
                        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                        elevation = 18.dp,
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            endless && canEndless -> "无尽模式 · 题池 $previewTotal 题"
                            else -> "已选 $previewTotal 题"
                        },
                        style = ArtType.Headline,
                        color = colors.labelPrimary,
                    )
                    Text(
                        text = if (summaryOrder.isBlank()) "请至少选择一种有题目的题型" else summaryOrder,
                        style = ArtType.Caption1,
                        color = colors.labelSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(10.dp))
                ArtButton(
                    text = if (endless && canEndless) "开始无尽刷题" else "开始练习",
                    onClick = {
                        val spec = currentSpec()
                        val options = PracticeOptions(
                            answerMode = answerMode,
                            timerSeconds = if (
                                answerMode == AnswerMode.RECITE ||
                                !timerEnabled ||
                                effectiveDisplayMode != QuestionDisplayMode.ONE_PER_PAGE
                            ) 0 else timerSeconds.coerceIn(1, 300),
                            endless = spec.endless,
                            autoNextOnSelect = autoNextOnSelect && answerMode != AnswerMode.RECITE && effectiveDisplayMode == QuestionDisplayMode.ONE_PER_PAGE,
                            totalTimeMinutes = totalMinutesInput.toIntOrNull()?.coerceIn(0, 600) ?: 0,
                            prioritizeUnseen = prioritizeUnseen,
                            boostWrongQuestions = boostWrongQuestions,
                            displayMode = effectiveDisplayMode,
                            examTypeFilter = examTypeFilter,
                        )
                        val questions = CustomPracticePlanner.buildQuestions(
                            data = data,
                            spec = spec,
                            seed = System.nanoTime(),
                            options = options,
                        )
                        if (questions.isNotEmpty()) {
                            val pool = if (spec.endless) questions else emptyList()
                            val summary = if (spec.endless) "无尽模式 · 题池 ${questions.size} 题 · $summaryOrder"
                            else "自定义组卷 · $summaryOrder"
                            onStart(
                                questions,
                                pool,
                                options,
                                summary,
                            )
                        }
                    },
                    icon = Icons.Rounded.PlayArrow,
                    style = ArtButtonStyle.PRIMARY,
                    size = ButtonSize.MEDIUM,
                    enabled = previewTotal > 0 && enabledOrdered.isNotEmpty(),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HierarchicalKnowledgeFilter(
    book: Book,
    units: List<BookUnit>,
    kps: List<KnowledgePoint>,
    selectedKps: Set<String>,
    onToggleKp: (String) -> Unit,
) {
    val colors = ArtTheme.colors
    val partGroups = remember(units) { units.groupBy { it.part.ifBlank { "未分编" } } }
    var expandedPart by remember(book.id) { mutableStateOf(partGroups.keys.firstOrNull().orEmpty()) }
    var expandedChapters by remember(book.id) { mutableStateOf(emptySet<String>()) }
    val selectedCount = kps.count { "${it.bookId}::${it.id}" in selectedKps }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ArtShapes.cardSmall)
            .background(colors.fillQuaternary)
            .padding(12.dp),
    ) {
        Text(
            text = "《${book.displayTitle}》",
            style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold),
            color = colors.labelPrimary,
        )
        if (book.bankLabel.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(book.bankLabel, style = ArtType.Caption2, color = colors.labelSecondary)
        }
        Spacer(Modifier.height(3.dp))
        Text(
            "已选 $selectedCount / ${kps.size} 个节级知识点",
            style = ArtType.Caption1,
            color = colors.labelSecondary,
        )
        Spacer(Modifier.height(9.dp))
        partGroups.forEach { (part, partUnits) ->
            val partExpanded = part == expandedPart
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ArtShapes.pill)
                    .clickable(role = Role.Button) {
                        expandedPart = if (partExpanded) "" else part
                    }
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(part, style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold), color = colors.accent, modifier = Modifier.weight(1f))
                Icon(
                    if (partExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (partExpanded) "收起$part" else "展开$part",
                    tint = colors.labelSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (partExpanded) {
                partUnits.forEach { unit ->
                    val chapterKps = kps.filter { it.unitId == unit.id }
                    if (chapterKps.isNotEmpty()) {
                        val chapterExpanded = unit.id in expandedChapters
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 8.dp)
                                .clip(ArtShapes.cardSmall)
                                .clickable(role = Role.Button) {
                                    expandedChapters = if (chapterExpanded) expandedChapters - unit.id else expandedChapters + unit.id
                                }
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(shortUnitTitle(unit.title), style = ArtType.Caption1Medium, color = colors.labelPrimary)
                                Text("${chapterKps.size} 个知识点", style = ArtType.Caption2, color = colors.labelSecondary)
                            }
                            Icon(
                                if (chapterExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (chapterExpanded) "收起${unit.title}" else "展开${unit.title}",
                                tint = colors.labelSecondary,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                        if (chapterExpanded) {
                            FlowRow(
                                modifier = Modifier.padding(start = 14.dp, top = 4.dp, bottom = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                chapterKps.forEach { kp ->
                                    val key = "${kp.bookId}::${kp.id}"
                                    FilterChip(
                                        text = kp.title,
                                        selected = key in selectedKps,
                                        onClick = { onToggleKp(key) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallTextAction(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold),
        color = ArtTheme.colors.accent,
        modifier = Modifier
            .clip(ArtShapes.pill)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
    )
}

@Composable
private fun FilterChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = ArtTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .clip(ArtShapes.pill)
            .background(if (selected) colors.accent.copy(alpha = if (colors.dark) 0.22f else 0.13f) else colors.fillQuaternary)
            .border(1.dp, if (selected) colors.accent.copy(alpha = 0.6f) else colors.separator, ArtShapes.pill)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            style = ArtType.Caption1Medium.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
            color = if (selected) colors.accent else colors.labelSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

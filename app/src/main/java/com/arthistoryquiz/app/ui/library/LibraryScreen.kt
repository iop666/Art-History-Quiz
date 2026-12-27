package com.arthistoryquiz.app.ui.library

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.Book
import com.arthistoryquiz.app.data.model.ExamType
import com.arthistoryquiz.app.data.model.PracticeOptions
import com.arthistoryquiz.app.data.model.PracticeScope
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.data.model.ScopeKind
import com.arthistoryquiz.app.data.model.UserSettings
import com.arthistoryquiz.app.data.model.bankLabel
import com.arthistoryquiz.app.data.model.displayTitle
import com.arthistoryquiz.app.domain.DailyPracticePolicy
import com.arthistoryquiz.app.ui.components.ArtButton
import com.arthistoryquiz.app.ui.components.ArtButtonStyle
import com.arthistoryquiz.app.ui.components.ArtBottomSheet
import com.arthistoryquiz.app.ui.components.ArtIconButton
import com.arthistoryquiz.app.ui.components.ArtSearchField
import com.arthistoryquiz.app.ui.components.CollapsingHeader
import com.arthistoryquiz.app.ui.components.SystemBackground
import com.arthistoryquiz.app.ui.components.collapsingHeaderScroll
import com.arthistoryquiz.app.ui.components.BookCoverArt
import com.arthistoryquiz.app.ui.components.EmptyState
import com.arthistoryquiz.app.ui.components.GlassCard
import com.arthistoryquiz.app.ui.components.IconTile
import com.arthistoryquiz.app.ui.components.LargeHeader
import com.arthistoryquiz.app.ui.components.LinearProgressBar
import com.arthistoryquiz.app.ui.components.PillTag
import com.arthistoryquiz.app.ui.components.PracticeSetupSheet
import com.arthistoryquiz.app.ui.components.QuestionDetailSheet
import com.arthistoryquiz.app.ui.components.SegmentedControl
import com.arthistoryquiz.app.ui.components.SectionHeader
import com.arthistoryquiz.app.ui.components.SheetHeader
import com.arthistoryquiz.app.ui.components.categoryTone
import com.arthistoryquiz.app.ui.components.navigationBarBottomPadding
import com.arthistoryquiz.app.ui.components.rememberCollapsingHeaderState
import com.arthistoryquiz.app.ui.components.shortUnitTitle
import com.arthistoryquiz.app.ui.components.statusBarTopPadding
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import com.arthistoryquiz.app.ui.theme.ButtonSize
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.roundToInt
import java.time.LocalDate

@Composable
fun LibraryScreen(
    data: BankData,
    settings: UserSettings,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onOpenBook: (String) -> Unit,
    onStartPractice: (PracticeScope, Int?, Boolean, PracticeOptions) -> Unit,
    onOpenImport: () -> Unit,
    onOpenCustomPractice: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSaveTimerSeconds: (Int) -> Unit,
    onMessage: (String) -> Unit,
) {
    val colors = ArtTheme.colors
    val today = LocalDate.now()
    val dailyCompletedToday = remember(data.sessions, today) {
        DailyPracticePolicy.isCompletedToday(data.sessions, today)
    }
    var query by rememberSaveable { mutableStateOf("") }
    var showSearchSheet by rememberSaveable { mutableStateOf(false) }
    var setupScope by remember { mutableStateOf<PracticeScope?>(null) }
    var detailUid by remember { mutableStateOf<String?>(null) }
    val headerState = rememberCollapsingHeaderState()
    val hazeState = rememberHazeState()
    val trimmedQuery = query.trim()
    val safeSelectedTab = selectedTab.coerceIn(0, 2)
    val pagerState = rememberPagerState(initialPage = safeSelectedTab, pageCount = { 3 })
    var headerTarget by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(safeSelectedTab) {
        if (pagerState.currentPage != safeSelectedTab) pagerState.animateScrollToPage(safeSelectedTab)
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.distinctUntilChanged().collect { onSelectTab(it) }
    }
    LaunchedEffect(headerTarget, pagerState.isScrollInProgress, pagerState.settledPage) {
        if (headerTarget != null && !pagerState.isScrollInProgress && pagerState.settledPage == headerTarget) {
            headerTarget = null
        }
    }
    val contentTopInset = statusBarTopPadding() + 70.dp
    val bottomPad = navigationBarBottomPadding() + 104.dp
    val searchResults = remember(data.questions, data.knowledgePoints, trimmedQuery) {
        if (trimmedQuery.isEmpty()) emptyList() else {
            val q = trimmedQuery.lowercase()
            data.questions.filter { question ->
                question.stem.lowercase().contains(q) ||
                    question.options.any { it.text.lowercase().contains(q) } ||
                    question.tip?.lowercase()?.contains(q) == true ||
                    question.explanation.any { it.text.lowercase().contains(q) } ||
                    question.examTypes.any { it.label.lowercase().contains(q) || it.shortLabel.lowercase().contains(q) } ||
                    question.knowledgePoints.any { local ->
                        val kp = data.knowledgePointByLocalId(question.bookId, local)
                        kp != null && (kp.title.lowercase().contains(q) || kp.keywords.any { k -> k.lowercase().contains(q) })
                    }
            }.take(80)
        }
    }

    SystemBackground(modifier = Modifier.collapsingHeaderScroll(headerState)) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize().hazeSource(hazeState)) {
                HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                    val pagePadding = PaddingValues(20.dp, contentTopInset, 20.dp, bottomPad)
                    when (page) {
                        0 -> ExamTab(
                            data = data,
                            contentPadding = pagePadding,
                            onOpenSetup = { setupScope = it },
                            onOpenCustomPractice = onOpenCustomPractice,
                            dailyCount = settings.dailyGoal,
                            dailyCompletedToday = dailyCompletedToday,
                            onStartDaily = {
                                onStartPractice(
                                    DailyPracticePolicy.scope(),
                                    settings.dailyGoal,
                                    true,
                                    DailyPracticePolicy.options(),
                                )
                            },
                        )
                        1 -> BooksTab(
                            data = data,
                            contentPadding = pagePadding,
                            onOpenBook = onOpenBook,
                            onOpenImport = onOpenImport,
                        )
                        else -> ModulesTab(
                            data = data,
                            contentPadding = pagePadding,
                            onOpenSetup = { setupScope = it },
                            onBlockedMessage = onMessage,
                        )
                    }
                }
            }
            CollapsingHeader(
                title = "题库",
                progress = { headerState.progress },
                hazeState = hazeState,
                compactContent = {
                    SegmentedControl(
                        items = listOf("形式", "书目", "模块"),
                        selectedIndex = safeSelectedTab,
                        onSelect = {
                            headerTarget = it
                            onSelectTab(it)
                        },
                        compact = true,
                        selectionPosition = if (headerTarget == null) {
                            { (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 2f) }
                        } else null,
                    )
                },
                compactContentWidth = 148.dp,
                alwaysShowCompactContent = true,
                modifier = Modifier.align(Alignment.TopCenter),
                trailing = {
                    ArtIconButton(
                        icon = Icons.Rounded.Search,
                        contentDescription = "搜索题库",
                        onClick = { showSearchSheet = true },
                        style = ArtButtonStyle.GLASS,
                        size = 42.dp,
                    )
                },
            )
        }
    }

    if (showSearchSheet) {
        LibrarySearchSheet(
            query = query,
            onQueryChange = { query = it },
            results = searchResults,
            data = data,
            onOpenQuestion = { uid ->
                showSearchSheet = false
                query = ""
                detailUid = uid
            },
            onDismiss = {
                showSearchSheet = false
                query = ""
            },
        )
    }

    setupScope?.let { scope ->
        PracticeSetupSheet(
            scope = scope,
            data = data,
            defaultAnswerMode = settings.defaultAnswerMode,
            defaultTimerSeconds = settings.timerSeconds,
            defaultAutoNextOnSelect = settings.autoNext,
            onTimerSecondsChange = onSaveTimerSeconds,
            onDismiss = { setupScope = null },
            onStart = { count, shuffle, options ->
                setupScope = null
                onStartPractice(scope, count, shuffle, options)
            },
            onOpenCustomBuilder = {
                setupScope = null
                onOpenCustomPractice()
            },
            onBlockedMessage = onMessage,
        )
    }

    detailUid?.let { uid ->
        val question = data.questionByUid(uid)
        if (question != null) {
            QuestionDetailSheet(
                question = question,
                data = data,
                isFavorite = question.uid in data.favorites,
                onToggleFavorite = { onToggleFavorite(question.uid) },
                onDismiss = { detailUid = null },
            )
        }
    }
}

@Composable
private fun LibrarySearchSheet(
    query: String,
    onQueryChange: (String) -> Unit,
    results: List<Question>,
    data: BankData,
    onOpenQuestion: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ArtTheme.colors
    val hasQuery = query.trim().isNotEmpty()
    ArtBottomSheet(onDismissRequest = onDismiss, scrollable = true) {
        SheetHeader(
            title = "搜索题库",
            subtitle = "搜索题目、解析、知识点或考试",
            trailing = {
                ArtIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "关闭搜索",
                    onClick = onDismiss,
                    style = ArtButtonStyle.GLASS,
                    size = 36.dp,
                    iconSize = 17.dp,
                )
            },
        )
        ArtSearchField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = "输入作者、作品、知识点或关键词",
        )
        Spacer(Modifier.height(14.dp))
        if (!hasQuery) {
            Text(
                text = "输入关键词后，将在题干、选项、解析、考试类型与知识点中搜索。",
                style = ArtType.Subheadline,
                color = colors.labelSecondary,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 18.dp),
            )
        } else if (results.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.SearchOff,
                title = "没有找到相关题目",
                message = "试试更短的关键词，例如作者名、作品名或“六法”。",
            )
        } else {
            Text(
                text = "找到 ${results.size} 道相关题目",
                style = ArtType.Footnote,
                color = colors.labelSecondary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
            Spacer(Modifier.height(8.dp))
            results.forEach { question ->
                QuestionSearchRow(
                    question = question,
                    data = data,
                    onClick = { onOpenQuestion(question.uid) },
                )
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun ExamTab(
    data: BankData,
    contentPadding: PaddingValues,
    onOpenSetup: (PracticeScope) -> Unit,
    onOpenCustomPractice: () -> Unit,
    dailyCount: Int,
    dailyCompletedToday: Boolean,
    onStartDaily: () -> Unit,
) {
    val colors = ArtTheme.colors
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        item {
            GlassCard(
                onClick = {
                    onOpenSetup(
                        PracticeScope(
                            kind = ScopeKind.RANDOM,
                            title = "随机组卷",
                            subtitle = "从全部题库随机抽题",
                        ),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                elevation = 14.dp,
                colorTop = colors.accent.copy(alpha = if (colors.dark) 0.26f else 0.16f),
                colorBottom = colors.accent.copy(alpha = if (colors.dark) 0.12f else 0.07f),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(color = colors.accent, size = 46.dp, shape = RoundedCornerShape(15.dp)) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = colors.accent, modifier = Modifier.size(23.dp))
                    }
                    Spacer(Modifier.width(13.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("随机组卷", style = ArtType.Title3, color = colors.labelPrimary)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "从全部 ${data.questions.size} 道题中随机抽题，可自选题量与顺序",
                            style = ArtType.Footnote,
                            color = colors.labelSecondary,
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.labelTertiary, modifier = Modifier.size(20.dp))
                }
            }
        }
        item {
            GlassCard(
                onClick = onOpenCustomPractice,
                modifier = Modifier.fillMaxWidth(),
                elevation = 10.dp,
                padding = PaddingValues(15.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(color = colors.purple, size = 46.dp, shape = RoundedCornerShape(15.dp)) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = colors.purple, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(13.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("自定义组卷", style = ArtType.Headline, color = colors.labelPrimary)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "自选书目/单元/知识点、题型题量与先后顺序，支持无尽模式",
                            style = ArtType.Footnote,
                            color = colors.labelSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.labelTertiary, modifier = Modifier.size(20.dp))
                }
            }
        }
        item {
            val singleCount = data.questionCountOfType(QuestionType.SINGLE)
            GlassCard(
                onClick = {
                    onOpenSetup(
                        PracticeScope(
                            kind = ScopeKind.SINGLE,
                            title = "单选练习",
                            subtitle = "只做单选题 · 共 $singleCount 题",
                        ),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                elevation = 10.dp,
                padding = PaddingValues(15.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(color = colors.accent, size = 44.dp, shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Rounded.RadioButtonChecked, contentDescription = null, tint = colors.accent, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("单选练习", style = ArtType.Headline, color = colors.labelPrimary)
                        Spacer(Modifier.height(3.dp))
                        Text("只做全部书目中的单选题，不含其他题型", style = ArtType.Footnote, color = colors.labelSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    PillTag(text = "$singleCount 题", color = colors.accent)
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.labelTertiary, modifier = Modifier.size(19.dp))
                }
            }
        }
        item {
            val objectiveCount = QuestionType.entries
                .filter(QuestionType::isObjective)
                .sumOf(data::questionCountOfType)
            GlassCard(
                onClick = {
                    onOpenSetup(
                        PracticeScope(
                            kind = ScopeKind.OBJECTIVE,
                            title = "客观题专项",
                            subtitle = "单选、多选、判断、填空 · 共 $objectiveCount 题",
                        ),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                elevation = 10.dp,
                padding = PaddingValues(15.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(color = colors.green, size = 44.dp, shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.FactCheck, contentDescription = null, tint = colors.green, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("客观题专项", style = ArtType.Headline, color = colors.labelPrimary)
                        Spacer(Modifier.height(3.dp))
                        Text("单选、多选、判断与填空，集中巩固细节考点", style = ArtType.Footnote, color = colors.labelSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    PillTag(text = "$objectiveCount 题", color = colors.green)
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.labelTertiary, modifier = Modifier.size(19.dp))
                }
            }
        }
        item {
            val subjectiveCount = QuestionType.entries
                .filterNot(QuestionType::isObjective)
                .sumOf(data::questionCountOfType)
            GlassCard(
                onClick = {
                    onOpenSetup(
                        PracticeScope(
                            kind = ScopeKind.SUBJECTIVE,
                            title = "主观题专项",
                            subtitle = "名词解释、简答、论述 · 共 $subjectiveCount 题",
                        ),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                elevation = 10.dp,
                padding = PaddingValues(15.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(color = colors.purple, size = 44.dp, shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Rounded.School, contentDescription = null, tint = colors.purple, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("主观题专项", style = ArtType.Headline, color = colors.labelPrimary)
                        Spacer(Modifier.height(3.dp))
                        Text("名词解释、简答与论述，系统训练组织与表达", style = ArtType.Footnote, color = colors.labelSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    PillTag(text = "$subjectiveCount 题", color = colors.purple)
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.labelTertiary, modifier = Modifier.size(19.dp))
                }
            }
        }
        items(ExamType.entries) { exam ->
            val isDaily = exam == ExamType.DAILY
            val examQuestions = if (isDaily) data.questionsOfType(QuestionType.SINGLE) else data.questionsOfExam(exam)
            val count = examQuestions.size
            val answered = examQuestions.count { data.progress[it.uid]?.attempts ?: 0 > 0 }
            val attempts = examQuestions.sumOf { data.progress[it.uid]?.attempts ?: 0 }
            val correct = examQuestions.sumOf { data.progress[it.uid]?.correctCount ?: 0 }
            val accuracy = if (attempts == 0) null else (correct * 100f / attempts).roundToInt()
            val tone = when (exam) {
                ExamType.DAILY -> colors.accent
                ExamType.POSTGRADUATE -> colors.indigo
                ExamType.TEACHER_QUALIFICATION -> colors.green
                ExamType.TEACHER_RECRUITMENT -> colors.orange
            }
            val icon = when (exam) {
                ExamType.DAILY -> Icons.Rounded.LocalFireDepartment
                ExamType.POSTGRADUATE -> Icons.Rounded.School
                ExamType.TEACHER_QUALIFICATION -> Icons.Rounded.Verified
                ExamType.TEACHER_RECRUITMENT -> Icons.Rounded.Work
            }
            GlassCard(
                onClick = when {
                    isDaily -> ({ onStartDaily() })
                    exam.isOpen -> ({
                        onOpenSetup(
                            PracticeScope(
                                kind = ScopeKind.EXAM,
                                id = exam.key,
                                title = exam.label,
                                subtitle = "${exam.shortLabel}专项 · 共 $count 题",
                            ),
                        )
                    })
                    else -> null
                },
                modifier = Modifier.fillMaxWidth(),
                shape = ArtShapes.card,
                elevation = 10.dp,
                padding = PaddingValues(15.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(color = tone, size = 46.dp, shape = RoundedCornerShape(15.dp)) {
                        Icon(icon, contentDescription = null, tint = tone, modifier = Modifier.size(23.dp))
                    }
                    Spacer(Modifier.width(13.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(exam.label, style = ArtType.Headline, color = colors.labelPrimary)
                            Spacer(Modifier.width(8.dp))
                            PillTag(
                                text = when {
                                    isDaily && dailyCompletedToday -> "今日已完成"
                                    isDaily -> "$dailyCount 题"
                                    exam.isOpen -> "$count 题"
                                    else -> "暂未开放"
                                },
                                color = when {
                                    isDaily && dailyCompletedToday -> colors.green
                                    exam.isOpen -> tone
                                    else -> colors.labelSecondary
                                },
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            when {
                                isDaily -> "全部书目随机抽取单选题，固定题量，不提供其他设置。"
                                exam.isOpen -> exam.description
                                else -> "该考试专项暂未开放，当前仅开放日常刷题和考研。"
                            },
                            style = ArtType.Footnote,
                            color = colors.labelSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (isDaily) {
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (dailyCompletedToday) Icons.Rounded.CheckCircle else Icons.Rounded.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = if (dailyCompletedToday) colors.green else tone,
                                    modifier = Modifier.size(17.dp),
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = if (dailyCompletedToday) {
                                        "今日已完成，点击可继续开启新的一轮"
                                    } else {
                                        "本次 $dailyCount 题 · 全部书目随机单选"
                                    },
                                    style = ArtType.Caption1Medium,
                                    color = if (dailyCompletedToday) colors.green else colors.labelSecondary,
                                )
                            }
                        } else if (exam.isOpen) {
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LinearProgressBar(
                                    progress = if (count == 0) 0f else answered.toFloat() / count,
                                    modifier = Modifier.weight(1f),
                                    height = 5.dp,
                                    color = tone,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = if (accuracy == null) "已答 $answered/$count" else "已答 $answered/$count · 正确率 $accuracy%",
                                    style = ArtType.Caption1,
                                    color = colors.labelSecondary,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    if (exam.isOpen) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.labelTertiary, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun BooksTab(
    data: BankData,
    contentPadding: PaddingValues,
    onOpenBook: (String) -> Unit,
    onOpenImport: () -> Unit,
) {
    val colors = ArtTheme.colors
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (data.books.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Rounded.Download,
                    title = "还没有书目",
                    message = "导入一个 GitHub 书目包，或恢复内置基础书目。",
                    actionText = "导入书目包",
                    onAction = onOpenImport,
                )
            }
        } else {
            items(data.books, key = { it.id }) { book ->
                BookCard(book = book, data = data, onClick = { onOpenBook(book.id) })
            }
        }
        item {
            GlassCard(
                onClick = onOpenImport,
                modifier = Modifier.fillMaxWidth(),
                shape = ArtShapes.cardSmall,
                elevation = 6.dp,
                border = true,
                padding = PaddingValues(14.dp),
                colorTop = colors.accent.copy(alpha = if (colors.dark) 0.14f else 0.07f),
                colorBottom = colors.accent.copy(alpha = if (colors.dark) 0.07f else 0.03f),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(color = colors.accent, size = 40.dp, shape = RoundedCornerShape(13.dp)) {
                        Icon(Icons.Rounded.Download, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("导入 GitHub 书目包", style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary)
                        Spacer(Modifier.height(2.dp))
                        Text("支持 book-package.json、Release ZIP 与本地 .zip/.json", style = ArtType.Caption1, color = colors.labelSecondary)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.labelTertiary, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BookCard(
    book: Book,
    data: BankData,
    onClick: () -> Unit,
) {
    val colors = ArtTheme.colors
    val qs = data.questionsOfBook(book.id)
    val units = data.unitsOfBook(book.id)
    val kpCount = data.knowledgeOverviewCount(book.id)
    val kpLabel = if (data.knowledgeDirectoryOfBook(book.id).isNotEmpty()) "知识主题" else "知识点"
    val answered = qs.count { data.progress[it.uid]?.attempts ?: 0 > 0 }
    val attempts = qs.sumOf { data.progress[it.uid]?.attempts ?: 0 }
    val correct = qs.sumOf { data.progress[it.uid]?.correctCount ?: 0 }
    val accuracy = if (attempts == 0) null else (correct * 100f / attempts).roundToInt()
    val percent = if (qs.isEmpty()) 0 else (answered * 100f / qs.size).roundToInt()
    GlassCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        elevation = 12.dp,
        padding = PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BookCoverArt(
                book = book,
                modifier = Modifier.width(76.dp).height(102.dp),
                cornerRadius = 16.dp,
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = book.displayTitle,
                    style = ArtType.Title3,
                    color = colors.labelPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (book.bankLabel.isNotBlank() || book.isDefault || book.source != "builtin") {
                    Spacer(Modifier.height(5.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (book.bankLabel.isNotBlank()) {
                            PillTag(text = book.bankLabel, color = colors.indigo)
                        }
                        PillTag(
                            text = if (book.isDefault) "默认" else if (book.source == "github") "GitHub" else "导入",
                            color = if (book.isDefault) colors.accent else colors.purple,
                        )
                    }
                }
                if (book.subtitle.isNotBlank()) {
                    Spacer(Modifier.height(1.dp))
                    Text(book.subtitle, style = ArtType.Footnote, color = colors.labelSecondary)
                }
                Spacer(Modifier.height(3.dp))
                Text(book.authorsText, style = ArtType.Footnote, color = colors.labelSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(
                    listOf("${units.size} 个章节", "${qs.size} 道题", "$kpCount 个$kpLabel").joinToString(" · "),
                    style = ArtType.Caption1,
                    color = colors.labelTertiary,
                )
                Spacer(Modifier.height(8.dp))
                LinearProgressBar(progress = if (qs.isEmpty()) 0f else answered.toFloat() / qs.size, height = 5.dp)
                Spacer(Modifier.height(5.dp))
                Row {
                    Text(
                        text = if (accuracy == null) "已答 $answered / ${qs.size}" else "已答 $answered · 正确率 $accuracy%",
                        style = ArtType.Caption1,
                        color = colors.labelSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    Text("$percent%", style = ArtType.Caption1Medium, color = colors.accent)
                }
            }
        }
    }
}

private data class ModuleSummary(
    val module: com.arthistoryquiz.app.data.model.ArtModule,
    val questionCount: Int,
    val bookCount: Int,
    val seriesCount: Int,
    val topicCount: Int,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModulesTab(
    data: BankData,
    contentPadding: PaddingValues,
    onOpenSetup: (PracticeScope) -> Unit,
    onBlockedMessage: (String) -> Unit,
) {
    val colors = ArtTheme.colors
    val modules = remember(data.modules, data.bookModules, data.books, data.questions, data.knowledgeDirectory, data.knowledgePoints, data.units) {
        val declared = data.modules.associateBy { it.id }
        val moduleIds = linkedSetOf<String>()
        data.bookModules.forEach { moduleIds += it.moduleId }
        data.modules.forEach { moduleIds += it.id }
        data.questions.forEach { moduleIds += it.modules }
        moduleIds.mapNotNull { id ->
            val books = data.booksForModule(id)
            if (books.isEmpty()) return@mapNotNull null
            val module = declared[id] ?: com.arthistoryquiz.app.data.model.ArtModule(id = id, title = id)
            ModuleSummary(
                module = module,
                questionCount = data.questionsOfModule(id).size,
                bookCount = books.size,
                seriesCount = books.map { it.seriesKey }.distinct().size,
                topicCount = data.knowledgeOverviewCountOfModule(id),
            )
        }.sortedWith(
            compareByDescending<ModuleSummary> { it.seriesCount }
                .thenByDescending { it.questionCount }
                .thenBy { it.module.title },
        )
    }
    val multiBookModules = modules.filter { it.seriesCount >= 2 }
    val singleBookModules = modules.filter { it.seriesCount == 1 }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 8.dp, padding = PaddingValues(14.dp)) {
                Text("按教材组织模块", style = ArtType.Headline, color = colors.labelPrimary)
                Spacer(Modifier.height(4.dp))
                Text("多书模块用于横向对比联刷；单书模块保留所属教材与题库层级，便于按书查看。", style = ArtType.Footnote, color = colors.labelSecondary)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillTag(text = "多书联刷 ${multiBookModules.size}", color = colors.purple)
                    PillTag(text = "单书模块 ${singleBookModules.size}", color = colors.accent)
                }
            }
        }
        if (modules.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Rounded.Layers,
                    title = "暂无知识模块",
                    message = "导入包含 modules 字段的书目包后，即可按模块跨书联刷。",
                )
            }
        } else {
            if (multiBookModules.isNotEmpty()) {
                item {
                    SectionHeader(title = "多书联刷", subtitle = "同一模块跨教材对比，${multiBookModules.size} 个")
                }
                items(multiBookModules, key = { "multi-${it.module.id}" }) { summary ->
                    ModuleHierarchyCard(
                        summary = summary,
                        data = data,
                        onOpenSetup = onOpenSetup,
                        onBlockedMessage = onBlockedMessage,
                    )
                }
            }
            if (singleBookModules.isNotEmpty()) {
                item {
                    SectionHeader(title = "单书模块", subtitle = "按教材归属查看，${singleBookModules.size} 个")
                }
                items(singleBookModules, key = { "single-${it.module.id}" }) { summary ->
                    ModuleHierarchyCard(
                        summary = summary,
                        data = data,
                        onOpenSetup = onOpenSetup,
                        onBlockedMessage = onBlockedMessage,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModuleHierarchyCard(
    summary: ModuleSummary,
    data: BankData,
    onOpenSetup: (PracticeScope) -> Unit,
    onBlockedMessage: (String) -> Unit,
) {
    val colors = ArtTheme.colors
    val module = summary.module
    val books = data.booksForModule(module.id)
    val tone = categoryTone(module.id)
    val seriesGroups = books.groupBy { it.seriesKey }.values.toList()
    val singleBookLine = if (summary.seriesCount == 1 && seriesGroups.isNotEmpty()) {
        val group = seriesGroups.first()
        val bankNames = group.mapNotNull { it.bankLabel.takeIf(String::isNotBlank) }.distinct()
        listOf("《${group.first().displayTitle}》", bankNames.joinToString(" / ").takeIf { it.isNotBlank() }.orEmpty())
            .filter { it.isNotBlank() }
            .joinToString(" · ")
    } else ""
    val coverage = buildList {
        add("${summary.seriesCount} 套教材")
        if (summary.bookCount > summary.seriesCount) add("${summary.bookCount} 个题库")
        add("${summary.questionCount} 道题")
        if (summary.topicCount > 0) add("${summary.topicCount} 个知识主题")
    }.joinToString(" · ")
    GlassCard(
        onClick = {
            if (summary.questionCount > 0) {
                onOpenSetup(
                    PracticeScope(
                        kind = ScopeKind.MODULE,
                        id = module.id,
                        title = module.title,
                        subtitle = if (singleBookLine.isNotBlank()) "$singleBookLine · $coverage" else "同模块联刷 · $coverage",
                    ),
                )
            } else {
                onBlockedMessage("该模块暂无题目")
            }
        },
        modifier = Modifier.fillMaxWidth(),
        shape = ArtShapes.card,
        elevation = 10.dp,
        padding = PaddingValues(15.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            IconTile(color = tone.main, size = 44.dp, shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Rounded.Layers, contentDescription = null, tint = tone.main, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = module.title,
                        style = ArtType.Headline,
                        color = colors.labelPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    if (summary.seriesCount >= 2) {
                        Spacer(Modifier.width(6.dp))
                        PillTag(text = "多书联刷", color = colors.purple)
                    }
                }
                if (singleBookLine.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "所属书目：$singleBookLine",
                        style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold),
                        color = tone.main,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (module.description.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(module.description, style = ArtType.Footnote, color = colors.labelSecondary, maxLines = 2)
                }
                if (summary.seriesCount >= 2) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        seriesGroups.map { group -> group.first().displayTitle }.distinct().take(3).forEach { title ->
                            PillTag(text = "《$title》", color = tone.main)
                        }
                        val totalSeries = seriesGroups.size
                        if (totalSeries > 3) PillTag(text = "+${totalSeries - 3}", color = colors.labelSecondary)
                    }
                }
                Spacer(Modifier.height(9.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        coverage,
                        style = ArtType.Caption1,
                        color = colors.labelSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        if (summary.seriesCount >= 2) "开始联刷" else "开始练习",
                        style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold),
                        color = tone.main,
                    )
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = tone.main, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun QuestionSearchRow(
    question: Question,
    data: BankData,
    onClick: () -> Unit,
) {
    val colors = ArtTheme.colors
    val progress = data.progress[question.uid]
    val book = data.bookById(question.bookId)
    val unit = data.unitById(question.bookId, question.unitId)
    val isFavorite = question.uid in data.favorites
    GlassCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = ArtShapes.cardSmall,
        elevation = 8.dp,
        padding = PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PillTag(text = question.type.label, color = Color(com.arthistoryquiz.app.ui.components.questionTypeColor(question.type)))
                    PillTag(text = com.arthistoryquiz.app.ui.components.difficultyLabel(question.difficulty), color = colors.labelSecondary)
                    if (isFavorite) {
                        Icon(Icons.Rounded.Star, contentDescription = "已收藏", tint = colors.orange, modifier = Modifier.size(15.dp))
                    }
                    if (question.image != null) {
                        PillTag(text = "配图", color = colors.teal)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = question.stem,
                    style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.Medium),
                    color = colors.labelPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(7.dp))
                Text(
                    text = listOfNotNull(book?.displayTitle?.let { "《$it》" }, unit?.let { shortUnitTitle(it.title) }).joinToString(" · "),
                    style = ArtType.Caption1,
                    color = colors.labelSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            val (icon, tint) = when {
                progress == null || progress.attempts == 0 -> Icons.Rounded.ChevronRight to colors.labelTertiary
                progress.lastCorrect == true -> Icons.Rounded.Check to colors.green
                else -> Icons.Rounded.Close to colors.red
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(if (progress == null || progress.attempts == 0) colors.fillQuaternary else tint.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            }
        }
    }
}

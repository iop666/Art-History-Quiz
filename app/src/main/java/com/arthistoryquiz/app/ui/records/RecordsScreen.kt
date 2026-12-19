package com.arthistoryquiz.app.ui.records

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
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import com.arthistoryquiz.app.data.model.Attempt
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.Book
import com.arthistoryquiz.app.data.model.BookUnit
import com.arthistoryquiz.app.data.model.PracticeOptions
import com.arthistoryquiz.app.data.model.PracticeScope
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.ScopeKind
import com.arthistoryquiz.app.data.model.UserSettings
import com.arthistoryquiz.app.domain.StatsCalculator
import com.arthistoryquiz.app.domain.HistoryPlanner
import com.arthistoryquiz.app.ui.components.ArtButton
import com.arthistoryquiz.app.ui.components.ArtButtonStyle
import com.arthistoryquiz.app.ui.components.ArtBottomSheet
import com.arthistoryquiz.app.ui.components.ArtIconButton
import com.arthistoryquiz.app.ui.components.ArtSearchField
import com.arthistoryquiz.app.ui.components.BookCoverArt
import com.arthistoryquiz.app.ui.components.CollapsingHeader
import com.arthistoryquiz.app.ui.components.SystemBackground
import com.arthistoryquiz.app.ui.components.collapsingHeaderScroll
import com.arthistoryquiz.app.ui.components.EmptyState
import com.arthistoryquiz.app.ui.components.GlassCard
import com.arthistoryquiz.app.ui.components.GlassDivider
import com.arthistoryquiz.app.ui.components.IconTile
import com.arthistoryquiz.app.ui.components.LargeHeader
import com.arthistoryquiz.app.ui.components.LinearProgressBar
import com.arthistoryquiz.app.ui.components.MasteryRing
import com.arthistoryquiz.app.ui.components.MetricBlock
import com.arthistoryquiz.app.ui.components.PillTag
import com.arthistoryquiz.app.ui.components.PracticeSetupSheet
import com.arthistoryquiz.app.ui.components.QuestionDetailSheet
import com.arthistoryquiz.app.ui.components.QuestionFilterBar
import com.arthistoryquiz.app.ui.components.QuestionFilterSelection
import com.arthistoryquiz.app.ui.components.filterQuestions
import com.arthistoryquiz.app.ui.components.rememberCollapsingHeaderState
import com.arthistoryquiz.app.ui.components.SectionHeader
import com.arthistoryquiz.app.ui.components.SheetHeader
import com.arthistoryquiz.app.ui.components.WeeklyBarChart
import com.arthistoryquiz.app.ui.components.categoryTone
import com.arthistoryquiz.app.ui.components.difficultyLabel
import com.arthistoryquiz.app.ui.components.navigationBarBottomPadding
import com.arthistoryquiz.app.ui.components.questionTypeColor
import com.arthistoryquiz.app.ui.components.shortUnitTitle
import com.arthistoryquiz.app.ui.components.statusBarTopPadding
import com.arthistoryquiz.app.ui.practice.modeLabel
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import com.arthistoryquiz.app.ui.theme.ButtonSize
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.roundToInt

@Composable
fun RecordsScreen(
    data: BankData,
    settings: UserSettings,
    onStartPractice: (PracticeScope, Int?, Boolean, PracticeOptions) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenResult: (String) -> Unit,
    onOpenCustomPractice: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onSaveTimerSeconds: (Int) -> Unit,
    onMessage: (String) -> Unit,
) {
    val colors = ArtTheme.colors
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var setupScope by remember { mutableStateOf<PracticeScope?>(null) }
    var detailUid by remember { mutableStateOf<String?>(null) }
    var showSearchSheet by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val headerState = rememberCollapsingHeaderState()
    val hazeState = rememberHazeState()
    val safeTab = tab.coerceIn(0, 3)
    val pagerState = rememberPagerState(initialPage = safeTab, pageCount = { 4 })
    var headerTarget by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(safeTab) {
        if (pagerState.currentPage != safeTab) pagerState.animateScrollToPage(safeTab)
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.distinctUntilChanged().collect { tab = it }
    }
    LaunchedEffect(headerTarget, pagerState.isScrollInProgress, pagerState.settledPage) {
        if (headerTarget != null && !pagerState.isScrollInProgress && pagerState.settledPage == headerTarget) {
            headerTarget = null
        }
    }
    val pagerSelectionPosition = if (headerTarget == null) {
        (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 3f)
    } else null
    val headerBottom = statusBarTopPadding() + lerp(68.dp, 52.dp, headerState.progress)
    val contentTopInset = headerBottom + 2.dp
    val bottomPad = navigationBarBottomPadding() + 104.dp
    val today = LocalDate.now()
    val stats = remember(data.progress, data.attempts, data.favorites, data.questions, today) {
        StatsCalculator.compute(data, today)
    }
    val trimmedQuery = query.trim().lowercase()
    val recordedUids = remember(data.attempts, data.favorites) {
        data.attempts.map { it.questionUid }.toSet() + data.favorites
    }
    val searchResults = remember(data.questions, recordedUids, trimmedQuery) {
        if (trimmedQuery.isEmpty()) emptyList() else data.questions.filter { question ->
            question.uid in recordedUids && (
                question.stem.lowercase().contains(trimmedQuery) ||
                    question.options.any { it.text.lowercase().contains(trimmedQuery) } ||
                    data.bookById(question.bookId)?.title?.lowercase()?.contains(trimmedQuery) == true ||
                    data.unitById(question.bookId, question.unitId)?.title?.lowercase()?.contains(trimmedQuery) == true ||
                    question.explanation.any { it.text.lowercase().contains(trimmedQuery) }
                )
        }.take(80)
    }

    SystemBackground(modifier = Modifier.collapsingHeaderScroll(headerState)) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize().hazeSource(hazeState)) {
                HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                    val pagePadding = PaddingValues(20.dp, contentTopInset, 20.dp, bottomPad)
                    when (page) {
                        0 -> StatsTab(
                            data = data,
                            settings = settings,
                            stats = stats,
                            contentPadding = pagePadding,
                            onOpenLibrary = onOpenLibrary,
                            onOpenWrong = { tab = 2 },
                        )
                        1 -> HistoryTab(
                            data = data,
                            settings = settings,
                            contentPadding = pagePadding,
                            onOpenResult = onOpenResult,
                            onOpenLibrary = onOpenLibrary,
                        )
                        2 -> WrongTab(
                            data = data,
                            contentPadding = pagePadding,
                            onOpenDetail = { detailUid = it },
                            onOpenLibrary = onOpenLibrary,
                            onRedo = {
                                setupScope = PracticeScope(
                                    kind = ScopeKind.WRONG,
                                    title = "错题重做",
                                    subtitle = "重做最近一次答错的题目",
                                )
                            },
                        )
                        else -> FavoritesTab(
                            data = data,
                            contentPadding = pagePadding,
                            onOpenDetail = { detailUid = it },
                            onOpenLibrary = onOpenLibrary,
                            onPractice = {
                                setupScope = PracticeScope(
                                    kind = ScopeKind.FAVORITES,
                                    title = "收藏练习",
                                    subtitle = "集中练习已收藏的题目",
                                )
                            },
                        )
                    }
                }
            }
            CollapsingHeader(
                title = "记录",
                progress = headerState.progress,
                hazeState = hazeState,
                compactContent = {
                    SegmentedControl3(
                        items = listOf("统计", "历史", "错题本", "收藏"),
                        selectedIndex = safeTab,
                        onSelect = {
                            headerTarget = it
                            tab = it
                        },
                        compact = true,
                        selectionPosition = pagerSelectionPosition,
                    )
                },
                compactContentWidth = 184.dp,
                alwaysShowCompactContent = true,
                modifier = Modifier.align(Alignment.TopCenter),
                trailing = {
                    ArtIconButton(
                        icon = Icons.Rounded.Search,
                        contentDescription = "搜索记录",
                        onClick = { showSearchSheet = true },
                        style = ArtButtonStyle.GLASS,
                        size = 42.dp,
                    )
                },
            )
        }
    }

    if (showSearchSheet) {
        RecordsSearchSheet(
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
        val question = data.questions.firstOrNull { it.uid == uid }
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
private fun RecordsSearchSheet(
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
            title = "搜索记录",
            subtitle = "搜索已作答、错题或收藏题目",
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
            placeholder = "输入题干、选项、解析、书目或关键词",
        )
        Spacer(Modifier.height(14.dp))
        if (!hasQuery) {
            Text(
                text = "输入关键词后，将在已作答、错题和收藏题目中搜索。",
                style = ArtType.Subheadline,
                color = colors.labelSecondary,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 18.dp),
            )
        } else if (results.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.SearchOff,
                title = "没有找到相关记录",
                message = "搜索范围仅包含已作答、错题和收藏题目。",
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
                val attempts = data.attempts.count { it.questionUid == question.uid }
                val meta = when {
                    question.uid in data.favorites && data.progress[question.uid]?.isWrong == true -> "错题 · 已收藏 · 作答 $attempts 次"
                    question.uid in data.favorites -> "已收藏 · 作答 $attempts 次"
                    data.progress[question.uid]?.isWrong == true -> "错题 · 作答 $attempts 次"
                    else -> "作答 $attempts 次"
                }
                QuestionListCard(
                    question = question,
                    data = data,
                    accentColor = colors.accent,
                    metaText = meta,
                    onClick = { onOpenQuestion(question.uid) },
                )
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun SegmentedControl3(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    compact: Boolean = false,
    selectionPosition: Float? = null,
) {
    com.arthistoryquiz.app.ui.components.SegmentedControl(
        items = items,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        compact = compact,
        selectionPosition = selectionPosition,
    )
}

private data class UnitMasteryItem(
    val book: Book,
    val unit: BookUnit,
    val total: Int,
    val answered: Int,
    val attempts: Int,
    val correct: Int,
    val accuracy: Int?,
) {
    val id: String get() = "${book.id}::${unit.id}"
}

private data class BookMasteryGroup(
    val book: Book,
    val units: List<UnitMasteryItem>,
) {
    val total: Int get() = units.sumOf { it.total }
    val answered: Int get() = units.sumOf { it.answered }
    val attempts: Int get() = units.sumOf { it.attempts }
    val correct: Int get() = units.sumOf { it.correct }
    val accuracy: Int? get() = if (attempts == 0) null else (correct * 100f / attempts).roundToInt()
}

@Composable
private fun StatsTab(
    data: BankData,
    settings: UserSettings,
    stats: com.arthistoryquiz.app.data.model.LearningStats,
    contentPadding: PaddingValues,
    onOpenLibrary: () -> Unit,
    onOpenWrong: () -> Unit,
) {
    val colors = ArtTheme.colors
    var expandedBooks by remember { mutableStateOf(emptySet<String>()) }
    val unitItems = remember(data.books, data.units, data.questions, data.progress) {
        val list = mutableListOf<UnitMasteryItem>()
        data.books.forEach { book ->
            data.unitsOfBook(book.id).forEach { unit ->
                val qs = data.questionsOfUnit(book.id, unit.id)
                if (qs.isNotEmpty()) {
                    val answered = qs.count { data.progress[it.uid]?.attempts ?: 0 > 0 }
                    val attempts = qs.sumOf { data.progress[it.uid]?.attempts ?: 0 }
                    val correct = qs.sumOf { data.progress[it.uid]?.correctCount ?: 0 }
                    list += UnitMasteryItem(
                        book = book,
                        unit = unit,
                        total = qs.size,
                        answered = answered,
                        attempts = attempts,
                        correct = correct,
                        accuracy = if (attempts == 0) null else (correct * 100f / attempts).roundToInt(),
                    )
                }
            }
        }
        list
    }
    val bookGroups = remember(unitItems, data.books) {
        data.books.mapNotNull { book ->
            val units = unitItems.filter { it.book.id == book.id }
            units.takeIf { it.isNotEmpty() }?.let { BookMasteryGroup(book, it) }
        }
    }
    val recentAttempts = remember(data.attempts) { data.attempts.takeLast(6).reversed() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = ArtShapes.cardLarge,
                elevation = 14.dp,
                padding = PaddingValues(18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MasteryRing(
                        progress = stats.accuracy,
                        size = 96.dp,
                        strokeWidth = 9.dp,
                        color = colors.accent,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${(stats.accuracy * 100).roundToInt()}%",
                                style = ArtType.Title3.copy(fontWeight = FontWeight.Bold),
                                color = colors.labelPrimary,
                            )
                            Text("正确率", style = ArtType.Caption2, color = colors.labelSecondary)
                        }
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("累计作答", style = ArtType.Caption1Medium, color = colors.labelSecondary)
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = stats.totalAttempts.toString(),
                                style = ArtType.Metric.copy(fontSize = 32.sp, lineHeight = 36.sp),
                                color = colors.labelPrimary,
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("题", style = ArtType.Subheadline, color = colors.labelSecondary, modifier = Modifier.padding(bottom = 4.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PillTag(text = "连续 ${stats.streakDays} 天", color = colors.orange)
                            PillTag(text = "掌握 ${stats.masteredCount} 题", color = colors.green)
                        }
                    }
                }
            }
        }

        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                elevation = 12.dp,
                padding = PaddingValues(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("近 7 天学习节奏", style = ArtType.Headline, color = colors.labelPrimary)
                        Spacer(Modifier.height(2.dp))
                        Text("每日目标 ${settings.dailyGoal} 题", style = ArtType.Caption1, color = colors.labelSecondary)
                    }
                    PillTag(text = "今日 ${stats.todayCount} 题", color = colors.accent)
                }
                Spacer(Modifier.height(14.dp))
                WeeklyBarChart(weekly = stats.weekly, goal = settings.dailyGoal)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "今日正确 ${stats.todayCorrect} 题 · 正确率 ${if (stats.todayCount == 0) "—" else "${(stats.todayCorrect * 100f / stats.todayCount).roundToInt()}%"}",
                    style = ArtType.Caption1,
                    color = colors.labelSecondary,
                )
            }
        }

        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                elevation = 10.dp,
                padding = PaddingValues(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MetricBlock(
                        label = "正确率",
                        value = "${(stats.accuracy * 100).roundToInt()}%",
                        modifier = Modifier.weight(1f),
                    )
                    Box(modifier = Modifier.width(0.6.dp).height(44.dp).background(colors.separator))
                    MetricBlock(
                        label = "学习时长",
                        value = StatsCalculator.formatCompactDuration(stats.totalTimeMs),
                        modifier = Modifier.weight(1f).padding(start = 12.dp),
                    )
                    Box(modifier = Modifier.width(0.6.dp).height(44.dp).background(colors.separator))
                    MetricBlock(
                        label = "已掌握",
                        value = "${stats.masteredCount} 题",
                        modifier = Modifier.weight(1f).padding(start = 12.dp),
                    )
                }
            }
        }

        item { Spacer(Modifier.height(2.dp)) }
        item {
            SectionHeader(title = "章节掌握", subtitle = "按书目单元统计作答与正确率")
        }
        if (bookGroups.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 8.dp) {
                    Text("暂无章节数据，导入书目包后会自动显示。", style = ArtType.Subheadline, color = colors.labelSecondary)
                }
            }
        } else {
            items(bookGroups.size, key = { bookGroups[it].book.id }) { index ->
                val group = bookGroups[index]
                val expanded = group.book.id in expandedBooks
                val bookTone = categoryTone(group.book.id)
                val accuracy = group.accuracy
                GlassCard(
                    onClick = {
                        expandedBooks = if (expanded) expandedBooks - group.book.id else expandedBooks + group.book.id
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = ArtShapes.card,
                    elevation = 10.dp,
                    padding = PaddingValues(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BookCoverArt(
                            book = group.book,
                            modifier = Modifier.width(42.dp).height(58.dp),
                            cornerRadius = 10.dp,
                            compact = true,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = group.book.title,
                                style = ArtType.Headline,
                                color = colors.labelPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${group.units.size} 个章节 · 共 ${group.total} 题",
                                style = ArtType.Caption1,
                                color = colors.labelSecondary,
                            )
                            Spacer(Modifier.height(8.dp))
                            LinearProgressBar(
                                progress = group.answered.toFloat() / group.total.coerceAtLeast(1),
                                height = 5.dp,
                                color = bookTone.main,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (accuracy == null) "尚未作答" else "已答 ${group.answered}/${group.total} · 正确率 $accuracy%",
                                style = ArtType.Caption1,
                                color = colors.labelSecondary,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (expanded) "收起章节" else "展开章节",
                            tint = colors.labelTertiary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    AnimatedVisibility(visible = expanded) {
                        Column {
                            Spacer(Modifier.height(12.dp))
                            GlassDivider(inset = 0.dp)
                            Spacer(Modifier.height(4.dp))
                            group.units.forEachIndexed { unitIndex, item ->
                                if (unitIndex > 0) GlassDivider(inset = 42.dp)
                                val tone = categoryTone(item.unit.id + item.book.id)
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IconTile(color = tone.main, size = 34.dp, shape = RoundedCornerShape(11.dp)) {
                                        Text(
                                            text = (unitIndex + 1).toString().padStart(2, '0'),
                                            style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.Bold),
                                            color = tone.main,
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = shortUnitTitle(item.unit.title),
                                            style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = colors.labelPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.height(5.dp))
                                        LinearProgressBar(
                                            progress = item.answered.toFloat() / item.total.coerceAtLeast(1),
                                            height = 4.dp,
                                            color = tone.main,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = if (item.accuracy == null) "尚未作答 · 共 ${item.total} 题" else "已答 ${item.answered}/${item.total} · 正确率 ${item.accuracy}%",
                                            style = ArtType.Caption1,
                                            color = colors.labelSecondary,
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (item.answered == 0) "未开始" else "${item.answered}/${item.total}",
                                        style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (item.answered == 0) colors.labelTertiary else tone.main,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(2.dp)) }
        item {
            SectionHeader(
                title = "最近作答",
                subtitle = "最近 ${recentAttempts.size} 次记录",
                actionText = if (stats.wrongCount > 0) "错题本" else null,
                onAction = if (stats.wrongCount > 0) onOpenWrong else null,
            )
        }
        if (recentAttempts.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Rounded.History,
                    title = "还没有作答记录",
                    message = "从任意考试、书目或模块开始第一组练习，答题后这里会自动生成统计与错题本。",
                    actionText = "去题库选题",
                    onAction = onOpenLibrary,
                )
            }
        } else {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 10.dp, padding = PaddingValues(0.dp)) {
                    recentAttempts.forEachIndexed { index, attempt ->
                        val q = data.questions.firstOrNull { it.uid == attempt.questionUid }
                        if (index > 0) GlassDivider(inset = 58.dp)
                        RecentAttemptRow(attempt = attempt, question = q)
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentAttemptRow(attempt: Attempt, question: Question?) {
    val colors = ArtTheme.colors
    val tint = if (attempt.isCorrect) colors.green else colors.red
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .background(tint.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (attempt.isCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.Replay,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(17.dp),
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = question?.stem ?: "题目已从题库移除",
                style = ArtType.Subheadline,
                color = colors.labelPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${modeLabel(attempt.mode)} · ${formatRelativeTime(attempt.answeredAt)} · ${if (attempt.isCorrect) "答对" else "答错"}",
                style = ArtType.Caption1,
                color = colors.labelSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HistoryTab(
    data: BankData,
    settings: UserSettings,
    contentPadding: PaddingValues,
    onOpenResult: (String) -> Unit,
    onOpenLibrary: () -> Unit,
) {
    val colors = ArtTheme.colors
    val formatter = remember { DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss") }
    val history = remember(data.sessions, settings.historyLimit) {
        HistoryPlanner.visible(data.sessions, settings.historyLimit)
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (settings.historyLimit == 0) {
            item {
                EmptyState(
                    icon = Icons.Rounded.History,
                    title = "历史记录已关闭",
                    message = "可前往设置 → 练习 → 历史测试记录重新开启。",
                )
            }
        } else if (history.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Rounded.History,
                    title = "暂无历史测试",
                    message = "完成一次练习或模拟测验后，开始时间、结束时间与成绩会保存在这里。",
                    actionText = "去题库刷题",
                    onAction = onOpenLibrary,
                )
            }
        } else {
            items(history.size, key = { history[it].id }) { index ->
                val item = history[index]
                val started = Instant.ofEpochMilli(item.startedAt).atZone(ZoneId.systemDefault()).format(formatter)
                val finished = Instant.ofEpochMilli(item.finishedAt ?: 0L).atZone(ZoneId.systemDefault()).format(formatter)
                GlassCard(
                    onClick = { onOpenResult(item.id) },
                    modifier = Modifier.fillMaxWidth(),
                    elevation = 9.dp,
                    padding = PaddingValues(15.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(color = colors.accent, size = 40.dp, shape = RoundedCornerShape(13.dp)) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = ArtType.Headline, color = colors.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(2.dp))
                            Text("${modeLabel(item.mode)} · ${item.correctCount}/${item.total} 题", style = ArtType.Caption1Medium, color = colors.accent)
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.labelTertiary, modifier = Modifier.size(19.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("开始  $started", style = ArtType.Footnote, color = colors.labelSecondary)
                    Spacer(Modifier.height(3.dp))
                    Text("结束  $finished", style = ArtType.Footnote, color = colors.labelSecondary)
                    Spacer(Modifier.height(5.dp))
                    Text("点击进入该次成绩、错题回顾与全部题目解析", style = ArtType.Caption1, color = colors.labelTertiary)
                }
            }
        }
    }
}

@Composable
private fun WrongTab(
    data: BankData,
    contentPadding: PaddingValues,
    onOpenDetail: (String) -> Unit,
    onOpenLibrary: () -> Unit,
    onRedo: () -> Unit,
) {
    val colors = ArtTheme.colors
    val wrong = remember(data.questions, data.progress) {
        data.questions.filter { data.progress[it.uid]?.isWrong == true }
            .sortedByDescending { data.progress[it.uid]?.lastAnsweredAt ?: 0L }
    }
    var filter by remember { mutableStateOf(QuestionFilterSelection()) }
    val visible = remember(wrong, filter) { filterQuestions(wrong, data, filter) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (wrong.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Rounded.CheckCircle,
                    title = "错题本是空的",
                    message = "答错的题目会自动收进这里；重新答对后，该题会自动移出错题本。",
                    actionText = "去题库刷题",
                    onAction = onOpenLibrary,
                )
            }
        } else {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 8.dp, padding = PaddingValues(14.dp)) {
                    QuestionFilterBar(data = data, selection = filter, resultCount = visible.size, onSelectionChange = { filter = it })
                }
            }
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = 12.dp,
                    padding = PaddingValues(16.dp),
                    colorTop = colors.red.copy(alpha = if (colors.dark) 0.18f else 0.1f),
                    colorBottom = colors.red.copy(alpha = if (colors.dark) 0.08f else 0.04f),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(color = colors.red, size = 42.dp, shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Rounded.Replay, contentDescription = null, tint = colors.red, modifier = Modifier.size(21.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${visible.size} 道错题待巩固", style = ArtType.Headline, color = colors.labelPrimary)
                            Spacer(Modifier.height(2.dp))
                            Text("按最近答错时间排序 · 答对后自动移出", style = ArtType.Caption1, color = colors.labelSecondary)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    ArtButton(
                        text = "重做全部错题",
                        onClick = onRedo,
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.Rounded.Replay,
                        style = ArtButtonStyle.TINTED,
                        size = ButtonSize.MEDIUM,
                    )
                }
            }
            if (visible.isEmpty()) {
                item {
                    Text("当前筛选下没有错题，可切换书目目录或知识点模块。", style = ArtType.Footnote, color = colors.labelSecondary, modifier = Modifier.padding(vertical = 12.dp))
                }
            }
            items(visible.size, key = { visible[it].uid }) { index ->
                val q = visible[index]
                val progress = data.progress[q.uid]
                QuestionListCard(
                    question = q,
                    data = data,
                    accentColor = colors.red,
                    metaText = "最近答错 · 累计作答 ${progress?.attempts ?: 0} 次，答对 ${progress?.correctCount ?: 0} 次",
                    onClick = { onOpenDetail(q.uid) },
                )
            }
        }
    }
}

@Composable
private fun FavoritesTab(
    data: BankData,
    contentPadding: PaddingValues,
    onOpenDetail: (String) -> Unit,
    onOpenLibrary: () -> Unit,
    onPractice: () -> Unit,
) {
    val colors = ArtTheme.colors
    val favorites = remember(data.questions, data.favorites, data.favoriteTimes) {
        data.questions.filter { it.uid in data.favorites }
            .sortedByDescending { data.favoriteTimes[it.uid] ?: 0L }
    }
    var filter by remember { mutableStateOf(QuestionFilterSelection()) }
    val visible = remember(favorites, filter) { filterQuestions(favorites, data, filter) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (favorites.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Rounded.StarBorder,
                    title = "还没有收藏题目",
                    message = "在答题或题目详情页点击星标，把重点题、易错题收进收藏夹。",
                    actionText = "去题库浏览",
                    onAction = onOpenLibrary,
                )
            }
        } else {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 8.dp, padding = PaddingValues(14.dp)) {
                    QuestionFilterBar(data = data, selection = filter, resultCount = visible.size, onSelectionChange = { filter = it })
                }
            }
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = 12.dp,
                    padding = PaddingValues(16.dp),
                    colorTop = colors.orange.copy(alpha = if (colors.dark) 0.18f else 0.1f),
                    colorBottom = colors.orange.copy(alpha = if (colors.dark) 0.08f else 0.04f),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(color = colors.orange, size = 42.dp, shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Rounded.Star, contentDescription = null, tint = colors.orange, modifier = Modifier.size(21.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("已收藏 ${visible.size} 道题", style = ArtType.Headline, color = colors.labelPrimary)
                            Spacer(Modifier.height(2.dp))
                            Text("点击题目查看解析与书目依据", style = ArtType.Caption1, color = colors.labelSecondary)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    ArtButton(
                        text = "练习收藏题目",
                        onClick = onPractice,
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.Rounded.Star,
                        style = ArtButtonStyle.TINTED,
                        size = ButtonSize.MEDIUM,
                    )
                }
            }
            if (visible.isEmpty()) {
                item {
                    Text("当前筛选下没有收藏题目。", style = ArtType.Footnote, color = colors.labelSecondary, modifier = Modifier.padding(vertical = 12.dp))
                }
            }
            items(visible.size, key = { visible[it].uid }) { index ->
                val q = visible[index]
                val progress = data.progress[q.uid]
                QuestionListCard(
                    question = q,
                    data = data,
                    accentColor = colors.orange,
                    metaText = when {
                        progress == null || progress.attempts == 0 -> "尚未作答 · 收藏于 ${formatRelativeTime(data.favoriteTimes[q.uid] ?: 0L)}"
                        progress.lastCorrect == true -> "最近答对 · 已收藏"
                        else -> "最近答错 · 已收入错题本"
                    },
                    onClick = { onOpenDetail(q.uid) },
                )
            }
        }
    }
}

@Composable
private fun QuestionListCard(
    question: Question,
    data: BankData,
    accentColor: Color,
    metaText: String,
    onClick: () -> Unit,
) {
    val colors = ArtTheme.colors
    val book = data.bookById(question.bookId)
    val unit = data.unitById(question.bookId, question.unitId)
    GlassCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = ArtShapes.card,
        elevation = 8.dp,
        padding = PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PillTag(text = question.type.label, color = Color(questionTypeColor(question.type)))
            PillTag(text = difficultyLabel(question.difficulty), color = colors.labelSecondary)
            if (question.image != null) PillTag(text = "配图", color = colors.teal)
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
            text = listOfNotNull(book?.title?.let { "《$it》" }, unit?.let { shortUnitTitle(it.title) }).joinToString(" · "),
            style = ArtType.Caption1,
            color = colors.labelSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(7.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = metaText,
                style = ArtType.Caption1Medium,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text("查看解析", style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold), color = colors.accent)
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
        }
    }
}

private fun formatRelativeTime(timestamp: Long): String {
    if (timestamp <= 0L) return "未知时间"
    val now = System.currentTimeMillis()
    val diff = (now - timestamp).coerceAtLeast(0L)
    return when {
        diff < 60_000L -> "刚刚"
        diff < 3_600_000L -> "${diff / 60_000L} 分钟前"
        diff < 86_400_000L -> "${diff / 3_600_000L} 小时前"
        else -> {
            val date = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
            val today = LocalDate.now()
            when (date) {
                today -> "今天"
                today.minusDays(1) -> "昨天"
                else -> "${date.monthValue}月${date.dayOfMonth}日"
            }
        }
    }
}

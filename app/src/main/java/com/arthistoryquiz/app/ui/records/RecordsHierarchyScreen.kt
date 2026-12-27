package com.arthistoryquiz.app.ui.records

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.Book
import com.arthistoryquiz.app.data.model.BookUnit
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.bankLabel
import com.arthistoryquiz.app.data.model.displayTitle
import com.arthistoryquiz.app.domain.QuestionIndexScorer
import com.arthistoryquiz.app.ui.components.ArtButton
import com.arthistoryquiz.app.ui.components.ArtButtonStyle
import com.arthistoryquiz.app.ui.components.ArtIconButton
import com.arthistoryquiz.app.ui.components.BookCoverArt
import com.arthistoryquiz.app.ui.components.EmptyState
import com.arthistoryquiz.app.ui.components.GlassCard
import com.arthistoryquiz.app.ui.components.IconTile
import com.arthistoryquiz.app.ui.components.LinearProgressBar
import com.arthistoryquiz.app.ui.components.QuestionDetailSheet
import com.arthistoryquiz.app.ui.components.SystemBackground
import com.arthistoryquiz.app.ui.components.categoryTone
import com.arthistoryquiz.app.ui.components.navigationBarBottomPadding
import com.arthistoryquiz.app.ui.components.shortUnitTitle
import com.arthistoryquiz.app.ui.components.statusBarTopPadding
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import com.arthistoryquiz.app.ui.theme.ButtonSize
import java.util.Locale
import kotlin.math.roundToInt

enum class RecordsHierarchyKind {
    MASTERY,
    INDEX,
    WRONG,
    FAVORITES,
}

private data class MasteryUnitRow(
    val unit: BookUnit,
    val total: Int,
    val answered: Int,
    val attempts: Int,
    val correct: Int,
) {
    val accuracy: Int? get() = if (attempts == 0) null else (correct * 100f / attempts).roundToInt()
}

@Composable
fun RecordsHierarchyScreen(
    data: BankData,
    bookId: String,
    kind: RecordsHierarchyKind,
    onBack: () -> Unit,
    onToggleFavorite: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    val colors = ArtTheme.colors
    val book = data.bookById(bookId)
    var detailUid by remember { mutableStateOf<String?>(null) }
    var expandedChapters by remember(bookId, kind) { mutableStateOf(emptySet<String>()) }
    val title = when (kind) {
        RecordsHierarchyKind.MASTERY -> "章节掌握"
        RecordsHierarchyKind.INDEX -> "题目指数榜"
        RecordsHierarchyKind.WRONG -> "错题本"
        RecordsHierarchyKind.FAVORITES -> "收藏"
    }
    val bookQuestions = remember(data.questions, bookId, kind) {
        when (kind) {
            RecordsHierarchyKind.MASTERY -> data.questionsOfBook(bookId)
            RecordsHierarchyKind.WRONG -> data.questionsOfBook(bookId).filter { data.progress[it.uid]?.isWrong == true }
            RecordsHierarchyKind.FAVORITES -> data.questionsOfBook(bookId).filter { it.uid in data.favorites }
            RecordsHierarchyKind.INDEX -> data.questionsOfBook(bookId).filter { it.type.isObjective }
        }
    }
    val masteryRows = remember(data.questions, data.progress, bookId) {
        data.unitsOfBook(bookId).mapNotNull { unit ->
            val questions = data.questionsOfUnit(bookId, unit.id)
            if (questions.isEmpty()) return@mapNotNull null
            MasteryUnitRow(
                unit = unit,
                total = questions.size,
                answered = questions.count { data.progress[it.uid]?.attempts ?: 0 > 0 },
                attempts = questions.sumOf { data.progress[it.uid]?.attempts ?: 0 },
                correct = questions.sumOf { data.progress[it.uid]?.correctCount ?: 0 },
            )
        }
    }
    val indexItems = remember(bookQuestions, data.progress) {
        bookQuestions.map { question ->
            val progress = data.progress[question.uid]
            val weight = QuestionIndexScorer.combinedWeight(progress, true, true)
            RankedQuestion(
                question = question,
                weight = weight,
                appearanceIndex = (progress?.appearanceIndex ?: 100).coerceIn(50, 100),
                mistakeIndex = (progress?.mistakeIndex ?: 0).coerceAtLeast(0),
                attempts = progress?.attempts ?: 0,
            )
        }.sortedWith(
            compareByDescending<RankedQuestion> { it.weight }
                .thenByDescending { it.mistakeIndex }
                .thenByDescending { it.attempts }
                .thenBy { it.question.uid },
        ).take(50)
    }

    if (book == null) {
        SystemBackground {
            EmptyState(
                icon = Icons.Rounded.Layers,
                title = "书目不存在",
                message = "该书目可能已被删除。",
                actionText = "返回",
                onAction = onBack,
            )
        }
        return
    }

    SystemBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = statusBarTopPadding() + 82.dp,
                    bottom = navigationBarBottomPadding() + 28.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                item {
                    HierarchyBookSummary(
                        book = book,
                        kind = kind,
                        questionCount = bookQuestions.size,
                        indexCount = indexItems.size,
                    )
                }
                when (kind) {
                    RecordsHierarchyKind.MASTERY -> {
                        masteryRows.groupBy { it.unit.part.ifBlank { "未分编" } }.forEach { (part, rows) ->
                            item(key = "mastery-part-$part") {
                                HierarchyPartHeader(part = part, childCount = rows.size, unitLabel = "个章节")
                            }
                            items(rows, key = { "mastery-${it.unit.id}" }) { row ->
                                MasteryChapterCard(book = book, row = row)
                            }
                        }
                    }
                    RecordsHierarchyKind.INDEX -> {
                        if (indexItems.isEmpty()) {
                            item {
                                EmptyState(
                                    icon = Icons.Rounded.Layers,
                                    title = "暂无客观题",
                                    message = "该题库包暂时没有可计算指数的客观题。",
                                )
                            }
                        } else {
                            items(indexItems.size, key = { "rank-${indexItems[it].question.uid}" }) { index ->
                                IndexRankCard(rank = index + 1, item = indexItems[index], onClick = {
                                    detailUid = indexItems[index].question.uid
                                })
                            }
                        }
                    }
                    RecordsHierarchyKind.WRONG,
                    RecordsHierarchyKind.FAVORITES,
                    -> {
                        val groups = groupedQuestionsByBook(bookQuestions, data)
                        val units = groups.firstOrNull()?.second.orEmpty()
                        if (units.isEmpty()) {
                            item {
                                EmptyState(
                                    icon = Icons.Rounded.Layers,
                                    title = if (kind == RecordsHierarchyKind.WRONG) "错题本是空的" else "还没有收藏题目",
                                    message = "返回后可在题目详情中继续整理。",
                                    actionText = "返回",
                                    onAction = onBack,
                                )
                            }
                        } else {
                            val chapterKeys = units.map { it.first?.id ?: "none" }.toSet()
                            item(key = "${kind.name}-chapter-actions") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "章节目录",
                                        style = ArtType.Caption1Medium,
                                        color = colors.labelSecondary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    ArtButton(
                                        text = if (chapterKeys.isNotEmpty() && chapterKeys.all { it in expandedChapters }) "全部收起" else "全部展开",
                                        onClick = {
                                            expandedChapters = if (chapterKeys.all { it in expandedChapters }) {
                                                emptySet()
                                            } else {
                                                chapterKeys
                                            }
                                        },
                                        style = ArtButtonStyle.GLASS,
                                        size = ButtonSize.SMALL,
                                    )
                                }
                            }
                            units.groupBy { it.first?.part?.ifBlank { "未分编" } ?: "未分编" }.forEach { (part, partUnits) ->
                                item(key = "${kind.name}-part-$part") {
                                    HierarchyPartHeader(
                                        part = part,
                                        childCount = partUnits.size,
                                        unitLabel = "个章节",
                                    )
                                }
                                partUnits.forEach { (unit, unitQuestions) ->
                                    val chapterKey = unit?.id ?: "none"
                                    val expanded = chapterKey in expandedChapters
                                    item(key = "${kind.name}-unit-${unit?.id ?: "none"}") {
                                        RecordUnitGroupHeader(
                                            unit = unit,
                                            questionCount = unitQuestions.size,
                                            modifier = Modifier.padding(start = 18.dp),
                                            expanded = expanded,
                                            onClick = {
                                                expandedChapters = if (expanded) {
                                                    expandedChapters - chapterKey
                                                } else {
                                                    expandedChapters + chapterKey
                                                }
                                            },
                                        )
                                    }
                                    if (expanded) {
                                        items(unitQuestions, key = { "${kind.name}-${it.uid}" }) { question ->
                                            val progress = data.progress[question.uid]
                                            Box(modifier = Modifier.padding(start = 34.dp)) {
                                                QuestionListCard(
                                                    question = question,
                                                    data = data,
                                                    accentColor = if (kind == RecordsHierarchyKind.WRONG) colors.red else colors.orange,
                                                    metaText = when (kind) {
                                                        RecordsHierarchyKind.WRONG ->
                                                            "最近答错 · 累计作答 ${progress?.attempts ?: 0} 次，答对 ${progress?.correctCount ?: 0} 次"
                                                        else -> when {
                                                            progress == null || progress.attempts == 0 -> "尚未作答 · 已收藏"
                                                            progress.lastCorrect == true -> "最近答对 · 已收藏"
                                                            else -> "最近答错 · 已收入错题本"
                                                        }
                                                    },
                                                    showLocation = false,
                                                    onClick = { detailUid = question.uid },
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.background)
                    .statusBarsPadding()
                    .padding(start = 14.dp, end = 18.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArtIconButton(
                    icon = Icons.Rounded.ArrowBack,
                    contentDescription = "返回",
                    onClick = onBack,
                    style = ArtButtonStyle.GLASS,
                    size = 40.dp,
                    iconSize = 18.dp,
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = ArtType.Title2, color = colors.labelPrimary)
                    Text(
                        text = listOfNotNull(book.displayTitle, book.bankLabel.takeIf { it.isNotBlank() }).joinToString(" · "),
                        style = ArtType.Caption1,
                        color = colors.labelSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    detailUid?.let { uid ->
        data.questionByUid(uid)?.let { question ->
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

private data class RankedQuestion(
    val question: Question,
    val weight: Double,
    val appearanceIndex: Int,
    val mistakeIndex: Int,
    val attempts: Int,
)

@Composable
private fun HierarchyBookSummary(
    book: Book,
    kind: RecordsHierarchyKind,
    questionCount: Int,
    indexCount: Int,
) {
    val colors = ArtTheme.colors
    GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 12.dp, padding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BookCoverArt(
                book = book,
                modifier = Modifier.width(54.dp).height(74.dp),
                cornerRadius = 12.dp,
                compact = true,
            )
            Spacer(Modifier.width(13.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(book.displayTitle, style = ArtType.Title3, color = colors.labelPrimary)
                Spacer(Modifier.height(3.dp))
                Text(
                    listOfNotNull(book.bankLabel.takeIf { it.isNotBlank() }, book.authorsText.takeIf { it.isNotBlank() }).joinToString(" · "),
                    style = ArtType.Caption1,
                    color = colors.labelSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    when (kind) {
                        RecordsHierarchyKind.MASTERY -> "$questionCount 道题 · 按编、章、节统计"
                        RecordsHierarchyKind.INDEX -> "综合权重前 $indexCount 题 · 错题与反复错误权重更高"
                        RecordsHierarchyKind.WRONG -> "$questionCount 道错题 · 按编、章、节归类"
                        RecordsHierarchyKind.FAVORITES -> "$questionCount 道收藏 · 按编、章、节归类"
                    },
                    style = ArtType.Caption1Medium,
                    color = colors.accent,
                )
            }
        }
    }
}

@Composable
private fun HierarchyPartHeader(
    part: String,
    childCount: Int,
    unitLabel: String,
) {
    val colors = ArtTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(26.dp)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(2.dp))
                .background(colors.accent),
        )
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(part, style = ArtType.Headline, color = colors.labelPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("$childCount $unitLabel", style = ArtType.Caption1, color = colors.labelTertiary)
        }
    }
}

@Composable
private fun MasteryChapterCard(
    book: Book,
    row: MasteryUnitRow,
) {
    val colors = ArtTheme.colors
    val tone = categoryTone(row.unit.id + book.id)
    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(start = 18.dp),
        elevation = 8.dp,
        padding = PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            IconTile(color = tone.main, size = 34.dp, shape = androidx.compose.foundation.shape.RoundedCornerShape(11.dp)) {
                Icon(Icons.Rounded.Layers, contentDescription = null, tint = tone.main, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = shortUnitTitle(row.unit.title),
                    style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.labelPrimary,
                )
                if (row.unit.sections.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    row.unit.sections.forEach { section ->
                        Text(
                            text = "• $section",
                            style = ArtType.Caption1,
                            color = colors.labelSecondary,
                            modifier = Modifier.padding(start = 14.dp, bottom = 2.dp),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressBar(
                    progress = row.answered.toFloat() / row.total.coerceAtLeast(1),
                    height = 4.dp,
                    color = tone.main,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = if (row.accuracy == null) {
                        "尚未作答 · 共 ${row.total} 题"
                    } else {
                        "已答 ${row.answered}/${row.total} · 正确率 ${row.accuracy}%"
                    },
                    style = ArtType.Caption1,
                    color = colors.labelSecondary,
                )
            }
        }
    }
}

@Composable
private fun IndexRankCard(
    rank: Int,
    item: RankedQuestion,
    onClick: () -> Unit,
) {
    val colors = ArtTheme.colors
    GlassCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        elevation = 8.dp,
        padding = PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(11.dp))
                    .background(colors.accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Text("#$rank", style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.Bold), color = colors.accent)
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.question.stem,
                    style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.Medium),
                    color = colors.labelPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "做次 ${item.appearanceIndex} · 对错 ${item.mistakeIndex} · 作答 ${item.attempts} 次",
                    style = ArtType.Caption1,
                    color = colors.labelSecondary,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = String.format(Locale.ROOT, "%.2fx", item.weight),
                    style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.accent,
                )
                Spacer(Modifier.height(4.dp))
                Icon(Icons.Rounded.ChevronRight, contentDescription = "查看题目", tint = colors.labelTertiary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

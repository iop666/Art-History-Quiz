package com.arthistoryquiz.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.Citation
import com.arthistoryquiz.app.data.model.KnowledgePoint
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionImage
import com.arthistoryquiz.app.data.model.QuestionProgress
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.data.model.cleanBookTitle
import com.arthistoryquiz.app.data.model.displayTitle
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import com.arthistoryquiz.app.domain.StatsCalculator
import com.arthistoryquiz.app.domain.QuestionIndexScorer
import com.arthistoryquiz.app.domain.SubjectiveExplanationPlanner
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween

data class CitationDisplay(val bookTitle: String, val detail: String)

fun resolveCitation(citation: Citation, data: BankData): CitationDisplay {
    val rawBookTitle = data.bookById(citation.bookId)?.displayTitle
        ?: citation.bookTitle.takeIf { it.isNotBlank() && it != citation.bookId }
        ?: citation.bookId
    val bookTitle = cleanBookTitle(rawBookTitle)
    val rawLocator = citation.locator.ifBlank { citation.note }
    val quotedPrefix = "《$bookTitle》"
    val detail = when {
        rawLocator.startsWith(quotedPrefix) ->
            rawLocator.removePrefix(quotedPrefix).trimStart(' ', '·', ':', '：', '-', '—')
        rawLocator.startsWith("$bookTitle · ") -> rawLocator.removePrefix("$bookTitle · ")
        rawLocator.startsWith("$bookTitle·") -> rawLocator.removePrefix("$bookTitle·").trimStart()
        else -> rawLocator
    }
    return CitationDisplay(bookTitle, detail.ifBlank { "见该书相关章节" })
}

fun difficultyLabel(difficulty: Int): String = when (difficulty) {
    1 -> "基础"
    2 -> "进阶"
    else -> "挑战"
}

fun questionTypeColor(type: QuestionType): Long = when (type) {
    QuestionType.SINGLE -> 0xFF0088FF
    QuestionType.MULTIPLE -> 0xFFCB30E0
    QuestionType.TRUE_FALSE -> 0xFFFF8D28
    QuestionType.FILL_BLANK -> 0xFF00B8AA
    QuestionType.TERM_DEFINITION -> 0xFF6161F5
    QuestionType.SHORT_ANSWER -> 0xFF1FAE5A
    QuestionType.ESSAY -> 0xFFFF2D55
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuestionMetaTags(
    question: Question,
    data: BankData,
    modifier: Modifier = Modifier,
    showUnit: Boolean = true,
) {
    val colors = ArtTheme.colors
    val book = data.bookById(question.bookId)
    val unit = data.unitById(question.bookId, question.unitId)
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PillTag(text = question.type.label, color = Color(questionTypeColor(question.type)))
        PillTag(
            text = difficultyLabel(question.difficulty),
            color = when (question.difficulty) {
                1 -> colors.green
                2 -> colors.orange
                else -> colors.red
            },
        )
        val variantLabel = when (question.variant) {
            "advanced" -> "进阶问法"
            "hard" -> "难问法"
            "trap" -> "挖坑辨析"
            else -> ""
        }
        if (variantLabel.isNotBlank()) {
            PillTag(text = variantLabel, color = if (question.variant == "trap") colors.red else colors.indigo)
        }
        if (showUnit && unit != null) {
            PillTag(text = shortUnitTitle(unit.title), color = colors.labelSecondary)
        }
        question.examTypes.take(2).forEach { exam ->
            PillTag(text = exam.shortLabel, color = colors.labelSecondary)
        }
        if (book != null && !showUnit) {
            PillTag(text = book.displayTitle, color = colors.accent)
        }
    }
}

fun shortUnitTitle(title: String): String {
    // "第四编 五代宋元美术" -> "五代宋元美术"; "第三章 欧洲文艺复兴时期美术" -> ...
    val idx = title.indexOf(' ')
    return if (idx > 0 && idx < title.length - 1 && (title.startsWith("第"))) title.substring(idx + 1) else title
}

@Composable
fun CitationPill(
    citation: Citation,
    data: BankData,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val colors = ArtTheme.colors
    val display = resolveCitation(citation, data)
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.accent.copy(alpha = if (colors.dark) 0.13f else 0.08f))
            .border(1.dp, colors.accent.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else Modifier,
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = Icons.Rounded.Book,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.padding(top = 1.dp).size(13.dp),
        )
        Spacer(Modifier.width(6.dp))
        Column {
            Text(
                text = "《${display.bookTitle}》",
                style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.labelPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = display.detail,
                style = ArtType.Caption2,
                color = colors.labelSecondary,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExplanationSection(
    question: Question,
    data: BankData,
    modifier: Modifier = Modifier,
    onCitationClick: ((Citation) -> Unit)? = null,
    onKnowledgePointClick: ((KnowledgePoint) -> Unit)? = null,
    textScale: Float = 1f,
) {
    val colors = ArtTheme.colors
    val isSubjective = !question.type.isObjective
    val subjectiveLines = if (isSubjective) SubjectiveExplanationPlanner.build(question, data) else emptyList()
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(colors.green.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = colors.green,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Text("答案与解析", style = ArtType.Headline, color = colors.labelPrimary)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (isSubjective) "正确答案：暂无参考答案" else "正确答案：${question.correctAnswerText()}",
            style = ArtType.SubheadlineMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = (15f * textScale).coerceIn(13f, 21f).sp,
                lineHeight = (21f * textScale).coerceIn(18f, 29f).sp,
            ),
            color = colors.green,
        )
        Spacer(Modifier.height(12.dp))
        if (isSubjective) {
            subjectiveLines.forEach { line ->
                Text(
                    text = line.text,
                    style = ArtType.Subheadline.copy(
                        fontSize = (15f * textScale).coerceIn(13f, 21f).sp,
                        lineHeight = (22f * textScale).coerceIn(19f, 31f).sp,
                    ),
                    color = colors.labelPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = (line.indent * 14).dp, bottom = 8.dp),
                )
            }
            val primaryKnowledgePointId = question.knowledgePoints.firstOrNull()
            val primaryCitations = question.explanation
                .flatMap { it.citations }
                .filter { it.knowledgePointId == primaryKnowledgePointId }
                .distinctBy { listOf(it.bookId, it.unitId, it.locator, it.knowledgePointId) }
            if (primaryCitations.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 10.dp),
                ) {
                    primaryCitations.forEach { citation ->
                        CitationPill(
                            citation = citation,
                            data = data,
                            onClick = onCitationClick?.let { { it(citation) } },
                        )
                    }
                }
            }
        } else {
            question.explanation.forEachIndexed { index, point ->
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(colors.fillPrimary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = (index + 1).toString(),
                        style = ArtType.Caption2.copy(fontWeight = FontWeight.Bold),
                        color = colors.labelSecondary,
                    )
                }
                Spacer(Modifier.width(9.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = point.text,
                        style = ArtType.Subheadline.copy(
                            fontSize = (15f * textScale).coerceIn(13f, 21f).sp,
                            lineHeight = (22f * textScale).coerceIn(19f, 31f).sp,
                        ),
                        color = colors.labelPrimary,
                    )
                    if (point.citations.isNotEmpty()) {
                        Spacer(Modifier.height(7.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            point.citations.forEach { citation ->
                                CitationPill(
                                    citation = citation,
                                    data = data,
                                    onClick = onCitationClick?.let { { it(citation) } },
                                )
                            }
                        }
                    }
                }
            }
            }
            }
            if (question.examSource.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text("真题出处", style = ArtType.Caption1Medium, color = colors.labelSecondary)
            Spacer(Modifier.height(4.dp))
            Text(
                text = question.examSource,
                style = ArtType.Footnote.copy(
                    fontSize = (13f * textScale).coerceIn(12f, 19f).sp,
                    lineHeight = (18f * textScale).coerceIn(17f, 27f).sp,
                ),
                color = colors.labelSecondary,
            )
            Spacer(Modifier.height(10.dp))
            }
            val kpTitles = question.knowledgePoints.mapNotNull { localId ->
                data.knowledgePointByLocalId(question.bookId, localId)
            }
            if (kpTitles.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text("关联知识点", style = ArtType.Caption1Medium, color = colors.labelSecondary)
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                kpTitles.forEach { kp ->
                    PillTag(
                        text = kp.title,
                        color = colors.indigo,
                        modifier = if (onKnowledgePointClick != null) {
                            Modifier.clip(ArtShapes.pill).clickable(role = Role.Button) { onKnowledgePointClick(kp) }
                        } else Modifier,
                    )
                }
            }
            }
            if (!question.tip.isNullOrBlank()) {
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.yellow.copy(alpha = if (colors.dark) 0.14f else 0.14f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    Icons.Rounded.Lightbulb,
                    contentDescription = null,
                    tint = if (colors.dark) colors.yellow else Color(0xFFB88600),
                    modifier = Modifier.padding(top = 1.dp).size(16.dp),
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        "记忆提示",
                        style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (colors.dark) colors.yellow else Color(0xFF8A6500),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(question.tip!!, style = ArtType.Footnote, color = colors.labelPrimary)
                }
            }
        }
    }
}

@Composable
fun ArtworkWithCaption(
    bookId: String,
    image: QuestionImage,
    modifier: Modifier = Modifier,
    aspectRatio: Float = 1.45f,
    onOpen: () -> Unit,
) {
    val colors = ArtTheme.colors
    var measuredRatio by remember(image.src) { mutableFloatStateOf(aspectRatio) }
    val ratio by animateFloatAsState(
        targetValue = measuredRatio.coerceIn(0.55f, 2.6f),
        animationSpec = tween(220),
        label = "artworkCaptionRatio",
    )
    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val minHeight = 120.dp.coerceAtMost(maxWidth / 2.6f)
            val targetHeight = (maxWidth / ratio).coerceIn(minHeight, 380.dp)
            val targetWidth = (targetHeight * ratio).coerceAtMost(maxWidth)
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                ArtworkImage(
                    bookId = bookId,
                    image = image,
                    modifier = Modifier.width(targetWidth).height(targetWidth / ratio),
                    onClick = onOpen,
                    onAspectRatio = { if (it.isFinite() && it > 0f) measuredRatio = it },
                )
            }
        }
        if (image.caption.isNotBlank()) {
            Spacer(Modifier.height(7.dp))
            Text(image.caption, style = ArtType.Caption1, color = colors.labelSecondary)
            if (image.credit.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(image.credit, style = ArtType.Caption2, color = colors.labelTertiary)
            }
        }
    }
}

@Composable
fun CitationDetailSheet(
    citation: Citation,
    data: BankData,
    onDismiss: () -> Unit,
) {
    val colors = ArtTheme.colors
    val display = resolveCitation(citation, data)
    val book = data.bookById(citation.bookId)
    val knowledgePoint = citation.knowledgePointId?.let { data.knowledgePointByLocalId(citation.bookId, it) }
    ArtBottomSheet(onDismissRequest = onDismiss) {
        SheetHeader(
            title = "解析依据",
            subtitle = "每条关键解析均标注书目出处",
            trailing = {
                ArtIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "关闭解析依据",
                    onClick = onDismiss,
                    style = ArtButtonStyle.GLASS,
                    size = 38.dp,
                    iconSize = 17.dp,
                )
            },
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 590.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ArtShapes.card)
                    .background(colors.accent.copy(alpha = 0.08f))
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Book, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("《${display.bookTitle}》", style = ArtType.Title3, color = colors.labelPrimary)
                        if (book != null) {
                            val meta = listOf(book.authorsText, book.editionLine).filter { it.isNotBlank() }.joinToString(" · ")
                            if (meta.isNotBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(meta, style = ArtType.Footnote, color = colors.labelSecondary)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("出处位置", style = ArtType.Caption1Medium, color = colors.labelSecondary)
                Spacer(Modifier.height(4.dp))
                Text(display.detail, style = ArtType.Body, color = colors.labelPrimary)
                if (citation.note.isNotBlank() && citation.note != display.detail) {
                    Spacer(Modifier.height(10.dp))
                    Text("补充说明", style = ArtType.Caption1Medium, color = colors.labelSecondary)
                    Spacer(Modifier.height(4.dp))
                    Text(citation.note, style = ArtType.Subheadline, color = colors.labelPrimary)
                }
            }
            if (knowledgePoint != null) {
                Spacer(Modifier.height(16.dp))
                KnowledgePointDetailBody(knowledgePoint = knowledgePoint, data = data)
            }
            if (knowledgePoint == null) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "该出处尚未关联到具体知识点，可在书目详情中查看对应章节的知识点、要点与教材原文。",
                    style = ArtType.Footnote,
                    color = colors.labelSecondary,
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        ArtButton(
            text = "知道了",
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
            size = com.arthistoryquiz.app.ui.theme.ButtonSize.MEDIUM,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KnowledgePointDetailBody(
    knowledgePoint: KnowledgePoint,
    data: BankData,
    modifier: Modifier = Modifier,
    includeSummary: Boolean = true,
    showMeta: Boolean = true,
) {
    val colors = ArtTheme.colors
    val related = knowledgePoint.relatedKnowledgePoints.mapNotNull { id ->
        data.knowledgePointByLocalId(knowledgePoint.bookId, id)
    }
    Column(modifier = modifier.fillMaxWidth()) {
        if (showMeta) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PillTag(text = knowledgePoint.importance, color = if (knowledgePoint.priority >= 3) colors.red else if (knowledgePoint.priority == 2) colors.orange else colors.green)
                PillTag(text = "难度 ${knowledgePoint.effectiveDifficulty}", color = colors.accent)
                knowledgePoint.path.takeLast(2).forEach { PillTag(text = it, color = colors.labelSecondary) }
            }
        }
        if (knowledgePoint.keywords.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("关键词标注", style = ArtType.Caption1Medium, color = colors.labelSecondary)
            Spacer(Modifier.height(5.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                knowledgePoint.keywords.forEach { keyword -> PillTag(text = "#$keyword", color = colors.labelSecondary) }
            }
        }
        if (includeSummary && knowledgePoint.summary.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text("知识点总结", style = ArtType.Caption1Medium, color = colors.labelSecondary)
            Spacer(Modifier.height(4.dp))
            Text(knowledgePoint.summary, style = ArtType.Subheadline, color = colors.labelPrimary)
        }
        if (knowledgePoint.keyPoints.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("重点要点", style = ArtType.Caption1Medium, color = colors.labelSecondary)
            Spacer(Modifier.height(5.dp))
            knowledgePoint.keyPoints.forEachIndexed { index, point ->
                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.Top) {
                    Text("${index + 1}.", style = ArtType.Footnote, color = colors.accent, modifier = Modifier.width(22.dp))
                    Text(point, style = ArtType.Footnote, color = colors.labelPrimary, modifier = Modifier.weight(1f))
                }
            }
        }
        if (knowledgePoint.sourceExcerpt.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text("相关原文", style = ArtType.Caption1Medium, color = colors.labelSecondary)
            Spacer(Modifier.height(5.dp))
            Text(
                text = knowledgePoint.sourceExcerpt,
                style = ArtType.Footnote,
                color = colors.labelPrimary,
                modifier = Modifier.fillMaxWidth().clip(ArtShapes.cardSmall).background(colors.fillQuaternary).padding(12.dp),
            )
        }
        if (related.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("可能关联的知识点", style = ArtType.Caption1Medium, color = colors.labelSecondary)
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                related.forEach { item -> PillTag(text = item.title, color = colors.indigo) }
            }
        }
    }
}

@Composable
fun KnowledgePointDetailSheet(
    knowledgePoint: KnowledgePoint,
    data: BankData,
    onDismiss: () -> Unit,
) {
    val book = data.bookById(knowledgePoint.bookId)
    ArtBottomSheet(onDismissRequest = onDismiss) {
        SheetHeader(
            title = knowledgePoint.title,
            subtitle = listOfNotNull(book?.displayTitle, knowledgePoint.path.dropLast(1).lastOrNull()).joinToString(" · "),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 610.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            KnowledgePointDetailBody(knowledgePoint, data)
        }
        Spacer(Modifier.height(18.dp))
        ArtButton(
            text = "知道了",
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
            size = com.arthistoryquiz.app.ui.theme.ButtonSize.MEDIUM,
        )
    }
}

@Composable
fun QuestionDetailSheet(
    question: Question,
    data: BankData,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ArtTheme.colors
    var lightboxImage by remember { mutableStateOf<QuestionImage?>(null) }
    var citation by remember { mutableStateOf<Citation?>(null) }
    var knowledgePoint by remember { mutableStateOf<KnowledgePoint?>(null) }
    val book = data.bookById(question.bookId)
    val unit = data.unitById(question.bookId, question.unitId)
    ArtBottomSheet(onDismissRequest = onDismiss) {
        SheetHeader(
            title = "题目详情",
            subtitle = listOfNotNull(book?.displayTitle?.let { "《$it》" }, unit?.let { shortUnitTitle(it.title) }).joinToString(" · "),
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ArtIconButton(
                        icon = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = if (isFavorite) "取消收藏" else "收藏本题",
                        onClick = onToggleFavorite,
                        style = ArtButtonStyle.TINTED,
                        size = 40.dp,
                        tint = if (isFavorite) colors.orange else colors.labelSecondary,
                    )
                    ArtIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "关闭题目详情",
                        onClick = onDismiss,
                        style = ArtButtonStyle.GLASS,
                        size = 40.dp,
                    )
                }
            },
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            QuestionMetaTags(question = question, data = data, showUnit = false)
            Spacer(Modifier.height(12.dp))
            data.progress[question.uid]?.let { progress ->
                val wrong = (progress.attempts - progress.correctCount).coerceAtLeast(0)
                val average = if (progress.attempts == 0) 0L else progress.totalTimeMs / progress.attempts
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    MetricBlock("作答", "${progress.attempts}", Modifier.weight(1f))
                    MetricBlock("答对", "${progress.correctCount}", Modifier.weight(1f), valueColor = colors.green)
                    MetricBlock("答错", "$wrong", Modifier.weight(1f), valueColor = if (wrong > 0) colors.red else colors.labelSecondary)
                    MetricBlock("均时", StatsCalculator.formatCompactDuration(average), Modifier.weight(1f))
                }
                Spacer(Modifier.height(14.dp))
            }
            if (question.type.isObjective) {
                val progress = data.progress[question.uid] ?: QuestionProgress(question.uid)
                val weight = QuestionIndexScorer.combinedWeight(
                    progress = progress,
                    prioritizeUnseen = true,
                    boostWrongQuestions = true,
                )
                Text("题目出现指数", style = ArtType.Caption1Medium, color = colors.labelSecondary)
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    MetricBlock("做过次数", "${progress.appearanceIndex}", Modifier.weight(1f), valueColor = colors.accent)
                    MetricBlock("对错表现", "${progress.mistakeIndex}", Modifier.weight(1f), valueColor = if (progress.mistakeIndex > 0) colors.orange else colors.labelSecondary)
                    MetricBlock("本轮错误", "${progress.unresolvedWrongCount}", Modifier.weight(1f), valueColor = if (progress.unresolvedWrongCount > 0) colors.red else colors.labelSecondary)
                    MetricBlock("综合权重", String.format(java.util.Locale.ROOT, "%.2fx", weight), Modifier.weight(1f))
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    "两个指数默认同时参与同题型随机抽题；关闭对应开关只停止其抽题影响，不会清除记录。",
                    style = ArtType.Caption1,
                    color = colors.labelTertiary,
                )
                Spacer(Modifier.height(14.dp))
            }
            Text(question.stem, style = ArtType.Title3, color = colors.labelPrimary)
            val allImages = question.allImages
            allImages.forEachIndexed { index, image ->
                Spacer(Modifier.height(14.dp))
                if (allImages.size > 1) {
                    Text(
                        text = listOf("图一", "图二", "图三", "图四", "图五", "图六").getOrElse(index) { "图${index + 1}" },
                        style = ArtType.Caption1Medium,
                        color = colors.labelSecondary,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
                ArtworkWithCaption(question.bookId, image, onOpen = { lightboxImage = image })
            }
            Spacer(Modifier.height(16.dp))
            if (question.type == QuestionType.FILL_BLANK) {
                ArtTextField(
                    value = question.referenceAnswer,
                    onValueChange = {},
                    enabled = false,
                    placeholder = "参考答案",
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    question.options.forEachIndexed { index, option ->
                        val isCorrect = option.id in question.answer
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (isCorrect) colors.green.copy(alpha = if (colors.dark) 0.16f else 0.11f) else colors.fillQuaternary)
                                .border(1.dp, if (isCorrect) colors.green.copy(alpha = 0.5f) else colors.separator, RoundedCornerShape(18.dp))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(if (isCorrect) colors.green else colors.fillSecondary),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isCorrect) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                } else {
                                    Text(('A' + index).toString(), style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.Bold), color = colors.labelSecondary)
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(option.text, style = ArtType.Subheadline, color = colors.labelPrimary, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            ExplanationSection(
                question = question,
                data = data,
                onCitationClick = { citation = it },
                onKnowledgePointClick = { knowledgePoint = it },
            )
            Spacer(Modifier.height(10.dp))
        }
    }
    lightboxImage?.let { image -> ArtworkLightbox(question.bookId, image, onDismiss = { lightboxImage = null }) }
    citation?.let { item -> CitationDetailSheet(item, data, onDismiss = { citation = null }) }
    knowledgePoint?.let { item -> KnowledgePointDetailSheet(item, data, onDismiss = { knowledgePoint = null }) }
}

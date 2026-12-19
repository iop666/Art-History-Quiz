package com.arthistoryquiz.app.ui.practice

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.PracticeSession
import com.arthistoryquiz.app.domain.StatsCalculator
import com.arthistoryquiz.app.ui.components.ArtButton
import com.arthistoryquiz.app.ui.components.ArtButtonStyle
import com.arthistoryquiz.app.ui.components.ArtIconButton
import com.arthistoryquiz.app.ui.components.SystemBackground
import com.arthistoryquiz.app.ui.components.ConfettiBurst
import com.arthistoryquiz.app.ui.components.EmptyState
import com.arthistoryquiz.app.ui.components.GlassCard
import com.arthistoryquiz.app.ui.components.IconTile
import com.arthistoryquiz.app.ui.components.MasteryRing
import com.arthistoryquiz.app.ui.components.MetricBlock
import com.arthistoryquiz.app.ui.components.PillTag
import com.arthistoryquiz.app.ui.components.QuestionDetailSheet
import com.arthistoryquiz.app.ui.components.SectionHeader
import com.arthistoryquiz.app.ui.components.categoryTone
import com.arthistoryquiz.app.ui.components.navigationBarBottomPadding
import com.arthistoryquiz.app.ui.components.resolveCitation
import com.arthistoryquiz.app.ui.components.shortUnitTitle
import com.arthistoryquiz.app.ui.components.statusBarTopPadding
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import com.arthistoryquiz.app.ui.theme.ButtonSize
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun ResultScreen(
    sessionId: String,
    data: BankData,
    onDone: () -> Unit,
    onRetryWrong: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
) {
    val colors = ArtTheme.colors
    BackHandler(onBack = onDone)
    val session = data.sessions.firstOrNull { it.id == sessionId }
    var detailUid by remember { mutableStateOf<String?>(null) }
    var confettiTriggered by remember { mutableStateOf(false) }
    var reviewScope by remember { mutableStateOf<SessionReviewScope?>(null) }

    if (session == null) {
        SystemBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp)
                    .statusBarsPadding(),
            ) {
                Spacer(Modifier.height(10.dp))
                ArtIconButton(Icons.Rounded.Close, "返回", onDone, style = ArtButtonStyle.GLASS, size = 42.dp)
                Spacer(Modifier.height(48.dp))
                EmptyState(
                    icon = Icons.Rounded.CheckCircle,
                    title = "成绩记录不存在",
                    message = "本次练习记录可能已被清除。",
                    actionText = "返回首页",
                    onAction = onDone,
                )
            }
        }
        return
    }

    reviewScope?.let { scope ->
        SessionReviewScreen(
            session = session,
            data = data,
            scope = scope,
            onBack = { reviewScope = null },
        )
        return
    }

    val attempts = remember(data.attempts, sessionId) { data.attempts.filter { it.sessionId == sessionId } }
    val total = session.total.coerceAtLeast(attempts.size).coerceAtLeast(1)
    val correct = session.correctCount.coerceAtMost(attempts.size).coerceIn(0, total)
    val wrongCount = attempts.count { !it.isCorrect }
    val skippedCount = (total - attempts.size).coerceAtLeast(0)
    val accuracy = correct.toFloat() / total.toFloat()
    val totalTime = if (session.startedAt > 0L) {
        ((session.finishedAt ?: attempts.maxOfOrNull { it.answeredAt } ?: session.startedAt) - session.startedAt).coerceAtLeast(0L)
    } else attempts.sumOf { it.elapsedMs }
    val wrongUids = attempts.filter { !it.isCorrect }.map { it.questionUid }.distinct()
    val wrongIndexed = wrongUids.mapNotNull { uid ->
        val questionIndex = session.questionUids.indexOf(uid)
        data.questions.firstOrNull { it.uid == uid }?.let { questionIndex to it }
    }
    val wrongQuestions = wrongIndexed.map { it.second }
    val title = when {
        accuracy >= 0.9f -> "出神入化"
        accuracy >= 0.75f -> "功底扎实"
        accuracy >= 0.6f -> "稳步向前"
        else -> "继续积累"
    }
    val subtitle = when {
        accuracy >= 0.9f -> "作品、流派与出处掌握得非常扎实"
        accuracy >= 0.75f -> "整体表现优秀，再把错题出处补齐就更稳了"
        accuracy >= 0.6f -> "基础已经建立，重点复盘错题的书目依据"
        else -> "别急，先回到解析逐条对照书目，再重练错题"
    }
    val scoreProgress by animateFloatAsState(
        targetValue = accuracy,
        animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
        label = "resultScore",
    )

    LaunchedEffect(Unit) {
        delay(180)
        if (accuracy >= 0.75f) confettiTriggered = true
    }

    SystemBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = statusBarTopPadding() + 8.dp,
                    bottom = navigationBarBottomPadding() + 34.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ArtIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "完成并返回",
                            onClick = onDone,
                            style = ArtButtonStyle.GLASS,
                            size = 42.dp,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("练习报告", style = ArtType.Eyebrow, color = colors.accent)
                            Text(session.title, style = ArtType.Headline, color = colors.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        PillTag(text = modeLabel(session.mode), color = colors.accent)
                    }
                }

                item { Spacer(Modifier.height(4.dp)) }

                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ArtShapes.cardLarge,
                        elevation = 18.dp,
                        padding = PaddingValues(horizontal = 18.dp, vertical = 24.dp),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            MasteryRing(
                                progress = scoreProgress,
                                size = 168.dp,
                                strokeWidth = 14.dp,
                                color = colors.accent,
                                trackColor = colors.fillTertiary,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "${(scoreProgress * 100).roundToInt()}%",
                                        style = ArtType.Metric.copy(fontSize = 40.sp, lineHeight = 44.sp),
                                        color = colors.labelPrimary,
                                    )
                                    Text("正确率", style = ArtType.Caption1Medium, color = colors.labelSecondary)
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            Text(title, style = ArtType.Title2, color = colors.labelPrimary)
                            Spacer(Modifier.height(6.dp))
                            Text(subtitle, style = ArtType.Subheadline, color = colors.labelSecondary, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(20.dp))
                            Box(modifier = Modifier.fillMaxWidth().height(0.6.dp).background(colors.separator))
                            Spacer(Modifier.height(16.dp))
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                MetricBlock(
                                    label = "答对",
                                    value = "$correct",
                                    valueColor = colors.green,
                                    align = Alignment.CenterHorizontally,
                                    modifier = Modifier.weight(1f),
                                )
                                Box(modifier = Modifier.width(0.6.dp).height(44.dp).background(colors.separator))
                                MetricBlock(
                                    label = "答错",
                                    value = "$wrongCount",
                                    valueColor = if (wrongCount > 0) colors.red else colors.labelSecondary,
                                    align = Alignment.CenterHorizontally,
                                    modifier = Modifier.weight(1f),
                                )
                                if (skippedCount > 0) {
                                    Box(modifier = Modifier.width(0.6.dp).height(44.dp).background(colors.separator))
                                    MetricBlock(
                                        label = "未答 / 跳过",
                                        value = "$skippedCount",
                                        valueColor = colors.orange,
                                        align = Alignment.CenterHorizontally,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Box(modifier = Modifier.width(0.6.dp).height(44.dp).background(colors.separator))
                                MetricBlock(
                                    label = "用时",
                                    value = StatsCalculator.formatCompactDuration(totalTime),
                                    align = Alignment.CenterHorizontally,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                if (wrongQuestions.isNotEmpty()) {
                    item { Spacer(Modifier.height(6.dp)) }
                    item {
                        SectionHeader(
                            title = "错题回顾",
                            subtitle = "共 ${wrongQuestions.size} 题 · 点击查看逐条解析与书目出处",
                        )
                    }
                    items(wrongIndexed.size, key = { wrongIndexed[it].second.uid }) { index ->
                        val (originalIndex, q) = wrongIndexed[index]
                        val book = data.bookById(q.bookId)
                        val unit = data.unitById(q.bookId, q.unitId)
                        val tone = categoryTone(q.bookId + q.unitId)
                        val basisTitles = q.explanation.flatMap { it.citations }.map { resolveCitation(it, data).bookTitle }.distinct().take(2)
                        GlassCard(
                            onClick = { reviewScope = SessionReviewScope.WRONG_ONLY },
                            modifier = Modifier.fillMaxWidth(),
                            shape = ArtShapes.card,
                            elevation = 9.dp,
                            padding = PaddingValues(15.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconTile(color = tone.main, size = 42.dp) {
                                    Text("${originalIndex + 1}", style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.Bold), color = tone.main)
                                }
                                Spacer(Modifier.width(9.dp))
                                PillTag(text = q.type.label, color = tone.main)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "本套卷第 ${originalIndex + 1} 题",
                                    style = ArtType.Caption1,
                                    color = colors.labelSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(q.stem, style = ArtType.Headline, color = colors.labelPrimary, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(9.dp))
                            Text(
                                text = "正确答案：${q.correctAnswerText()}",
                                style = ArtType.FootnoteSemibold,
                                color = colors.green,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (basisTitles.isEmpty()) "查看解析" else "依据：${basisTitles.joinToString("、") { "《$it》" }}",
                                    style = ArtType.Caption1,
                                    color = colors.labelSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text("查看解析", style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold), color = colors.accent)
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    item {
                        ArtButton(
                            text = "进入错题回顾（${wrongIndexed.size} 题）",
                            onClick = { reviewScope = SessionReviewScope.WRONG_ONLY },
                            modifier = Modifier.fillMaxWidth(),
                            icon = Icons.Rounded.Replay,
                            style = ArtButtonStyle.TINTED,
                            size = ButtonSize.MEDIUM,
                        )
                    }
                } else {
                    item {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            elevation = 10.dp,
                            padding = PaddingValues(16.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconTile(color = colors.green, size = 42.dp, shape = CircleShape) {
                                    Icon(Icons.Rounded.Celebration, contentDescription = null, tint = colors.green, modifier = Modifier.size(22.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (skippedCount > 0) "已答题目全部正确" else "全部答对",
                                        style = ArtType.Headline,
                                        color = colors.labelPrimary,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = if (skippedCount > 0) "本轮有 $skippedCount 题未作答或跳过，可返回首页再挑战一组。"
                                        else "本轮没有错题。想再巩固，可返回首页挑战新一组题目。",
                                        style = ArtType.Footnote,
                                        color = colors.labelSecondary,
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    GlassCard(
                        onClick = { reviewScope = SessionReviewScope.ALL_QUESTIONS },
                        modifier = Modifier.fillMaxWidth(),
                        elevation = 10.dp,
                        padding = PaddingValues(16.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconTile(color = colors.accent, size = 42.dp, shape = CircleShape) {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.accent, modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("全部题目解析", style = ArtType.Headline, color = colors.labelPrimary)
                                Spacer(Modifier.height(2.dp))
                                Text("${session.questionUids.size} 题 · 按本套卷题号进入背题解析", style = ArtType.Footnote, color = colors.labelSecondary)
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.labelTertiary, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                item { Spacer(Modifier.height(10.dp)) }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (wrongQuestions.isNotEmpty()) {
                            ArtButton(
                                text = "重练错题（${wrongQuestions.size} 题）",
                                onClick = { onRetryWrong(sessionId) },
                                modifier = Modifier.fillMaxWidth(),
                                icon = Icons.Rounded.Replay,
                                style = ArtButtonStyle.PRIMARY,
                                size = ButtonSize.LARGE,
                            )
                            ArtButton(
                                text = "返回首页",
                                onClick = onDone,
                                modifier = Modifier.fillMaxWidth(),
                                style = ArtButtonStyle.GLASS,
                                size = ButtonSize.MEDIUM,
                            )
                        } else {
                            ArtButton(
                                text = "完成",
                                onClick = onDone,
                                modifier = Modifier.fillMaxWidth(),
                                icon = Icons.Rounded.CheckCircle,
                                style = ArtButtonStyle.PRIMARY,
                                size = ButtonSize.LARGE,
                            )
                        }
                    }
                }
            }

            ConfettiBurst(
                trigger = confettiTriggered,
                modifier = Modifier.fillMaxSize(),
            )
        }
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

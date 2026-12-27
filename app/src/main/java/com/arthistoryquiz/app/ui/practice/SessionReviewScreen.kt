package com.arthistoryquiz.app.ui.practice

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.Citation
import com.arthistoryquiz.app.data.model.KnowledgePoint
import com.arthistoryquiz.app.data.model.PracticeSession
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.ui.components.ArtButton
import com.arthistoryquiz.app.ui.components.ArtButtonStyle
import com.arthistoryquiz.app.ui.components.ArtIconButton
import com.arthistoryquiz.app.ui.components.CitationDetailSheet
import com.arthistoryquiz.app.ui.components.ExplanationSection
import com.arthistoryquiz.app.ui.components.KnowledgePointDetailSheet
import com.arthistoryquiz.app.ui.components.PillTag
import com.arthistoryquiz.app.ui.components.SystemBackground
import com.arthistoryquiz.app.ui.components.difficultyLabel
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import com.arthistoryquiz.app.ui.theme.ButtonSize
import kotlinx.coroutines.launch

enum class SessionReviewScope { WRONG_ONLY, ALL_QUESTIONS }

@Composable
fun SessionReviewScreen(
    session: PracticeSession,
    data: BankData,
    scope: SessionReviewScope,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val colors = ArtTheme.colors
    val scopeCoroutine = rememberCoroutineScope()
    val sessionAttempts = remember(data.attempts, session.id) { data.attempts.filter { it.sessionId == session.id } }
    val indexedQuestions = remember(session, data.questions, sessionAttempts, scope) {
        session.questionUids.mapIndexedNotNull { index, uid ->
            val question = data.questionByUid(uid) ?: return@mapIndexedNotNull null
            val wrong = sessionAttempts.any { it.questionUid == uid && !it.isCorrect }
            if (scope == SessionReviewScope.WRONG_ONLY && !wrong) null else Triple(index, question, wrong)
        }
    }
    if (indexedQuestions.isEmpty()) {
        SystemBackground {
            Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text("没有可回顾的错题", style = ArtType.Title2, color = colors.labelPrimary)
                Spacer(Modifier.size(12.dp))
                ArtButton("返回", onBack, style = ArtButtonStyle.GLASS, size = ButtonSize.MEDIUM)
            }
        }
        return
    }
    val pagerState = key(scope, session.id) {
        rememberPagerState(initialPage = 0, pageCount = { indexedQuestions.size })
    }
    var showOverview by remember(scope, session.id) { mutableStateOf(false) }
    val safePage = pagerState.currentPage.coerceIn(0, indexedQuestions.lastIndex)
    val currentOriginalIndex = indexedQuestions[safePage].first
    var citation by remember { mutableStateOf<Citation?>(null) }
    var knowledgePoint by remember { mutableStateOf<KnowledgePoint?>(null) }
    val overviewCells = remember(indexedQuestions, safePage, scope) {
        val counts = mutableMapOf<QuestionType, Int>()
        indexedQuestions.mapIndexed { reviewIndex, (_, reviewQuestion, wrong) ->
            val ordinal = (counts[reviewQuestion.type] ?: 0) + 1
            counts[reviewQuestion.type] = ordinal
            val current = reviewIndex == safePage
            val (background, foreground) = when {
                current -> colors.accent.copy(alpha = 0.16f) to colors.accent
                wrong -> colors.red.copy(alpha = 0.13f) to colors.red
                else -> colors.fillQuaternary to colors.labelSecondary
            }
            QuestionOverviewCell(
                targetIndex = reviewIndex,
                question = reviewQuestion,
                typeOrdinal = ordinal,
                background = background,
                foreground = foreground,
                isCurrent = current,
            )
        }
    }

    SystemBackground {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArtIconButton(Icons.Rounded.ArrowBack, "返回", onBack, style = ArtButtonStyle.GLASS, size = 40.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (scope == SessionReviewScope.WRONG_ONLY) "错题回顾" else "全部题目解析", style = ArtType.Title2, color = colors.labelPrimary)
                    Text("${safePage + 1} / ${indexedQuestions.size} · 本套卷第 ${currentOriginalIndex + 1} 题", style = ArtType.Caption1, color = colors.labelSecondary)
                }
                ArtButton(
                    text = "题目总览",
                    onClick = { showOverview = true },
                    icon = Icons.Rounded.GridView,
                    style = ArtButtonStyle.TINTED,
                    size = ButtonSize.SMALL,
                )
            }
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                key = { reviewIndex -> indexedQuestions[reviewIndex].second.uid },
            ) { reviewIndex ->
                val (originalIndex, question, _) = indexedQuestions[reviewIndex]
                val attempt = sessionAttempts.lastOrNull { it.questionUid == question.uid && !it.isCorrect }
                val selectedWrong = attempt?.selected.orEmpty()
                val scroll = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scroll)
                        .padding(horizontal = 20.dp)
                        .padding(top = 10.dp, bottom = 18.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PillTag(question.type.label, color = colors.accent)
                        PillTag(difficultyLabel(question.difficulty), color = colors.orange)
                        PillTag("本套卷第 ${originalIndex + 1} 题", color = colors.labelSecondary)
                    }
                    Spacer(Modifier.size(12.dp))
                    Text(question.stem, style = ArtType.Title3, color = colors.labelPrimary)
                    Spacer(Modifier.size(16.dp))
                    if (question.type == QuestionType.FILL_BLANK) {
                        val userAnswer = attempt?.selected?.firstOrNull().orEmpty()
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(18.dp))
                                .background(colors.fillQuaternary)
                                .border(1.dp, colors.separator, RoundedCornerShape(18.dp))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Text("你的答案", style = ArtType.Caption1Medium, color = colors.labelSecondary)
                            Spacer(Modifier.size(4.dp))
                            Text(
                                userAnswer.ifBlank { "未作答" },
                                style = ArtType.SubheadlineMedium,
                                color = if (userAnswer.isBlank()) colors.labelTertiary else colors.labelPrimary,
                            )
                        }
                    } else {
                        question.options.forEach { option ->
                            val correct = option.id in question.answer
                            val wrongSelected = scope == SessionReviewScope.WRONG_ONLY && option.id in selectedWrong
                            val tint = when {
                                correct -> colors.green
                                wrongSelected -> colors.red
                                else -> colors.labelSecondary
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(18.dp))
                                    .background(tint.copy(alpha = if (correct || wrongSelected) 0.13f else 0.05f))
                                    .border(1.dp, tint.copy(alpha = if (correct || wrongSelected) 0.48f else 0.16f), RoundedCornerShape(18.dp))
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(26.dp).clip(CircleShape).background(tint.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (correct) Icons.Rounded.CheckCircle else if (wrongSelected) Icons.Rounded.Cancel else Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = tint,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(option.text, style = ArtType.SubheadlineMedium, color = colors.labelPrimary, modifier = Modifier.weight(1f))
                                    if (correct) Text("正确答案", style = ArtType.Caption2, color = colors.green)
                                    else if (wrongSelected) Text("你的选择", style = ArtType.Caption2, color = colors.red)
                                }
                                if (option.analysis.isNotBlank()) {
                                    Spacer(Modifier.size(7.dp))
                                    Text(option.analysis, style = ArtType.Footnote, color = colors.labelSecondary)
                                }
                            }
                        }
                    }
                    ExplanationSection(
                        question = question,
                        data = data,
                        onCitationClick = { citation = it },
                        onKnowledgePointClick = { knowledgePoint = it },
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ArtButton(
                    text = "上一题",
                    onClick = {
                        scopeCoroutine.launch {
                            pagerState.animateScrollToPage((safePage - 1).coerceAtLeast(0))
                        }
                    },
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.ArrowBack,
                    style = ArtButtonStyle.GLASS,
                    size = ButtonSize.MEDIUM,
                    enabled = safePage > 0,
                )
                ArtButton(
                    text = "下一题",
                    onClick = {
                        scopeCoroutine.launch {
                            pagerState.animateScrollToPage((safePage + 1).coerceAtMost(indexedQuestions.lastIndex))
                        }
                    },
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.ArrowForward,
                    iconAtEnd = true,
                    style = ArtButtonStyle.PRIMARY,
                    size = ButtonSize.MEDIUM,
                    enabled = safePage < indexedQuestions.lastIndex,
                )
            }
        }
    }
    if (showOverview) {
        QuestionOverviewSheet(
            subtitle = "共 ${indexedQuestions.size} 题 · 点击题号快捷跳转",
            cells = overviewCells,
            onJump = { reviewIndex ->
                showOverview = false
                scopeCoroutine.launch {
                    pagerState.scrollToPage(reviewIndex.coerceIn(0, indexedQuestions.lastIndex))
                }
            },
            onDismiss = { showOverview = false },
            footer = {
                ArtButton(
                    text = "继续查看当前题",
                    onClick = { showOverview = false },
                    modifier = Modifier.fillMaxWidth(),
                    style = ArtButtonStyle.GLASS,
                    size = ButtonSize.MEDIUM,
                )
            },
        )
    }
    citation?.let { CitationDetailSheet(it, data, { citation = null }) }
    knowledgePoint?.let { KnowledgePointDetailSheet(it, data, { knowledgePoint = null }) }
}

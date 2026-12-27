package com.arthistoryquiz.app.ui.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionImage
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.data.model.SessionItem
import com.arthistoryquiz.app.data.model.cleanLegacyBankMentions
import com.arthistoryquiz.app.ui.components.ArtButton
import com.arthistoryquiz.app.ui.components.ArtButtonStyle
import com.arthistoryquiz.app.ui.components.ArtIconButton
import com.arthistoryquiz.app.ui.components.ArtTextField
import com.arthistoryquiz.app.ui.components.GlassCard
import com.arthistoryquiz.app.ui.components.LinearProgressBar
import com.arthistoryquiz.app.ui.components.PillTag
import com.arthistoryquiz.app.ui.components.difficultyLabel
import com.arthistoryquiz.app.ui.components.navigationBarBottomPadding
import com.arthistoryquiz.app.ui.components.questionTypeColor
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import com.arthistoryquiz.app.ui.theme.ButtonSize
import kotlinx.coroutines.flow.StateFlow

internal const val DEFERRED_QUESTIONS_PER_PAGE = 50

internal fun deferredPageCount(total: Int): Int =
    ((total.coerceAtLeast(0) - 1).coerceAtLeast(0) / DEFERRED_QUESTIONS_PER_PAGE) + 1

internal fun deferredPageRange(total: Int, pageIndex: Int): IntRange {
    if (total <= 0) return IntRange.EMPTY
    val safePage = pageIndex.coerceIn(0, deferredPageCount(total) - 1)
    val start = safePage * DEFERRED_QUESTIONS_PER_PAGE
    return start until minOf(start + DEFERRED_QUESTIONS_PER_PAGE, total)
}

internal fun deferredPageLabel(pageIndex: Int, pageCount: Int): String =
    if (pageCount <= 1) "共一页" else "第${pageIndex + 1}页/共${pageCount}页"

@Composable
private fun DeferredTopSubtitle(
    baseText: String,
    clock: StateFlow<PracticeClockState>?,
) {
    val clockState = if (clock != null) clock.collectAsStateWithLifecycle().value else null
    Text(
        text = buildString {
            append(baseText)
            clockState?.examRemainingSeconds?.let { append(" · 整卷 ${formatVerticalElapsed(it.toLong())}") }
        },
        style = ArtType.Caption1,
        color = ArtTheme.colors.labelSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun DeferredAllQuestionsPage(
    state: PracticeUiState,
    vm: PracticeViewModel,
    onExit: () -> Unit,
    onOpenFont: () -> Unit,
    onSubmit: () -> Unit,
    onOpenImage: (String, QuestionImage) -> Unit,
) {
    val colors = ArtTheme.colors
    val listState = rememberLazyListState()
    val pageCount = deferredPageCount(state.total)
    var pageIndex by rememberSaveable(state.sessionId) { mutableIntStateOf(0) }
    val safePage = pageIndex.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
    val pageRange = deferredPageRange(state.total, safePage)
    val start = pageRange.first.coerceAtLeast(0)
    val endExclusive = if (pageRange.isEmpty()) 0 else pageRange.last + 1
    val pageIndices = remember(pageRange, state.total) { pageRange.toList() }
    val listBottomPadding = navigationBarBottomPadding() + if (pageCount > 1) 88.dp else 10.dp

    LaunchedEffect(safePage, state.total) {
        if (pageIndices.isNotEmpty()) {
            vm.markQuestionsAppeared(pageIndices)
            listState.scrollToItem(0)
        }
    }
    LaunchedEffect(pageCount) {
        if (pageIndex >= pageCount) pageIndex = (pageCount - 1).coerceAtLeast(0)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArtIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "退出练习",
                onClick = onExit,
                style = ArtButtonStyle.GLASS,
                size = 40.dp,
            )
            Spacer(Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = cleanLegacyBankMentions(state.sessionTitle).ifBlank { modeLabel(state.mode) },
                    style = ArtType.Headline.copy(fontSize = 16.sp),
                    color = colors.labelPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                DeferredTopSubtitle(
                    baseText = "纵向全部 · 第 ${start + 1}-${endExclusive} / ${state.total} 题",
                    clock = vm.clock.takeIf { state.totalTimeMinutes > 0 },
                )
            }
            ArtButton(
                text = "交卷",
                onClick = onSubmit,
                icon = Icons.Rounded.DoneAll,
                style = ArtButtonStyle.PRIMARY,
                size = ButtonSize.SMALL,
            )
            Spacer(Modifier.width(8.dp))
            ArtIconButton(
                icon = Icons.Rounded.TextFields,
                contentDescription = "刷题字号",
                onClick = onOpenFont,
                style = ArtButtonStyle.GLASS,
                size = 38.dp,
                iconSize = 18.dp,
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 5.dp, bottom = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("已答 ${state.doneCount} / ${state.total}", style = ArtType.Caption1Medium, color = colors.labelSecondary)
                Spacer(Modifier.weight(1f))
                Text(
                    text = deferredPageLabel(safePage, pageCount),
                    style = ArtType.Caption1,
                    color = colors.labelTertiary,
                )
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressBar(progress = state.progress, height = 6.dp)
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 10.dp,
                    bottom = listBottomPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(pageIndices, key = { it }) { index ->
                    val question = state.questions[index]
                    val item = state.itemStates[index]
                    VerticalQuestionCard(
                        index = index,
                        question = question,
                        item = item,
                        displayOptions = state.displayOptionsByIndex[index] ?: question.options,
                        fontScale = state.fontScale,
                        enabled = !state.examTimeExpired,
                        onToggleOption = { optionId -> vm.toggleOptionAt(index, optionId) },
                        onFillAnswer = { value -> vm.setFillAnswerAt(index, value) },
                        onOpenImage = { image -> onOpenImage(question.bookId, image) },
                    )
                }
            }

            if (pageCount > 1) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 8.dp, bottom = 12.dp)
                        .navigationBarsPadding(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(colors.background, ArtShapes.pill),
                    ) {
                        ArtButton(
                            text = "上一页",
                            onClick = { pageIndex = (safePage - 1).coerceAtLeast(0) },
                            modifier = Modifier.fillMaxWidth(),
                            icon = Icons.Rounded.ArrowBack,
                            style = ArtButtonStyle.GLASS,
                            size = ButtonSize.LARGE,
                            enabled = safePage > 0,
                        )
                    }
                    ArtButton(
                        text = "下一页",
                        onClick = { pageIndex = (safePage + 1).coerceAtMost(pageCount - 1) },
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.ArrowForward,
                        iconAtEnd = true,
                        style = ArtButtonStyle.PRIMARY,
                        size = ButtonSize.LARGE,
                        enabled = safePage < pageCount - 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun VerticalQuestionCard(
    index: Int,
    question: Question,
    item: SessionItem?,
    displayOptions: List<com.arthistoryquiz.app.data.model.QuestionOption>,
    fontScale: Float,
    enabled: Boolean,
    onToggleOption: (String) -> Unit,
    onFillAnswer: (String) -> Unit,
    onOpenImage: (QuestionImage) -> Unit,
) {
    val colors = ArtTheme.colors
    val selected = item?.selected ?: emptySet()
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        elevation = 8.dp,
        padding = PaddingValues(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "第 ${index + 1} 题",
                style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.accent,
                modifier = Modifier.padding(end = 2.dp),
            )
            PillTag(text = question.type.label, color = Color(questionTypeColor(question.type)))
            PillTag(text = difficultyLabel(question.difficulty), color = colors.labelSecondary)
            if (question.image != null) PillTag(text = "配图", color = colors.teal)
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = question.stem,
            style = ArtType.Title3.copy(
                fontSize = (19f * fontScale).sp,
                lineHeight = (28f * fontScale).sp,
            ),
            color = colors.labelPrimary,
        )
        question.allImages.forEachIndexed { imageIndex, image ->
            Spacer(Modifier.height(if (imageIndex == 0) 12.dp else 9.dp))
            if (question.allImages.size > 1) {
                Text(
                    text = listOf("图一", "图二", "图三", "图四", "图五", "图六").getOrElse(imageIndex) { "图${imageIndex + 1}" },
                    style = ArtType.Caption1Medium,
                    color = colors.labelSecondary,
                    modifier = Modifier.padding(bottom = 5.dp),
                )
            }
            AdaptiveQuestionArtwork(
                bookId = question.bookId,
                image = image,
                onOpen = { onOpenImage(image) },
            )
        }
        Spacer(Modifier.height(14.dp))
        if (question.type == QuestionType.FILL_BLANK) {
            ArtTextField(
                value = selected.firstOrNull().orEmpty(),
                onValueChange = onFillAnswer,
                modifier = Modifier.fillMaxWidth(),
                placeholder = "输入答案",
                enabled = enabled,
                singleLine = true,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                displayOptions.forEachIndexed { optionIndex, option ->
                    OptionCard(
                        index = optionIndex,
                        text = option.text,
                        selected = option.id in selected,
                        submitted = false,
                        correct = false,
                        dimmed = false,
                        enabled = enabled,
                        multiSelect = question.type == QuestionType.MULTIPLE,
                        fontScale = fontScale,
                        onClick = { onToggleOption(option.id) },
                    )
                }
            }
        }
        if (selected.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (question.type == QuestionType.MULTIPLE) "已选 ${selected.size} 项，可继续修改" else "已作答，交卷前可随时修改",
                style = ArtType.Caption1,
                color = colors.accent,
            )
        }
    }
}

private fun formatVerticalElapsed(totalSeconds: Long): String {
    val seconds = totalSeconds.coerceAtLeast(0L)
    return "%02d:%02d".format(seconds / 60L, seconds % 60L)
}

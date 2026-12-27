package com.arthistoryquiz.app.ui.practice

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arthistoryquiz.app.AppContainer
import com.arthistoryquiz.app.data.model.AnswerMode
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.Citation
import com.arthistoryquiz.app.data.model.ItemStatus
import com.arthistoryquiz.app.data.model.KnowledgePoint
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionDisplayMode
import com.arthistoryquiz.app.data.model.QuestionImage
import com.arthistoryquiz.app.data.model.QuestionOption
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.data.model.SessionItem
import com.arthistoryquiz.app.data.model.cleanLegacyBankMentions
import com.arthistoryquiz.app.ui.components.ArtAlertDialog
import com.arthistoryquiz.app.ui.components.ArtBottomSheet
import com.arthistoryquiz.app.ui.components.ArtButton
import com.arthistoryquiz.app.ui.components.ArtButtonStyle
import com.arthistoryquiz.app.ui.components.ArtIconButton
import com.arthistoryquiz.app.ui.components.ArtTextField
import com.arthistoryquiz.app.ui.components.ArtworkImage
import com.arthistoryquiz.app.ui.components.ArtworkLightbox
import com.arthistoryquiz.app.ui.components.SystemBackground
import com.arthistoryquiz.app.ui.components.CitationDetailSheet
import com.arthistoryquiz.app.ui.components.EmptyState
import com.arthistoryquiz.app.ui.components.difficultyLabel
import com.arthistoryquiz.app.ui.components.questionTypeColor
import com.arthistoryquiz.app.ui.components.ExplanationSection
import com.arthistoryquiz.app.ui.components.glassSurface
import com.arthistoryquiz.app.ui.components.GlassCard
import com.arthistoryquiz.app.ui.components.LinearProgressBar
import com.arthistoryquiz.app.ui.components.KnowledgePointDetailSheet
import com.arthistoryquiz.app.ui.components.LoadingState
import com.arthistoryquiz.app.ui.components.PillTag
import com.arthistoryquiz.app.ui.components.SheetHeader
import com.arthistoryquiz.app.ui.components.navigationBarBottomPadding
import com.arthistoryquiz.app.ui.components.performAnswerHaptic
import com.arthistoryquiz.app.ui.components.pressScale
import com.arthistoryquiz.app.ui.components.statusBarTopPadding
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtColors
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import com.arthistoryquiz.app.ui.theme.ButtonSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs

fun modeLabel(mode: String): String = when (mode.uppercase()) {
    "DAILY" -> "日常刷题"
    "EXAM" -> "考试专项"
    "SINGLE" -> "单选练习"
    "OBJECTIVE" -> "客观题专项"
    "SUBJECTIVE" -> "主观题专项"
    "BOOK" -> "整书练习"
    "UNIT" -> "章节练习"
    "MODULE" -> "同模块联刷"
    "RANDOM" -> "随机组卷"
    "WRONG" -> "错题重做"
    "FAVORITES" -> "收藏练习"
    "REVIEW" -> "错题重练"
    "CUSTOM" -> "自定义组卷"
    else -> "练习"
}

private data class QuestionPageState(
    val question: Question,
    val displayOptions: List<QuestionOption>,
    val selected: Set<String>,
    val submitted: Boolean,
    val isCorrect: Boolean?,
    val revealAnswer: Boolean,
    val showCaption: Boolean,
    val currentSkipped: Boolean,
    val isLastQuestion: Boolean,
)

private data class QuestionLightboxTarget(
    val bookId: String,
    val image: QuestionImage,
)

private fun formatElapsed(totalSeconds: Long): String {
    val seconds = totalSeconds.coerceAtLeast(0L)
    val minutesPart = seconds / 60L
    val secondsPart = seconds % 60L
    return "%02d:%02d".format(minutesPart, secondsPart)
}

@Composable
private fun PracticeTopSubtitle(
    baseText: String,
    clock: StateFlow<PracticeClockState>?,
) {
    val clockState = if (clock != null) {
        clock.collectAsStateWithLifecycle().value
    } else null
    Text(
        text = buildString {
            append(baseText)
            clockState?.examRemainingSeconds?.let { append(" · 整卷 ${formatElapsed(it.toLong())}") }
        },
        style = ArtType.Caption1,
        color = ArtTheme.colors.labelSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun PracticeCumulativeClockPill(clock: StateFlow<PracticeClockState>) {
    val colors = ArtTheme.colors
    val clockState by clock.collectAsStateWithLifecycle()
    PracticeHeaderPill(
        text = "累计 ${formatElapsed(clockState.sessionElapsedSeconds)}",
        color = colors.accent,
    )
}

@Composable
private fun PracticeQuestionCountdownPill(clock: StateFlow<PracticeClockState>) {
    val colors = ArtTheme.colors
    val clockState by clock.collectAsStateWithLifecycle()
    val remaining = clockState.remainingSeconds ?: return
    val expired = clockState.timerExpired
    PracticeHeaderPill(
        text = if (expired) "提示已到" else "提示 ${remaining}s",
        color = when {
            expired -> colors.red
            remaining <= 5 -> colors.orange
            else -> colors.labelSecondary
        },
    )
}

@Composable
private fun PracticeClockHeader(
    timerSeconds: Int,
    answerMode: AnswerMode,
    questionType: QuestionType,
    difficulty: Int,
    clock: StateFlow<PracticeClockState>,
) {
    val colors = ArtTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        PracticeCumulativeClockPill(clock)
        if (timerSeconds > 0 && answerMode != AnswerMode.RECITE) {
            Spacer(Modifier.width(12.dp))
            PracticeQuestionCountdownPill(clock)
        }
        Spacer(Modifier.weight(1f))
        PracticeHeaderPill(
            text = questionType.label,
            color = Color(questionTypeColor(questionType)),
        )
        Spacer(Modifier.width(6.dp))
        PracticeHeaderPill(
            text = difficultyLabel(difficulty),
            color = when {
                difficulty >= 3 -> colors.red
                difficulty == 2 -> colors.orange
                else -> colors.green
            },
        )
    }
}

@Composable
private fun PracticeHeaderPill(
    text: String,
    color: Color,
) {
    Box(
        modifier = Modifier
            .clip(ArtShapes.pill)
            .background(color.copy(alpha = 0.08f))
            .border(1.dp, color.copy(alpha = 0.46f), ArtShapes.pill)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold),
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
internal fun AdaptiveQuestionArtwork(
    bookId: String,
    image: QuestionImage,
    onOpen: () -> Unit,
) {
    var measuredRatio by remember(image.src) { mutableFloatStateOf(1.45f) }
    val ratio by animateFloatAsState(
        targetValue = measuredRatio.coerceIn(0.55f, 2.6f),
        animationSpec = tween(220),
        label = "artworkAspectRatio",
    )
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val minHeight = 120.dp.coerceAtMost(maxWidth / 2.6f)
        val maxHeight = 380.dp
        val preferredHeight = maxWidth / ratio
        val targetHeight = preferredHeight.coerceIn(minHeight, maxHeight)
        val targetWidth = (targetHeight * ratio).coerceAtMost(maxWidth)
        val finalHeight = targetWidth / ratio
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            ArtworkImage(
                bookId = bookId,
                image = image,
                modifier = Modifier.width(targetWidth).height(finalHeight),
                shape = ArtShapes.artwork,
                contentScale = ContentScale.Fit,
                onClick = onOpen,
                onAspectRatio = { if (it.isFinite() && it > 0f) measuredRatio = it },
            )
        }
    }
}

@Composable
fun PracticeScreen(
    sessionId: String,
    container: AppContainer,
    data: BankData,
    hapticsEnabled: Boolean,
    onOpenResult: (String) -> Unit,
    onClose: () -> Unit,
) {
    val vm: PracticeViewModel = viewModel(
        key = "practice-$sessionId",
        factory = PracticeViewModel.factory(container.repository, container.settingsRepository, sessionId),
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val colors = ArtTheme.colors
    val view = LocalView.current
    val popupOffsetY = with(LocalDensity.current) { 108.dp.roundToPx() }
    val swipeThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }
    val currentHaptics by rememberUpdatedState(hapticsEnabled)
    val updatedOnOpenResult by rememberUpdatedState(onOpenResult)
    val updatedOnClose by rememberUpdatedState(onClose)

    var showExitDialog by remember { mutableStateOf(false) }
    var showSubmitDialog by remember { mutableStateOf(false) }
    var showOverview by remember { mutableStateOf(false) }
    var showFontSheet by remember { mutableStateOf(false) }
    var lightboxTarget by remember { mutableStateOf<QuestionLightboxTarget?>(null) }
    var citation by remember { mutableStateOf<Citation?>(null) }
    var knowledgePointDetail by remember { mutableStateOf<KnowledgePoint?>(null) }

    LaunchedEffect(Unit) {
        vm.events.collect { event ->
            when (event) {
                is PracticeEvent.Feedback -> performAnswerHaptic(view, event.correct, currentHaptics)
                is PracticeEvent.OpenResult -> updatedOnOpenResult(event.sessionId)
                PracticeEvent.Close -> updatedOnClose()
            }
        }
    }

    val requestExit = {
        val hasProgress = state.doneCount > 0 || state.currentIndex > 0 || state.selected.isNotEmpty()
        if (hasProgress) showExitDialog = true else vm.exit()
    }
    BackHandler(enabled = !state.loading && !showOverview && !showFontSheet && !showSubmitDialog && citation == null && knowledgePointDetail == null && lightboxTarget == null) {
        if (showExitDialog) showExitDialog = false else requestExit()
    }

    SystemBackground {
        when {
            state.loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LoadingState(label = "正在载入练习…")
                }
            }
            state.missing || state.currentQuestion == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp)
                        .statusBarsPadding(),
                ) {
                    Spacer(Modifier.height(8.dp))
                    ArtIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "返回",
                        onClick = onClose,
                        style = ArtButtonStyle.GLASS,
                        size = 42.dp,
                    )
                    Spacer(Modifier.height(40.dp))
                    EmptyState(
                        icon = Icons.Rounded.Close,
                        title = "练习已结束",
                        message = "本次练习可能已完成，或被新的练习替换。",
                        actionText = "返回",
                        onAction = onClose,
                    )
                }
            }
            else -> if (state.displayMode == QuestionDisplayMode.ALL_PAGED && state.answerMode == AnswerMode.DEFERRED) {
                DeferredAllQuestionsPage(
                    state = state,
                    vm = vm,
                    onExit = requestExit,
                    onOpenFont = { showFontSheet = true },
                    onSubmit = { showSubmitDialog = true },
                    onOpenImage = { bookId, image -> lightboxTarget = QuestionLightboxTarget(bookId, image) },
                )
            } else {
                val question = state.currentQuestion!!
                val pageState = QuestionPageState(
                    question = question,
                    displayOptions = state.displayOptions,
                    selected = state.selected,
                    submitted = state.submitted,
                    isCorrect = state.isCorrect,
                    revealAnswer = state.revealAnswer,
                    showCaption = state.showCaption,
                    currentSkipped = state.currentSkipped,
                    isLastQuestion = state.isLastQuestion,
                )
                val fontScale = state.fontScale
                val scrollState = rememberScrollState()
                val explanationBringIntoView = remember { BringIntoViewRequester() }
                LaunchedEffect(state.currentIndex) {
                    scrollState.scrollTo(0)
                }
                val feedbackScrollKey = if (state.answerMode == AnswerMode.IMMEDIATE && state.submitted) {
                    state.currentIndex
                } else -1
                LaunchedEffect(feedbackScrollKey) {
                    if (feedbackScrollKey >= 0) {
                        delay(380)
                        runCatching { explanationBringIntoView.bringIntoView() }
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    // Top bar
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
                            onClick = requestExit,
                            style = ArtButtonStyle.GLASS,
                            size = 40.dp,
                        )
                        Spacer(Modifier.width(9.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = cleanLegacyBankMentions(state.sessionTitle).ifBlank { modeLabel(state.mode) },
                                style = ArtType.Headline.copy(fontSize = 16.sp),
                                color = ArtTheme.colors.labelPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            PracticeTopSubtitle(
                                baseText = buildString {
                                    append("第 ${state.currentIndex + 1} / ${state.total} 题")
                                    if (state.endless) append(" · 无尽")
                                },
                                clock = vm.clock.takeIf { state.totalTimeMinutes > 0 },
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            ArtIconButton(
                                icon = if (state.favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = if (state.favorite) "取消收藏" else "收藏本题",
                                onClick = { vm.toggleFavorite() },
                                style = if (state.favorite) ArtButtonStyle.PLAIN else ArtButtonStyle.GLASS,
                                size = 38.dp,
                                iconSize = 18.dp,
                                tint = if (state.favorite) ArtTheme.colors.onAccent else ArtTheme.colors.labelPrimary,
                                backgroundColor = if (state.favorite) ArtTheme.colors.yellow else null,
                            )
                            ArtIconButton(
                                icon = Icons.Rounded.GridView,
                                contentDescription = "题目总览",
                                onClick = { showOverview = true },
                                style = ArtButtonStyle.GLASS,
                                size = 38.dp,
                                iconSize = 18.dp,
                            )
                            ArtIconButton(
                                icon = Icons.Rounded.TextFields,
                                contentDescription = "刷题字号",
                                onClick = { showFontSheet = true },
                                style = ArtButtonStyle.GLASS,
                                size = 38.dp,
                                iconSize = 18.dp,
                            )
                        }
                    }

                    // Fixed progress header
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ArtTheme.colors.background)
                            .padding(horizontal = 20.dp)
                            .padding(top = 6.dp, bottom = 8.dp),
                    ) {
                        PracticeClockHeader(
                            timerSeconds = state.timerSeconds,
                            answerMode = state.answerMode,
                            questionType = question.type,
                            difficulty = question.difficulty,
                            clock = vm.clock,
                        )
                        Spacer(Modifier.height(6.dp))
                        LinearProgressBar(progress = state.progress, height = 6.dp)
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        // Scrollable question area
                        Column(
                            modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(state.currentIndex, state.submitted, state.answerMode) {
                                var totalDrag = 0f
                                detectHorizontalDragGestures(
                                    onDragStart = { totalDrag = 0f },
                                    onDragCancel = { totalDrag = 0f },
                                    onHorizontalDrag = { change, dragAmount ->
                                        totalDrag += dragAmount
                                        change.consume()
                                    },
                                    onDragEnd = {
                                        if (abs(totalDrag) >= swipeThresholdPx) {
                                            if (totalDrag < 0f) {
                                                if (state.isLastQuestion && !state.endless) showSubmitDialog = true else vm.next()
                                            } else if (state.currentIndex > 0) {
                                                vm.previous()
                                            }
                                        }
                                    },
                                )
                            }
                            .verticalScroll(scrollState)
                            .padding(horizontal = 20.dp)
                            .padding(top = 14.dp, bottom = 112.dp),
                        ) {
                        AnimatedContent(
                            targetState = pageState,
                            contentKey = { it.question.uid },
                            transitionSpec = {
                                val forward = state.questions.indexOf(targetState.question) >=
                                    state.questions.indexOf(initialState.question)
                                if (forward) {
                                    (fadeIn(tween(260)) + slideInHorizontally(tween(320)) { it / 5 }) togetherWith
                                        (fadeOut(tween(180)) + slideOutHorizontally(tween(240)) { -it / 6 })
                                } else {
                                    (fadeIn(tween(260)) + slideInHorizontally(tween(320)) { -it / 5 }) togetherWith
                                        (fadeOut(tween(180)) + slideOutHorizontally(tween(240)) { it / 6 })
                                }
                            },
                            label = "questionTransition",
                        ) { page ->
                            val q = page.question
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = q.stem,
                                    style = ArtType.Title3.copy(
                                        fontSize = (20f * fontScale).sp,
                                        lineHeight = (30f * fontScale).sp,
                                    ),
                                    color = ArtTheme.colors.labelPrimary,
                                )
                                q.allImages.forEachIndexed { imageIndex, image ->
                                    if (imageIndex == 0) Spacer(Modifier.height(14.dp)) else Spacer(Modifier.height(10.dp))
                                    if (q.allImages.size > 1) {
                                        Text(
                                            text = listOf("图一", "图二", "图三", "图四", "图五", "图六").getOrElse(imageIndex) { "图${imageIndex + 1}" },
                                            style = ArtType.Caption1Medium,
                                            color = ArtTheme.colors.labelSecondary,
                                            modifier = Modifier.padding(bottom = 6.dp),
                                        )
                                    }
                                    AdaptiveQuestionArtwork(
                                        bookId = q.bookId,
                                        image = image,
                                        onOpen = { lightboxTarget = QuestionLightboxTarget(q.bookId, image) },
                                    )
                                    AnimatedVisibility(
                                        visible = page.showCaption,
                                        enter = fadeIn(tween(220)) + expandVertically(tween(240)),
                                        exit = fadeOut(tween(140)) + shrinkVertically(tween(180)),
                                    ) {
                                        Column(modifier = Modifier.padding(top = 7.dp)) {
                                            if (image.caption.isNotBlank()) {
                                                Text(
                                                    text = image.caption,
                                                    style = ArtType.Caption1,
                                                    color = ArtTheme.colors.labelSecondary,
                                                )
                                            }
                                            if (image.credit.isNotBlank()) {
                                                Spacer(Modifier.height(2.dp))
                                                Text(
                                                    text = image.credit,
                                                    style = ArtType.Caption2,
                                                    color = ArtTheme.colors.labelTertiary,
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(16.dp))
                                if (q.type == QuestionType.FILL_BLANK) {
                                    ArtTextField(
                                        value = page.selected.firstOrNull().orEmpty(),
                                        onValueChange = vm::setFillAnswer,
                                        modifier = Modifier.fillMaxWidth(),
                                        placeholder = "输入答案",
                                        enabled = state.answerMode != AnswerMode.RECITE &&
                                            !page.revealAnswer &&
                                            !state.optionsLocked,
                                        singleLine = true,
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        page.displayOptions.forEachIndexed { index, option ->
                                            val revealed = page.revealAnswer
                                            val isCorrectOption = option.id in q.answer
                                            val chosen = option.id in page.selected
                                            OptionCard(
                                                index = index,
                                                text = option.text,
                                                selected = chosen,
                                                submitted = revealed,
                                                correct = isCorrectOption,
                                                dimmed = revealed && !isCorrectOption && !chosen,
                                                enabled = state.answerMode != AnswerMode.RECITE && !revealed && !state.optionsLocked,
                                                multiSelect = q.type == QuestionType.MULTIPLE,
                                                fontScale = fontScale,
                                                onClick = { vm.toggleOption(option.id) },
                                            )
                                        }
                                    }
                                }
                                AnimatedVisibility(
                                    visible = page.revealAnswer,
                                    enter = fadeIn(tween(280)) + expandVertically(tween(320)),
                                    exit = fadeOut(tween(150)) + shrinkVertically(tween(200)),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .bringIntoViewRequester(explanationBringIntoView),
                                    ) {
                                        Spacer(Modifier.height(18.dp))
                                        GlassCard(
                                            modifier = Modifier.fillMaxWidth(),
                                            elevation = 12.dp,
                                            padding = PaddingValues(16.dp),
                                        ) {
                                            if (state.answerMode == AnswerMode.IMMEDIATE && q.type.isObjective) {
                                                val isCorrect = page.isCorrect == true
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    val tint = if (isCorrect) ArtTheme.colors.green else ArtTheme.colors.red
                                                    Box(
                                                        modifier = Modifier
                                                            .size(38.dp)
                                                            .clip(CircleShape)
                                                            .background(tint.copy(alpha = 0.15f)),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                                                            contentDescription = null,
                                                            tint = tint,
                                                            modifier = Modifier.size(22.dp),
                                                        )
                                                    }
                                                    Spacer(Modifier.width(10.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = if (isCorrect) "回答正确" else "回答错误",
                                                            style = ArtType.Headline,
                                                            color = tint,
                                                        )
                                                        Text(
                                                            text = if (isCorrect) {
                                                                if (page.isLastQuestion && !state.endless) "已完成全部题目" else "很好，继续保持节奏"
                                                            } else {
                                                                "已收入错题本，之后答对即可移出"
                                                            },
                                                            style = ArtType.Footnote,
                                                            color = ArtTheme.colors.labelSecondary,
                                                        )
                                                    }
                                                }
                                            } else if (state.answerMode == AnswerMode.IMMEDIATE) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(38.dp)
                                                            .clip(CircleShape)
                                                            .background(ArtTheme.colors.accent.copy(alpha = 0.15f)),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.MenuBook,
                                                            contentDescription = null,
                                                            tint = ArtTheme.colors.accent,
                                                            modifier = Modifier.size(20.dp),
                                                        )
                                                    }
                                                    Spacer(Modifier.width(10.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            "解析",
                                                            style = ArtType.Headline,
                                                            color = ArtTheme.colors.accent,
                                                        )
                                                    }
                                                }
                                            } else {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(38.dp)
                                                            .clip(CircleShape)
                                                            .background(ArtTheme.colors.accent.copy(alpha = 0.15f)),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = ArtTheme.colors.accent, modifier = Modifier.size(20.dp))
                                                    }
                                                    Spacer(Modifier.width(10.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            if (q.type.isObjective) "背题模式" else "解析",
                                                            style = ArtType.Headline,
                                                            color = ArtTheme.colors.accent,
                                                        )
                                                        if (q.type.isObjective) {
                                                            Text(
                                                                "直接展示答案与解析，可前后翻阅",
                                                                style = ArtType.Footnote,
                                                                color = ArtTheme.colors.labelSecondary,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            Spacer(Modifier.height(14.dp))
                                            Box(modifier = Modifier.fillMaxWidth().height(0.6.dp).background(ArtTheme.colors.separator))
                                            Spacer(Modifier.height(14.dp))
                                            ExplanationSection(
                                                question = q,
                                                data = data,
                                                onCitationClick = { citation = it },
                                                onKnowledgePointClick = { knowledgePointDetail = it },
                                                textScale = fontScale,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                        // Bottom action bar
                        Column(
                            modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = 8.dp, bottom = 12.dp)
                            .navigationBarsPadding(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        when (state.answerMode) {
                            AnswerMode.IMMEDIATE -> when {
                                state.submitted || state.currentSkipped -> {
                                    ArtButton(
                                        text = if (state.isLastQuestion && !state.endless) "交卷" else "下一题",
                                        onClick = { if (state.isLastQuestion && !state.endless) showSubmitDialog = true else vm.next() },
                                        modifier = Modifier.fillMaxWidth(),
                                        icon = if (state.isLastQuestion && !state.endless) Icons.Rounded.DoneAll else Icons.Rounded.ArrowForward,
                                        iconAtEnd = true,
                                        style = ArtButtonStyle.PRIMARY,
                                        size = ButtonSize.LARGE,
                                    )
                                }
                                state.currentIsSubjective -> {
                                    ArtButton(
                                        text = "查看答案",
                                        onClick = { vm.revealSubjectiveAnswer() },
                                        modifier = Modifier.fillMaxWidth(),
                                        enabled = state.canRevealSubjectiveAnswer,
                                        style = ArtButtonStyle.PRIMARY,
                                        size = ButtonSize.LARGE,
                                    )
                                }
                                else -> {
                                    ArtButton(
                                        text = if (state.currentQuestion?.type == QuestionType.FILL_BLANK) "提交答案" else "确定选项",
                                        onClick = { vm.submit() },
                                        modifier = Modifier.fillMaxWidth(),
                                        enabled = state.canSubmit,
                                        style = ArtButtonStyle.PRIMARY,
                                        size = ButtonSize.LARGE,
                                    )
                                }
                            }
                            AnswerMode.DEFERRED -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    ArtButton(
                                        text = "上一题",
                                        onClick = { vm.previous() },
                                        modifier = Modifier.weight(1f),
                                        icon = Icons.Rounded.ArrowBack,
                                        style = ArtButtonStyle.GLASS,
                                        size = ButtonSize.LARGE,
                                        enabled = state.currentIndex > 0,
                                    )
                                    ArtButton(
                                        text = if (state.isLastQuestion && !state.endless) "交卷" else "下一题",
                                        onClick = {
                                            if (state.isLastQuestion && !state.endless) {
                                                showSubmitDialog = true
                                            } else if (state.optionsLocked && state.selected.isNotEmpty()) {
                                                vm.submit()
                                            } else {
                                                vm.next()
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                        icon = if (state.isLastQuestion && !state.endless) Icons.Rounded.DoneAll else Icons.Rounded.ArrowForward,
                                        iconAtEnd = true,
                                        style = ArtButtonStyle.PRIMARY,
                                        size = ButtonSize.LARGE,
                                    )
                                }
                            }
                            AnswerMode.RECITE -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    ArtButton(
                                        text = "上一题",
                                        onClick = { vm.previous() },
                                        modifier = Modifier.weight(1f),
                                        icon = Icons.Rounded.ArrowBack,
                                        style = ArtButtonStyle.GLASS,
                                        size = ButtonSize.LARGE,
                                        enabled = state.currentIndex > 0,
                                    )
                                    ArtButton(
                                        text = if (state.isLastQuestion && !state.endless) "交卷" else "下一题",
                                        onClick = { if (state.isLastQuestion && !state.endless) showSubmitDialog = true else vm.next() },
                                        modifier = Modifier.weight(1f),
                                        icon = if (state.isLastQuestion && !state.endless) Icons.Rounded.DoneAll else Icons.Rounded.ArrowForward,
                                        iconAtEnd = true,
                                        style = ArtButtonStyle.PRIMARY,
                                        size = ButtonSize.LARGE,
                                    )
                                }
                            }
                        }
                        }
                    }
                }

                if (state.canSkip) {
                    Popup(
                        alignment = Alignment.BottomCenter,
                        offset = IntOffset(0, -popupOffsetY),
                        properties = PopupProperties(focusable = false, dismissOnBackPress = false, dismissOnClickOutside = false),
                    ) {
                        Row(
                            modifier = Modifier
                                .widthIn(max = 240.dp)
                                .glassSurface(ArtShapes.pill, elevation = 16.dp)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "超时，可跳过",
                                style = ArtType.Footnote,
                                color = ArtTheme.colors.labelPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "跳过",
                                style = ArtType.Footnote.copy(fontWeight = FontWeight.SemiBold),
                                color = ArtTheme.colors.orange,
                                modifier = Modifier.clickable(role = Role.Button) { vm.skipCurrent() }.padding(4.dp),
                            )
                        }
                    }
                }

            }
        }
    }

    lightboxTarget?.let { target ->
        ArtworkLightbox(
            bookId = target.bookId,
            image = target.image,
            onDismiss = { lightboxTarget = null },
        )
    }

    if (showExitDialog) {
        val remainingCount = (state.total - state.doneCount).coerceAtLeast(0)
        ArtAlertDialog(
            title = "退出本次练习？",
            message = "已完成 ${state.doneCount} / ${state.total} 题。本次进度会保留，可在首页“继续上次练习”中接着刷题。",
            confirmText = "退出并保留进度",
            dismissText = "继续答题",
            onConfirm = {
                showExitDialog = false
                vm.exit()
            },
            onDismiss = { showExitDialog = false },
            icon = Icons.Rounded.Close,
        )
    }

    if (showSubmitDialog) {
        ArtAlertDialog(
            title = "是否提交答案？",
            message = if (state.answerMode == AnswerMode.RECITE) {
                "确定后将结束本次背题。取消可继续留在当前题。"
            } else {
                "确定后将提交本套全部答案并进入练习报告；取消可继续检查。"
            },
            confirmText = "确定提交",
            dismissText = "取消",
            onConfirm = {
                showSubmitDialog = false
                vm.finishSessionNow()
            },
            onDismiss = { showSubmitDialog = false },
            icon = Icons.Rounded.DoneAll,
        )
    }

    if (showOverview) {
        PracticeOverviewSheet(
            state = state,
            onJump = { index ->
                showOverview = false
                vm.jumpTo(index)
            },
            onFinishNow = {
                showOverview = false
                vm.finishSessionNow()
            },
            onDismiss = { showOverview = false },
        )
    }

    if (showFontSheet) {
        PracticeFontSheet(
            currentScale = state.fontScale,
            onSelect = { vm.setFontScale(it) },
            onDismiss = { showFontSheet = false },
        )
    }

    citation?.let { c ->
        CitationDetailSheet(citation = c, data = data, onDismiss = { citation = null })
    }
    knowledgePointDetail?.let { kp ->
        KnowledgePointDetailSheet(knowledgePoint = kp, data = data, onDismiss = { knowledgePointDetail = null })
    }
}

@Composable
private fun PracticeFontSheet(
    currentScale: Float,
    onSelect: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ArtTheme.colors
    val options = listOf(0.88f to "小", 1.0f to "标准", 1.16f to "大", 1.32f to "特大")
    val selectedIndex = options.indices.minByOrNull { kotlin.math.abs(options[it].first - currentScale) } ?: 1
    ArtBottomSheet(onDismissRequest = onDismiss) {
        SheetHeader(title = "刷题字号", subtitle = "实时应用到题干、选项与解析正文，并自动保存")
        GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 4.dp, padding = PaddingValues(16.dp)) {
            Text("预览", style = ArtType.Caption1Medium, color = colors.labelSecondary)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "《林泉高致》提出“三远法”：高远、深远、平远。",
                style = ArtType.Title3.copy(
                    fontSize = (20f * currentScale).sp,
                    lineHeight = (29f * currentScale).sp,
                ),
                color = colors.labelPrimary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "郭熙是北宋神宗朝画院重要山水画家，其子郭思整理其画论为《林泉高致》。",
                style = ArtType.Subheadline.copy(
                    fontSize = (15f * currentScale).sp,
                    lineHeight = (22f * currentScale).sp,
                ),
                color = colors.labelSecondary,
            )
        }
        Spacer(Modifier.height(16.dp))
        com.arthistoryquiz.app.ui.components.SegmentedControl(
            items = options.map { it.second },
            selectedIndex = selectedIndex,
            onSelect = { onSelect(options[it].first) },
        )
        Spacer(Modifier.height(18.dp))
        ArtButton(
            text = "完成",
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
            style = ArtButtonStyle.PRIMARY,
            size = ButtonSize.LARGE,
        )
    }
}

@Composable
private fun PracticeOverviewSheet(
    state: PracticeUiState,
    onJump: (Int) -> Unit,
    onFinishNow: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ArtTheme.colors
    val items = state.itemStates
    val answered = items.values.count { it.status == ItemStatus.ANSWERED || (it.status == ItemStatus.DRAFT && it.selected.isNotEmpty()) }
    val skipped = items.values.count { it.status == ItemStatus.SKIPPED }
    val remaining = (state.total - answered - skipped).coerceAtLeast(0)
    val subtitle = when (state.answerMode) {
        AnswerMode.DEFERRED -> "已答 $answered · 未答 $remaining · 跳过 $skipped（交卷前不显示对错）"
        AnswerMode.RECITE -> "共 ${state.total} 题 · 点击题号跳转，答案与解析直接可见"
        AnswerMode.IMMEDIATE -> "已答 $answered · 未答 $remaining · 跳过 $skipped"
    } + if (state.endless) " · 无尽模式" else ""
    val cells = remember(state.questions, state.itemStates, state.currentIndex, state.answerMode) {
        val counts = mutableMapOf<QuestionType, Int>()
        state.questions.mapIndexed { index, question ->
            val ordinal = (counts[question.type] ?: 0) + 1
            counts[question.type] = ordinal
            val item = items[index]
            val isCurrent = index == state.currentIndex
            val (background, foreground) = overviewCellColors(colors, state.answerMode, item, isCurrent)
            QuestionOverviewCell(
                targetIndex = index,
                question = question,
                typeOrdinal = ordinal,
                background = background,
                foreground = foreground,
                isCurrent = isCurrent,
            )
        }
    }
    QuestionOverviewSheet(
        subtitle = subtitle,
        cells = cells,
        onJump = onJump,
        onDismiss = onDismiss,
        legend = {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                when (state.answerMode) {
                    AnswerMode.IMMEDIATE -> {
                        LegendDot(colors.green, "答对")
                        LegendDot(colors.red, "答错")
                        if (state.questions.any { !it.type.isObjective }) {
                            LegendDot(colors.accent, "已看解析")
                        }
                        LegendDot(colors.orange, "跳过")
                        LegendDot(colors.labelTertiary, "未做")
                    }
                    AnswerMode.DEFERRED -> {
                        LegendDot(colors.accent, "已答")
                        LegendDot(colors.orange, "跳过")
                        LegendDot(colors.labelTertiary, "未做")
                    }
                    AnswerMode.RECITE -> {
                        LegendDot(colors.accent, "当前")
                        LegendDot(colors.labelTertiary, "其余题目")
                    }
                }
            }
        },
        footer = {
            when {
                state.answerMode == AnswerMode.DEFERRED -> {
                    ArtButton(
                        text = "交卷并查看结果",
                        onClick = onFinishNow,
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.Rounded.DoneAll,
                        style = ArtButtonStyle.PRIMARY,
                        size = ButtonSize.LARGE,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "未作答或跳过的题目将按未答处理，不计入答对数。",
                        style = ArtType.Caption1,
                        color = colors.labelTertiary,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                }
                state.endless || state.answerMode == AnswerMode.RECITE -> {
                    ArtButton(
                        text = if (state.answerMode == AnswerMode.RECITE) "完成背题" else "结束本次练习并查看结果",
                        onClick = onFinishNow,
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.Rounded.DoneAll,
                        style = ArtButtonStyle.PRIMARY,
                        size = ButtonSize.LARGE,
                    )
                }
                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ArtButton(
                            text = "结束本次练习并查看结果",
                            onClick = onFinishNow,
                            modifier = Modifier.fillMaxWidth(),
                            icon = Icons.Rounded.DoneAll,
                            style = ArtButtonStyle.PRIMARY,
                            size = ButtonSize.LARGE,
                        )
                        ArtButton(
                            text = "继续答题",
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth(),
                            style = ArtButtonStyle.GLASS,
                            size = ButtonSize.MEDIUM,
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, style = ArtType.Caption1, color = ArtTheme.colors.labelSecondary)
    }
}

private fun overviewCellColors(colors: ArtColors, mode: AnswerMode, item: SessionItem?, isCurrent: Boolean): Pair<Color, Color> {
    if (isCurrent) return colors.accent.copy(alpha = 0.16f) to colors.accent
    return when (mode) {
        AnswerMode.RECITE -> colors.fillQuaternary to colors.labelSecondary
        AnswerMode.DEFERRED -> when (item?.status) {
            ItemStatus.DRAFT -> if (item.selected.isNotEmpty()) colors.accent.copy(alpha = 0.16f) to colors.accent else colors.fillQuaternary to colors.labelSecondary
            ItemStatus.ANSWERED -> colors.accent.copy(alpha = 0.16f) to colors.accent
            ItemStatus.SKIPPED -> colors.orange.copy(alpha = 0.16f) to colors.orange
            else -> colors.fillQuaternary to colors.labelSecondary
        }
        AnswerMode.IMMEDIATE -> when {
            item?.status == ItemStatus.ANSWERED && item.isCorrect == true -> colors.green.copy(alpha = 0.16f) to colors.green
            item?.status == ItemStatus.ANSWERED && item.isCorrect == false -> colors.red.copy(alpha = 0.16f) to colors.red
            item?.status == ItemStatus.ANSWERED -> colors.accent.copy(alpha = 0.16f) to colors.accent
            item?.status == ItemStatus.SKIPPED -> colors.orange.copy(alpha = 0.16f) to colors.orange
            else -> colors.fillQuaternary to colors.labelSecondary
        }
    }
}

@Composable
internal fun OptionCard(
    index: Int,
    text: String,
    selected: Boolean,
    submitted: Boolean,
    correct: Boolean,
    dimmed: Boolean,
    enabled: Boolean,
    multiSelect: Boolean,
    fontScale: Float,
    onClick: () -> Unit,
) {
    val colors = ArtTheme.colors
    val shape = RoundedCornerShape(22.dp)
    val wrongChosen = submitted && selected && !correct
    val right = submitted && correct && selected
    val missedCorrect = submitted && correct && !selected && multiSelect
    val yellowInk = if (colors.dark) colors.yellow else Color(0xFF8A6500)

    val background by animateColorAsState(
        targetValue = when {
            right -> colors.green.copy(alpha = if (colors.dark) 0.18f else 0.12f)
            wrongChosen -> colors.red.copy(alpha = if (colors.dark) 0.18f else 0.11f)
            missedCorrect -> colors.yellow.copy(alpha = if (colors.dark) 0.22f else 0.18f)
            selected -> colors.accent.copy(alpha = if (colors.dark) 0.2f else 0.1f)
            else -> colors.glassFillTop.copy(alpha = colors.glassFillTop.alpha * 0.72f)
        },
        animationSpec = tween(200),
        label = "optionBg",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            right -> colors.green.copy(alpha = 0.72f)
            wrongChosen -> colors.red.copy(alpha = 0.72f)
            missedCorrect -> colors.yellow.copy(alpha = 0.9f)
            selected -> colors.accent.copy(alpha = 0.8f)
            else -> colors.separator
        },
        animationSpec = tween(200),
        label = "optionBorder",
    )
    val badgeColor by animateColorAsState(
        targetValue = when {
            right -> colors.green
            wrongChosen -> colors.red
            missedCorrect -> colors.yellow
            selected -> colors.accent
            else -> colors.fillSecondary
        },
        animationSpec = tween(200),
        label = "optionBadge",
    )
    val interaction = remember { MutableInteractionSource() }
    val letter = ('A' + index).toString()
    val emphasized = selected || right || wrongChosen || missedCorrect
    val badgeSize = (30f + (fontScale - 1f) * 8f).coerceIn(28f, 36f).dp
    val textSize = (16f * fontScale).coerceIn(14f, 22f).sp
    val lineHeight = (23f * fontScale).coerceIn(20f, 31f).sp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (dimmed) 0.6f else 1f)
            .pressScale(interaction, enabled, 0.985f)
            .clip(shape)
            .background(background)
            .border(if (emphasized) 1.5.dp else 1.dp, borderColor, shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .heightIn(min = 58.dp)
            .padding(horizontal = 13.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(badgeSize)
                .clip(CircleShape)
                .background(badgeColor),
            contentAlignment = Alignment.Center,
        ) {
            when {
                right -> Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                wrongChosen -> Icon(Icons.Rounded.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                missedCorrect -> Text(
                    text = letter,
                    style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.Bold),
                    color = yellowInk,
                )
                selected && multiSelect -> Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                selected -> Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                else -> Text(
                    text = letter,
                    style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.Bold),
                    color = colors.labelSecondary,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = text,
            style = ArtType.Body.copy(fontSize = textSize, lineHeight = lineHeight),
            color = if (dimmed) colors.labelSecondary else colors.labelPrimary,
            modifier = Modifier.weight(1f),
        )
        if (right) {
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Rounded.CheckCircle, contentDescription = "正确答案", tint = colors.green, modifier = Modifier.size(20.dp))
        } else if (missedCorrect) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = "漏选",
                style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold),
                color = yellowInk,
            )
        } else if (wrongChosen) {
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Rounded.Cancel, contentDescription = "回答错误", tint = colors.red, modifier = Modifier.size(20.dp))
        }
    }
}

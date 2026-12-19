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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arthistoryquiz.app.AppContainer
import com.arthistoryquiz.app.data.model.AnswerMode
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.Citation
import com.arthistoryquiz.app.data.model.ItemStatus
import com.arthistoryquiz.app.data.model.KnowledgePoint
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionImage
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.data.model.SessionItem
import com.arthistoryquiz.app.ui.components.ArtAlertDialog
import com.arthistoryquiz.app.ui.components.ArtBottomSheet
import com.arthistoryquiz.app.ui.components.ArtButton
import com.arthistoryquiz.app.ui.components.ArtButtonStyle
import com.arthistoryquiz.app.ui.components.ArtIconButton
import com.arthistoryquiz.app.ui.components.ArtworkImage
import com.arthistoryquiz.app.ui.components.ArtworkLightbox
import com.arthistoryquiz.app.ui.components.SystemBackground
import com.arthistoryquiz.app.ui.components.CitationDetailSheet
import com.arthistoryquiz.app.ui.components.EmptyState
import com.arthistoryquiz.app.ui.components.ExplanationSection
import com.arthistoryquiz.app.ui.components.glassSurface
import com.arthistoryquiz.app.ui.components.GlassCard
import com.arthistoryquiz.app.ui.components.LinearProgressBar
import com.arthistoryquiz.app.ui.components.KnowledgePointDetailSheet
import com.arthistoryquiz.app.ui.components.LoadingState
import com.arthistoryquiz.app.ui.components.PillTag
import com.arthistoryquiz.app.ui.components.QuestionMetaTags
import com.arthistoryquiz.app.ui.components.SheetHeader
import com.arthistoryquiz.app.ui.components.navigationBarBottomPadding
import com.arthistoryquiz.app.ui.components.performAnswerHaptic
import com.arthistoryquiz.app.ui.components.pressScale
import com.arthistoryquiz.app.ui.components.statusBarTopPadding
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import com.arthistoryquiz.app.ui.theme.ButtonSize
import kotlinx.coroutines.delay

fun modeLabel(mode: String): String = when (mode.uppercase()) {
    "EXAM" -> "考试专项"
    "BOOK" -> "整书练习"
    "UNIT" -> "章节练习"
    "MODULE" -> "同模块联刷"
    "RANDOM" -> "随机组卷"
    "WRONG" -> "错题重做"
    "FAVORITES" -> "收藏练习"
    "DAILY" -> "每日一题"
    "REVIEW" -> "错题重练"
    "CUSTOM" -> "自定义组卷"
    else -> "练习"
}

private fun formatElapsed(totalSeconds: Long): String {
    val seconds = totalSeconds.coerceAtLeast(0L)
    val minutesPart = seconds / 60L
    val secondsPart = seconds % 60L
    return "%02d:%02d".format(minutesPart, secondsPart)
}

@Composable
private fun AdaptiveQuestionArtwork(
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
    val view = LocalView.current
    val currentHaptics by rememberUpdatedState(hapticsEnabled)
    val updatedOnOpenResult by rememberUpdatedState(onOpenResult)
    val updatedOnClose by rememberUpdatedState(onClose)

    var showExitDialog by remember { mutableStateOf(false) }
    var showOverview by remember { mutableStateOf(false) }
    var showFontSheet by remember { mutableStateOf(false) }
    var lightboxImage by remember { mutableStateOf<QuestionImage?>(null) }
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
    BackHandler(enabled = !state.loading && !showOverview && !showFontSheet && citation == null && knowledgePointDetail == null && lightboxImage == null) {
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
            else -> {
                val question = state.currentQuestion!!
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
                                text = state.sessionTitle.ifBlank { modeLabel(state.mode) },
                                style = ArtType.Headline.copy(fontSize = 16.sp),
                                color = ArtTheme.colors.labelPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = buildString {
                                    append("第 ${state.currentIndex + 1} / ${state.total} 题")
                                    if (state.endless) append(" · 无尽")
                                    val bookTitle = data.bookById(question.bookId)?.title
                                    if (!bookTitle.isNullOrBlank()) append(" · 《$bookTitle》")
                                },
                                style = ArtType.Caption1,
                                color = ArtTheme.colors.labelSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            ArtIconButton(
                                icon = if (state.favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = if (state.favorite) "取消收藏" else "收藏本题",
                                onClick = { vm.toggleFavorite() },
                                style = ArtButtonStyle.TINTED,
                                size = 38.dp,
                                iconSize = 18.dp,
                                tint = if (state.favorite) ArtTheme.colors.orange else ArtTheme.colors.labelSecondary,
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

                    // Progress + timer row
                    Column(modifier = Modifier.padding(horizontal = 20.dp).padding(top = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                modifier = Modifier
                                    .clip(ArtShapes.pill)
                                    .background(ArtTheme.colors.labelPrimary.copy(alpha = 0.06f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Timer, contentDescription = null, tint = ArtTheme.colors.labelSecondary, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "用时 ${formatElapsed(state.elapsedSeconds)}",
                                    style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold),
                                    color = ArtTheme.colors.labelSecondary,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            val remaining = state.remainingSeconds
                            if (remaining != null && state.answerMode != AnswerMode.RECITE) {
                                val expired = state.timerExpired
                                val timerColor = when {
                                    expired -> ArtTheme.colors.red
                                    remaining <= 5 -> ArtTheme.colors.orange
                                    else -> ArtTheme.colors.labelSecondary
                                }
                                Row(
                                    modifier = Modifier
                                        .clip(ArtShapes.pill)
                                        .background(timerColor.copy(alpha = if (expired) 0.14f else 0.08f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.Timer, contentDescription = null, tint = timerColor, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (expired) "已超时" else "${remaining}s",
                                        style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold),
                                        color = timerColor,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                text = when (state.answerMode) {
                                    AnswerMode.DEFERRED -> "已答 ${state.doneCount} / ${state.total}"
                                    else -> "已完成 ${state.doneCount} / ${state.total}"
                                },
                                style = ArtType.Caption1Medium,
                                color = ArtTheme.colors.labelSecondary,
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = when (state.answerMode) {
                                    AnswerMode.IMMEDIATE -> "答对 ${state.correctCount} 题"
                                    AnswerMode.DEFERRED -> "交卷后统一判分"
                                    AnswerMode.RECITE -> "背题模式"
                                },
                                style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold),
                                color = ArtTheme.colors.accent,
                            )
                        }
                        Spacer(Modifier.height(7.dp))
                        if (state.endless) {
                            LinearProgressBar(progress = state.progress, height = 6.dp)
                        } else {
                            LinearProgressBar(progress = state.progress, height = 6.dp)
                        }
                    }

                    // Scrollable question area
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(scrollState)
                            .padding(horizontal = 20.dp)
                            .padding(top = 14.dp, bottom = 18.dp),
                    ) {
                        AnimatedContent(
                            targetState = question,
                            contentKey = { it.uid },
                            transitionSpec = {
                                (fadeIn(tween(260)) + slideInHorizontally(tween(320)) { it / 5 }) togetherWith
                                    (fadeOut(tween(180)) + slideOutHorizontally(tween(240)) { -it / 6 })
                            },
                            label = "questionTransition",
                        ) { q ->
                            Column(modifier = Modifier.fillMaxWidth()) {
                                QuestionMetaTags(question = q, data = data, showUnit = true)
                                Spacer(Modifier.height(12.dp))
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
                                        onOpen = { lightboxImage = image },
                                    )
                                    AnimatedVisibility(
                                        visible = state.showCaption,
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
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    state.displayOptions.forEachIndexed { index, option ->
                                        val revealed = state.revealAnswer
                                        val isCorrectOption = option.id in q.answer
                                        val chosen = option.id in state.selected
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
                                when (state.answerMode) {
                                    AnswerMode.IMMEDIATE -> if (q.type == QuestionType.MULTIPLE && !state.submitted) {
                                        Spacer(Modifier.height(9.dp))
                                        Text(
                                            text = if (state.optionsLocked) "时间已到，答案已锁定，请提交当前答案" else "多选题：选出全部正确选项后提交",
                                            style = ArtType.Caption1,
                                            color = ArtTheme.colors.labelSecondary,
                                            modifier = Modifier.padding(start = 4.dp),
                                        )
                                    } else Unit
                                    AnswerMode.DEFERRED -> {
                                        Spacer(Modifier.height(9.dp))
                                        Text(
                                            text = if (state.optionsLocked) "时间已到，答案已锁定，请提交当前答案"
                                            else if (q.type == QuestionType.MULTIPLE) "多选题：可多次选择，切换题目会自动保存；交卷后统一判分"
                                            else "选择会自动保存，不显示对错；交卷后统一查看答案与解析",
                                            style = ArtType.Caption1,
                                            color = ArtTheme.colors.labelSecondary,
                                            modifier = Modifier.padding(start = 4.dp),
                                        )
                                    }
                                    AnswerMode.RECITE -> Unit
                                }
                                AnimatedVisibility(
                                    visible = state.revealAnswer,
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
                                            if (state.answerMode == AnswerMode.IMMEDIATE) {
                                                val isCorrect = state.isCorrect == true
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
                                                                if (state.isLastQuestion && !state.endless) "已完成全部题目" else "很好，继续保持节奏"
                                                            } else {
                                                                "已收入错题本，之后答对即可移出"
                                                            },
                                                            style = ArtType.Footnote,
                                                            color = ArtTheme.colors.labelSecondary,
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
                                                        Text("背题模式", style = ArtType.Headline, color = ArtTheme.colors.accent)
                                                        Text("直接展示答案与解析，可前后翻阅", style = ArtType.Footnote, color = ArtTheme.colors.labelSecondary)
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
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = 8.dp, bottom = 12.dp)
                            .navigationBarsPadding(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (state.canSkip) {
                            val colors = ArtTheme.colors
                            Row(
                                modifier = Modifier
                                    .widthIn(max = 320.dp)
                                    .glassSurface(ArtShapes.pill, colorTop = colors.orange.copy(alpha = 0.16f), colorBottom = colors.orange.copy(alpha = 0.10f), elevation = 6.dp)
                                    .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Timer, contentDescription = null, tint = colors.orange, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = "已超过 ${state.timerSeconds} 秒未选择，可跳过本题",
                                    style = ArtType.Footnote,
                                    color = colors.labelPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                                ArtButton(
                                    text = "跳过本题",
                                    onClick = { vm.skipCurrent() },
                                    icon = Icons.Rounded.SkipNext,
                                    style = ArtButtonStyle.TINTED,
                                    size = ButtonSize.SMALL,
                                )
                            }
                        }
                        when (state.answerMode) {
                            AnswerMode.IMMEDIATE -> when {
                                state.submitted -> {
                                    ArtButton(
                                        text = if (state.isLastQuestion && !state.endless) "查看结果" else "下一题",
                                        onClick = { vm.next() },
                                        modifier = Modifier.fillMaxWidth(),
                                        icon = if (state.isLastQuestion && !state.endless) Icons.Rounded.DoneAll else Icons.Rounded.ArrowForward,
                                        style = ArtButtonStyle.PRIMARY,
                                        size = ButtonSize.LARGE,
                                    )
                                }
                                state.currentSkipped -> {
                                    ArtButton(
                                        text = "本题已跳过 · 下一题",
                                        onClick = { vm.next() },
                                        modifier = Modifier.fillMaxWidth(),
                                        icon = Icons.Rounded.ArrowForward,
                                        style = ArtButtonStyle.PRIMARY,
                                        size = ButtonSize.LARGE,
                                    )
                                }
                                question.type == QuestionType.MULTIPLE -> {
                                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ArtButton(
                                            text = if (state.selected.isEmpty()) "提交答案" else "提交答案（已选 ${state.selected.size} 项）",
                                            onClick = { vm.submit() },
                                            modifier = Modifier.fillMaxWidth(),
                                            enabled = state.canSubmit,
                                            style = ArtButtonStyle.PRIMARY,
                                            size = ButtonSize.LARGE,
                                        )
                                        if (state.selected.isEmpty() && !state.optionsLocked) {
                                            ArtButton(
                                                text = "下一题（未作答记为跳过）",
                                                onClick = { vm.next() },
                                                modifier = Modifier.fillMaxWidth(),
                                                icon = Icons.Rounded.ArrowForward,
                                                style = ArtButtonStyle.GLASS,
                                                size = ButtonSize.MEDIUM,
                                            )
                                        }
                                    }
                                }
                                else -> {
                                    Text(
                                        text = if (state.optionsLocked) "时间已到，当前题未选择答案" else "点击选项作答，作答后立即显示解析与出处",
                                        style = ArtType.Footnote,
                                        color = ArtTheme.colors.labelSecondary,
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                    )
                                    ArtButton(
                                        text = "下一题（未作答记为跳过）",
                                        onClick = { vm.next() },
                                        modifier = Modifier.fillMaxWidth(),
                                        icon = Icons.Rounded.ArrowForward,
                                        style = ArtButtonStyle.GLASS,
                                        size = ButtonSize.LARGE,
                                    )
                                }
                            }
                            AnswerMode.DEFERRED -> {
                                ArtButton(
                                    text = when {
                                        state.optionsLocked && state.selected.isNotEmpty() -> "提交答案"
                                        state.isLastQuestion && !state.endless -> "交卷并查看结果"
                                        else -> "下一题"
                                    },
                                    onClick = { if (state.optionsLocked && state.selected.isNotEmpty()) vm.submit() else vm.next() },
                                    modifier = Modifier.fillMaxWidth(),
                                    icon = if (state.optionsLocked && state.selected.isNotEmpty()) Icons.Rounded.Check else if (state.isLastQuestion && !state.endless) Icons.Rounded.DoneAll else Icons.Rounded.ArrowForward,
                                    style = ArtButtonStyle.PRIMARY,
                                    size = ButtonSize.LARGE,
                                )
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
                                        text = if (state.isLastQuestion && !state.endless) "完成" else "下一题",
                                        onClick = { vm.next() },
                                        modifier = Modifier.weight(1f),
                                        icon = if (state.isLastQuestion && !state.endless) Icons.Rounded.DoneAll else Icons.Rounded.ArrowForward,
                                        style = ArtButtonStyle.PRIMARY,
                                        size = ButtonSize.LARGE,
                                    )
                                }
                            }
                        }
                    }
                }

                lightboxImage?.let { image ->
                    ArtworkLightbox(
                        bookId = question.bookId,
                        image = image,
                        onDismiss = { lightboxImage = null },
                    )
                }
            }
        }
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
    ArtBottomSheet(onDismissRequest = onDismiss) {
        SheetHeader(title = "题目总览", subtitle = subtitle)
        // Legend
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            when (state.answerMode) {
                AnswerMode.IMMEDIATE -> {
                    LegendDot(colors.green, "答对")
                    LegendDot(colors.red, "答错")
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
        Spacer(Modifier.height(14.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            itemsIndexed(state.questions) { index, question ->
                val item = items[index]
                val isCurrent = index == state.currentIndex
                val (bg, fg) = overviewCellColors(state.answerMode, item, isCurrent)
                val interaction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .pressScale(interaction, pressedScale = 0.93f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(bg)
                        .border(
                            width = if (isCurrent) 2.dp else 1.dp,
                            color = if (isCurrent) colors.accent else colors.separator,
                            shape = RoundedCornerShape(16.dp),
                        )
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Button,
                            onClick = { onJump(index) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${index + 1}",
                            style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (isCurrent) colors.labelPrimary else fg,
                        )
                        if (isCurrent) {
                            Text("当前", style = ArtType.Caption2, color = colors.accent)
                        } else if (state.endless && question.uid.isEmpty()) {
                            Unit
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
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
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, style = ArtType.Caption1, color = ArtTheme.colors.labelSecondary)
    }
}

@Composable
private fun overviewCellColors(mode: AnswerMode, item: SessionItem?, isCurrent: Boolean): Pair<Color, Color> {
    val colors = ArtTheme.colors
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
            item?.status == ItemStatus.ANSWERED -> colors.red.copy(alpha = 0.16f) to colors.red
            item?.status == ItemStatus.SKIPPED -> colors.orange.copy(alpha = 0.16f) to colors.orange
            else -> colors.fillQuaternary to colors.labelSecondary
        }
    }
}

@Composable
private fun OptionCard(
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
    val right = submitted && correct

    val background by animateColorAsState(
        targetValue = when {
            right -> colors.green.copy(alpha = if (colors.dark) 0.18f else 0.12f)
            wrongChosen -> colors.red.copy(alpha = if (colors.dark) 0.18f else 0.11f)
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
            selected -> colors.accent
            else -> colors.fillSecondary
        },
        animationSpec = tween(200),
        label = "optionBadge",
    )
    val interaction = remember { MutableInteractionSource() }
    val letter = ('A' + index).toString()
    val emphasized = selected || right || wrongChosen
    val badgeSize = (30f + (fontScale - 1f) * 8f).coerceIn(28f, 36f).dp
    val textSize = (16f * fontScale).coerceIn(14f, 22f).sp
    val lineHeight = (23f * fontScale).coerceIn(20f, 31f).sp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (dimmed) 0.6f else 1f)
            .pressScale(interaction, enabled, 0.985f)
            .shadow(5.dp, shape, ambientColor = colors.glassShadow, spotColor = colors.glassShadow)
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
        } else if (wrongChosen) {
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Rounded.Cancel, contentDescription = "回答错误", tint = colors.red, modifier = Modifier.size(20.dp))
        }
    }
}

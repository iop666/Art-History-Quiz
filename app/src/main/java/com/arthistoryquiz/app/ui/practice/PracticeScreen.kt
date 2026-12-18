package com.arthistoryquiz.app.ui.practice

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.Citation
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.ui.components.ArtAlertDialog
import com.arthistoryquiz.app.ui.components.ArtButton
import com.arthistoryquiz.app.ui.components.ArtButtonStyle
import com.arthistoryquiz.app.ui.components.ArtIconButton
import com.arthistoryquiz.app.ui.components.ArtworkImage
import com.arthistoryquiz.app.ui.components.ArtworkLightbox
import com.arthistoryquiz.app.ui.components.AuroraBackground
import com.arthistoryquiz.app.ui.components.CitationDetailSheet
import com.arthistoryquiz.app.ui.components.EmptyState
import com.arthistoryquiz.app.ui.components.ExplanationSection
import com.arthistoryquiz.app.ui.components.GlassCard
import com.arthistoryquiz.app.ui.components.LinearProgressBar
import com.arthistoryquiz.app.ui.components.LoadingState
import com.arthistoryquiz.app.ui.components.QuestionMetaTags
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
    else -> "练习"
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
    var lightbox by remember { mutableStateOf(false) }
    var citation by remember { mutableStateOf<Citation?>(null) }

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
        if (state.answeredCount > 0 || state.submitted) showExitDialog = true else vm.exit()
    }
    BackHandler(enabled = !state.loading) {
        if (showExitDialog) showExitDialog = false else requestExit()
    }

    AuroraBackground {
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
                val scrollState = rememberScrollState()
                val explanationBringIntoView = remember { BringIntoViewRequester() }
                LaunchedEffect(state.currentIndex) {
                    scrollState.scrollTo(0)
                }
                LaunchedEffect(state.submitted) {
                    if (state.submitted) {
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
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ArtIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "退出练习",
                            onClick = requestExit,
                            style = ArtButtonStyle.GLASS,
                            size = 42.dp,
                        )
                        Spacer(Modifier.width(11.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.sessionTitle.ifBlank { modeLabel(state.mode) },
                                style = ArtType.Headline,
                                color = ArtTheme.colors.labelPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = buildString {
                                    append("第 ${state.currentIndex + 1} / ${state.total} 题")
                                    val bookTitle = data.bookById(question.bookId)?.title
                                    if (!bookTitle.isNullOrBlank()) append(" · 《$bookTitle》")
                                    else if (state.sessionSubtitle.isNotBlank()) append(" · ${state.sessionSubtitle}")
                                },
                                style = ArtType.Caption1,
                                color = ArtTheme.colors.labelSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        ArtIconButton(
                            icon = if (state.favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = if (state.favorite) "取消收藏" else "收藏本题",
                            onClick = { vm.toggleFavorite() },
                            style = ArtButtonStyle.TINTED,
                            size = 42.dp,
                            tint = if (state.favorite) ArtTheme.colors.orange else ArtTheme.colors.labelSecondary,
                        )
                    }

                    // Progress
                    Column(modifier = Modifier.padding(horizontal = 20.dp).padding(top = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "已完成 ${state.answeredCount} / ${state.total}",
                                style = ArtType.Caption1Medium,
                                color = ArtTheme.colors.labelSecondary,
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = "答对 ${state.correctCount} 题",
                                style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold),
                                color = ArtTheme.colors.accent,
                            )
                        }
                        Spacer(Modifier.height(7.dp))
                        LinearProgressBar(progress = state.progress, height = 6.dp)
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
                                    style = ArtType.Title3.copy(lineHeight = 30.sp),
                                    color = ArtTheme.colors.labelPrimary,
                                )
                                q.image?.let { image ->
                                    Spacer(Modifier.height(14.dp))
                                    ArtworkImage(
                                        bookId = q.bookId,
                                        image = image,
                                        modifier = Modifier.fillMaxWidth().aspectRatio(1.42f),
                                        onClick = { lightbox = true },
                                    )
                                    if (image.caption.isNotBlank()) {
                                        Spacer(Modifier.height(7.dp))
                                        Text(
                                            text = image.caption,
                                            style = ArtType.Caption1,
                                            color = ArtTheme.colors.labelSecondary,
                                        )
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
                                Spacer(Modifier.height(16.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    state.displayOptions.forEachIndexed { index, option ->
                                        val submitted = state.submitted
                                        val isCorrectOption = option.id in q.answer
                                        val chosen = option.id in state.selected
                                        OptionCard(
                                            index = index,
                                            text = option.text,
                                            selected = chosen,
                                            submitted = submitted,
                                            correct = isCorrectOption,
                                            dimmed = submitted && !isCorrectOption && !chosen,
                                            enabled = !submitted,
                                            multiSelect = q.type == QuestionType.MULTIPLE,
                                            onClick = { vm.toggleOption(option.id) },
                                        )
                                    }
                                }
                                if (q.type == QuestionType.MULTIPLE && !state.submitted) {
                                    Spacer(Modifier.height(9.dp))
                                    Text(
                                        text = "多选题：选出全部正确选项后提交",
                                        style = ArtType.Caption1,
                                        color = ArtTheme.colors.labelSecondary,
                                        modifier = Modifier.padding(start = 4.dp),
                                    )
                                }
                                AnimatedVisibility(
                                    visible = state.submitted,
                                    enter = fadeIn(tween(280)) + expandVertically(tween(320)),
                                    exit = fadeOut(tween(150)) + shrinkVertically(tween(200)),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .bringIntoViewRequester(explanationBringIntoView),
                                    ) {
                                        Spacer(Modifier.height(18.dp))
                                        val isCorrect = state.isCorrect == true
                                        GlassCard(
                                            modifier = Modifier.fillMaxWidth(),
                                            elevation = 12.dp,
                                            padding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                                        ) {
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
                                                            if (state.isLastQuestion) "已完成全部题目" else "很好，继续保持节奏"
                                                        } else {
                                                            "已收入错题本，之后答对即可移出"
                                                        },
                                                        style = ArtType.Footnote,
                                                        color = ArtTheme.colors.labelSecondary,
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.height(14.dp))
                                            Box(modifier = Modifier.fillMaxWidth().height(0.6.dp).background(ArtTheme.colors.separator))
                                            Spacer(Modifier.height(14.dp))
                                            ExplanationSection(
                                                question = q,
                                                data = data,
                                                onCitationClick = { citation = it },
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
                    ) {
                        when {
                            state.submitted -> {
                                ArtButton(
                                    text = if (state.isLastQuestion) "查看结果" else "下一题",
                                    onClick = { vm.next() },
                                    modifier = Modifier.fillMaxWidth(),
                                    icon = if (state.isLastQuestion) Icons.Rounded.DoneAll else Icons.Rounded.ArrowForward,
                                    style = ArtButtonStyle.PRIMARY,
                                    size = ButtonSize.LARGE,
                                )
                            }
                            question.type == QuestionType.MULTIPLE -> {
                                ArtButton(
                                    text = if (state.selected.isEmpty()) "提交答案" else "提交答案（已选 ${state.selected.size} 项）",
                                    onClick = { vm.submit() },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = state.canSubmit,
                                    style = ArtButtonStyle.PRIMARY,
                                    size = ButtonSize.LARGE,
                                )
                            }
                            else -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .glassSurfaceHint()
                                        .padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Rounded.TouchApp,
                                            contentDescription = null,
                                            tint = ArtTheme.colors.labelSecondary,
                                            modifier = Modifier.size(17.dp),
                                        )
                                        Spacer(Modifier.width(7.dp))
                                        Text(
                                            text = "点击选项作答，作答后立即显示解析与出处",
                                            style = ArtType.Footnote,
                                            color = ArtTheme.colors.labelSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (lightbox && question.image != null) {
                    ArtworkLightbox(
                        bookId = question.bookId,
                        image = question.image,
                        onDismiss = { lightbox = false },
                    )
                }
            }
        }
    }

    if (showExitDialog) {
        ArtAlertDialog(
            title = "退出本次练习？",
            message = "已完成 ${state.answeredCount} / ${state.total} 题。本次进度会保留，可在首页“继续上次练习”中接着刷题。",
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

    citation?.let { c ->
        CitationDetailSheet(citation = c, data = data, onDismiss = { citation = null })
    }
}

@Composable
private fun Modifier.glassSurfaceHint(): Modifier {
    val colors = ArtTheme.colors
    return this
        .clip(ArtShapes.pill)
        .background(colors.fillQuaternary)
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
                .size(30.dp)
                .clip(CircleShape)
                .background(badgeColor),
            contentAlignment = Alignment.Center,
        ) {
            when {
                right -> Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                wrongChosen -> Icon(Icons.Rounded.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                selected && multiSelect -> Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                else -> Text(
                    text = letter,
                    style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.Bold),
                    color = if (selected) Color.White else colors.labelSecondary,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = text,
            style = ArtType.Body.copy(fontSize = 16.sp, lineHeight = 23.sp),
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

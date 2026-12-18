package com.arthistoryquiz.app.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Work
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.ExamType
import com.arthistoryquiz.app.data.model.PracticeScope
import com.arthistoryquiz.app.data.model.PracticeSession
import com.arthistoryquiz.app.data.model.ScopeKind
import com.arthistoryquiz.app.data.model.UserSettings
import com.arthistoryquiz.app.domain.PracticePlanner
import com.arthistoryquiz.app.domain.StatsCalculator
import com.arthistoryquiz.app.ui.components.ArtButton
import com.arthistoryquiz.app.ui.components.ArtButtonStyle
import com.arthistoryquiz.app.ui.components.ArtworkImage
import com.arthistoryquiz.app.ui.components.AuroraBackground
import com.arthistoryquiz.app.ui.components.BookCoverArt
import com.arthistoryquiz.app.ui.components.GlassCard
import com.arthistoryquiz.app.ui.components.GlassDivider
import com.arthistoryquiz.app.ui.components.GlassListRow
import com.arthistoryquiz.app.ui.components.IconTile
import com.arthistoryquiz.app.ui.components.LargeHeader
import com.arthistoryquiz.app.ui.components.LinearProgressBar
import com.arthistoryquiz.app.ui.components.MasteryRing
import com.arthistoryquiz.app.ui.components.PillTag
import com.arthistoryquiz.app.ui.components.PracticeSetupSheet
import com.arthistoryquiz.app.ui.components.SectionHeader
import com.arthistoryquiz.app.ui.components.shortUnitTitle
import com.arthistoryquiz.app.ui.components.statusBarTopPadding
import com.arthistoryquiz.app.ui.components.navigationBarBottomPadding
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import com.arthistoryquiz.app.ui.theme.ButtonSize
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    data: BankData,
    settings: UserSettings,
    onStartPractice: (PracticeScope, Int?, Boolean) -> Unit,
    onResumePractice: (String) -> Unit,
    onOpenBook: (String) -> Unit,
    onOpenLibrary: (Int) -> Unit,
    onOpenRecords: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val colors = ArtTheme.colors
    val today = LocalDate.now()
    val stats = remember(data.progress, data.attempts, data.favorites, data.questions, today) {
        StatsCalculator.compute(data, today)
    }
    val activeSession = data.activeSession
    val dailyQuestion = remember(data.questions, today) { PracticePlanner.dailyQuestion(data, today) }
    val dailyDone = remember(data.attempts, today) {
        data.attempts.any {
            it.mode == ScopeKind.DAILY.name &&
                Instant.ofEpochMilli(it.answeredAt).atZone(ZoneId.systemDefault()).toLocalDate() == today
        }
    }
    var setupScope by remember { mutableStateOf<PracticeScope?>(null) }

    AuroraBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = statusBarTopPadding() + 14.dp,
                bottom = navigationBarBottomPadding() + 104.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            item {
                LargeHeader(
                    eyebrow = "ART HISTORY QUIZ",
                    title = "艺术史刷题",
                    subtitle = "以图证史 · 以书为据",
                    trailing = {
                        Row(
                            modifier = Modifier
                                .glassSurfaceCapsule()
                                .padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = colors.orange,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "${stats.streakDays} 天",
                                style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.labelPrimary,
                            )
                        }
                    },
                )
            }

            item { Spacer(Modifier.height(18.dp)) }

            item {
                if (activeSession != null) {
                    ResumeHero(
                        session = activeSession,
                        onResume = { onResumePractice(activeSession.id) },
                    )
                } else {
                    GoalHero(
                        goal = settings.dailyGoal,
                        todayCount = stats.todayCount,
                        onStart = {
                            if (data.questions.isEmpty()) {
                                onMessage("题库暂时为空，请先导入书目包")
                            } else {
                                onStartPractice(
                                    PracticeScope(
                                        kind = ScopeKind.RANDOM,
                                        title = "随机练习",
                                        subtitle = "从全部题库随机抽题",
                                    ),
                                    10,
                                    true,
                                )
                            }
                        },
                    )
                }
            }

            item { Spacer(Modifier.height(14.dp)) }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickActionCard(
                            title = "随机练习",
                            subtitle = "全库随机抽题",
                            icon = Icons.Rounded.Shuffle,
                            color = colors.accent,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                setupScope = PracticeScope(
                                    kind = ScopeKind.RANDOM,
                                    title = "随机练习",
                                    subtitle = "从全部题库随机抽题",
                                )
                            },
                        )
                        QuickActionCard(
                            title = "错题重做",
                            subtitle = "${stats.wrongCount} 题待巩固",
                            icon = Icons.Rounded.Replay,
                            color = colors.red,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (stats.wrongCount == 0) onMessage("暂无错题，继续保持！") else setupScope = PracticeScope(
                                    kind = ScopeKind.WRONG,
                                    title = "错题重做",
                                    subtitle = "重做最近一次答错的题目",
                                )
                            },
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickActionCard(
                            title = "收藏练习",
                            subtitle = "${stats.favoriteCount} 题已收藏",
                            icon = Icons.Rounded.Bookmark,
                            color = colors.orange,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (stats.favoriteCount == 0) onMessage("还没有收藏题目，可在答题页点星标收藏") else setupScope = PracticeScope(
                                    kind = ScopeKind.FAVORITES,
                                    title = "收藏练习",
                                    subtitle = "集中练习已收藏的题目",
                                )
                            },
                        )
                        QuickActionCard(
                            title = "学习统计",
                            subtitle = "正确率 ${(stats.accuracy * 100).roundToInt()}%",
                            icon = Icons.Rounded.BarChart,
                            color = colors.green,
                            modifier = Modifier.weight(1f),
                            onClick = onOpenRecords,
                        )
                    }
                }
            }

            if (dailyQuestion != null) {
                item { Spacer(Modifier.height(26.dp)) }
                item {
                    SectionHeader(title = "每日一题", subtitle = "每天一道精选作品题，以图证史")
                }
                item { Spacer(Modifier.height(10.dp)) }
                item {
                    DailyQuestionCard(
                        data = data,
                        questionUid = dailyQuestion.uid,
                        done = dailyDone,
                        onClick = {
                            onStartPractice(
                                PracticeScope(
                                    kind = ScopeKind.DAILY,
                                    title = "每日一题 · ${today.monthValue}月${today.dayOfMonth}日",
                                    subtitle = "每天一道精选作品题",
                                ),
                                1,
                                false,
                            )
                        },
                    )
                }
            }

            item { Spacer(Modifier.height(26.dp)) }
            item {
                SectionHeader(
                    title = "按考试刷题",
                    subtitle = "同一题库，按目标考试筛选",
                    actionText = "全部题库",
                    onAction = { onOpenLibrary(0) },
                )
            }
            item { Spacer(Modifier.height(10.dp)) }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ExamType.entries.forEach { exam ->
                        val tone = examTone(exam)
                        val count = data.questions.count { exam in it.examTypes }
                        GlassCard(
                            onClick = {
                                setupScope = PracticeScope(
                                    kind = ScopeKind.EXAM,
                                    id = exam.key,
                                    title = exam.label,
                                    subtitle = "${exam.shortLabel}专项 · 共 $count 题",
                                )
                            },
                            modifier = Modifier.width(148.dp),
                            shape = ArtShapes.cardSmall,
                            elevation = 10.dp,
                            padding = PaddingValues(14.dp),
                        ) {
                            IconTile(color = tone, size = 36.dp, shape = RoundedCornerShape(12.dp)) {
                                Icon(examIcon(exam), contentDescription = null, tint = tone, modifier = Modifier.size(19.dp))
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = exam.label,
                                style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.labelPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text("$count 道题", style = ArtType.Caption1Medium, color = colors.labelSecondary)
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(26.dp)) }
            item {
                SectionHeader(
                    title = "书目进度",
                    subtitle = "默认书目与导入书目",
                    actionText = "管理书目",
                    onAction = { onOpenLibrary(1) },
                )
            }
            item { Spacer(Modifier.height(10.dp)) }
            item {
                if (data.books.isEmpty()) {
                    GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 10.dp) {
                        Text(
                            "暂无书目。前往「设置 → 导入 GitHub 书目包」添加你的第一本书。",
                            style = ArtType.Subheadline,
                            color = colors.labelSecondary,
                        )
                    }
                } else {
                    GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 12.dp, padding = PaddingValues(0.dp)) {
                        data.books.take(4).forEachIndexed { index, book ->
                            val qs = data.questionsOfBook(book.id)
                            val answered = qs.count { data.progress[it.uid]?.attempts ?: 0 > 0 }
                            val percent = if (qs.isEmpty()) 0 else (answered * 100f / qs.size).roundToInt()
                            if (index > 0) GlassDivider(inset = 70.dp)
                            GlassListRow(
                                title = book.title,
                                subtitle = "${data.unitsOfBook(book.id).size} 个单元 · ${qs.size} 道题",
                                leading = {
                                    BookCoverArt(
                                        book = book,
                                        modifier = Modifier.width(42.dp).height(54.dp),
                                        cornerRadius = 12.dp,
                                        compact = true,
                                    )
                                },
                                detail = if (answered == 0) "未开始" else "$percent%",
                                showChevron = true,
                                onClick = { onOpenBook(book.id) },
                            )
                        }
                    }
                }
            }
        }
    }

    setupScope?.let { scope ->
        PracticeSetupSheet(
            scope = scope,
            data = data,
            onDismiss = { setupScope = null },
            onStart = { count, shuffle ->
                setupScope = null
                onStartPractice(scope, count, shuffle)
            },
            onBlockedMessage = onMessage,
        )
    }
}

@Composable
private fun Modifier.glassSurfaceCapsule(): Modifier {
    val colors = ArtTheme.colors
    return this
        .shadow(6.dp, ArtShapes.pill, ambientColor = colors.glassShadow, spotColor = colors.glassShadow)
        .clip(ArtShapes.pill)
        .background(colors.glassFillTop.copy(alpha = colors.glassFillTop.alpha * 0.85f))
        .border(1.dp, colors.glassStrokeTop.copy(alpha = 0.7f), ArtShapes.pill)
}

private fun examIcon(exam: ExamType): ImageVector = when (exam) {
    ExamType.DAILY -> Icons.Rounded.LocalFireDepartment
    ExamType.POSTGRADUATE -> Icons.Rounded.School
    ExamType.TEACHER_QUALIFICATION -> Icons.Rounded.Verified
    ExamType.TEACHER_RECRUITMENT -> Icons.Rounded.Work
}

@Composable
private fun examTone(exam: ExamType): Color {
    val colors = ArtTheme.colors
    return when (exam) {
        ExamType.DAILY -> colors.accent
        ExamType.POSTGRADUATE -> colors.indigo
        ExamType.TEACHER_QUALIFICATION -> colors.green
        ExamType.TEACHER_RECRUITMENT -> colors.orange
    }
}

@Composable
private fun GoalHero(
    goal: Int,
    todayCount: Int,
    onStart: () -> Unit,
) {
    val colors = ArtTheme.colors
    val fraction = (todayCount.toFloat() / goal.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val shape = RoundedCornerShape(32.dp)
    val tertiary = lerp(colors.accent, Color(0xFF6B46E8), 0.42f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(22.dp, shape, ambientColor = colors.accent.copy(alpha = 0.38f), spotColor = colors.accent.copy(alpha = 0.38f))
            .clip(shape)
            .background(Brush.linearGradient(listOf(colors.accentStrong, colors.accent, tertiary)))
            .border(
                1.dp,
                Brush.linearGradient(listOf(Color.White.copy(alpha = 0.5f), Color.White.copy(alpha = 0.06f))),
                shape,
            ),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(color = Color.White.copy(alpha = 0.08f), radius = size.width * 0.38f, center = Offset(size.width * 0.96f, -size.height * 0.08f))
            drawCircle(color = Color.White.copy(alpha = 0.06f), radius = size.width * 0.24f, center = Offset(size.width * 0.74f, size.height * 0.95f))
            drawCircle(color = Color.White.copy(alpha = 0.05f), radius = size.width * 0.16f, center = Offset(size.width * 0.05f, size.height * 1.05f))
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("今日学习", style = ArtType.Caption1Medium, color = Color.White.copy(alpha = 0.78f))
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = todayCount.toString(),
                        style = ArtType.Metric.copy(fontSize = 38.sp, lineHeight = 42.sp),
                        color = Color.White,
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "/ $goal 题",
                        style = ArtType.Title3,
                        color = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    text = if (todayCount >= goal) "今日目标已达成，保持节奏" else "再刷 ${goal - todayCount} 题达成今日目标",
                    style = ArtType.Footnote,
                    color = Color.White.copy(alpha = 0.84f),
                )
                Spacer(Modifier.height(14.dp))
                ArtButton(
                    text = "开始刷题",
                    onClick = onStart,
                    icon = Icons.Rounded.PlayArrow,
                    style = ArtButtonStyle.ON_HERO,
                    size = ButtonSize.MEDIUM,
                )
            }
            Spacer(Modifier.width(10.dp))
            MasteryRing(
                progress = fraction,
                size = 94.dp,
                strokeWidth = 9.dp,
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.22f),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${(fraction * 100).roundToInt()}%",
                        style = ArtType.Title3.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                    Text("今日", style = ArtType.Caption2, color = Color.White.copy(alpha = 0.72f))
                }
            }
        }
    }
}

@Composable
private fun ResumeHero(
    session: PracticeSession,
    onResume: () -> Unit,
) {
    val colors = ArtTheme.colors
    val shape = RoundedCornerShape(32.dp)
    val fraction = if (session.total == 0) 0f else session.currentIndex.toFloat() / session.total
    val deep = lerp(colors.accentStrong, Color(0xFF1B1F3B), 0.38f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(22.dp, shape, ambientColor = colors.accent.copy(alpha = 0.35f), spotColor = colors.accent.copy(alpha = 0.35f))
            .clip(shape)
            .background(Brush.linearGradient(listOf(deep, colors.accentStrong, colors.accent)))
            .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.48f), Color.White.copy(alpha = 0.05f))), shape),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(color = Color.White.copy(alpha = 0.07f), radius = size.width * 0.4f, center = Offset(size.width * 0.94f, 0f))
            drawCircle(color = Color.White.copy(alpha = 0.05f), radius = size.width * 0.22f, center = Offset(size.width * 0.7f, size.height))
        }
        Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
            Text("继续上次练习", style = ArtType.Caption1Medium, color = Color.White.copy(alpha = 0.78f))
            Spacer(Modifier.height(5.dp))
            Text(
                text = session.title,
                style = ArtType.Title2,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "已完成 ${session.currentIndex} / ${session.total} 题 · 答对 ${session.correctCount} 题",
                style = ArtType.Footnote,
                color = Color.White.copy(alpha = 0.84f),
            )
            Spacer(Modifier.height(12.dp))
            LinearProgressBar(
                progress = fraction,
                height = 6.dp,
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.22f),
            )
            Spacer(Modifier.height(15.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ArtButton(
                    text = "继续练习",
                    onClick = onResume,
                    icon = Icons.Rounded.PlayArrow,
                    style = ArtButtonStyle.ON_HERO,
                    size = ButtonSize.MEDIUM,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = session.subtitle,
                    style = ArtType.Caption1,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = ArtTheme.colors
    GlassCard(
        onClick = onClick,
        modifier = modifier,
        shape = ArtShapes.cardSmall,
        elevation = 10.dp,
        padding = PaddingValues(13.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(color = color, size = 38.dp, shape = RoundedCornerShape(12.dp)) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.labelPrimary,
                    maxLines = 1,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = ArtType.Caption1,
                    color = colors.labelSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun DailyQuestionCard(
    data: BankData,
    questionUid: String,
    done: Boolean,
    onClick: () -> Unit,
) {
    val colors = ArtTheme.colors
    val question = data.questions.firstOrNull { it.uid == questionUid } ?: return
    val book = data.bookById(question.bookId)
    val unit = data.unitById(question.bookId, question.unitId)
    GlassCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        elevation = 14.dp,
        padding = PaddingValues(0.dp),
    ) {
        question.image?.let { image ->
            ArtworkImage(
                bookId = question.bookId,
                image = image,
                modifier = Modifier.fillMaxWidth().aspectRatio(1.72f),
                shape = RectangleShape,
            )
        }
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PillTag(text = "每日一题", color = colors.accent)
                if (done) PillTag(text = "今日已完成", color = colors.green, icon = Icons.Rounded.Check) else PillTag(text = "今日待作答", color = colors.orange)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = question.stem,
                style = ArtType.Headline,
                color = colors.labelPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = listOfNotNull(book?.let { "《${it.title}》" }, unit?.let { shortUnitTitle(it.title) }).joinToString(" · "),
                    style = ArtType.Footnote,
                    color = colors.labelSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (done) "回顾" else "作答",
                    style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.accent,
                )
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
            }
        }
    }
}

package com.arthistoryquiz.app.ui.home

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
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Work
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import com.arthistoryquiz.app.data.model.AnswerMode
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.ExamType
import com.arthistoryquiz.app.data.model.PracticeOptions
import com.arthistoryquiz.app.data.model.PracticePreset
import com.arthistoryquiz.app.data.model.PracticeScope
import com.arthistoryquiz.app.data.model.PracticeSession
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.data.model.ScopeKind
import com.arthistoryquiz.app.data.model.UserSettings
import com.arthistoryquiz.app.data.model.bankLabel
import com.arthistoryquiz.app.data.model.cleanLegacyBankMentions
import com.arthistoryquiz.app.data.model.displayTitle
import com.arthistoryquiz.app.domain.PracticePlanner
import com.arthistoryquiz.app.domain.DailyPracticePolicy
import com.arthistoryquiz.app.domain.DailyKnowledgePlanner
import com.arthistoryquiz.app.domain.DailyKnowledgeItem
import com.arthistoryquiz.app.domain.StatsCalculator
import com.arthistoryquiz.app.ui.components.ArtButton
import com.arthistoryquiz.app.ui.components.ArtButtonStyle
import com.arthistoryquiz.app.ui.components.ArtBottomSheet
import com.arthistoryquiz.app.ui.components.ArtSwitch
import com.arthistoryquiz.app.ui.components.ArtIconButton
import com.arthistoryquiz.app.ui.components.ArtworkImage
import com.arthistoryquiz.app.ui.components.CollapsingHeader
import com.arthistoryquiz.app.ui.components.SystemBackground
import com.arthistoryquiz.app.ui.components.collapsingHeaderScroll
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
import com.arthistoryquiz.app.ui.components.SheetHeader
import com.arthistoryquiz.app.ui.components.shortUnitTitle
import com.arthistoryquiz.app.ui.components.statusBarTopPadding
import com.arthistoryquiz.app.ui.components.navigationBarBottomPadding
import com.arthistoryquiz.app.ui.components.rememberCollapsingHeaderState
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import com.arthistoryquiz.app.ui.theme.ButtonSize
import java.time.Instant
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    data: BankData,
    settings: UserSettings,
    onStartPractice: (PracticeScope, Int?, Boolean, PracticeOptions) -> Unit,
    onSavePracticePreset: (String, PracticePreset) -> Unit,
    onResumePractice: (String) -> Unit,
    onOpenBook: (String) -> Unit,
    onOpenKnowledgeDetail: (String, String) -> Unit,
    onOpenLibrary: (Int) -> Unit,
    onOpenRecords: () -> Unit,
    onOpenCustomPractice: () -> Unit,
    onSetDailyKnowledgeBooks: (Set<String>) -> Unit,
    onSaveTimerSeconds: (Int) -> Unit,
    onMessage: (String) -> Unit,
) {
    val defaultPreset = PracticePreset(
        count = 20,
        shuffle = true,
        options = PracticeOptions(answerMode = AnswerMode.DEFERRED, timerSeconds = 0, endless = false, autoNextOnSelect = false, totalTimeMinutes = 0),
    )
    val colors = ArtTheme.colors
    val today = LocalDate.now()
    val dailyCompletedToday = remember(data.sessions, today) {
        DailyPracticePolicy.isCompletedToday(data.sessions, today)
    }
    val stats = remember(data.progress, data.attempts, data.favorites, data.questions, today) {
        StatsCalculator.compute(data, today)
    }
    val activeSession = data.activeSession
    var dailyNow by remember { mutableStateOf(ZonedDateTime.now()) }
    val dailyCycle = DailyKnowledgePlanner.cycleDate(dailyNow)
    val dailyKnowledge = remember(
        data.books,
        data.knowledgePoints,
        data.knowledgeDirectory,
        settings.dailyKnowledgeBookIds,
        dailyCycle,
    ) {
        DailyKnowledgePlanner.select(data, settings.dailyKnowledgeBookIds, dailyNow)
    }
    var setupScope by remember { mutableStateOf<PracticeScope?>(null) }
    var showDailySourceSheet by remember { mutableStateOf(false) }
    val headerState = rememberCollapsingHeaderState()
    val hazeState = rememberHazeState()
    LaunchedEffect(Unit) {
        while (true) {
            val now = ZonedDateTime.now()
            var refresh = now.toLocalDate().atTime(DailyKnowledgePlanner.RefreshHour, 0).atZone(now.zone)
            if (!refresh.isAfter(now)) refresh = refresh.plusDays(1)
            delay(Duration.between(now, refresh).toMillis().coerceAtLeast(1_000L) + 250L)
            dailyNow = ZonedDateTime.now()
        }
    }

    fun presetFor(scope: PracticeScope): PracticePreset = settings.practicePresets[scope.presetKey()] ?: defaultPreset

    fun startWithPreset(scope: PracticeScope) {
        val preset = presetFor(scope)
        onStartPractice(scope, preset.count, preset.shuffle, preset.options)
    }

    fun startDailyPractice() {
        onStartPractice(
            DailyPracticePolicy.scope(),
            settings.dailyGoal,
            true,
            DailyPracticePolicy.options(),
        )
    }

    fun startOrConfigure(scope: PracticeScope, forceConfigure: Boolean = false) {
        if (forceConfigure || scope.presetKey() !in settings.practicePresets) setupScope = scope else startWithPreset(scope)
    }

    SystemBackground(modifier = Modifier.collapsingHeaderScroll(headerState)) {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().hazeSource(hazeState),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = statusBarTopPadding() + 76.dp,
                    bottom = navigationBarBottomPadding() + 104.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {

            item {
                if (activeSession != null) {
                    ResumeHero(
                        data = data,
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
                                startOrConfigure(
                                    PracticeScope(
                                        kind = ScopeKind.RANDOM,
                                        title = "随机练习",
                                        subtitle = "从全部题库随机抽题",
                                    ),
                                )
                            }
                        },
                        onSettings = {
                            setupScope = PracticeScope(
                                kind = ScopeKind.RANDOM,
                                title = "随机练习",
                                subtitle = "从全部题库随机抽题",
                            )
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
                                startOrConfigure(PracticeScope(
                                    kind = ScopeKind.RANDOM,
                                    title = "随机练习",
                                    subtitle = "从全部题库随机抽题",
                                ))
                            },
                            onSettings = {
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
                                if (stats.wrongCount == 0) onMessage("暂无错题，继续保持！") else startOrConfigure(PracticeScope(
                                    kind = ScopeKind.WRONG,
                                    title = "错题重做",
                                    subtitle = "重做最近一次答错的题目",
                                ))
                            },
                            onSettings = {
                                setupScope = PracticeScope(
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
                                if (stats.favoriteCount == 0) onMessage("还没有收藏题目，可在答题页点星标收藏") else startOrConfigure(PracticeScope(
                                    kind = ScopeKind.FAVORITES,
                                    title = "收藏练习",
                                    subtitle = "集中练习已收藏的题目",
                                ))
                            },
                            onSettings = {
                                setupScope = PracticeScope(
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

            if (dailyKnowledge != null) {
                item { Spacer(Modifier.height(26.dp)) }
                item {
                    SectionHeader(
                        title = "每日知识了解",
                        subtitle = if (settings.dailyKnowledgeBookIds.isEmpty()) "全部书目 · 每日 06:00 刷新" else "已选 ${settings.dailyKnowledgeBookIds.size} 本书 · 每日 06:00 刷新",
                        actionText = "设置来源",
                        onAction = { showDailySourceSheet = true },
                    )
                }
                item { Spacer(Modifier.height(10.dp)) }
                item {
                    DailyKnowledgeCard(
                        data = data,
                        item = dailyKnowledge,
                        onClick = {
                            val entryId = dailyKnowledge.entryId
                            if (entryId != null) {
                                onOpenKnowledgeDetail(dailyKnowledge.bookId, entryId)
                            } else {
                                onOpenBook(dailyKnowledge.bookId)
                            }
                        },
                    )
                }
            }

            item { Spacer(Modifier.height(26.dp)) }
            item {
                SectionHeader(
                    title = "刷题形式",
                    subtitle = "按题型、专项或考试形式开始练习",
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
                    val singleCount = data.questionCountOfType(QuestionType.SINGLE)
                    val singleScope = PracticeScope(
                        kind = ScopeKind.SINGLE,
                        title = "单选练习",
                        subtitle = "单选练习 · 共 $singleCount 题",
                    )
                    GlassCard(
                        onClick = { startOrConfigure(singleScope) },
                        modifier = Modifier.width(148.dp),
                        shape = ArtShapes.cardSmall,
                        elevation = 10.dp,
                        padding = PaddingValues(14.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconTile(color = colors.accent, size = 36.dp, shape = RoundedCornerShape(12.dp)) {
                                Icon(Icons.Rounded.RadioButtonChecked, contentDescription = null, tint = colors.accent, modifier = Modifier.size(19.dp))
                            }
                            Spacer(Modifier.weight(1f))
                            ArtIconButton(
                                icon = Icons.Rounded.Settings,
                                contentDescription = "单选练习设置",
                                onClick = { setupScope = singleScope },
                                style = ArtButtonStyle.GLASS,
                                size = 30.dp,
                                iconSize = 15.dp,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("单选练习", style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(3.dp))
                        Text("$singleCount 道题", style = ArtType.Caption1Medium, color = colors.labelSecondary)
                    }
                    val objectiveCount = QuestionType.entries
                        .filter(QuestionType::isObjective)
                        .sumOf(data::questionCountOfType)
                    val objectiveScope = PracticeScope(
                        kind = ScopeKind.OBJECTIVE,
                        title = "客观题专项",
                        subtitle = "客观题专项 · 共 $objectiveCount 题",
                    )
                    GlassCard(
                        onClick = { startOrConfigure(objectiveScope) },
                        modifier = Modifier.width(148.dp),
                        shape = ArtShapes.cardSmall,
                        elevation = 10.dp,
                        padding = PaddingValues(14.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconTile(color = colors.green, size = 36.dp, shape = RoundedCornerShape(12.dp)) {
                                Icon(Icons.AutoMirrored.Rounded.FactCheck, contentDescription = null, tint = colors.green, modifier = Modifier.size(19.dp))
                            }
                            Spacer(Modifier.weight(1f))
                            ArtIconButton(
                                icon = Icons.Rounded.Settings,
                                contentDescription = "客观题专项设置",
                                onClick = { setupScope = objectiveScope },
                                style = ArtButtonStyle.GLASS,
                                size = 30.dp,
                                iconSize = 15.dp,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("客观题专项", style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(3.dp))
                        Text("$objectiveCount 道题", style = ArtType.Caption1Medium, color = colors.labelSecondary)
                    }
                    val subjectiveCount = data.questions.size - objectiveCount
                    val subjectiveScope = PracticeScope(
                        kind = ScopeKind.SUBJECTIVE,
                        title = "主观题专项",
                        subtitle = "主观题专项 · 共 $subjectiveCount 题",
                    )
                    GlassCard(
                        onClick = { startOrConfigure(subjectiveScope) },
                        modifier = Modifier.width(148.dp),
                        shape = ArtShapes.cardSmall,
                        elevation = 10.dp,
                        padding = PaddingValues(14.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconTile(color = colors.purple, size = 36.dp, shape = RoundedCornerShape(12.dp)) {
                                Icon(Icons.Rounded.School, contentDescription = null, tint = colors.purple, modifier = Modifier.size(19.dp))
                            }
                            Spacer(Modifier.weight(1f))
                            ArtIconButton(
                                icon = Icons.Rounded.Settings,
                                contentDescription = "主观题专项设置",
                                onClick = { setupScope = subjectiveScope },
                                style = ArtButtonStyle.GLASS,
                                size = 30.dp,
                                iconSize = 15.dp,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("主观题专项", style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(3.dp))
                        Text("$subjectiveCount 道题", style = ArtType.Caption1Medium, color = colors.labelSecondary)
                    }
                    ExamType.entries.forEach { exam ->
                        val tone = examTone(exam)
                        val count = data.questionsOfExam(exam).size
                        GlassCard(
                            onClick = when {
                                exam == ExamType.DAILY -> ({ startDailyPractice() })
                                exam.isOpen -> ({
                                    startOrConfigure(
                                        PracticeScope(
                                            kind = ScopeKind.EXAM,
                                            id = exam.key,
                                            title = exam.label,
                                            subtitle = "${exam.shortLabel}专项 · 共 $count 题",
                                        ),
                                    )
                                })
                                else -> null
                            },
                            modifier = Modifier.width(148.dp),
                            shape = ArtShapes.cardSmall,
                            elevation = 10.dp,
                            padding = PaddingValues(14.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconTile(color = tone, size = 36.dp, shape = RoundedCornerShape(12.dp)) {
                                    Icon(examIcon(exam), contentDescription = null, tint = tone, modifier = Modifier.size(19.dp))
                                }
                                Spacer(Modifier.weight(1f))
                                if (exam.isOpen && exam != ExamType.DAILY) {
                                    ArtIconButton(
                                        icon = Icons.Rounded.Settings,
                                        contentDescription = "${exam.label}设置",
                                        onClick = {
                                            setupScope = PracticeScope(
                                                kind = ScopeKind.EXAM,
                                                id = exam.key,
                                                title = exam.label,
                                                subtitle = "${exam.shortLabel}专项 · 共 $count 题",
                                            )
                                        },
                                        style = ArtButtonStyle.GLASS,
                                        size = 30.dp,
                                        iconSize = 15.dp,
                                    )
                                }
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
                            Text(
                                text = when {
                                    exam == ExamType.DAILY && dailyCompletedToday -> "今日已完成 · 可再来一轮"
                                    exam == ExamType.DAILY -> "${settings.dailyGoal} 题 · 全部书目单选"
                                    exam.isOpen -> "$count 道题"
                                    else -> "暂未开放"
                                },
                                style = ArtType.Caption1Medium,
                                color = if (exam.isOpen) colors.labelSecondary else colors.labelTertiary,
                            )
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
                                title = book.displayTitle,
                                subtitle = listOfNotNull(
                                    book.bankLabel.takeIf { it.isNotBlank() },
                                    "${data.unitsOfBook(book.id).size} 个单元",
                                    "${qs.size} 道题",
                                ).joinToString(" · "),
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
            CollapsingHeader(
                title = "艺术史刷题",
                progress = { headerState.progress },
                hazeState = hazeState,
                modifier = Modifier.align(Alignment.TopCenter),
                trailing = {
                    Row(
                        modifier = Modifier
                            .glassSurfaceCapsule()
                            .padding(horizontal = 11.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = colors.orange, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${stats.streakDays} 天", style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary)
                    }
                },
            )
        }
    }

    setupScope?.let { scope ->
        val initialPreset = settings.practicePresets[scope.presetKey()] ?: defaultPreset
        PracticeSetupSheet(
            scope = scope,
            data = data,
            defaultAnswerMode = initialPreset.options.answerMode,
            defaultTimerSeconds = initialPreset.options.timerSeconds,
            defaultCount = initialPreset.count,
            defaultShuffle = initialPreset.shuffle,
            defaultTotalTimeMinutes = initialPreset.options.totalTimeMinutes,
            defaultAutoNextOnSelect = initialPreset.options.autoNextOnSelect,
            defaultPrioritizeUnseen = initialPreset.options.prioritizeUnseen,
            defaultBoostWrongQuestions = initialPreset.options.boostWrongQuestions,
            defaultDisplayMode = initialPreset.options.displayMode,
            defaultExamTypeFilter = initialPreset.options.examTypeFilter,
            onTimerSecondsChange = onSaveTimerSeconds,
            onDismiss = { setupScope = null },
            onStart = { count, shuffle, options ->
                onSavePracticePreset(scope.presetKey(), PracticePreset(count, shuffle, options))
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
    if (showDailySourceSheet) {
        DailyKnowledgeSourceSheet(
            data = data,
            selectedBookIds = settings.dailyKnowledgeBookIds,
            onDismiss = { showDailySourceSheet = false },
            onSave = { ids ->
                onSetDailyKnowledgeBooks(ids)
                showDailySourceSheet = false
            },
        )
    }
}

@Composable
private fun DailyKnowledgeSourceSheet(
    data: BankData,
    selectedBookIds: Set<String>,
    onDismiss: () -> Unit,
    onSave: (Set<String>) -> Unit,
) {
    val colors = ArtTheme.colors
    val allIds = data.books.map { it.id }.toSet()
    val current = selectedBookIds.intersect(allIds).ifEmpty { allIds }
    var selection by remember(selectedBookIds, allIds) { mutableStateOf(current) }
    ArtBottomSheet(onDismissRequest = onDismiss, scrollable = true) {
        SheetHeader(title = "每日知识来源", subtitle = "选择参与每日随机了解的书目")
        data.books.forEach { book ->
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(book.displayTitle, style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary)
                    Text(
                        listOfNotNull(
                            book.bankLabel.takeIf { it.isNotBlank() },
                            "${data.knowledgeOverviewCount(book.id)} 个${
                                if (data.knowledgeDirectoryOfBook(book.id).isNotEmpty()) "知识主题" else "知识点"
                            }",
                        ).joinToString(" · "),
                        style = ArtType.Caption1,
                        color = colors.labelSecondary,
                    )
                }
                ArtSwitch(
                    checked = book.id in selection,
                    onCheckedChange = { checked ->
                        val next = if (checked) selection + book.id else selection - book.id
                        if (next.isNotEmpty()) selection = next
                    },
                )
            }
            if (book != data.books.last()) GlassDivider(inset = 0.dp)
        }
        Spacer(Modifier.height(16.dp))
        ArtButton(
            text = "保存来源",
            onClick = { onSave(if (selection == allIds) emptySet() else selection) },
            modifier = Modifier.fillMaxWidth(),
            size = ButtonSize.MEDIUM,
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
    onSettings: () -> Unit,
) {
    val colors = ArtTheme.colors
    val fraction = (todayCount.toFloat() / goal.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val shape = ArtShapes.cardLarge
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.groupedSecondary),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("今日学习", style = ArtType.Caption1Medium, color = colors.labelSecondary)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = todayCount.toString(),
                        style = ArtType.Metric.copy(fontSize = 38.sp, lineHeight = 42.sp),
                        color = colors.labelPrimary,
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "/ $goal 题",
                        style = ArtType.Title3,
                        color = colors.labelSecondary,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    text = if (todayCount >= goal) "今日目标已达成，保持节奏" else "再刷 ${goal - todayCount} 题达成今日目标",
                    style = ArtType.Footnote,
                    color = colors.labelSecondary,
                )
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ArtButton(
                        text = "开始刷题",
                        onClick = onStart,
                        icon = Icons.Rounded.PlayArrow,
                        style = ArtButtonStyle.PRIMARY,
                        size = ButtonSize.MEDIUM,
                    )
                    ArtIconButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = "今日学习设置",
                        onClick = onSettings,
                        style = ArtButtonStyle.GLASS,
                        size = 40.dp,
                        iconSize = 18.dp,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            MasteryRing(
                progress = fraction,
                size = 94.dp,
                strokeWidth = 9.dp,
                color = colors.accent,
                trackColor = colors.fillTertiary,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${(fraction * 100).roundToInt()}%",
                        style = ArtType.Title3.copy(fontWeight = FontWeight.Bold),
                        color = colors.labelPrimary,
                    )
                    Text("今日", style = ArtType.Caption2, color = colors.labelSecondary)
                }
            }
        }
    }
}

@Composable
private fun ResumeHero(
    data: BankData,
    session: PracticeSession,
    onResume: () -> Unit,
) {
    val colors = ArtTheme.colors
    val shape = ArtShapes.cardLarge
    val processed = data.sessionProcessedCount(session.id)
    val fraction = if (session.total == 0) 0f else processed.toFloat() / session.total
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.groupedSecondary),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
            Text("继续上次练习", style = ArtType.Caption1Medium, color = colors.labelSecondary)
            Spacer(Modifier.height(5.dp))
            Text(
                text = cleanLegacyBankMentions(session.title),
                style = ArtType.Title2,
                color = colors.labelPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (session.answerMode == AnswerMode.RECITE) {
                    "已浏览 ${(session.currentIndex + 1).coerceAtMost(session.total)} / ${session.total} 题 · 背题模式"
                } else {
                    "已完成 $processed / ${session.total} 题 · 答对 ${session.correctCount} 题"
                },
                style = ArtType.Footnote,
                color = colors.labelSecondary,
            )
            Spacer(Modifier.height(12.dp))
            LinearProgressBar(
                progress = fraction,
                height = 6.dp,
                color = colors.accent,
                trackColor = colors.fillTertiary,
            )
            Spacer(Modifier.height(15.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ArtButton(
                    text = "继续练习",
                    onClick = onResume,
                    icon = Icons.Rounded.PlayArrow,
                    style = ArtButtonStyle.PRIMARY,
                    size = ButtonSize.MEDIUM,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = session.subtitle,
                    style = ArtType.Caption1,
                    color = colors.labelSecondary,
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
    onSettings: (() -> Unit)? = null,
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
            if (onSettings != null) {
                ArtIconButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = "$title 设置",
                    onClick = onSettings,
                    style = ArtButtonStyle.GLASS,
                    size = 30.dp,
                    iconSize = 15.dp,
                )
            }
        }
    }
}

@Composable
private fun DailyKnowledgeCard(
    data: BankData,
    item: DailyKnowledgeItem,
    onClick: () -> Unit,
) {
    val colors = ArtTheme.colors
    val book = data.bookById(item.bookId)
    GlassCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        elevation = 14.dp,
        padding = PaddingValues(0.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (item.primaryLabel.isNotBlank()) {
                    PillTag(text = item.primaryLabel, color = colors.accent)
                }
                if (item.secondaryLabel.isNotBlank()) {
                    PillTag(text = item.secondaryLabel, color = colors.orange)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = item.title,
                style = ArtType.Headline,
                color = colors.labelPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.summary.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = item.summary,
                    style = ArtType.Subheadline,
                    color = colors.labelSecondary,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (item.tags.isNotEmpty()) {
                Spacer(Modifier.height(9.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item.tags.take(3).forEach { keyword -> PillTag(text = "#$keyword", color = colors.labelSecondary) }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = listOfNotNull(
                        book?.let { "《${it.displayTitle}》" },
                        item.location.takeIf { it.isNotBlank() },
                    ).joinToString(" · "),
                    style = ArtType.Footnote,
                    color = colors.labelSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "查看",
                    style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.accent,
                )
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
            }
        }
    }
}

package com.arthistoryquiz.app.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.Book
import com.arthistoryquiz.app.data.model.PracticeOptions
import com.arthistoryquiz.app.data.model.PracticeScope
import com.arthistoryquiz.app.data.model.UserSettings
import com.arthistoryquiz.app.data.model.ScopeKind
import com.arthistoryquiz.app.ui.components.ArtAlertDialog
import com.arthistoryquiz.app.ui.components.ArtButton
import com.arthistoryquiz.app.ui.components.ArtButtonStyle
import com.arthistoryquiz.app.ui.components.ArtIconButton
import com.arthistoryquiz.app.ui.components.CollapsingHeader
import com.arthistoryquiz.app.ui.components.SystemBackground
import com.arthistoryquiz.app.ui.components.collapsingHeaderScroll
import com.arthistoryquiz.app.ui.components.EmptyState
import com.arthistoryquiz.app.ui.components.GlassCard
import com.arthistoryquiz.app.ui.components.IconTile
import com.arthistoryquiz.app.ui.components.LinearProgressBar
import com.arthistoryquiz.app.ui.components.MasteryRing
import com.arthistoryquiz.app.ui.components.PillTag
import com.arthistoryquiz.app.ui.components.PracticeSetupSheet
import com.arthistoryquiz.app.ui.components.SectionHeader
import com.arthistoryquiz.app.ui.components.categoryTone
import com.arthistoryquiz.app.ui.components.navigationBarBottomPadding
import com.arthistoryquiz.app.ui.components.rememberCollapsingHeaderState
import com.arthistoryquiz.app.ui.components.shortUnitTitle
import com.arthistoryquiz.app.ui.components.statusBarTopPadding
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import com.arthistoryquiz.app.ui.theme.ButtonSize
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookDetailScreen(
    bookId: String,
    data: BankData,
    settings: UserSettings,
    onBack: () -> Unit,
    onStartPractice: (PracticeScope, Int?, Boolean, PracticeOptions) -> Unit,
    onOpenCustomPractice: () -> Unit,
    onOpenKnowledgePoints: (String) -> Unit,
    onDeleteBook: (String) -> Unit,
    onSaveTimerSeconds: (Int) -> Unit,
    onMessage: (String) -> Unit,
) {
    val colors = ArtTheme.colors
    val book = data.bookById(bookId)
    var setupScope by remember { mutableStateOf<PracticeScope?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    val headerState = rememberCollapsingHeaderState()
    val hazeState = rememberHazeState()

    SystemBackground(modifier = Modifier.collapsingHeaderScroll(headerState)) {
        if (book == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp)
                    .padding(top = statusBarTopPadding() + 8.dp),
            ) {
                ArtIconButton(
                    icon = Icons.Rounded.ArrowBack,
                    contentDescription = "返回",
                    onClick = onBack,
                    style = ArtButtonStyle.GLASS,
                    size = 42.dp,
                )
                Spacer(Modifier.height(40.dp))
                EmptyState(
                    icon = Icons.Rounded.Delete,
                    title = "书目已不存在",
                    message = "该书目可能已被删除，返回题库查看其他书目。",
                    actionText = "返回题库",
                    onAction = onBack,
                )
            }
        } else {
            val qs = data.questionsOfBook(book.id)
            val units = data.unitsOfBook(book.id)
            val answered = qs.count { data.progress[it.uid]?.attempts ?: 0 > 0 }
            val attempts = qs.sumOf { data.progress[it.uid]?.attempts ?: 0 }
            val correct = qs.sumOf { data.progress[it.uid]?.correctCount ?: 0 }
            val accuracy = if (attempts == 0) null else (correct * 100f / attempts).roundToInt()
            val moduleIds = qs.flatMap { it.modules }.distinct()
            val kps = data.knowledgePoints.filter { it.bookId == book.id }
            val bottomPad = navigationBarBottomPadding() + 34.dp

            Column(modifier = Modifier.fillMaxSize()) {
                CollapsingHeader(
                    title = "书目详情",
                    progress = headerState.progress,
                    hazeState = hazeState,
                    leading = {
                        ArtIconButton(
                            icon = Icons.Rounded.ArrowBack,
                            contentDescription = "返回",
                            onClick = onBack,
                            style = ArtButtonStyle.GLASS,
                            size = 40.dp,
                            iconSize = 18.dp,
                        )
                    },
                    trailing = {
                        if (!book.isDefault) {
                            ArtIconButton(
                                icon = Icons.Rounded.Delete,
                                contentDescription = "删除导入书目",
                                onClick = { showDeleteDialog = true },
                                style = ArtButtonStyle.GLASS,
                                size = 40.dp,
                                iconSize = 18.dp,
                                tint = colors.red,
                            )
                        }
                    },
                )
                LazyColumn(
                    modifier = Modifier.weight(1f).hazeSource(hazeState),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = bottomPad),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {

                item {
                    BookHero(
                        book = book,
                        unitCount = units.size,
                        questionCount = qs.size,
                        answered = answered,
                        accuracy = accuracy,
                        onStartBook = {
                            setupScope = PracticeScope(
                                kind = ScopeKind.BOOK,
                                id = book.id,
                                title = "《${book.title}》整书练习",
                                subtitle = "覆盖全书 ${qs.size} 题",
                            )
                        },
                    )
                }

                if (kps.isNotEmpty()) {
                    val avgDifficulty = if (kps.isEmpty()) 0 else kps.map { it.effectiveDifficulty }.average().roundToInt()
                    item {
                        SectionHeader(
                            title = "知识点总览",
                            subtitle = "AI 整理 · ${kps.size} 个知识点 · 平均难度 $avgDifficulty / 100",
                        )
                    }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 12.dp, padding = PaddingValues(15.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconTile(color = colors.purple, size = 44.dp, shape = RoundedCornerShape(14.dp)) {
                                    Icon(Icons.Rounded.Book, contentDescription = null, tint = colors.purple, modifier = Modifier.size(22.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("覆盖 ${units.size} 个章节 · ${kps.size} 个知识点", style = ArtType.Headline, color = colors.labelPrimary)
                                    Spacer(Modifier.height(2.dp))
                                    Text("按章节整理，含核心要点、关键词与难度指数", style = ArtType.Caption1, color = colors.labelSecondary)
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            kps.take(3).forEach { kp ->
                                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(5.dp).clip(androidx.compose.foundation.shape.CircleShape).background(colors.purple))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = kp.title,
                                        style = ArtType.Subheadline,
                                        color = colors.labelPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("难度 ${kp.effectiveDifficulty}", style = ArtType.Caption2, color = colors.labelSecondary)
                                }
                            }
                            if (kps.size > 3) {
                                Spacer(Modifier.height(2.dp))
                                Text("还有 ${kps.size - 3} 个知识点，点击下方按钮一键查看全部", style = ArtType.Caption1, color = colors.labelSecondary)
                            }
                            Spacer(Modifier.height(12.dp))
                            ArtButton(
                                text = "一键查看全部知识点（${kps.size}）",
                                onClick = { onOpenKnowledgePoints(book.id) },
                                modifier = Modifier.fillMaxWidth(),
                                icon = Icons.Rounded.MenuBook,
                                style = ArtButtonStyle.TINTED,
                                size = ButtonSize.MEDIUM,
                            )
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "章节目录",
                        subtitle = "按章专项练习，共 ${units.size} 个章节",
                    )
                }

                if (units.isEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 8.dp) {
                            Text("该书目暂无单元信息。", style = ArtType.Subheadline, color = colors.labelSecondary)
                        }
                    }
                } else {
                    items(units.size, key = { units[it].id }) { index ->
                        val unit = units[index]
                        val uqs = data.questionsOfUnit(book.id, unit.id)
                        val uAnswered = uqs.count { data.progress[it.uid]?.attempts ?: 0 > 0 }
                        val uAttempts = uqs.sumOf { data.progress[it.uid]?.attempts ?: 0 }
                        val uCorrect = uqs.sumOf { data.progress[it.uid]?.correctCount ?: 0 }
                        val uAccuracy = if (uAttempts == 0) null else (uCorrect * 100f / uAttempts).roundToInt()
                        val tone = categoryTone(unit.id + book.id)
                        GlassCard(
                            onClick = {
                                if (uqs.isEmpty()) {
                                    onMessage("该单元暂无题目")
                                } else {
                                    setupScope = PracticeScope(
                                        kind = ScopeKind.UNIT,
                                        id = book.id,
                                        secondaryId = unit.id,
                                        title = shortUnitTitle(unit.title),
                                        subtitle = "《${book.title}》· ${uqs.size} 题",
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = ArtShapes.card,
                            elevation = 9.dp,
                            padding = PaddingValues(14.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconTile(color = tone.main, size = 42.dp, shape = RoundedCornerShape(14.dp)) {
                                    Text(
                                        text = (index + 1).toString().padStart(2, '0'),
                                        style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.Bold),
                                        color = tone.main,
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = unit.title,
                                        style = ArtType.Headline.copy(fontSize = 16.5.sp),
                                        color = colors.labelPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    val uKpCount = kps.count { it.unitId == unit.id }
                                    Text(
                                        text = if (uqs.isEmpty()) "暂无题目" else buildString {
                                            append("${uqs.size} 题 · 已答 $uAnswered")
                                            if (uAccuracy != null) append(" · 正确率 $uAccuracy%")
                                            if (uKpCount > 0) append(" · $uKpCount 知识点")
                                            if (unit.sections.isNotEmpty()) append(" · ${unit.sections.size} 节")
                                        },
                                        style = ArtType.Caption1,
                                        color = colors.labelSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.labelTertiary, modifier = Modifier.size(19.dp))
                            }
                            if (uqs.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                LinearProgressBar(
                                    progress = uAnswered.toFloat() / uqs.size,
                                    height = 5.dp,
                                    color = tone.main,
                                )
                                if (unit.summary.isNotBlank()) {
                                    Spacer(Modifier.height(9.dp))
                                    Text(unit.summary, style = ArtType.Footnote, color = colors.labelSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                if (unit.sections.isNotEmpty()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "目录：" + unit.sections.joinToString(" / "),
                                        style = ArtType.Caption1,
                                        color = colors.labelTertiary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                if (moduleIds.isNotEmpty()) {
                    item { Spacer(Modifier.height(4.dp)) }
                    item {
                        SectionHeader(title = "覆盖模块", subtitle = "点击模块可进行跨书同模块联刷")
                    }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 10.dp, padding = PaddingValues(14.dp)) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                moduleIds.forEach { moduleId ->
                                    val module = data.moduleById(moduleId)
                                    val title = module?.title ?: moduleId
                                    val moduleQuestionCount = data.questionsOfModule(moduleId).size
                                    val tone = categoryTone(moduleId)
                                    Row(
                                        modifier = Modifier
                                            .clip(ArtShapes.pill)
                                            .background(tone.main.copy(alpha = 0.13f))
                                            .border(1.dp, tone.main.copy(alpha = 0.16f), ArtShapes.pill)
                                            .clickable {
                                                setupScope = PracticeScope(
                                                    kind = ScopeKind.MODULE,
                                                    id = moduleId,
                                                    title = title,
                                                    subtitle = "同模块联刷 · 覆盖 ${data.questionsOfModule(moduleId).map { it.bookId }.distinct().size} 本书 · $moduleQuestionCount 题",
                                                )
                                            }
                                            .padding(horizontal = 11.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(title, style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold), color = tone.main)
                                        Spacer(Modifier.width(4.dp))
                                        Text("$moduleQuestionCount 题", style = ArtType.Caption2, color = colors.labelSecondary)
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(4.dp)) }
                item {
                    SectionHeader(title = "书目信息")
                }
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 10.dp, padding = PaddingValues(16.dp)) {
                        if (book.description.isNotBlank()) {
                            Text(book.description, style = ArtType.Subheadline, color = colors.labelPrimary)
                            Spacer(Modifier.height(12.dp))
                        }
                        InfoLine("作者 / 编者", book.authorsText)
                        if (book.publisher.isNotBlank() || book.year.isNotBlank()) {
                            InfoLine("出版信息", book.editionLine)
                        }
                        if (book.subtitle.isNotBlank()) InfoLine("版本", book.subtitle)
                        InfoLine("收录情况", "${units.size} 个章节 · ${qs.size} 道题 · ${kps.size} 个知识点 · ${moduleIds.size} 个知识模块")
                        InfoLine("书目来源", if (book.isDefault) "应用内置基础书目" else if (book.source == "github") "GitHub 导入" else "本地文件导入")
                        book.version?.takeIf { it.isNotBlank() }?.let { InfoLine("书目包版本", it) }
                        if (book.updatedAt.isNotBlank()) InfoLine("最后更新", book.updatedAt)
                        book.repoUrl?.takeIf { it.isNotBlank() }?.let { InfoLine("来源链接", it) }
                    }
                }
            }
            }

            setupScope?.let { scope ->
                PracticeSetupSheet(
                    scope = scope,
                    data = data,
                    defaultAnswerMode = settings.defaultAnswerMode,
                    defaultTimerSeconds = settings.timerSeconds,
                    defaultAutoNextOnSelect = settings.autoNext,
                    onTimerSecondsChange = onSaveTimerSeconds,
                    onDismiss = { setupScope = null },
                    onStart = { count, shuffle, options ->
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

            if (showDeleteDialog) {
                ArtAlertDialog(
                    title = "删除导入书目？",
                    message = "《${book.title}》及其 ${qs.size} 道题将从题库移除，相关作答记录、错题与收藏也会同步清理。此操作不可撤销。",
                    confirmText = "删除书目",
                    onConfirm = {
                        showDeleteDialog = false
                        onDeleteBook(book.id)
                    },
                    onDismiss = { showDeleteDialog = false },
                    destructive = true,
                    icon = Icons.Rounded.Delete,
                )
            }
        }
    }
}

@Composable
private fun BookHero(
    book: Book,
    unitCount: Int,
    questionCount: Int,
    answered: Int,
    accuracy: Int?,
    onStartBook: () -> Unit,
) {
    val colors = ArtTheme.colors
    val shape = ArtShapes.cardLarge
    val from = Color(book.colorFrom)
    val fraction = if (questionCount == 0) 0f else answered.toFloat() / questionCount
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.groupedSecondary),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(ArtShapes.pill)
                                    .background(from.copy(alpha = 0.14f))
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = if (book.isDefault) "内置书目" else if (book.source == "github") "GitHub 导入" else "本地导入",
                                    style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold),
                                    color = from,
                                )
                            }
                            if (book.subtitle.isNotBlank()) {
                                Text(book.subtitle, style = ArtType.Caption1Medium, color = colors.labelSecondary)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = book.title,
                            style = ArtType.Title1,
                            color = colors.labelPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(book.authorsText, style = ArtType.Footnote, color = colors.labelSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (book.editionLine.isNotBlank()) {
                            Spacer(Modifier.height(3.dp))
                            Text(book.editionLine, style = ArtType.Caption1, color = colors.labelSecondary)
                        }
                        if (book.updatedAt.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text("最后更新 ${book.updatedAt}", style = ArtType.Caption2, color = colors.labelSecondary)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    MasteryRing(
                        progress = fraction,
                        size = 82.dp,
                        strokeWidth = 8.dp,
                        color = from,
                        trackColor = colors.fillTertiary,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${(fraction * 100).roundToInt()}%",
                                style = ArtType.Title3.copy(fontWeight = FontWeight.Bold),
                                color = colors.labelPrimary,
                            )
                            Text("已答", style = ArtType.Caption2, color = colors.labelSecondary)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    HeroStat("$unitCount", "章节")
                    HeroStat("$questionCount", "题目")
                    HeroStat("$answered", "已答")
                    HeroStat(accuracy?.let { "$it%" } ?: "—", "正确率")
                }
                Spacer(Modifier.height(16.dp))
                ArtButton(
                    text = if (answered == 0) "开始整书练习" else "继续整书练习",
                    onClick = onStartBook,
                    icon = Icons.Rounded.PlayArrow,
                    style = ArtButtonStyle.PRIMARY,
                    size = ButtonSize.MEDIUM,
                )
        }
    }
}

@Composable
private fun HeroStat(value: String, label: String) {
    val colors = ArtTheme.colors
    Column {
        Text(value, style = ArtType.Title3.copy(fontWeight = FontWeight.Bold), color = colors.labelPrimary)
        Text(label, style = ArtType.Caption1, color = colors.labelSecondary)
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    val colors = ArtTheme.colors
    if (value.isBlank()) return
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
        Text(label, style = ArtType.Footnote, color = colors.labelSecondary, modifier = Modifier.width(92.dp))
        Text(value, style = ArtType.Footnote, color = colors.labelPrimary, modifier = Modifier.weight(1f))
    }
}

package com.arthistoryquiz.app.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.Book
import com.arthistoryquiz.app.data.model.BookUnit
import com.arthistoryquiz.app.data.model.KnowledgeDirectoryEntry
import com.arthistoryquiz.app.data.model.PracticeOptions
import com.arthistoryquiz.app.data.model.PracticeScope
import com.arthistoryquiz.app.data.model.UserSettings
import com.arthistoryquiz.app.data.model.ScopeKind
import com.arthistoryquiz.app.data.model.bankLabel
import com.arthistoryquiz.app.data.model.displayTitle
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
            val moduleIds = data.moduleIdsOfBook(book.id)
            val kps = data.knowledgePoints.filter { it.bookId == book.id }
            val directory = data.knowledgeDirectoryOfBook(book.id)
            val overviewCount = data.knowledgeOverviewCount(book.id)
            val hasKnowledgeOverview = overviewCount > 0
            val partGroups = remember(units) {
                units.groupBy { it.part.ifBlank { "未分编" } }
            }
            val firstPart = partGroups.keys.firstOrNull().orEmpty()
            var selectedDirectoryPart by remember(book.id, firstPart) { mutableStateOf(firstPart) }
            var expandedParts by remember(book.id, firstPart) { mutableStateOf(setOf(firstPart)) }
            var expandedChapters by remember(book.id) { mutableStateOf(emptySet<String>()) }
            var pendingScrollChapter by remember(book.id) { mutableStateOf<String?>(null) }
            val listState = rememberLazyListState()
            val bottomPad = navigationBarBottomPadding() + 34.dp

            fun chapterIndex(targetId: String, partsExpanded: Set<String>): Int {
                var index = 3 + if (hasKnowledgeOverview) 2 else 0
                partGroups.forEach { (part, partUnits) ->
                    index += 1
                    if (part in partsExpanded) {
                        partUnits.forEach { unit ->
                            if (unit.id == targetId) return index
                            index += 1
                        }
                    }
                }
                return 0
            }

            LaunchedEffect(pendingScrollChapter, expandedParts) {
                val target = pendingScrollChapter ?: return@LaunchedEffect
                val index = chapterIndex(target, expandedParts)
                if (index > 0) {
                    listState.animateScrollToItem(index, scrollOffset = -12)
                }
                pendingScrollChapter = null
            }

            Column(modifier = Modifier.fillMaxSize()) {
                CollapsingHeader(
                    title = "书目详情",
                    progress = { headerState.progress },
                    showBottomFade = false,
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
                    state = listState,
                    modifier = Modifier.weight(1f),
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
                            if (qs.isEmpty()) {
                                onMessage("该书目暂无题目")
                            } else {
                                setupScope = PracticeScope(
                                    kind = ScopeKind.BOOK,
                                    id = book.id,
                                    title = "《${book.displayTitle}》整书练习",
                                    subtitle = buildString {
                                        if (book.bankLabel.isNotBlank()) append("${book.bankLabel} · ")
                                        append("覆盖全书 ${qs.size} 题")
                                    },
                                )
                            }
                        },
                    )
                }

                if (hasKnowledgeOverview) {
                    val directoryParts = directory
                        .map { it.partTitle.ifBlank { "未分编" } }
                        .distinct()
                    val avgDifficulty = if (kps.isEmpty()) 0 else kps.map { it.effectiveDifficulty }.average().roundToInt()
                    item {
                        SectionHeader(
                            title = "知识点总览",
                            subtitle = if (directory.isNotEmpty()) {
                                "${directory.size} 个知识主题 · ${directoryParts.size} 个编级目录 · 按编 / 章 / 节分层"
                            } else {
                                "AI 整理 · ${kps.size} 个知识点 · 平均难度 $avgDifficulty / 100"
                            },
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
                                    Text(
                                        if (directory.isNotEmpty()) {
                                            "覆盖 ${units.size} 个章节 · ${directory.size} 个知识主题"
                                        } else {
                                            "覆盖 ${units.size} 个章节 · ${kps.size} 个知识点"
                                        },
                                        style = ArtType.Headline,
                                        color = colors.labelPrimary,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        if (directory.isNotEmpty()) {
                                            "先选编，再选章节；目录可点击跳转，知识点默认分层收起"
                                        } else {
                                            "按章节整理，含核心要点、关键词与难度指数"
                                        },
                                        style = ArtType.Caption1,
                                        color = colors.labelSecondary,
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            if (directory.isNotEmpty()) {
                                directoryParts.take(3).forEach { part ->
                                    val count = directory.count { it.partTitle.ifBlank { "未分编" } == part }
                                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(modifier = Modifier.size(5.dp).clip(androidx.compose.foundation.shape.CircleShape).background(colors.purple))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = part,
                                            style = ArtType.Subheadline,
                                            color = colors.labelPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("$count 个主题", style = ArtType.Caption2, color = colors.labelSecondary)
                                    }
                                }
                                if (directoryParts.size > 3) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        "另有 ${directoryParts.size - 3} 个编级目录，进入后可逐级展开",
                                        style = ArtType.Caption1,
                                        color = colors.labelSecondary,
                                    )
                                }
                            } else {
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
                            }
                            Spacer(Modifier.height(12.dp))
                            ArtButton(
                                text = if (directory.isNotEmpty()) {
                                    "打开层级知识目录（${directory.size}）"
                                } else {
                                    "一键查看全部知识点（${kps.size}）"
                                },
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
                        subtitle = if (qs.isEmpty()) {
                            "按编、章查看知识结构，共 ${units.size} 个章节"
                        } else {
                            "按章专项练习，共 ${units.size} 个章节"
                        },
                    )
                }

                if (units.isEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 8.dp) {
                            Text("该书目暂无单元信息。", style = ArtType.Subheadline, color = colors.labelSecondary)
                        }
                    }
                } else {
                    item(key = "chapter-directory") {
                        ChapterDirectoryNavigator(
                            parts = partGroups.toList(),
                            selectedPart = selectedDirectoryPart,
                            onSelectPart = { part ->
                                selectedDirectoryPart = part
                                expandedParts = expandedParts + part
                            },
                            onSelectChapter = { part, unit ->
                                selectedDirectoryPart = part
                                expandedParts = expandedParts + part
                                expandedChapters = expandedChapters + unit.id
                                pendingScrollChapter = unit.id
                            },
                        )
                    }
                    partGroups.forEach { (part, partUnits) ->
                        val partExpanded = part in expandedParts
                        item(key = "part-$part") {
                            PartDirectoryHeader(
                                partTitle = part,
                                chapterCount = partUnits.size,
                                questionCount = partUnits.sumOf { unit -> data.questionsOfUnit(book.id, unit.id).size },
                                expanded = partExpanded,
                                onClick = {
                                    selectedDirectoryPart = part
                                    expandedParts = if (partExpanded) expandedParts - part else expandedParts + part
                                },
                            )
                        }
                        if (partExpanded) {
                            items(partUnits, key = { it.id }) { unit ->
                                val index = units.indexOfFirst { it.id == unit.id }.coerceAtLeast(0)
                        val uqs = data.questionsOfUnit(book.id, unit.id)
                        val uAnswered = uqs.count { data.progress[it.uid]?.attempts ?: 0 > 0 }
                        val uAttempts = uqs.sumOf { data.progress[it.uid]?.attempts ?: 0 }
                        val uCorrect = uqs.sumOf { data.progress[it.uid]?.correctCount ?: 0 }
                        val uAccuracy = if (uAttempts == 0) null else (uCorrect * 100f / uAttempts).roundToInt()
                                val uKpCount = if (directory.isNotEmpty()) {
                                    directory.count { unit.id in it.chapterIds }
                                } else {
                                    kps.count { it.unitId == unit.id }
                                }
                                ChapterDirectoryCard(
                                    unit = unit,
                                    index = index,
                                    questionCount = uqs.size,
                                    answered = uAnswered,
                                    accuracy = uAccuracy,
                                    knowledgePointCount = uKpCount,
                                    expanded = unit.id in expandedChapters,
                                    onToggle = {
                                        expandedChapters = if (unit.id in expandedChapters) {
                                            expandedChapters - unit.id
                                        } else {
                                            expandedChapters + unit.id
                                        }
                                    },
                                    onStart = {
                                        if (uqs.isEmpty()) {
                                            onMessage("该单元暂无题目")
                                        } else {
                                            setupScope = PracticeScope(
                                                kind = ScopeKind.UNIT,
                                                id = book.id,
                                                secondaryId = unit.id,
                                                title = shortUnitTitle(unit.title),
                                                subtitle = "《${book.displayTitle}》${book.bankLabel.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()} · ${uqs.size} 题",
                                            )
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                if (moduleIds.isNotEmpty()) {
                    item { Spacer(Modifier.height(4.dp)) }
                    item {
                        SectionHeader(title = "覆盖模块", subtitle = "点击模块可进行同模块联刷，含本册题目")
                    }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 10.dp, padding = PaddingValues(14.dp)) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                moduleIds.forEach { moduleId ->
                                    val module = data.moduleById(moduleId)
                                    val title = data.bookModule(book.id, moduleId)?.title ?: module?.title ?: moduleId
                                    val moduleQuestionCount = data.questionsOfBookModule(book.id, moduleId).size
                                    val moduleSeriesCount = data.moduleSeriesKeys(moduleId).size
                                    val tone = categoryTone(moduleId)
                                    Row(
                                        modifier = Modifier
                                            .clip(ArtShapes.pill)
                                            .background(tone.main.copy(alpha = 0.13f))
                                            .border(1.dp, tone.main.copy(alpha = 0.16f), ArtShapes.pill)
                                            .clickable {
                                                if (moduleQuestionCount == 0) {
                                                    onMessage("该模块暂无题目")
                                                } else {
                                                    setupScope = PracticeScope(
                                                        kind = ScopeKind.MODULE,
                                                        id = moduleId,
                                                        title = title,
                                                        subtitle = "同模块联刷 · 覆盖 $moduleSeriesCount 套教材 · ${data.questionsOfModule(moduleId).size} 题",
                                                    )
                                                }
                                            }
                                            .padding(horizontal = 11.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(title, style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold), color = tone.main)
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            "$moduleQuestionCount 题",
                                            style = ArtType.Caption2,
                                            color = colors.labelSecondary,
                                        )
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
                        if (book.editionLine.isNotBlank()) {
                            InfoLine("出版信息", book.editionLine)
                        }
                        if (book.isbn.isNotBlank()) InfoLine("ISBN", book.isbn)
                        if (book.bankLabel.isNotBlank()) InfoLine("题库类型", book.bankLabel)
                        if (book.subtitle.isNotBlank() && book.subtitle != book.bankLabel) InfoLine("版本", book.subtitle)
                        InfoLine("收录情况", "${units.size} 个章节 · ${qs.size} 道题 · $overviewCount 个知识点/主题 · ${moduleIds.size} 个知识模块")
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
                    message = "《${book.displayTitle}》及其 ${qs.size} 道题将从题库移除，相关作答记录、错题与收藏也会同步清理。此操作不可撤销。",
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
private fun ChapterDirectoryNavigator(
    parts: List<Pair<String, List<BookUnit>>>,
    selectedPart: String,
    onSelectPart: (String) -> Unit,
    onSelectChapter: (String, BookUnit) -> Unit,
) {
    val colors = ArtTheme.colors
    val chapters = parts.firstOrNull { it.first == selectedPart }?.second.orEmpty()
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        elevation = 9.dp,
        padding = PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Book, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("快速跳转目录", style = ArtType.Headline, color = colors.labelPrimary)
                Text("先选编，再选章节；点击后定位并展开对应小节", style = ArtType.Caption1, color = colors.labelSecondary)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("编", style = ArtType.Caption2.copy(fontWeight = FontWeight.SemiBold), color = colors.labelSecondary)
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            parts.forEach { (partTitle, _) ->
                val selected = partTitle == selectedPart
                Row(
                    modifier = Modifier
                        .clip(ArtShapes.pill)
                        .background(if (selected) colors.accent.copy(alpha = 0.16f) else colors.fillQuaternary)
                        .border(
                            1.dp,
                            if (selected) colors.accent.copy(alpha = 0.28f) else colors.separator,
                            ArtShapes.pill,
                        )
                        .clickable { onSelectPart(partTitle) }
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = partTitle,
                        style = ArtType.Caption1Medium.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
                        color = if (selected) colors.accent else colors.labelPrimary,
                    )
                }
            }
        }
        if (chapters.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("章", style = ArtType.Caption2.copy(fontWeight = FontWeight.SemiBold), color = colors.labelSecondary)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                chapters.forEach { unit ->
                    Row(
                        modifier = Modifier
                            .clip(ArtShapes.pill)
                            .background(colors.fillQuaternary)
                            .clickable { onSelectChapter(selectedPart, unit) }
                            .padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = unit.title,
                            style = ArtType.Caption1,
                            color = colors.labelPrimary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PartDirectoryHeader(
    partTitle: String,
    chapterCount: Int,
    questionCount: Int,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val colors = ArtTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ArtShapes.cardSmall)
            .background(colors.fillQuaternary)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(34.dp)
                .clip(ArtShapes.pill)
                .background(colors.accent),
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(partTitle, style = ArtType.Headline, color = colors.labelPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("$chapterCount 章 · $questionCount 题", style = ArtType.Caption1, color = colors.labelSecondary)
        }
        Icon(
            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = if (expanded) "收起$partTitle" else "展开$partTitle",
            tint = colors.labelSecondary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun ChapterDirectoryCard(
    unit: BookUnit,
    index: Int,
    questionCount: Int,
    answered: Int,
    accuracy: Int?,
    knowledgePointCount: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    onStart: () -> Unit,
) {
    val colors = ArtTheme.colors
    val tone = categoryTone(unit.id)
    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(start = 8.dp),
        shape = ArtShapes.card,
        elevation = 8.dp,
        padding = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ArtShapes.cardSmall)
                .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onToggle)
                .padding(vertical = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(color = tone.main, size = 40.dp, shape = RoundedCornerShape(13.dp)) {
                Text(
                    text = (index + 1).toString().padStart(2, '0'),
                    style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = tone.main,
                )
            }
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = unit.title,
                    style = ArtType.Headline.copy(fontSize = 16.5.sp),
                    color = colors.labelPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = buildString {
                        append(if (questionCount == 0) "暂无题目" else "$questionCount 题 · 已答 $answered")
                        if (accuracy != null) append(" · 正确率 $accuracy%")
                        if (knowledgePointCount > 0) append(" · $knowledgePointCount 主题")
                        if (unit.sections.isNotEmpty()) append(" · ${unit.sections.size} 节")
                    },
                    style = ArtType.Caption1,
                    color = colors.labelSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "收起${unit.title}" else "展开${unit.title}",
                tint = colors.labelSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
        if (questionCount > 0) {
            Spacer(Modifier.height(10.dp))
            LinearProgressBar(
                progress = answered.toFloat() / questionCount,
                height = 5.dp,
                color = tone.main,
            )
        }
        if (expanded) {
            if (unit.summary.isNotBlank()) {
                Spacer(Modifier.height(11.dp))
                Text(
                    unit.summary,
                    style = ArtType.Footnote,
                    color = colors.labelSecondary,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (unit.sections.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text("小节", style = ArtType.Caption1Medium, color = colors.labelSecondary)
                Spacer(Modifier.height(6.dp))
                unit.sections.forEachIndexed { sectionIndex, section ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = "${sectionIndex + 1}".padStart(2, '0'),
                            style = ArtType.Caption2.copy(fontWeight = FontWeight.Bold),
                            color = tone.main,
                            modifier = Modifier.width(28.dp),
                        )
                        Box(
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .size(4.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(tone.main.copy(alpha = 0.55f)),
                        )
                        Spacer(Modifier.width(8.dp))
                        val split = splitSectionTitle(section)
                        Column(modifier = Modifier.weight(1f)) {
                            if (split.first.isNotBlank()) {
                                Text(split.first, style = ArtType.Caption1Medium, color = colors.labelPrimary)
                            }
                            Text(
                                text = split.second,
                                style = ArtType.Footnote,
                                color = colors.labelSecondary,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            ArtButton(
                text = if (answered == 0) "开始本章练习" else "继续本章练习",
                onClick = onStart,
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Rounded.PlayArrow,
                style = ArtButtonStyle.TINTED,
                size = ButtonSize.MEDIUM,
            )
        }
    }
}

private fun splitSectionTitle(section: String): Pair<String, String> {
    val trimmed = section.trim()
    val space = trimmed.indexOf(' ')
    return if (space > 0 && trimmed.startsWith("第")) {
        trimmed.substring(0, space) to trimmed.substring(space + 1).trim()
    } else {
        "" to trimmed
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
            Text(
                text = book.displayTitle,
                style = ArtType.Title1,
                color = colors.labelPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(7.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                if (book.bankLabel.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(ArtShapes.pill)
                            .background(from.copy(alpha = 0.14f))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = book.bankLabel,
                            style = ArtType.Caption2.copy(fontWeight = FontWeight.SemiBold),
                            color = from,
                        )
                    }
                }
                if (book.subtitle.isNotBlank() && book.subtitle != book.bankLabel) {
                    Text(book.subtitle, style = ArtType.Caption1, color = colors.labelSecondary)
                }
                Text(
                    text = if (book.isDefault) "内置书目" else if (book.source == "github") "GitHub 导入" else "本地导入",
                    style = ArtType.Caption2,
                    color = colors.labelSecondary,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(book.authorsText, style = ArtType.Footnote, color = colors.labelSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (book.editionLine.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(book.editionLine, style = ArtType.Caption1, color = colors.labelSecondary)
            }
            if (book.updatedAt.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text("最后更新 ${book.updatedAt}", style = ArtType.Caption2, color = colors.labelSecondary)
            }

            Spacer(Modifier.height(16.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ArtShapes.cardSmall)
                    .background(colors.fillQuaternary)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("整书进度", style = ArtType.Caption1Medium, color = colors.labelSecondary, modifier = Modifier.weight(1f))
                    Text(
                        "$answered / $questionCount 题 · ${(fraction * 100).roundToInt()}%",
                        style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.labelPrimary,
                    )
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressBar(
                    progress = fraction,
                    height = 6.dp,
                    color = from,
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroStat("$unitCount", "章节", Modifier.weight(1f))
                HeroStat("$questionCount", "题目", Modifier.weight(1f))
                HeroStat("$answered", "已答", Modifier.weight(1f))
                HeroStat(accuracy?.let { "$it%" } ?: "—", "正确率", Modifier.weight(1f))
            }
            Spacer(Modifier.height(16.dp))
            ArtButton(
                text = if (answered == 0) "开始整书练习" else "继续整书练习",
                onClick = onStartBook,
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Rounded.PlayArrow,
                style = ArtButtonStyle.PRIMARY,
                size = ButtonSize.MEDIUM,
            )
        }
    }
}

@Composable
private fun HeroStat(value: String, label: String, modifier: Modifier = Modifier) {
    val colors = ArtTheme.colors
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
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

package com.arthistoryquiz.app.ui.library

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.KnowledgeDirectoryEntry
import com.arthistoryquiz.app.data.model.KnowledgePoint
import com.arthistoryquiz.app.ui.components.ArtButton
import com.arthistoryquiz.app.ui.components.ArtButtonStyle
import com.arthistoryquiz.app.ui.components.ArtBottomSheet
import com.arthistoryquiz.app.ui.components.ArtIconButton
import com.arthistoryquiz.app.ui.components.ArtSearchField
import com.arthistoryquiz.app.ui.components.CollapsingHeader
import com.arthistoryquiz.app.ui.components.EmptyState
import com.arthistoryquiz.app.ui.components.GlassCard
import com.arthistoryquiz.app.ui.components.KnowledgePointDetailBody
import com.arthistoryquiz.app.ui.components.PillTag
import com.arthistoryquiz.app.ui.components.SheetHeader
import com.arthistoryquiz.app.ui.components.SystemBackground
import com.arthistoryquiz.app.ui.components.collapsingHeaderScroll
import com.arthistoryquiz.app.ui.components.navigationBarBottomPadding
import com.arthistoryquiz.app.ui.components.rememberCollapsingHeaderState
import com.arthistoryquiz.app.ui.components.shortUnitTitle
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import com.arthistoryquiz.app.ui.theme.ButtonSize

private data class KnowledgeEntryUi(
    val id: String,
    val title: String,
    val summary: String,
    val sectionTitles: List<String>,
    val chapterTitles: List<String>,
    val atomCount: Int,
    val keyPoints: List<String>,
    val commonConfusions: List<String>,
    val evidenceBoundaries: String,
    val details: List<Pair<String, String>>,
    val legacy: KnowledgePoint? = null,
)

private data class KnowledgeChapterUi(
    val id: String,
    val title: String,
    val entries: List<KnowledgeEntryUi>,
)

private data class KnowledgePartUi(
    val id: String,
    val title: String,
    val chapters: List<KnowledgeChapterUi>,
)

private data class KnowledgeSearchEntry(
    val part: KnowledgePartUi,
    val chapter: KnowledgeChapterUi,
    val entry: KnowledgeEntryUi,
)

private fun buildKnowledgeHierarchy(
    data: BankData,
    bookId: String,
    units: List<com.arthistoryquiz.app.data.model.BookUnit>,
    legacyPoints: List<KnowledgePoint>,
): List<KnowledgePartUi> {
    val directory = data.knowledgeDirectoryOfBook(bookId)
    if (directory.isNotEmpty()) {
        return directory
            .groupBy { it.partTitle.ifBlank { "未分编" } }
            .entries
            .mapIndexed { partIndex, (partTitle, partEntries) ->
                val chapters = partEntries
                    .groupBy { entry ->
                        entry.chapterTitles.firstOrNull()?.takeIf { it.isNotBlank() }
                            ?: entry.chapterIds.firstOrNull()
                            ?: "未分章"
                    }
                    .entries
                    .mapIndexed { chapterIndex, (chapterTitle, entries) ->
                        // Synthetic groups such as 编导言 / 编级综合 share referenced chapterIds
                        // with real chapters, so the UI key must include its group position.
                        val chapterId = "$chapterIndex-${chapterTitle.hashCode()}"
                        KnowledgeChapterUi(
                            id = chapterId,
                            title = chapterTitle,
                            entries = entries.sortedBy { it.order }.map { entry ->
                                KnowledgeEntryUi(
                                    id = entry.id,
                                    title = entry.title,
                                    summary = entry.summary,
                                    sectionTitles = entry.sectionTitles,
                                    chapterTitles = entry.chapterTitles,
                                    atomCount = entry.atomCount,
                                    keyPoints = entry.keyPoints,
                                    commonConfusions = entry.commonConfusions,
                                    evidenceBoundaries = entry.evidenceBoundaries,
                                    details = entry.details.map { it.title to it.text },
                                )
                            },
                        )
                    }
                KnowledgePartUi(
                    id = "part-$partIndex-${partTitle.hashCode()}",
                    title = partTitle,
                    chapters = chapters,
                )
            }
    }

    val unitById = units.associateBy { it.id }
    val grouped = legacyPoints.groupBy { it.unitId.orEmpty() }
    val orderedUnitIds = (units.map { it.id } + grouped.keys.filter { it !in unitById }).distinct()
    return listOf(
        KnowledgePartUi(
            id = "legacy",
            title = "知识点目录",
            chapters = orderedUnitIds.mapNotNull { unitId ->
                val entries = grouped[unitId].orEmpty()
                if (entries.isEmpty()) return@mapNotNull null
                val unit = unitById[unitId]
                KnowledgeChapterUi(
                    id = unitId.ifBlank { "other" },
                    title = unit?.title?.let(::shortUnitTitle) ?: "未分单元",
                    entries = entries.map { kp ->
                        KnowledgeEntryUi(
                            id = kp.id,
                            title = kp.title,
                            summary = kp.summary,
                            sectionTitles = kp.path.takeLast(1),
                            chapterTitles = listOfNotNull(unit?.title),
                            atomCount = 0,
                            keyPoints = kp.keyPoints,
                            commonConfusions = emptyList(),
                            evidenceBoundaries = "",
                            details = emptyList(),
                            legacy = kp,
                        )
                    },
                )
            },
        )
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KnowledgePointsScreen(
    bookId: String,
    data: BankData,
    onBack: () -> Unit,
    onOpenEntry: (String) -> Unit,
) {
    val colors = ArtTheme.colors
    BackHandler(onBack = onBack)
    val book = data.bookById(bookId)
    val units = remember(data.units, bookId) { data.unitsOfBook(bookId) }
    val legacyPoints = remember(data.knowledgePoints, bookId) {
        data.knowledgePoints.filter { it.bookId == bookId }
    }
    val hierarchy = remember(data.knowledgeDirectory, data.knowledgePoints, bookId, units) {
        buildKnowledgeHierarchy(data, bookId, units, legacyPoints)
    }
    val allPartIds = hierarchy.map { it.id }.toSet()
    val allChapterIds = hierarchy.flatMap { part -> part.chapters.map { "${part.id}::${it.id}" } }.toSet()

    var selectedPartId by remember(bookId) { mutableStateOf(hierarchy.firstOrNull()?.id.orEmpty()) }
    var expandedParts by remember(bookId) {
        mutableStateOf(hierarchy.firstOrNull()?.id?.let(::setOf) ?: emptySet())
    }
    var expandedChapters by remember(bookId) { mutableStateOf(emptySet<String>()) }
    var pendingJump by remember(bookId) { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var showSearchSheet by rememberSaveable { mutableStateOf(false) }
    val headerState = rememberCollapsingHeaderState()
    val listState = rememberLazyListState()

    val allEntries = remember(hierarchy) {
        hierarchy.flatMap { part ->
            part.chapters.flatMap { chapter ->
                chapter.entries.map { entry ->
                    KnowledgeSearchEntry(part, chapter, entry)
                }
            }
        }
    }
    val searchResults = remember(allEntries, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) emptyList() else allEntries.filter { result ->
            val entry = result.entry
            entry.title.lowercase().contains(q) ||
                entry.summary.lowercase().contains(q) ||
                entry.keyPoints.any { it.lowercase().contains(q) } ||
                entry.commonConfusions.any { it.lowercase().contains(q) } ||
                entry.evidenceBoundaries.lowercase().contains(q) ||
                entry.details.any { (title, text) ->
                    title.lowercase().contains(q) || text.lowercase().contains(q)
                } ||
                entry.sectionTitles.any { it.lowercase().contains(q) } ||
                entry.chapterTitles.any { it.lowercase().contains(q) } ||
                result.chapter.title.lowercase().contains(q) ||
                result.part.title.lowercase().contains(q)
        }
    }
    val visibleHierarchy = hierarchy
    val selectedPart = hierarchy.firstOrNull { it.id == selectedPartId }
        ?: hierarchy.firstOrNull()

    fun targetIndex(target: String, partsExpanded: Set<String>, chaptersExpanded: Set<String>): Int {
        var index = 1
        hierarchy.forEach { part ->
            if (target == "part:${part.id}") return index
            index += 1
            if (part.id in partsExpanded) {
                part.chapters.forEach { chapter ->
                    val chapterKey = "${part.id}::${chapter.id}"
                    if (target == "chapter:$chapterKey") return index
                    index += 1
                    if (chapterKey in chaptersExpanded) {
                        index += chapter.entries.size
                    }
                }
            }
        }
        return 0
    }

    LaunchedEffect(pendingJump, expandedParts, expandedChapters, visibleHierarchy) {
        val target = pendingJump ?: return@LaunchedEffect
        val index = targetIndex(target, expandedParts, expandedChapters)
        if (index > 0) listState.animateScrollToItem(index, scrollOffset = -10)
        pendingJump = null
    }

    SystemBackground(modifier = Modifier.collapsingHeaderScroll(headerState)) {
        Column(modifier = Modifier.fillMaxSize()) {
            CollapsingHeader(
                title = "知识点总览",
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
                    if (hierarchy.isNotEmpty()) {
                        val allExpanded = expandedParts.containsAll(allPartIds) &&
                            expandedChapters.containsAll(allChapterIds)
                        ArtButton(
                            text = if (allExpanded) "全部收起" else "全部展开",
                            onClick = {
                                query = ""
                                if (allExpanded) {
                                    expandedParts = emptySet()
                                    expandedChapters = emptySet()
                                } else {
                                    expandedParts = allPartIds
                                    expandedChapters = allChapterIds
                                }
                            },
                            style = ArtButtonStyle.TINTED,
                            size = ButtonSize.SMALL,
                        )
                        Spacer(Modifier.width(6.dp))
                        ArtIconButton(
                            icon = Icons.Rounded.Search,
                            contentDescription = "搜索知识点",
                            onClick = {
                                query = ""
                                showSearchSheet = true
                            },
                            style = ArtButtonStyle.GLASS,
                            size = 36.dp,
                            iconSize = 17.dp,
                        )
                    }
                },
            )

            when {
                hierarchy.isEmpty() -> EmptyState(
                    icon = Icons.Rounded.SearchOff,
                    title = "暂无知识点",
                    message = "该书目包尚未提供知识点目录。",
                    actionText = "返回",
                    onAction = onBack,
                    modifier = Modifier.padding(top = 30.dp),
                )
                visibleHierarchy.isEmpty() -> EmptyState(
                    icon = Icons.Rounded.SearchOff,
                    title = "没有找到相关知识点",
                    message = "换一个关键词试试，例如作者名、作品名或时代。",
                )
                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 2.dp,
                        bottom = navigationBarBottomPadding() + 28.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    item(key = "knowledge-directory") {
                        KnowledgeDirectoryJumpPanel(
                            parts = visibleHierarchy,
                            selectedPart = selectedPart,
                            onSelectPart = { part ->
                                query = ""
                                selectedPartId = part.id
                                expandedParts = expandedParts + part.id
                                pendingJump = "part:${part.id}"
                            },
                            onSelectChapter = { part, chapter ->
                                query = ""
                                selectedPartId = part.id
                                expandedParts = expandedParts + part.id
                                val key = "${part.id}::${chapter.id}"
                                expandedChapters = expandedChapters + key
                                pendingJump = "chapter:$key"
                            },
                        )
                    }

                    visibleHierarchy.forEach { part ->
                        val partExpanded = part.id in expandedParts
                        item(key = "part-${part.id}") {
                            KnowledgePartHeader(
                                part = part,
                                expanded = partExpanded,
                                onClick = {
                                    expandedParts = if (part.id in expandedParts) {
                                        expandedParts - part.id
                                    } else {
                                        expandedParts + part.id
                                    }
                                    selectedPartId = part.id
                                },
                            )
                        }
                        if (partExpanded) {
                            part.chapters.forEach { chapter ->
                                val chapterKey = "${part.id}::${chapter.id}"
                                val chapterExpanded = chapterKey in expandedChapters
                                item(key = "chapter-$chapterKey") {
                                    KnowledgeChapterHeader(
                                        chapter = chapter,
                                        expanded = chapterExpanded,
                                        onClick = {
                                            expandedChapters = if (chapterKey in expandedChapters) {
                                                expandedChapters - chapterKey
                                            } else {
                                                expandedChapters + chapterKey
                                            }
                                        },
                                    )
                                }
                                if (chapterExpanded) {
                                    items(chapter.entries, key = { "entry-$chapterKey-${it.id}" }) { entry ->
                                        KnowledgeEntryCard(
                                            entry = entry,
                                            onClick = { onOpenEntry(entry.id) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSearchSheet) {
        KnowledgeSearchSheet(
            query = query,
            onQueryChange = { query = it },
            results = searchResults,
            onDismiss = {
                showSearchSheet = false
                query = ""
            },
            onOpenEntry = { entryId ->
                showSearchSheet = false
                query = ""
                onOpenEntry(entryId)
            },
        )
    }
}

@Composable
private fun KnowledgeSearchSheet(
    query: String,
    onQueryChange: (String) -> Unit,
    results: List<KnowledgeSearchEntry>,
    onDismiss: () -> Unit,
    onOpenEntry: (String) -> Unit,
) {
    val colors = ArtTheme.colors
    ArtBottomSheet(onDismissRequest = onDismiss, scrollable = true) {
        SheetHeader(
            title = "搜索知识点",
            subtitle = "搜索知识主题、要点、易混点、小节或正文",
            trailing = {
                ArtIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "关闭搜索",
                    onClick = onDismiss,
                    style = ArtButtonStyle.GLASS,
                    size = 36.dp,
                    iconSize = 17.dp,
                )
            },
        )
        ArtSearchField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = "输入知识主题、人物、作品或关键词",
        )
        Spacer(Modifier.height(14.dp))
        when {
            query.trim().isEmpty() -> Text(
                text = "输入关键词后，将在知识主题标题、摘要、核心要点、易混点、小节与正文中搜索，匹配文字会以黄色背景标出。",
                style = ArtType.Subheadline,
                color = colors.labelSecondary,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 18.dp),
            )
            results.isEmpty() -> EmptyState(
                icon = Icons.Rounded.SearchOff,
                title = "没有找到相关知识点",
                message = "换一个关键词试试，例如作者名、作品名或时代。",
            )
            else -> {
                Text(
                    text = "找到 ${results.size} 个知识主题",
                    style = ArtType.Footnote,
                    color = colors.labelSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                )
                Spacer(Modifier.height(8.dp))
                results.forEach { result ->
                    KnowledgeSearchResultRow(
                        result = result,
                        query = query.trim(),
                        onClick = { onOpenEntry(result.entry.id) },
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
private fun KnowledgeSearchResultRow(
    result: KnowledgeSearchEntry,
    query: String,
    onClick: () -> Unit,
) {
    val colors = ArtTheme.colors
    val entry = result.entry
    val snippet = searchSnippet(result, query)
    val highlightBackground = if (colors.dark) {
        Color(0xFFFFD54F).copy(alpha = 0.48f)
    } else {
        Color(0xFFFFF176)
    }
    val highlightText = colors.labelPrimary
    GlassCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        elevation = 8.dp,
        padding = PaddingValues(14.dp),
    ) {
        HighlightedKnowledgeText(
            text = entry.title,
            query = query,
            style = ArtType.Headline,
            color = colors.labelPrimary,
            highlightBackground = highlightBackground,
            highlightColor = highlightText,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = listOf(
                result.part.title,
                result.chapter.title,
            ).filter { it.isNotBlank() }.joinToString(" · "),
            style = ArtType.Caption1,
            color = colors.labelSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (snippet.isNotBlank()) {
            Spacer(Modifier.height(7.dp))
            HighlightedKnowledgeText(
                text = snippet,
                query = query,
                style = ArtType.Subheadline,
                color = colors.labelSecondary,
                highlightBackground = highlightBackground,
                highlightColor = highlightText,
                maxLines = 4,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (entry.sectionTitles.isNotEmpty()) {
                Text(
                    text = splitHierarchyLabel(entry.sectionTitles.first()).second,
                    style = ArtType.Caption2,
                    color = colors.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            Text("查看", style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold), color = colors.accent)
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.accent, modifier = Modifier.size(17.dp))
        }
    }
}

@Composable
private fun HighlightedKnowledgeText(
    text: String,
    query: String,
    style: androidx.compose.ui.text.TextStyle,
    color: Color,
    highlightBackground: Color,
    highlightColor: Color,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(
        text = highlightKnowledgeMatches(text, query, highlightBackground, highlightColor),
        style = style,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

private fun highlightKnowledgeMatches(
    text: String,
    query: String,
    highlightBackground: Color,
    highlightColor: Color,
): AnnotatedString {
    val needle = query.trim()
    if (needle.isEmpty()) return AnnotatedString(text)
    val lowerText = text.lowercase()
    val lowerNeedle = needle.lowercase()
    return buildAnnotatedString {
        var cursor = 0
        while (cursor < text.length) {
            val match = lowerText.indexOf(lowerNeedle, cursor)
            if (match < 0) {
                append(text.substring(cursor))
                break
            }
            if (match > cursor) append(text.substring(cursor, match))
            withStyle(
                SpanStyle(
                    background = highlightBackground,
                    color = highlightColor,
                    fontWeight = FontWeight.SemiBold,
                ),
            ) {
                append(text.substring(match, (match + needle.length).coerceAtMost(text.length)))
            }
            cursor = (match + needle.length).coerceAtMost(text.length)
        }
    }
}

private fun searchSnippet(result: KnowledgeSearchEntry, query: String): String {
    val needle = query.trim().lowercase()
    val entry = result.entry
    val candidates = buildList {
        if (entry.summary.isNotBlank()) add(entry.summary)
        addAll(entry.keyPoints)
        addAll(entry.commonConfusions)
        if (entry.evidenceBoundaries.isNotBlank()) add(entry.evidenceBoundaries)
        entry.details.forEach { (title, text) -> add("$title：$text") }
    }
    return candidates.firstOrNull { it.lowercase().contains(needle) }
        ?: entry.summary.ifBlank { entry.keyPoints.firstOrNull().orEmpty() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KnowledgeDirectoryJumpPanel(
    parts: List<KnowledgePartUi>,
    selectedPart: KnowledgePartUi?,
    onSelectPart: (KnowledgePartUi) -> Unit,
    onSelectChapter: (KnowledgePartUi, KnowledgeChapterUi) -> Unit,
) {
    val colors = ArtTheme.colors
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        elevation = 9.dp,
        padding = PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Book, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("跳转目录", style = ArtType.Headline, color = colors.labelPrimary)
                Text(
                    "${parts.sumOf { it.chapters.sumOf { chapter -> chapter.entries.size } }} 个知识主题 · ${parts.size} 个编级目录",
                    style = ArtType.Caption1,
                    color = colors.labelSecondary,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("编", style = ArtType.Caption2.copy(fontWeight = FontWeight.SemiBold), color = colors.labelSecondary)
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            parts.forEach { part ->
                val selected = part.id == selectedPart?.id
                Row(
                    modifier = Modifier
                        .clip(ArtShapes.pill)
                        .background(if (selected) colors.accent.copy(alpha = 0.16f) else colors.fillQuaternary)
                        .border(
                            1.dp,
                            if (selected) colors.accent.copy(alpha = 0.28f) else colors.separator,
                            ArtShapes.pill,
                        )
                        .clickable(role = Role.Button) { onSelectPart(part) }
                        .padding(horizontal = 11.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = part.title,
                        style = ArtType.Caption1Medium.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        color = if (selected) colors.accent else colors.labelPrimary,
                    )
                }
            }
        }
        if (selectedPart != null) {
            Spacer(Modifier.height(12.dp))
            Text("章", style = ArtType.Caption2.copy(fontWeight = FontWeight.SemiBold), color = colors.labelSecondary)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                selectedPart.chapters.forEach { chapter ->
                    Row(
                        modifier = Modifier
                            .clip(ArtShapes.pill)
                            .background(colors.fillQuaternary)
                            .clickable(role = Role.Button) { onSelectChapter(selectedPart, chapter) }
                            .padding(horizontal = 11.dp, vertical = 7.dp),
                    ) {
                        Text(chapter.title, style = ArtType.Caption1, color = colors.labelPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun KnowledgePartHeader(
    part: KnowledgePartUi,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val colors = ArtTheme.colors
    val split = splitHierarchyLabel(part.title)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ArtShapes.cardSmall)
            .background(colors.fillQuaternary)
            .clickable(role = Role.Button, onClick = onClick)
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
            if (split.first.isNotBlank()) {
                Text(split.first, style = ArtType.Caption1Medium, color = colors.accent)
            }
            Text(
                split.second,
                style = ArtType.Headline,
                color = colors.labelPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${part.chapters.size} 章 · ${part.chapters.sumOf { it.entries.size }} 个主题",
                style = ArtType.Caption1,
                color = colors.labelSecondary,
            )
        }
        Icon(
            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = if (expanded) "收起${split.second}" else "展开${split.second}",
            tint = colors.labelSecondary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun KnowledgeChapterHeader(
    chapter: KnowledgeChapterUi,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val colors = ArtTheme.colors
    val split = splitHierarchyLabel(chapter.title)
    val sectionPreview = chapter.entries
        .flatMap { it.sectionTitles }
        .distinct()
        .take(3)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp)
            .clip(ArtShapes.cardSmall)
            .background(colors.groupedSecondary)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            if (split.first.isNotBlank()) {
                Text(split.first, style = ArtType.Caption2.copy(fontWeight = FontWeight.SemiBold), color = colors.labelSecondary)
            }
            Text(
                split.second,
                style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.labelPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text("${chapter.entries.size} 个知识主题", style = ArtType.Caption1, color = colors.labelSecondary)
            if (sectionPreview.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    sectionPreview.joinToString(" · "),
                    style = ArtType.Caption2,
                    color = colors.labelTertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = if (expanded) "收起${split.second}" else "展开${split.second}",
            tint = colors.labelSecondary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun KnowledgeEntryCard(
    entry: KnowledgeEntryUi,
    onClick: () -> Unit,
) {
    val colors = ArtTheme.colors
    GlassCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp),
        elevation = 8.dp,
        padding = PaddingValues(15.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    entry.legacy?.let { legacy ->
                        PillTag(
                            text = legacy.importance,
                            color = when (legacy.priority) {
                                3 -> colors.red
                                2 -> colors.orange
                                else -> colors.green
                            },
                        )
                        PillTag(text = "难度 ${legacy.effectiveDifficulty}", color = colors.indigo)
                    }
                    if (entry.sectionTitles.isNotEmpty()) {
                        entry.sectionTitles.take(2).forEach { section ->
                            PillTag(text = splitHierarchyLabel(section).second, color = colors.accent)
                        }
                    }
                    if (entry.chapterTitles.size > 1) PillTag(text = "跨章", color = colors.purple)
                    if (entry.atomCount > 0) PillTag(text = "${entry.atomCount} 个原子", color = colors.labelSecondary)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = entry.title,
                    style = ArtType.Title3.copy(fontSize = 18.sp, lineHeight = 25.sp),
                    color = colors.labelPrimary,
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "进入${entry.title}详情",
                tint = colors.labelTertiary,
                modifier = Modifier.padding(top = 3.dp).size(20.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text("点击查看完整知识主题", style = ArtType.Caption1Medium, color = colors.accent)
    }
}

private fun splitHierarchyLabel(raw: String): Pair<String, String> {
    val trimmed = raw.trim()
    val space = trimmed.indexOf(' ')
    return if (space > 0 && trimmed.startsWith("第")) {
        trimmed.substring(0, space) to trimmed.substring(space + 1).trim()
    } else {
        "" to trimmed
    }
}

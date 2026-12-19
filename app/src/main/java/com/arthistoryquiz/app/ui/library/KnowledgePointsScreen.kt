package com.arthistoryquiz.app.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.KnowledgePoint
import com.arthistoryquiz.app.ui.components.ArtButton
import com.arthistoryquiz.app.ui.components.ArtButtonStyle
import com.arthistoryquiz.app.ui.components.ArtIconButton
import com.arthistoryquiz.app.ui.components.ArtSearchField
import com.arthistoryquiz.app.ui.components.SystemBackground
import com.arthistoryquiz.app.ui.components.EmptyState
import com.arthistoryquiz.app.ui.components.GlassCard
import com.arthistoryquiz.app.ui.components.KnowledgePointDetailBody
import com.arthistoryquiz.app.ui.components.PillTag
import com.arthistoryquiz.app.ui.components.glassSurface
import com.arthistoryquiz.app.ui.components.navigationBarBottomPadding
import com.arthistoryquiz.app.ui.components.shortUnitTitle
import com.arthistoryquiz.app.ui.components.statusBarTopPadding
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import com.arthistoryquiz.app.ui.theme.ButtonSize
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KnowledgePointsScreen(
    bookId: String,
    data: BankData,
    onBack: () -> Unit,
) {
    val colors = ArtTheme.colors
    BackHandler(onBack = onBack)
    val book = data.bookById(bookId)
    val units = remember(data.units, bookId) { data.unitsOfBook(bookId) }
    val unitOrder = remember(units) { units.withIndex().associate { it.value.id to it.index } }
    val allKps = remember(data.knowledgePoints, bookId, units) {
        data.knowledgePoints.filter { it.bookId == bookId }.sortedWith(
            compareBy(
                { unitOrder[it.unitId] ?: Int.MAX_VALUE },
                { it.id.substringAfterLast("-s", "").toIntOrNull() ?: Int.MAX_VALUE },
                { it.id },
            ),
        )
    }
    val unitTitle = remember(units) { units.associate { it.id to shortUnitTitle(it.title) } }
    var expanded by remember(bookId) { mutableStateOf(allKps.map { it.id }.toSet()) }
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(allKps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) allKps else allKps.filter { kp ->
            kp.title.lowercase().contains(q) ||
                kp.summary.lowercase().contains(q) ||
                kp.content.lowercase().contains(q) ||
                kp.keywords.any { it.lowercase().contains(q) } ||
                (unitTitle[kp.unitId]?.lowercase()?.contains(q) == true)
        }
    }
    val avgDifficulty = if (allKps.isEmpty()) 0 else allKps.map { it.effectiveDifficulty }.average().roundToInt()
    val filteredGroups = remember(filtered, units) {
        val grouped = filtered.groupBy { it.unitId.orEmpty() }
        units.mapNotNull { unit -> grouped[unit.id]?.let { unit to it } } +
            (grouped[""]?.let { listOf(null to it) } ?: emptyList())
    }

    SystemBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 14.dp, end = 18.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArtIconButton(
                    icon = Icons.Rounded.ArrowBack,
                    contentDescription = "返回",
                    onClick = onBack,
                    style = ArtButtonStyle.GLASS,
                    size = 42.dp,
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("知识点总览", style = ArtType.Title2, color = colors.labelPrimary)
                    Text(
                        text = book?.let { "${allKps.size} 个知识点 · 平均难度 $avgDifficulty" } ?: "书目不存在",
                        style = ArtType.Caption1,
                        color = colors.labelSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (allKps.isNotEmpty()) {
                    ArtButton(
                        text = if (expanded.size >= allKps.size) "全部收起" else "全部展开",
                        onClick = {
                            expanded = if (expanded.size >= allKps.size) emptySet() else allKps.map { it.id }.toSet()
                        },
                        style = ArtButtonStyle.TINTED,
                        size = ButtonSize.SMALL,
                    )
                }
            }

            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                ArtSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "搜索知识点标题、关键词或正文",
                )
                Spacer(Modifier.height(10.dp))
            }

            if (allKps.isEmpty()) {
                EmptyState(
                    icon = Icons.Rounded.SearchOff,
                    title = "暂无知识点",
                    message = "该书目包尚未包含 AI 整理的知识点内容。",
                    actionText = "返回",
                    onAction = onBack,
                    modifier = Modifier.padding(top = 30.dp),
                )
            } else if (filtered.isEmpty()) {
                EmptyState(
                    icon = Icons.Rounded.SearchOff,
                    title = "没有找到相关知识点",
                    message = "换一个关键词试试，例如作者名、作品名或时代。",
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 2.dp,
                        bottom = navigationBarBottomPadding() + 28.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    filteredGroups.forEach { (unit, kps) ->
                        item(key = "unit-${unit?.id ?: "other"}") {
                            Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp)) {
                                if (!unit?.part.isNullOrBlank()) {
                                    Text(unit!!.part, style = ArtType.Caption1Medium, color = colors.accent)
                                    Spacer(Modifier.height(2.dp))
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = unit?.title ?: "未分单元",
                                        style = ArtType.Title3,
                                        color = colors.labelPrimary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text("${kps.size} 个知识点", style = ArtType.Caption1, color = colors.labelSecondary)
                                }
                            }
                        }
                        items(kps, key = { it.uid }) { kp ->
                            val isExpanded = kp.id in expanded
                            KnowledgePointCard(
                                kp = kp,
                                data = data,
                                unitTitle = kp.unitId?.let { unitTitle[it] } ?: "未分单元",
                                relatedQuestions = data.questions.count { it.bookId == kp.bookId && kp.id in it.knowledgePoints },
                                expanded = isExpanded,
                                onToggle = {
                                    expanded = if (isExpanded) expanded - kp.id else expanded + kp.id
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun dedupeExpandedContent(summary: String, content: String): String {
    val base = summary.trimEnd('…', '.', '。').trim()
    val paragraphs = content.split("\n\n")
    if (paragraphs.size > 1 && paragraphs[0].startsWith("核心概述：")) {
        val overview = paragraphs[0].removePrefix("核心概述：").trim()
        val probe = base.take(24)
        if (probe.isNotEmpty() && (overview.startsWith(probe) || base.startsWith(overview.take(24)))) {
            return paragraphs.drop(1).joinToString("\n\n").trim()
        }
    }
    if (base.isNotEmpty() && content.startsWith(base)) {
        return content.removePrefix(base).trimStart(' ', '\n', '，', '。', '；', '：')
    }
    return content
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KnowledgePointCard(
    kp: KnowledgePoint,
    data: BankData,
    unitTitle: String,
    relatedQuestions: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val colors = ArtTheme.colors
    val difficulty = kp.effectiveDifficulty
    val difficultyColor = when {
        difficulty >= 80 -> colors.red
        difficulty >= 60 -> colors.orange
        else -> colors.green
    }
    GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 8.dp, padding = PaddingValues(15.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PillTag(text = unitTitle, color = colors.accent)
                    PillTag(
                        text = kp.importance,
                        color = when (kp.priority) {
                            3 -> colors.red
                            2 -> colors.orange
                            else -> colors.green
                        },
                    )
                    PillTag(text = "难度 $difficulty", color = difficultyColor)
                    if (relatedQuestions > 0) PillTag(text = "关联 $relatedQuestions 题", color = colors.indigo)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = kp.title,
                    style = ArtType.Title3.copy(fontSize = 18.sp, lineHeight = 25.sp),
                    color = colors.labelPrimary,
                )
                if (kp.summary.isNotBlank()) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = kp.summary,
                        style = ArtType.Subheadline.copy(fontSize = 15.sp, lineHeight = 22.sp),
                        color = colors.labelSecondary,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            ArtIconButton(
                icon = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "收起${kp.title}" else "展开${kp.title}",
                onClick = onToggle,
                style = ArtButtonStyle.GLASS,
                size = 34.dp,
                iconSize = 18.dp,
            )
        }
        if (expanded) {
            val detail = dedupeExpandedContent(kp.summary, kp.content.ifBlank { kp.summary })
            KnowledgePointDetailBody(
                knowledgePoint = kp,
                data = data,
                includeSummary = false,
                showMeta = false,
            )
            if (detail.isNotBlank() && detail != kp.summary && kp.keyPoints.isEmpty()) {
                Spacer(Modifier.height(10.dp))
                Box(modifier = Modifier.fillMaxWidth().height(0.6.dp).background(colors.separator))
                Spacer(Modifier.height(10.dp))
                Text(
                    text = detail,
                    style = ArtType.Subheadline.copy(fontSize = 15.sp, lineHeight = 24.sp),
                    color = colors.labelPrimary,
                )
            } else if (kp.content.isBlank() && kp.summary.isBlank()) {
                Spacer(Modifier.height(8.dp))
                Text("该知识点暂无详细展开内容。", style = ArtType.Footnote, color = colors.labelTertiary)
            }
        }
    }
}

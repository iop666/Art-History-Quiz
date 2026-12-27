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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.KnowledgeDirectoryEntry
import com.arthistoryquiz.app.ui.components.ArtButtonStyle
import com.arthistoryquiz.app.ui.components.ArtIconButton
import com.arthistoryquiz.app.ui.components.CollapsingHeader
import com.arthistoryquiz.app.ui.components.EmptyState
import com.arthistoryquiz.app.ui.components.GlassCard
import com.arthistoryquiz.app.ui.components.KnowledgePointDetailBody
import com.arthistoryquiz.app.ui.components.PillTag
import com.arthistoryquiz.app.ui.components.SystemBackground
import com.arthistoryquiz.app.ui.components.collapsingHeaderScroll
import com.arthistoryquiz.app.ui.components.navigationBarBottomPadding
import com.arthistoryquiz.app.ui.components.rememberCollapsingHeaderState
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KnowledgeDirectoryDetailScreen(
    bookId: String,
    entryId: String,
    data: BankData,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val colors = ArtTheme.colors
    val entry = data.knowledgeDirectoryOfBook(bookId).firstOrNull { it.id == entryId }
    val legacy = data.knowledgePointByLocalId(bookId, entryId)
    val headerState = rememberCollapsingHeaderState()

    SystemBackground(modifier = Modifier.collapsingHeaderScroll(headerState)) {
        Column(modifier = Modifier.fillMaxSize()) {
            CollapsingHeader(
                title = if (entry != null) "知识主题" else "知识点详情",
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
            )
            when {
                entry != null -> KnowledgeDirectoryEntryPage(entry, colors = colors)
                legacy != null -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 8.dp,
                        bottom = navigationBarBottomPadding() + 30.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            elevation = 10.dp,
                            padding = PaddingValues(16.dp),
                        ) {
                            Text(
                                legacy.title,
                                style = ArtType.Title1,
                                color = colors.labelPrimary,
                            )
                            if (legacy.summary.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(legacy.summary, style = ArtType.Body, color = colors.labelSecondary)
                            }
                        }
                    }
                    item {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            elevation = 8.dp,
                            padding = PaddingValues(16.dp),
                        ) {
                            KnowledgePointDetailBody(
                                knowledgePoint = legacy,
                                data = data,
                                includeSummary = false,
                            )
                        }
                    }
                }
                else -> EmptyState(
                    icon = Icons.Rounded.ArrowBack,
                    title = "知识主题不存在",
                    message = "该主题可能随书目包更新已被替换。",
                    actionText = "返回目录",
                    onAction = onBack,
                    modifier = Modifier.padding(top = 30.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KnowledgeDirectoryEntryPage(
    entry: KnowledgeDirectoryEntry,
    colors: com.arthistoryquiz.app.ui.theme.ArtColors,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 8.dp,
            bottom = navigationBarBottomPadding() + 30.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                elevation = 12.dp,
                padding = PaddingValues(17.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (entry.partTitle.isNotBlank()) PillTag(entry.partTitle, color = colors.accent)
                    entry.chapterTitles.take(2).forEach { PillTag(it, color = colors.indigo) }
                    if (entry.chapterTitles.size > 2) {
                        PillTag("+${entry.chapterTitles.size - 2} 章", color = colors.labelSecondary)
                    }
                    if (entry.atomCount > 0) {
                        PillTag("${entry.atomCount} 个知识原子", color = colors.labelSecondary)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    entry.title,
                    style = ArtType.Title1.copy(fontSize = 28.sp, lineHeight = 35.sp),
                    color = colors.labelPrimary,
                )
                if (entry.summary.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        entry.summary,
                        style = ArtType.Body.copy(fontSize = 16.sp, lineHeight = 25.sp),
                        color = colors.labelSecondary,
                    )
                }
            }
        }

        if (entry.chapterTitles.size > 1) {
            item {
                DetailTextCard(
                    title = "跨章范围",
                    text = entry.chapterTitles.joinToString(" / "),
                )
            }
        }
        if (entry.sectionTitles.isNotEmpty()) {
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = 7.dp,
                    padding = PaddingValues(15.dp),
                ) {
                    DetailHeading("对应小节")
                    entry.sectionTitles.forEach { section ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(colors.accent),
                            )
                            Spacer(Modifier.width(9.dp))
                            Text(section, style = ArtType.Subheadline, color = colors.labelPrimary)
                        }
                    }
                }
            }
        }
        if (entry.keyPoints.isNotEmpty()) {
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = 7.dp,
                    padding = PaddingValues(15.dp),
                ) {
                    DetailHeading("核心要点")
                    entry.keyPoints.forEachIndexed { index, point ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                "${index + 1}.",
                                style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.accent,
                                modifier = Modifier.width(24.dp),
                            )
                            Text(
                                point,
                                style = ArtType.Subheadline,
                                color = colors.labelPrimary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
        entry.details.forEach { detail ->
            item(key = "detail-${detail.title}") {
                DetailTextCard(detail.title, detail.text)
            }
        }
        if (entry.commonConfusions.isNotEmpty()) {
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = 6.dp,
                    padding = PaddingValues(15.dp),
                    colorTop = colors.orange.copy(alpha = 0.11f),
                    colorBottom = colors.orange.copy(alpha = 0.06f),
                ) {
                    DetailHeading("易混点")
                    entry.commonConfusions.forEach { item ->
                        Text(
                            "· $item",
                            style = ArtType.Subheadline,
                            color = colors.labelPrimary,
                            modifier = Modifier.padding(vertical = 3.dp),
                        )
                    }
                }
            }
        }
        if (entry.evidenceBoundaries.isNotBlank()) {
            item {
                DetailTextCard("证据边界", entry.evidenceBoundaries)
            }
        }
    }
}

@Composable
private fun DetailTextCard(title: String, text: String) {
    val colors = ArtTheme.colors
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        elevation = 6.dp,
        padding = PaddingValues(15.dp),
    ) {
        DetailHeading(title)
        Text(
            text,
            style = ArtType.Subheadline.copy(fontSize = 15.sp, lineHeight = 24.sp),
            color = colors.labelPrimary,
        )
    }
}

@Composable
private fun DetailHeading(text: String) {
    Text(
        text,
        style = ArtType.Caption1Medium.copy(fontWeight = FontWeight.SemiBold),
        color = ArtTheme.colors.labelSecondary,
    )
    Spacer(Modifier.height(7.dp))
}

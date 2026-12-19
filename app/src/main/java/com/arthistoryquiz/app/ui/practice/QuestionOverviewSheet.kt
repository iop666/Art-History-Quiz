package com.arthistoryquiz.app.ui.practice

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.ui.components.ArtBottomSheet
import com.arthistoryquiz.app.ui.components.SheetHeader
import com.arthistoryquiz.app.ui.components.pressScale
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType

internal data class QuestionOverviewCell(
    val targetIndex: Int,
    val question: Question,
    val typeOrdinal: Int,
    val background: Color,
    val foreground: Color,
    val isCurrent: Boolean,
)

internal fun groupOverviewCells(
    cells: List<QuestionOverviewCell>,
): List<Pair<QuestionType, List<QuestionOverviewCell>>> = QuestionType.entries.mapNotNull { type ->
    cells.filter { it.question.type == type }.takeIf { it.isNotEmpty() }?.let { type to it }
}

@Composable
internal fun QuestionOverviewSheet(
    subtitle: String,
    cells: List<QuestionOverviewCell>,
    onJump: (Int) -> Unit,
    onDismiss: () -> Unit,
    legend: (@Composable () -> Unit)? = null,
    footer: @Composable ColumnScope.() -> Unit,
) {
    val colors = ArtTheme.colors
    val grouped = remember(cells) { groupOverviewCells(cells) }
    ArtBottomSheet(onDismissRequest = onDismiss) {
        SheetHeader(title = "题目总览", subtitle = subtitle)
        if (legend != null) {
            legend()
            Spacer(Modifier.height(14.dp))
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 56.dp),
            modifier = Modifier.fillMaxWidth().heightIn(max = 390.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            grouped.forEach { (type, typeCells) ->
                item(
                    key = "overview-header-${type.key}",
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(colors.accent))
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = type.label,
                            style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.labelPrimary,
                        )
                        Spacer(Modifier.weight(1f))
                        Text("${typeCells.size} 题", style = ArtType.Caption1, color = colors.labelSecondary)
                    }
                }
                items(typeCells, key = { it.targetIndex }) { cell ->
                    val interaction = remember(cell.targetIndex) { MutableInteractionSource() }
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .pressScale(interaction, pressedScale = 0.93f)
                                .clip(CircleShape)
                                .background(cell.background)
                                .border(
                                    width = if (cell.isCurrent) 2.dp else 1.dp,
                                    color = if (cell.isCurrent) colors.accent else colors.separator,
                                    shape = CircleShape,
                                )
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = { onJump(cell.targetIndex) },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = cell.typeOrdinal.toString(),
                                style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (cell.isCurrent) colors.labelPrimary else cell.foreground,
                            )
                        }
                    }
                }
                item(
                    key = "overview-gap-${type.key}",
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        footer()
    }
}

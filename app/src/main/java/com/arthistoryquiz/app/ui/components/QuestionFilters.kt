package com.arthistoryquiz.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.bankLabel
import com.arthistoryquiz.app.data.model.displayTitle
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import com.arthistoryquiz.app.ui.theme.ButtonSize

enum class QuestionClassification {
    BOOK_DIRECTORY,
    KNOWLEDGE_MODULE,
}

data class QuestionFilterSelection(
    val classification: QuestionClassification = QuestionClassification.BOOK_DIRECTORY,
    val selectedId: String? = null,
)

fun filterQuestions(
    questions: List<Question>,
    data: BankData,
    selection: QuestionFilterSelection,
): List<Question> = when (selection.classification) {
    QuestionClassification.BOOK_DIRECTORY -> selection.selectedId?.let { bookId -> questions.filter { it.bookId == bookId } } ?: questions
    QuestionClassification.KNOWLEDGE_MODULE -> selection.selectedId?.let { moduleId -> questions.filter { moduleId in it.modules } } ?: questions
}

@Composable
fun QuestionFilterBar(
    data: BankData,
    selection: QuestionFilterSelection,
    resultCount: Int,
    availableQuestions: List<Question> = emptyList(),
    onSelectionChange: (QuestionFilterSelection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ArtTheme.colors
    var showSheet by remember { mutableStateOf(false) }
    val bookChoices = remember(data.books, availableQuestions) {
        val availableIds = availableQuestions.map { it.bookId }.toSet()
        data.books.filter { availableIds.isEmpty() || it.id in availableIds }.map { book ->
            book.id to listOfNotNull(
                book.displayTitle,
                book.bankLabel.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
        }
    }
    val moduleChoices = remember(data.modules, availableQuestions) {
        val moduleIds = availableQuestions.flatMap { it.modules }.toSet()
        val pool = if (moduleIds.isEmpty()) data.modules else data.modules.filter { it.id in moduleIds }
        pool.sortedWith(compareBy({ it.order }, { it.title })).map { it.id to it.title }
    }
    val currentLabel = when {
        selection.selectedId == null -> if (selection.classification == QuestionClassification.BOOK_DIRECTORY) "全部书目" else "全部知识点模块"
        selection.classification == QuestionClassification.BOOK_DIRECTORY -> {
            val book = data.bookById(selection.selectedId)
            book?.let { listOfNotNull(it.displayTitle, it.bankLabel.takeIf { label -> label.isNotBlank() }).joinToString(" · ") }
                ?: selection.selectedId
        }
        else -> data.moduleTitle(selection.selectedId)
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("当前归类", style = ArtType.Caption1, color = colors.labelSecondary)
            Spacer(Modifier.height(2.dp))
            Text(currentLabel, style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.labelPrimary)
            Spacer(Modifier.height(2.dp))
            Text(
                "$resultCount 道题 · ${if (selection.classification == QuestionClassification.BOOK_DIRECTORY) "按书目" else "按知识模块"}",
                style = ArtType.Caption1,
                color = colors.labelTertiary,
            )
        }
        Spacer(Modifier.width(10.dp))
        ArtButton(
            text = "筛选",
            onClick = { showSheet = true },
            icon = Icons.Rounded.FilterList,
            style = ArtButtonStyle.GLASS,
            size = ButtonSize.SMALL,
        )
    }
    if (showSheet) {
        ArtBottomSheet(onDismissRequest = { showSheet = false }, scrollable = true) {
            SheetHeader(
                title = "筛选题目归类",
                subtitle = "纵向选择归类方式和具体书目或知识模块",
                trailing = {
                    ArtIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "关闭筛选",
                        onClick = { showSheet = false },
                        style = ArtButtonStyle.GLASS,
                        size = 38.dp,
                        iconSize = 17.dp,
                    )
                },
            )
            Text("归类方式", style = ArtType.Caption1Medium, color = colors.labelSecondary, modifier = Modifier.padding(start = 4.dp, bottom = 7.dp))
            GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 6.dp, padding = PaddingValues(0.dp)) {
                FilterChoiceRow(
                    title = "书目目录",
                    subtitle = "按教材与题库归类",
                    selected = selection.classification == QuestionClassification.BOOK_DIRECTORY,
                    onClick = { onSelectionChange(QuestionFilterSelection(QuestionClassification.BOOK_DIRECTORY, null)) },
                )
                GlassDivider(inset = 52.dp)
                FilterChoiceRow(
                    title = "知识点模块",
                    subtitle = "按模块查看跨章节考点",
                    selected = selection.classification == QuestionClassification.KNOWLEDGE_MODULE,
                    onClick = { onSelectionChange(QuestionFilterSelection(QuestionClassification.KNOWLEDGE_MODULE, null)) },
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                if (selection.classification == QuestionClassification.BOOK_DIRECTORY) "选择书目" else "选择知识模块",
                style = ArtType.Caption1Medium,
                color = colors.labelSecondary,
                modifier = Modifier.padding(start = 4.dp, bottom = 7.dp),
            )
            val choices = if (selection.classification == QuestionClassification.BOOK_DIRECTORY) bookChoices else moduleChoices
            GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 6.dp, padding = PaddingValues(0.dp)) {
                FilterChoiceRow(
                    title = "全部",
                    subtitle = "不限制${if (selection.classification == QuestionClassification.BOOK_DIRECTORY) "书目" else "模块"}",
                    selected = selection.selectedId == null,
                    onClick = {
                        onSelectionChange(selection.copy(selectedId = null))
                        showSheet = false
                    },
                )
                choices.forEach { (id, title) ->
                    GlassDivider(inset = 52.dp)
                    FilterChoiceRow(
                        title = title,
                        selected = selection.selectedId == id,
                        onClick = {
                            onSelectionChange(selection.copy(selectedId = id))
                            showSheet = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterChoiceRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    subtitle: String? = null,
) {
    GlassListRow(
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        trailing = { FilterSelectionMark(selected) },
        horizontalPadding = 14.dp,
        verticalPadding = 12.dp,
    )
}

@Composable
private fun FilterSelectionMark(selected: Boolean) {
    val colors = ArtTheme.colors
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(if (selected) colors.accent else colors.fillQuaternary)
            .border(1.dp, if (selected) colors.accent else colors.separator, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = "已选择", tint = Color.White, modifier = Modifier.size(15.dp))
        }
    }
}

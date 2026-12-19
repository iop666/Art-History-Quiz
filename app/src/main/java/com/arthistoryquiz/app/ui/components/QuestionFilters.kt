package com.arthistoryquiz.app.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.Question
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
    onSelectionChange: (QuestionFilterSelection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ArtTheme.colors
    val choices = when (selection.classification) {
        QuestionClassification.BOOK_DIRECTORY -> data.books.map { it.id to it.title }
        QuestionClassification.KNOWLEDGE_MODULE -> data.modules.map { it.id to it.title }
    }
    Column(modifier = modifier.fillMaxWidth()) {
        SegmentedControl(
            items = listOf("书目目录", "知识点模块"),
            selectedIndex = selection.classification.ordinal,
            onSelect = { index ->
                onSelectionChange(QuestionFilterSelection(QuestionClassification.entries[index], null))
            },
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            ArtButton(
                text = "全部",
                onClick = { onSelectionChange(selection.copy(selectedId = null)) },
                style = if (selection.selectedId == null) ArtButtonStyle.TINTED else ArtButtonStyle.PLAIN,
                size = ButtonSize.SMALL,
            )
            choices.forEach { (id, title) ->
                ArtButton(
                    text = title,
                    onClick = { onSelectionChange(selection.copy(selectedId = id)) },
                    style = if (selection.selectedId == id) ArtButtonStyle.TINTED else ArtButtonStyle.PLAIN,
                    size = ButtonSize.SMALL,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = when {
                selection.selectedId == null -> "当前筛选：全部 · $resultCount 题"
                selection.classification == QuestionClassification.BOOK_DIRECTORY -> "当前筛选：书目 / ${data.bookById(selection.selectedId)?.title ?: selection.selectedId} · $resultCount 题"
                else -> "当前筛选：知识点模块 / ${data.moduleTitle(selection.selectedId)} · $resultCount 题"
            },
            style = ArtType.Caption1,
            color = colors.labelSecondary,
        )
    }
}

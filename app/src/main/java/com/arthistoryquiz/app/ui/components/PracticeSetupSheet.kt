package com.arthistoryquiz.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.PracticeScope
import com.arthistoryquiz.app.domain.PracticePlanner
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import com.arthistoryquiz.app.ui.theme.ButtonSize

private data class CountOption(val label: String, val value: Int?)

private fun countOptions(total: Int): List<CountOption> {
    val options = mutableListOf<CountOption>()
    when {
        total > 20 -> {
            options += CountOption("10 题", 10)
            options += CountOption("20 题", 20)
            options += CountOption("全部 $total 题", null)
        }
        total > 10 -> {
            options += CountOption("10 题", 10)
            options += CountOption("全部 $total 题", null)
        }
        else -> options += CountOption("全部 $total 题", null)
    }
    return options
}

@Composable
fun PracticeSetupSheet(
    scope: PracticeScope,
    data: BankData,
    onDismiss: () -> Unit,
    onStart: (count: Int?, shuffle: Boolean) -> Unit,
    onBlockedMessage: ((String) -> Unit)? = null,
) {
    val colors = ArtTheme.colors
    val total = remember(scope, data) { PracticePlanner.countQuestions(data, scope) }
    val options = remember(total) { countOptions(total) }
    var countIndex by remember(scope, total) { mutableIntStateOf(0) }
    var orderIndex by remember(scope) { mutableIntStateOf(0) }
    val selectedOption = options.getOrNull(countIndex.coerceIn(0, options.lastIndex)) ?: CountOption("全部 $total 题", null)
    val bookCount = remember(scope, data) {
        PracticePlanner.filterQuestions(data, scope).map { it.bookId }.distinct().size
    }

    ArtBottomSheet(onDismissRequest = onDismiss) {
        SheetHeader(
            title = scope.title,
            subtitle = scope.subtitle.ifBlank {
                when (scope.kind) {
                    com.arthistoryquiz.app.data.model.ScopeKind.MODULE -> "覆盖 $bookCount 本书 · 共 $total 题"
                    else -> "共 $total 题"
                }
            },
        )
        if (total == 0) {
            EmptyState(
                icon = Icons.Rounded.PlayArrow,
                title = "这里暂时没有题目",
                message = "可以切换其他章节或考试范围，或前往设置导入新的书目包。",
                actionText = "返回",
                onAction = onDismiss,
            )
            return@ArtBottomSheet
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(com.arthistoryquiz.app.ui.theme.ArtShapes.cardSmall, elevation = 4.dp)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("练习范围", style = ArtType.Caption1Medium, color = colors.labelSecondary)
                Spacer(Modifier.weight(1f))
                Text("共 $total 题", style = ArtType.Caption1Medium, color = colors.accent)
            }
            Text(
                text = when (scope.kind) {
                    com.arthistoryquiz.app.data.model.ScopeKind.EXAM -> "按考试类型筛选真题风格练习，每题附逐条出处解析。"
                    com.arthistoryquiz.app.data.model.ScopeKind.BOOK -> "覆盖整本书的全部示例题，适合系统回顾。"
                    com.arthistoryquiz.app.data.model.ScopeKind.UNIT -> "聚焦单个章节或单元，逐题巩固知识点。"
                    com.arthistoryquiz.app.data.model.ScopeKind.MODULE -> "同一知识模块跨书联刷，对比不同教材的表述与共同考点。"
                    com.arthistoryquiz.app.data.model.ScopeKind.WRONG -> "重做最近一次作答错误的题目，答对后自动移出错题本。"
                    com.arthistoryquiz.app.data.model.ScopeKind.FAVORITES -> "集中练习已收藏的题目，查漏补缺。"
                    else -> "开始一组新的练习。"
                },
                style = ArtType.Footnote,
                color = colors.labelSecondary,
            )
        }
        Spacer(Modifier.height(16.dp))
        Text("题量", style = ArtType.Caption1Medium, color = colors.labelSecondary, modifier = Modifier.padding(start = 4.dp, bottom = 7.dp))
        SegmentedControl(
            items = options.map { it.label },
            selectedIndex = countIndex.coerceIn(0, options.lastIndex),
            onSelect = { countIndex = it },
        )
        Spacer(Modifier.height(16.dp))
        Text("出题顺序", style = ArtType.Caption1Medium, color = colors.labelSecondary, modifier = Modifier.padding(start = 4.dp, bottom = 7.dp))
        SegmentedControl(
            items = listOf("随机顺序", "顺序练习"),
            selectedIndex = orderIndex,
            onSelect = { orderIndex = it },
        )
        if (scope.kind == com.arthistoryquiz.app.data.model.ScopeKind.WRONG) {
            Spacer(Modifier.height(12.dp))
            Text(
                "错题按最近答错时间排列；重新答对后，该题会从错题本移出并计入掌握进度。",
                style = ArtType.Footnote,
                color = colors.labelSecondary,
            )
        }
        Spacer(Modifier.height(22.dp))
        ArtButton(
            text = "开始练习 · ${selectedOption.label}",
            onClick = {
                if (total == 0) onBlockedMessage?.invoke("该范围暂无题目") else onStart(selectedOption.value, orderIndex == 0)
            },
            icon = Icons.Rounded.PlayArrow,
            modifier = Modifier.fillMaxWidth(),
            size = ButtonSize.LARGE,
        )
    }
}

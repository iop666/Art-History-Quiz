package com.arthistoryquiz.app.domain

import com.arthistoryquiz.app.data.model.BankData
import java.time.LocalDate
import java.time.ZonedDateTime

data class DailyKnowledgeItem(
    val uid: String,
    val bookId: String,
    val entryId: String? = null,
    val title: String,
    val summary: String = "",
    val primaryLabel: String = "",
    val secondaryLabel: String = "",
    val tags: List<String> = emptyList(),
    val location: String = "",
)

object DailyKnowledgePlanner {
    const val RefreshHour = 6

    fun cycleDate(now: ZonedDateTime): LocalDate = now.minusHours(RefreshHour.toLong()).toLocalDate()

    fun select(
        data: BankData,
        selectedBookIds: Set<String>,
        now: ZonedDateTime,
    ): DailyKnowledgeItem? {
        val installedIds = data.books.map { it.id }.toSet()
        val requested = selectedBookIds.intersect(installedIds)
        val allowed = if (requested.isEmpty()) installedIds else requested
        val candidates = allowed.flatMap { bookId ->
            val directory = data.knowledgeDirectoryOfBook(bookId).filter {
                it.summary.isNotBlank() || it.keyPoints.isNotEmpty() || it.details.isNotEmpty()
            }
            if (directory.isNotEmpty()) {
                directory.map { entry ->
                    DailyKnowledgeItem(
                        uid = entry.uid,
                        bookId = bookId,
                        entryId = entry.id,
                        title = entry.title,
                        summary = entry.summary.ifBlank { entry.keyPoints.firstOrNull().orEmpty() },
                        primaryLabel = "知识主题",
                        secondaryLabel = entry.atomCount.takeIf { it > 0 }?.let { "$it 个知识原子" }.orEmpty(),
                        location = listOfNotNull(
                            entry.partTitle.takeIf { it.isNotBlank() },
                            entry.chapterTitles.lastOrNull()?.takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                    )
                }
            } else {
                data.knowledgePointsOfBook(bookId)
                    .filter { it.summary.isNotBlank() || it.content.isNotBlank() }
                    .map { point ->
                        DailyKnowledgeItem(
                            uid = point.uid,
                            bookId = bookId,
                            title = point.title,
                            summary = point.summary.ifBlank { point.content },
                            primaryLabel = point.importance,
                            secondaryLabel = "难度 ${point.effectiveDifficulty}",
                            tags = point.keywords.take(3),
                            location = point.path.lastOrNull().orEmpty(),
                        )
                    }
            }
        }
        if (candidates.isEmpty()) return null
        val cycle = cycleDate(now).toEpochDay()
        return candidates.maxWithOrNull(
            compareBy<DailyKnowledgeItem> { stableScore(it.uid, cycle) }.thenBy { it.uid },
        )
    }

    private fun stableScore(uid: String, cycle: Long): Long {
        var value = cycle xor 0x9E3779B97F4A7C15uL.toLong()
        uid.forEach { char ->
            value = (value xor char.code.toLong()) * 0xBF58476D1CE4E5B9uL.toLong()
        }
        value = (value xor (value ushr 27)) * 0x94D049BB133111EBuL.toLong()
        return value xor (value ushr 31)
    }
}

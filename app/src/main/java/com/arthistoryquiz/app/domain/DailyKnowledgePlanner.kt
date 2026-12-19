package com.arthistoryquiz.app.domain

import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.KnowledgePoint
import java.time.LocalDate
import java.time.ZonedDateTime

object DailyKnowledgePlanner {
    const val RefreshHour = 6

    fun cycleDate(now: ZonedDateTime): LocalDate = now.minusHours(RefreshHour.toLong()).toLocalDate()

    fun select(
        data: BankData,
        selectedBookIds: Set<String>,
        now: ZonedDateTime,
    ): KnowledgePoint? {
        val installedIds = data.knowledgePoints.map { it.bookId }.toSet()
        val requested = selectedBookIds.intersect(installedIds)
        val allowed = if (requested.isEmpty()) installedIds else requested
        val candidates = data.knowledgePoints.filter { it.bookId in allowed && (it.summary.isNotBlank() || it.content.isNotBlank()) }
        if (candidates.isEmpty()) return null
        val cycle = cycleDate(now).toEpochDay()
        return candidates.maxWithOrNull(
            compareBy<KnowledgePoint> { stableScore(it.uid, cycle) }.thenBy { it.uid },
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

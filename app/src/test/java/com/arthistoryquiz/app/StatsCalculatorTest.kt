package com.arthistoryquiz.app

import com.arthistoryquiz.app.data.model.Attempt
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.QuestionProgress
import com.arthistoryquiz.app.domain.StatsCalculator
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class StatsCalculatorTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 12, 18)

    private fun ts(date: LocalDate, hour: Int = 10): Long =
        ZonedDateTime.of(date.year, date.monthValue, date.dayOfMonth, hour, 0, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun `empty bank produces zeroed stats and seven empty days`() {
        val stats = StatsCalculator.compute(BankData(), today, zone)
        assertEquals(0, stats.totalAttempts)
        assertEquals(0f, stats.accuracy, 0.0001f)
        assertEquals(7, stats.weekly.size)
        assertEquals(today, stats.weekly.last().date)
        assertEquals(0, stats.weekly.sumOf { it.count })
        assertEquals(0, stats.streakDays)
    }

    @Test
    fun `streak weekly counts and accuracy are aggregated from attempts`() {
        val attempts = listOf(
            attempt(1, LocalDate.of(2026, 12, 14), correct = true, elapsed = 5_000),
            attempt(2, LocalDate.of(2026, 12, 15), correct = false, elapsed = 7_000),
            attempt(3, LocalDate.of(2026, 12, 16), correct = true, elapsed = 6_000),
            attempt(4, LocalDate.of(2026, 12, 17), correct = true, elapsed = 8_000),
            attempt(5, LocalDate.of(2026, 12, 18), correct = false, elapsed = 9_000),
            attempt(6, LocalDate.of(2026, 12, 18), correct = true, elapsed = 11_000),
            // Older streak before a gap
            attempt(7, LocalDate.of(2026, 12, 10), correct = true, elapsed = 4_000),
            attempt(8, LocalDate.of(2026, 12, 11), correct = true, elapsed = 4_000),
            attempt(9, LocalDate.of(2026, 12, 12), correct = true, elapsed = 4_000),
        )
        val data = BankData(
            attempts = attempts,
            progress = mapOf(
                "q1" to QuestionProgress("q1", attempts = 2, correctCount = 2, lastCorrect = true),
                "q2" to QuestionProgress("q2", attempts = 1, correctCount = 0, lastCorrect = false),
            ),
            favorites = setOf("q1"),
        )
        val stats = StatsCalculator.compute(data, today, zone)
        assertEquals(9, stats.totalAttempts)
        assertEquals(7, stats.totalCorrect)
        assertEquals(58_000, stats.totalTimeMs)
        assertEquals(2, stats.answeredDistinct)
        assertEquals(1, stats.masteredCount)
        assertEquals(1, stats.wrongCount)
        assertEquals(1, stats.favoriteCount)
        assertEquals(2, stats.todayCount)
        assertEquals(1, stats.todayCorrect)
        // Current streak: 14,15,16,17,18 = 5 days. Best streak: 10,11,12 = 3, so best = 5.
        assertEquals(5, stats.streakDays)
        assertEquals(5, stats.bestStreakDays)
        assertEquals(7, stats.weekly.size)
        assertEquals(2, stats.weekly.last().count) // today
        assertEquals(1, stats.weekly.first { it.date == LocalDate.of(2026, 12, 14) }.count)
    }

    @Test
    fun `streak still counts when today has no attempts but yesterday does`() {
        val attempts = listOf(
            attempt(1, today.minusDays(1), correct = true, elapsed = 1_000),
            attempt(2, today.minusDays(2), correct = true, elapsed = 1_000),
        )
        val stats = StatsCalculator.compute(BankData(attempts = attempts), today, zone)
        assertEquals(2, stats.streakDays)
        assertEquals(0, stats.todayCount)
    }

    @Test
    fun `best streak is tracked independently of current streak`() {
        val attempts = (1..6).map { i ->
            attempt(i.toLong(), LocalDate.of(2026, 11, 1).plusDays((i - 1).toLong()), correct = true, elapsed = 1_000)
        }
        val stats = StatsCalculator.compute(BankData(attempts = attempts), today, zone)
        assertEquals(0, stats.streakDays)
        assertEquals(6, stats.bestStreakDays)
    }

    @Test
    fun `duration formatters are human readable`() {
        assertEquals("0秒", StatsCalculator.formatDuration(0))
        assertEquals("45秒", StatsCalculator.formatDuration(45_000))
        assertEquals("2分5秒", StatsCalculator.formatDuration(125_000))
        assertEquals("1小时1分", StatsCalculator.formatDuration(3_660_000))
        assertEquals("<1 分钟", StatsCalculator.formatCompactDuration(30_000))
        assertEquals("12 分钟", StatsCalculator.formatCompactDuration(12 * 60_000L))
        assertEquals("2h 5m", StatsCalculator.formatCompactDuration(125 * 60_000L))
    }

    private fun attempt(id: Long, date: LocalDate, correct: Boolean, elapsed: Long): Attempt = Attempt(
        id = id,
        questionUid = "q$id",
        selected = setOf("A"),
        isCorrect = correct,
        elapsedMs = elapsed,
        sessionId = "s$id",
        mode = "RANDOM",
        answeredAt = ts(date),
    )
}

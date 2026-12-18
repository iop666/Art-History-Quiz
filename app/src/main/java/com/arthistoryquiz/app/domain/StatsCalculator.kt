package com.arthistoryquiz.app.domain

import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.DayActivity
import com.arthistoryquiz.app.data.model.LearningStats
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object StatsCalculator {

    fun compute(
        data: BankData,
        today: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): LearningStats {
        val attempts = data.attempts
        if (attempts.isEmpty()) {
            val emptyDays = (6 downTo 0).map { DayActivity(today.minusDays(it.toLong()), 0, 0) }
            return LearningStats(
                wrongCount = data.progress.values.count { it.isWrong },
                favoriteCount = data.favorites.size,
                weekly = emptyDays,
            )
        }

        fun dateOf(ts: Long): LocalDate = Instant.ofEpochMilli(ts).atZone(zone).toLocalDate()
        val byDate = attempts.groupBy { dateOf(it.answeredAt) }
        val todayAttempts = byDate[today].orEmpty()

        val activeDates = byDate.keys
        var currentStreak = 0
        var cursor = if (today in activeDates) today else today.minusDays(1)
        while (cursor in activeDates) {
            currentStreak++
            cursor = cursor.minusDays(1)
        }
        var bestStreak = 0
        var run = 0
        var previous: LocalDate? = null
        for (date in activeDates.sorted()) {
            run = if (previous != null && date == previous.plusDays(1)) run + 1 else 1
            if (run > bestStreak) bestStreak = run
            previous = date
        }

        val weekly = (6 downTo 0).map { offset ->
            val d = today.minusDays(offset.toLong())
            val list = byDate[d].orEmpty()
            DayActivity(date = d, count = list.size, correct = list.count { it.isCorrect })
        }

        return LearningStats(
            totalAttempts = attempts.size,
            totalCorrect = attempts.count { it.isCorrect },
            totalTimeMs = attempts.sumOf { it.elapsedMs },
            answeredDistinct = data.progress.values.count { it.attempts > 0 },
            masteredCount = data.progress.values.count { it.isMastered },
            wrongCount = data.progress.values.count { it.isWrong },
            favoriteCount = data.favorites.size,
            todayCount = todayAttempts.size,
            todayCorrect = todayAttempts.count { it.isCorrect },
            streakDays = currentStreak,
            bestStreakDays = bestStreak,
            weekly = weekly,
        )
    }

    fun formatDuration(ms: Long): String {
        val totalSeconds = (ms / 1000).coerceAtLeast(0)
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return when {
            minutes >= 60 -> "${minutes / 60}小时${minutes % 60}分"
            minutes > 0 -> "${minutes}分${seconds}秒"
            totalSeconds > 0 -> "${seconds}秒"
            else -> "0秒"
        }
    }

    fun formatCompactDuration(ms: Long): String {
        val minutes = ms / 60000
        return when {
            minutes >= 60 -> "${minutes / 60}h ${minutes % 60}m"
            minutes > 0 -> "${minutes} 分钟"
            else -> "<1 分钟"
        }
    }
}

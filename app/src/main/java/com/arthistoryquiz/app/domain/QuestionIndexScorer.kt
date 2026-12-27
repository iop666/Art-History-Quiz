package com.arthistoryquiz.app.domain

import com.arthistoryquiz.app.data.model.Attempt
import com.arthistoryquiz.app.data.model.QuestionProgress

/**
 * Deterministic per-objective-question indices used by weighted selection.
 *
 * Appearance and correctness are stored independently. A switch can disable either factor
 * without erasing or freezing its underlying state.
 */
object QuestionIndexScorer {
    const val INITIAL_APPEARANCE_INDEX = 100
    const val MIN_APPEARANCE_INDEX = 50
    const val APPEARANCE_STEP = 4
    const val CORRECT_APPEARANCE_STEP = 6

    const val INITIAL_MISTAKE_INDEX = 0
    const val ACTIVE_MISTAKE_FLOOR = 5
    const val CORRECT_MISTAKE_STEP = 6
    const val PERSISTENT_WRONG_STEP = 10
    val FIRST_SIX_WRONG_STEPS = intArrayOf(32, 24, 18, 14, 12, 10)

    fun applyAppearance(progress: QuestionProgress, isObjective: Boolean): QuestionProgress {
        if (!isObjective) return progress
        return progress.copy(
            appearanceIndex = (progress.appearanceIndex - APPEARANCE_STEP)
                .coerceIn(MIN_APPEARANCE_INDEX, INITIAL_APPEARANCE_INDEX),
        )
    }

    fun applyAnswer(
        progress: QuestionProgress,
        isCorrect: Boolean,
        isObjective: Boolean,
    ): QuestionProgress {
        val attempts = progress.attempts + 1
        val correctCount = progress.correctCount + if (isCorrect) 1 else 0
        val base = progress.copy(
            attempts = attempts,
            correctCount = correctCount,
            lastCorrect = isCorrect,
        )
        if (!isObjective) return base

        val appearanceIndex = if (isCorrect) {
            (base.appearanceIndex - CORRECT_APPEARANCE_STEP)
                .coerceIn(MIN_APPEARANCE_INDEX, INITIAL_APPEARANCE_INDEX)
        } else {
            base.appearanceIndex.coerceIn(MIN_APPEARANCE_INDEX, INITIAL_APPEARANCE_INDEX)
        }

        if (isCorrect) {
            val mastered = correctCount > 0 && correctCount.toFloat() / attempts >= 0.85f
            val nextMistakeIndex: Int
            val nextWrongCount: Int
            if (mastered) {
                nextMistakeIndex = INITIAL_MISTAKE_INDEX
                nextWrongCount = 0
            } else if (progress.mistakeIndex > 0 || progress.unresolvedWrongCount > 0) {
                nextMistakeIndex = (progress.mistakeIndex - CORRECT_MISTAKE_STEP)
                    .coerceAtLeast(ACTIVE_MISTAKE_FLOOR)
                nextWrongCount = progress.unresolvedWrongCount
            } else {
                nextMistakeIndex = INITIAL_MISTAKE_INDEX
                nextWrongCount = 0
            }
            return base.copy(
                appearanceIndex = appearanceIndex,
                mistakeIndex = nextMistakeIndex,
                unresolvedWrongCount = nextWrongCount,
            )
        }

        val nextWrongCount = progress.unresolvedWrongCount + 1
        val increment = FIRST_SIX_WRONG_STEPS.getOrNull(nextWrongCount - 1) ?: PERSISTENT_WRONG_STEP
        return base.copy(
            appearanceIndex = appearanceIndex,
            mistakeIndex = (progress.mistakeIndex + increment).coerceAtLeast(0),
            unresolvedWrongCount = nextWrongCount,
        )
    }

    fun appearanceFactor(progress: QuestionProgress?): Double =
        ((progress?.appearanceIndex ?: INITIAL_APPEARANCE_INDEX).coerceIn(
            MIN_APPEARANCE_INDEX,
            INITIAL_APPEARANCE_INDEX,
        ) / 100.0)

    fun mistakeFactor(progress: QuestionProgress?): Double =
        1.0 + (progress?.mistakeIndex ?: INITIAL_MISTAKE_INDEX).coerceAtLeast(0) / 50.0

    fun combinedWeight(
        progress: QuestionProgress?,
        prioritizeUnseen: Boolean,
        boostWrongQuestions: Boolean,
    ): Double {
        val appearance = if (prioritizeUnseen) appearanceFactor(progress) else 1.0
        val mistake = if (boostWrongQuestions) mistakeFactor(progress) else 1.0
        return appearance * mistake
    }

    /**
     * Replays legacy history for objective questions that predates stored indices.
     * Each answered attempt is one appearance plus one outcome; each recorded session item
     * contributes an appearance even when it was skipped.
     */
    fun replayLegacyIndices(
        progress: QuestionProgress,
        attempts: List<Attempt>,
        appearanceCount: Int,
    ): QuestionProgress {
        var state = QuestionProgress(questionUid = progress.questionUid)
        repeat(appearanceCount.coerceAtLeast(attempts.size)) {
            state = applyAppearance(state, isObjective = true)
        }
        attempts.sortedBy { it.answeredAt }.forEach { attempt ->
            state = applyAnswer(state, attempt.isCorrect, isObjective = true)
        }
        return progress.copy(
            appearanceIndex = state.appearanceIndex,
            mistakeIndex = state.mistakeIndex,
            unresolvedWrongCount = state.unresolvedWrongCount,
        )
    }
}

package com.arthistoryquiz.app

import com.arthistoryquiz.app.data.model.Attempt
import com.arthistoryquiz.app.data.model.QuestionProgress
import com.arthistoryquiz.app.domain.QuestionIndexScorer
import org.junit.Assert.assertEquals
import org.junit.Test

class QuestionIndexScorerTest {

    @Test
    fun `appearance and correct answer lower separate exposure steps`() {
        var progress = QuestionProgress("q")
        progress = QuestionIndexScorer.applyAppearance(progress, isObjective = true)
        assertEquals(96, progress.appearanceIndex)
        progress = QuestionIndexScorer.applyAnswer(progress, isCorrect = true, isObjective = true)
        assertEquals(90, progress.appearanceIndex)
        assertEquals(1, progress.attempts)
        assertEquals(1, progress.correctCount)
    }

    @Test
    fun `wrong answers increase with diminishing first six steps then continue`() {
        var progress = QuestionProgress("q")
        val expectedMistake = listOf(32, 56, 74, 88, 100, 110, 120, 130)
        expectedMistake.forEachIndexed { index, expected ->
            progress = QuestionIndexScorer.applyAnswer(progress, isCorrect = false, isObjective = true)
            assertEquals(expected, progress.mistakeIndex)
            assertEquals(index + 1, progress.unresolvedWrongCount)
        }
    }

    @Test
    fun `correct answers reduce mistakes more slowly than wrong answers add them`() {
        var progress = QuestionProgress("q")
        progress = QuestionIndexScorer.applyAnswer(progress, isCorrect = false, isObjective = true)
        progress = QuestionIndexScorer.applyAnswer(progress, isCorrect = true, isObjective = true)
        assertEquals(26, progress.mistakeIndex)
        assertEquals(1, progress.unresolvedWrongCount)
        assertEquals(0.5f, progress.accuracy, 0.001f)
    }

    @Test
    fun `eighty five percent accuracy and latest correct resets mistake cycle`() {
        val progress = QuestionProgress(
            questionUid = "q",
            attempts = 6,
            correctCount = 5,
            lastCorrect = false,
            appearanceIndex = 70,
            mistakeIndex = 110,
            unresolvedWrongCount = 6,
        )
        val mastered = QuestionIndexScorer.applyAnswer(progress, isCorrect = true, isObjective = true)
        assertEquals(7, mastered.attempts)
        assertEquals(6, mastered.correctCount)
        assertEquals(0, mastered.mistakeIndex)
        assertEquals(0, mastered.unresolvedWrongCount)

        val below = QuestionIndexScorer.applyAnswer(
            progress.copy(attempts = 6, correctCount = 4),
            isCorrect = true,
            isObjective = true,
        )
        assertEquals(104, below.mistakeIndex)
        assertEquals(6, below.unresolvedWrongCount)
    }

    @Test
    fun `mastered question reopens mistake index after later wrong answer`() {
        val mastered = QuestionProgress(
            questionUid = "q",
            attempts = 20,
            correctCount = 20,
            lastCorrect = true,
            appearanceIndex = 50,
        )
        val reopened = QuestionIndexScorer.applyAnswer(mastered, isCorrect = false, isObjective = true)
        assertEquals(32, reopened.mistakeIndex)
        assertEquals(1, reopened.unresolvedWrongCount)
    }

    @Test
    fun `persistent wrong questions always outweigh a fresh single mistake`() {
        val freshWrong = QuestionProgress(
            questionUid = "fresh",
            attempts = 1,
            correctCount = 0,
            lastCorrect = false,
            appearanceIndex = 96,
            mistakeIndex = 32,
            unresolvedWrongCount = 1,
        )
        val sixWrongAtExposureFloor = QuestionProgress(
            questionUid = "chronic-six",
            attempts = 6,
            correctCount = 0,
            lastCorrect = false,
            appearanceIndex = 50,
            mistakeIndex = 110,
            unresolvedWrongCount = 6,
        )
        val sevenWrongAtExposureFloor = sixWrongAtExposureFloor.copy(
            attempts = 7,
            mistakeIndex = 120,
            unresolvedWrongCount = 7,
        )
        val freshWeight = QuestionIndexScorer.combinedWeight(freshWrong, true, true)
        val sixWeight = QuestionIndexScorer.combinedWeight(sixWrongAtExposureFloor, true, true)
        val sevenWeight = QuestionIndexScorer.combinedWeight(sevenWrongAtExposureFloor, true, true)
        assertEquals(1.5744, freshWeight, 0.0001)
        assertEquals(1.6, sixWeight, 0.0001)
        assertEquals(1.7, sevenWeight, 0.0001)
        assert(sevenWeight > sixWeight)
        assert(sixWeight > freshWeight)
    }

    @Test
    fun `each strategy switch gates only its own factor`() {
        val progress = QuestionProgress(
            questionUid = "q",
            appearanceIndex = 50,
            mistakeIndex = 110,
            unresolvedWrongCount = 6,
        )
        assertEquals(1.6, QuestionIndexScorer.combinedWeight(progress, true, true), 0.0001)
        assertEquals(0.5, QuestionIndexScorer.combinedWeight(progress, true, false), 0.0001)
        assertEquals(3.2, QuestionIndexScorer.combinedWeight(progress, false, true), 0.0001)
        assertEquals(1.0, QuestionIndexScorer.combinedWeight(progress, false, false), 0.0001)
    }

    @Test
    fun `subjective questions never change either index`() {
        val progress = QuestionProgress("q")
        val appeared = QuestionIndexScorer.applyAppearance(progress, isObjective = false)
        val answered = QuestionIndexScorer.applyAnswer(appeared, isCorrect = false, isObjective = false)
        assertEquals(100, answered.appearanceIndex)
        assertEquals(0, answered.mistakeIndex)
        assertEquals(0, answered.unresolvedWrongCount)
    }

    @Test
    fun `legacy replay reconstructs exposure and mistake state from attempts`() {
        val progress = QuestionProgress("q", attempts = 3, correctCount = 1, lastCorrect = false)
        val attempts = listOf(
            Attempt(1, "q", emptySet(), false, 0, "s1", "RANDOM", 1),
            Attempt(2, "q", emptySet(), true, 0, "s1", "RANDOM", 2),
            Attempt(3, "q", emptySet(), false, 0, "s2", "RANDOM", 3),
        )
        val replayed = QuestionIndexScorer.replayLegacyIndices(progress, attempts, appearanceCount = 3)
        assertEquals(82, replayed.appearanceIndex)
        assertEquals(50, replayed.mistakeIndex)
        assertEquals(2, replayed.unresolvedWrongCount)
        assertEquals(progress.attempts, replayed.attempts)
    }
}

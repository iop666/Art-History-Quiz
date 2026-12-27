package com.arthistoryquiz.app

import com.arthistoryquiz.app.data.BookPackageParser
import com.arthistoryquiz.app.data.model.QuestionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.json.JSONObject
import java.io.File

class ObjectiveIntensiveChoiceBankTest {
    @Test
    fun `standard bank quality gate has no unresolved defects`() {
        val report = listOf(
            File("../docs/pilot/objective-intensive/standard_bank_quality_report.json"),
            File("docs/pilot/objective-intensive/standard_bank_quality_report.json"),
        ).firstOrNull(File::isFile) ?: error("standard bank quality report not found")

        val json = JSONObject(report.readText(Charsets.UTF_8))
        assertEquals(1649, json.getInt("questionCount"))
        assertEquals(0, json.getInt("hardErrorCount"))
        assertEquals(0, json.getInt("reviewQueueQuestionCount"))
        assertEquals(0, json.getJSONObject("hardErrorCounts").length())
        assertEquals(0, json.getJSONObject("reviewFlagCounts").length())
    }

    @Test
    fun `objective intensive choice bank imports all six chapters`() {
        val file = listOf(
            File("../docs/pilot/objective-intensive/book-package.json"),
            File("docs/pilot/objective-intensive/book-package.json"),
        ).firstOrNull(File::isFile) ?: error("objective intensive bank not found")

        val pkg = BookPackageParser.parse(file.readText(Charsets.UTF_8))

        assertEquals("cn-art-objective-intensive", pkg.book.id)
        assertEquals(6, pkg.units.size)
        assertEquals(6, pkg.knowledgePoints.size)
        assertEquals(827, pkg.questions.size)
        assertEquals(772, pkg.questions.count { it.type == QuestionType.SINGLE })
        assertEquals(55, pkg.questions.count { it.type == QuestionType.MULTIPLE })
        val expectedByUnit = mapOf(
            "ch1" to 129,
            "ch2" to 75,
            "ch3" to 212,
            "ch4" to 175,
            "ch5" to 172,
            "ch6" to 64,
        )
        expectedByUnit.forEach { (unitId, count) ->
            assertEquals(count, pkg.questions.count { it.unitId == unitId })
        }
        val ids = pkg.questions.map { it.localId }.toSet()
        assertEquals(827, ids.size)

        pkg.questions.forEach { question ->
            assertTrue("${question.uid} missing stem", question.stem.isNotBlank())
            assertFalse("${question.uid} retained underline blank", question.stem.contains("___"))
            assertTrue("${question.uid} missing options", question.options.size in 2..8)
            assertTrue("${question.uid} missing answer", question.answer.isNotEmpty())
            assertTrue("${question.uid} missing explanation", question.explanation.isNotEmpty())
            assertTrue("${question.uid} missing knowledge point", question.knowledgePoints.isNotEmpty())
        }

        val recovered = pkg.questions.single { it.localId == "obj-ch2-007" }
        val recoveredCorrect = recovered.options.single { it.id in recovered.answer }.text
        assertEquals("秦汉时期", recoveredCorrect)

        val sixMethods = pkg.questions.single { it.localId == "obj-ch3-207" }
        assertEquals(5, sixMethods.options.size)
        assertTrue(sixMethods.options.any { it.text == "应物象形" })
        assertEquals(3, sixMethods.answer.size)
    }
}

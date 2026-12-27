package com.arthistoryquiz.app

import com.arthistoryquiz.app.data.BookPackageParser
import com.arthistoryquiz.app.data.model.QuestionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class PilotBookBundleExportTest {

    @Test
    fun `chapter one production pilot export parses completely`() {
        val file = listOf(
            File("../docs/pilot/cn-art-brief/chapter-01/bundle-v2/export/book-package.json"),
            File("docs/pilot/cn-art-brief/chapter-01/bundle-v2/export/book-package.json"),
        ).firstOrNull(File::isFile)
        assumeTrue("Optional local chapter-one production fixture is not installed", file != null)

        val pkg = BookPackageParser.parse(file!!.readText(Charsets.UTF_8))

        assertEquals("cn-art-brief-ch1-pilot", pkg.book.id)
        assertEquals("第一章 史前美术", pkg.units.single().title)
        assertEquals(8, pkg.units.single().sections.size)
        assertEquals(45, pkg.knowledgePoints.size)
        assertEquals(392, pkg.questions.size)

        assertEquals(198, pkg.questions.count { it.type == QuestionType.SINGLE })
        assertEquals(33, pkg.questions.count { it.type == QuestionType.MULTIPLE })
        assertEquals(31, pkg.questions.count { it.type == QuestionType.TRUE_FALSE })
        assertEquals(62, pkg.questions.count { it.type == QuestionType.FILL_BLANK })
        assertEquals(25, pkg.questions.count { it.type == QuestionType.TERM_DEFINITION })
        assertEquals(24, pkg.questions.count { it.type == QuestionType.SHORT_ANSWER })
        assertEquals(19, pkg.questions.count { it.type == QuestionType.ESSAY })

        val kpIds = pkg.knowledgePoints.map { it.id }.toSet()
        val coveredKps = pkg.questions.flatMap { it.knowledgePoints }.toSet()
        assertEquals(kpIds, coveredKps)

        pkg.knowledgePoints.forEach { kp ->
            assertTrue("${kp.id} missing content", kp.summary.isNotBlank() && kp.content.isNotBlank())
            assertTrue("${kp.id} missing hierarchy", kp.path.size >= 2)
            assertTrue("${kp.id} missing key points", kp.keyPoints.isNotEmpty())
            assertTrue("${kp.id} missing excerpt", kp.sourceExcerpt.isNotBlank())
            assertTrue("${kp.id} missing related points", kp.relatedKnowledgePoints.isNotEmpty())
        }

        pkg.questions.forEach { question ->
            assertTrue("${question.uid} missing knowledge point", question.knowledgePoints.isNotEmpty())
            assertTrue("${question.uid} missing explanation", question.explanation.isNotEmpty())
            question.explanation.forEach { point ->
                assertTrue("${question.uid} blank explanation", point.text.isNotBlank())
                assertTrue("${question.uid} missing citations", point.citations.isNotEmpty())
                point.citations.forEach { citation ->
                    assertFalse("${question.uid} missing kp citation", citation.knowledgePointId.isNullOrBlank())
                    assertTrue("${question.uid} missing locator", citation.locator.isNotBlank())
                }
            }
            assertTrue(
                "${question.uid} forbidden stem wording",
                listOf(
                    "符合教材内容",
                    "关于教材",
                    "最适合填入",
                    "填入横线",
                    "横线处应填",
                    "上图",
                    "下图",
                    "左图",
                    "右图",
                )
                    .none { it in question.stem },
            )
            assertFalse("${question.uid} retained underline blank", question.stem.contains("___"))
            if (question.type.isChoice) {
                assertTrue("${question.uid} invalid choice answer", question.answer.isNotEmpty())
            } else {
                assertTrue("${question.uid} missing reference answer", question.referenceAnswer.isNotBlank())
                assertTrue("${question.uid} missing scoring points", question.scoringPoints.isNotEmpty())
            }
        }
    }
}

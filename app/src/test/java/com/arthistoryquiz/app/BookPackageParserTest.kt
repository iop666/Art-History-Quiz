package com.arthistoryquiz.app

import com.arthistoryquiz.app.data.BookPackageParser
import com.arthistoryquiz.app.data.PackageValidationException
import com.arthistoryquiz.app.data.ParsedPackage
import com.arthistoryquiz.app.data.model.ExamType
import com.arthistoryquiz.app.data.model.QuestionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BookPackageParserTest {

    @Test
    fun `bundled default bank parses and keeps every explanation traceable`() {
        val dir = listOf(File("src/main/assets/default-bank"), File("app/src/main/assets/default-bank"))
            .firstOrNull { it.isDirectory }
            ?: error("default-bank assets directory not found")
        val files = dir.listFiles { f -> f.extension == "json" }!!.sortedBy { it.name }
        assertEquals(2, files.size)

        val packages: List<ParsedPackage> = files.map { file ->
            BookPackageParser.parse(file.readText(Charsets.UTF_8), isDefault = true)
        }
        val questions = packages.flatMap { it.questions }
        assertEquals(482, questions.size)
        assertEquals(listOf("cn-art-brief", "world-art-brief"), packages.map { it.book.id })

        // The two default books are fully outlined: every TOC section has a knowledge point.
        val units = packages.flatMap { it.units }
        val knowledgePoints = packages.flatMap { it.knowledgePoints }
        assertEquals(41, units.size)
        assertEquals(174, units.sumOf { it.sections.size })
        assertEquals(174, knowledgePoints.size)
        knowledgePoints.forEach { kp ->
            assertTrue("${kp.uid} missing content", kp.content.isNotBlank() || kp.summary.isNotBlank())
            assertTrue("${kp.uid} invalid difficulty", kp.difficultyIndex in 1..100)
            assertTrue("${kp.uid} missing hierarchy", kp.path.size >= 2)
            assertTrue("${kp.uid} missing importance", kp.importance.isNotBlank() && kp.priority in 1..3)
            assertTrue("${kp.uid} missing key points", kp.keyPoints.isNotEmpty())
            assertTrue("${kp.uid} missing source excerpt", kp.sourceExcerpt.isNotBlank())
            assertTrue("${kp.uid} missing related points", kp.relatedKnowledgePoints.isNotEmpty())
        }
        packages.forEach { pkg -> assertEquals("2026-12-20", pkg.book.updatedAt) }
        val coveredKnowledgePoints = questions.flatMap { it.knowledgePoints }.toSet()
        knowledgePoints.forEach { kp -> assertTrue("${kp.uid} has no question", kp.id in coveredKnowledgePoints) }
        assertEquals(setOf("standard", "advanced", "hard", "trap"), questions.map { it.variant }.toSet())
        assertTrue(questions.none { question -> listOf("上图", "下图", "左图", "右图").any { it in question.stem } })
        questions.forEach { q ->
            assertTrue("${q.uid} invalid difficulty index", q.difficultyIndex in 1..100)
            assertTrue("${q.uid} missing unit", units.any { it.bookId == q.bookId && it.id == q.unitId })
            q.knowledgePoints.forEach { kp ->
                assertTrue("${q.uid} references missing kp $kp", knowledgePoints.any { it.bookId == q.bookId && it.id == kp })
            }
        }

        // Every chapter is covered by at least one question.
        val covered = questions.map { it.unitId }.toSet()
        units.forEach { unit -> assertTrue("unit without question: ${unit.id}", unit.bookId + "::" + unit.id in covered || unit.id in covered) }

        // Every question has at least one key explanation, and every key point cites a source.
        questions.forEach { q ->
            assertTrue("${q.uid} has no explanation", q.explanation.isNotEmpty())
            q.explanation.forEach { point ->
                assertTrue("${q.uid} has explanation without citation", point.citations.isNotEmpty())
                point.citations.forEach { citation ->
                    assertTrue("${q.uid} citation has no locator", citation.locator.isNotBlank())
                    assertTrue("${q.uid} citation has no knowledge point", !citation.knowledgePointId.isNullOrBlank())
                }
            }
            assertTrue("${q.uid} answer invalid", q.answer.isNotEmpty() && q.answer.all { id -> q.options.any { it.id == id } })
        }

        // Question types and exam types are all represented.
        assertEquals(setOf(QuestionType.SINGLE, QuestionType.MULTIPLE, QuestionType.TRUE_FALSE), questions.map { it.type }.toSet())
        assertEquals(ExamType.entries.toSet(), questions.flatMap { it.examTypes }.toSet())

        // Image and cover sources resolve to compressed files shipped in assets.
        val assetRoot = listOf(File("src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }
        val imageQuestions = questions.filter { it.image != null }
        assertEquals(28, imageQuestions.size)
        imageQuestions.forEach { q ->
            val src = q.image!!.src
            assertTrue("unexpected built-in image source: $src", src.startsWith("asset://"))
            val file = File(assetRoot, src.removePrefix("asset://"))
            assertTrue("missing image asset ${file.path}", file.isFile && file.length() > 10_000)
        }
        packages.forEach { pkg ->
            val cover = pkg.book.coverImage
            assertTrue("missing cover image for ${pkg.book.id}", cover != null && cover.startsWith("asset://"))
            val file = File(assetRoot, cover!!.removePrefix("asset://"))
            assertTrue("missing cover asset ${file.path}", file.isFile && file.length() > 5_000)
        }
        // Questions keep answer ids opaque and never embed option letters in ids.
        questions.forEach { q ->
            assertTrue(q.options.all { it.id.startsWith("o") })
            assertTrue(q.answer.all { it.startsWith("o") })
        }

        // Cross-book same-module practice is backed by questions from both books.
        val moduleBooks = questions.flatMap { q -> q.modules.map { it to q.bookId } }.groupBy({ it.first }, { it.second })
            .mapValues { (_, books) -> books.toSet() }
        val crossBookModules = moduleBooks.filterValues { it.size >= 2 }.keys
        assertEquals(9, crossBookModules.size)
        listOf("origins-art", "ancient-civilizations", "religious-art", "portrait-art", "landscape-nature", "printmaking-art", "sculpture-art", "modern-art", "art-theory")
            .forEach { assertTrue("expected cross-book module $it", it in crossBookModules) }
    }

    @Test
    fun `shipped sample book package is a valid installable package`() {
        val file = listOf(File("../samples/book-package/book-package.json"), File("samples/book-package/book-package.json"))
            .first { it.isFile }
        val pkg = BookPackageParser.parse(file.readText(Charsets.UTF_8))
        assertEquals("sample-art-lectures", pkg.book.id)
        assertEquals(2, pkg.questions.size)
        assertEquals(setOf(QuestionType.SINGLE, QuestionType.MULTIPLE), pkg.questions.map { it.type }.toSet())
        val imageFile = File(file.parentFile, pkg.questions.first().image!!.src)
        assertTrue("sample image missing: ${imageFile.path}", imageFile.isFile && imageFile.length() > 10_000)
        pkg.questions.forEach { q ->
            assertTrue(q.explanation.all { it.citations.isNotEmpty() })
        }
        assertTrue("song-yuan-art" in pkg.questions.flatMap { it.modules })
    }

    @Test
    fun `minimal package with own and external citation parses`() {
        val pkg = BookPackageParser.parse(minimalPackage())
        assertEquals("demo-book", pkg.book.id)
        assertEquals(1, pkg.questions.size)
        val q = pkg.questions.single()
        assertEquals("demo-book::q1", q.uid)
        assertEquals(2, q.explanation.size)
        val ownCitation = q.explanation[0].citations.single()
        assertEquals("demo-book", ownCitation.bookId)
        assertTrue(ownCitation.locator.contains("第一单元"))
        val externalCitation = q.explanation[1].citations.single()
        assertEquals("other-book", externalCitation.bookId)
        assertEquals("外部书目", externalCitation.bookTitle)
        assertEquals("第二章 相关论述", externalCitation.locator)
        assertEquals("demo-book-index", q.modules.single())
        assertEquals("示例模块", pkg.modules.first { it.id == "demo-book-index" }.title)
    }

    @Test
    fun `explanation without citations is rejected`() {
        val json = minimalPackage(explanation = """[{"text":"只有结论没有出处"}]""")
        val error = runCatching { BookPackageParser.parse(json) }.exceptionOrNull()
        assertTrue(error is PackageValidationException)
        val message = error!!.message.orEmpty()
        assertTrue(message.contains("citations"))
        assertTrue(message.contains("每条关键解析都必须注明依据"))
    }

    @Test
    fun `single choice with two answers is rejected`() {
        val json = minimalPackage(answer = """["A","B"]""")
        val error = runCatching { BookPackageParser.parse(json) }.exceptionOrNull()
        assertTrue(error is PackageValidationException)
        assertTrue(error!!.message.orEmpty().contains("只能有 1 个正确答案"))
    }

    @Test
    fun `multiple choice requires at least two answers`() {
        val json = minimalPackage(type = "multiple", answer = """["A"]""")
        val error = runCatching { BookPackageParser.parse(json) }.exceptionOrNull()
        assertTrue(error is PackageValidationException)
        assertTrue(error!!.message.orEmpty().contains("多选题至少需要 2 个正确答案"))
    }

    @Test
    fun `subjective question keeps reference answer and scoring points`() {
        val json = minimalPackage(type = "essay", answer = "[]").replace(
            "\"difficulty\": 1,",
            "\"referenceAnswer\":\"参考论述\",\"scoringPoints\":[\"背景\",\"影响\"],\"difficulty\":1,",
        )
        val question = BookPackageParser.parse(json).questions.single()
        assertEquals(QuestionType.ESSAY, question.type)
        assertEquals("参考论述", question.referenceAnswer)
        assertEquals(listOf("背景", "影响"), question.scoringPoints)
    }

    @Test
    fun `unknown unit and unknown exam type are rejected together`() {
        val json = minimalPackage(unitId = "missing-unit", examTypes = """["postgraduate","unknown_exam"]""")
        val error = runCatching { BookPackageParser.parse(json) }.exceptionOrNull()
        assertTrue(error is PackageValidationException)
        val errors = (error as PackageValidationException).errors
        assertTrue(errors.any { it.contains("unitId 不存在") })
        assertTrue(errors.any { it.contains("未知类型") })
        assertFalse(errors.isEmpty())
    }

    @Test
    fun `wrong schema is rejected`() {
        val json = minimalPackage().replace("arthistory.book-package/1", "something/else")
        val error = runCatching { BookPackageParser.parse(json) }.exceptionOrNull()
        assertTrue(error is PackageValidationException)
        assertTrue(error!!.message.orEmpty().contains("schema"))
    }

    private fun minimalPackage(
        type: String = "single",
        answer: String = """["A"]""",
        unitId: String = "u1",
        examTypes: String = """["daily","postgraduate"]""",
        explanation: String = """[
            {"text":"第一单元的核心结论","citations":[{"unitId":"u1","locator":"第一单元 · 第一节"}]},
            {"text":"补充说明","citations":[{"bookId":"other-book","bookTitle":"外部书目","locator":"第二章 相关论述"}]}
        ]""",
    ): String = """
        {
          "schema": "arthistory.book-package/1",
          "book": {
            "id": "demo-book",
            "title": "示例书目",
            "authors": ["示例作者"],
            "publisher": "示例出版社",
            "year": "2026"
          },
          "modules": [
            { "id": "demo-book-index", "title": "示例模块" }
          ],
          "units": [
            { "id": "u1", "title": "第一单元", "modules": ["demo-book-index"] }
          ],
          "questions": [
            {
              "id": "q1",
              "type": "$type",
              "stem": "示例题干",
              "options": [
                { "id": "A", "text": "选项一" },
                { "id": "B", "text": "选项二" }
              ],
              "answer": $answer,
              "difficulty": 1,
              "examTypes": $examTypes,
              "unitId": "$unitId",
              "modules": ["demo-book-index"],
              "explanation": $explanation
            }
          ]
        }
    """.trimIndent()
}

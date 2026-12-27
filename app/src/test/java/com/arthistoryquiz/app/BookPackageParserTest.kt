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
        assertEquals(3, files.size)

        val packages: List<ParsedPackage> = files.map { file ->
            BookPackageParser.parse(file.readText(Charsets.UTF_8), isDefault = true)
        }
        val questions = packages.flatMap { it.questions }
        assertEquals(5723, questions.size)
        assertEquals(
            listOf(
                "art-theory",
                "cn-art-brief-standard",
                "world-art-brief",
            ),
            packages.map { it.book.id },
        )
        val artTheory = packages.first { it.book.id == "art-theory" }
        val standardBank = packages.first { it.book.id == "cn-art-brief-standard" }
        val worldStandard = packages.first { it.book.id == "world-art-brief" }
        assertTrue(packages.none { it.book.bankType == "ai" })
        assertEquals(1181, artTheory.questions.size)
        assertEquals(422, artTheory.questions.count { it.type == QuestionType.FILL_BLANK })
        assertEquals(520, artTheory.questions.count { it.type == QuestionType.SINGLE })
        assertEquals(54, artTheory.questions.count { it.type == QuestionType.MULTIPLE })
        assertEquals(9, artTheory.questions.count { it.type == QuestionType.TERM_DEFINITION })
        assertEquals(5, artTheory.questions.count { it.type == QuestionType.SHORT_ANSWER })
        assertEquals(171, artTheory.questions.count { it.type == QuestionType.ESSAY })
        assertTrue(
            artTheory.questions.all { question ->
                question.knowledgePoints.isNotEmpty() &&
                    question.knowledgePoints.all { kp ->
                        artTheory.knowledgePoints.any { it.id == kp }
                    }
            },
        )
        assertTrue(
            artTheory.questions.all { question ->
                question.explanation.isNotEmpty() &&
                    question.explanation.all { block ->
                        block.citations.isNotEmpty() &&
                            block.citations.all { citation ->
                                val citedPoint = artTheory.knowledgePoints.firstOrNull {
                                    it.id == citation.knowledgePointId
                                }
                                citation.bookTitle == "艺术学概论" &&
                                    citedPoint != null &&
                                    citation.unitId == citedPoint.unitId
                            }
                    }
            },
        )
        assertEquals(2457, standardBank.questions.size)
        assertEquals(2085, worldStandard.questions.size)
        assertEquals(580, worldStandard.questions.count { it.type == QuestionType.SINGLE })
        assertEquals(37, worldStandard.questions.count { it.type == QuestionType.MULTIPLE })
        assertEquals(627, worldStandard.questions.count { it.type == QuestionType.FILL_BLANK })
        assertEquals(282, worldStandard.questions.count { it.type == QuestionType.TERM_DEFINITION })
        assertEquals(242, worldStandard.questions.count { it.type == QuestionType.SHORT_ANSWER })
        assertEquals(317, worldStandard.questions.count { it.type == QuestionType.ESSAY })
        assertEquals("彩插增订版", worldStandard.book.subtitle)
        assertEquals("standard", worldStandard.book.bankType)
        assertEquals("艺术学概论", artTheory.book.title)
        assertEquals("第5版", artTheory.book.subtitle)
        assertEquals("standard", artTheory.book.bankType)
        assertEquals(12, artTheory.units.size)
        assertEquals(11, artTheory.modules.size)
        assertEquals(37, artTheory.knowledgePoints.size)
        assertEquals(195, artTheory.knowledgeDirectory.size)
        assertEquals(48, artTheory.knowledgeDirectory.count { it.partTitle == "上编 艺术总论" })
        assertEquals(81, artTheory.knowledgeDirectory.count { it.partTitle == "中编 艺术种类" })
        assertEquals(54, artTheory.knowledgeDirectory.count { it.partTitle == "下编 艺术系统" })
        assertEquals(12, artTheory.knowledgeDirectory.count { it.partTitle == "全书综合" })
        assertTrue(
            artTheory.knowledgeDirectory.all { entry ->
                entry.partTitle.isNotBlank() &&
                    entry.chapterTitles.isNotEmpty() &&
                    entry.sectionTitles.isNotEmpty() &&
                    entry.summary.isNotBlank() &&
                    entry.keyPoints.isNotEmpty() &&
                    entry.details.isNotEmpty() &&
                    entry.modules.isNotEmpty()
            },
        )
        assertTrue(
            artTheory.knowledgePoints.all { point ->
                point.unitId != null &&
                    point.summary.isNotBlank() &&
                    point.content.isNotBlank() &&
                    point.keyPoints.isNotEmpty() &&
                    point.modules.isNotEmpty() &&
                    point.relatedKnowledgePoints.isNotEmpty()
            },
        )
        assertEquals(8, worldStandard.units.size)
        assertEquals(15, worldStandard.modules.size)
        assertEquals(40, worldStandard.knowledgePoints.size)
        assertEquals(144, worldStandard.knowledgeDirectory.size)
        assertEquals(29, worldStandard.knowledgeDirectory.count { it.partTitle == "全书综合" })
        assertEquals(115, worldStandard.knowledgeDirectory.count { it.partTitle == "外国美术简史" })
        assertTrue(
            worldStandard.knowledgeDirectory.all { entry ->
                entry.partTitle.isNotBlank() &&
                    entry.chapterTitles.isNotEmpty() &&
                    entry.sectionTitles.isNotEmpty() &&
                    entry.summary.isNotBlank() &&
                    entry.keyPoints.isNotEmpty() &&
                    entry.details.isNotEmpty() &&
                    entry.modules.isNotEmpty()
            },
        )
        assertTrue(
            worldStandard.knowledgePoints.all { point ->
                point.unitId != null &&
                    point.summary.isNotBlank() &&
                    point.content.isNotBlank() &&
                    point.keyPoints.isNotEmpty() &&
                    point.modules.isNotEmpty() &&
                    point.relatedKnowledgePoints.isNotEmpty()
            },
        )
        assertEquals("中国美术简史", standardBank.book.title)
        assertEquals("新修订本", standardBank.book.subtitle)
        assertEquals("standard", standardBank.book.bankType)
        assertEquals(182, standardBank.knowledgeDirectory.size)
        assertEquals(12, standardBank.knowledgeDirectory.count { it.partTitle == "全书综合" })
        assertTrue(
            standardBank.knowledgeDirectory.all { entry ->
                entry.partTitle.isNotBlank() &&
                    entry.chapterTitles.isNotEmpty() &&
                    entry.sectionTitles.isNotEmpty() &&
                    entry.summary.isNotBlank() &&
                    entry.keyPoints.isNotEmpty()
            },
        )
        assertTrue(
            standardBank.knowledgeDirectory
                .filter { it.partTitle == "全书综合" }
                .all { entry ->
                    entry.commonConfusions.isNotEmpty() &&
                    entry.evidenceBoundaries.isNotBlank() &&
                    entry.details.isNotEmpty() &&
                    entry.modules.isNotEmpty() &&
                    entry.atomCount > 0
            },
        )
        assertTrue(
            standardBank.knowledgeDirectory
                .filter { it.partTitle == "全书综合" }
                .all { entry ->
                    entry.chapterIds.size >= 2 &&
                        entry.chapterIds.none { it == "cn-book-synthesis" } &&
                        entry.chapterIds.all { id -> standardBank.units.any { it.id == id } }
                },
        )
        assertTrue(
            standardBank.knowledgeDirectory.all { entry ->
                entry.chapterIds.all { id -> standardBank.units.any { it.id == id } }
            },
        )
        val standardObjective = standardBank.questions.filter { it.localId.startsWith("obj-") }
        assertEquals(827, standardObjective.size)
        val restoredFill = standardBank.questions.filter { it.localId.startsWith("objfill-") }
        assertEquals(822, restoredFill.size)
        assertEquals(772, standardObjective.count { it.type == QuestionType.SINGLE })
        assertEquals(55, standardObjective.count { it.type == QuestionType.MULTIPLE })
        assertEquals(913, standardBank.questions.count { it.type == QuestionType.SINGLE })
        assertEquals(57, standardBank.questions.count { it.type == QuestionType.MULTIPLE })
        assertEquals(1006, standardBank.questions.count { it.type == QuestionType.FILL_BLANK })
        assertEquals(261, standardBank.questions.count { it.type == QuestionType.TERM_DEFINITION })
        assertEquals(177, standardBank.questions.count { it.type == QuestionType.SHORT_ANSWER })
        assertEquals(43, standardBank.questions.count { it.type == QuestionType.ESSAY })
        assertEquals(699, standardBank.questions.count { it.localId.startsWith("classic-") })
        assertEquals(109, standardBank.questions.count { it.localId.startsWith("mock-") })
        assertTrue(
            standardBank.questions
                .filter { ExamType.POSTGRADUATE in it.examTypes }
                .all { Regex("(?:19|20)\\d{2}").containsMatchIn(it.examSource) },
        )
        assertTrue(
            worldStandard.questions.all { question ->
                question.examTypes.isNotEmpty() &&
                    question.examSource.isNotBlank() &&
                    question.explanation.all { point ->
                        point.citations.all { citation ->
                            citation.locator.startsWith("《外国美术简史》") &&
                                "标准题库" !in citation.locator
                        }
                    }
            },
        )
        assertTrue(standardBank.questions.none { it.type == QuestionType.TRUE_FALSE })
        assertTrue(standardObjective.filter { it.type == QuestionType.SINGLE }.all { it.options.size == 4 })
        assertTrue(
            restoredFill.all { question ->
                question.type == QuestionType.FILL_BLANK &&
                    question.options.isEmpty() &&
                    question.answer.isEmpty() &&
                    question.referenceAnswer.isNotBlank() &&
                    "（）" in question.stem &&
                    "转选择题" !in question.sourceRef
            },
        )
        assertTrue(standardBank.questions.none { "转选择题" in it.sourceRef })
        assertTrue(
            standardBank.questions.all { question ->
                question.examSource.isNotBlank() &&
                    question.explanation.all { point ->
                        point.citations.all { citation ->
                            citation.locator.startsWith("《中国美术简史》") &&
                                "标准题库" !in citation.locator &&
                                "AI题库" !in citation.locator &&
                                "客观题精炼" !in citation.locator
                        }
                    }
            },
        )
        val standardById = standardBank.questions.associateBy { it.localId }
        mapOf(
            "obj-ch3-088" to ("cn-p3-c3-s1" to "魏晋南北朝书法"),
            "obj-ch3-097" to ("cn-p3-c1-s3" to "画学论著的出现"),
            "obj-ch3-175" to ("cn-p3-c7-s1" to "魏晋南北朝工艺"),
            "obj-ch1-003" to ("cn-p2-c1-s3" to "汉代帛画"),
            "obj-ch1-043" to ("cn-p1-c2-s4" to "书法篆刻艺术"),
            "obj-ch2-075" to ("cn-p2-c4-s2" to "汉代石刻"),
            "obj-ch3-212" to ("cn-p1-c2-s4" to "书法篆刻艺术"),
            "obj-ch4-150" to ("cn-p5-c1-s2" to "明中期文人画与吴门四家"),
            "objfill-ch6-044" to ("cn-p5-c4-s1" to "都城与皇家建筑"),
        ).forEach { (questionId, expected) ->
            val question = standardById.getValue(questionId)
            assertEquals(listOf(expected.first), question.knowledgePoints)
            assertTrue(
                "$questionId citation should identify ${expected.second}",
                question.explanation.flatMap { it.citations }.all { expected.second in it.locator },
            )
        }
        assertTrue(
            standardBank.questions.all { question ->
                question.explanation.all { point ->
                    point.citations.all { citation ->
                        citation.locator.startsWith("《中国美术简史》") &&
                            "转选择题" !in citation.locator &&
                            "标准题库" !in citation.locator &&
                            "客观题精炼" !in citation.locator
                    }
                }
            },
        )
        assertTrue(
            standardObjective.all { question ->
                question.explanation.all { point ->
                    point.citations.all { it.bookId == "cn-art-brief-standard" }
                }
            },
        )
        // The three bundled books keep their full independent outlines.
        val units = packages.flatMap { it.units }
        val knowledgePoints = packages.flatMap { it.knowledgePoints }
        assertEquals(53, units.size)
        assertEquals(211, units.sumOf { it.sections.size })
        assertEquals(211, knowledgePoints.size)
        knowledgePoints.forEach { kp ->
            assertTrue("${kp.uid} missing content", kp.content.isNotBlank() || kp.summary.isNotBlank())
            assertTrue("${kp.uid} invalid difficulty", kp.difficultyIndex in 1..100)
            assertTrue("${kp.uid} missing hierarchy", kp.path.size >= 2)
            assertTrue("${kp.uid} missing importance", kp.importance.isNotBlank() && kp.priority in 1..3)
            assertTrue("${kp.uid} missing key points", kp.keyPoints.isNotEmpty())
            if (kp.bookId.startsWith("cn-art-brief")) {
                assertTrue("${kp.uid} missing source excerpt", kp.sourceExcerpt.isNotBlank())
            }
            assertTrue("${kp.uid} missing related points", kp.relatedKnowledgePoints.isNotEmpty())
        }
        packages.forEach { pkg ->
            val expectedUpdatedAt = when (pkg.book.id) {
                "art-theory" -> "2026-12-26"
                "cn-art-brief-standard" -> "2026-12-24"
                "world-art-brief" -> "2026-12-26"
                else -> error("unexpected bundled book: ${pkg.book.id}")
            }
            assertEquals(
                expectedUpdatedAt,
                pkg.book.updatedAt,
            )
        }
        val standardCoveredKps = standardBank.questions.flatMap { it.knowledgePoints }.toSet()
        assertEquals(132, standardCoveredKps.size)
        assertTrue(
            setOf(
                "original",
                "original_fill",
                "classic_exam",
                "mock_exam",
                "prediction_book",
                "subjective_notes",
            ).all {
                it in questions.map { q -> q.variant }
            },
        )
        assertTrue(questions.none { it.variant == "converted" })
        assertTrue(questions.none { question -> listOf("上图", "下图", "左图", "右图").any { it in question.stem } })
        questions.forEach { q ->
            assertTrue("${q.uid} invalid difficulty index", q.difficultyIndex in 1..100)
            assertTrue("${q.uid} missing unit", units.any { it.bookId == q.bookId && it.id == q.unitId })
            q.knowledgePoints.forEach { kp ->
                assertTrue("${q.uid} references missing kp $kp", knowledgePoints.any { it.bookId == q.bookId && it.id == kp })
            }
        }

        // Every chapter shipped in every package has at least one question.
        packages.filter { it.book.id.startsWith("cn-") && it.questions.isNotEmpty() }.forEach { pkg ->
            val covered = pkg.questions.map { it.unitId }.toSet()
            pkg.units.forEach { unit ->
                assertTrue("unit without question: ${pkg.book.id}::${unit.id}", unit.id in covered)
            }
        }

        // Every question has at least one key explanation, and every key point cites a source.
        questions.forEach { q ->
            assertTrue("${q.uid} has no explanation", q.explanation.isNotEmpty())
            q.explanation.forEach { point ->
                assertTrue("${q.uid} has explanation without citation", point.citations.isNotEmpty())
                point.citations.forEach { citation ->
                    assertTrue("${q.uid} citation has no locator", citation.locator.isNotBlank())
                    assertTrue("${q.uid} citation has no knowledge point", !citation.knowledgePointId.isNullOrBlank())
                    val citedKp = knowledgePoints.single {
                        it.bookId == citation.bookId && it.id == citation.knowledgePointId
                    }
                    assertTrue(
                        "${q.uid} citation knowledge point is not attached to question: ${citedKp.id}",
                        citedKp.id in q.knowledgePoints,
                    )
                    assertTrue(
                        "${q.uid} citation locator does not identify ${citedKp.title}",
                        citedKp.title in citation.locator,
                    )
                }
            }
            if (q.type == QuestionType.FILL_BLANK) {
                assertTrue("${q.uid} fill reference answer missing", q.referenceAnswer.isNotBlank())
                assertTrue("${q.uid} fill still carries choice data", q.options.isEmpty() && q.answer.isEmpty())
            } else if (q.type.isChoice) {
                assertTrue(
                    "${q.uid} answer invalid",
                    q.answer.isNotEmpty() && q.answer.all { id -> q.options.any { it.id == id } },
                )
            } else {
                assertTrue("${q.uid} subjective carries choice data", q.options.isEmpty() && q.answer.isEmpty())
            }
        }

        // Question types and exam types are all represented.
        assertEquals(
            setOf(
                QuestionType.SINGLE,
                QuestionType.MULTIPLE,
                QuestionType.FILL_BLANK,
                QuestionType.TERM_DEFINITION,
                QuestionType.SHORT_ANSWER,
                QuestionType.ESSAY,
            ),
            questions.map { it.type }.toSet(),
        )
        assertEquals(setOf(ExamType.DAILY, ExamType.POSTGRADUATE), questions.flatMap { it.examTypes }.toSet())

        // Image and cover sources resolve to compressed files shipped in assets.
        val assetRoot = listOf(File("src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }
        val imageQuestions = questions.filter { it.image != null }
        assertEquals(0, imageQuestions.size)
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

        // The two postgraduate items in the foreign-art bank intentionally make
        // shared subject modules cross-series now that both textbooks contain questions.
        val seriesByBook = packages.associate { it.book.id to it.book.seriesKey }
        val moduleBooks = questions.flatMap { q ->
            q.modules.map { it to seriesByBook.getValue(q.bookId) }
        }.groupBy({ it.first }, { it.second })
            .mapValues { (_, books) -> books.toSet() }
        val crossBookModules = moduleBooks.filterValues { it.size >= 2 }.keys
        assertTrue("portrait-art" in crossBookModules)
        assertTrue("landscape-nature" in crossBookModules)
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
    fun `subjective question without reference answer remains importable for staged production`() {
        val json = """
            {
              "schema": "arthistory.book-package/1",
              "book": { "id": "demo-book", "title": "示例书目" },
              "modules": [{ "id": "demo", "title": "示例模块" }],
              "units": [{ "id": "u1", "title": "第一章 示例章节", "modules": ["demo"] }],
              "questions": [{
                "id": "q1",
                "type": "essay",
                "stem": "示例论述题",
                "options": [],
                "answer": [],
                "examTypes": ["postgraduate"],
                "unitId": "u1",
                "modules": ["demo"],
                "explanation": [{
                  "text": "本题对应《示例书目》第一章（示例章节）的相关知识点。",
                  "citations": [{"unitId": "u1", "locator": "第一章 示例章节"}]
                }]
              }]
            }
        """.trimIndent()
        val question = BookPackageParser.parse(json).questions.single()
        assertEquals(QuestionType.ESSAY, question.type)
        assertTrue(question.referenceAnswer.isBlank())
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

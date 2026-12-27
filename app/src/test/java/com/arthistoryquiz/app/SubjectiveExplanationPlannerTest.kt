package com.arthistoryquiz.app

import com.arthistoryquiz.app.data.BookPackageParser
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.Book
import com.arthistoryquiz.app.data.model.BookUnit
import com.arthistoryquiz.app.data.model.KnowledgePoint
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.domain.SubjectiveExplanationPlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SubjectiveExplanationPlannerTest {
    @Test
    fun `every bundled subjective question gets location-only explanation`() {
        val dir = listOf(
            File("src/main/assets/default-bank"),
            File("app/src/main/assets/default-bank"),
        ).first { it.isDirectory }
        val packages = dir.listFiles { file -> file.extension == "json" }!!
            .sortedBy { it.name }
            .map { BookPackageParser.parse(it.readText(Charsets.UTF_8), isDefault = true) }
        val data = BankData(
            books = packages.map { it.book },
            units = packages.flatMap { it.units },
            knowledgePoints = packages.flatMap { it.knowledgePoints },
        )
        val subjective = packages.flatMap { it.questions }.filter { !it.type.isObjective }
        assertTrue(subjective.size > 1_000)
        subjective.forEach { question ->
            val lines = SubjectiveExplanationPlanner.build(question, data)
            val storedLines = question.explanation.flatMap { it.text.lines() }.filter { it.isNotBlank() }
            assertTrue("${question.uid} has no explanation", lines.isNotEmpty())
            assertTrue("${question.uid} primary location missing", lines.first().text.startsWith("本题对应《"))
            assertTrue("${question.uid} stored explanation missing", storedLines.isNotEmpty())
            assertTrue("${question.uid} stored explanation is not normalized", storedLines.all { line ->
                line.startsWith("本题对应《") ||
                    line.startsWith("还可能对应《") ||
                    line.startsWith("本题还可能考查：")
            })
            assertTrue(
                "${question.uid} leaked forbidden content",
                (lines.map { it.text } + storedLines).none { line ->
                    listOf("参考答案", "客观题精炼", "标准题库", "AI题库", "经典真题").any { it in line }
                },
            )
            if (question.type == QuestionType.ESSAY) {
                assertTrue("${question.uid} essay prompts missing", lines.any { it.text.startsWith("本题还可能考查：") })
                assertTrue("${question.uid} stored essay prompts missing", storedLines.any { it.startsWith("本题还可能考查：") })
            }
        }
    }

    @Test
    fun `subjective explanation lists primary and related textbook locations only`() {
        val data = BankData(
            books = listOf(Book("cn", "中国美术简史", isDefault = true)),
            units = listOf(
                BookUnit(
                    bookId = "cn",
                    id = "chapter-1",
                    title = "第一章 史前及先秦美术",
                    part = "第一编 史前及先秦美术",
                ),
            ),
            knowledgePoints = listOf(
                KnowledgePoint(
                    uid = "cn::kp-1",
                    bookId = "cn",
                    id = "kp-1",
                    title = "新石器时代的绘画艺术",
                    unitId = "chapter-1",
                    path = listOf("中国美术简史", "第一编 史前及先秦美术", "第一章 史前及先秦美术", "第五节 新石器时代的绘画艺术"),
                    relatedKnowledgePoints = listOf("kp-2"),
                ),
                KnowledgePoint(
                    uid = "cn::kp-2",
                    bookId = "cn",
                    id = "kp-2",
                    title = "新石器时代的雕塑艺术",
                    unitId = "chapter-1",
                    path = listOf("中国美术简史", "第一编 史前及先秦美术", "第一章 史前及先秦美术", "第七节 新石器时代的雕塑艺术"),
                ),
            ),
        )
        val question = subjectiveQuestion(
            type = QuestionType.ESSAY,
            bookId = "cn",
            unitId = "chapter-1",
            knowledgePoints = listOf("kp-1"),
        )
        val lines = SubjectiveExplanationPlanner.build(question, data)
        assertEquals(
            listOf(
                0 to "本题对应《中国美术简史》第一编（史前及先秦美术）第一章（史前及先秦美术）第五节（新石器时代的绘画艺术）的相关知识点。",
                0 to "还可能对应：",
                1 to "《中国美术简史》",
                2 to "第一编（史前及先秦美术）",
                3 to "第一章（史前及先秦美术）",
                4 to "第七节（新石器时代的雕塑艺术）的相关知识点",
                0 to "本题还可能考查：“新石器时代的绘画艺术”、“新石器时代的雕塑艺术”中的要点。",
            ),
            lines.map { it.indent to it.text },
        )
        assertTrue(lines.none { it.text.contains("参考答案") || it.text.contains("客观题精炼") })
    }

    @Test
    fun `subjective explanation omits a missing division`() {
        val data = BankData(
            books = listOf(Book("world", "外国美术简史")),
            units = listOf(BookUnit("world", "chapter-1", "第一章 原始、古代美术")),
            knowledgePoints = listOf(
                KnowledgePoint(
                    uid = "world::kp",
                    bookId = "world",
                    id = "kp",
                    title = "古代埃及美术",
                    unitId = "chapter-1",
                    path = listOf("外国美术简史", "第一章 原始、古代美术", "第三节 古代埃及美术"),
                ),
            ),
        )
        val question = subjectiveQuestion(
            type = QuestionType.TERM_DEFINITION,
            bookId = "world",
            unitId = "chapter-1",
            knowledgePoints = listOf("kp"),
        )
        assertEquals(
            listOf("本题对应《外国美术简史》第一章（原始、古代美术）第三节（古代埃及美术）的相关知识点。"),
            SubjectiveExplanationPlanner.build(question, data).map { it.text },
        )
    }

    @Test
    fun `objective questions do not use subjective explanation planning`() {
        val data = BankData(
            books = listOf(Book("cn", "中国美术简史")),
            units = listOf(BookUnit("cn", "chapter-1", "第一章 史前及先秦美术")),
        )
        val question = subjectiveQuestion(
            type = QuestionType.SINGLE,
            bookId = "cn",
            unitId = "chapter-1",
            knowledgePoints = emptyList(),
        )
        assertTrue(SubjectiveExplanationPlanner.build(question, data).isEmpty())
    }

    private fun subjectiveQuestion(
        type: QuestionType,
        bookId: String,
        unitId: String,
        knowledgePoints: List<String>,
    ) = Question(
        uid = "$bookId::q",
        bookId = bookId,
        localId = "q",
        type = type,
        stem = "示例题",
        options = emptyList(),
        answer = emptySet(),
        unitId = unitId,
        knowledgePoints = knowledgePoints,
        explanation = emptyList(),
        referenceAnswer = "不应显示的参考答案",
    )
}

package com.arthistoryquiz.app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.arthistoryquiz.app.data.model.AnswerMode
import com.arthistoryquiz.app.data.model.PracticeOptions
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Before
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-420dpi")
class BookHierarchyTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()
    private val out = File("build/outputs/screenshots").apply { mkdirs() }

    @Before
    fun setUp() {
        System.setProperty("roborazzi.test.record", "true")
    }

    private fun waitText(text: String, substring: Boolean = false) {
        rule.waitUntil(timeoutMillis = 20_000) {
            rule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun clickText(text: String, substring: Boolean = false) {
        waitText(text, substring)
        rule.onAllNodesWithText(text, substring = substring)[0].performClick()
        rule.waitForIdle()
    }

    @Test
    fun standardBankUsesKnowledgeBaseHierarchyAndPureBookTitle() {
        waitText("艺术史刷题")
        clickText("题库")
        clickText("书目")
        clickText("中国美术简史")
        waitText("书目详情")
        waitText("182 个知识主题", substring = true)
        waitText("快速跳转目录")
        waitText("整书进度")
        rule.waitForIdle()
        rule.onRoot().captureRoboImage(File(out, "29-book-detail-hierarchy.png").absolutePath)

        clickText("打开层级知识目录", substring = true)
        waitText("知识点总览")
        waitText("跳转目录")
        waitText("182 个知识主题", substring = true)
        waitText("第一编 史前及先秦美术")
        rule.onNodeWithContentDescription("搜索知识点").performClick()
        rule.waitForIdle()
        waitText("匹配文字会以黄色背景标出", substring = true)
        rule.onNode(hasSetTextAction()).performTextInput("审美")
        waitText("找到 ", substring = true)
        rule.onNodeWithContentDescription("关闭搜索").performClick()
        rule.waitForIdle()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage(File(out, "29b-knowledge-directory.png").absolutePath)

        clickText("第一章 史前及先秦美术")
        waitText("史前美术的起源、实用与审美")
        clickText("史前美术的起源、实用与审美")
        waitText("知识主题")
        waitText("核心要点")
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("证据边界"))
        waitText("证据边界")

        rule.waitForIdle()
        rule.onRoot().captureRoboImage(File(out, "30-knowledge-entry-detail.png").absolutePath)
    }

    @Test
    fun artTheoryUsesStandardBankPresentationAndOpensKnowledgeDirectory() {
        waitText("艺术史刷题")
        clickText("题库")
        clickText("书目")
        clickText("艺术学概论")
        waitText("书目详情")
        waitText("标准题库")
        waitText("整书进度")
        waitText("0 / 1181 题", substring = true)
        waitText("开始整书练习")
        clickText("打开层级知识目录", substring = true)
        waitText("知识点总览")
        waitText("195 个知识主题", substring = true)
        waitText("上编 艺术总论")
    }

    @Test
    fun settingsCanSelectBookPackageForIndexReset() {
        waitText("艺术史刷题")
        clickText("设置")
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("重置题目指数"))
        rule.waitForIdle()
        clickText("重置题目指数")
        waitText("只重置客观题的抽题指数", substring = true)
        clickText("全选")
        waitText("重置已选", substring = true)
        clickText("重置已选", substring = true)
        waitText("重置题目指数？")
        waitText("作答次数、正确率、错题本、收藏和历史成绩不会改变", substring = true)
        clickText("取消")
        rule.waitForIdle()
    }

    @Test
    fun recordsBookDirectoriesOpenDedicatedHierarchyPages() {
        val app: ArtHistoryQuizApp = ApplicationProvider.getApplicationContext()
        val repository = app.container.repository
        runBlocking {
            withTimeout(20_000) { repository.ready.first { it } }
            val question = repository.data.value.questions.first {
                it.bookId == "cn-art-brief-standard"
            }
            val session = repository.createSessionFromQuestions(
                mode = "CUSTOM",
                title = "记录层级测试",
                subtitle = "",
                questions = listOf(question),
                options = PracticeOptions(answerMode = AnswerMode.IMMEDIATE),
            )!!
            repository.recordAnswer(session.id, question.uid, setOf("B"), isCorrect = false, elapsedMs = 500)
            repository.toggleFavorite(question.uid)
            repository.completeSession(session.id)
        }

        waitText("艺术史刷题")
        clickText("记录")
        rule.onAllNodes(hasScrollToIndexAction())[1].performScrollToNode(hasText("综合指数 TOP 50", substring = true))
        clickText("综合指数 TOP 50", substring = true)
        waitText("综合权重前 50 题", substring = true)
        rule.onNodeWithContentDescription("返回").performClick()
        rule.waitForIdle()

        clickText("错题本")
        waitText("1 道错题待巩固")
        clickText("中国美术简史", substring = true)
        waitText("1 道错题 · 按编、章、节归类")
        assertTrue(rule.onAllNodesWithText("最近答错", substring = true).fetchSemanticsNodes().isEmpty())
        rule.onNodeWithContentDescription("展开本章节").performClick()
        waitText("最近答错", substring = true)
        rule.onNodeWithContentDescription("收起本章节").performClick()
        rule.waitForIdle()
        assertTrue(rule.onAllNodesWithText("最近答错", substring = true).fetchSemanticsNodes().isEmpty())
        rule.onNodeWithContentDescription("返回").performClick()
        rule.waitForIdle()

        clickText("收藏")
        waitText("已收藏 1 道题")
        clickText("中国美术简史", substring = true)
        waitText("1 道收藏 · 按编、章、节归类")
        rule.onNodeWithContentDescription("返回").performClick()
        rule.waitForIdle()
    }
}

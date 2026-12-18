package com.arthistoryquiz.app

import android.app.UiAutomation
import android.graphics.Rect
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import com.arthistoryquiz.app.data.model.AccentChoice
import com.arthistoryquiz.app.data.model.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class DeviceFlowTest {

    private lateinit var device: UiDevice
    private lateinit var automation: UiAutomation
    private lateinit var outDir: File

    @Before
    fun setUp() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        device = UiDevice.getInstance(instrumentation)
        automation = instrumentation.uiAutomation
        val target = instrumentation.targetContext
        outDir = File(target.getExternalFilesDir(null), "verify").apply { mkdirs() }
        // Make the device flow repeatable regardless of earlier runs.
        val app = target.applicationContext as ArtHistoryQuizApp
        runBlocking {
            withTimeout(20_000) { app.container.repository.ready.first { it } }
            app.container.repository.clearLearningData()
            val settings = app.container.settingsRepository
            settings.setThemeMode(ThemeMode.DARK)
            settings.setAccent(AccentChoice.BLUE.key)
            settings.setDailyGoal(20)
            settings.setAutoNext(false)
            settings.setShuffleOptions(true)
            settings.setHaptics(true)
        }
        device.executeShellCommand("am start -n com.arthistoryquiz.app/.MainActivity")
        SystemClock.sleep(900)
        device.waitForIdle()
    }

    private fun shot(name: String) {
        device.waitForIdle()
        SystemClock.sleep(400)
        device.takeScreenshot(File(outDir, "$name.png"))
        SystemClock.sleep(150)
    }

    private fun log(message: String) {
        File(outDir, "flow.log").appendText(message + "\n")
    }

    private fun boundsOf(node: AccessibilityNodeInfo): String {
        val rect = Rect()
        node.getBoundsInScreen(rect)
        return "[${rect.left},${rect.top}][${rect.right},${rect.bottom}]"
    }

    private fun findUiObject(text: String, substring: Boolean, timeout: Long): UiObject2? {
        val selectors = if (substring) {
            listOf(By.textContains(text), By.descContains(text))
        } else {
            listOf(By.text(text), By.desc(text))
        }
        val deadline = SystemClock.uptimeMillis() + timeout
        do {
            selectors.forEach { selector ->
                device.findObject(selector)?.let { return it }
            }
            SystemClock.sleep(120)
        } while (SystemClock.uptimeMillis() < deadline)
        return null
    }

    private fun windowRoots(): List<AccessibilityNodeInfo> {
        val roots = mutableListOf<AccessibilityNodeInfo>()
        runCatching {
            automation.windows.forEach { window ->
                window.root?.let { roots += it }
            }
        }
        if (roots.isEmpty()) {
            automation.rootInActiveWindow?.let { roots += it }
        }
        return roots
    }

    private fun allNodes(): List<AccessibilityNodeInfo> {
        val result = mutableListOf<AccessibilityNodeInfo>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        windowRoots().forEach { queue.add(it) }
        var guard = 0
        while (queue.isNotEmpty() && guard < 6000) {
            guard++
            val node = queue.removeFirst()
            result += node
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return result
    }

    private fun matches(node: AccessibilityNodeInfo, text: String, substring: Boolean): Boolean {
        val label = node.text?.toString().orEmpty()
        val desc = node.contentDescription?.toString().orEmpty()
        return if (substring) label.contains(text) || desc.contains(text)
        else label == text || desc == text
    }

    private fun findLabel(text: String, substring: Boolean = false): AccessibilityNodeInfo? =
        allNodes().firstOrNull { matches(it, text, substring) }

    private fun dumpFailure(tag: String) {
        runCatching {
            device.takeScreenshot(File(outDir, "fail-$tag.png"))
            val labels = allNodes().mapNotNull { n ->
                val t = n.text?.toString().orEmpty()
                val d = n.contentDescription?.toString().orEmpty()
                when {
                    t.isNotBlank() -> "TEXT[$t] click=${n.isClickable} bounds=${boundsOf(n)}"
                    d.isNotBlank() -> "DESC[$d] click=${n.isClickable} bounds=${boundsOf(n)}"
                    else -> null
                }
            }.distinct()
            File(outDir, "fail-$tag.txt").writeText(labels.joinToString("\n"))
        }
    }

    private fun awaitNode(text: String, substring: Boolean = false, timeout: Long = 20_000): AccessibilityNodeInfo {
        val deadline = SystemClock.uptimeMillis() + timeout
        while (SystemClock.uptimeMillis() < deadline) {
            val remaining = deadline - SystemClock.uptimeMillis()
            if (findUiObject(text, substring, remaining.coerceAtMost(1200)) != null) {
                repeat(6) {
                    findLabel(text, substring)?.let { return it }
                    SystemClock.sleep(100)
                }
            }
        }
        dumpFailure("wait-$text")
        log("WAIT_FAIL: $text")
        throw AssertionError("Text not found: $text")
    }

    private fun waitText(text: String, substring: Boolean = false, timeout: Long = 20_000) {
        awaitNode(text, substring, timeout)
    }

    private fun clickableAncestor(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = node
        var depth = 0
        while (current != null && depth < 8) {
            if (current.isClickable) return current
            current = current.parent
            depth++
        }
        return null
    }

    private fun clickLabel(text: String, substring: Boolean = false) {
        if (findUiObject(text, substring, 900) == null) {
            scrollToLabel(text, substring)
        }
        val node = awaitNode(text, substring, 20_000)
        val clickable = clickableAncestor(node)
            ?: run {
                dumpFailure("noclick-$text")
                log("CLICK_FAIL_NO_ANCESTOR: $text label=${node.text} bounds=${boundsOf(node)}")
                throw AssertionError("No clickable ancestor for: $text")
            }
        val ok = clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        log("CLICK: $text ok=$ok label=${node.text} bounds=${boundsOf(node)} clickBounds=${boundsOf(clickable)}")
        device.waitForIdle()
        SystemClock.sleep(420)
        if (!ok) {
            dumpFailure("clickreject-$text")
            throw AssertionError("ACTION_CLICK rejected for: $text")
        }
    }

    private fun scrollToLabel(text: String, substring: Boolean = false) {
        val deadline = SystemClock.uptimeMillis() + 15_000
        while (SystemClock.uptimeMillis() < deadline) {
            if (findUiObject(text, substring, 250) != null && findLabel(text, substring) != null) return
            val scrollable = allNodes().firstOrNull { it.isScrollable && it.isVisibleToUser }
            if (scrollable != null) {
                scrollable.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
            }
            device.waitForIdle()
            SystemClock.sleep(350)
        }
        waitText(text, substring)
    }

    @Test
    fun completeFlowOnDevice() {
        waitText("艺术史刷题")
        shot("01-home-dark")

        clickLabel("题库")
        clickLabel("书目")
        waitText("中国美术简史")
        shot("02-library-books")
        clickLabel("中国美术简史")
        waitText("书目详情")
        shot("03-book-detail")

        scrollToLabel("第四编 五代宋元美术")
        clickLabel("第四编 五代宋元美术")
        waitText("出题顺序")
        clickLabel("顺序练习")
        shot("04-practice-setup")
        clickLabel("开始练习 · 全部 5 题")

        waitText("第 1 / 5 题", substring = true)
        waitText("郭熙", substring = true)
        shot("05-practice-question")
        clickLabel("收藏本题")
        clickLabel("《林泉高致》")
        waitText("回答正确")
        shot("06-practice-explanation")
        clickLabel("第四编 五代宋元美术 · 郭熙与《林泉高致》")
        waitText("解析依据")
        shot("07-citation-sheet")
        clickLabel("知道了")
        SystemClock.sleep(500)

        clickLabel("下一题")
        waitText("第 2 / 5 题", substring = true)
        clickLabel("披麻皴")
        waitText("回答正确")

        clickLabel("下一题")
        waitText("第 3 / 5 题", substring = true)
        shot("08-practice-multiple")
        clickLabel("为“元四家”之一")
        clickLabel("提出“逸笔草草，不求形似”的绘画主张")
        clickLabel("提交答案（已选 2 项）")
        waitText("回答错误")
        shot("09-practice-wrong")

        clickLabel("下一题")
        waitText("第 4 / 5 题", substring = true)
        clickLabel("减笔写意")
        waitText("回答正确")

        clickLabel("下一题")
        waitText("第 5 / 5 题", substring = true)
        clickLabel("正确")
        waitText("回答正确")
        clickLabel("查看结果")
        waitText("练习报告")
        shot("10-result")

        clickLabel("完成并返回")
        waitText("艺术史刷题")
        clickLabel("记录")
        waitText("章节掌握")
        shot("11-records-stats")
        clickLabel("错题本")
        waitText("1 道错题待巩固")
        shot("12-records-wrong")
        clickLabel("收藏")
        waitText("已收藏 1 道题")
        shot("13-records-favorites")

        clickLabel("设置")
        clickLabel("浅色")
        SystemClock.sleep(600)
        device.waitForIdle()
        shot("14-settings-light")
        clickLabel("首页")
        waitText("艺术史刷题")
        shot("15-home-light")
        clickLabel("题库")
        waitText("中国美术简史")
        clickLabel("导入书目包")
        waitText("从 GitHub 导入")
        shot("16-import-sheet")

        runCatching {
            File(outDir, "gfxinfo.txt").writeText(
                device.executeShellCommand("dumpsys gfxinfo com.arthistoryquiz.app framestats"),
            )
            File(outDir, "meminfo.txt").writeText(
                device.executeShellCommand("dumpsys meminfo com.arthistoryquiz.app"),
            )
        }
    }
}

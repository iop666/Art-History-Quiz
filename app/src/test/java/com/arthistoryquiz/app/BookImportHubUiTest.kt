package com.arthistoryquiz.app

import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.UserSettings
import com.arthistoryquiz.app.ui.settings.SettingsScreen
import com.arthistoryquiz.app.ui.theme.ArtHistoryTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-420dpi")
class BookImportHubUiTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun settingsShowsOnlyUnifiedGithubBookImportEntry() {
        val app: ArtHistoryQuizApp = ApplicationProvider.getApplicationContext()
        val repository = app.container.settingsRepository
        var opened = 0
        rule.setContent {
            ArtHistoryTheme(UserSettings()) {
                SettingsScreen(
                    settings = UserSettings(),
                    data = BankData(),
                    settingsRepository = repository,
                    onOpenImport = { opened++ },
                    onImportBackup = {},
                    onExportBackup = {},
                    onHistoryLimitChange = {},
                    onClearData = {},
                    onResetQuestionIndices = {},
                    onResetDefaults = {},
                )
            }
        }

        rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("导入 GitHub 书目包"))
        rule.waitForIdle()
        assertTrue(rule.onAllNodesWithText("导入 GitHub 书目包").fetchSemanticsNodes().isNotEmpty())
        assertEquals(0, rule.onAllNodesWithText("Art-Books 在线书库").fetchSemanticsNodes().size)
        assertEquals(0, rule.onAllNodesWithText("Token", substring = true).fetchSemanticsNodes().size)
        rule.onAllNodesWithText("导入 GitHub 书目包")[0].performClick()
        rule.waitForIdle()
        assertEquals(1, opened)
    }
}

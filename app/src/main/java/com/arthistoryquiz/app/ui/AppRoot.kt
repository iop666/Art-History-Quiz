package com.arthistoryquiz.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.arthistoryquiz.app.AppContainer
import com.arthistoryquiz.app.data.BackupAnalysis
import com.arthistoryquiz.app.data.BackupCodec
import com.arthistoryquiz.app.data.BackupFormatException
import com.arthistoryquiz.app.data.model.PracticeOptions
import com.arthistoryquiz.app.data.model.PracticeScope
import com.arthistoryquiz.app.data.model.UserSettings
import com.arthistoryquiz.app.ui.components.ArtAlertDialog
import com.arthistoryquiz.app.ui.components.SystemBackground
import com.arthistoryquiz.app.ui.components.FloatingTabBar
import com.arthistoryquiz.app.ui.components.GlassToast
import com.arthistoryquiz.app.ui.components.LoadingState
import com.arthistoryquiz.app.ui.components.TabBarItem
import com.arthistoryquiz.app.ui.components.statusBarTopPadding
import com.arthistoryquiz.app.ui.home.HomeScreen
import com.arthistoryquiz.app.ui.library.BookDetailScreen
import com.arthistoryquiz.app.ui.library.KnowledgeDirectoryDetailScreen
import com.arthistoryquiz.app.ui.library.KnowledgePointsScreen
import com.arthistoryquiz.app.ui.library.LibraryScreen
import com.arthistoryquiz.app.ui.practice.CustomPracticeScreen
import com.arthistoryquiz.app.ui.practice.PracticeScreen
import com.arthistoryquiz.app.ui.practice.ResultScreen
import com.arthistoryquiz.app.ui.records.RecordsScreen
import com.arthistoryquiz.app.ui.records.RecordsHierarchyScreen
import com.arthistoryquiz.app.ui.records.RecordsHierarchyKind
import com.arthistoryquiz.app.ui.settings.ArtBooksSheet
import com.arthistoryquiz.app.ui.settings.SettingsScreen
import com.arthistoryquiz.app.ui.theme.ArtHistoryTheme
import com.arthistoryquiz.app.ui.theme.ArtTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Routes {
    const val HOME = "home"
    const val LIBRARY = "library"
    const val RECORDS = "records"
    const val RECORDS_MASTERY = "records/mastery/{bookId}"
    const val RECORDS_INDEX = "records/index/{bookId}"
    const val RECORDS_WRONG_BOOK = "records/wrong/{bookId}"
    const val RECORDS_FAVORITES_BOOK = "records/favorites/{bookId}"
    const val SETTINGS = "settings"
    const val BOOK = "book/{bookId}"
    const val KNOWLEDGE = "knowledge/{bookId}"
    const val KNOWLEDGE_DETAIL = "knowledge/{bookId}/{entryId}"
    const val PRACTICE = "practice/{sessionId}"
    const val RESULT = "result/{sessionId}?history={history}"
    const val CUSTOM = "custom-practice"

    fun book(bookId: String): String = "book/$bookId"
    fun knowledge(bookId: String): String = "knowledge/$bookId"
    fun knowledgeDetail(bookId: String, entryId: String): String = "knowledge/$bookId/$entryId"
    fun practice(sessionId: String): String = "practice/$sessionId"
    fun result(sessionId: String, fromHistory: Boolean = false): String = "result/$sessionId?history=$fromHistory"
    fun recordsMastery(bookId: String): String = "records/mastery/$bookId"
    fun recordsIndex(bookId: String): String = "records/index/$bookId"
    fun recordsWrongBook(bookId: String): String = "records/wrong/$bookId"
    fun recordsFavoritesBook(bookId: String): String = "records/favorites/$bookId"
}

private val topLevelRoutes = setOf(Routes.HOME, Routes.LIBRARY, Routes.RECORDS, Routes.SETTINGS)

@Composable
fun ArtHistoryQuizRoot(container: AppContainer) {
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(initialValue = UserSettings())
    ArtHistoryTheme(settings) {
        val data by container.repository.data.collectAsStateWithLifecycle()
        val ready by container.repository.ready.collectAsStateWithLifecycle()
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route ?: Routes.HOME
        val scope = rememberCoroutineScope()
        val context = LocalContext.current

        var libraryTab by rememberSaveable { mutableIntStateOf(0) }
        var showArtBooksSheet by remember { mutableStateOf(false) }
        var pendingBackup by remember { mutableStateOf<BackupAnalysis?>(null) }
        var backupErrorMessage by remember { mutableStateOf<String?>(null) }
        var toastMessage by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(Unit) {
            container.messages.collect { message -> toastMessage = message }
        }
        LaunchedEffect(toastMessage) {
            val shown = toastMessage
            if (shown != null) {
                delay(2500)
                if (toastMessage == shown) toastMessage = null
            }
        }

        val tabItems = remember {
            listOf(
                TabBarItem(Routes.HOME, "首页", Icons.Rounded.Home),
                TabBarItem(Routes.LIBRARY, "题库", Icons.Rounded.MenuBook),
                TabBarItem(Routes.RECORDS, "记录", Icons.Rounded.BarChart),
                TabBarItem(Routes.SETTINGS, "设置", Icons.Rounded.Settings),
            )
        }
        fun navigateTop(route: String) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }

        fun startPractice(scopeRequest: PracticeScope, count: Int?, shuffle: Boolean, options: PracticeOptions) {
            scope.launch {
                val session = container.repository.createSession(scopeRequest, count, shuffle, options = options)
                withContext(Dispatchers.Main.immediate) {
                    if (session == null) {
                        container.showMessage("该范围暂时没有题目")
                    } else {
                        navController.navigate(Routes.practice(session.id))
                    }
                }
            }
        }

        fun openCustomPractice() {
            navController.navigate(Routes.CUSTOM)
        }

        fun toggleFavorite(uid: String) {
            scope.launch { container.repository.toggleFavorite(uid) }
        }

        fun exportBackup() {
            scope.launch {
                try {
                    val file = withContext(Dispatchers.IO) {
                        val json = container.repository.buildBackupJson()
                        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
                        File(dir, "arthistory-backup-$stamp.json").apply { writeText(json, Charsets.UTF_8) }
                    }
                    val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "艺术史刷题 · 学习数据备份")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "分享学习数据备份"))
                } catch (e: Exception) {
                    container.showMessage("导出失败：${e.message ?: "未知错误"}")
                }
            }
        }

        val backupPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                scope.launch {
                    try {
                        val json = withContext(Dispatchers.IO) {
                            val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                                val out = java.io.ByteArrayOutputStream()
                                val buffer = ByteArray(16 * 1024)
                                var total = 0L
                                while (true) {
                                    val read = input.read(buffer)
                                    if (read < 0) break
                                    total += read
                                    if (total > 10L * 1024 * 1024) throw BackupFormatException("备份文件超过 10MB 限制。")
                                    out.write(buffer, 0, read)
                                }
                                out.toByteArray()
                            } ?: throw BackupFormatException("无法读取所选备份文件。")
                            bytes.toString(Charsets.UTF_8)
                        }
                        val installedIds = data.books.map { it.id }.toSet()
                        pendingBackup = BackupCodec.parse(json, installedIds)
                    } catch (e: BackupFormatException) {
                        backupErrorMessage = e.message ?: "备份文件格式不正确。"
                    } catch (e: Exception) {
                        backupErrorMessage = "读取备份失败：" + (e.message ?: e.javaClass.simpleName)
                    }
                }
            }
        }

        val rootBackground = ArtTheme.colors.background
        Box(modifier = Modifier.fillMaxSize().background(rootBackground)) {
            if (!ready) {
                SystemBackground {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        LoadingState(label = "正在展开书目与题库…", size = 32.dp)
                    }
                }
            } else {
                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier.fillMaxSize(),
                    enterTransition = {
                        val bothTabs = initialState.destination.route in topLevelRoutes && targetState.destination.route in topLevelRoutes
                        if (bothTabs) {
                            fadeIn(tween(160))
                        } else {
                            fadeIn(tween(260)) + slideInHorizontally(tween(320)) { it / 5 }
                        }
                    },
                    exitTransition = {
                        val bothTabs = initialState.destination.route in topLevelRoutes && targetState.destination.route in topLevelRoutes
                        if (bothTabs) fadeOut(tween(110)) else fadeOut(tween(180))
                    },
                    popEnterTransition = {
                        fadeIn(tween(240)) + slideInHorizontally(tween(300)) { -it / 8 }
                    },
                    popExitTransition = {
                        fadeOut(tween(180)) + slideOutHorizontally(tween(260)) { it / 5 }
                    },
                ) {
                    composable(Routes.HOME) {
                        HomeScreen(
                            data = data,
                            settings = settings,
                            onStartPractice = ::startPractice,
                            onSavePracticePreset = { key, preset -> scope.launch { container.settingsRepository.setPracticePreset(key, preset) } },
                            onResumePractice = { sessionId -> navController.navigate(Routes.practice(sessionId)) },
                            onOpenBook = { bookId -> navController.navigate(Routes.book(bookId)) },
                            onOpenKnowledgeDetail = { bookId, entryId ->
                                navController.navigate(Routes.knowledgeDetail(bookId, entryId))
                            },
                            onOpenLibrary = { tab ->
                                libraryTab = tab.coerceIn(0, 2)
                                navigateTop(Routes.LIBRARY)
                            },
                            onOpenRecords = { navigateTop(Routes.RECORDS) },
                            onOpenCustomPractice = ::openCustomPractice,
                            onSetDailyKnowledgeBooks = { ids -> scope.launch { container.settingsRepository.setDailyKnowledgeBooks(ids) } },
                            onSaveTimerSeconds = { seconds -> scope.launch { container.settingsRepository.setTimerSeconds(seconds) } },
                            onMessage = container::showMessage,
                        )
                    }

                    composable(
                        route = Routes.RECORDS_MASTERY,
                        arguments = listOf(navArgument("bookId") { type = NavType.StringType }),
                    ) { entry ->
                        RecordsHierarchyScreen(
                            data = data,
                            bookId = entry.arguments?.getString("bookId").orEmpty(),
                            kind = RecordsHierarchyKind.MASTERY,
                            onBack = { navController.popBackStack() },
                            onToggleFavorite = ::toggleFavorite,
                        )
                    }

                    composable(
                        route = Routes.RECORDS_INDEX,
                        arguments = listOf(navArgument("bookId") { type = NavType.StringType }),
                    ) { entry ->
                        RecordsHierarchyScreen(
                            data = data,
                            bookId = entry.arguments?.getString("bookId").orEmpty(),
                            kind = RecordsHierarchyKind.INDEX,
                            onBack = { navController.popBackStack() },
                            onToggleFavorite = ::toggleFavorite,
                        )
                    }

                    composable(
                        route = Routes.RECORDS_WRONG_BOOK,
                        arguments = listOf(navArgument("bookId") { type = NavType.StringType }),
                    ) { entry ->
                        RecordsHierarchyScreen(
                            data = data,
                            bookId = entry.arguments?.getString("bookId").orEmpty(),
                            kind = RecordsHierarchyKind.WRONG,
                            onBack = { navController.popBackStack() },
                            onToggleFavorite = ::toggleFavorite,
                        )
                    }

                    composable(
                        route = Routes.RECORDS_FAVORITES_BOOK,
                        arguments = listOf(navArgument("bookId") { type = NavType.StringType }),
                    ) { entry ->
                        RecordsHierarchyScreen(
                            data = data,
                            bookId = entry.arguments?.getString("bookId").orEmpty(),
                            kind = RecordsHierarchyKind.FAVORITES,
                            onBack = { navController.popBackStack() },
                            onToggleFavorite = ::toggleFavorite,
                        )
                    }

                    composable(Routes.LIBRARY) {
                        LibraryScreen(
                            data = data,
                            settings = settings,
                            selectedTab = libraryTab,
                            onSelectTab = { libraryTab = it.coerceIn(0, 2) },
                            onOpenBook = { bookId -> navController.navigate(Routes.book(bookId)) },
                            onStartPractice = ::startPractice,
                            onOpenImport = { showArtBooksSheet = true },
                            onOpenCustomPractice = ::openCustomPractice,
                            onToggleFavorite = ::toggleFavorite,
                            onSaveTimerSeconds = { seconds -> scope.launch { container.settingsRepository.setTimerSeconds(seconds) } },
                            onMessage = container::showMessage,
                        )
                    }

                    composable(Routes.RECORDS) {
                        RecordsScreen(
                            data = data,
                            settings = settings,
                            onStartPractice = ::startPractice,
                            onOpenLibrary = { navigateTop(Routes.LIBRARY) },
                            onOpenResult = { sessionId -> navController.navigate(Routes.result(sessionId, fromHistory = true)) },
                            onOpenCustomPractice = ::openCustomPractice,
                            onToggleFavorite = ::toggleFavorite,
                            onSaveTimerSeconds = { seconds -> scope.launch { container.settingsRepository.setTimerSeconds(seconds) } },
                            onMessage = container::showMessage,
                            onOpenMasteryBook = { bookId -> navController.navigate(Routes.recordsMastery(bookId)) },
                            onOpenIndexBook = { bookId -> navController.navigate(Routes.recordsIndex(bookId)) },
                            onOpenWrongBook = { bookId -> navController.navigate(Routes.recordsWrongBook(bookId)) },
                            onOpenFavoritesBook = { bookId -> navController.navigate(Routes.recordsFavoritesBook(bookId)) },
                        )
                    }

                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            settings = settings,
                            data = data,
                            settingsRepository = container.settingsRepository,
                            onOpenImport = { showArtBooksSheet = true },
                            onImportBackup = { backupPicker.launch(arrayOf("application/json", "text/plain", "*/*")) },
                            onExportBackup = ::exportBackup,
                            onHistoryLimitChange = { limit ->
                                scope.launch {
                                    container.settingsRepository.setHistoryLimit(limit)
                                    container.repository.pruneCompletedSessions(limit)
                                }
                            },
                            onClearData = {
                                scope.launch {
                                    container.repository.clearLearningData()
                                    container.showMessage("学习记录已清除")
                                }
                            },
                            onResetQuestionIndices = { bookIds ->
                                scope.launch {
                                    val count = container.repository.resetQuestionIndices(bookIds)
                                    container.showMessage("已重置 $count 道客观题的题目指数")
                                }
                            },
                            onResetDefaults = {
                                scope.launch {
                                    container.repository.resetDefaultBooks()
                                    container.showMessage("内置书目已恢复")
                                }
                            },
                        )
                    }

                    composable(
                        route = Routes.BOOK,
                        arguments = listOf(navArgument("bookId") { type = NavType.StringType }),
                    ) { entry ->
                        val bookId = entry.arguments?.getString("bookId").orEmpty()
                        BookDetailScreen(
                            bookId = bookId,
                            data = data,
                            settings = settings,
                            onBack = { navController.popBackStack() },
                            onStartPractice = ::startPractice,
                            onOpenCustomPractice = ::openCustomPractice,
                            onOpenKnowledgePoints = { id -> navController.navigate(Routes.knowledge(id)) },
                            onDeleteBook = { id ->
                                scope.launch {
                                    val removed = container.repository.deleteBook(id)
                                    if (removed) {
                                        container.showMessage("已删除导入书目")
                                        navController.popBackStack()
                                    } else {
                                        container.showMessage("内置书目不可删除")
                                    }
                                }
                            },
                            onSaveTimerSeconds = { seconds -> scope.launch { container.settingsRepository.setTimerSeconds(seconds) } },
                            onMessage = container::showMessage,
                        )
                    }

                    composable(
                        route = Routes.KNOWLEDGE,
                        arguments = listOf(navArgument("bookId") { type = NavType.StringType }),
                    ) { entry ->
                        val bookId = entry.arguments?.getString("bookId").orEmpty()
                        KnowledgePointsScreen(
                            bookId = bookId,
                            data = data,
                            onBack = { navController.popBackStack() },
                            onOpenEntry = { entryId ->
                                navController.navigate(Routes.knowledgeDetail(bookId, entryId))
                            },
                        )
                    }

                    composable(
                        route = Routes.KNOWLEDGE_DETAIL,
                        arguments = listOf(
                            navArgument("bookId") { type = NavType.StringType },
                            navArgument("entryId") { type = NavType.StringType },
                        ),
                    ) { entry ->
                        KnowledgeDirectoryDetailScreen(
                            bookId = entry.arguments?.getString("bookId").orEmpty(),
                            entryId = entry.arguments?.getString("entryId").orEmpty(),
                            data = data,
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable(Routes.CUSTOM) {
                        CustomPracticeScreen(
                            data = data,
                            settings = settings,
                            onBack = { navController.popBackStack() },
                            onSaveTimerSeconds = { seconds -> scope.launch { container.settingsRepository.setTimerSeconds(seconds) } },
                            onStart = { questions, pool, options, summary ->
                                scope.launch {
                                    val session = container.repository.createSessionFromQuestions(
                                        mode = "CUSTOM",
                                        title = if (options.endless) "无尽刷题" else "自定义组卷",
                                        subtitle = summary,
                                        questions = questions,
                                        options = options,
                                        pool = pool,
                                    )
                                    if (session == null) {
                                        container.showMessage("请至少选择一道题目")
                                    } else {
                                        navController.navigate(Routes.practice(session.id))
                                    }
                                }
                            },
                        )
                    }

                    composable(
                        route = Routes.PRACTICE,
                        arguments = listOf(
                            navArgument("sessionId") { type = NavType.StringType },
                            navArgument("history") { type = NavType.BoolType; defaultValue = false },
                        ),
                    ) { entry ->
                        val sessionId = entry.arguments?.getString("sessionId").orEmpty()
                        val fromHistory = entry.arguments?.getBoolean("history") ?: false
                        PracticeScreen(
                            sessionId = sessionId,
                            container = container,
                            data = data,
                            hapticsEnabled = settings.haptics,
                            onOpenResult = { id ->
                                navController.navigate(Routes.result(id)) {
                                    popUpTo(Routes.practice(sessionId)) { inclusive = true }
                                }
                            },
                            onClose = {
                                if (!navController.popBackStack()) {
                                    navigateTop(Routes.HOME)
                                }
                            },
                        )
                    }

                    composable(
                        route = Routes.RESULT,
                        arguments = listOf(
                            navArgument("sessionId") { type = NavType.StringType },
                            navArgument("history") { type = NavType.BoolType; defaultValue = false },
                        ),
                    ) { entry ->
                        val sessionId = entry.arguments?.getString("sessionId").orEmpty()
                        val fromHistory = entry.arguments?.getBoolean("history") ?: false
                        ResultScreen(
                            sessionId = sessionId,
                            data = data,
                            onDone = {
                                if (fromHistory && navController.popBackStack()) {
                                    return@ResultScreen
                                }
                                navController.navigate(Routes.HOME) {
                                    popUpTo(Routes.HOME) { inclusive = true }
                                    launchSingleTop = true
                                }
                            },
                            onRetryWrong = { sourceId ->
                                scope.launch {
                                    val retry = container.repository.createRetrySession(sourceId)
                                    if (retry == null) {
                                        container.showMessage("没有可重练的错题")
                                    } else {
                                        navController.navigate(Routes.practice(retry.id)) {
                                            popUpTo(Routes.result(sourceId)) { inclusive = true }
                                        }
                                    }
                                }
                            },
                            onToggleFavorite = ::toggleFavorite,
                        )
                    }
                }
            }

            val showTabBar = ready && currentRoute in topLevelRoutes
            AnimatedVisibility(
                visible = showTabBar,
                enter = slideInVertically(tween(300)) { it / 2 } + fadeIn(tween(220)),
                exit = slideOutVertically(tween(220)) { it / 2 } + fadeOut(tween(160)),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                FloatingTabBar(
                    items = tabItems,
                    selectedRoute = currentRoute,
                    onSelect = { route -> navigateTop(route) },
                )
            }

            AnimatedVisibility(
                visible = toastMessage != null,
                enter = slideInVertically(tween(260)) { -it / 2 } + fadeIn(tween(180)),
                exit = slideOutVertically(tween(200)) { -it / 2 } + fadeOut(tween(160)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 10.dp, start = 22.dp, end = 22.dp),
            ) {
                toastMessage?.let { GlassToast(it) }
            }
        }

        if (showArtBooksSheet) {
            ArtBooksSheet(
                data = data,
                settings = settings,
                catalogClient = container.artBooksCatalog,
                installer = container.packageInstaller,
                onAddRepo = { repo -> scope.launch { container.settingsRepository.addGithubBookRepo(repo) } },
                onRemoveRepo = { repo -> scope.launch { container.settingsRepository.removeGithubBookRepo(repo) } },
                onImported = { summary ->
                    libraryTab = 1
                    container.showMessage(
                        if (summary.updated) "已更新《" + summary.title + "》，共 " + summary.questionCount + " 道题"
                        else "已导入《" + summary.title + "》，共 " + summary.questionCount + " 道题",
                    )
                },
                onDismiss = { showArtBooksSheet = false },
            )
        }

        pendingBackup?.let { analysis ->
            val missingLines = analysis.missingBooks.joinToString("\n") { "·《" + it.title + "》（" + it.id + "）" }
            val missingMessage = if (analysis.missingBooks.isNotEmpty()) {
                "\n\n检测到 " + analysis.missingBooks.size + " 本未安装书目：\n" + missingLines +
                    "\n来自缺失书目的 " + analysis.missingRecords + " 条记录将被跳过；安装对应书目包后可重新导入备份。"
            } else ""
            ArtAlertDialog(
                title = "导入学习数据？",
                message = "备份包含 " + analysis.totalAttempts + " 条作答、" + analysis.totalFavorites + " 条收藏、" +
                    analysis.totalProgress + " 条题目进度、" + analysis.totalSessions + " 个练习会话。导入将覆盖当前学习记录（保留题库与设置）。" + missingMessage,
                confirmText = "确认导入",
                onConfirm = {
                    val payload = analysis.payload
                    pendingBackup = null
                    scope.launch {
                        runCatching { container.repository.importLearningBackup(payload) }
                            .onSuccess { result ->
                                val skippedNote = if (result.skippedRecords > 0) "，跳过 " + result.skippedRecords + " 条缺失书目记录" else ""
                                container.showMessage("已恢复 " + result.importedAttempts + " 条作答、" + result.importedFavorites + " 条收藏、" + result.importedProgress + " 条进度" + skippedNote)
                            }
                            .onFailure { container.showMessage("导入学习数据失败：" + (it.message ?: "未知错误")) }
                    }
                },
                onDismiss = { pendingBackup = null },
                icon = Icons.Rounded.Upload,
            )
        }

        backupErrorMessage?.let { message ->
            ArtAlertDialog(
                title = "备份文件无法导入",
                message = message,
                confirmText = "知道了",
                onConfirm = { backupErrorMessage = null },
                onDismiss = { backupErrorMessage = null },
                dismissText = "关闭",
            )
        }
    }
}

package com.arthistoryquiz.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Settings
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
import com.arthistoryquiz.app.data.model.PracticeScope
import com.arthistoryquiz.app.data.model.UserSettings
import com.arthistoryquiz.app.ui.components.AuroraBackground
import com.arthistoryquiz.app.ui.components.FloatingTabBar
import com.arthistoryquiz.app.ui.components.GlassToast
import com.arthistoryquiz.app.ui.components.LoadingState
import com.arthistoryquiz.app.ui.components.TabBarItem
import com.arthistoryquiz.app.ui.components.statusBarTopPadding
import com.arthistoryquiz.app.ui.home.HomeScreen
import com.arthistoryquiz.app.ui.library.BookDetailScreen
import com.arthistoryquiz.app.ui.library.LibraryScreen
import com.arthistoryquiz.app.ui.practice.PracticeScreen
import com.arthistoryquiz.app.ui.practice.ResultScreen
import com.arthistoryquiz.app.ui.records.RecordsScreen
import com.arthistoryquiz.app.ui.settings.BookImportSheet
import com.arthistoryquiz.app.ui.settings.SettingsScreen
import com.arthistoryquiz.app.ui.theme.ArtHistoryTheme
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
    const val SETTINGS = "settings"
    const val BOOK = "book/{bookId}"
    const val PRACTICE = "practice/{sessionId}"
    const val RESULT = "result/{sessionId}"

    fun book(bookId: String): String = "book/$bookId"
    fun practice(sessionId: String): String = "practice/$sessionId"
    fun result(sessionId: String): String = "result/$sessionId"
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
        var showImportSheet by remember { mutableStateOf(false) }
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

        fun startPractice(scopeRequest: PracticeScope, count: Int?, shuffle: Boolean) {
            scope.launch {
                val session = container.repository.createSession(scopeRequest, count, shuffle)
                if (session == null) {
                    container.showMessage("该范围暂时没有题目")
                } else {
                    navController.navigate(Routes.practice(session.id))
                }
            }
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

        Box(modifier = Modifier.fillMaxSize()) {
            if (!ready) {
                AuroraBackground {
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
                            fadeIn(tween(200)) + scaleIn(initialScale = 0.992f, animationSpec = tween(240))
                        } else {
                            fadeIn(tween(260)) + slideInHorizontally(tween(320)) { it / 5 }
                        }
                    },
                    exitTransition = {
                        val bothTabs = initialState.destination.route in topLevelRoutes && targetState.destination.route in topLevelRoutes
                        if (bothTabs) fadeOut(tween(140)) else fadeOut(tween(180))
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
                            onResumePractice = { sessionId -> navController.navigate(Routes.practice(sessionId)) },
                            onOpenBook = { bookId -> navController.navigate(Routes.book(bookId)) },
                            onOpenLibrary = { tab ->
                                libraryTab = tab.coerceIn(0, 2)
                                navigateTop(Routes.LIBRARY)
                            },
                            onOpenRecords = { navigateTop(Routes.RECORDS) },
                            onMessage = container::showMessage,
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
                            onOpenImport = { showImportSheet = true },
                            onToggleFavorite = ::toggleFavorite,
                            onMessage = container::showMessage,
                        )
                    }

                    composable(Routes.RECORDS) {
                        RecordsScreen(
                            data = data,
                            settings = settings,
                            onStartPractice = ::startPractice,
                            onOpenLibrary = { navigateTop(Routes.LIBRARY) },
                            onToggleFavorite = ::toggleFavorite,
                            onMessage = container::showMessage,
                        )
                    }

                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            settings = settings,
                            data = data,
                            settingsRepository = container.settingsRepository,
                            onOpenImport = { showImportSheet = true },
                            onExportBackup = ::exportBackup,
                            onClearData = {
                                scope.launch {
                                    container.repository.clearLearningData()
                                    container.showMessage("学习记录已清除")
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
                            onBack = { navController.popBackStack() },
                            onStartPractice = ::startPractice,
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
                            onMessage = container::showMessage,
                        )
                    }

                    composable(
                        route = Routes.PRACTICE,
                        arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
                    ) { entry ->
                        val sessionId = entry.arguments?.getString("sessionId").orEmpty()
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
                        arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
                    ) { entry ->
                        val sessionId = entry.arguments?.getString("sessionId").orEmpty()
                        ResultScreen(
                            sessionId = sessionId,
                            data = data,
                            onDone = {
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

        if (showImportSheet) {
            BookImportSheet(
                installer = container.packageInstaller,
                onDismiss = { showImportSheet = false },
                onImported = { summary ->
                    showImportSheet = false
                    libraryTab = 1
                    container.showMessage(
                        if (summary.updated) "已更新《${summary.title}》，共 ${summary.questionCount} 道题"
                        else "已导入《${summary.title}》，共 ${summary.questionCount} 道题",
                    )
                    navController.navigate(Routes.book(summary.bookId))
                },
            )
        }
    }
}

package com.arthistoryquiz.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arthistoryquiz.app.data.ArtBooksBook
import com.arthistoryquiz.app.data.ArtBooksCatalogClient
import com.arthistoryquiz.app.data.ArtBooksCatalogException
import com.arthistoryquiz.app.data.ArtBooksIndex
import com.arthistoryquiz.app.data.BookPackageInstaller
import com.arthistoryquiz.app.data.DEFAULT_ART_BOOKS_REPO
import com.arthistoryquiz.app.data.ImportException
import com.arthistoryquiz.app.data.ImportSource
import com.arthistoryquiz.app.data.githubContentsApiUrl
import com.arthistoryquiz.app.data.findInstalledArtBooksBook
import com.arthistoryquiz.app.data.normalizeGithubRepo
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.ImportedBookSummary
import com.arthistoryquiz.app.data.model.UserSettings
import com.arthistoryquiz.app.data.model.bankLabelFor
import com.arthistoryquiz.app.data.model.cleanBookTitle
import com.arthistoryquiz.app.ui.components.ArtBottomSheet
import com.arthistoryquiz.app.ui.components.ArtButton
import com.arthistoryquiz.app.ui.components.ArtButtonStyle
import com.arthistoryquiz.app.ui.components.ArtIconButton
import com.arthistoryquiz.app.ui.components.ArtTextField
import com.arthistoryquiz.app.ui.components.GlassCard
import com.arthistoryquiz.app.ui.components.PillTag
import com.arthistoryquiz.app.ui.components.SheetHeader
import com.arthistoryquiz.app.ui.components.glassSurface
import com.arthistoryquiz.app.ui.components.pressScale
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import com.arthistoryquiz.app.ui.theme.ButtonSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private sealed interface CatalogState {
    data object Idle : CatalogState
    data object Loading : CatalogState
    data class Loaded(val index: ArtBooksIndex) : CatalogState
    data class Error(val message: String) : CatalogState
}

private sealed interface SingleImportState {
    data object Idle : SingleImportState
    data class Working(val message: String) : SingleImportState
    data class Success(val summary: ImportedBookSummary) : SingleImportState
    data class Error(val message: String) : SingleImportState
}

@Composable
fun ArtBooksSheet(
    data: BankData,
    settings: UserSettings,
    catalogClient: ArtBooksCatalogClient,
    installer: BookPackageInstaller,
    onAddRepo: (String) -> Unit,
    onRemoveRepo: (String) -> Unit,
    onImported: (ImportedBookSummary) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ArtTheme.colors
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val uriHandler = LocalUriHandler.current
    val defaultRepo = DEFAULT_ART_BOOKS_REPO
    val customRepos = settings.githubBookRepos.filterNot { it.equals(defaultRepo, ignoreCase = true) }
    var activeRepo by rememberSaveable { mutableStateOf(defaultRepo) }
    var loadedRepo by remember { mutableStateOf<String?>(null) }
    var state by remember { mutableStateOf<CatalogState>(CatalogState.Idle) }
    var busyBookId by remember { mutableStateOf<String?>(null) }
    var progressMessage by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var visibleBookCount by remember { mutableIntStateOf(24) }
    var repoInput by rememberSaveable { mutableStateOf("") }
    var repoInputError by remember { mutableStateOf<String?>(null) }
    var addingRepo by remember { mutableStateOf(false) }
    var directUrl by rememberSaveable { mutableStateOf("") }
    var singleImportState by remember { mutableStateOf<SingleImportState>(SingleImportState.Idle) }

    fun installedFor(book: ArtBooksBook) = findInstalledArtBooksBook(data, book)

    fun loadCatalog(targetRepo: String = activeRepo) {
        if (busyBookId != null || addingRepo || singleImportState is SingleImportState.Working) return
        state = CatalogState.Loading
        scope.launch {
            try {
                val index = catalogClient.fetchIndex(targetRepo, token = null)
                loadedRepo = targetRepo
                state = CatalogState.Loaded(index)
            } catch (e: ArtBooksCatalogException) {
                state = CatalogState.Error(e.message ?: "读取书库失败")
            } catch (e: Exception) {
                state = CatalogState.Error("读取书库失败：${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    LaunchedEffect(activeRepo) {
        if (loadedRepo != activeRepo) loadCatalog(activeRepo)
    }

    fun importBook(book: ArtBooksBook) {
        if (busyBookId != null) return
        importError = null
        successMessage = null
        busyBookId = book.id
        progressMessage = "正在连接 GitHub 书库…"
        val importRepo = activeRepo
        scope.launch {
            try {
                val url = githubContentsApiUrl(importRepo, book.packagePath, "main")
                val summary = installer.import(ImportSource.Remote(url), token = null) { message ->
                    scope.launch(Dispatchers.Main.immediate) {
                        if (busyBookId == book.id) progressMessage = message
                    }
                }
                successMessage = if (summary.updated) {
                    "已更新《${summary.title}》，共 ${summary.questionCount} 道题"
                } else {
                    "已导入《${summary.title}》，共 ${summary.questionCount} 道题"
                }
                onImported(summary)
            } catch (e: Exception) {
                importError = e.message ?: "导入失败"
            } finally {
                busyBookId = null
            }
        }
    }

    fun addRepo() {
        if (addingRepo || busyBookId != null || singleImportState is SingleImportState.Working) return
        val normalized = normalizeGithubRepo(repoInput)
        if (normalized == null) {
            repoInputError = "请输入 owner/repo 或完整的 https://github.com/owner/repo 地址"
            return
        }
        repoInputError = null
        if (normalized.equals(defaultRepo, ignoreCase = true)) {
            repoInput = ""
            loadedRepo = null
            activeRepo = defaultRepo
            return
        }
        val existing = customRepos.firstOrNull { it.equals(normalized, ignoreCase = true) }
        if (existing != null) {
            repoInput = ""
            loadedRepo = null
            activeRepo = existing
            return
        }
        addingRepo = true
        state = CatalogState.Loading
        scope.launch {
            try {
                val index = catalogClient.fetchIndex(normalized, token = null)
                onAddRepo(normalized)
                activeRepo = normalized
                loadedRepo = normalized
                state = CatalogState.Loaded(index)
                visibleBookCount = 24
                repoInput = ""
                repoInputError = null
            } catch (e: ArtBooksCatalogException) {
                state = CatalogState.Error(e.message ?: "读取书库失败")
                repoInputError = "未能添加该仓库：${e.message ?: "请确认它是公开仓库且根目录包含 index.json"}"
            } catch (e: Exception) {
                state = CatalogState.Error("读取书库失败：${e.message ?: e.javaClass.simpleName}")
                repoInputError = "未能添加该仓库：${e.message ?: e.javaClass.simpleName}"
            } finally {
                addingRepo = false
            }
        }
    }

    fun startRemoteImport() {
        if (directUrl.isBlank() || singleImportState is SingleImportState.Working || busyBookId != null || addingRepo) return
        keyboard?.hide()
        singleImportState = SingleImportState.Working("正在解析链接…")
        scope.launch {
            try {
                val summary = installer.import(ImportSource.Remote(directUrl), token = null) { message ->
                    scope.launch(Dispatchers.Main.immediate) {
                        if (singleImportState is SingleImportState.Working) {
                            singleImportState = SingleImportState.Working(message)
                        }
                    }
                }
                singleImportState = SingleImportState.Success(summary)
                onImported(summary)
            } catch (e: ImportException) {
                singleImportState = SingleImportState.Error(e.message ?: "导入失败")
            } catch (e: Exception) {
                singleImportState = SingleImportState.Error("导入失败：${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    fun startLocalImport(uri: android.net.Uri) {
        if (singleImportState is SingleImportState.Working || busyBookId != null || addingRepo) return
        singleImportState = SingleImportState.Working("正在读取本地文件…")
        scope.launch {
            try {
                val summary = installer.import(ImportSource.LocalFile(uri), token = null) { message ->
                    scope.launch(Dispatchers.Main.immediate) {
                        if (singleImportState is SingleImportState.Working) {
                            singleImportState = SingleImportState.Working(message)
                        }
                    }
                }
                singleImportState = SingleImportState.Success(summary)
                onImported(summary)
            } catch (e: ImportException) {
                singleImportState = SingleImportState.Error(e.message ?: "导入失败")
            } catch (e: Exception) {
                singleImportState = SingleImportState.Error("导入失败：${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    val localPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) startLocalImport(uri)
    }
    val isWorking = busyBookId != null || addingRepo || singleImportState is SingleImportState.Working

    ArtBottomSheet(onDismissRequest = { if (!isWorking) onDismiss() }, scrollable = true) {
        SheetHeader(
            title = "导入 GitHub 书目包",
            subtitle = "默认读取个人 Art-Books 仓库，也可添加其他公开 GitHub 书库，或直接导入单本书目包",
            trailing = {
                ArtIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "关闭书目导入",
                    onClick = { if (!isWorking) onDismiss() },
                    style = ArtButtonStyle.GLASS,
                    size = 40.dp,
                    enabled = !isWorking,
                )
            },
        )

        val loadedIndex = (state as? CatalogState.Loaded)?.index
        GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 6.dp, padding = PaddingValues(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(if (activeRepo.equals(defaultRepo, ignoreCase = true)) "当前 · 默认书库" else "当前 · 其他 GitHub 书库", style = ArtType.Caption1Medium, color = colors.labelSecondary)
                    Spacer(Modifier.height(3.dp))
                    Text(activeRepo, style = ArtType.Title3, color = colors.labelPrimary)
                    Text("github.com/$activeRepo", style = ArtType.Caption1, color = colors.accent)
                }
                PillTag(
                    text = loadedIndex?.let { "${it.allBooks.size} 本书" } ?: "读取中",
                    color = colors.accent,
                )
            }
            if (loadedIndex != null) {
                val installedCount = loadedIndex.allBooks.count { installedFor(it) != null }
                val updateableCount = loadedIndex.allBooks.count { book ->
                    val installed = installedFor(book)
                    installed != null && !installed.isDefault && book.version.isNotBlank() && installed.version != book.version
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "共 ${loadedIndex.allBooks.size} 本书 · 已安装/内置 $installedCount 本 · 可更新 $updateableCount 本",
                    style = ArtType.Caption1Medium,
                    color = colors.labelSecondary,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                ArtButton(
                    text = "刷新目录",
                    onClick = { loadCatalog() },
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Refresh,
                    style = ArtButtonStyle.PRIMARY,
                    size = ButtonSize.MEDIUM,
                    enabled = !isWorking && state !is CatalogState.Loading,
                    loading = state is CatalogState.Loading,
                )
                ArtButton(
                    text = "打开仓库",
                    onClick = { uriHandler.openUri("https://github.com/$activeRepo") },
                    modifier = Modifier.weight(1f),
                    style = ArtButtonStyle.GLASS,
                    size = ButtonSize.MEDIUM,
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        when (val current = state) {
            CatalogState.Idle, CatalogState.Loading -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassSurface(ArtShapes.cardSmall, elevation = 4.dp)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(color = colors.accent, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(11.dp))
                    Column {
                        Text("正在读取 GitHub 书库目录…", style = ArtType.SubheadlineMedium, color = colors.labelPrimary)
                        Text("仓库需公开可访问，并在根目录提供 arthistory.art-books-index/1 格式的 index.json。", style = ArtType.Caption1, color = colors.labelSecondary)
                    }
                }
            }
            is CatalogState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.red.copy(alpha = if (colors.dark) 0.16f else 0.09f))
                        .padding(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = colors.red, modifier = Modifier.padding(top = 1.dp).size(19.dp))
                        Spacer(Modifier.width(9.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("暂时无法访问书库", style = ArtType.SubheadlineMedium, color = colors.red)
                            Spacer(Modifier.height(4.dp))
                            Text(current.message, style = ArtType.Footnote, color = colors.labelPrimary)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "请确认仓库公开可访问，并检查根目录的 index.json、分支和书目路径是否正确。",
                        style = ArtType.Caption1,
                        color = colors.labelSecondary,
                    )
                }
            }
            is CatalogState.Loaded -> {
                val index = current.index
                if (index.categories.isEmpty() || index.allBooks.isEmpty()) {
                    Text("书库中还没有书目包。", style = ArtType.Footnote, color = colors.labelSecondary)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val installedCount = index.allBooks.count { installedFor(it) != null }
                        Text(
                            text = "共 ${index.categories.size} 个分类 · ${index.allBooks.size} 本书目 · 已安装/内置 $installedCount 本",
                            style = ArtType.Caption1Medium,
                            color = colors.labelSecondary,
                            modifier = Modifier.weight(1f),
                        )
                        if (index.updatedAt.isNotBlank()) {
                            Text("索引更新：${index.updatedAt.take(10)}", style = ArtType.Caption2, color = colors.labelTertiary)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    successMessage?.let { msg ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.green.copy(alpha = if (colors.dark) 0.16f else 0.1f))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(msg, style = ArtType.FootnoteSemibold, color = colors.green)
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    importError?.let { msg ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.red.copy(alpha = if (colors.dark) 0.16f else 0.09f))
                                .padding(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = colors.red, modifier = Modifier.padding(top = 1.dp).size(17.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("导入失败：$msg", style = ArtType.Footnote, color = colors.labelPrimary)
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    var remainingVisible = visibleBookCount
                    index.categories.forEach { category ->
                        val visibleBooks = category.books.take(remainingVisible)
                        remainingVisible = (remainingVisible - visibleBooks.size).coerceAtLeast(0)
                        if (visibleBooks.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(category.title, style = ArtType.Title3, color = colors.labelPrimary)
                                    if (category.description.isNotBlank()) {
                                        Text(category.description, style = ArtType.Caption1, color = colors.labelSecondary)
                                    }
                                }
                                PillTag(
                                    text = if (visibleBooks.size == category.books.size) {
                                        "${category.books.size} 本"
                                    } else {
                                        "${visibleBooks.size}/${category.books.size} 本"
                                    },
                                    color = colors.accent,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            visibleBooks.forEach { book ->
                                ArtBooksBookCard(
                                    book = book,
                                    installed = installedFor(book),
                                    catalogClient = catalogClient,
                                    repo = activeRepo,
                                    isBusy = busyBookId == book.id,
                                    anyBusy = isWorking,
                                    progressMessage = progressMessage,
                                    onImport = { importBook(book) },
                                )
                                Spacer(Modifier.height(10.dp))
                            }
                        }
                    }
                    if (visibleBookCount < index.allBooks.size) {
                        Spacer(Modifier.height(4.dp))
                        ArtButton(
                            text = "加载更多（剩余 ${index.allBooks.size - visibleBookCount} 本）",
                            onClick = { visibleBookCount += 24 },
                            modifier = Modifier.fillMaxWidth(),
                            style = ArtButtonStyle.GLASS,
                            size = ButtonSize.MEDIUM,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("其他 GitHub 仓库", style = ArtType.Title3, color = colors.labelPrimary)
        Spacer(Modifier.height(4.dp))
        Text(
            "添加其他公开 GitHub 书库后，会在上方切换并显示其书目目录；仓库根目录需要提供 index.json。",
            style = ArtType.Footnote,
            color = colors.labelSecondary,
        )
        if (!activeRepo.equals(defaultRepo, ignoreCase = true)) {
            Spacer(Modifier.height(9.dp))
            ArtButton(
                text = "切换回默认书库 $defaultRepo",
                onClick = {
                    activeRepo = defaultRepo
                    loadedRepo = null
                    state = CatalogState.Idle
                },
                modifier = Modifier.fillMaxWidth(),
                style = ArtButtonStyle.GLASS,
                size = ButtonSize.MEDIUM,
                enabled = !isWorking,
            )
        }
        if (customRepos.isNotEmpty()) {
            Spacer(Modifier.height(9.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                customRepos.forEach { customRepo ->
                    RepoChoiceChip(
                        repo = customRepo,
                        selected = activeRepo.equals(customRepo, ignoreCase = true),
                        removable = true,
                        enabled = !isWorking,
                        onClick = {
                            activeRepo = customRepo
                            loadedRepo = null
                            state = CatalogState.Idle
                        },
                        onRemove = {
                            onRemoveRepo(customRepo)
                            if (activeRepo.equals(customRepo, ignoreCase = true)) {
                                activeRepo = defaultRepo
                                loadedRepo = null
                                state = CatalogState.Idle
                            }
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        ArtTextField(
            value = repoInput,
            onValueChange = {
                repoInput = it
                repoInputError = null
            },
            placeholder = "owner/repo 或 https://github.com/owner/repo",
            leadingIcon = Icons.Rounded.Link,
            enabled = !isWorking,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { addRepo() }),
        )
        repoInputError?.let { message ->
            Spacer(Modifier.height(5.dp))
            Text(message, style = ArtType.Caption1, color = colors.red)
        }
        Spacer(Modifier.height(8.dp))
        ArtButton(
            text = if (addingRepo) "正在添加并读取目录…" else "添加仓库并读取书库目录",
            onClick = { addRepo() },
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Rounded.Add,
            style = ArtButtonStyle.TINTED,
            size = ButtonSize.MEDIUM,
            enabled = !isWorking && repoInput.isNotBlank(),
            loading = addingRepo,
        )
        Spacer(Modifier.height(18.dp))
        Text("其他导入方式", style = ArtType.Title3, color = colors.labelPrimary)
        Spacer(Modifier.height(4.dp))
        Text(
            "可直接粘贴 GitHub 仓库、book-package.json 或 Release ZIP 链接，也可以选择本地 JSON/ZIP 文件导入单本书目包。",
            style = ArtType.Footnote,
            color = colors.labelSecondary,
        )
        Spacer(Modifier.height(10.dp))
        ArtTextField(
            value = directUrl,
            onValueChange = {
                directUrl = it
                if (singleImportState is SingleImportState.Error || singleImportState is SingleImportState.Success) {
                    singleImportState = SingleImportState.Idle
                }
            },
            placeholder = "https://github.com/owner/repo 或 .json / .zip 直链",
            leadingIcon = Icons.Rounded.Link,
            enabled = !isWorking,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { startRemoteImport() }),
        )
        Spacer(Modifier.height(9.dp))
        ArtButton(
            text = if (singleImportState is SingleImportState.Working) "正在导入…" else "从链接导入单本书目包",
            onClick = { startRemoteImport() },
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Rounded.Download,
            style = ArtButtonStyle.PRIMARY,
            size = ButtonSize.MEDIUM,
            enabled = !isWorking && directUrl.isNotBlank(),
            loading = singleImportState is SingleImportState.Working,
        )
        Spacer(Modifier.height(8.dp))
        ArtButton(
            text = "选择本地 .zip / .json 文件",
            onClick = { localPicker.launch(arrayOf("*/*")) },
            modifier = Modifier.fillMaxWidth(),
            icon = Icons.Rounded.FolderOpen,
            style = ArtButtonStyle.GLASS,
            size = ButtonSize.MEDIUM,
            enabled = !isWorking,
        )
        when (val current = singleImportState) {
            SingleImportState.Idle -> Unit
            is SingleImportState.Working -> {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().glassSurface(ArtShapes.cardSmall, elevation = 4.dp).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(color = colors.accent, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(11.dp))
                    Text(current.message, style = ArtType.SubheadlineMedium, color = colors.labelPrimary)
                }
            }
            is SingleImportState.Success -> {
                Spacer(Modifier.height(10.dp))
                Text(
                    if (current.summary.updated) {
                        "已更新《${current.summary.title}》，共 ${current.summary.questionCount} 道题"
                    } else {
                        "已导入《${current.summary.title}》，共 ${current.summary.questionCount} 道题"
                    },
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(colors.green.copy(alpha = if (colors.dark) 0.16f else 0.1f))
                        .padding(12.dp),
                    style = ArtType.FootnoteSemibold,
                    color = colors.green,
                )
            }
            is SingleImportState.Error -> {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(colors.red.copy(alpha = if (colors.dark) 0.16f else 0.09f))
                        .padding(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = colors.red, modifier = Modifier.padding(top = 1.dp).size(17.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("导入失败：${current.message}", style = ArtType.Footnote, color = colors.labelPrimary)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            "书库仓库需在根目录提供 index.json。内置书目随应用更新；同 ID 的外部书目包会更新内容并保留已有题目进度。",
            style = ArtType.Caption1,
            color = colors.labelTertiary,
        )
    }
}

@Composable
private fun RepoChoiceChip(
    repo: String,
    selected: Boolean,
    removable: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = ArtTheme.colors
    Row(
        modifier = Modifier
            .clip(ArtShapes.pill)
            .background(if (selected) colors.accent.copy(alpha = 0.16f) else colors.fillQuaternary)
            .border(1.dp, if (selected) colors.accent.copy(alpha = 0.55f) else colors.separator, ArtShapes.pill)
            .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .padding(start = 12.dp, end = if (removable) 3.dp else 12.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = repo,
            style = ArtType.Caption1Medium.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
            color = if (selected) colors.accent else colors.labelPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (removable) {
            ArtIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "移除 $repo",
                onClick = onRemove,
                style = ArtButtonStyle.PLAIN,
                size = 24.dp,
                iconSize = 13.dp,
                tint = colors.labelSecondary,
                enabled = enabled,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArtBooksBookCard(
    book: ArtBooksBook,
    installed: com.arthistoryquiz.app.data.model.Book?,
    catalogClient: ArtBooksCatalogClient,
    repo: String,
    isBusy: Boolean,
    anyBusy: Boolean,
    progressMessage: String,
    onImport: () -> Unit,
) {
    val colors = ArtTheme.colors
    val displayTitle = cleanBookTitle(book.title)
    val bankLabel = bankLabelFor(book.bankType, book.id, book.title)
    val cover by produceState<ImageBitmap?>(initialValue = null, book.id, book.coverPath) {
        value = catalogClient.loadCover(repo, book, token = null)
    }
    GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 8.dp, padding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .width(64.dp)
                    .height(88.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.accent),
                contentAlignment = Alignment.Center,
            ) {
                if (cover != null) {
                    Image(bitmap = cover!!, contentDescription = "${displayTitle}封面", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Text(displayTitle.take(1), style = ArtType.Title2.copy(fontSize = 24.sp), color = Color.White)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = displayTitle,
                        style = ArtType.Headline,
                        color = colors.labelPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(6.dp))
                    when {
                        installed?.isDefault == true -> PillTag(text = "已内置", color = colors.green)
                        installed != null -> PillTag(
                            text = if (book.version.isNotBlank() && installed.version != book.version) "可更新" else "已安装",
                            color = if (book.version.isNotBlank() && installed.version != book.version) colors.orange else colors.accent,
                        )
                        book.version.isNotBlank() -> PillTag(text = "v${book.version}", color = colors.labelSecondary)
                    }
                }
                if (bankLabel.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(bankLabel, style = ArtType.Caption2, color = colors.labelSecondary)
                }
                if (book.subtitle.isNotBlank() || book.authorsText.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = listOf(
                            book.subtitle.takeIf { it.isNotBlank() && it != bankLabel }.orEmpty(),
                            book.authorsText,
                        ).filter { it.isNotBlank() }.joinToString(" · "),
                        style = ArtType.Footnote,
                        color = colors.labelSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (book.updatedAt.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text("更新于 ${book.updatedAt}", style = ArtType.Caption2, color = colors.labelTertiary)
                }
                val publication = listOf(book.publisher, book.year, book.edition)
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(" · ")
                if (publication.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = publication,
                        style = ArtType.Caption1,
                        color = colors.labelTertiary,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = buildList {
                        add("${book.questionCount} 道题")
                        add("${book.knowledgePointCount} 个知识点")
                        add("${book.unitCount} 个单元")
                        if (book.moduleCount > 0) add("${book.moduleCount} 个模块")
                    }.joinToString(" · ") +
                        if (book.difficultyIndex > 0) " · 难度 ${book.difficultyIndex}" else "",
                    style = ArtType.Caption1Medium,
                    color = colors.accent,
                )
                if (book.description.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(book.description, style = ArtType.Footnote, color = colors.labelSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (book.knowledgePointTitles.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        book.knowledgePointTitles.take(3).forEach { title ->
                            PillTag(text = title, color = colors.labelSecondary)
                        }
                        if (book.knowledgePointCount > 3) {
                            PillTag(text = "+${book.knowledgePointCount - 3}", color = colors.labelSecondary)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (isBusy) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                CircularProgressIndicator(color = colors.accent, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(progressMessage, style = ArtType.Caption1, color = colors.labelSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        when {
            installed?.isDefault == true -> {
                ArtButton(
                    text = "已内置（随应用更新）",
                    onClick = {},
                    modifier = Modifier.fillMaxWidth(),
                    style = ArtButtonStyle.GLASS,
                    size = ButtonSize.MEDIUM,
                    enabled = false,
                )
            }
            else -> {
                val canUpdate = installed != null && book.version.isNotBlank() && installed.version != book.version
                ArtButton(
                    text = when {
                        installed == null -> "下载并导入"
                        canUpdate -> "更新到 v${book.version.ifBlank { "最新" }}"
                        else -> "重新导入"
                    },
                    onClick = onImport,
                    modifier = Modifier.fillMaxWidth(),
                    style = ArtButtonStyle.PRIMARY,
                    size = ButtonSize.MEDIUM,
                    enabled = !anyBusy,
                    loading = isBusy,
                )
            }
        }
    }
}

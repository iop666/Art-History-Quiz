package com.arthistoryquiz.app.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arthistoryquiz.app.data.ArtBooksBook
import com.arthistoryquiz.app.data.ArtBooksCatalogClient
import com.arthistoryquiz.app.data.ArtBooksCatalogException
import com.arthistoryquiz.app.data.ArtBooksIndex
import com.arthistoryquiz.app.data.BookPackageInstaller
import com.arthistoryquiz.app.data.DEFAULT_ART_BOOKS_REPO
import com.arthistoryquiz.app.data.ImportSource
import com.arthistoryquiz.app.data.githubContentsApiUrl
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.ImportedBookSummary
import com.arthistoryquiz.app.data.model.UserSettings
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

@Composable
fun ArtBooksSheet(
    data: BankData,
    settings: UserSettings,
    catalogClient: ArtBooksCatalogClient,
    installer: BookPackageInstaller,
    onSaveToken: (String) -> Unit,
    onImported: (ImportedBookSummary) -> Unit,
    onDismiss: () -> Unit,
    repo: String = DEFAULT_ART_BOOKS_REPO,
) {
    val colors = ArtTheme.colors
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    var tokenInput by rememberSaveable { mutableStateOf(settings.githubToken) }
    var state by remember { mutableStateOf<CatalogState>(CatalogState.Idle) }
    var busyBookId by remember { mutableStateOf<String?>(null) }
    var progressMessage by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    fun loadCatalog(token: String) {
        if (busyBookId != null) return
        state = CatalogState.Loading
        scope.launch {
            try {
                val index = catalogClient.fetchIndex(repo, token.trim().takeIf { it.isNotBlank() })
                state = CatalogState.Loaded(index)
            } catch (e: ArtBooksCatalogException) {
                state = CatalogState.Error(e.message ?: "读取书库失败")
            } catch (e: Exception) {
                state = CatalogState.Error("读取书库失败：${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    LaunchedEffect(Unit) {
        loadCatalog(settings.githubToken)
    }

    fun importBook(book: ArtBooksBook) {
        if (busyBookId != null) return
        importError = null
        successMessage = null
        busyBookId = book.id
        progressMessage = "正在连接 Art-Books…"
        val token = tokenInput.trim().takeIf { it.isNotBlank() }
        scope.launch {
            try {
                val url = githubContentsApiUrl(repo, book.packagePath, "main")
                val summary = installer.import(ImportSource.Remote(url), token = token) { message ->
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

    ArtBottomSheet(onDismissRequest = { if (busyBookId == null) onDismiss() }, scrollable = true) {
        SheetHeader(
            title = "Art-Books 在线书库",
            subtitle = "私有书目仓库 · $repo",
            trailing = {
                ArtIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "关闭在线书库",
                    onClick = { if (busyBookId == null) onDismiss() },
                    style = ArtButtonStyle.GLASS,
                    size = 40.dp,
                    enabled = busyBookId == null,
                )
            },
        )

        GlassCard(modifier = Modifier.fillMaxWidth(), elevation = 4.dp, padding = PaddingValues(14.dp)) {
            Text(
                text = "GitHub 访问令牌（仅保存在本机）",
                style = ArtType.SubheadlineMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.labelPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Art-Books 为私有仓库，需要在 GitHub 生成只读 Token（Contents: Read）后粘贴到这里；令牌只保存在本机设置中，用于读取私有书库。",
                style = ArtType.Caption1,
                color = colors.labelSecondary,
            )
            Spacer(Modifier.height(10.dp))
            ArtTextField(
                value = tokenInput,
                onValueChange = { tokenInput = it },
                placeholder = "github_pat_… 或 ghp_…",
                leadingIcon = Icons.Rounded.Key,
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    keyboard?.hide()
                    onSaveToken(tokenInput.trim())
                    loadCatalog(tokenInput)
                }),
            )
            Spacer(Modifier.height(10.dp))
            ArtButton(
                text = "保存令牌并刷新书库",
                onClick = {
                    keyboard?.hide()
                    onSaveToken(tokenInput.trim())
                    loadCatalog(tokenInput)
                },
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Rounded.Refresh,
                style = ArtButtonStyle.PRIMARY,
                size = ButtonSize.MEDIUM,
                enabled = busyBookId == null && state !is CatalogState.Loading,
                loading = state is CatalogState.Loading,
            )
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
                        Text("正在读取 Art-Books 目录…", style = ArtType.SubheadlineMedium, color = colors.labelPrimary)
                        Text("私有仓库需要有效 Token；如果尚未配置，请先在上方填写。", style = ArtType.Caption1, color = colors.labelSecondary)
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
                        text = "获取 Token：GitHub → Settings → Developer settings → Personal access tokens → Fine-grained tokens，仅授予 $repo 的 Contents 读取权限。",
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
                        Text(
                            text = "共 ${index.categories.size} 个分类 · ${index.allBooks.size} 本书目",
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
                    index.categories.forEach { category ->
                        if (category.books.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(category.title, style = ArtType.Title3, color = colors.labelPrimary)
                                    if (category.description.isNotBlank()) {
                                        Text(category.description, style = ArtType.Caption1, color = colors.labelSecondary)
                                    }
                                }
                                PillTag(text = "${category.books.size} 本", color = colors.accent)
                            }
                            Spacer(Modifier.height(8.dp))
                            category.books.forEach { book ->
                                ArtBooksBookCard(
                                    book = book,
                                    installed = data.bookById(book.id),
                                    catalogClient = catalogClient,
                                    repo = repo,
                                    token = tokenInput.trim().takeIf { it.isNotBlank() },
                                    isBusy = busyBookId == book.id,
                                    anyBusy = busyBookId != null,
                                    progressMessage = progressMessage,
                                    onImport = { importBook(book) },
                                )
                                Spacer(Modifier.height(10.dp))
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "提示：书库中的书目包与内置书目同 ID 时会显示“已内置”；内置书目随应用更新，无需重复下载。",
            style = ArtType.Caption1,
            color = colors.labelTertiary,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArtBooksBookCard(
    book: ArtBooksBook,
    installed: com.arthistoryquiz.app.data.model.Book?,
    catalogClient: ArtBooksCatalogClient,
    repo: String,
    token: String?,
    isBusy: Boolean,
    anyBusy: Boolean,
    progressMessage: String,
    onImport: () -> Unit,
) {
    val colors = ArtTheme.colors
    val cover by produceState<ImageBitmap?>(initialValue = null, book.id, book.coverPath, token) {
        value = catalogClient.loadCover(repo, book, token)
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
                    Image(bitmap = cover!!, contentDescription = "${book.title}封面", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Text(book.title.take(1), style = ArtType.Title2.copy(fontSize = 24.sp), color = Color.White)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = book.title,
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
                if (book.subtitle.isNotBlank() || book.authorsText.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = listOf(book.subtitle, book.authorsText).filter { it.isNotBlank() }.joinToString(" · "),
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
                if (book.publisher.isNotBlank() || book.year.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = listOf(book.publisher, book.year).filter { it.isNotBlank() }.joinToString(" · "),
                        style = ArtType.Caption1,
                        color = colors.labelTertiary,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${book.questionCount} 道题 · ${book.knowledgePointCount} 个知识点 · ${book.unitCount} 个单元" +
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

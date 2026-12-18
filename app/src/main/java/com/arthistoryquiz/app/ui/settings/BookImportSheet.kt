package com.arthistoryquiz.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arthistoryquiz.app.data.BookPackageInstaller
import com.arthistoryquiz.app.data.ImportException
import com.arthistoryquiz.app.data.ImportSource
import com.arthistoryquiz.app.data.model.ImportedBookSummary
import com.arthistoryquiz.app.ui.components.ArtBottomSheet
import com.arthistoryquiz.app.ui.components.ArtButton
import com.arthistoryquiz.app.ui.components.ArtButtonStyle
import com.arthistoryquiz.app.ui.components.ArtIconButton
import com.arthistoryquiz.app.ui.components.ArtTextField
import com.arthistoryquiz.app.ui.components.glassSurface
import com.arthistoryquiz.app.ui.components.IconTile
import com.arthistoryquiz.app.ui.components.PillTag
import com.arthistoryquiz.app.ui.components.SheetHeader
import com.arthistoryquiz.app.ui.theme.ArtShapes
import com.arthistoryquiz.app.ui.theme.ArtTheme
import com.arthistoryquiz.app.ui.theme.ArtType
import com.arthistoryquiz.app.ui.theme.ButtonSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private sealed interface ImportStatus {
    data object Idle : ImportStatus
    data class Working(val message: String) : ImportStatus
    data class Success(val summary: ImportedBookSummary) : ImportStatus
    data class Error(val message: String) : ImportStatus
}

@Composable
fun BookImportSheet(
    installer: BookPackageInstaller,
    onDismiss: () -> Unit,
    onImported: (ImportedBookSummary) -> Unit,
) {
    val colors = ArtTheme.colors
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    var url by rememberSaveable { mutableStateOf("") }
    var status by remember { mutableStateOf<ImportStatus>(ImportStatus.Idle) }
    var showHelp by rememberSaveable { mutableStateOf(false) }
    val isWorking = status is ImportStatus.Working

    fun startRemote() {
        if (url.isBlank() || status is ImportStatus.Working) return
        keyboard?.hide()
        status = ImportStatus.Working("正在解析链接…")
        scope.launch {
            try {
                val summary = installer.import(ImportSource.Remote(url)) { message ->
                    scope.launch(Dispatchers.Main.immediate) {
                        if (status is ImportStatus.Working) status = ImportStatus.Working(message)
                    }
                }
                status = ImportStatus.Success(summary)
            } catch (e: ImportException) {
                status = ImportStatus.Error(e.message ?: "导入失败")
            } catch (e: Exception) {
                status = ImportStatus.Error("导入失败：${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    fun startLocal(uri: android.net.Uri) {
        if (status is ImportStatus.Working) return
        status = ImportStatus.Working("正在读取本地文件…")
        scope.launch {
            try {
                val summary = installer.import(ImportSource.LocalFile(uri)) { message ->
                    scope.launch(Dispatchers.Main.immediate) {
                        if (status is ImportStatus.Working) status = ImportStatus.Working(message)
                    }
                }
                status = ImportStatus.Success(summary)
            } catch (e: ImportException) {
                status = ImportStatus.Error(e.message ?: "导入失败")
            } catch (e: Exception) {
                status = ImportStatus.Error("导入失败：${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) startLocal(uri)
    }

    ArtBottomSheet(onDismissRequest = { if (!isWorking) onDismiss() }, scrollable = true) {
        when (val current = status) {
            is ImportStatus.Success -> {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    IconTile(color = colors.green, size = 66.dp, shape = CircleShape) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = colors.green, modifier = Modifier.size(34.dp))
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = if (current.summary.updated) "书目包已更新" else "书目包导入成功",
                        style = ArtType.Title2,
                        color = colors.labelPrimary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "《${current.summary.title}》",
                        style = ArtType.Title3,
                        color = colors.labelPrimary,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "共收录 ${current.summary.questionCount} 道题，配图已下载到本机，可离线刷题。你可以在「题库 → 书目」中找到它。",
                        style = ArtType.Subheadline,
                        color = colors.labelSecondary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    Spacer(Modifier.height(22.dp))
                    ArtButton(
                        text = "完成",
                        onClick = { onImported(current.summary) },
                        modifier = Modifier.fillMaxWidth(),
                        style = ArtButtonStyle.PRIMARY,
                        size = ButtonSize.LARGE,
                    )
                }
            }

            else -> {
                SheetHeader(
                    title = "导入书目包",
                    subtitle = "从 GitHub 或本地安装单本书目包",
                    trailing = {
                        ArtIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "关闭导入面板",
                            onClick = { if (!isWorking) onDismiss() },
                            style = ArtButtonStyle.GLASS,
                            size = 40.dp,
                            enabled = !isWorking,
                        )
                    },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PillTag(text = "arthistory.book-package/1", color = colors.accent)
                    PillTag(text = "JSON", color = colors.indigo)
                    PillTag(text = "ZIP", color = colors.purple)
                    PillTag(text = "离线可用", color = colors.green)
                }
                Spacer(Modifier.height(14.dp))
                ArtTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        if (status is ImportStatus.Error || status is ImportStatus.Success) status = ImportStatus.Idle
                    },
                    placeholder = "https://github.com/owner/repo",
                    leadingIcon = Icons.Rounded.Link,
                    enabled = !isWorking,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { startRemote() }),
                    trailingIcon = if (url.isNotEmpty() && !isWorking) {
                        {
                            ArtIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "清空链接",
                                onClick = { url = "" },
                                style = ArtButtonStyle.TINTED,
                                size = 28.dp,
                                iconSize = 15.dp,
                                tint = colors.labelSecondary,
                            )
                        }
                    } else null,
                )
                Spacer(Modifier.height(11.dp))
                ArtButton(
                    text = if (isWorking) "正在导入…" else "从 GitHub 导入",
                    onClick = { startRemote() },
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Rounded.Download,
                    style = ArtButtonStyle.PRIMARY,
                    size = ButtonSize.LARGE,
                    enabled = !isWorking && url.isNotBlank(),
                    loading = isWorking,
                )
                Spacer(Modifier.height(9.dp))
                ArtButton(
                    text = "选择本地 .zip / .json 文件",
                    onClick = { picker.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Rounded.FolderOpen,
                    style = ArtButtonStyle.GLASS,
                    size = ButtonSize.MEDIUM,
                    enabled = !isWorking,
                )

                AnimatedContent(
                    targetState = status,
                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
                    label = "importStatus",
                ) { s ->
                    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        when (s) {
                            is ImportStatus.Working -> {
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
                                        Text(s.message, style = ArtType.SubheadlineMedium, color = colors.labelPrimary)
                                        Spacer(Modifier.height(2.dp))
                                        Text("正在校验内容与准备配图，请稍候…", style = ArtType.Caption1, color = colors.labelSecondary)
                                    }
                                }
                            }
                            is ImportStatus.Error -> {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(colors.red.copy(alpha = if (colors.dark) 0.16f else 0.09f))
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = colors.red, modifier = Modifier.padding(top = 1.dp).size(19.dp))
                                    Spacer(Modifier.width(9.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("导入未完成", style = ArtType.SubheadlineMedium.copy(color = colors.red))
                                        Spacer(Modifier.height(4.dp))
                                        Text(s.message, style = ArtType.Footnote, color = colors.labelPrimary)
                                    }
                                }
                            }
                            else -> Unit
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ArtShapes.pill)
                        .clickable { showHelp = !showHelp }
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("支持哪些链接与格式？", style = ArtType.SubheadlineMedium.copy(color = colors.accent), modifier = Modifier.weight(1f))
                    Icon(
                        imageVector = if (showHelp) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
                AnimatedVisibility(
                    visible = showHelp,
                    enter = fadeIn(tween(180)) + expandVertically(tween(220)),
                    exit = fadeOut(tween(120)) + shrinkVertically(tween(180)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glassSurface(ArtShapes.cardSmall, elevation = 4.dp)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        HelpLine("GitHub 仓库", "粘贴 https://github.com/用户/仓库。根目录需有 book-package.json；若没有，会自动尝试读取最新 Release 中的 ZIP 书目包。")
                        HelpLine("直接链接", "支持 raw.githubusercontent.com 上的 book-package.json，或任意 HTTPS 的 .json / .zip 地址。")
                        HelpLine("本地文件", "ZIP 包根目录（或单层目录）包含 book-package.json 与配图即可；本地 JSON 的图片需填写绝对 HTTPS 链接。")
                        HelpLine("校验规则", "每道题必须有 explanation，且每条解析必须有 citations；校验全部通过后才会替换/写入该书目，不会破坏其他书目与进度。")
                        HelpLine("更新书目", "再次导入相同 book.id 的书目包会更新题目内容；ID 相同的题目会保留作答进度、错题与收藏。")
                        HelpLine("完整规范", "见仓库 docs/book-package-format.md 与 samples/book-package/ 示例。")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "导入内容仅保存在本机；书目包不会执行任何代码，只解析 JSON/ZIP 与图片。",
                    style = ArtType.Caption1,
                    color = colors.labelTertiary,
                )
            }
        }
    }
}

@Composable
private fun HelpLine(title: String, body: String) {
    val colors = ArtTheme.colors
    Column {
        Text(title, style = ArtType.Caption1Medium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = colors.labelPrimary)
        Spacer(Modifier.height(1.dp))
        Text(body, style = ArtType.Caption1, color = colors.labelSecondary)
    }
}

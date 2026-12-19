package com.arthistoryquiz.app.data

import android.content.Context
import android.net.Uri
import com.arthistoryquiz.app.data.model.ImportedBookSummary
import com.arthistoryquiz.app.data.model.QuestionImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

sealed interface ImportSource {
    data class Remote(val url: String) : ImportSource
    data class LocalFile(val uri: Uri) : ImportSource
}

class ImportException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Installs single-book packages from GitHub links, direct URLs or local `.zip` / `.json` files.
 * External images are downloaded/copied into `filesDir/packages/<bookId>/` so packages work offline.
 */
class BookPackageInstaller(
    private val context: Context,
    private val repository: QuizRepository,
    private val allowInsecureHttp: Boolean = false,
) {
    @Volatile
    private var activeToken: String? = null

    private fun Request.Builder.withGithubAuth(url: String): Request.Builder {
        val host = url.toHttpUrlOrNull()?.host?.lowercase()
        val token = activeToken
        if (!token.isNullOrBlank() && host != null &&
            (host == "github.com" || host == "raw.githubusercontent.com" || host == "api.github.com" || host.endsWith(".githubusercontent.com"))
        ) {
            header("Authorization", "Bearer $token")
        }
        return this
    }

    private fun Request.Builder.withGithubRawAccept(url: String): Request.Builder {
        val parsed = url.toHttpUrlOrNull()
        if (parsed != null && parsed.host.equals("api.github.com", ignoreCase = true) &&
            parsed.encodedPath.contains("/contents")
        ) {
            header("Accept", "application/vnd.github.raw+json")
            header("X-GitHub-Api-Version", "2022-11-28")
        }
        return this
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun import(
        source: ImportSource,
        token: String? = null,
        onProgress: (String) -> Unit = {},
    ): ImportedBookSummary = withContext(Dispatchers.IO) {
        activeToken = token?.trim()?.takeIf { it.isNotBlank() }
        val stagingRoot = File(context.filesDir, "packages")
        if (!stagingRoot.exists()) stagingRoot.mkdirs()
        val tempId = "tmp-${System.nanoTime()}"
        val workDir = File(context.cacheDir, "import-$tempId").apply { mkdirs() }
        try {
            val result = when (source) {
                is ImportSource.Remote -> importRemote(source.url, workDir, onProgress)
                is ImportSource.LocalFile -> importLocal(source.uri, workDir, onProgress)
            }
            result
        } catch (e: PackageValidationException) {
            val shown = e.errors.take(6).joinToString("\n") { "· $it" }
            val more = if (e.errors.size > 6) "\n· 另有 ${e.errors.size - 6} 处问题" else ""
            throw ImportException("书目包校验未通过：\n$shown$more", e)
        } catch (e: ImportException) {
            throw e
        } catch (e: UnknownHostException) {
            throw ImportException("网络连接失败，请检查网络或链接是否正确。", e)
        } catch (e: SocketTimeoutException) {
            throw ImportException("请求超时，请稍后重试或检查网络。", e)
        } catch (e: IOException) {
            throw ImportException("导入失败：${e.message ?: "网络或文件读写异常"}", e)
        } catch (e: Exception) {
            throw ImportException("导入失败：${e.message ?: e.javaClass.simpleName}", e)
        } finally {
            activeToken = null
            workDir.deleteRecursively()
        }
    }

    // region Remote resolution

    private suspend fun importRemote(
        input: String,
        workDir: File,
        onProgress: (String) -> Unit,
    ): ImportedBookSummary {
        val url = normalizeUrl(input)
        report(onProgress, "正在解析链接…")
        val resource = resolveRemote(url, onProgress)
        return when (resource) {
            is RemoteResource.Manifest -> installFromManifest(
                json = resource.json,
                baseUrl = resource.baseUrl,
                repoUrl = resource.repoUrl,
                sourceLabel = "github",
                workDir = workDir,
                onProgress = onProgress,
            )
            is RemoteResource.Zip -> installFromZipBytes(
                bytes = resource.bytes,
                repoUrl = resource.repoUrl,
                sourceLabel = "github",
                workDir = workDir,
                onProgress = onProgress,
            )
        }
    }

    private fun normalizeUrl(input: String): String {
        val trimmed = input.trim().trim('"', '\'', ' ')
        if (trimmed.isEmpty()) throw ImportException("请输入 GitHub 仓库地址或书目包链接。")
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val parsed = withScheme.toHttpUrlOrNull() ?: throw ImportException("链接格式不正确：$trimmed")
        if (parsed.scheme != "https" && !(allowInsecureHttp && parsed.scheme == "http")) {
            throw ImportException("仅支持 HTTPS 链接，请检查输入。")
        }
        return parsed.toString()
    }

    private sealed interface RemoteResource {
        data class Manifest(val json: String, val baseUrl: String, val repoUrl: String?) : RemoteResource
        data class Zip(val bytes: ByteArray, val repoUrl: String?) : RemoteResource
    }

    private suspend fun resolveRemote(url: String, onProgress: (String) -> Unit): RemoteResource {
        val httpUrl = url.toHttpUrlOrNull() ?: throw ImportException("链接格式不正确。")
        val host = httpUrl.host.lowercase()
        val segments = httpUrl.pathSegments.filter { it.isNotEmpty() }

        if (host == "github.com") {
            if (segments.size < 2) throw ImportException("GitHub 链接不完整，应类似 https://github.com/owner/repo")
            val owner = segments[0]
            val repo = segments[1].removeSuffix(".git")
            val base = "https://github.com/$owner/$repo"

            // Release asset download URL (e.g. /releases/download/v1/book.zip) or other direct archive.
            if (segments.size >= 3 && segments[2] == "releases" && (segments.size >= 4 && segments[3] == "download")) {
                return RemoteResource.Zip(downloadBytes(url, MAX_ZIP_BYTES, onProgress, "正在下载 Release 书目包…"), base)
            }
            if (segments.size >= 5 && segments[2] == "releases" && segments[3] == "tag") {
                report(onProgress, "正在查找 Release 书目包…")
                return RemoteResource.Zip(fetchReleaseZip(owner, repo, tag = segments[4], onProgress), base)
            }
            // GitHub blob URL for a manifest JSON.
            if (segments.size >= 5 && segments[2] == "blob") {
                val branch = segments[3]
                val restPath = segments.drop(4).joinToString("/")
                val apiUrl = githubContentsApiUrl("$owner/$repo", restPath, branch)
                val raw = "https://raw.githubusercontent.com/$owner/$repo/$branch/$restPath"
                if (restPath.endsWith(".zip", ignoreCase = true)) {
                    val bytes = runCatching { downloadBytes(apiUrl, MAX_ZIP_BYTES, onProgress, "正在下载书目包…") }
                        .getOrElse { downloadBytes(raw, MAX_ZIP_BYTES, onProgress, "正在下载书目包…") }
                    return RemoteResource.Zip(bytes, base)
                }
                val apiJson = runCatching { downloadText(apiUrl, onProgress, "正在下载书目包描述…") }.getOrNull()
                if (apiJson != null) {
                    val dirPath = restPath.substringBeforeLast('/', "")
                    return RemoteResource.Manifest(apiJson, githubContentsApiUrl("$owner/$repo", dirPath, branch), base)
                }
                val json = downloadText(raw, onProgress, "正在下载书目包描述…")
                return RemoteResource.Manifest(json, raw.substringBeforeLast('/'), base)
            }
            // GitHub tree URL: /tree/<branch>[/path]
            if (segments.size >= 4 && segments[2] == "tree") {
                val branch = segments[3]
                val subPath = segments.drop(4).joinToString("/")
                tryFetchManifestFromApi(owner, repo, branch, subPath, base, onProgress)?.let { return it }
                val rawDir = "https://raw.githubusercontent.com/$owner/$repo/$branch" + if (subPath.isNotBlank()) "/$subPath" else ""
                tryFetchManifest(rawDir, base, onProgress)?.let { return it }
                throw ImportException("该目录下未找到 book-package.json，请确认书目包已发布到仓库中。")
            }
            // Repo root: https://github.com/owner/repo
            if (segments.size == 2) {
                val branch = tryGetDefaultBranch(owner, repo)
                val candidates = listOfNotNull(branch, "main", "master").distinct()
                for (b in candidates) {
                    tryFetchManifestFromApi(owner, repo, b, "", base, onProgress)?.let { return it }
                }
                for (b in candidates) {
                    val rawDir = "https://raw.githubusercontent.com/$owner/$repo/$b"
                    tryFetchManifest(rawDir, base, onProgress)?.let { return it }
                }
                // Fall back to the latest GitHub Release with a zip asset.
                report(onProgress, "仓库根目录未找到描述文件，尝试读取最新 Release…")
                val zipBytes = runCatching { fetchReleaseZip(owner, repo, tag = null, onProgress) }.getOrElse { e ->
                    if (e is ImportException) {
                        throw ImportException("未在仓库根目录找到 book-package.json，且没有可用的 Release ZIP 书目包。", e)
                    }
                    throw e
                }
                return RemoteResource.Zip(zipBytes, base)
            }
            throw ImportException("无法识别的 GitHub 链接，请粘贴仓库地址、Release 链接或 raw 文件链接。")
        }

        // GitHub Contents API URL: https://api.github.com/repos/<owner>/<repo>/contents/<path>?ref=<branch>
        if (host == "api.github.com" && segments.size >= 5 && segments[0] == "repos" && segments[3] == "contents") {
            val owner = segments[1]
            val repo = segments[2].removeSuffix(".git")
            val path = segments.drop(4).joinToString("/")
            val branch = httpUrl.queryParameter("ref") ?: tryGetDefaultBranch(owner, repo) ?: "main"
            val repoUrl = "https://github.com/$owner/$repo"
            if (path.endsWith(".zip", ignoreCase = true)) {
                return RemoteResource.Zip(downloadBytes(url, MAX_ZIP_BYTES, onProgress, "正在下载书目包…"), repoUrl)
            }
            val json = downloadText(url, onProgress, "正在下载书目包描述…") ?: throw ImportException("下载内容为空：$url")
            val dirPath = path.substringBeforeLast('/', "")
            return RemoteResource.Manifest(json, githubContentsApiUrl("$owner/$repo", dirPath, branch), repoUrl)
        }

        // raw.githubusercontent.com or any direct HTTPS URL.
        val repoUrl = if (host == "raw.githubusercontent.com" && segments.size >= 2) {
            "https://github.com/${segments[0]}/${segments[1]}"
        } else null
        if (httpUrl.pathSegments.lastOrNull()?.endsWith(".zip", ignoreCase = true) == true) {
            return RemoteResource.Zip(downloadBytes(url, MAX_ZIP_BYTES, onProgress, "正在下载书目包…"), repoUrl)
        }
        val json = downloadText(url, onProgress, "正在下载书目包描述…")
        return RemoteResource.Manifest(json, url.substringBeforeLast('/'), repoUrl)
    }

    private suspend fun tryFetchManifestFromApi(
        owner: String,
        repo: String,
        branch: String,
        subPath: String,
        repoUrl: String,
        onProgress: (String) -> Unit,
    ): RemoteResource.Manifest? {
        val dir = subPath.trim('/')
        for (name in listOf("book-package.json", "manifest.json")) {
            val path = if (dir.isBlank()) name else "$dir/$name"
            val candidate = githubContentsApiUrl("$owner/$repo", path, branch)
            val json = try {
                httpGetText(candidate, allowNotFound = true)
            } catch (e: Exception) {
                null
            } ?: continue
            report(onProgress, "已找到书目包描述文件")
            return RemoteResource.Manifest(json, githubContentsApiUrl("$owner/$repo", dir, branch), repoUrl)
        }
        return null
    }

    private suspend fun tryFetchManifest(
        rawDir: String,
        repoUrl: String,
        onProgress: (String) -> Unit,
    ): RemoteResource.Manifest? {
        for (name in listOf("book-package.json", "manifest.json")) {
            val candidate = "${rawDir.trimEnd('/')}/$name"
            try {
                val json = httpGetText(candidate, allowNotFound = true) ?: continue
                report(onProgress, "已找到书目包描述文件")
                return RemoteResource.Manifest(json, rawDir.trimEnd('/'), repoUrl)
            } catch (e: ImportException) {
                // A malformed response on one candidate shouldn't hide the next one.
                continue
            }
        }
        return null
    }

    private fun tryGetDefaultBranch(owner: String, repo: String): String? {
        return runCatching {
            val apiUrl = "https://api.github.com/repos/$owner/$repo"
            val req = Request.Builder()
                .url(apiUrl)
                .withGithubAuth(apiUrl)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", USER_AGENT)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                JSONObject(body).optString("default_branch").takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }

    private suspend fun fetchReleaseZip(
        owner: String,
        repo: String,
        tag: String?,
        onProgress: (String) -> Unit,
    ): ByteArray {
        val apiUrl = if (tag == null) {
            "https://api.github.com/repos/$owner/$repo/releases/latest"
        } else {
            "https://api.github.com/repos/$owner/$repo/releases/tags/$tag"
        }
        val req = Request.Builder()
            .url(apiUrl)
            .withGithubAuth(apiUrl)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", USER_AGENT)
            .build()
        val releaseJson = try {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw ImportException("未找到可用的 GitHub Release（HTTP ${resp.code}）。请直接在仓库根目录放置 book-package.json。")
                }
                resp.body?.string() ?: throw ImportException("GitHub Release 返回为空。")
            }
        } catch (e: IOException) {
            throw ImportException("读取 GitHub Release 失败：${e.message}", e)
        }
        val assets = JSONObject(releaseJson).optJSONArray("assets")
        var zipUrl: String? = null
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val a = assets.optJSONObject(i) ?: continue
                val name = a.optString("name")
                if (name.endsWith(".zip", ignoreCase = true)) {
                    zipUrl = a.optString("browser_download_url").takeIf { it.startsWith("https://") }
                    break
                }
            }
        }
        val downloadUrl = zipUrl ?: throw ImportException("最新 Release 中没有 ZIP 书目包。")
        return downloadBytes(downloadUrl, MAX_ZIP_BYTES, onProgress, "正在下载 Release 书目包…")
    }

    private fun httpGetText(url: String, allowNotFound: Boolean): String? {
        val req = Request.Builder().url(url).withGithubAuth(url).withGithubRawAccept(url).header("User-Agent", USER_AGENT).build()
        client.newCall(req).execute().use { resp ->
            if (resp.code == 404 && allowNotFound) return null
            if (!resp.isSuccessful) {
                if (!allowNotFound) throw ImportException("下载失败（HTTP ${resp.code}）：$url")
                return null
            }
            val bytes = resp.body?.bytes() ?: return null
            if (bytes.size > MAX_MANIFEST_BYTES) throw ImportException("描述文件超过 5MB 限制。")
            return bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
        }
    }

    private suspend fun downloadText(url: String, onProgress: (String) -> Unit, message: String): String {
        report(onProgress, message)
        return try {
            httpGetText(url, allowNotFound = false) ?: throw ImportException("下载内容为空：$url")
        } catch (e: IOException) {
            throw ImportException("下载失败，请检查网络或链接：${e.message}", e)
        }
    }

    private suspend fun downloadBytes(
        url: String,
        maxBytes: Long,
        onProgress: (String) -> Unit,
        message: String,
    ): ByteArray {
        report(onProgress, message)
        val req = Request.Builder().url(url).withGithubAuth(url).withGithubRawAccept(url).header("User-Agent", USER_AGENT).build()
        return try {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw ImportException("下载失败（HTTP ${resp.code}）。")
                val body = resp.body ?: throw ImportException("下载内容为空。")
                if (body.contentLength() > maxBytes) throw ImportException("书目包过大（超过 ${maxBytes / 1024 / 1024}MB 限制）。")
                val source = body.byteStream()
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = source.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > maxBytes) throw ImportException("书目包过大（超过 ${maxBytes / 1024 / 1024}MB 限制）。")
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            }
        } catch (e: IOException) {
            throw ImportException("下载失败，请检查网络或链接：${e.message}", e)
        }
    }

    // endregion

    // region Local file

    private suspend fun importLocal(
        uri: Uri,
        workDir: File,
        onProgress: (String) -> Unit,
    ): ImportedBookSummary {
        report(onProgress, "正在读取本地文件…")
        val bytes = readUriBytes(uri, MAX_ZIP_BYTES + 1)
        if (bytes.isEmpty()) throw ImportException("所选文件为空。")
        val isZip = bytes.size >= 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
        return if (isZip) {
            installFromZipBytes(bytes, repoUrl = null, sourceLabel = "local", workDir = workDir, onProgress = onProgress)
        } else {
            if (bytes.size > MAX_MANIFEST_BYTES) throw ImportException("JSON 描述文件超过 5MB 限制。")
            val json = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
            installFromManifest(
                json = json,
                baseUrl = null,
                repoUrl = null,
                sourceLabel = "local",
                workDir = workDir,
                onProgress = onProgress,
            )
        }
    }

    private fun readUriBytes(uri: Uri, maxBytes: Long): ByteArray {
        val input = context.contentResolver.openInputStream(uri) ?: throw ImportException("无法读取所选文件。")
        input.use { stream ->
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                total += read
                if (total > maxBytes) throw ImportException("文件过大，超过导入上限。")
                out.write(buffer, 0, read)
            }
            return out.toByteArray()
        }
    }

    // endregion

    // region Installation

    private suspend fun installFromManifest(
        json: String,
        baseUrl: String?,
        repoUrl: String?,
        sourceLabel: String,
        workDir: File,
        onProgress: (String) -> Unit,
    ): ImportedBookSummary {
        report(onProgress, "正在校验书目包内容…")
        val parsed = BookPackageParser.parse(
            json = json,
            isDefault = false,
            source = sourceLabel,
            repoUrl = repoUrl,
        )
        val stagingDir = File(context.filesDir, "packages/.staging-${parsed.book.id}-${System.nanoTime()}")
        try {
            val imageCount = parsed.questions.count { it.image != null }
            if (imageCount > 0) report(onProgress, "正在准备 $imageCount 张配图…")
            var index = 0
            val updatedQuestions = parsed.questions.map { q ->
                val image = q.image
                if (image == null) q else {
                    index++
                    if (imageCount > 0) report(onProgress, "正在下载配图 $index / $imageCount…")
                    val newSrc = when {
                        image.src.startsWith("asset://") ->
                            throw ImportException("外部书目包不能引用应用内置资源：${image.src}")
                        image.src.startsWith("https://") || image.src.startsWith("http://") ->
                            downloadImageToStaging(image.src, stagingDir, baseUrlHint = null)
                        else -> {
                            if (baseUrl == null) {
                                throw ImportException("本地 JSON 书目包引用相对路径图片「${image.src}」时无法获取图片，请改用 ZIP 书目包或 GitHub 链接。")
                            }
                            downloadRelativeImage(image.src, baseUrl, stagingDir)
                        }
                    }
                    q.copy(image = image.copy(src = newSrc))
                }
            }
            var bookWithCover = parsed.book
            val coverSrc = parsed.book.coverImage
            if (!coverSrc.isNullOrBlank()) {
                report(onProgress, "正在准备封面图…")
                val newCover = when {
                    coverSrc.startsWith("asset://") -> throw ImportException("外部书目包不能引用应用内置资源：$coverSrc")
                    coverSrc.startsWith("https://") || coverSrc.startsWith("http://") -> downloadImageToStaging(coverSrc, stagingDir, null)
                    else -> {
                        if (baseUrl == null) throw ImportException("本地 JSON 书目包引用相对路径封面图「$coverSrc」时无法获取图片，请改用 ZIP 书目包或 GitHub 链接。")
                        downloadRelativeImage(coverSrc, baseUrl, stagingDir)
                    }
                }
                bookWithCover = parsed.book.copy(coverImage = newCover)
            }
            val prepared = parsed.copy(book = bookWithCover, questions = updatedQuestions)
            return finalizeInstall(prepared, stagingDir, sourceLabel, repoUrl, onProgress)
        } catch (e: Throwable) {
            stagingDir.deleteRecursively()
            throw e
        }
    }

    private suspend fun installFromZipBytes(
        bytes: ByteArray,
        repoUrl: String?,
        sourceLabel: String,
        workDir: File,
        onProgress: (String) -> Unit,
    ): ImportedBookSummary {
        report(onProgress, "正在解压书目包…")
        val extractDir = File(workDir, "extracted").apply { mkdirs() }
        extractZipSafely(bytes, extractDir)
        val manifestFile = findManifest(extractDir)
            ?: throw ImportException("ZIP 书目包中未找到 book-package.json。")
        val manifestDir = manifestFile.parentFile ?: extractDir
        val json = manifestFile.readText(Charsets.UTF_8).removePrefix("\uFEFF")
        report(onProgress, "正在校验书目包内容…")
        val parsed = BookPackageParser.parse(json, isDefault = false, source = sourceLabel, repoUrl = repoUrl)
        val stagingDir = File(context.filesDir, "packages/.staging-${parsed.book.id}-${System.nanoTime()}")
        try {
            val imageCount = parsed.questions.count { it.image != null }
            var index = 0
            val updatedQuestions = parsed.questions.map { q ->
                val image = q.image
                if (image == null) q else {
                    index++
                    report(onProgress, "正在整理配图 $index / $imageCount…")
                    val newSrc = when {
                        image.src.startsWith("asset://") ->
                            throw ImportException("外部书目包不能引用应用内置资源：${image.src}")
                        image.src.startsWith("https://") || image.src.startsWith("http://") -> {
                            report(onProgress, "正在下载配图 $index / $imageCount…")
                            downloadImageToStaging(image.src, stagingDir, baseUrlHint = null)
                        }
                        else -> {
                            val rel = safeRelativePath(image.src)
                            val sourceFile = File(manifestDir, rel)
                            if (!sourceFile.isFile) throw ImportException("ZIP 中缺少配图文件：${image.src}")
                            copyIntoStaging(sourceFile, File(stagingDir, rel))
                            rel
                        }
                    }
                    q.copy(image = image.copy(src = newSrc))
                }
            }
            var bookWithCover = parsed.book
            val coverSrc = parsed.book.coverImage
            if (!coverSrc.isNullOrBlank()) {
                report(onProgress, "正在整理封面图…")
                val newCover = when {
                    coverSrc.startsWith("asset://") -> throw ImportException("外部书目包不能引用应用内置资源：$coverSrc")
                    coverSrc.startsWith("https://") || coverSrc.startsWith("http://") -> downloadImageToStaging(coverSrc, stagingDir, null)
                    else -> {
                        val rel = safeRelativePath(coverSrc)
                        val sourceFile = File(manifestDir, rel)
                        if (!sourceFile.isFile) throw ImportException("ZIP 中缺少封面图文件：$coverSrc")
                        copyIntoStaging(sourceFile, File(stagingDir, rel))
                        rel
                    }
                }
                bookWithCover = parsed.book.copy(coverImage = newCover)
            }
            val prepared = parsed.copy(book = bookWithCover, questions = updatedQuestions)
            return finalizeInstall(prepared, stagingDir, sourceLabel, repoUrl, onProgress)
        } catch (e: Throwable) {
            stagingDir.deleteRecursively()
            throw e
        }
    }

    private suspend fun finalizeInstall(
        pkg: ParsedPackage,
        stagingDir: File,
        sourceLabel: String,
        repoUrl: String?,
        onProgress: (String) -> Unit,
    ): ImportedBookSummary {
        val existed = repository.data.value.bookById(pkg.book.id) != null
        // Pre-check default book collision before touching files.
        if (repository.data.value.bookById(pkg.book.id)?.isDefault == true) {
            stagingDir.deleteRecursively()
            throw ImportException("书目 ID「${pkg.book.id}」与内置书目冲突，请修改书目包中的 book.id。")
        }
        report(onProgress, "正在写入题库…")
        val finalDir = File(context.filesDir, "packages/${pkg.book.id}")
        if (finalDir.exists()) finalDir.deleteRecursively()
        finalDir.parentFile?.mkdirs()
        if (stagingDir.exists() && !stagingDir.renameTo(finalDir)) {
            stagingDir.copyRecursively(finalDir, overwrite = true)
            stagingDir.deleteRecursively()
        }
        if (!finalDir.exists()) finalDir.mkdirs()
        val book = repository.installParsedPackage(
            pkg = pkg,
            isDefault = false,
            source = sourceLabel,
            repoUrl = repoUrl,
        )
        report(onProgress, "导入完成")
        return ImportedBookSummary(
            bookId = book.id,
            title = book.title,
            questionCount = pkg.questions.size,
            updated = existed,
        )
    }

    private fun downloadImageToStaging(
        url: String,
        stagingDir: File,
        baseUrlHint: String?,
    ): String {
        val cleanUrl = if (baseUrlHint != null) {
            baseUrlHint.trimEnd('/').toHttpUrlOrNull()?.resolve(url)?.toString() ?: url
        } else url
        if (!cleanUrl.startsWith("https://") && !(cleanUrl.startsWith("http://") && allowInsecureHttp)) {
            throw ImportException("不支持的图片链接：$url")
        }
        val parsedUrl = cleanUrl.toHttpUrlOrNull() ?: throw ImportException("图片链接格式错误：$url")
        val ext = when (parsedUrl.pathSegments.lastOrNull()?.substringAfterLast('.', "")?.lowercase()) {
            "png" -> "png"
            "webp" -> "webp"
            "gif" -> "gif"
            else -> "jpg"
        }
        val fileName = "remote/${sha1(cleanUrl)}.$ext"
        val dest = File(stagingDir, fileName)
        dest.parentFile?.mkdirs()
        val bytes = downloadBytesBlocking(cleanUrl)
        if (bytes.size > MAX_IMAGE_BYTES) throw ImportException("单张配图超过 8MB 限制：$url")
        if (bytes.isEmpty()) throw ImportException("配图为空：$url")
        dest.writeBytes(bytes)
        return fileName
    }

    private fun downloadRelativeImage(src: String, baseUrl: String, stagingDir: File): String {
        val rel = safeRelativePath(src)
        val resolved = resolveRelativeUrl(baseUrl, rel)
        val dest = File(stagingDir, rel)
        dest.parentFile?.mkdirs()
        val bytes = downloadBytesBlocking(resolved)
        if (bytes.size > MAX_IMAGE_BYTES) throw ImportException("单张配图超过 8MB 限制：$src")
        if (bytes.isEmpty()) throw ImportException("配图为空：$src")
        dest.writeBytes(bytes)
        return rel
    }

    private fun resolveRelativeUrl(baseUrl: String, rel: String): String {
        val base = baseUrl.toHttpUrlOrNull() ?: throw ImportException("无法解析书目包图片基地址。")
        if (base.host.equals("api.github.com", ignoreCase = true) && base.encodedPath.contains("/contents")) {
            val segments = base.pathSegments.filter { it.isNotBlank() }
            if (segments.size >= 4 && segments[0] == "repos" && segments[3] == "contents") {
                val owner = segments[1]
                val repo = segments[2]
                val dirPath = segments.drop(4).joinToString("/")
                val fullPath = listOf(dirPath, rel).filter { it.isNotBlank() }.joinToString("/")
                val ref = base.queryParameter("ref") ?: "main"
                return githubContentsApiUrl("$owner/$repo", fullPath, ref)
            }
        }
        val httpBase = (baseUrl.trimEnd('/') + "/").toHttpUrlOrNull() ?: throw ImportException("无法解析书目包图片基地址。")
        return httpBase.resolve(rel)?.toString() ?: throw ImportException("图片路径无效：$rel")
    }

    private fun downloadBytesBlocking(url: String): ByteArray {
        val req = Request.Builder().url(url).withGithubAuth(url).withGithubRawAccept(url).header("User-Agent", USER_AGENT).build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw ImportException("配图下载失败（HTTP ${resp.code}）：$url")
            val body = resp.body ?: throw ImportException("配图下载为空：$url")
            if (body.contentLength() > MAX_IMAGE_BYTES) throw ImportException("单张配图超过 8MB 限制：$url")
            val bytes = body.bytes()
            if (bytes.size > MAX_IMAGE_BYTES) throw ImportException("单张配图超过 8MB 限制：$url")
            return bytes
        }
    }

    private fun copyIntoStaging(source: File, dest: File) {
        if (source.length() > MAX_IMAGE_BYTES) throw ImportException("单张配图超过 8MB 限制：${source.name}")
        dest.parentFile?.mkdirs()
        source.inputStream().use { input ->
            FileOutputStream(dest).use { output -> input.copyTo(output) }
        }
    }

    private fun extractZipSafely(bytes: ByteArray, targetDir: File) {
        var totalBytes = 0L
        var fileCount = 0
        ZipInputStream(bytes.inputStream().buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name.replace('\\', '/').trimStart('/')
                if (name.isBlank()) continue
                val parts = name.split('/').filter { it.isNotBlank() }
                if (parts.any { it == ".." || it == "." || it.contains(':') || it.contains('\u0000') }) {
                    throw ImportException("ZIP 中包含不安全的路径：${entry.name}")
                }
                if (entry.isDirectory) {
                    File(targetDir, parts.joinToString("/")).mkdirs()
                    zip.closeEntry()
                    continue
                }
                fileCount++
                if (fileCount > MAX_ZIP_FILES) throw ImportException("ZIP 文件数量超过 $MAX_ZIP_FILES 个限制。")
                val outFile = File(targetDir, parts.joinToString("/"))
                if (!outFile.canonicalPath.startsWith(targetDir.canonicalPath + File.separator)) {
                    throw ImportException("ZIP 中包含不安全的路径：${entry.name}")
                }
                outFile.parentFile?.mkdirs()
                outFile.outputStream().use { out ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = zip.read(buffer)
                        if (read < 0) break
                        totalBytes += read
                        if (totalBytes > MAX_ZIP_UNCOMPRESSED_BYTES) {
                            throw ImportException("ZIP 解压后超过 ${MAX_ZIP_UNCOMPRESSED_BYTES / 1024 / 1024}MB 限制。")
                        }
                        out.write(buffer, 0, read)
                    }
                }
                zip.closeEntry()
            }
        }
        if (fileCount == 0) throw ImportException("ZIP 书目包为空。")
    }

    private fun findManifest(dir: File): File? {
        val direct = listOf("book-package.json", "manifest.json").map { File(dir, it) }.firstOrNull { it.isFile }
        if (direct != null) return direct
        val children = dir.listFiles()?.filter { it.isDirectory }.orEmpty()
        if (children.size == 1) {
            val single = children.first()
            return listOf("book-package.json", "manifest.json").map { File(single, it) }.firstOrNull { it.isFile }
        }
        return null
    }

    private fun safeRelativePath(raw: String): String {
        val normalized = raw.trim().replace('\\', '/')
        if (normalized.isBlank()) throw ImportException("图片路径为空。")
        if (normalized.startsWith("/") || normalized.contains("://")) {
            throw ImportException("不安全的图片路径：$raw")
        }
        val parts = normalized.split('/').filter { it.isNotBlank() }
        if (parts.isEmpty() || parts.any { it == ".." || it == "." || it.contains(':') || it.contains('\u0000') }) {
            throw ImportException("不安全的图片路径：$raw")
        }
        return parts.joinToString("/")
    }

    private fun sha1(text: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(text.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun report(onProgress: (String) -> Unit, message: String) {
        onProgress(message)
    }

    // endregion

    companion object {
        private const val USER_AGENT = "ArtHistoryQuiz/0.2.1 (Android; book-package import)"
        private const val MAX_MANIFEST_BYTES = 5 * 1024 * 1024
        private const val MAX_ZIP_BYTES = 100L * 1024 * 1024
        private const val MAX_ZIP_UNCOMPRESSED_BYTES = 150L * 1024 * 1024
        private const val MAX_ZIP_FILES = 2500
        private const val MAX_IMAGE_BYTES = 8 * 1024 * 1024
    }
}

package com.arthistoryquiz.app.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.Book
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class ArtBooksBook(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val bankType: String = "",
    val authors: List<String> = emptyList(),
    val publisher: String = "",
    val year: String = "",
    val edition: String = "",
    val seriesId: String = "",
    val description: String = "",
    val categoryId: String = "",
    val categoryTitle: String = "",
    val packagePath: String,
    val coverPath: String = "",
    val questionCount: Int = 0,
    val knowledgePointCount: Int = 0,
    val unitCount: Int = 0,
    val moduleCount: Int = 0,
    val version: String = "",
    val updatedAt: String = "",
    val difficultyIndex: Int = 0,
    val knowledgePointTitles: List<String> = emptyList(),
) {
    val authorsText: String get() = authors.joinToString(" / ")
}

data class ArtBooksCategory(
    val id: String,
    val title: String,
    val description: String = "",
    val books: List<ArtBooksBook> = emptyList(),
)

data class ArtBooksIndex(
    val schema: String,
    val repo: String,
    val updatedAt: String = "",
    val categories: List<ArtBooksCategory> = emptyList(),
) {
    val allBooks: List<ArtBooksBook> get() = categories.flatMap { it.books }
}

fun findInstalledArtBooksBook(data: BankData, remoteBook: ArtBooksBook): Book? {
    data.bookById(remoteBook.id)?.let { return it }
    val series = remoteBook.seriesId.ifBlank { remoteBook.id }
    return data.books.firstOrNull { it.seriesKey == series && it.isDefault }
}

class ArtBooksCatalogException(message: String, cause: Throwable? = null) : Exception(message, cause)

class ArtBooksCatalogClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build(),
) {
    private val coverCache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 12L).coerceIn(4L * 1024 * 1024, 24L * 1024 * 1024).toInt(),
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun rawIndexUrl(repo: String, branch: String = "main"): String =
        "https://raw.githubusercontent.com/${repo.trim().trim('/')}/$branch/index.json"

    fun rawFileUrl(repo: String, path: String, branch: String = "main"): String =
        "https://raw.githubusercontent.com/${repo.trim().trim('/')}/$branch/${path.trimStart('/')}"

    fun apiIndexUrl(repo: String, branch: String = "main"): String =
        githubContentsApiUrl(repo, "index.json", branch)

    suspend fun fetchIndex(repo: String, token: String?, branch: String = "main"): ArtBooksIndex = withContext(Dispatchers.IO) {
        val attempts = if (token.isNullOrBlank()) {
            listOf(rawIndexUrl(repo, branch) to false, apiIndexUrl(repo, branch) to true)
        } else {
            listOf(apiIndexUrl(repo, branch) to true, rawIndexUrl(repo, branch) to false)
        }
        var firstError: Exception? = null
        for ((url, rawAccept) in attempts) {
            try {
                val body = getBytes(url, token, maxBytes = 2 * 1024 * 1024, rawAccept = rawAccept).toString(Charsets.UTF_8)
                return@withContext parseIndex(body, repo)
            } catch (e: ArtBooksCatalogException) {
                if (firstError == null) firstError = e
            } catch (e: IOException) {
                if (firstError == null) firstError = e
            }
        }
        when (val error = firstError) {
            is ArtBooksCatalogException -> throw error
            else -> throw ArtBooksCatalogException("网络连接失败：${error?.message ?: "无法访问 GitHub"}", error)
        }
    }

    suspend fun loadCover(repo: String, book: ArtBooksBook, token: String?, branch: String = "main"): ImageBitmap? = withContext(Dispatchers.IO) {
        if (book.coverPath.isBlank()) return@withContext null
        val cacheKey = "${repo.trim().trim('/')}|${book.coverPath}|$branch"
        coverCache.get(cacheKey)?.let { return@withContext it.asImageBitmap() }
        val attempts = if (token.isNullOrBlank()) {
            listOf(rawFileUrl(repo, book.coverPath, branch) to false, githubContentsApiUrl(repo, book.coverPath, branch) to true)
        } else {
            listOf(githubContentsApiUrl(repo, book.coverPath, branch) to true, rawFileUrl(repo, book.coverPath, branch) to false)
        }
        for ((url, rawAccept) in attempts) {
            val bytes = runCatching { getBytes(url, token, maxBytes = 4 * 1024 * 1024, rawAccept = rawAccept) }.getOrNull() ?: continue
            val bitmap = runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull() ?: continue
            coverCache.put(cacheKey, bitmap)
            return@withContext bitmap.asImageBitmap()
        }
        return@withContext null
    }

    private fun getBytes(url: String, token: String?, maxBytes: Int, rawAccept: Boolean): ByteArray {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", "ArtHistoryQuiz/0.2.6 (Android; Art-Books catalog)")
        if (rawAccept) {
            builder.header("Accept", "application/vnd.github.raw+json")
            builder.header("X-GitHub-Api-Version", "2022-11-28")
        }
        if (!token.isNullOrBlank()) builder.header("Authorization", "Bearer ${token.trim()}")
        client.newCall(builder.build()).execute().use { resp ->
            if (!resp.isSuccessful) {
                val hint = when (resp.code) {
                    401, 403 -> "当前仓库没有读取权限"
                    404 -> "未找到书库索引或书目文件，请确认仓库公开可访问、分支正确且根目录包含 index.json"
                    else -> "服务返回异常"
                }
                throw ArtBooksCatalogException("读取 Art-Books 失败（HTTP ${resp.code}：$hint）。")
            }
            val body = resp.body ?: throw ArtBooksCatalogException("书库返回内容为空。")
            if (body.contentLength() > maxBytes) throw ArtBooksCatalogException("书库索引文件过大。")
            val bytes = body.bytes()
            if (bytes.size > maxBytes) throw ArtBooksCatalogException("书库索引文件过大。")
            return bytes
        }
    }

    private fun parseIndex(json: String, fallbackRepo: String): ArtBooksIndex {
        val root = try {
            JSONObject(json.trim().removePrefix("\uFEFF"))
        } catch (e: Exception) {
            throw ArtBooksCatalogException("书库索引不是有效的 JSON。")
        }
        val schema = root.optString("schema")
        if (schema != "arthistory.art-books-index/1") {
            throw ArtBooksCatalogException("不支持的书库索引格式：\"$schema\"。")
        }
        val repo = root.optString("repo").trim().ifBlank { fallbackRepo }
        val categories = mutableListOf<ArtBooksCategory>()
        val catArr = root.optJSONArray("categories") ?: throw ArtBooksCatalogException("书库索引缺少 categories。")
        for (i in 0 until catArr.length()) {
            val c = catArr.optJSONObject(i) ?: continue
            val catId = c.optString("id").trim()
            val catTitle = c.optString("title").trim().ifBlank { catId }
            val books = mutableListOf<ArtBooksBook>()
            val bookArr = c.optJSONArray("books") ?: continue
            for (j in 0 until bookArr.length()) {
                val b = bookArr.optJSONObject(j) ?: continue
                val id = b.optString("id").trim()
                val packagePath = b.optString("packagePath").trim()
                if (id.isBlank() || packagePath.isBlank()) continue
                val authors = mutableListOf<String>()
                b.optJSONArray("authors")?.let { a ->
                    for (k in 0 until a.length()) a.optString(k).takeIf { it.isNotBlank() }?.let { authors += it }
                }
                val kpTitles = mutableListOf<String>()
                b.optJSONArray("knowledgePoints")?.let { a ->
                    for (k in 0 until a.length()) a.optString(k).takeIf { it.isNotBlank() }?.let { kpTitles += it }
                }
                books += ArtBooksBook(
                    id = id,
                    title = b.optString("title").trim().ifBlank { id },
                    subtitle = b.optString("subtitle").trim(),
                    bankType = b.optString("bankType").trim(),
                    authors = authors,
                    publisher = b.optString("publisher").trim(),
                    year = b.optString("year").trim(),
                    edition = b.optString("edition").trim(),
                    seriesId = b.optString("seriesId").trim(),
                    description = b.optString("description").trim(),
                    categoryId = catId,
                    categoryTitle = catTitle,
                    packagePath = packagePath,
                    coverPath = b.optString("cover").trim(),
                    questionCount = b.optInt("questionCount", 0),
                    knowledgePointCount = b.optInt("knowledgePointCount", 0),
                    unitCount = b.optInt("unitCount", 0),
                    moduleCount = b.optInt("moduleCount", 0),
                    version = b.optString("version").trim(),
                    updatedAt = b.optString("updatedAt").trim(),
                    difficultyIndex = b.optInt("difficultyIndex", 0),
                    knowledgePointTitles = kpTitles,
                )
            }
            categories += ArtBooksCategory(catId, catTitle, c.optString("description").trim(), books)
        }
        return ArtBooksIndex(schema = schema, repo = repo, updatedAt = root.optString("updatedAt"), categories = categories)
    }
}

fun githubContentsApiUrl(repo: String, path: String = "", ref: String = "main"): String {
    val parts = repo.trim().trim('/').split('/').filter { it.isNotBlank() }
    val encodedRepo = parts.joinToString("/") { encodeUrlSegment(it) }
    val encodedPath = path.trim('/').split('/').filter { it.isNotBlank() }.joinToString("/") { encodeUrlSegment(it) }
    val suffix = if (encodedPath.isNotEmpty()) "/$encodedPath" else ""
    return "https://api.github.com/repos/$encodedRepo/contents$suffix?ref=${encodeUrlSegment(ref)}"
}

fun normalizeGithubRepo(input: String): String? {
    var value = input.trim()
    if (value.isBlank()) return null
    value = value
        .substringBefore('#')
        .substringBefore('?')
        .removePrefix("https://github.com/")
        .removePrefix("http://github.com/")
        .removePrefix("github.com/")
        .trim('/')
    if (value.endsWith(".git")) value = value.removeSuffix(".git")
    val segments = value.split('/').filter { it.isNotBlank() }
    if (segments.size < 2) return null
    val owner = segments[0]
    val repo = segments[1]
    if (!githubRepoSegmentPattern.matches(owner) || !githubRepoSegmentPattern.matches(repo) || owner == "." || repo == "." || owner == ".." || repo == "..") return null
    return "$owner/$repo"
}

private val githubRepoSegmentPattern = Regex("^[A-Za-z0-9_.-]+$")

private fun encodeUrlSegment(segment: String): String =
    java.net.URLEncoder.encode(segment, "UTF-8").replace("+", "%20")

const val DEFAULT_ART_BOOKS_REPO = "iop666/Art-Books"

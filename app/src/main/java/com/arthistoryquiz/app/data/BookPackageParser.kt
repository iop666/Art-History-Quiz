package com.arthistoryquiz.app.data

import com.arthistoryquiz.app.data.model.ArtModule
import com.arthistoryquiz.app.data.model.Book
import com.arthistoryquiz.app.data.model.BookModule
import com.arthistoryquiz.app.data.model.BookUnit
import com.arthistoryquiz.app.data.model.Citation
import com.arthistoryquiz.app.data.model.ExamType
import com.arthistoryquiz.app.data.model.ExplanationPoint
import com.arthistoryquiz.app.data.model.KnowledgeDirectoryDetail
import com.arthistoryquiz.app.data.model.KnowledgeDirectoryEntry
import com.arthistoryquiz.app.data.model.KnowledgePoint
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionImage
import com.arthistoryquiz.app.data.model.QuestionOption
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.data.model.normalizeBankType
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class ParsedPackage(
    val book: Book,
    val units: List<BookUnit>,
    val modules: List<ArtModule>,
    val knowledgePoints: List<KnowledgePoint>,
    val knowledgeDirectory: List<KnowledgeDirectoryEntry>,
    val questions: List<Question>,
    val bookModules: List<BookModule> = emptyList(),
)

class PackageValidationException(val errors: List<String>) :
    Exception("书目包校验未通过：\n" + errors.joinToString("\n") { "· $it" })

/**
 * Parses and validates the published `arthistory.book-package/1` JSON format.
 * All validation problems are collected so package authors can fix them in one pass.
 */
object BookPackageParser {
    const val SCHEMA = "arthistory.book-package/1"
    const val MAX_QUESTIONS = 5000
    const val MAX_UNITS = 300
    const val MAX_OPTIONS = 8

    private val ID_REGEX = Regex("^[A-Za-z0-9][A-Za-z0-9_-]{0,63}$")
    private val HEX_REGEX = Regex("^#([0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$")

    private val DEFAULT_COVERS = listOf(
        0xFF1E5AA8L to 0xFF6FB3FFL,
        0xFF7A3E9DL to 0xFFD58BFFL,
        0xFFB4531DL to 0xFFFFB46BL,
        0xFF14705EL to 0xFF66D9C2L,
        0xFF263B77L to 0xFF8CA5FFL,
        0xFF9B2C4EL to 0xFFFF8FAEL,
    )

    fun parse(
        json: String,
        isDefault: Boolean = false,
        source: String = if (isDefault) "builtin" else "imported",
        repoUrl: String? = null,
        version: String? = null,
        now: Long = System.currentTimeMillis(),
    ): ParsedPackage {
        val root = try {
            JSONObject(json)
        } catch (e: JSONException) {
            throw PackageValidationException(listOf("不是有效的 JSON：${e.message ?: "解析失败"}"))
        }

        val errors = mutableListOf<String>()
        val schema = root.optString("schema")
        if (schema != SCHEMA) {
            errors += "schema 必须为 \"$SCHEMA\"，当前为 \"$schema\""
        }
        if (errors.isNotEmpty()) throw PackageValidationException(errors)

        val bookJson = root.optJSONObject("book")
            ?: throw PackageValidationException(listOf("缺少 book 对象"))
        val bookId = bookJson.optString("id").trim()
        if (!ID_REGEX.matches(bookId)) errors += "book.id 只能包含字母、数字、连字符与下划线（1–64 位）"
        val bookTitle = bookJson.optString("title").trim()
        if (bookTitle.isBlank()) errors += "book.title 不能为空"
        val authors = when (val a = bookJson.opt("authors")) {
            is JSONArray -> (0 until a.length()).mapNotNull { a.optString(it).trim().takeIf(String::isNotBlank) }
            is String -> listOf(a.trim()).filter { it.isNotBlank() }
            else -> emptyList()
        }.ifEmpty { listOf("未署名") }

        val palette = DEFAULT_COVERS[Math.floorMod(bookId.hashCode(), DEFAULT_COVERS.size)]
        val cover = bookJson.optJSONObject("cover")
        val colorFrom = parseColor(cover?.optString("from"), palette.first, "book.cover.from", errors)
        val colorTo = parseColor(cover?.optString("to"), palette.second, "book.cover.to", errors)

        val book = Book(
            id = bookId,
            title = bookTitle.ifBlank { "未命名书目" },
            subtitle = bookJson.optString("subtitle").trim(),
            bankType = normalizeBankType(
                bookJson.optString("bankType"),
                bookId,
                bookTitle,
            ),
            authors = authors,
            publisher = bookJson.optString("publisher").trim(),
            year = bookJson.optString("year").trim(),
            description = bookJson.optString("description").trim(),
            colorFrom = colorFrom,
            colorTo = colorTo,
            isDefault = isDefault,
            source = source,
            repoUrl = repoUrl ?: bookJson.optString("repoUrl").trim().takeIf { it.isNotBlank() },
            version = version ?: bookJson.optString("version").trim().takeIf { it.isNotBlank() },
            installedAt = now,
            sortOrder = 0,
            coverImage = bookJson.optString("coverImage").trim().takeIf { it.isNotBlank() }
                ?: cover?.optString("image")?.trim()?.takeIf { it.isNotBlank() },
            category = bookJson.optString("category").trim(),
            isbn = bookJson.optString("isbn").trim(),
            updatedAt = bookJson.optString("updatedAt").trim().ifBlank { bookJson.optString("lastUpdated").trim() },
            edition = bookJson.optString("edition").trim(),
            seriesId = bookJson.optString("seriesId").trim(),
        )

        // Modules
        val moduleMap = linkedMapOf<String, ArtModule>()
        val bookModuleMap = linkedMapOf<String, BookModule>()
        var autoOrder = 0
        fun registerModule(
            id: String,
            title: String? = null,
            description: String = "",
            order: Int? = null,
        ) {
            if (id.isBlank()) return
            val existing = moduleMap[id]
            val existingBookModule = bookModuleMap[id]
            val resolvedOrder = order ?: existingBookModule?.order ?: autoOrder++
            val cleanedTitle = title?.trim().orEmpty()
            val cleanedDescription = description.trim()
            if (existing == null) {
                moduleMap[id] = ArtModule(
                    id = id,
                    title = cleanedTitle.ifBlank { id },
                    description = cleanedDescription,
                    order = resolvedOrder,
                )
            } else if (existing.title == id && cleanedTitle.isNotBlank()) {
                moduleMap[id] = existing.copy(
                    title = cleanedTitle,
                    description = cleanedDescription.ifBlank { existing.description },
                )
            }
            val resolvedTitle = cleanedTitle.ifBlank { moduleMap[id]?.title ?: id }
            bookModuleMap[id] = BookModule(
                bookId = bookId,
                moduleId = id,
                title = resolvedTitle,
                description = cleanedDescription.ifBlank { existingBookModule?.description.orEmpty() },
                order = resolvedOrder,
            )
        }
        root.optJSONArray("modules")?.let { arr ->
            for (i in 0 until arr.length()) {
                when (val item = arr.opt(i)) {
                    is JSONObject -> {
                        val id = item.optString("id").trim()
                        if (id.isBlank()) {
                            errors += "modules[$i].id 不能为空"
                        } else if (!ID_REGEX.matches(id)) {
                            errors += "modules[$i].id 不合法（\"$id\"）"
                        } else {
                            registerModule(
                                id = id,
                                title = item.optString("title").trim().takeIf { it.isNotBlank() },
                                description = item.optString("description").trim(),
                                order = item.optInt("order", i),
                            )
                        }
                    }
                    is String -> if (item.isNotBlank()) {
                        val id = item.trim()
                        if (!ID_REGEX.matches(id)) errors += "modules[$i] id 不合法（\"$id\"）"
                        else registerModule(id)
                    }
                }
            }
        }

        // Units
        val units = mutableListOf<BookUnit>()
        val unitMap = linkedMapOf<String, BookUnit>()
        root.optJSONArray("units")?.let { arr ->
            if (arr.length() > MAX_UNITS) errors += "units 数量超过上限 $MAX_UNITS"
            for (i in 0 until arr.length().coerceAtMost(MAX_UNITS + 1)) {
                val u = arr.optJSONObject(i) ?: run { errors.add("units[$i] 不是对象"); null } ?: continue
                val id = u.optString("id").trim()
                val title = u.optString("title").trim()
                if (!ID_REGEX.matches(id)) errors += "units[$i].id 不合法（\"$id\"）"
                if (title.isBlank()) errors += "units[$id].title 不能为空"
                if (unitMap.containsKey(id)) errors += "units 中存在重复 id：$id"
                val unitModules = u.optJSONArray("modules").stringList()
                unitModules.forEach { registerModule(it) }
                val unit = BookUnit(
                    bookId = bookId,
                    id = id,
                    title = title.ifBlank { id },
                    order = u.optInt("order", i + 1),
                    summary = u.optString("summary").trim(),
                    modules = unitModules,
                    sections = u.optJSONArray("sections").stringList(),
                    part = u.optString("part").trim().ifBlank { u.optString("partTitle").trim() },
                )
                units += unit
                unitMap[id] = unit
            }
        }
        // Knowledge points (optional)
        val knowledgePoints = mutableListOf<KnowledgePoint>()
        val kpIds = mutableSetOf<String>()
        val kpRelated = mutableListOf<Pair<String, List<String>>>()
        root.optJSONArray("knowledgePoints")?.let { arr ->
            for (i in 0 until arr.length()) {
                val kp = arr.optJSONObject(i) ?: continue
                val id = kp.optString("id").trim()
                val title = kp.optString("title").trim()
                if (!ID_REGEX.matches(id)) errors += "knowledgePoints[$i].id 不合法（\"$id\"）"
                if (title.isBlank()) errors += "knowledgePoints[$i].title 不能为空"
                if (!kpIds.add(id)) errors += "knowledgePoints 中存在重复 id：$id"
                val kpUnitId = kp.optString("unitId").trim().takeIf { it.isNotBlank() }
                if (kpUnitId != null && !unitMap.containsKey(kpUnitId)) {
                    errors += "knowledgePoints[$id].unitId 不存在：\"$kpUnitId\""
                }
                val declaredKpModules = kp.optJSONArray("modules").stringList()
                val kpModules = declaredKpModules.ifEmpty {
                    kpUnitId?.let { unitMap[it]?.modules }.orEmpty()
                }.distinct()
                kpModules.forEach { registerModule(it) }
                val kpDifficulty = kp.optInt("difficultyIndex", 0)
                if (kpDifficulty !in 0..100) {
                    errors += "knowledgePoints[$id].difficultyIndex 必须在 0–100 之间"
                }
                val kpSummary = kp.optString("summary").trim()
                knowledgePoints += KnowledgePoint(
                    uid = "$bookId::$id",
                    bookId = bookId,
                    id = id,
                    title = title.ifBlank { id },
                    summary = kpSummary,
                    modules = kpModules,
                    keywords = kp.optJSONArray("keywords").stringList(),
                    unitId = kpUnitId,
                    content = kp.optString("content").trim().ifBlank { kpSummary },
                    difficultyIndex = kpDifficulty,
                    path = kp.optJSONArray("path").stringList(),
                    importance = kp.optString("importance").trim().ifBlank {
                        when {
                            kpDifficulty >= 70 -> "核心重点"
                            kpDifficulty >= 50 -> "重点"
                            else -> "基础"
                        }
                    },
                    priority = kp.optInt("priority", when {
                        kpDifficulty >= 70 -> 3
                        kpDifficulty >= 50 -> 2
                        else -> 1
                    }).coerceIn(1, 3),
                    keyPoints = kp.optJSONArray("keyPoints").stringList(),
                    sourceExcerpt = kp.optString("sourceExcerpt").trim(),
                    relatedKnowledgePoints = kp.optJSONArray("relatedKnowledgePoints").stringList(),
                )
                kpRelated += id to kp.optJSONArray("relatedKnowledgePoints").stringList()
            }
        }
        kpRelated.forEach { (id, related) ->
            related.filterNot { it in kpIds }.forEach { missing ->
                errors += "knowledgePoints[$id].relatedKnowledgePoints 不存在：\"$missing\""
            }
        }

        // Optional book-level knowledge directory (new interface, backward compatible).
        val knowledgeDirectory = mutableListOf<KnowledgeDirectoryEntry>()
        val directoryIds = mutableSetOf<String>()
        root.optJSONArray("knowledgeDirectory")?.let { arr ->
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val id = item.optString("id").trim()
                val title = item.optString("title").trim()
                if (!ID_REGEX.matches(id)) {
                    errors += "knowledgeDirectory[$i].id 不合法（\"$id\"）"
                }
                if (title.isBlank()) errors += "knowledgeDirectory[$i].title 不能为空"
                if (!directoryIds.add(id)) {
                    errors += "knowledgeDirectory 中存在重复 id：$id"
                }
                val directoryChapterIds = item.optJSONArray("chapterIds").stringList()
                val declaredDirectoryModules = item.optJSONArray("modules").stringList()
                val directoryModules = declaredDirectoryModules.ifEmpty {
                    directoryChapterIds.flatMap { chapterId ->
                        unitMap[chapterId]?.modules.orEmpty()
                    }.distinct()
                }.distinct()
                directoryModules.forEach { moduleId ->
                    if (!ID_REGEX.matches(moduleId)) {
                        errors += "knowledgeDirectory[$id].modules 含不合法模块 ID：\"$moduleId\""
                    } else {
                        registerModule(moduleId)
                    }
                }
                directoryChapterIds
                    .filter { it != "cn-book-synthesis" && !unitMap.containsKey(it) }
                    .forEach { chapterId ->
                        errors += "knowledgeDirectory[$id].chapterIds 引用了不存在的单元：\"$chapterId\""
                    }
                val details = mutableListOf<KnowledgeDirectoryDetail>()
                item.optJSONArray("details")?.let { detailsArray ->
                    for (detailIndex in 0 until detailsArray.length()) {
                        val detail = detailsArray.optJSONObject(detailIndex) ?: continue
                        val detailTitle = detail.optString("title").trim()
                        val detailText = detail.optString("text").trim()
                        if (detailTitle.isNotBlank() && detailText.isNotBlank()) {
                            details += KnowledgeDirectoryDetail(detailTitle, detailText)
                        }
                    }
                }
                knowledgeDirectory += KnowledgeDirectoryEntry(
                    uid = "$bookId::$id",
                    bookId = bookId,
                    id = id,
                    sourceId = item.optString("sourceId").trim(),
                    title = title.ifBlank { id },
                    partId = item.optString("partId").trim(),
                    partTitle = item.optString("partTitle").trim(),
                    chapterIds = directoryChapterIds,
                    chapterTitles = item.optJSONArray("chapterTitles").stringList(),
                    sectionTitles = item.optJSONArray("sectionTitles").stringList(),
                    level = item.optString("level").trim(),
                    summary = item.optString("summary").trim(),
                    keyPoints = item.optJSONArray("keyPoints").stringList(),
                    commonConfusions = item.optJSONArray("commonConfusions").stringList(),
                    evidenceBoundaries = item.optString("evidenceBoundaries").trim(),
                    details = details,
                    atomCount = item.optInt("atomCount", 0),
                    order = item.optInt("sortOrder", i),
                    modules = directoryModules.distinct(),
                )
            }
        }

        // Questions
        val questions = mutableListOf<Question>()
        val questionUids = mutableSetOf<String>()
        root.optJSONArray("questions")?.let { arr ->
            if (arr.length() > MAX_QUESTIONS) errors.add("questions 数量超过上限 $MAX_QUESTIONS")
            for (i in 0 until arr.length().coerceAtMost(MAX_QUESTIONS + 1)) {
                val q = arr.optJSONObject(i) ?: run { errors.add("questions[$i] 不是对象"); null } ?: continue
                parseQuestion(
                    q = q,
                    index = i,
                    book = book,
                    unitMap = unitMap,
                    moduleMap = moduleMap,
                    kpIds = kpIds,
                    kpById = knowledgePoints.associateBy { it.id },
                    errors = errors,
                    onModuleFallback = { id, title -> registerModule(id, title) },
                )?.let { parsed ->
                    if (questionUids.add(parsed.uid)) {
                        questions += parsed
                    } else {
                        errors += "questions 中存在重复 id：${parsed.localId}"
                    }
                }
            }
        } ?: errors.add("缺少 questions 数组")

        if (errors.isNotEmpty()) throw PackageValidationException(errors)

        // Register fallback modules collected while parsing questions.
        val modules = moduleMap.values.mapIndexed { idx, m -> m.copy(order = idx) }
        val bookModules = bookModuleMap.values.sortedWith(
            compareBy<BookModule>({ it.order }, { it.moduleId }),
        )
        return ParsedPackage(
            book,
            units,
            modules,
            knowledgePoints,
            knowledgeDirectory,
            questions,
            bookModules,
        )
    }

    private fun parseQuestion(
        q: JSONObject,
        index: Int,
        book: Book,
        unitMap: Map<String, BookUnit>,
        moduleMap: MutableMap<String, ArtModule>,
        kpIds: Set<String>,
        kpById: Map<String, KnowledgePoint>,
        errors: MutableList<String>,
        onModuleFallback: (String, String) -> Unit,
    ): Question? {
        val localId = q.optString("id").trim()
        val tag = if (localId.isNotBlank()) "题目[$localId]" else "题目[$index]"
        var valid = true
        if (!ID_REGEX.matches(localId)) {
            errors += "$tag id 不合法（仅允许字母、数字、-、_，1–64 位）"
            valid = false
        }
        val stem = q.optString("stem").trim()
        if (stem.isBlank()) { errors += "$tag stem 不能为空"; valid = false }
        if (stem.length > 2000) { errors += "$tag stem 超过 2000 字"; valid = false }

        val typeKey = q.optString("type").trim()
        val type = QuestionType.fromKey(typeKey)
        if (type == null) {
            errors += "$tag type 必须为 single / multiple / true_false / fill_blank / term_definition / short_answer / essay"
            valid = false
        }

        val unitId = q.optString("unitId").trim()
        val unit = unitMap[unitId]
        if (unit == null) {
            errors += "$tag unitId 不存在：\"$unitId\""
            valid = false
        }

        val options = mutableListOf<QuestionOption>()
        val optionIds = mutableSetOf<String>()
        val optArr = q.optJSONArray("options")
        val requiresOptions = type?.isChoice == true
        if (requiresOptions && (optArr == null || optArr.length() < 2)) {
            errors += "$tag options 至少需要 2 个选项"
            valid = false
        } else if (optArr != null && optArr.length() > MAX_OPTIONS) {
            errors += "$tag options 最多 $MAX_OPTIONS 个选项"
            valid = false
        } else if (optArr != null) {
            for (j in 0 until optArr.length()) {
                val o = optArr.optJSONObject(j) ?: run { errors.add("$tag options[$j] 不是对象"); null } ?: continue
                val id = o.optString("id").trim()
                val text = o.optString("text").trim()
                if (id.isBlank() || id.length > 16) { errors += "$tag options[$j].id 不合法"; valid = false }
                if (text.isBlank()) { errors += "$tag options[$id].text 不能为空"; valid = false }
                if (!optionIds.add(id)) { errors += "$tag options 中存在重复 id：$id"; valid = false }
                options += QuestionOption(id, text, o.optString("analysis").trim())
            }
        }

        val answer = q.optJSONArray("answer").stringList().toSet()
        if (requiresOptions && answer.isEmpty()) {
            errors += "$tag answer 不能为空"
            valid = false
        } else if (answer.isNotEmpty() && !optionIds.containsAll(answer)) {
            errors += "$tag answer 包含不存在的选项：${answer.filterNot { it in optionIds }.joinToString()}"
            valid = false
        } else if ((type == QuestionType.SINGLE || type == QuestionType.TRUE_FALSE) && answer.size != 1) {
            errors += "$tag ${type.label}只能有 1 个正确答案"
            valid = false
        } else if (type == QuestionType.MULTIPLE && answer.size < 2) {
            errors += "$tag 多选题至少需要 2 个正确答案"
            valid = false
        }
        val referenceAnswer = q.optString("referenceAnswer").trim().ifBlank { q.optString("answerText").trim() }
        if (type == QuestionType.FILL_BLANK && referenceAnswer.isBlank()) {
            errors += "$tag ${type.label}必须提供 referenceAnswer"
            valid = false
        }
        if (type == QuestionType.FILL_BLANK && options.isNotEmpty()) {
            errors += "$tag 填空题不应携带 options"
            valid = false
        }
        if (type == QuestionType.FILL_BLANK && answer.isNotEmpty()) {
            errors += "$tag 填空题不应携带 answer 选项 ID"
            valid = false
        }

        val examTypes = mutableSetOf<ExamType>()
        val examArr = q.optJSONArray("examTypes")
        if (examArr == null || examArr.length() == 0) {
            errors += "$tag examTypes 至少需要 1 个考试类型"
            valid = false
        } else {
            for (j in 0 until examArr.length()) {
                val key = examArr.optString(j).trim()
                val exam = ExamType.fromKey(key)
                if (exam == null) {
                    errors += "$tag examTypes 包含未知类型：$key"
                    valid = false
                } else {
                    examTypes += exam
                }
            }
        }

        val difficulty = q.optInt("difficulty", 2)
        if (difficulty !in 1..3) {
            errors += "$tag difficulty 只能为 1、2 或 3"
            valid = false
        }
        val difficultyIndexRaw = q.optInt("difficultyIndex", 0)
        if (difficultyIndexRaw !in 0..100) {
            errors += "$tag difficultyIndex 必须在 0–100 之间"
            valid = false
        }
        val difficultyIndex = if (difficultyIndexRaw > 0) difficultyIndexRaw else when (difficulty) {
            1 -> 30
            2 -> 60
            else -> 85
        }

        val qModules = q.optJSONArray("modules").stringList().toMutableList()
        if (qModules.isEmpty() && unit != null) qModules += unit.modules
        if (qModules.isEmpty() && unit != null) qModules += unit.id
        if (qModules.isEmpty()) {
            errors += "$tag modules 不能为空（题目与所属单元均未声明 modules）"
            valid = false
        }
        qModules.forEach { id ->
            if (moduleMap[id] == null) onModuleFallback(id, if (unit != null && id == unit.id) unit.title else id)
        }

        val kpRefs = q.optJSONArray("knowledgePoints").stringList().toMutableList()
        val explanation = mutableListOf<ExplanationPoint>()
        val expArr = q.optJSONArray("explanation")
        if (expArr == null || expArr.length() == 0) {
            errors += "$tag explanation 至少需要 1 条带出处的关键解析"
            valid = false
        } else {
            for (j in 0 until expArr.length()) {
                val point = expArr.optJSONObject(j) ?: run { errors.add("$tag explanation[$j] 不是对象"); null } ?: continue
                val text = point.optString("text").trim()
                if (text.isBlank()) { errors += "$tag explanation[$j].text 不能为空"; valid = false }
                val citations = mutableListOf<Citation>()
                val citArr = point.optJSONArray("citations")
                if (citArr == null || citArr.length() == 0) {
                    errors += "$tag explanation[$j] 缺少 citations：每条关键解析都必须注明依据"
                    valid = false
                } else {
                    for (k in 0 until citArr.length()) {
                        val c = citArr.optJSONObject(k) ?: run { errors.add("$tag explanation[$j].citations[$k] 不是对象"); null } ?: continue
                        val cBookId = c.optString("bookId").trim().ifBlank { book.id }
                        val ownBook = cBookId == book.id
                        val cUnitId = c.optString("unitId").trim().takeIf { it.isNotBlank() }
                        val locatorRaw = c.optString("locator").trim()
                        val note = c.optString("note").trim()
                        val cTitle = c.optString("bookTitle").trim().ifBlank { if (ownBook) book.title else cBookId }
                        val cKpId = c.optString("knowledgePointId").trim().takeIf { it.isNotBlank() }
                        if (ownBook && cUnitId != null && unitMap[cUnitId] == null) {
                            errors += "$tag explanation[$j].citations[$k] 引用了本书不存在的单元：$cUnitId"
                            valid = false
                        }
                        if (ownBook && cKpId != null && cKpId !in kpIds) {
                            errors += "$tag explanation[$j].citations[$k] 引用了本书不存在的知识点：$cKpId"
                            valid = false
                        }
                        val locator = when {
                            locatorRaw.isNotBlank() -> locatorRaw
                            ownBook && cUnitId != null -> buildString {
                                append(book.title)
                                unitMap[cUnitId]?.let { append(" · ").append(it.title) }
                            }
                            note.isNotBlank() -> note
                            else -> ""
                        }
                        if (locator.isBlank()) {
                            errors += "$tag explanation[$j].citations[$k] 需要 unitId 或 locator 说明出处位置"
                            valid = false
                        }
                        val inferredKp = if (ownBook) {
                            kpById.values
                                .filter { kp ->
                                    kp.title.isNotBlank() &&
                                        kp.title in locator &&
                                        (cUnitId == null || kp.unitId == cUnitId)
                                }
                                .maxByOrNull { it.title.length }
                        } else {
                            null
                        }
                        val currentKp = cKpId?.let(kpById::get)
                        val resolvedKpId = when {
                            inferredKp != null &&
                                (currentKp == null || currentKp.title !in locator) -> inferredKp.id
                            else -> cKpId
                        }
                        if (resolvedKpId != null && resolvedKpId !in kpRefs) {
                            kpRefs += resolvedKpId
                        }
                        citations += Citation(
                            bookId = cBookId,
                            bookTitle = cTitle,
                            unitId = cUnitId,
                            locator = locator,
                            note = note,
                            knowledgePointId = resolvedKpId,
                        )
                    }
                }
                explanation += ExplanationPoint(text, citations)
            }
        }

        val parsedImages = mutableListOf<QuestionImage>()
        parseImage(q.opt("image"), tag, errors)?.let { parsedImages += it }
        q.optJSONArray("images")?.let { arr ->
            for (j in 0 until arr.length()) {
                parseImage(arr.opt(j), "$tag.images[$j]", errors)?.let { image ->
                    if (parsedImages.none { it.src == image.src }) parsedImages += image
                }
            }
        }
        val tip = q.optString("tip").trim().takeIf { it.isNotBlank() }

        if (!valid || type == null) return null
        val scoringPoints = q.optJSONArray("scoringPoints").stringList()
        val acceptedAnswers = q.optJSONArray("acceptedAnswers").stringList()
        val normalizedScoringPoints = if (type == QuestionType.FILL_BLANK) {
            (scoringPoints + acceptedAnswers + referenceAnswer)
                .map(String::trim)
                .filter(String::isNotBlank)
                .distinct()
        } else {
            scoringPoints
        }
        return Question(
            uid = "${book.id}::$localId",
            bookId = book.id,
            localId = localId,
            type = type,
            stem = stem,
            image = parsedImages.firstOrNull(),
            additionalImages = parsedImages.drop(1),
            options = options,
            answer = answer,
            difficulty = difficulty,
            examTypes = examTypes,
            unitId = unitId,
            modules = qModules.distinct(),
            knowledgePoints = kpRefs,
            explanation = explanation,
            tip = tip,
            difficultyIndex = difficultyIndex,
            variant = q.optString("variant").trim().ifBlank { "standard" },
            referenceAnswer = referenceAnswer,
            scoringPoints = normalizedScoringPoints,
            sourceRef = q.optString("sourceRef").trim(),
            examSource = q.optString("examSource").trim(),
        )
    }

    private fun parseImage(value: Any?, tag: String, errors: MutableList<String>): QuestionImage? {
        return when (value) {
            null, JSONObject.NULL -> null
            is JSONObject -> {
                val src = value.optString("src").trim()
                if (src.isBlank()) {
                    errors += "$tag image.src 不能为空"
                    null
                } else {
                    QuestionImage(
                        src = src,
                        alt = value.optString("alt").trim(),
                        caption = value.optString("caption").trim(),
                        credit = value.optString("credit").trim(),
                        sourceUrl = value.optString("sourceUrl").trim(),
                    )
                }
            }
            is String -> value.trim().takeIf { it.isNotBlank() }?.let { QuestionImage(src = it) }
            else -> {
                errors += "$tag image 必须为对象或图片地址字符串"
                null
            }
        }
    }

    private fun parseColor(raw: String?, fallback: Long, field: String, errors: MutableList<String>): Long {
        if (raw.isNullOrBlank()) return fallback
        val s = raw.trim()
        if (!HEX_REGEX.matches(s)) {
            errors += "$field 颜色必须为 #RRGGBB 或 #AARRGGBB"
            return fallback
        }
        val hex = s.substring(1)
        return if (hex.length == 6) {
            0xFF000000L or hex.toLong(16)
        } else {
            hex.toLong(16)
        }
    }

    private fun JSONArray?.stringList(): List<String> {
        if (this == null) return emptyList()
        val out = ArrayList<String>(length())
        for (i in 0 until length()) {
            val s = optString(i).trim()
            if (s.isNotEmpty()) out += s
        }
        return out
    }
}

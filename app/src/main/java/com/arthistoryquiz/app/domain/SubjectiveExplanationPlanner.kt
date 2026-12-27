package com.arthistoryquiz.app.domain

import com.arthistoryquiz.app.data.model.BankData
import com.arthistoryquiz.app.data.model.KnowledgePoint
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.data.model.displayTitle

data class SubjectiveExplanationLine(
    val text: String,
    val indent: Int = 0,
)

private data class SubjectiveLocation(
    val bookTitle: String,
    val part: String,
    val chapter: String,
    val section: String,
)

/**
 * Builds the compact textbook-location explanation shown for subjective questions.
 * Reference answers are excluded; this planner only reports textbook locations and related knowledge points.
 */
object SubjectiveExplanationPlanner {
    private val partPattern = Regex("^(?:上编|中编|下编|第[一二三四五六七八九十百零〇0-9]+编)(?:\\s|$)")
    private val chapterPattern = Regex("^第[一二三四五六七八九十百零〇0-9]+章(?:\\s|$)")
    private val sectionPattern = Regex("^第[一二三四五六七八九十百零〇0-9]+节(?:\\s|$)")

    fun build(question: Question, data: BankData): List<SubjectiveExplanationLine> {
        if (question.type.isObjective) return emptyList()
        val referenced = question.knowledgePoints
            .mapNotNull { data.knowledgePointByLocalId(question.bookId, it) }
            .distinctBy { it.id }
        val primary = referenced.firstOrNull()
        val primaryLocation = primary?.let { locationOrNull(it, data) }
        val lines = mutableListOf<SubjectiveExplanationLine>()
        if (primaryLocation != null) {
            lines += SubjectiveExplanationLine("本题对应${fullLocator(primaryLocation)}。")
        } else {
            val fallback = fallbackUnitLocator(question, data)
            if (fallback.isNotBlank()) lines += SubjectiveExplanationLine("本题对应$fallback。")
        }

        val related = linkedMapOf<String, KnowledgePoint>()
        referenced.drop(1).forEach { related[it.id] = it }
        referenced.forEach { point ->
            point.relatedKnowledgePoints.forEach { localId ->
                val item = data.knowledgePointByLocalId(point.bookId, localId) ?: return@forEach
                if (item.id != primary?.id && referenced.none { it.id == item.id }) related[item.id] = item
            }
        }
        val relatedLocations = related.values
            .mapNotNull { locationOrNull(it, data) }
            .distinct()
        appendRelatedLocations(relatedLocations, lines)

        if (question.type == QuestionType.ESSAY) {
            val titles = (referenced + related.values)
                .map { it.title.trim() }
                .filter { it.isNotBlank() }
                .distinct()
            if (titles.isNotEmpty()) {
                lines += SubjectiveExplanationLine(
                    "本题还可能考查：${titles.joinToString("、") { "“$it”" }}中的要点。",
                )
            }
        }
        return lines
    }

    internal fun locator(point: KnowledgePoint, data: BankData): String =
        locationOrNull(point, data)?.let(::fullLocator).orEmpty()

    private fun appendRelatedLocations(
        locations: List<SubjectiveLocation>,
        lines: MutableList<SubjectiveExplanationLine>,
    ) {
        if (locations.isEmpty()) return
        lines += SubjectiveExplanationLine("还可能对应：")
        locations.groupBy { it.bookTitle }.forEach { (bookTitle, bookLocations) ->
            lines += SubjectiveExplanationLine("《$bookTitle》", indent = 1)
            bookLocations.groupBy { it.part }.forEach { (part, partLocations) ->
                val chapterIndent = if (part.isNotBlank()) {
                    lines += SubjectiveExplanationLine(part, indent = 2)
                    3
                } else {
                    2
                }
                partLocations.groupBy { it.chapter }.forEach { (chapter, chapterLocations) ->
                    val sections = chapterLocations.map { it.section }.filter { it.isNotBlank() }.distinct()
                    if (chapter.isNotBlank()) {
                        val text = if (sections.isEmpty()) "${chapter}的相关知识点" else chapter
                        lines += SubjectiveExplanationLine(text, indent = chapterIndent)
                    }
                    sections.forEach { section ->
                        lines += SubjectiveExplanationLine("${section}的相关知识点", indent = chapterIndent + 1)
                    }
                }
            }
        }
    }

    private fun locationOrNull(point: KnowledgePoint, data: BankData): SubjectiveLocation? {
        val book = data.bookById(point.bookId)
        val bookTitle = book?.displayTitle?.takeIf { it.isNotBlank() } ?: point.bookId
        val unit = point.unitId?.let { data.unitById(point.bookId, it) }
        val path = point.path.map { it.trim() }.filter { it.isNotBlank() }
        val part = path.firstOrNull(::isPartLabel)
            ?: unit?.part?.trim()?.takeIf { it.isNotBlank() && it != "未分编" && isPartLabel(it) }
        val chapter = path.firstOrNull(::isChapterLabel)
            ?: unit?.title?.trim()?.takeIf(::isChapterLabel)
        val section = path.firstOrNull(::isSectionLabel)
        if (part.isNullOrBlank() && chapter.isNullOrBlank() && section.isNullOrBlank()) return null
        return SubjectiveLocation(
            bookTitle = bookTitle,
            part = part?.let(::formatOrdinalLabel).orEmpty(),
            chapter = chapter?.let(::formatOrdinalLabel).orEmpty(),
            section = section?.let(::formatOrdinalLabel).orEmpty(),
        )
    }

    private fun fullLocator(location: SubjectiveLocation): String {
        val labels = listOf(location.part, location.chapter, location.section)
            .filter { it.isNotBlank() }
            .joinToString("")
        return "《${location.bookTitle}》${labels}的相关知识点"
    }

    private fun fallbackUnitLocator(question: Question, data: BankData): String {
        val bookTitle = data.bookById(question.bookId)?.displayTitle ?: question.bookId
        val unit = data.unitById(question.bookId, question.unitId)
        val part = unit?.part?.trim()?.takeIf { it.isNotBlank() && it != "未分编" && isPartLabel(it) }
        val chapter = unit?.title?.trim()?.takeIf(::isChapterLabel)
        val labels = listOfNotNull(part, chapter).map(::formatOrdinalLabel).joinToString("")
        return if (labels.isEmpty()) "《$bookTitle》相关知识点" else "《$bookTitle》${labels}的相关知识点"
    }

    private fun isPartLabel(value: String): Boolean = partPattern.containsMatchIn(value.trim())
    private fun isChapterLabel(value: String): Boolean = chapterPattern.containsMatchIn(value.trim())
    private fun isSectionLabel(value: String): Boolean = sectionPattern.containsMatchIn(value.trim())

    private fun formatOrdinalLabel(value: String): String {
        val trimmed = value.trim()
        val split = trimmed.indexOfFirst { it.isWhitespace() }
        if (split <= 0) return trimmed
        val ordinal = trimmed.substring(0, split)
        val title = trimmed.substring(split).trim()
        return if (title.isBlank()) ordinal else "$ordinal（$title）"
    }
}

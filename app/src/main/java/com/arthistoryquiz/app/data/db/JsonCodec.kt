package com.arthistoryquiz.app.data.db

import com.arthistoryquiz.app.data.model.Citation
import com.arthistoryquiz.app.data.model.ExamType
import com.arthistoryquiz.app.data.model.ExplanationPoint
import com.arthistoryquiz.app.data.model.KnowledgeDirectoryDetail
import com.arthistoryquiz.app.data.model.QuestionImage
import com.arthistoryquiz.app.data.model.QuestionOption
import org.json.JSONArray
import org.json.JSONObject

object JsonCodec {

    fun stringsToJson(values: Collection<String>): String {
        val arr = JSONArray()
        values.forEach { arr.put(it) }
        return arr.toString()
    }

    fun stringsFromJson(raw: String?): List<String> {
        if (raw.isNullOrBlank() || raw.trim() == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }
        }.getOrDefault(emptyList())
    }

    fun stringSetToJson(values: Collection<String>): String = stringsToJson(values)

    fun stringSetFromJson(raw: String?): Set<String> = stringsFromJson(raw).toSet()

    fun directoryDetailsToJson(details: List<KnowledgeDirectoryDetail>): String {
        val arr = JSONArray()
        details.forEach { detail ->
            arr.put(JSONObject().put("title", detail.title).put("text", detail.text))
        }
        return arr.toString()
    }

    fun directoryDetailsFromJson(raw: String?): List<KnowledgeDirectoryDetail> {
        if (raw.isNullOrBlank() || raw.trim() == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { index ->
                val item = arr.optJSONObject(index) ?: return@mapNotNull null
                val title = item.optString("title").trim()
                val text = item.optString("text").trim()
                if (title.isBlank() || text.isBlank()) null else KnowledgeDirectoryDetail(title, text)
            }
        }.getOrDefault(emptyList())
    }

    fun optionsToJson(options: List<QuestionOption>): String {
        val arr = JSONArray()
        options.forEach { o ->
            arr.put(JSONObject().put("id", o.id).put("text", o.text).put("analysis", o.analysis))
        }
        return arr.toString()
    }

    fun optionsFromJson(raw: String?): List<QuestionOption> {
        if (raw.isNullOrBlank() || raw.trim() == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                QuestionOption(o.optString("id"), o.optString("text"), o.optString("analysis"))
            }
        }.getOrDefault(emptyList())
    }

    fun examTypesToJson(values: Collection<ExamType>): String =
        stringsToJson(values.map { it.key })

    fun examTypesFromJson(raw: String?): Set<ExamType> =
        stringsFromJson(raw).mapNotNull { ExamType.fromKey(it) }.toSet()

    fun imageToJson(image: QuestionImage?): String? {
        if (image == null) return null
        return JSONObject()
            .put("src", image.src)
            .put("alt", image.alt)
            .put("caption", image.caption)
            .put("credit", image.credit)
            .put("sourceUrl", image.sourceUrl)
            .toString()
    }

    fun imageFromJson(raw: String?): QuestionImage? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val o = JSONObject(raw)
            val src = o.optString("src")
            if (src.isBlank()) null else QuestionImage(
                src = src,
                alt = o.optString("alt"),
                caption = o.optString("caption"),
                credit = o.optString("credit"),
                sourceUrl = o.optString("sourceUrl"),
            )
        }.getOrNull()
    }

    fun imagesToJson(images: List<QuestionImage>): String {
        val arr = JSONArray()
        images.forEach { image ->
            arr.put(JSONObject(imageToJson(image).orEmpty()))
        }
        return arr.toString()
    }

    fun imagesFromJson(raw: String?): List<QuestionImage> {
        if (raw.isNullOrBlank() || raw.trim() == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i -> imageFromJson(arr.optJSONObject(i)?.toString()) }
        }.getOrDefault(emptyList())
    }

    fun explanationToJson(points: List<ExplanationPoint>): String {
        val arr = JSONArray()
        points.forEach { p ->
            val cits = JSONArray()
            p.citations.forEach { c ->
                cits.put(
                    JSONObject()
                        .put("bookId", c.bookId)
                        .put("bookTitle", c.bookTitle)
                        .put("unitId", c.unitId ?: JSONObject.NULL)
                        .put("locator", c.locator)
                        .put("note", c.note)
                        .put("knowledgePointId", c.knowledgePointId ?: JSONObject.NULL),
                )
            }
            arr.put(JSONObject().put("text", p.text).put("citations", cits))
        }
        return arr.toString()
    }

    fun explanationFromJson(raw: String?): List<ExplanationPoint> {
        if (raw.isNullOrBlank() || raw.trim() == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val citsArr = o.optJSONArray("citations") ?: JSONArray()
                val cits = (0 until citsArr.length()).mapNotNull { k ->
                    val c = citsArr.optJSONObject(k) ?: return@mapNotNull null
                    Citation(
                        bookId = c.optString("bookId"),
                        bookTitle = c.optString("bookTitle"),
                        unitId = if (c.isNull("unitId")) null else c.optString("unitId").takeIf { it.isNotBlank() },
                        locator = c.optString("locator"),
                        note = c.optString("note"),
                        knowledgePointId = if (c.isNull("knowledgePointId")) null else c.optString("knowledgePointId").takeIf { it.isNotBlank() },
                    )
                }
                ExplanationPoint(o.optString("text"), cits)
            }
        }.getOrDefault(emptyList())
    }
}

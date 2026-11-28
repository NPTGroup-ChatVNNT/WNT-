package com.example.ai

import android.util.Log
import com.example.model.BlockType
import com.example.model.DocFontFamily
import com.example.model.DocumentBlock
import com.example.model.SlideItem
import com.example.model.SlideLayoutType
import com.example.model.SlideTransitionType
import com.example.model.TextAlignType
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class SpellIssue(
    val blockIndex: Int,
    val original: String,
    val suggestion: String,
    val reason: String
)

data class SpellCheckResult(
    val summary: String,
    val issues: List<SpellIssue>,
    val correctedTexts: Map<Int, String>
)

data class NptSearchSource(
    val title: String,
    val uri: String,
    val domain: String
)

data class NptSearchResult(
    val query: String,
    val answer: String,
    val webSearchQueries: List<String>,
    val sources: List<NptSearchSource>
)

enum class NptAiDraftMode(val label: String, val instruction: String) {
    DRAFT_NEW("Soạn thảo mới", "Hãy soạn thảo nội dung văn bản hoàn chỉnh, mạch lạc và chuyên nghiệp bằng tiếng Việt (hoặc theo ngôn ngữ người dùng yêu cầu)."),
    CONTINUE("Viết tiếp nội dung", "Dựa vào ngữ cảnh tài liệu hiện có, hãy viết tiếp đoạn nội dung tự nhiên, logic và giữ đúng văn phong."),
    POLISH("Chuốt lại văn phong", "Hãy biên tập, viết lại nội dung sau cho súc tích, chuyên nghiệp, chuẩn ngữ pháp và tự nhiên hơn."),
    SUMMARIZE("Tóm tắt ý chính", "Hãy tóm tắt các ý chính của tài liệu thành các gạch đầu dòng rõ ràng, dễ hiểu.")
}

class NptAiService {

    private val draftModel by lazy {
        Firebase.ai.generativeModel(modelName = "gemini-3.8-flash")
    }

    private val searchGroundingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            tools = listOf(Tool.googleSearch())
        )
    }

    private val spellSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Tóm tắt ngắn gọn tình trạng chính tả và ngữ pháp bằng tiếng Việt"),
            "issues" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "blockIndex" to Schema.integer(description = "Chỉ số blockIndex (0-based) nơi phát hiện lỗi"),
                        "original" to Schema.string(description = "Từ hoặc cụm từ bị sai chính tả / ngữ pháp"),
                        "suggestion" to Schema.string(description = "Từ hoặc cụm từ gợi ý sửa đúng"),
                        "reason" to Schema.string(description = "Giải thích ngắn gọn lý do cần sửa bằng tiếng Việt")
                    )
                ),
                description = "Danh sách các lỗi chính tả, dấu câu hoặc ngữ pháp"
            ),
            "correctedBlocks" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "blockIndex" to Schema.integer(description = "Chỉ số blockIndex (0-based)"),
                        "correctedText" to Schema.string(description = "Toàn bộ nội dung đoạn văn sau khi đã sửa hết lỗi chính tả")
                    )
                ),
                description = "Các đoạn văn bản đã được sửa lỗi tương ứng theo blockIndex"
            )
        )
    )

    private val spellCheckModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = spellSchema
            }
        )
    }

    fun streamDraft(
        mode: NptAiDraftMode,
        userPrompt: String,
        documentContext: String,
        tone: String
    ): Flow<String> = flow {
        val fullPrompt = buildString {
            appendLine("Bạn là NPTAi — trợ lý soạn thảo văn bản thông minh tích hợp trong ứng dụng WNT Word.")
            appendLine("Nhiệm vụ: ${mode.instruction}")
            appendLine("Văn phong mong muốn: $tone")
            if (documentContext.isNotBlank()) {
                appendLine("\nNgữ cảnh tài liệu hiện tại:")
                appendLine(documentContext.take(4000))
            }
            if (userPrompt.isNotBlank()) {
                appendLine("\nYêu cầu của người dùng:")
                appendLine(userPrompt)
            }
            appendLine("\nTrả về văn bản sạch sẽ, sẵn sàng chèn vào trình soạn thảo Word (không dùng thẻ markdown thừa như ```).")
        }

        val accumulated = StringBuilder()
        withTimeout(60_000L) {
            draftModel.generateContentStream(fullPrompt).collect { chunk ->
                val text = chunk.text.orEmpty()
                if (text.isNotEmpty()) {
                    accumulated.append(text)
                    emit(accumulated.toString())
                }
            }
        }
        if (accumulated.isBlank()) {
            throw IllegalStateException("NPTAi không trả về nội dung nào. Vui lòng thử lại.")
        }
    }

    suspend fun checkSpellingAndGrammar(blocks: List<DocumentBlock>): SpellCheckResult {
        val indexedParagraphs = blocks.mapIndexedNotNull { idx, block ->
            if (block.type == BlockType.PARAGRAPH && block.text.isNotBlank()) {
                idx to block.text
            } else null
        }
        if (indexedParagraphs.isEmpty()) {
            return SpellCheckResult(
                summary = "Tài liệu hiện chưa có nội dung văn bản để kiểm tra.",
                issues = emptyList(),
                correctedTexts = emptyMap()
            )
        }

        val prompt = buildString {
            appendLine("Bạn là NPTAi — chuyên gia kiểm tra và sửa lỗi chính tả, dấu câu, ngữ pháp tiếng Việt và tiếng Anh trong trình soạn thảo WNT.")
            appendLine("Hãy rà soát từng đoạn văn bản dưới đây theo đúng blockIndex. Nếu đoạn nào không có lỗi thì không cần đưa vào issues hoặc correctedBlocks.")
            appendLine("Dữ liệu các đoạn:")
            indexedParagraphs.forEach { (idx, text) ->
                appendLine("[blockIndex=$idx]: $text")
            }
        }

        val response = try {
            withTimeout(60_000L) {
                spellCheckModel.generateContent(prompt)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "NPTAi spell check timed out", e)
            throw IllegalStateException("Kiểm tra chính tả quá thời gian chờ (60 giây). Vui lòng thử lại.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "NPTAi spell check failed", e)
            throw e
        }

        val jsonText = response.text ?: throw IllegalStateException("NPTAi trả về kết quả rỗng.")
        val root = JSONObject(jsonText)
        val summary = root.optString("summary", "Đã hoàn tất kiểm tra chính tả.")

        val issuesArray = root.optJSONArray("issues")
        val issues = mutableListOf<SpellIssue>()
        if (issuesArray != null) {
            for (i in 0 until issuesArray.length()) {
                val obj = issuesArray.optJSONObject(i) ?: continue
                val bIdx = obj.optInt("blockIndex", -1)
                val original = obj.optString("original", "")
                val suggestion = obj.optString("suggestion", "")
                val reason = obj.optString("reason", "")
                if (bIdx >= 0 && original.isNotBlank() && suggestion.isNotBlank()) {
                    issues.add(SpellIssue(bIdx, original, suggestion, reason))
                }
            }
        }

        val correctedArray = root.optJSONArray("correctedBlocks")
        val correctedMap = mutableMapOf<Int, String>()
        if (correctedArray != null) {
            for (i in 0 until correctedArray.length()) {
                val obj = correctedArray.optJSONObject(i) ?: continue
                val bIdx = obj.optInt("blockIndex", -1)
                val corrected = obj.optString("correctedText", "")
                if (bIdx >= 0 && corrected.isNotBlank()) {
                    correctedMap[bIdx] = corrected
                }
            }
        }

        return SpellCheckResult(
            summary = summary,
            issues = issues,
            correctedTexts = correctedMap
        )
    }

    suspend fun searchReferences(
        query: String,
        documentContext: String = ""
    ): NptSearchResult {
        val cleanQuery = query.trim()
        require(cleanQuery.isNotEmpty()) { "Vui lòng nhập từ khóa tìm kiếm tài liệu tham khảo." }

        val prompt = buildString {
            appendLine("Bạn là NPT Search — công cụ tìm kiếm và tổng hợp tài liệu tham khảo chính xác cho người dùng ứng dụng soạn thảo WNT.")
            appendLine("Hãy sử dụng Google Search để tìm thông tin cập nhật, chính xác và đáng tin cậy nhất về yêu cầu dưới đây.")
            appendLine("Trình bày nội dung mạch lạc bằng tiếng Việt, nêu rõ các ý chính, số liệu hoặc trích dẫn quan trọng để người dùng có thể chèn trực tiếp vào tài liệu Word.")
            if (documentContext.isNotBlank()) {
                appendLine("\nNgữ cảnh tài liệu đang soạn (tham khảo thêm nếu liên quan):")
                appendLine(documentContext.take(1500))
            }
            appendLine("\nChủ đề cần tìm tài liệu tham khảo:")
            appendLine(cleanQuery)
        }

        val response = try {
            withTimeout(60_000L) {
                searchGroundingModel.generateContent(prompt)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "NPT Search timed out", e)
            throw IllegalStateException("NPT Search quá thời gian chờ (60 giây). Vui lòng thử lại.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "NPT Search failed", e)
            throw e
        }

        val answerText = response.text?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: throw IllegalStateException("NPT Search không tìm thấy kết quả phù hợp. Vui lòng thử từ khóa khác.")

        val groundingMetadata = response.candidates.firstOrNull()?.groundingMetadata
        val searchQueries = groundingMetadata?.webSearchQueries
            ?.filter { it.isNotBlank() }
            ?.distinct()
            .orEmpty()

        val seenUris = LinkedHashSet<String>()
        val sources = groundingMetadata?.groundingChunks
            ?.mapNotNull { chunk ->
                val web = chunk.web ?: return@mapNotNull null
                val uri = web.uri?.trim().orEmpty()
                if (uri.isEmpty() || !seenUris.add(uri)) return@mapNotNull null
                val title = web.title?.trim().orEmpty().ifBlank { uri }
                val domain = web.domain?.trim().orEmpty()
                NptSearchSource(title = title, uri = uri, domain = domain)
            }
            .orEmpty()

        return NptSearchResult(
            query = cleanQuery,
            answer = answerText,
            webSearchQueries = searchQueries,
            sources = sources
        )
    }

    private val slideGenSchema = Schema.obj(
        properties = mapOf(
            "slides" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "layout" to Schema.string(description = "Một trong: TITLE_SLIDE, SECTION_HEADER, TITLE_AND_CONTENT, TWO_COLUMNS, KEY_METRICS, QUOTE_SLIDE"),
                        "title" to Schema.string(description = "Tiêu đề ngắn gọn, súc tích cho slide"),
                        "body" to Schema.string(description = "Nội dung chính dạng gạch đầu dòng (• ...) hoặc phụ đề nếu là trang bìa"),
                        "secondaryBody" to Schema.string(description = "Nội dung cột phải nếu layout là TWO_COLUMNS, ngược lại để trống"),
                        "highlightMetric" to Schema.string(description = "Số liệu nổi bật ngắn (ví dụ 85% hoặc +30%) nếu layout là KEY_METRICS, ngược lại để trống"),
                        "highlightCaption" to Schema.string(description = "Chú thích ngắn cho số liệu nếu layout là KEY_METRICS, ngược lại để trống"),
                        "speakerNotes" to Schema.string(description = "Ghi chú gợi ý cho người thuyết trình nói khi trình chiếu")
                    )
                ),
                description = "Danh sách các slide được thiết kế mạch lạc cho bài thuyết trình"
            )
        )
    )

    private val slideGenModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = slideGenSchema
            }
        )
    }

    suspend fun generatePresentationSlides(
        topic: String,
        slideCount: Int = 5,
        defaultFont: DocFontFamily = DocFontFamily.TIMES_NEW_ROMAN
    ): List<SlideItem> {
        val cleanTopic = topic.trim()
        require(cleanTopic.isNotEmpty()) { "Vui lòng nhập chủ đề bài thuyết trình." }
        val count = slideCount.coerceIn(3, 8)

        val prompt = buildString {
            appendLine("Bạn là NPTAi — chuyên gia thiết kế bài thuyết trình PowerPoint chuyên nghiệp trong ứng dụng WNT.")
            appendLine("Hãy tạo bộ $count slide bằng tiếng Việt (hoặc ngôn ngữ theo yêu cầu) cho chủ đề: \"$cleanTopic\".")
            appendLine("Slide đầu tiên nên là TITLE_SLIDE, xen kẽ hợp lý TITLE_AND_CONTENT, TWO_COLUMNS, KEY_METRICS, và kết thúc bằng QUOTE_SLIDE hoặc tóm tắt ấn tượng.")
            appendLine("Mỗi gạch đầu dòng trên slide nên ngắn gọn, rõ ý, dễ đọc khi trình chiếu.")
        }

        val response = try {
            withTimeout(60_000L) {
                slideGenModel.generateContent(prompt)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "NPTAi slide generation timed out", e)
            throw IllegalStateException("Tạo slide AI quá thời gian chờ (60 giây). Vui lòng thử lại.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "NPTAi slide generation failed", e)
            throw e
        }

        val jsonText = response.text ?: throw IllegalStateException("NPTAi trả về kết quả rỗng.")
        val root = JSONObject(jsonText)
        val arr = root.optJSONArray("slides") ?: throw IllegalStateException("Không tạo được danh sách slide.")
        val result = mutableListOf<SlideItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val layout = SlideLayoutType.safeValueOf(obj.optString("layout"))
            val isCentered = layout == SlideLayoutType.TITLE_SLIDE ||
                layout == SlideLayoutType.QUOTE_SLIDE ||
                layout == SlideLayoutType.SECTION_HEADER
            result.add(
                SlideItem(
                    layout = layout,
                    title = obj.optString("title", "Trang ${i + 1}").trim(),
                    body = obj.optString("body", "").trim(),
                    secondaryBody = obj.optString("secondaryBody", "").trim(),
                    highlightMetric = obj.optString("highlightMetric", "").trim(),
                    highlightCaption = obj.optString("highlightCaption", "").trim(),
                    speakerNotes = obj.optString("speakerNotes", "").trim(),
                    fontFamily = defaultFont,
                    titleAlign = if (isCentered) TextAlignType.CENTER else TextAlignType.LEFT,
                    bodyAlign = if (isCentered) TextAlignType.CENTER else TextAlignType.LEFT,
                    transition = if (layout == SlideLayoutType.KEY_METRICS) SlideTransitionType.ZOOM else SlideTransitionType.SLIDE_HORIZONTAL
                )
            )
        }
        if (result.isEmpty()) {
            throw IllegalStateException("NPTAi chưa tạo được slide hợp lệ. Vui lòng thử lại.")
        }
        return result
    }

    private companion object {
        const val TAG = "NptAiService"
    }
}

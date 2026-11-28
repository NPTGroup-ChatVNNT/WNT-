package com.example.data

import android.content.Context
import com.example.model.DocFontFamily
import com.example.model.PresentationDeck
import com.example.model.PresentationTemplate
import com.example.model.PresentationTemplates
import com.example.model.SlideItem
import com.example.model.SlideLayoutType
import com.example.model.SlideThemePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class LocalPresentationStore private constructor(private val appContext: Context) {

    private val mutex = Mutex()
    private val storeFile = File(appContext.filesDir, "wnt_presentations.json")
    private val decksFlow = MutableStateFlow<List<PresentationDeck>>(emptyList())

    init {
        loadFromDisk()
    }

    private fun loadFromDisk() {
        try {
            if (!storeFile.exists()) {
                seedInitialDeckLocked()
                return
            }
            val raw = storeFile.readText()
            if (raw.isBlank()) {
                seedInitialDeckLocked()
                return
            }
            val arr = JSONArray(raw)
            val loaded = mutableListOf<PresentationDeck>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                loaded.add(jsonToDeck(obj))
            }
            if (loaded.isEmpty()) {
                seedInitialDeckLocked()
            } else {
                decksFlow.value = loaded.sortedByDescending { it.updatedAtMs }
            }
        } catch (_: Exception) {
            seedInitialDeckLocked()
        }
    }

    private fun seedInitialDeckLocked() {
        val tmpl = PresentationTemplates.all.first()
        val initial = PresentationDeck(
            id = "ppt_starter",
            title = tmpl.name,
            theme = tmpl.theme,
            slides = tmpl.slides,
            updatedAtMs = System.currentTimeMillis()
        )
        decksFlow.value = listOf(initial)
        saveToDiskLocked()
    }

    private fun saveToDiskLocked() {
        try {
            val arr = JSONArray()
            decksFlow.value.forEach { arr.put(deckToJson(it)) }
            val temp = File(appContext.filesDir, "wnt_presentations.tmp")
            temp.writeText(arr.toString())
            if (!temp.renameTo(storeFile)) {
                storeFile.writeText(arr.toString())
                temp.delete()
            }
        } catch (_: Exception) {
        }
    }

    fun observeDecks(): Flow<List<PresentationDeck>> = decksFlow

    fun observeDeck(deckId: String): Flow<PresentationDeck?> =
        decksFlow.map { list -> list.firstOrNull { it.id == deckId } }

    suspend fun createFromTemplate(template: PresentationTemplate, customTitle: String? = null): String =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val id = "ppt_${UUID.randomUUID().toString().take(10)}"
                val deck = PresentationDeck(
                    id = id,
                    title = customTitle?.takeIf { it.isNotBlank() } ?: template.name,
                    theme = template.theme,
                    slides = template.slides.map { it.copy(slideId = UUID.randomUUID().toString().take(12)) },
                    updatedAtMs = System.currentTimeMillis()
                )
                decksFlow.value = listOf(deck) + decksFlow.value
                saveToDiskLocked()
                id
            }
        }

    suspend fun createImportedDeck(title: String, slides: List<SlideItem>): String =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val id = "ppt_${UUID.randomUUID().toString().take(10)}"
                val deck = PresentationDeck(
                    id = id,
                    title = title.ifBlank { "Bài thuyết trình nhập" },
                    theme = SlideThemePreset.WNT_BLUE,
                    slides = slides.ifEmpty { listOf(SlideItem()) },
                    updatedAtMs = System.currentTimeMillis()
                )
                decksFlow.value = listOf(deck) + decksFlow.value
                saveToDiskLocked()
                id
            }
        }

    suspend fun saveDeck(deck: PresentationDeck) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val updated = deck.copy(updatedAtMs = System.currentTimeMillis())
            val exists = decksFlow.value.any { it.id == deck.id }
            decksFlow.value = if (exists) {
                decksFlow.value.map { if (it.id == deck.id) updated else it }
                    .sortedByDescending { it.updatedAtMs }
            } else {
                listOf(updated) + decksFlow.value
            }
            saveToDiskLocked()
        }
    }

    suspend fun deleteDeck(deckId: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            decksFlow.value = decksFlow.value.filterNot { it.id == deckId }
            saveToDiskLocked()
        }
    }

    private fun deckToJson(deck: PresentationDeck): JSONObject = JSONObject().apply {
        put("id", deck.id)
        put("title", deck.title)
        put("theme", deck.theme.name)
        put("showSlideNumbers", deck.showSlideNumbers)
        put("showHeaderBar", deck.showHeaderBar)
        put("updatedAtMs", deck.updatedAtMs)
        val slidesArr = JSONArray()
        deck.slides.forEach { s ->
            slidesArr.put(
                JSONObject().apply {
                    put("slideId", s.slideId)
                    put("layout", s.layout.name)
                    put("title", s.title)
                    put("body", s.body)
                    put("secondaryBody", s.secondaryBody)
                    put("speakerNotes", s.speakerNotes)
                    put("imageDataBase64", s.imageDataBase64)
                    put("fontFamily", s.fontFamily.name)
                    put("titleSizeSp", s.titleSizeSp)
                    put("bodySizeSp", s.bodySizeSp)
                    put("titleBold", s.titleBold)
                    put("titleItalic", s.titleItalic)
                    put("titleUnderline", s.titleUnderline)
                    put("titleColorHex", s.titleColorHex)
                    put("titleAlign", s.titleAlign.name)
                    put("bodyBold", s.bodyBold)
                    put("bodyItalic", s.bodyItalic)
                    put("bodyUnderline", s.bodyUnderline)
                    put("bodyColorHex", s.bodyColorHex)
                    put("bodyAlign", s.bodyAlign.name)
                    put("customBgHex", s.customBgHex)
                    put("transition", s.transition.name)
                    put("highlightMetric", s.highlightMetric)
                    put("highlightCaption", s.highlightCaption)
                }
            )
        }
        put("slides", slidesArr)
    }

    private fun jsonToDeck(obj: JSONObject): PresentationDeck {
        val slidesArr = obj.optJSONArray("slides")
        val slides = mutableListOf<SlideItem>()
        if (slidesArr != null) {
            for (i in 0 until slidesArr.length()) {
                val s = slidesArr.optJSONObject(i) ?: continue
                slides.add(
                    SlideItem(
                        slideId = s.optString("slideId").ifBlank { UUID.randomUUID().toString().take(12) },
                        layout = SlideLayoutType.safeValueOf(s.optString("layout")),
                        title = s.optString("title", ""),
                        body = s.optString("body", ""),
                        secondaryBody = s.optString("secondaryBody", ""),
                        speakerNotes = s.optString("speakerNotes", ""),
                        imageDataBase64 = s.optString("imageDataBase64", ""),
                        fontFamily = DocFontFamily.safeValueOf(s.optString("fontFamily")),
                        titleSizeSp = s.optInt("titleSizeSp", 26).coerceIn(14, 48),
                        bodySizeSp = s.optInt("bodySizeSp", 16).coerceIn(10, 32),
                        titleBold = s.optBoolean("titleBold", true),
                        titleItalic = s.optBoolean("titleItalic", false),
                        titleUnderline = s.optBoolean("titleUnderline", false),
                        titleColorHex = s.optString("titleColorHex", ""),
                        titleAlign = com.example.model.TextAlignType.safeValueOf(s.optString("titleAlign").ifBlank { null }),
                        bodyBold = s.optBoolean("bodyBold", false),
                        bodyItalic = s.optBoolean("bodyItalic", false),
                        bodyUnderline = s.optBoolean("bodyUnderline", false),
                        bodyColorHex = s.optString("bodyColorHex", ""),
                        bodyAlign = com.example.model.TextAlignType.safeValueOf(s.optString("bodyAlign").ifBlank { null }),
                        customBgHex = s.optString("customBgHex", ""),
                        transition = com.example.model.SlideTransitionType.safeValueOf(s.optString("transition")),
                        highlightMetric = s.optString("highlightMetric", ""),
                        highlightCaption = s.optString("highlightCaption", "")
                    )
                )
            }
        }
        return PresentationDeck(
            id = obj.optString("id").ifBlank { UUID.randomUUID().toString().take(12) },
            title = obj.optString("title", "Bài thuyết trình"),
            theme = SlideThemePreset.safeValueOf(obj.optString("theme")),
            slides = slides.ifEmpty { listOf(SlideItem()) },
            showSlideNumbers = obj.optBoolean("showSlideNumbers", true),
            showHeaderBar = obj.optBoolean("showHeaderBar", true),
            updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis())
        )
    }

    companion object {
        @Volatile
        private var INSTANCE: LocalPresentationStore? = null

        fun getInstance(context: Context): LocalPresentationStore {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: LocalPresentationStore(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}

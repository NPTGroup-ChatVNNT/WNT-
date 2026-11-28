package com.example.data

import android.content.Context
import com.example.data.cache.DocumentBlockCodec
import com.example.editor.RichTextEngine
import com.example.model.BlockType
import com.example.model.CloudDocument
import com.example.model.DocumentBlock
import com.example.model.DocumentComment
import com.example.model.DocumentRevision
import com.example.model.PageColor
import com.example.model.PageMargins
import com.example.model.PageOrientation
import com.example.model.PageSize
import com.google.firebase.Timestamp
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
import java.util.Date
import java.util.UUID

const val GUEST_USER_ID = "local_guest"
const val DEFAULT_GUEST_DOC_ID = "local_quick_doc"

class LocalDocumentStore private constructor(private val appContext: Context) {

    private val mutex = Mutex()
    private val storeFile = File(appContext.filesDir, "wnt_local_documents.json")

    private val docsFlow = MutableStateFlow<List<CloudDocument>>(emptyList())
    private val commentsFlow = MutableStateFlow<Map<String, List<DocumentComment>>>(emptyMap())
    private val revisionsFlow = MutableStateFlow<Map<String, List<DocumentRevision>>>(emptyMap())

    init {
        loadFromDisk()
    }

    private fun loadFromDisk() {
        try {
            if (!storeFile.exists()) {
                seedDefaultDocumentLocked()
                return
            }
            val raw = storeFile.readText()
            if (raw.isBlank()) {
                seedDefaultDocumentLocked()
                return
            }
            val root = JSONObject(raw)
            val docsArr = root.optJSONArray("documents") ?: JSONArray()
            val loadedDocs = mutableListOf<CloudDocument>()
            for (i in 0 until docsArr.length()) {
                val obj = docsArr.optJSONObject(i) ?: continue
                loadedDocs.add(jsonToCloudDocument(obj))
            }

            val loadedComments = mutableMapOf<String, List<DocumentComment>>()
            val commentsObj = root.optJSONObject("comments")
            if (commentsObj != null) {
                val keys = commentsObj.keys()
                while (keys.hasNext()) {
                    val docId = keys.next()
                    val arr = commentsObj.optJSONArray(docId) ?: continue
                    val list = mutableListOf<DocumentComment>()
                    for (i in 0 until arr.length()) {
                        val cObj = arr.optJSONObject(i) ?: continue
                        list.add(jsonToComment(cObj))
                    }
                    loadedComments[docId] = list
                }
            }

            val loadedRevisions = mutableMapOf<String, List<DocumentRevision>>()
            val revisionsObj = root.optJSONObject("revisions")
            if (revisionsObj != null) {
                val keys = revisionsObj.keys()
                while (keys.hasNext()) {
                    val docId = keys.next()
                    val arr = revisionsObj.optJSONArray(docId) ?: continue
                    val list = mutableListOf<DocumentRevision>()
                    for (i in 0 until arr.length()) {
                        val rObj = arr.optJSONObject(i) ?: continue
                        list.add(jsonToRevision(rObj))
                    }
                    loadedRevisions[docId] = list
                }
            }

            if (loadedDocs.isEmpty()) {
                seedDefaultDocumentLocked()
            } else {
                docsFlow.value = loadedDocs.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                commentsFlow.value = loadedComments
                revisionsFlow.value = loadedRevisions
            }
        } catch (_: Exception) {
            seedDefaultDocumentLocked()
        }
    }

    private fun seedDefaultDocumentLocked() {
        val now = Timestamp(Date())
        val initialDoc = CloudDocument(
            id = DEFAULT_GUEST_DOC_ID,
            userId = GUEST_USER_ID,
            title = "Tài liệu mới",
            folder = "Chung",
            blocks = listOf(DocumentBlock()),
            createdAt = now,
            updatedAt = now
        )
        docsFlow.value = listOf(initialDoc)
        commentsFlow.value = emptyMap()
        revisionsFlow.value = emptyMap()
        saveToDiskLocked()
    }

    private fun saveToDiskLocked() {
        try {
            val root = JSONObject()
            val docsArr = JSONArray()
            docsFlow.value.forEach { docsArr.put(cloudDocumentToJson(it)) }
            root.put("documents", docsArr)

            val commentsObj = JSONObject()
            commentsFlow.value.forEach { (docId, list) ->
                val arr = JSONArray()
                list.forEach { arr.put(commentToJson(it)) }
                commentsObj.put(docId, arr)
            }
            root.put("comments", commentsObj)

            val revisionsObj = JSONObject()
            revisionsFlow.value.forEach { (docId, list) ->
                val arr = JSONArray()
                list.forEach { arr.put(revisionToJson(it)) }
                revisionsObj.put(docId, arr)
            }
            root.put("revisions", revisionsObj)

            val tempFile = File(appContext.filesDir, "wnt_local_documents.tmp")
            tempFile.writeText(root.toString())
            if (!tempFile.renameTo(storeFile)) {
                storeFile.writeText(root.toString())
                tempFile.delete()
            }
        } catch (_: Exception) {
        }
    }

    fun getStarterDocumentId(): String {
        val activeDocs = docsFlow.value.filterNot { it.trashed }
        return activeDocs.firstOrNull()?.id ?: DEFAULT_GUEST_DOC_ID
    }

    fun observeDocuments(): Flow<List<CloudDocument>> = docsFlow

    fun observeDocument(docId: String): Flow<CloudDocument?> =
        docsFlow.map { list -> list.firstOrNull { it.id == docId } }

    suspend fun createDocument(
        title: String,
        folder: String,
        blocks: List<DocumentBlock>,
        pageSize: PageSize,
        margins: PageMargins,
        orientation: PageOrientation,
        pageColor: PageColor,
        headerText: String,
        footerText: String,
        showPageNumbers: Boolean,
        showRuler: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val id = "local_${UUID.randomUUID().toString().take(12)}"
            val now = Timestamp(Date())
            val safeBlocks = blocks.ifEmpty { listOf(DocumentBlock()) }.take(500)
            val stats = RichTextEngine.calculateStats(safeBlocks)
            val preview = RichTextEngine.buildPreview(safeBlocks).take(500)
            val newDoc = CloudDocument(
                id = id,
                userId = GUEST_USER_ID,
                title = title.trim().ifBlank { "Tài liệu mới" }.take(200),
                folder = folder.trim().ifBlank { "Chung" }.take(60),
                starred = false,
                trashed = false,
                blocks = safeBlocks,
                plainTextPreview = preview,
                wordCount = stats.words,
                pageSize = pageSize,
                margins = margins,
                orientation = orientation,
                pageColor = pageColor,
                headerText = headerText.take(200),
                footerText = footerText.take(200),
                showPageNumbers = showPageNumbers,
                showRuler = showRuler,
                createdAt = now,
                updatedAt = now
            )
            docsFlow.value = listOf(newDoc) + docsFlow.value
            saveToDiskLocked()
            Result.success(id)
        }
    }

    suspend fun updateDocumentContent(
        docId: String,
        title: String,
        blocks: List<DocumentBlock>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val now = Timestamp(Date())
            val safeTitle = title.trim().ifBlank { "Tài liệu chưa có tiêu đề" }.take(200)
            val safeBlocks = blocks.ifEmpty { listOf(DocumentBlock()) }.take(500)
            val stats = RichTextEngine.calculateStats(safeBlocks)
            val preview = RichTextEngine.buildPreview(safeBlocks).take(500)

            val updated = docsFlow.value.map { doc ->
                if (doc.id == docId) {
                    doc.copy(
                        title = safeTitle,
                        blocks = safeBlocks,
                        plainTextPreview = preview,
                        wordCount = stats.words,
                        updatedAt = now
                    )
                } else doc
            }.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            docsFlow.value = updated
            saveToDiskLocked()
            Result.success(Unit)
        }
    }

    suspend fun updateDocumentLayout(
        docId: String,
        pageSize: PageSize,
        margins: PageMargins,
        orientation: PageOrientation,
        pageColor: PageColor,
        headerText: String,
        footerText: String,
        showPageNumbers: Boolean,
        showRuler: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val now = Timestamp(Date())
            docsFlow.value = docsFlow.value.map { doc ->
                if (doc.id == docId) {
                    doc.copy(
                        pageSize = pageSize,
                        margins = margins,
                        orientation = orientation,
                        pageColor = pageColor,
                        headerText = headerText.take(200),
                        footerText = footerText.take(200),
                        showPageNumbers = showPageNumbers,
                        showRuler = showRuler,
                        updatedAt = now
                    )
                } else doc
            }
            saveToDiskLocked()
            Result.success(Unit)
        }
    }

    suspend fun updateDocumentMeta(
        docId: String,
        title: String,
        folder: String,
        starred: Boolean,
        trashed: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val now = Timestamp(Date())
            docsFlow.value = docsFlow.value.map { doc ->
                if (doc.id == docId) {
                    doc.copy(
                        title = title.trim().ifBlank { "Tài liệu chưa có tiêu đề" }.take(200),
                        folder = folder.trim().ifBlank { "Chung" }.take(60),
                        starred = starred,
                        trashed = trashed,
                        updatedAt = now
                    )
                } else doc
            }.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            saveToDiskLocked()
            Result.success(Unit)
        }
    }

    suspend fun deleteDocumentPermanently(docId: String): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            docsFlow.value = docsFlow.value.filterNot { it.id == docId }
            commentsFlow.value = commentsFlow.value - docId
            revisionsFlow.value = revisionsFlow.value - docId
            saveToDiskLocked()
            Result.success(Unit)
        }
    }

    fun observeComments(docId: String): Flow<List<DocumentComment>> =
        commentsFlow.map { it[docId] ?: emptyList() }

    suspend fun addComment(docId: String, authorName: String, content: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val safeContent = content.trim().take(1000)
                if (safeContent.isEmpty()) return@withLock Result.failure(IllegalArgumentException("Nội dung nhận xét trống"))
                val now = Timestamp(Date())
                val comment = DocumentComment(
                    id = "cmt_${UUID.randomUUID().toString().take(8)}",
                    userId = GUEST_USER_ID,
                    authorName = authorName.trim().ifBlank { "Khách" }.take(100),
                    content = safeContent,
                    resolved = false,
                    createdAt = now,
                    updatedAt = now
                )
                val current = commentsFlow.value[docId].orEmpty()
                commentsFlow.value = commentsFlow.value + (docId to (listOf(comment) + current))
                saveToDiskLocked()
                Result.success(Unit)
            }
        }

    suspend fun toggleCommentResolved(docId: String, commentId: String, resolved: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val current = commentsFlow.value[docId].orEmpty().map {
                    if (it.id == commentId) it.copy(resolved = resolved, updatedAt = Timestamp(Date())) else it
                }
                commentsFlow.value = commentsFlow.value + (docId to current)
                saveToDiskLocked()
                Result.success(Unit)
            }
        }

    suspend fun deleteComment(docId: String, commentId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val current = commentsFlow.value[docId].orEmpty().filterNot { it.id == commentId }
                commentsFlow.value = commentsFlow.value + (docId to current)
                saveToDiskLocked()
                Result.success(Unit)
            }
        }

    fun observeRevisions(docId: String): Flow<List<DocumentRevision>> =
        revisionsFlow.map { it[docId] ?: emptyList() }

    suspend fun saveRevision(docId: String, label: String, blocks: List<DocumentBlock>): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val safeLabel = label.trim().ifBlank { "Bản lưu thủ công" }.take(120)
                val safeBlocks = blocks.take(500)
                val stats = RichTextEngine.calculateStats(safeBlocks)
                val rev = DocumentRevision(
                    id = "rev_${UUID.randomUUID().toString().take(8)}",
                    userId = GUEST_USER_ID,
                    label = safeLabel,
                    wordCount = stats.words,
                    blocks = safeBlocks,
                    createdAt = Timestamp(Date())
                )
                val current = revisionsFlow.value[docId].orEmpty()
                revisionsFlow.value = revisionsFlow.value + (docId to (listOf(rev) + current))
                saveToDiskLocked()
                Result.success(Unit)
            }
        }

    suspend fun getNonEmptyGuestDocuments(): List<CloudDocument> = withContext(Dispatchers.IO) {
        mutex.withLock {
            docsFlow.value.filter { doc ->
                !doc.trashed && doc.blocks.any {
                    it.text.isNotBlank() || it.type != BlockType.PARAGRAPH
                }
            }
        }
    }

    suspend fun removeMigratedDocuments(migratedIds: Set<String>) = withContext(Dispatchers.IO) {
        if (migratedIds.isEmpty()) return@withContext
        mutex.withLock {
            docsFlow.value = docsFlow.value.filterNot { it.id in migratedIds }
            commentsFlow.value = commentsFlow.value - migratedIds
            revisionsFlow.value = revisionsFlow.value - migratedIds
            if (docsFlow.value.isEmpty()) {
                seedDefaultDocumentLocked()
            } else {
                saveToDiskLocked()
            }
        }
    }

    // --- JSON Serialization ---
    private fun cloudDocumentToJson(doc: CloudDocument): JSONObject {
        val obj = JSONObject()
        obj.put("id", doc.id)
        obj.put("userId", doc.userId)
        obj.put("title", doc.title)
        obj.put("folder", doc.folder)
        obj.put("starred", doc.starred)
        obj.put("trashed", doc.trashed)
        obj.put("plainTextPreview", doc.plainTextPreview)
        obj.put("wordCount", doc.wordCount)
        obj.put("pageSize", doc.pageSize.name)
        obj.put("margins", doc.margins.name)
        obj.put("orientation", doc.orientation.name)
        obj.put("pageColor", doc.pageColor.name)
        obj.put("headerText", doc.headerText)
        obj.put("footerText", doc.footerText)
        obj.put("showPageNumbers", doc.showPageNumbers)
        obj.put("showRuler", doc.showRuler)
        obj.put("createdAtMs", doc.createdAt?.toDate()?.time ?: System.currentTimeMillis())
        obj.put("updatedAtMs", doc.updatedAt?.toDate()?.time ?: System.currentTimeMillis())

        val blocksArr = JSONArray()
        doc.blocks.forEach { blocksArr.put(blockToJson(it)) }
        obj.put("blocks", blocksArr)
        return obj
    }

    private fun jsonToCloudDocument(obj: JSONObject): CloudDocument {
        val blocksArr = obj.optJSONArray("blocks")
        val blocks = mutableListOf<DocumentBlock>()
        if (blocksArr != null) {
            for (i in 0 until blocksArr.length()) {
                val bObj = blocksArr.optJSONObject(i) ?: continue
                blocks.add(jsonToBlock(bObj))
            }
        }
        val createdMs = obj.optLong("createdAtMs", System.currentTimeMillis())
        val updatedMs = obj.optLong("updatedAtMs", createdMs)

        return CloudDocument(
            id = obj.optString("id", UUID.randomUUID().toString().take(12)),
            userId = GUEST_USER_ID,
            title = obj.optString("title", "Tài liệu mới"),
            folder = obj.optString("folder", "Chung"),
            starred = obj.optBoolean("starred", false),
            trashed = obj.optBoolean("trashed", false),
            blocks = blocks.ifEmpty { listOf(DocumentBlock()) },
            plainTextPreview = obj.optString("plainTextPreview", ""),
            wordCount = obj.optInt("wordCount", 0),
            pageSize = PageSize.safeValueOf(obj.optString("pageSize")),
            margins = PageMargins.safeValueOf(obj.optString("margins")),
            orientation = PageOrientation.safeValueOf(obj.optString("orientation")),
            pageColor = PageColor.safeValueOf(obj.optString("pageColor")),
            headerText = obj.optString("headerText", ""),
            footerText = obj.optString("footerText", ""),
            showPageNumbers = obj.optBoolean("showPageNumbers", true),
            showRuler = obj.optBoolean("showRuler", true),
            createdAt = Timestamp(Date(createdMs)),
            updatedAt = Timestamp(Date(updatedMs))
        )
    }

    private fun blockToJson(block: DocumentBlock): JSONObject =
        DocumentBlockCodec.blockToJson(block)

    private fun jsonToBlock(obj: JSONObject): DocumentBlock =
        DocumentBlockCodec.jsonToBlock(obj)

    private fun commentToJson(c: DocumentComment): JSONObject = JSONObject().apply {
        put("id", c.id)
        put("userId", c.userId)
        put("authorName", c.authorName)
        put("content", c.content)
        put("resolved", c.resolved)
        put("createdAtMs", c.createdAt?.toDate()?.time ?: System.currentTimeMillis())
        put("updatedAtMs", c.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
    }

    private fun jsonToComment(obj: JSONObject): DocumentComment {
        val cMs = obj.optLong("createdAtMs", System.currentTimeMillis())
        val uMs = obj.optLong("updatedAtMs", cMs)
        return DocumentComment(
            id = obj.optString("id"),
            userId = GUEST_USER_ID,
            authorName = obj.optString("authorName", "Khách"),
            content = obj.optString("content", ""),
            resolved = obj.optBoolean("resolved", false),
            createdAt = Timestamp(Date(cMs)),
            updatedAt = Timestamp(Date(uMs))
        )
    }

    private fun revisionToJson(r: DocumentRevision): JSONObject = JSONObject().apply {
        put("id", r.id)
        put("userId", r.userId)
        put("label", r.label)
        put("wordCount", r.wordCount)
        put("createdAtMs", r.createdAt?.toDate()?.time ?: System.currentTimeMillis())
        val blocksArr = JSONArray()
        r.blocks.forEach { blocksArr.put(blockToJson(it)) }
        put("blocks", blocksArr)
    }

    private fun jsonToRevision(obj: JSONObject): DocumentRevision {
        val blocksArr = obj.optJSONArray("blocks")
        val blocks = mutableListOf<DocumentBlock>()
        if (blocksArr != null) {
            for (i in 0 until blocksArr.length()) {
                val bObj = blocksArr.optJSONObject(i) ?: continue
                blocks.add(jsonToBlock(bObj))
            }
        }
        val cMs = obj.optLong("createdAtMs", System.currentTimeMillis())
        return DocumentRevision(
            id = obj.optString("id"),
            userId = GUEST_USER_ID,
            label = obj.optString("label", "Bản lưu"),
            wordCount = obj.optInt("wordCount", 0),
            blocks = blocks,
            createdAt = Timestamp(Date(cMs))
        )
    }

    companion object {
        @Volatile
        private var INSTANCE: LocalDocumentStore? = null

        fun getInstance(context: Context): LocalDocumentStore {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: LocalDocumentStore(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}

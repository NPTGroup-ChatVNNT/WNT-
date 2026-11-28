package com.example.data

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.cache.AppDatabase
import com.example.data.cache.CachedDocumentEntity
import com.example.data.cache.ConnectivityStatusProvider
import com.example.data.cache.DocumentBlockCodec
import com.example.data.cache.DocumentCacheDao
import com.example.data.cache.NetworkMonitor
import com.example.editor.RichTextEngine
import com.example.model.CloudDocument
import com.example.model.DocumentBlock
import com.example.model.DocumentComment
import com.example.model.DocumentRevision
import com.example.model.PageColor
import com.example.model.PageMargins
import com.example.model.PageOrientation
import com.example.model.PageSize
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class OfflinePendingSyncException(
    message: String = "Đang ngoại tuyến — đã lưu trên máy và sẽ tự đồng bộ khi có mạng."
) : Exception(message)

class WordRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val localStore: LocalDocumentStore? = null,
    private val cacheDao: DocumentCacheDao? = null,
    private val connectivityProvider: ConnectivityStatusProvider? = null
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        auth = Firebase.auth,
        localStore = LocalDocumentStore.getInstance(context),
        cacheDao = AppDatabase.getInstance(context).documentCacheDao(),
        connectivityProvider = NetworkMonitor.getInstance(context)
    )

    private fun isGuestMode(userId: String): Boolean = userId == GUEST_USER_ID

    private fun requireLocalStore(): LocalDocumentStore =
        localStore ?: throw IllegalStateException("Bộ nhớ cục bộ chưa được khởi tạo.")

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Vui lòng đăng nhập bằng Google trước khi đồng bộ.")
        if (expectedUserId != null && uid != expectedUserId) {
            throw IllegalStateException("Phiên tài khoản đã thay đổi.")
        }
        return uid
    }

    private fun docsCollection(userId: String) =
        db.collection("users").document(userId).collection("documents")

    fun isOnlineNow(): Boolean = connectivityProvider?.isOnline?.value ?: true

    fun observeIsOnline(): Flow<Boolean> =
        connectivityProvider?.isOnline ?: MutableStateFlow(true)

    fun observePendingSyncCount(userId: String): Flow<Int> {
        if (isGuestMode(userId) || cacheDao == null) return flowOf(0)
        return cacheDao.observePendingSyncCount(userId).distinctUntilChanged()
    }

    fun observeDocuments(userId: String): Flow<List<CloudDocument>> {
        if (isGuestMode(userId)) {
            val dao = cacheDao
            if (dao == null) {
                return requireLocalStore().observeDocuments()
            }
            return channelFlow {
                launch(Dispatchers.IO) {
                    ensureGuestCacheSeeded(dao)
                }
                launch {
                    requireLocalStore().observeDocuments().collectLatest { docs ->
                        withContext(Dispatchers.IO) {
                            syncGuestDocsIntoRoom(dao, docs)
                        }
                    }
                }
                dao.observeDocumentsForUser(GUEST_USER_ID)
                    .map { list -> list.map { it.toCloudDocument() } }
                    .collectLatest { send(it) }
            }
        }

        val dao = cacheDao
        if (dao == null) {
            return flow {
                requireUserId(userId)
                val path = "users/$userId/documents"
                emitAll(
                    docsCollection(userId)
                        .snapshots()
                        .map { snapshot ->
                            snapshot.documents
                                .mapNotNull { CloudDocument.fromSnapshot(it) }
                                .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                        }
                        .catch { error ->
                            val firestoreError = unwrapFirestoreError(error)
                            if (firestoreError == null && error is CancellationException) throw error
                            val exceptionToLog = firestoreError ?: (error as? Exception)
                            if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                                handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                            }
                            throw error
                        }
                )
            }
        }

        return channelFlow {
            requireUserId(userId)
            val path = "users/$userId/documents"

            // 1. Always stream Room cache immediately so UI works seamlessly offline
            launch {
                dao.observeDocumentsForUser(userId)
                    .map { entities -> entities.map { it.toCloudDocument() } }
                    .collectLatest { send(it) }
            }

            // 2. Listen to Firestore snapshots in background & merge into Room without clobbering dirty local edits
            launch {
                docsCollection(userId)
                    .snapshots()
                    .catch { error ->
                        val firestoreError = unwrapFirestoreError(error)
                        if (firestoreError == null && error is CancellationException) throw error
                        val ex = firestoreError ?: (error as? Exception)
                        if (ex != null && isNetworkUnavailableError(ex)) {
                            Log.w(TAG, "Firestore list listener offline; serving Room cache", ex)
                            return@catch
                        }
                        val hasCached = withContext(Dispatchers.IO) {
                            dao.getDocumentsForUserSync(userId).isNotEmpty()
                        }
                        if (ex != null && auth.currentUser?.uid == userId) {
                            handleFirestoreError(ex, OperationType.LIST, path)
                        }
                        if (!hasCached) {
                            throw error
                        }
                    }
                    .collectLatest { snapshot ->
                        val remoteDocs = snapshot.documents.mapNotNull { CloudDocument.fromSnapshot(it) }
                        withContext(Dispatchers.IO) {
                            dao.mergeRemoteSnapshots(userId, remoteDocs, System.currentTimeMillis())
                        }
                    }
            }
        }
    }

    fun observeDocument(userId: String, docId: String): Flow<CloudDocument?> {
        if (isGuestMode(userId)) {
            val dao = cacheDao ?: return requireLocalStore().observeDocument(docId)
            return channelFlow {
                launch(Dispatchers.IO) {
                    ensureGuestCacheSeeded(dao)
                }
                launch {
                    requireLocalStore().observeDocument(docId).collectLatest { doc ->
                        if (doc != null) {
                            withContext(Dispatchers.IO) {
                                val existing = dao.getDocumentById(docId)
                                val ver = (existing?.localVersion ?: 0L) + 1L
                                dao.upsert(
                                    CachedDocumentEntity.fromCloudDocument(
                                        doc = doc.copy(userId = GUEST_USER_ID),
                                        pendingSync = false,
                                        localVersion = ver
                                    )
                                )
                            }
                        }
                    }
                }
                dao.observeDocumentById(GUEST_USER_ID, docId)
                    .map { it?.toCloudDocument() }
                    .collectLatest { send(it) }
            }
        }

        val dao = cacheDao
        if (dao == null) {
            return flow {
                requireUserId(userId)
                require(docId.isNotBlank()) { "Document ID cannot be blank" }
                val path = "users/$userId/documents/$docId"
                emitAll(
                    docsCollection(userId).document(docId)
                        .snapshots()
                        .map { snapshot -> CloudDocument.fromSnapshot(snapshot) }
                        .catch { error ->
                            val firestoreError = unwrapFirestoreError(error)
                            if (firestoreError == null && error is CancellationException) throw error
                            val exceptionToLog = firestoreError ?: (error as? Exception)
                            if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                                handleFirestoreError(exceptionToLog, OperationType.GET, path)
                            }
                            throw error
                        }
                )
            }
        }

        return channelFlow {
            requireUserId(userId)
            require(docId.isNotBlank()) { "Document ID cannot be blank" }
            val path = "users/$userId/documents/$docId"

            // 1. Emit cached document from Room immediately
            launch {
                dao.observeDocumentById(userId, docId)
                    .map { it?.toCloudDocument() }
                    .collectLatest { send(it) }
            }

            // 2. Listen to remote Firestore updates while preserving dirty local edits
            launch {
                docsCollection(userId).document(docId)
                    .snapshots()
                    .catch { error ->
                        val firestoreError = unwrapFirestoreError(error)
                        if (firestoreError == null && error is CancellationException) throw error
                        val ex = firestoreError ?: (error as? Exception)
                        if (ex != null && isNetworkUnavailableError(ex)) {
                            Log.w(TAG, "Firestore document listener offline for $docId; serving Room cache", ex)
                            return@catch
                        }
                        val cached = withContext(Dispatchers.IO) { dao.getDocumentById(docId) }
                        if (ex != null && auth.currentUser?.uid == userId) {
                            handleFirestoreError(ex, OperationType.GET, path)
                        }
                        if (cached == null) {
                            throw error
                        }
                    }
                    .collectLatest { snapshot ->
                        val remoteDoc = CloudDocument.fromSnapshot(snapshot)
                        withContext(Dispatchers.IO) {
                            dao.mergeSingleRemoteDocument(userId, docId, remoteDoc, System.currentTimeMillis())
                        }
                    }
            }
        }
    }

    /**
     * Persists text/title edits immediately to Room SQLite so no keystroke is ever lost offline.
     */
    suspend fun saveDocumentContentLocally(
        userId: String,
        docId: String,
        title: String,
        blocks: List<DocumentBlock>
    ): Result<Unit> {
        if (isGuestMode(userId)) {
            val res = requireLocalStore().updateDocumentContent(docId, title, blocks)
            val dao = cacheDao
            if (res.isSuccess && dao != null) {
                withContext(Dispatchers.IO) {
                    upsertContentIntoRoom(
                        dao = dao,
                        userId = GUEST_USER_ID,
                        docId = docId,
                        title = title,
                        blocks = blocks,
                        markPendingSync = false
                    )
                }
            }
            return res
        }

        val dao = cacheDao ?: return Result.success(Unit)
        return try {
            require(docId.isNotBlank()) { "Document ID cannot be blank" }
            withContext(Dispatchers.IO) {
                upsertContentIntoRoom(
                    dao = dao,
                    userId = userId,
                    docId = docId,
                    title = title,
                    blocks = blocks,
                    markPendingSync = true
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createDocument(
        userId: String,
        title: String,
        folder: String = "Chung",
        blocks: List<DocumentBlock> = listOf(DocumentBlock()),
        pageSize: PageSize = PageSize.A4,
        margins: PageMargins = PageMargins.NORMAL,
        orientation: PageOrientation = PageOrientation.PORTRAIT,
        pageColor: PageColor = PageColor.WHITE,
        headerText: String = "",
        footerText: String = "",
        showPageNumbers: Boolean = true,
        showRuler: Boolean = true
    ): Result<String> {
        if (isGuestMode(userId)) {
            val res = requireLocalStore().createDocument(
                title = title,
                folder = folder,
                blocks = blocks,
                pageSize = pageSize,
                margins = margins,
                orientation = orientation,
                pageColor = pageColor,
                headerText = headerText,
                footerText = footerText,
                showPageNumbers = showPageNumbers,
                showRuler = showRuler
            )
            val dao = cacheDao
            val createdId = res.getOrNull()
            if (dao != null && createdId != null) {
                val safeTitle = title.trim().ifBlank { "Tài liệu mới" }.take(200)
                val safeFolder = folder.trim().ifBlank { "Chung" }.take(60)
                val safeBlocks = blocks.ifEmpty { listOf(DocumentBlock()) }.take(500)
                val stats = RichTextEngine.calculateStats(safeBlocks)
                val preview = RichTextEngine.buildPreview(safeBlocks).take(500)
                val now = System.currentTimeMillis()
                withContext(Dispatchers.IO) {
                    dao.upsert(
                        CachedDocumentEntity(
                            id = createdId,
                            userId = GUEST_USER_ID,
                            title = safeTitle,
                            folder = safeFolder,
                            starred = false,
                            trashed = false,
                            blocksJson = DocumentBlockCodec.encodeBlocks(safeBlocks),
                            plainTextPreview = preview,
                            wordCount = stats.words.coerceIn(0, 500_000),
                            pageSize = pageSize.name,
                            margins = margins.name,
                            orientation = orientation.name,
                            pageColor = pageColor.name,
                            headerText = headerText.take(200),
                            footerText = footerText.take(200),
                            showPageNumbers = showPageNumbers,
                            showRuler = showRuler,
                            createdAtMs = now,
                            updatedAtMs = now,
                            pendingSync = false,
                            localVersion = 1L,
                            lastSyncedAtMs = now
                        )
                    )
                }
            }
            return res
        }

        var docPath = "users/$userId/documents"
        return try {
            val uid = requireUserId(userId)
            val safeTitle = title.trim().ifBlank { "Tài liệu mới" }.take(200)
            val safeFolder = folder.trim().ifBlank { "Chung" }.take(60)
            val safeBlocks = blocks.ifEmpty { listOf(DocumentBlock()) }.take(500)
            val stats = RichTextEngine.calculateStats(safeBlocks)
            val preview = RichTextEngine.buildPreview(safeBlocks).take(500)
            val now = System.currentTimeMillis()

            val docRef = docsCollection(uid).document()
            docPath = docRef.path

            val entity = CachedDocumentEntity(
                id = docRef.id,
                userId = uid,
                title = safeTitle,
                folder = safeFolder,
                starred = false,
                trashed = false,
                blocksJson = DocumentBlockCodec.encodeBlocks(safeBlocks),
                plainTextPreview = preview,
                wordCount = stats.words.coerceIn(0, 500_000),
                pageSize = pageSize.name,
                margins = margins.name,
                orientation = orientation.name,
                pageColor = pageColor.name,
                headerText = headerText.take(200),
                footerText = footerText.take(200),
                showPageNumbers = showPageNumbers,
                showRuler = showRuler,
                createdAtMs = now,
                updatedAtMs = now,
                pendingSync = true,
                pendingCreate = true,
                pendingDelete = false,
                dirtyContent = true,
                dirtyLayout = true,
                dirtyMeta = true,
                localVersion = 1L,
                lastSyncedAtMs = 0L
            )

            val dao = cacheDao
            if (dao != null) {
                withContext(Dispatchers.IO) {
                    dao.upsert(entity)
                }
            }

            if (isOnlineNow()) {
                try {
                    val payload = buildCreatePayload(uid, entity, safeBlocks)
                    docRef.set(payload).await()
                    dao?.let {
                        withContext(Dispatchers.IO) {
                            it.markSyncedIfVersionMatches(entity.id, entity.localVersion, System.currentTimeMillis())
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (dao != null && isNetworkUnavailableError(e)) {
                        Log.w(TAG, "Create document saved offline in Room: ${entity.id}", e)
                    } else {
                        handleFirestoreError(e, OperationType.CREATE, docPath)
                        if (dao == null) return Result.failure(e)
                    }
                }
            }

            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateDocumentContent(
        userId: String,
        docId: String,
        title: String,
        blocks: List<DocumentBlock>
    ): Result<Unit> {
        if (isGuestMode(userId)) {
            val res = requireLocalStore().updateDocumentContent(docId, title, blocks)
            val dao = cacheDao
            if (res.isSuccess && dao != null) {
                withContext(Dispatchers.IO) {
                    upsertContentIntoRoom(dao, GUEST_USER_ID, docId, title, blocks, markPendingSync = false)
                }
            }
            return res
        }

        val docPath = "users/$userId/documents/$docId"
        return try {
            val uid = requireUserId(userId)
            require(docId.isNotBlank()) { "Document ID cannot be blank" }
            val safeTitle = title.trim().ifBlank { "Tài liệu chưa có tiêu đề" }.take(200)
            val safeBlocks = blocks.ifEmpty { listOf(DocumentBlock()) }.take(500)
            val stats = RichTextEngine.calculateStats(safeBlocks)
            val preview = RichTextEngine.buildPreview(safeBlocks).take(500)

            val dao = cacheDao
            val savedEntity = if (dao != null) {
                withContext(Dispatchers.IO) {
                    upsertContentIntoRoom(dao, uid, docId, safeTitle, safeBlocks, markPendingSync = true)
                }
            } else {
                null
            }

            if (!isOnlineNow()) {
                return Result.failure(OfflinePendingSyncException())
            }

            if (dao != null && savedEntity != null && savedEntity.pendingCreate) {
                syncSingleEntityLocked(uid, dao, savedEntity)
                return Result.success(Unit)
            }

            docsCollection(uid).document(docId).update(
                mapOf(
                    "title" to safeTitle,
                    "blocks" to safeBlocks.map { it.toFirestoreMap() },
                    "plainTextPreview" to preview,
                    "wordCount" to stats.words.coerceIn(0, 500_000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (dao != null && savedEntity != null) {
                val syncedAt = System.currentTimeMillis()
                withContext(Dispatchers.IO) {
                    if (!savedEntity.dirtyLayout && !savedEntity.dirtyMeta) {
                        dao.markSyncedIfVersionMatches(docId, savedEntity.localVersion, syncedAt)
                    } else {
                        // Layout or meta also pending — clear dirtyContent via syncPendingDocuments
                        val latest = dao.getDocumentById(docId)
                        if (latest != null && latest.localVersion == savedEntity.localVersion) {
                            dao.upsert(latest.copy(dirtyContent = false, lastSyncedAtMs = syncedAt))
                        }
                    }
                }
                if (savedEntity.dirtyLayout || savedEntity.dirtyMeta) {
                    syncPendingDocuments(uid)
                }
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (cacheDao != null && isNetworkUnavailableError(e)) {
                Log.w(TAG, "Offline while syncing content for $docId; preserved in Room cache", e)
                return Result.failure(OfflinePendingSyncException())
            }
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateDocumentLayout(
        userId: String,
        docId: String,
        pageSize: PageSize,
        margins: PageMargins,
        orientation: PageOrientation,
        pageColor: PageColor,
        headerText: String,
        footerText: String,
        showPageNumbers: Boolean,
        showRuler: Boolean
    ): Result<Unit> {
        if (isGuestMode(userId)) {
            val res = requireLocalStore().updateDocumentLayout(
                docId = docId,
                pageSize = pageSize,
                margins = margins,
                orientation = orientation,
                pageColor = pageColor,
                headerText = headerText,
                footerText = footerText,
                showPageNumbers = showPageNumbers,
                showRuler = showRuler
            )
            val dao = cacheDao
            if (res.isSuccess && dao != null) {
                withContext(Dispatchers.IO) {
                    val existing = dao.getDocumentById(docId)
                    if (existing != null) {
                        dao.upsert(
                            existing.copy(
                                pageSize = pageSize.name,
                                margins = margins.name,
                                orientation = orientation.name,
                                pageColor = pageColor.name,
                                headerText = headerText.take(200),
                                footerText = footerText.take(200),
                                showPageNumbers = showPageNumbers,
                                showRuler = showRuler,
                                updatedAtMs = System.currentTimeMillis(),
                                localVersion = existing.localVersion + 1L
                            )
                        )
                    }
                }
            }
            return res
        }

        val docPath = "users/$userId/documents/$docId"
        return try {
            val uid = requireUserId(userId)
            require(docId.isNotBlank()) { "Document ID cannot be blank" }
            val dao = cacheDao
            val now = System.currentTimeMillis()
            val updatedEntity = if (dao != null) {
                withContext(Dispatchers.IO) {
                    val existing = dao.getDocumentById(docId)
                    if (existing != null) {
                        val next = existing.copy(
                            pageSize = pageSize.name,
                            margins = margins.name,
                            orientation = orientation.name,
                            pageColor = pageColor.name,
                            headerText = headerText.take(200),
                            footerText = footerText.take(200),
                            showPageNumbers = showPageNumbers,
                            showRuler = showRuler,
                            updatedAtMs = now,
                            pendingSync = true,
                            dirtyLayout = true,
                            localVersion = existing.localVersion + 1L
                        )
                        dao.upsert(next)
                        next
                    } else null
                }
            } else null

            if (!isOnlineNow()) {
                return Result.success(Unit)
            }
            if (updatedEntity != null && updatedEntity.pendingCreate) {
                syncPendingDocuments(uid)
                return Result.success(Unit)
            }

            docsCollection(uid).document(docId).update(
                mapOf(
                    "pageSize" to pageSize.name,
                    "margins" to margins.name,
                    "orientation" to orientation.name,
                    "pageColor" to pageColor.name,
                    "headerText" to headerText.take(200),
                    "footerText" to footerText.take(200),
                    "showPageNumbers" to showPageNumbers,
                    "showRuler" to showRuler,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (dao != null && updatedEntity != null) {
                withContext(Dispatchers.IO) {
                    if (!updatedEntity.dirtyContent && !updatedEntity.dirtyMeta) {
                        dao.markSyncedIfVersionMatches(docId, updatedEntity.localVersion, System.currentTimeMillis())
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (cacheDao != null && isNetworkUnavailableError(e)) {
                Log.w(TAG, "Offline while updating layout for $docId; cached in Room", e)
                return Result.success(Unit)
            }
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateDocumentMeta(
        userId: String,
        docId: String,
        title: String,
        folder: String,
        starred: Boolean,
        trashed: Boolean
    ): Result<Unit> {
        if (isGuestMode(userId)) {
            val res = requireLocalStore().updateDocumentMeta(docId, title, folder, starred, trashed)
            val dao = cacheDao
            if (res.isSuccess && dao != null) {
                withContext(Dispatchers.IO) {
                    val existing = dao.getDocumentById(docId)
                    if (existing != null) {
                        dao.upsert(
                            existing.copy(
                                title = title.trim().ifBlank { "Tài liệu chưa có tiêu đề" }.take(200),
                                folder = folder.trim().ifBlank { "Chung" }.take(60),
                                starred = starred,
                                trashed = trashed,
                                updatedAtMs = System.currentTimeMillis(),
                                localVersion = existing.localVersion + 1L
                            )
                        )
                    }
                }
            }
            return res
        }

        val docPath = "users/$userId/documents/$docId"
        return try {
            val uid = requireUserId(userId)
            require(docId.isNotBlank()) { "Document ID cannot be blank" }
            val safeTitle = title.trim().ifBlank { "Tài liệu chưa có tiêu đề" }.take(200)
            val safeFolder = folder.trim().ifBlank { "Chung" }.take(60)
            val now = System.currentTimeMillis()
            val dao = cacheDao

            val updatedEntity = if (dao != null) {
                withContext(Dispatchers.IO) {
                    val existing = dao.getDocumentById(docId)
                    if (existing != null) {
                        val next = existing.copy(
                            title = safeTitle,
                            folder = safeFolder,
                            starred = starred,
                            trashed = trashed,
                            updatedAtMs = now,
                            pendingSync = true,
                            dirtyMeta = true,
                            localVersion = existing.localVersion + 1L
                        )
                        dao.upsert(next)
                        next
                    } else null
                }
            } else null

            if (!isOnlineNow()) {
                return Result.success(Unit)
            }
            if (updatedEntity != null && updatedEntity.pendingCreate) {
                syncPendingDocuments(uid)
                return Result.success(Unit)
            }

            docsCollection(uid).document(docId).update(
                mapOf(
                    "title" to safeTitle,
                    "folder" to safeFolder,
                    "starred" to starred,
                    "trashed" to trashed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (dao != null && updatedEntity != null) {
                withContext(Dispatchers.IO) {
                    if (!updatedEntity.dirtyContent && !updatedEntity.dirtyLayout) {
                        dao.markSyncedIfVersionMatches(docId, updatedEntity.localVersion, System.currentTimeMillis())
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (cacheDao != null && isNetworkUnavailableError(e)) {
                Log.w(TAG, "Offline while updating meta for $docId; cached in Room", e)
                return Result.success(Unit)
            }
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDocumentPermanently(userId: String, docId: String): Result<Unit> {
        if (isGuestMode(userId)) {
            val res = requireLocalStore().deleteDocumentPermanently(docId)
            val dao = cacheDao
            if (res.isSuccess && dao != null) {
                withContext(Dispatchers.IO) { dao.deleteById(docId) }
            }
            return res
        }

        val docPath = "users/$userId/documents/$docId"
        return try {
            val uid = requireUserId(userId)
            require(docId.isNotBlank()) { "Document ID cannot be blank" }
            val dao = cacheDao
            if (dao != null) {
                val existing = withContext(Dispatchers.IO) { dao.getDocumentById(docId) }
                if (existing?.pendingCreate == true) {
                    withContext(Dispatchers.IO) { dao.deleteById(docId) }
                    return Result.success(Unit)
                }
                if (existing != null) {
                    withContext(Dispatchers.IO) {
                        dao.upsert(
                            existing.copy(
                                pendingDelete = true,
                                pendingSync = true,
                                updatedAtMs = System.currentTimeMillis(),
                                localVersion = existing.localVersion + 1L
                            )
                        )
                    }
                }
            }

            if (!isOnlineNow()) {
                return Result.success(Unit)
            }

            docsCollection(uid).document(docId).delete().await()
            if (dao != null) {
                withContext(Dispatchers.IO) { dao.deleteById(docId) }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (cacheDao != null && isNetworkUnavailableError(e)) {
                Log.w(TAG, "Offline while deleting $docId; queued pendingDelete in Room", e)
                return Result.success(Unit)
            }
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Pushes all cached offline creations, edits, layout/meta updates, and deletions to Firestore.
     */
    suspend fun syncPendingDocuments(userId: String): Int {
        if (isGuestMode(userId)) return 0
        val dao = cacheDao ?: return 0
        val uid = auth.currentUser?.uid ?: return 0
        if (uid != userId || !isOnlineNow()) return 0

        return syncMutex.withLock {
            val pendingList = withContext(Dispatchers.IO) {
                dao.getPendingSyncDocuments(uid)
            }
            if (pendingList.isEmpty()) return@withLock 0

            var syncedCount = 0
            for (entity in pendingList) {
                if (!isOnlineNow()) break
                val ok = syncSingleEntityLocked(uid, dao, entity)
                if (ok) syncedCount++
            }
            syncedCount
        }
    }

    private suspend fun syncSingleEntityLocked(
        uid: String,
        dao: DocumentCacheDao,
        entity: CachedDocumentEntity
    ): Boolean {
        val docPath = "users/$uid/documents/${entity.id}"
        return try {
            if (entity.pendingDelete) {
                if (!entity.pendingCreate) {
                    docsCollection(uid).document(entity.id).delete().await()
                }
                withContext(Dispatchers.IO) { dao.deleteById(entity.id) }
                return true
            }

            val blocks = DocumentBlockCodec.decodeBlocks(entity.blocksJson)
                .ifEmpty { listOf(DocumentBlock()) }
                .take(500)

            if (entity.pendingCreate) {
                val payload = buildCreatePayload(uid, entity, blocks)
                docsCollection(uid).document(entity.id).set(payload).await()
                withContext(Dispatchers.IO) {
                    dao.markSyncedIfVersionMatches(entity.id, entity.localVersion, System.currentTimeMillis())
                }
                return true
            }

            // Send each dirty scope separately to strictly respect firestore.rules update action checks
            val hasScopedFlags = entity.dirtyContent || entity.dirtyLayout || entity.dirtyMeta
            if (entity.dirtyContent || !hasScopedFlags) {
                val stats = RichTextEngine.calculateStats(blocks)
                val preview = RichTextEngine.buildPreview(blocks).take(500)
                docsCollection(uid).document(entity.id).update(
                    mapOf(
                        "title" to entity.title.trim().ifBlank { "Tài liệu chưa có tiêu đề" }.take(200),
                        "blocks" to blocks.map { it.toFirestoreMap() },
                        "plainTextPreview" to preview,
                        "wordCount" to stats.words.coerceIn(0, 500_000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            if (entity.dirtyLayout) {
                docsCollection(uid).document(entity.id).update(
                    mapOf(
                        "pageSize" to entity.pageSize,
                        "margins" to entity.margins,
                        "orientation" to entity.orientation,
                        "pageColor" to entity.pageColor,
                        "headerText" to entity.headerText.take(200),
                        "footerText" to entity.footerText.take(200),
                        "showPageNumbers" to entity.showPageNumbers,
                        "showRuler" to entity.showRuler,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            if (entity.dirtyMeta) {
                docsCollection(uid).document(entity.id).update(
                    mapOf(
                        "title" to entity.title.trim().ifBlank { "Tài liệu chưa có tiêu đề" }.take(200),
                        "folder" to entity.folder.trim().ifBlank { "Chung" }.take(60),
                        "starred" to entity.starred,
                        "trashed" to entity.trashed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            withContext(Dispatchers.IO) {
                dao.markSyncedIfVersionMatches(entity.id, entity.localVersion, System.currentTimeMillis())
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isNetworkUnavailableError(e)) {
                handleFirestoreError(e, OperationType.UPDATE, docPath)
            } else {
                Log.w(TAG, "Network unavailable while syncing ${entity.id}; will retry when online", e)
            }
            false
        }
    }

    private fun buildCreatePayload(
        uid: String,
        entity: CachedDocumentEntity,
        blocks: List<DocumentBlock>
    ): Map<String, Any> {
        val safeBlocks = blocks.ifEmpty { listOf(DocumentBlock()) }.take(500)
        val stats = RichTextEngine.calculateStats(safeBlocks)
        val preview = RichTextEngine.buildPreview(safeBlocks).take(500)
        return mapOf(
            "userId" to uid,
            "title" to entity.title.trim().ifBlank { "Tài liệu mới" }.take(200),
            "folder" to entity.folder.trim().ifBlank { "Chung" }.take(60),
            "starred" to entity.starred,
            "trashed" to entity.trashed,
            "blocks" to safeBlocks.map { it.toFirestoreMap() },
            "plainTextPreview" to preview,
            "wordCount" to stats.words.coerceIn(0, 500_000),
            "pageSize" to entity.pageSize,
            "margins" to entity.margins,
            "orientation" to entity.orientation,
            "pageColor" to entity.pageColor,
            "headerText" to entity.headerText.take(200),
            "footerText" to entity.footerText.take(200),
            "showPageNumbers" to entity.showPageNumbers,
            "showRuler" to entity.showRuler,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    private suspend fun upsertContentIntoRoom(
        dao: DocumentCacheDao,
        userId: String,
        docId: String,
        title: String,
        blocks: List<DocumentBlock>,
        markPendingSync: Boolean
    ): CachedDocumentEntity {
        val now = System.currentTimeMillis()
        val safeTitle = title.trim().ifBlank { "Tài liệu chưa có tiêu đề" }.take(200)
        val safeBlocks = blocks.ifEmpty { listOf(DocumentBlock()) }.take(500)
        val stats = RichTextEngine.calculateStats(safeBlocks)
        val preview = RichTextEngine.buildPreview(safeBlocks).take(500)
        val encoded = DocumentBlockCodec.encodeBlocks(safeBlocks)

        val existing = dao.getDocumentById(docId)
        val next = if (existing != null) {
            existing.copy(
                userId = userId,
                title = safeTitle,
                blocksJson = encoded,
                plainTextPreview = preview,
                wordCount = stats.words.coerceIn(0, 500_000),
                updatedAtMs = now,
                pendingSync = markPendingSync,
                dirtyContent = markPendingSync || existing.dirtyContent,
                localVersion = existing.localVersion + 1L,
                lastSyncedAtMs = if (markPendingSync) existing.lastSyncedAtMs else now
            )
        } else {
            CachedDocumentEntity(
                id = docId,
                userId = userId,
                title = safeTitle,
                folder = "Chung",
                starred = false,
                trashed = false,
                blocksJson = encoded,
                plainTextPreview = preview,
                wordCount = stats.words.coerceIn(0, 500_000),
                pageSize = PageSize.A4.name,
                margins = PageMargins.NORMAL.name,
                orientation = PageOrientation.PORTRAIT.name,
                pageColor = PageColor.WHITE.name,
                headerText = "",
                footerText = "",
                showPageNumbers = true,
                showRuler = true,
                createdAtMs = now,
                updatedAtMs = now,
                pendingSync = markPendingSync,
                pendingCreate = markPendingSync,
                dirtyContent = markPendingSync,
                localVersion = 1L,
                lastSyncedAtMs = if (markPendingSync) 0L else now
            )
        }
        dao.upsert(next)
        return next
    }

    private suspend fun ensureGuestCacheSeeded(dao: DocumentCacheDao) {
        val store = localStore ?: return
        val cached = dao.getDocumentsForUserSync(GUEST_USER_ID)
        if (cached.isNotEmpty()) return
        val initialDocs = store.observeDocuments().first()
        syncGuestDocsIntoRoom(dao, initialDocs)
    }

    private suspend fun syncGuestDocsIntoRoom(dao: DocumentCacheDao, docs: List<CloudDocument>) {
        val now = System.currentTimeMillis()
        dao.mergeRemoteSnapshots(
            userId = GUEST_USER_ID,
            remoteDocs = docs.map { it.copy(userId = GUEST_USER_ID) },
            syncedAtMs = now
        )
    }

    fun observeComments(userId: String, docId: String): Flow<List<DocumentComment>> = flow {
        if (isGuestMode(userId)) {
            emitAll(requireLocalStore().observeComments(docId))
            return@flow
        }
        requireUserId(userId)
        val path = "users/$userId/documents/$docId/comments"
        emitAll(
            docsCollection(userId).document(docId).collection("comments")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .mapNotNull { DocumentComment.fromSnapshot(it) }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && isNetworkUnavailableError(exceptionToLog)) {
                        emit(emptyList())
                        return@catch
                    }
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addComment(
        userId: String,
        docId: String,
        authorName: String,
        content: String
    ): Result<Unit> {
        if (isGuestMode(userId)) {
            return requireLocalStore().addComment(docId, authorName, content)
        }
        val path = "users/$userId/documents/$docId/comments"
        return try {
            val uid = requireUserId(userId)
            val safeContent = content.trim().take(1000)
            require(safeContent.isNotEmpty()) { "Nội dung nhận xét không được để trống" }
            val safeAuthor = authorName.trim().ifBlank { "Người dùng" }.take(100)
            val ref = docsCollection(uid).document(docId).collection("comments").document()
            ref.set(
                mapOf(
                    "userId" to uid,
                    "authorName" to safeAuthor,
                    "content" to safeContent,
                    "resolved" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleCommentResolved(
        userId: String,
        docId: String,
        commentId: String,
        resolved: Boolean
    ): Result<Unit> {
        if (isGuestMode(userId)) {
            return requireLocalStore().toggleCommentResolved(docId, commentId, resolved)
        }
        val path = "users/$userId/documents/$docId/comments/$commentId"
        return try {
            val uid = requireUserId(userId)
            docsCollection(uid).document(docId).collection("comments").document(commentId)
                .update(
                    mapOf(
                        "resolved" to resolved,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(userId: String, docId: String, commentId: String): Result<Unit> {
        if (isGuestMode(userId)) {
            return requireLocalStore().deleteComment(docId, commentId)
        }
        val path = "users/$userId/documents/$docId/comments/$commentId"
        return try {
            val uid = requireUserId(userId)
            docsCollection(uid).document(docId).collection("comments").document(commentId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeRevisions(userId: String, docId: String): Flow<List<DocumentRevision>> = flow {
        if (isGuestMode(userId)) {
            emitAll(requireLocalStore().observeRevisions(docId))
            return@flow
        }
        requireUserId(userId)
        val path = "users/$userId/documents/$docId/revisions"
        emitAll(
            docsCollection(userId).document(docId).collection("revisions")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .mapNotNull { DocumentRevision.fromSnapshot(it) }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && isNetworkUnavailableError(exceptionToLog)) {
                        emit(emptyList())
                        return@catch
                    }
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveRevision(
        userId: String,
        docId: String,
        label: String,
        blocks: List<DocumentBlock>
    ): Result<Unit> {
        if (isGuestMode(userId)) {
            return requireLocalStore().saveRevision(docId, label, blocks)
        }
        val path = "users/$userId/documents/$docId/revisions"
        return try {
            val uid = requireUserId(userId)
            val safeLabel = label.trim().ifBlank { "Bản lưu thủ công" }.take(120)
            val safeBlocks = blocks.take(500)
            val stats = RichTextEngine.calculateStats(safeBlocks)
            val ref = docsCollection(uid).document(docId).collection("revisions").document()
            ref.set(
                mapOf(
                    "userId" to uid,
                    "label" to safeLabel,
                    "wordCount" to stats.words.coerceIn(0, 500_000),
                    "blocks" to safeBlocks.map { it.toFirestoreMap() },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun migrateGuestDocumentsToCloud(userId: String): Int {
        val store = localStore ?: return 0
        val guestDocs = store.getNonEmptyGuestDocuments()
        if (guestDocs.isEmpty()) return 0
        val migratedIds = mutableSetOf<String>()
        for (doc in guestDocs) {
            val res = createDocument(
                userId = userId,
                title = doc.title,
                folder = doc.folder,
                blocks = doc.blocks,
                pageSize = doc.pageSize,
                margins = doc.margins,
                orientation = doc.orientation,
                pageColor = doc.pageColor,
                headerText = doc.headerText,
                footerText = doc.footerText,
                showPageNumbers = doc.showPageNumbers,
                showRuler = doc.showRuler
            )
            if (res.isSuccess) {
                migratedIds.add(doc.id)
            }
        }
        if (migratedIds.isNotEmpty()) {
            store.removeMigratedDocuments(migratedIds)
            cacheDao?.let { dao ->
                withContext(Dispatchers.IO) {
                    dao.deleteByIds(GUEST_USER_ID, migratedIds.toList())
                }
            }
        }
        return migratedIds.size
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private fun isNetworkUnavailableError(error: Throwable): Boolean {
        if (error is OfflinePendingSyncException) return true
        val fs = unwrapFirestoreError(error)
        if (fs != null && (fs.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                fs.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED)
        ) {
            return true
        }
        return !isOnlineNow()
    }

    private companion object {
        const val TAG = "WordRepository"
        val syncMutex = Mutex()
    }
}

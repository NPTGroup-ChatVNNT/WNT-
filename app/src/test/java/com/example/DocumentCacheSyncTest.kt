package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.cache.AppDatabase
import com.example.data.cache.CachedDocumentEntity
import com.example.data.cache.DocumentBlockCodec
import com.example.data.cache.DocumentCacheDao
import com.example.model.CloudDocument
import com.example.model.DocFontFamily
import com.example.model.DocumentBlock
import com.example.model.TextSpan
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DocumentCacheSyncTest {

    private lateinit var database: AppDatabase
    private lateinit var dao: DocumentCacheDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.documentCacheDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `blocksJson preserves rich formatting across Room round-trip`() = runTest {
        val blocks = listOf(
            DocumentBlock(
                blockId = "b1",
                text = "Xin chào WNT Word",
                spans = listOf(
                    TextSpan(
                        start = 0,
                        end = 8,
                        bold = true,
                        italic = true,
                        fontFamily = DocFontFamily.TIMES_NEW_ROMAN,
                        fontSizeSp = 18,
                        colorHex = "#1B56DB"
                    )
                )
            )
        )
        val entity = CachedDocumentEntity(
            id = "doc_1",
            userId = "user_1",
            title = "Hợp đồng",
            folder = "Công việc",
            starred = false,
            trashed = false,
            blocksJson = DocumentBlockCodec.encodeBlocks(blocks),
            plainTextPreview = "Xin chào WNT Word",
            wordCount = 4,
            pageSize = "A4",
            margins = "NORMAL",
            orientation = "PORTRAIT",
            pageColor = "WHITE",
            headerText = "",
            footerText = "",
            showPageNumbers = true,
            showRuler = true,
            createdAtMs = 1000L,
            updatedAtMs = 2000L,
            pendingSync = true,
            dirtyContent = true,
            localVersion = 1L
        )
        dao.upsert(entity)

        val loaded = dao.observeDocumentById("user_1", "doc_1").first()!!
        val cloudDoc = loaded.toCloudDocument()
        assertEquals("Hợp đồng", cloudDoc.title)
        assertEquals(1, cloudDoc.blocks.size)
        assertEquals("Xin chào WNT Word", cloudDoc.blocks.first().text)
        val span = cloudDoc.blocks.first().spans.first()
        assertTrue(span.bold)
        assertTrue(span.italic)
        assertEquals(DocFontFamily.TIMES_NEW_ROMAN, span.fontFamily)
        assertEquals("#1B56DB", span.colorHex)
    }

    @Test
    fun `remote snapshot merge never overwrites dirty offline edits`() = runTest {
        val localDirty = CachedDocumentEntity(
            id = "doc_dirty",
            userId = "user_1",
            title = "Bản sửa ngoại tuyến mới nhất",
            folder = "Chung",
            starred = true,
            trashed = false,
            blocksJson = DocumentBlockCodec.encodeBlocks(listOf(DocumentBlock(text = "Nội dung vừa gõ khi mất mạng"))),
            plainTextPreview = "Nội dung vừa gõ khi mất mạng",
            wordCount = 6,
            pageSize = "A4",
            margins = "NORMAL",
            orientation = "PORTRAIT",
            pageColor = "WHITE",
            headerText = "",
            footerText = "",
            showPageNumbers = true,
            showRuler = true,
            createdAtMs = 1000L,
            updatedAtMs = 5000L,
            pendingSync = true,
            dirtyContent = true,
            localVersion = 3L
        )
        val offlineCreated = localDirty.copy(
            id = "doc_offline_new",
            title = "Tài liệu tạo lúc mất mạng",
            pendingCreate = true,
            pendingSync = true
        )
        dao.upsertAll(listOf(localDirty, offlineCreated))

        val staleRemoteDoc = CloudDocument(
            id = "doc_dirty",
            userId = "user_1",
            title = "Bản cũ trên server",
            blocks = listOf(DocumentBlock(text = "Nội dung cũ")),
            createdAt = Timestamp(Date(1000L)),
            updatedAt = Timestamp(Date(2000L))
        )
        val cleanRemoteDoc = CloudDocument(
            id = "doc_clean",
            userId = "user_1",
            title = "Tài liệu đồng bộ khác",
            blocks = listOf(DocumentBlock(text = "Từ thiết bị khác")),
            createdAt = Timestamp(Date(1000L)),
            updatedAt = Timestamp(Date(3000L))
        )

        dao.mergeRemoteSnapshots("user_1", listOf(staleRemoteDoc, cleanRemoteDoc), syncedAtMs = 6000L)

        val docs = dao.observeDocumentsForUser("user_1").first()
        assertEquals(3, docs.size)
        val dirtyAfter = docs.first { it.id == "doc_dirty" }
        assertEquals("Bản sửa ngoại tuyến mới nhất", dirtyAfter.title)
        assertTrue(dirtyAfter.pendingSync)
        assertTrue(docs.any { it.id == "doc_offline_new" })
        assertFalse(docs.first { it.id == "doc_clean" }.pendingSync)
    }

    @Test
    fun `markSyncedIfVersionMatches preserves pendingSync if user typed during sync`() = runTest {
        val v1 = CachedDocumentEntity(
            id = "doc_typing",
            userId = "user_1",
            title = "Đang gõ",
            folder = "Chung",
            starred = false,
            trashed = false,
            blocksJson = DocumentBlockCodec.encodeBlocks(listOf(DocumentBlock(text = "Lần 1"))),
            plainTextPreview = "Lần 1",
            wordCount = 2,
            pageSize = "A4",
            margins = "NORMAL",
            orientation = "PORTRAIT",
            pageColor = "WHITE",
            headerText = "",
            footerText = "",
            showPageNumbers = true,
            showRuler = true,
            createdAtMs = 1000L,
            updatedAtMs = 2000L,
            pendingSync = true,
            dirtyContent = true,
            localVersion = 1L
        )
        dao.upsert(v1)

        // Simulate user typing again while v1 upload is in flight -> version becomes 2
        val v2 = v1.copy(
            blocksJson = DocumentBlockCodec.encodeBlocks(listOf(DocumentBlock(text = "Lần 1 và thêm mới"))),
            localVersion = 2L,
            updatedAtMs = 2500L
        )
        dao.upsert(v2)

        // v1 upload finishes — should NOT clear pendingSync because localVersion is now 2
        val rowsUpdated = dao.markSyncedIfVersionMatches("doc_typing", expectedVersion = 1L, syncedAtMs = 3000L)
        assertEquals(0, rowsUpdated)
        assertTrue(dao.getDocumentById("doc_typing")!!.pendingSync)

        // Now v2 finishes — should clear pendingSync
        val rowsUpdatedV2 = dao.markSyncedIfVersionMatches("doc_typing", expectedVersion = 2L, syncedAtMs = 3500L)
        assertEquals(1, rowsUpdatedV2)
        assertFalse(dao.getDocumentById("doc_typing")!!.pendingSync)
    }
}

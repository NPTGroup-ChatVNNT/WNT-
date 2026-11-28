package com.example.data.cache

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.model.CloudDocument
import com.example.model.PageColor
import com.example.model.PageMargins
import com.example.model.PageOrientation
import com.example.model.PageSize
import com.google.firebase.Timestamp
import java.util.Date

@Entity(
    tableName = "cached_documents",
    indices = [
        Index(value = ["userId", "updatedAtMs"]),
        Index(value = ["userId", "pendingSync"])
    ]
)
data class CachedDocumentEntity(
    @PrimaryKey
    val id: String,
    val userId: String,
    val title: String,
    val folder: String,
    val starred: Boolean,
    val trashed: Boolean,
    val blocksJson: String,
    val plainTextPreview: String,
    val wordCount: Int,
    val pageSize: String,
    val margins: String,
    val orientation: String,
    val pageColor: String,
    val headerText: String,
    val footerText: String,
    val showPageNumbers: Boolean,
    val showRuler: Boolean,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val pendingSync: Boolean = false,
    val pendingCreate: Boolean = false,
    val pendingDelete: Boolean = false,
    val dirtyContent: Boolean = false,
    val dirtyLayout: Boolean = false,
    val dirtyMeta: Boolean = false,
    val localVersion: Long = 0L,
    val lastSyncedAtMs: Long = 0L
) {
    fun toCloudDocument(): CloudDocument {
        return CloudDocument(
            id = id,
            userId = userId,
            title = title,
            folder = folder,
            starred = starred,
            trashed = trashed,
            blocks = DocumentBlockCodec.decodeBlocks(blocksJson),
            plainTextPreview = plainTextPreview,
            wordCount = wordCount,
            pageSize = PageSize.safeValueOf(pageSize),
            margins = PageMargins.safeValueOf(margins),
            orientation = PageOrientation.safeValueOf(orientation),
            pageColor = PageColor.safeValueOf(pageColor),
            headerText = headerText,
            footerText = footerText,
            showPageNumbers = showPageNumbers,
            showRuler = showRuler,
            createdAt = Timestamp(Date(createdAtMs)),
            updatedAt = Timestamp(Date(updatedAtMs))
        )
    }

    companion object {
        fun fromCloudDocument(
            doc: CloudDocument,
            pendingSync: Boolean = false,
            pendingCreate: Boolean = false,
            pendingDelete: Boolean = false,
            dirtyContent: Boolean = false,
            dirtyLayout: Boolean = false,
            dirtyMeta: Boolean = false,
            localVersion: Long = 0L,
            lastSyncedAtMs: Long = System.currentTimeMillis()
        ): CachedDocumentEntity {
            val now = System.currentTimeMillis()
            val cMs = doc.createdAt?.toDate()?.time ?: now
            val uMs = doc.updatedAt?.toDate()?.time ?: cMs
            return CachedDocumentEntity(
                id = doc.id,
                userId = doc.userId,
                title = doc.title,
                folder = doc.folder,
                starred = doc.starred,
                trashed = doc.trashed,
                blocksJson = DocumentBlockCodec.encodeBlocks(doc.blocks),
                plainTextPreview = doc.plainTextPreview,
                wordCount = doc.wordCount,
                pageSize = doc.pageSize.name,
                margins = doc.margins.name,
                orientation = doc.orientation.name,
                pageColor = doc.pageColor.name,
                headerText = doc.headerText,
                footerText = doc.footerText,
                showPageNumbers = doc.showPageNumbers,
                showRuler = doc.showRuler,
                createdAtMs = cMs,
                updatedAtMs = uMs,
                pendingSync = pendingSync,
                pendingCreate = pendingCreate,
                pendingDelete = pendingDelete,
                dirtyContent = dirtyContent,
                dirtyLayout = dirtyLayout,
                dirtyMeta = dirtyMeta,
                localVersion = localVersion,
                lastSyncedAtMs = lastSyncedAtMs
            )
        }
    }
}

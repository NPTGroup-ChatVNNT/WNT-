package com.example.ui.workspace

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.WordRepository
import com.example.model.CloudDocument
import com.example.model.DocumentBlock
import com.example.model.WordTemplate
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface WorkspaceUiState {
    data object Loading : WorkspaceUiState
    data class Success(val documents: List<CloudDocument>) : WorkspaceUiState
    data class Error(val message: String) : WorkspaceUiState
}

enum class WorkspaceFilter(val label: String, val folderName: String? = null) {
    ALL("Tất cả"),
    STARRED("Yêu thích"),
    WORK("Công việc", "Công việc"),
    STUDY("Học tập", "Học tập"),
    PERSONAL("Cá nhân", "Cá nhân"),
    TRASH("Thùng rác")
}

class WorkspaceViewModel(
    private val repository: WordRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow(WorkspaceFilter.ALL)
    val selectedFilter = _selectedFilter.asStateFlow()

    private val _selectedPreviewDocId = MutableStateFlow<String?>(null)
    val selectedPreviewDocId = _selectedPreviewDocId.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage = _actionMessage.asStateFlow()

    val isOnline: StateFlow<Boolean> = repository.observeIsOnline()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = repository.isOnlineNow()
        )

    val pendingSyncCount: StateFlow<Int> = repository.observePendingSyncCount(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = 0
        )

    init {
        viewModelScope.launch {
            var wasOnline = repository.isOnlineNow()
            repository.observeIsOnline()
                .distinctUntilChanged()
                .collect { online ->
                    val reconnected = !wasOnline && online
                    wasOnline = online
                    if (online) {
                        val synced = repository.syncPendingDocuments(currentUserId)
                        if (synced > 0 && reconnected) {
                            _actionMessage.value = "Đã kết nối mạng và đồng bộ $synced tài liệu lên đám mây"
                        }
                    }
                }
        }
    }

    fun triggerManualSync() {
        viewModelScope.launch {
            if (!repository.isOnlineNow()) {
                _actionMessage.value = "Đang ngoại tuyến. Thay đổi đã lưu an toàn trong bộ nhớ đệm."
                return@launch
            }
            val synced = repository.syncPendingDocuments(currentUserId)
            _actionMessage.value = if (synced > 0) {
                "Đã đồng bộ $synced tài liệu lên đám mây"
            } else {
                "Tất cả tài liệu đã được đồng bộ"
            }
        }
    }

    private val rawDocuments: StateFlow<WorkspaceUiState> = repository.observeDocuments(currentUserId)
        .map<List<CloudDocument>, WorkspaceUiState> { WorkspaceUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing documents", rootError)
            emit(WorkspaceUiState.Error(rootError.localizedMessage ?: "Không thể đồng bộ danh sách tài liệu"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = WorkspaceUiState.Loading
        )

    val filteredState: StateFlow<WorkspaceUiState> = combine(
        rawDocuments,
        _searchQuery,
        _selectedFilter
    ) { state, query, filter ->
        when (state) {
            is WorkspaceUiState.Success -> {
                val q = query.trim().lowercase()
                val filtered = state.documents.filter { doc ->
                    val matchesFilter = when (filter) {
                        WorkspaceFilter.ALL -> !doc.trashed
                        WorkspaceFilter.STARRED -> !doc.trashed && doc.starred
                        WorkspaceFilter.WORK -> !doc.trashed && doc.folder == "Công việc"
                        WorkspaceFilter.STUDY -> !doc.trashed && doc.folder == "Học tập"
                        WorkspaceFilter.PERSONAL -> !doc.trashed && doc.folder == "Cá nhân"
                        WorkspaceFilter.TRASH -> doc.trashed
                    }
                    val matchesQuery = q.isEmpty() ||
                        doc.title.lowercase().contains(q) ||
                        doc.plainTextPreview.lowercase().contains(q) ||
                        doc.folder.lowercase().contains(q)
                    matchesFilter && matchesQuery
                }
                WorkspaceUiState.Success(filtered)
            }
            else -> state
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = WorkspaceUiState.Loading
    )

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setFilter(filter: WorkspaceFilter) {
        _selectedFilter.value = filter
    }

    fun selectPreviewDoc(docId: String?) {
        _selectedPreviewDocId.value = docId
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun createFromTemplate(
        template: WordTemplate,
        customTitle: String? = null,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.createDocument(
                userId = currentUserId,
                title = customTitle?.takeIf { it.isNotBlank() } ?: template.defaultTitle,
                folder = template.defaultFolder,
                blocks = template.blocks,
                pageColor = template.pageColor,
                headerText = template.headerText,
                footerText = template.footerText
            )
            result.onSuccess { docId ->
                onCreated(docId)
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Không thể tạo tài liệu"
            }
        }
    }

    fun importDocument(
        title: String,
        blocks: List<DocumentBlock>,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.createDocument(
                userId = currentUserId,
                title = title,
                folder = "Chung",
                blocks = blocks
            )
            result.onSuccess { docId ->
                _actionMessage.value = "Đã nhập tài liệu thành công"
                onCreated(docId)
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Không thể nhập tệp"
            }
        }
    }

    fun duplicateDocument(doc: CloudDocument, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val result = repository.createDocument(
                userId = currentUserId,
                title = "${doc.title} (Bản sao)",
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
            result.onSuccess { newId ->
                _actionMessage.value = "Đã nhân bản tài liệu"
                onCreated(newId)
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Không thể nhân bản"
            }
        }
    }

    fun toggleStar(doc: CloudDocument) {
        viewModelScope.launch {
            repository.updateDocumentMeta(
                userId = currentUserId,
                docId = doc.id,
                title = doc.title,
                folder = doc.folder,
                starred = !doc.starred,
                trashed = doc.trashed
            ).onFailure {
                _actionMessage.value = it.localizedMessage ?: "Không thể cập nhật"
            }
        }
    }

    fun renameAndMove(doc: CloudDocument, newTitle: String, newFolder: String) {
        viewModelScope.launch {
            repository.updateDocumentMeta(
                userId = currentUserId,
                docId = doc.id,
                title = newTitle,
                folder = newFolder,
                starred = doc.starred,
                trashed = doc.trashed
            ).onSuccess {
                _actionMessage.value = "Đã cập nhật thông tin tài liệu"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Không thể đổi tên"
            }
        }
    }

    fun moveToTrash(doc: CloudDocument) {
        viewModelScope.launch {
            repository.updateDocumentMeta(
                userId = currentUserId,
                docId = doc.id,
                title = doc.title,
                folder = doc.folder,
                starred = doc.starred,
                trashed = true
            ).onSuccess {
                _actionMessage.value = "Đã chuyển vào Thùng rác"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Thao tác thất bại"
            }
        }
    }

    fun restoreFromTrash(doc: CloudDocument) {
        viewModelScope.launch {
            repository.updateDocumentMeta(
                userId = currentUserId,
                docId = doc.id,
                title = doc.title,
                folder = doc.folder,
                starred = doc.starred,
                trashed = false
            ).onSuccess {
                _actionMessage.value = "Đã khôi phục tài liệu"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Khôi phục thất bại"
            }
        }
    }

    fun deletePermanently(doc: CloudDocument) {
        viewModelScope.launch {
            repository.deleteDocumentPermanently(currentUserId, doc.id)
                .onSuccess {
                    _actionMessage.value = "Đã xóa vĩnh viễn"
                    if (_selectedPreviewDocId.value == doc.id) {
                        _selectedPreviewDocId.value = null
                    }
                }
                .onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Xóa thất bại"
                }
        }
    }

    private companion object {
        const val TAG = "WorkspaceVM"
    }
}

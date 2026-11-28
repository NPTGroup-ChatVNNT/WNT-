package com.example.ui.editor

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.NptAiDraftMode
import com.example.ai.NptAiService
import com.example.ai.NptSearchResult
import com.example.ai.SpellCheckResult
import com.example.ai.SpellIssue
import com.example.data.OfflinePendingSyncException
import com.example.data.WordRepository
import com.example.editor.RichTextEngine
import com.example.model.ActiveTextFormat
import com.example.model.BlockType
import com.example.model.CloudDocument
import com.example.model.DocFontFamily
import com.example.model.DocumentBlock
import com.example.model.DocumentComment
import com.example.model.DocumentRevision
import com.example.model.DocumentStats
import com.example.model.ListType
import com.example.model.PageColor
import com.example.model.PageMargins
import com.example.model.PageOrientation
import com.example.model.PageSize
import com.example.model.ParagraphStyleType
import com.example.model.TextAlignType
import com.example.model.TextSpan
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

enum class SyncStatus {
    SYNCED, SYNCING, DIRTY, OFFLINE_CACHED, ERROR
}

enum class RibbonTab(val label: String) {
    HOME("Trang đầu"),
    INSERT("Chèn"),
    LAYOUT("Bố cục"),
    REVIEW("Xem xét"),
    VIEW("Hiển thị"),
    NPT_AI("NPTAi ✨")
}

enum class TextCaseOption(val label: String) {
    UPPERCASE("CHỮ HOA"),
    LOWERCASE("chữ thường"),
    TITLE_CASE("Viết Hoa Đầu Từ"),
    SENTENCE_CASE("Viết hoa đầu câu")
}

data class EditorSnapshot(
    val title: String,
    val blocks: List<DocumentBlock>
)

data class EditorUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val document: CloudDocument? = null,
    val title: String = "Tài liệu mới",
    val blocks: List<DocumentBlock> = listOf(DocumentBlock()),
    val focusedBlockId: String? = null,
    val selectionStart: Int = 0,
    val selectionEnd: Int = 0,
    val selectionVersion: Int = 0,
    val activeFormat: ActiveTextFormat = ActiveTextFormat(),
    val formatPainter: ActiveTextFormat? = null,
    val syncStatus: SyncStatus = SyncStatus.SYNCED,
    val isOnline: Boolean = true,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val stats: DocumentStats = RichTextEngine.calculateStats(emptyList()),
    val zoomScale: Float = 1.0f,
    val readingMode: Boolean = false,
    val focusMode: Boolean = false,
    val showOutlinePane: Boolean = false,
    val findQuery: String = "",
    val replaceQuery: String = "",
    val matchCase: Boolean = false,
    val showFindBar: Boolean = false,
    val snackbarMessage: String? = null
)

class EditorViewModel(
    private val repository: WordRepository,
    private val currentUserId: String,
    private val docId: String,
    private val authorDisplayName: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private val nptAiService = NptAiService()
    private val _nptAiState = MutableStateFlow<NptAiUiState>(NptAiUiState.Idle)
    val nptAiState: StateFlow<NptAiUiState> = _nptAiState.asStateFlow()
    private var nptAiJob: Job? = null

    val commentsState: StateFlow<List<DocumentComment>> = repository.observeComments(currentUserId, docId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Comments stream error", firestoreError ?: error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val revisionsState: StateFlow<List<DocumentRevision>> = repository.observeRevisions(currentUserId, docId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Revisions stream error", firestoreError ?: error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val undoStack = ArrayDeque<EditorSnapshot>()
    private val redoStack = ArrayDeque<EditorSnapshot>()
    private val localSaveChannel = Channel<Pair<String, List<DocumentBlock>>>(Channel.CONFLATED)
    private var autoSaveJob: Job? = null
    private var hasPendingLocalEdits = false
    private var initializedFromServer = false

    init {
        startLocalCacheWriter()
        observeConnectivityChanges()
        observeRemoteDocument()
    }

    private fun startLocalCacheWriter() {
        viewModelScope.launch {
            for ((titleToSave, blocksToSave) in localSaveChannel) {
                repository.saveDocumentContentLocally(
                    userId = currentUserId,
                    docId = docId,
                    title = titleToSave,
                    blocks = blocksToSave
                )
            }
        }
    }

    private fun observeConnectivityChanges() {
        viewModelScope.launch {
            var wasOnline = repository.isOnlineNow()
            _uiState.value = _uiState.value.copy(isOnline = wasOnline)
            repository.observeIsOnline()
                .distinctUntilChanged()
                .collect { online ->
                    val becameOnline = !wasOnline && online
                    wasOnline = online
                    _uiState.value = _uiState.value.copy(isOnline = online)
                    if (online) {
                        if (hasPendingLocalEdits) {
                            persistContentToCloud()
                        } else if (becameOnline) {
                            val synced = repository.syncPendingDocuments(currentUserId)
                            if (synced > 0) {
                                _uiState.value = _uiState.value.copy(
                                    syncStatus = SyncStatus.SYNCED,
                                    snackbarMessage = "Đã khôi phục kết nối và đồng bộ lên đám mây"
                                )
                            }
                        }
                    } else if (hasPendingLocalEdits || _uiState.value.syncStatus == SyncStatus.DIRTY) {
                        _uiState.value = _uiState.value.copy(syncStatus = SyncStatus.OFFLINE_CACHED)
                    }
                }
        }
    }

    private fun observeRemoteDocument() {
        viewModelScope.launch {
            repository.observeDocument(currentUserId, docId)
                .map<CloudDocument?, Pair<CloudDocument?, String?>> { it to null }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing document $docId", rootError)
                    emit(null to (rootError.localizedMessage ?: "Không thể tải tài liệu"))
                }
                .collect { (remoteDoc, errorMsg) ->
                    if (errorMsg != null) {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            errorMessage = errorMsg,
                            syncStatus = SyncStatus.ERROR
                        )
                        return@collect
                    }
                    if (remoteDoc == null) {
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            errorMessage = "Tài liệu không tồn tại hoặc đã bị xóa."
                        )
                        return@collect
                    }

                    val current = _uiState.value
                    if (!initializedFromServer || !hasPendingLocalEdits) {
                        initializedFromServer = true
                        val firstParagraphId = current.focusedBlockId
                            ?: remoteDoc.blocks.firstOrNull { it.type == BlockType.PARAGRAPH }?.blockId
                        _uiState.value = current.copy(
                            isLoading = false,
                            errorMessage = null,
                            document = remoteDoc,
                            title = remoteDoc.title,
                            blocks = remoteDoc.blocks,
                            focusedBlockId = firstParagraphId,
                            stats = RichTextEngine.calculateStats(remoteDoc.blocks),
                            syncStatus = if (hasPendingLocalEdits) current.syncStatus else SyncStatus.SYNCED
                        )
                    } else {
                        // Keep local text edits, update document layout/metadata envelope
                        _uiState.value = current.copy(
                            isLoading = false,
                            document = remoteDoc
                        )
                    }
                }
        }
    }

    private fun pushUndoSnapshot() {
        val state = _uiState.value
        undoStack.addLast(EditorSnapshot(state.title, state.blocks))
        if (undoStack.size > 60) undoStack.removeFirst()
        redoStack.clear()
    }

    private fun applyBlocksChange(
        newBlocks: List<DocumentBlock>,
        newTitle: String = _uiState.value.title,
        recordUndo: Boolean = true,
        focusedId: String? = _uiState.value.focusedBlockId,
        selStart: Int = _uiState.value.selectionStart,
        selEnd: Int = _uiState.value.selectionEnd,
        bumpSelectionVersion: Boolean = false
    ) {
        if (recordUndo) pushUndoSnapshot()
        val safeBlocks = newBlocks.ifEmpty { listOf(DocumentBlock()) }
        hasPendingLocalEdits = true
        val nextSyncStatus = if (repository.isOnlineNow()) SyncStatus.DIRTY else SyncStatus.OFFLINE_CACHED
        _uiState.value = _uiState.value.copy(
            title = newTitle,
            blocks = safeBlocks,
            focusedBlockId = focusedId,
            selectionStart = selStart,
            selectionEnd = selEnd,
            selectionVersion = if (bumpSelectionVersion) _uiState.value.selectionVersion + 1 else _uiState.value.selectionVersion,
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(),
            stats = RichTextEngine.calculateStats(safeBlocks),
            syncStatus = nextSyncStatus
        )
        // Persist immediately into Room SQLite so edits survive connection loss or app exit
        localSaveChannel.trySend(newTitle to safeBlocks)
        scheduleAutoSave()
    }

    private fun scheduleAutoSave() {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(800L)
            persistContentToCloud()
        }
    }

    fun syncNow() {
        autoSaveJob?.cancel()
        val state = _uiState.value
        localSaveChannel.trySend(state.title to state.blocks)
        viewModelScope.launch {
            persistContentToCloud()
        }
    }

    private suspend fun persistContentToCloud() {
        val state = _uiState.value
        if (state.document == null) return
        if (!repository.isOnlineNow()) {
            _uiState.value = _uiState.value.copy(syncStatus = SyncStatus.OFFLINE_CACHED)
            return
        }
        _uiState.value = state.copy(syncStatus = SyncStatus.SYNCING)
        val result = repository.updateDocumentContent(
            userId = currentUserId,
            docId = docId,
            title = state.title,
            blocks = state.blocks
        )
        result.onSuccess {
            hasPendingLocalEdits = false
            _uiState.value = _uiState.value.copy(syncStatus = SyncStatus.SYNCED)
        }.onFailure { err ->
            if (err is OfflinePendingSyncException || !repository.isOnlineNow()) {
                _uiState.value = _uiState.value.copy(syncStatus = SyncStatus.OFFLINE_CACHED)
            } else {
                _uiState.value = _uiState.value.copy(
                    syncStatus = SyncStatus.ERROR,
                    snackbarMessage = err.localizedMessage ?: "Lỗi đồng bộ đám mây"
                )
            }
        }
    }

    fun updateTitle(newTitle: String) {
        applyBlocksChange(
            newBlocks = _uiState.value.blocks,
            newTitle = newTitle,
            recordUndo = false
        )
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        val current = _uiState.value
        redoStack.addLast(EditorSnapshot(current.title, current.blocks))
        val prev = undoStack.removeLast()
        hasPendingLocalEdits = true
        val nextSyncStatus = if (repository.isOnlineNow()) SyncStatus.DIRTY else SyncStatus.OFFLINE_CACHED
        _uiState.value = current.copy(
            title = prev.title,
            blocks = prev.blocks,
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(),
            stats = RichTextEngine.calculateStats(prev.blocks),
            syncStatus = nextSyncStatus
        )
        localSaveChannel.trySend(prev.title to prev.blocks)
        scheduleAutoSave()
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        val current = _uiState.value
        undoStack.addLast(EditorSnapshot(current.title, current.blocks))
        val next = redoStack.removeLast()
        hasPendingLocalEdits = true
        val nextSyncStatus = if (repository.isOnlineNow()) SyncStatus.DIRTY else SyncStatus.OFFLINE_CACHED
        _uiState.value = current.copy(
            title = next.title,
            blocks = next.blocks,
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(),
            stats = RichTextEngine.calculateStats(next.blocks),
            syncStatus = nextSyncStatus
        )
        localSaveChannel.trySend(next.title to next.blocks)
        scheduleAutoSave()
    }

    fun onBlockFocused(blockId: String, selStart: Int, selEnd: Int) {
        val block = _uiState.value.blocks.firstOrNull { it.blockId == blockId } ?: return
        val formatAtPos = RichTextEngine.formatAtCursor(block, selStart)
        val painter = _uiState.value.formatPainter
        if (painter != null && selStart != selEnd) {
            // Apply format painter automatically on selection!
            val updatedSpans = RichTextEngine.applyFormatToRange(
                textLength = block.text.length,
                existingSpans = block.spans,
                selStart = selStart,
                selEnd = selEnd
            ) { painter.toSpan(it.start, it.end) }
            val newBlocks = _uiState.value.blocks.map {
                if (it.blockId == blockId) it.copy(spans = updatedSpans) else it
            }
            _uiState.value = _uiState.value.copy(formatPainter = null, snackbarMessage = "Đã áp dụng định dạng sao chép")
            applyBlocksChange(newBlocks, focusedId = blockId, selStart = selStart, selEnd = selEnd)
        } else {
            _uiState.value = _uiState.value.copy(
                focusedBlockId = blockId,
                selectionStart = selStart,
                selectionEnd = selEnd,
                activeFormat = formatAtPos
            )
        }
    }

    fun onBlockTextChanged(blockId: String, newText: String, selStart: Int, selEnd: Int) {
        val state = _uiState.value
        val target = state.blocks.firstOrNull { it.blockId == blockId } ?: return
        val newSpans = RichTextEngine.updateSpansForTextEdit(
            oldText = target.text,
            newText = newText,
            oldSpans = target.spans,
            activeFormat = state.activeFormat
        )
        val newBlocks = state.blocks.map {
            if (it.blockId == blockId) it.copy(text = newText, spans = newSpans) else it
        }
        applyBlocksChange(
            newBlocks = newBlocks,
            recordUndo = newText.length != target.text.length && (newText.endsWith(" ") || newText.isEmpty()),
            focusedId = blockId,
            selStart = selStart,
            selEnd = selEnd
        )
    }

    fun splitBlockOnEnter(blockId: String, cursorPos: Int) {
        val state = _uiState.value
        val idx = state.blocks.indexOfFirst { it.blockId == blockId }
        if (idx < 0) return
        val block = state.blocks[idx]

        // If empty list item, convert back to normal paragraph like Word
        if (block.listType != ListType.NONE && block.text.isBlank()) {
            val updated = block.copy(listType = ListType.NONE, checked = false)
            val newBlocks = state.blocks.toMutableList().apply { set(idx, updated) }
            applyBlocksChange(newBlocks, focusedId = block.blockId, selStart = 0, selEnd = 0)
            return
        }

        val (left, right) = RichTextEngine.splitParagraphAt(block, cursorPos)
        val newBlocks = state.blocks.toMutableList().apply {
            set(idx, left)
            add(idx + 1, right)
        }
        applyBlocksChange(newBlocks, focusedId = right.blockId, selStart = 0, selEnd = 0)
    }

    fun mergeWithPreviousOnBackspace(blockId: String) {
        val state = _uiState.value
        val idx = state.blocks.indexOfFirst { it.blockId == blockId }
        if (idx <= 0) return
        val current = state.blocks[idx]
        if (current.listType != ListType.NONE) {
            val cleared = current.copy(listType = ListType.NONE, checked = false)
            val newBlocks = state.blocks.toMutableList().apply { set(idx, cleared) }
            applyBlocksChange(newBlocks, focusedId = current.blockId, selStart = 0, selEnd = 0)
            return
        }
        val prev = state.blocks[idx - 1]
        if (prev.type != BlockType.PARAGRAPH) return
        val cursorTarget = prev.text.length
        val merged = RichTextEngine.mergeParagraphs(prev, current)
        val newBlocks = state.blocks.toMutableList().apply {
            set(idx - 1, merged)
            removeAt(idx)
        }
        applyBlocksChange(newBlocks, focusedId = merged.blockId, selStart = cursorTarget, selEnd = cursorTarget)
    }

    fun toggleChecklistItem(blockId: String) {
        val newBlocks = _uiState.value.blocks.map {
            if (it.blockId == blockId) it.copy(checked = !it.checked) else it
        }
        applyBlocksChange(newBlocks)
    }

    // --- Inline Span Formatting ---
    private fun applySpanFormatting(
        toggleActive: (ActiveTextFormat) -> ActiveTextFormat,
        transformSpan: (TextSpan, ActiveTextFormat) -> TextSpan
    ) {
        val state = _uiState.value
        val newActive = toggleActive(state.activeFormat)
        val blockId = state.focusedBlockId
        val target = state.blocks.firstOrNull { it.blockId == blockId && it.type == BlockType.PARAGRAPH }

        if (target != null && state.selectionStart != state.selectionEnd) {
            val updatedSpans = RichTextEngine.applyFormatToRange(
                textLength = target.text.length,
                existingSpans = target.spans,
                selStart = state.selectionStart,
                selEnd = state.selectionEnd
            ) { span -> transformSpan(span, newActive) }
            val newBlocks = state.blocks.map {
                if (it.blockId == blockId) it.copy(spans = updatedSpans) else it
            }
            _uiState.value = _uiState.value.copy(activeFormat = newActive)
            applyBlocksChange(newBlocks)
        } else {
            _uiState.value = state.copy(activeFormat = newActive)
        }
    }

    fun toggleBold() = applySpanFormatting(
        toggleActive = { it.copy(bold = !it.bold) },
        transformSpan = { sp, active -> sp.copy(bold = active.bold) }
    )

    fun toggleItalic() = applySpanFormatting(
        toggleActive = { it.copy(italic = !it.italic) },
        transformSpan = { sp, active -> sp.copy(italic = active.italic) }
    )

    fun toggleUnderline() = applySpanFormatting(
        toggleActive = { it.copy(underline = !it.underline) },
        transformSpan = { sp, active -> sp.copy(underline = active.underline) }
    )

    fun toggleStrikethrough() = applySpanFormatting(
        toggleActive = { it.copy(strikethrough = !it.strikethrough) },
        transformSpan = { sp, active -> sp.copy(strikethrough = active.strikethrough) }
    )

    fun toggleSuperscript() = applySpanFormatting(
        toggleActive = { it.copy(superscript = !it.superscript, subscript = false) },
        transformSpan = { sp, active -> sp.copy(superscript = active.superscript, subscript = false) }
    )

    fun toggleSubscript() = applySpanFormatting(
        toggleActive = { it.copy(subscript = !it.subscript, superscript = false) },
        transformSpan = { sp, active -> sp.copy(subscript = active.subscript, superscript = false) }
    )

    fun setFontFamily(family: DocFontFamily) = applySpanFormatting(
        toggleActive = { it.copy(fontFamily = family) },
        transformSpan = { sp, active -> sp.copy(fontFamily = active.fontFamily) }
    )

    fun setFontSize(sizeSp: Int) {
        val clamped = sizeSp.coerceIn(8, 72)
        applySpanFormatting(
            toggleActive = { it.copy(fontSizeSp = clamped) },
            transformSpan = { sp, _ -> sp.copy(fontSizeSp = clamped) }
        )
    }

    fun increaseFontSize() = setFontSize(_uiState.value.activeFormat.fontSizeSp + 2)
    fun decreaseFontSize() = setFontSize(_uiState.value.activeFormat.fontSizeSp - 2)

    fun setTextColor(hex: String) = applySpanFormatting(
        toggleActive = { it.copy(colorHex = hex) },
        transformSpan = { sp, _ -> sp.copy(colorHex = hex) }
    )

    fun setHighlightColor(hex: String) = applySpanFormatting(
        toggleActive = { it.copy(highlightHex = hex) },
        transformSpan = { sp, _ -> sp.copy(highlightHex = hex) }
    )

    fun clearFormatting() {
        val state = _uiState.value
        val blockId = state.focusedBlockId ?: return
        val target = state.blocks.firstOrNull { it.blockId == blockId } ?: return
        val newSpans = if (state.selectionStart != state.selectionEnd) {
            RichTextEngine.applyFormatToRange(
                textLength = target.text.length,
                existingSpans = target.spans,
                selStart = state.selectionStart,
                selEnd = state.selectionEnd
            ) { TextSpan(start = it.start, end = it.end) }
        } else {
            emptyList()
        }
        val newBlocks = state.blocks.map {
            if (it.blockId == blockId) it.copy(style = ParagraphStyleType.NORMAL, spans = newSpans) else it
        }
        _uiState.value = state.copy(activeFormat = ActiveTextFormat())
        applyBlocksChange(newBlocks)
    }

    fun toggleFormatPainter() {
        val state = _uiState.value
        _uiState.value = if (state.formatPainter == null) {
            state.copy(
                formatPainter = state.activeFormat,
                snackbarMessage = "Chế độ Sao chép định dạng bật: hãy bôi đen đoạn văn bản đích"
            )
        } else {
            state.copy(formatPainter = null)
        }
    }

    fun selectAllInFocusedBlock() {
        val state = _uiState.value
        val target = state.blocks.firstOrNull { it.blockId == state.focusedBlockId && it.type == BlockType.PARAGRAPH }
            ?: state.blocks.firstOrNull { it.type == BlockType.PARAGRAPH }
            ?: return
        _uiState.value = state.copy(
            focusedBlockId = target.blockId,
            selectionStart = 0,
            selectionEnd = target.text.length,
            selectionVersion = state.selectionVersion + 1
        )
    }

    fun getSelectedOrFocusedText(): String {
        val state = _uiState.value
        val target = state.blocks.firstOrNull { it.blockId == state.focusedBlockId && it.type == BlockType.PARAGRAPH }
            ?: state.blocks.firstOrNull { it.type == BlockType.PARAGRAPH }
            ?: return ""
        val s = min(state.selectionStart, state.selectionEnd).coerceIn(0, target.text.length)
        val e = max(state.selectionStart, state.selectionEnd).coerceIn(0, target.text.length)
        return if (e > s) target.text.substring(s, e) else target.text
    }

    fun cutSelectedOrFocusedText(): String? {
        val state = _uiState.value
        val target = state.blocks.firstOrNull { it.blockId == state.focusedBlockId && it.type == BlockType.PARAGRAPH }
            ?: return null
        val s = min(state.selectionStart, state.selectionEnd).coerceIn(0, target.text.length)
        val e = max(state.selectionStart, state.selectionEnd).coerceIn(0, target.text.length)
        val cutRangeStart = if (e > s) s else 0
        val cutRangeEnd = if (e > s) e else target.text.length
        if (cutRangeEnd <= cutRangeStart) return null
        val cutText = target.text.substring(cutRangeStart, cutRangeEnd)
        val newText = target.text.removeRange(cutRangeStart, cutRangeEnd)
        val newSpans = RichTextEngine.updateSpansForTextEdit(target.text, newText, target.spans, ActiveTextFormat())
        val newBlocks = state.blocks.map {
            if (it.blockId == target.blockId) it.copy(text = newText, spans = newSpans) else it
        }
        applyBlocksChange(
            newBlocks = newBlocks,
            focusedId = target.blockId,
            selStart = cutRangeStart,
            selEnd = cutRangeStart,
            bumpSelectionVersion = true
        )
        return cutText
    }

    fun changeTextCase(option: TextCaseOption) {
        val state = _uiState.value
        val target = state.blocks.firstOrNull { it.blockId == state.focusedBlockId && it.type == BlockType.PARAGRAPH }
            ?: state.blocks.firstOrNull { it.type == BlockType.PARAGRAPH }
            ?: return
        if (target.text.isEmpty()) return
        val s = min(state.selectionStart, state.selectionEnd).coerceIn(0, target.text.length)
        val e = max(state.selectionStart, state.selectionEnd).coerceIn(0, target.text.length)
        val rangeStart = if (e > s) s else 0
        val rangeEnd = if (e > s) e else target.text.length

        val snippet = target.text.substring(rangeStart, rangeEnd)
        val locale = Locale.getDefault()
        val transformed = when (option) {
            TextCaseOption.UPPERCASE -> snippet.uppercase(locale)
            TextCaseOption.LOWERCASE -> snippet.lowercase(locale)
            TextCaseOption.TITLE_CASE -> snippet.lowercase(locale).split(" ").joinToString(" ") { word ->
                word.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase(locale) else ch.toString() }
            }
            TextCaseOption.SENTENCE_CASE -> {
                val lower = snippet.lowercase(locale)
                lower.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase(locale) else ch.toString() }
            }
        }
        val newText = target.text.replaceRange(rangeStart, rangeEnd, transformed)
        val newSpans = RichTextEngine.updateSpansForTextEdit(target.text, newText, target.spans, state.activeFormat)
        val newBlocks = state.blocks.map {
            if (it.blockId == target.blockId) it.copy(text = newText, spans = newSpans) else it
        }
        applyBlocksChange(
            newBlocks = newBlocks,
            focusedId = target.blockId,
            selStart = rangeStart,
            selEnd = rangeStart + transformed.length,
            bumpSelectionVersion = true
        )
    }

    // --- Paragraph Formatting ---
    private fun updateFocusedParagraph(transform: (DocumentBlock) -> DocumentBlock) {
        val state = _uiState.value
        val targetId = state.focusedBlockId
            ?: state.blocks.firstOrNull { it.type == BlockType.PARAGRAPH }?.blockId
            ?: return
        val newBlocks = state.blocks.map {
            if (it.blockId == targetId && it.type == BlockType.PARAGRAPH) transform(it) else it
        }
        applyBlocksChange(newBlocks)
    }

    fun setParagraphStyle(style: ParagraphStyleType) = updateFocusedParagraph { block ->
        block.copy(style = style)
    }

    fun setAlignment(alignment: TextAlignType) = updateFocusedParagraph { block ->
        block.copy(alignment = alignment)
    }

    fun setLineSpacing(spacing: Float) = updateFocusedParagraph { block ->
        block.copy(lineSpacing = spacing.coerceIn(1.0f, 2.5f))
    }

    fun changeIndent(delta: Int) = updateFocusedParagraph { block ->
        block.copy(indentLevel = (block.indentLevel + delta).coerceIn(0, 6))
    }

    fun toggleList(listType: ListType) = updateFocusedParagraph { block ->
        val next = if (block.listType == listType) ListType.NONE else listType
        block.copy(listType = next)
    }

    // --- Insert Elements ---
    private fun insertBlockAfterFocused(newBlock: DocumentBlock) {
        val state = _uiState.value
        val idx = state.blocks.indexOfFirst { it.blockId == state.focusedBlockId }
        val insertAt = if (idx >= 0) idx + 1 else state.blocks.size
        val mutable = state.blocks.toMutableList()
        mutable.add(insertAt, newBlock)
        if (newBlock.type != BlockType.PARAGRAPH) {
            mutable.add(insertAt + 1, DocumentBlock())
        }
        val focusTarget = if (newBlock.type == BlockType.PARAGRAPH) newBlock.blockId else mutable[insertAt + 1].blockId
        applyBlocksChange(mutable, focusedId = focusTarget, selStart = 0, selEnd = 0)
    }

    fun insertTable(rows: Int, cols: Int) {
        val r = rows.coerceIn(1, 15)
        val c = cols.coerceIn(1, 8)
        val data = List(r) { rIdx ->
            List(c) { cIdx -> if (rIdx == 0) "Cột ${cIdx + 1}" else "" }
        }
        insertBlockAfterFocused(
            DocumentBlock(
                type = BlockType.TABLE,
                tableRows = data,
                tableHeaderRow = true
            )
        )
    }

    fun updateTableCell(blockId: String, rowIdx: Int, colIdx: Int, value: String) {
        val newBlocks = _uiState.value.blocks.map { block ->
            if (block.blockId == blockId && block.type == BlockType.TABLE) {
                val updatedRows = block.tableRows.mapIndexed { r, row ->
                    if (r == rowIdx) row.mapIndexed { c, cell -> if (c == colIdx) value else cell }
                    else row
                }
                block.copy(tableRows = updatedRows)
            } else block
        }
        applyBlocksChange(newBlocks, recordUndo = false)
    }

    fun addTableRow(blockId: String) {
        val newBlocks = _uiState.value.blocks.map { block ->
            if (block.blockId == blockId && block.type == BlockType.TABLE) {
                val cols = block.tableRows.firstOrNull()?.size ?: 2
                block.copy(tableRows = block.tableRows + listOf(List(cols) { "" }))
            } else block
        }
        applyBlocksChange(newBlocks)
    }

    fun addTableColumn(blockId: String) {
        val newBlocks = _uiState.value.blocks.map { block ->
            if (block.blockId == blockId && block.type == BlockType.TABLE) {
                val updated = block.tableRows.mapIndexed { r, row ->
                    if (r == 0) row + "Cột ${row.size + 1}" else row + ""
                }
                block.copy(tableRows = updated)
            } else block
        }
        applyBlocksChange(newBlocks)
    }

    fun removeTableRow(blockId: String) {
        val newBlocks = _uiState.value.blocks.map { block ->
            if (block.blockId == blockId && block.type == BlockType.TABLE && block.tableRows.size > 1) {
                block.copy(tableRows = block.tableRows.dropLast(1))
            } else block
        }
        applyBlocksChange(newBlocks)
    }

    fun insertImage(base64: String, caption: String = "") {
        insertBlockAfterFocused(
            DocumentBlock(
                type = BlockType.IMAGE,
                alignment = TextAlignType.CENTER,
                imageDataBase64 = base64,
                imageCaption = caption,
                imageWidthFraction = 0.85f
            )
        )
    }

    fun updateImageConfig(blockId: String, widthFraction: Float, alignment: TextAlignType, caption: String) {
        val newBlocks = _uiState.value.blocks.map {
            if (it.blockId == blockId) {
                it.copy(imageWidthFraction = widthFraction, alignment = alignment, imageCaption = caption)
            } else it
        }
        applyBlocksChange(newBlocks)
    }

    fun insertDivider() = insertBlockAfterFocused(DocumentBlock(type = BlockType.DIVIDER))
    fun insertPageBreak() = insertBlockAfterFocused(DocumentBlock(type = BlockType.PAGE_BREAK))

    fun insertCalloutQuoteBlock() {
        insertBlockAfterFocused(
            DocumentBlock(
                style = ParagraphStyleType.QUOTE,
                text = "Ghi chú nổi bật..."
            )
        )
    }

    fun insertChecklistBlock() {
        insertBlockAfterFocused(
            DocumentBlock(
                listType = ListType.CHECKLIST,
                checked = false,
                text = "Việc cần làm..."
            )
        )
    }

    fun insertTableOfContents() {
        val state = _uiState.value
        val headings = state.blocks.filter {
            it.type == BlockType.PARAGRAPH &&
                it.text.isNotBlank() &&
                it.style in listOf(
                    ParagraphStyleType.TITLE,
                    ParagraphStyleType.HEADING_1,
                    ParagraphStyleType.HEADING_2,
                    ParagraphStyleType.HEADING_3,
                    ParagraphStyleType.HEADING_4
                )
        }
        if (headings.isEmpty()) {
            _uiState.value = state.copy(
                snackbarMessage = "Hãy đặt kiểu Tiêu đề 1–4 cho các mục trước khi tạo Mục lục tự động."
            )
            return
        }
        val tocBlocks = mutableListOf(
            DocumentBlock(
                style = ParagraphStyleType.HEADING_2,
                text = "MỤC LỤC"
            )
        )
        headings.forEachIndexed { idx, h ->
            val indent = when (h.style) {
                ParagraphStyleType.HEADING_2 -> 1
                ParagraphStyleType.HEADING_3 -> 2
                ParagraphStyleType.HEADING_4 -> 3
                else -> 0
            }
            tocBlocks.add(
                DocumentBlock(
                    indentLevel = indent,
                    text = "${idx + 1}. ${h.text.trim()}"
                )
            )
        }
        tocBlocks.add(DocumentBlock(type = BlockType.DIVIDER))

        val mutable = state.blocks.toMutableList()
        val insertIdx = state.blocks.indexOfFirst { it.blockId == state.focusedBlockId }.let {
            if (it >= 0) it + 1 else 0
        }
        mutable.addAll(insertIdx, tocBlocks)
        applyBlocksChange(
            newBlocks = mutable,
            focusedId = tocBlocks.first().blockId,
            selStart = 0,
            selEnd = 0,
            bumpSelectionVersion = true
        )
        _uiState.value = _uiState.value.copy(snackbarMessage = "Đã chèn Mục lục gồm ${headings.size} đề mục")
    }

    fun moveFocusedBlock(delta: Int) {
        val state = _uiState.value
        val idx = state.blocks.indexOfFirst { it.blockId == state.focusedBlockId }
        if (idx < 0) return
        val targetIdx = idx + delta
        if (targetIdx !in state.blocks.indices) return
        val mutable = state.blocks.toMutableList()
        val item = mutable.removeAt(idx)
        mutable.add(targetIdx, item)
        applyBlocksChange(mutable, focusedId = item.blockId, bumpSelectionVersion = true)
    }

    fun duplicateFocusedBlock() {
        val state = _uiState.value
        val idx = state.blocks.indexOfFirst { it.blockId == state.focusedBlockId }
        if (idx < 0) return
        val original = state.blocks[idx]
        val clone = original.copy(blockId = java.util.UUID.randomUUID().toString().take(12))
        val mutable = state.blocks.toMutableList()
        mutable.add(idx + 1, clone)
        applyBlocksChange(
            newBlocks = mutable,
            focusedId = clone.blockId,
            selStart = clone.text.length,
            selEnd = clone.text.length,
            bumpSelectionVersion = true
        )
    }

    fun deleteFocusedBlock() {
        val state = _uiState.value
        val targetId = state.focusedBlockId ?: return
        if (state.blocks.size <= 1) {
            val cleared = listOf(DocumentBlock())
            applyBlocksChange(
                newBlocks = cleared,
                focusedId = cleared.first().blockId,
                selStart = 0,
                selEnd = 0,
                bumpSelectionVersion = true
            )
            return
        }
        deleteBlock(targetId)
    }

    fun insertTextAtCursor(snippet: String, linkUrl: String = "") {
        val state = _uiState.value
        val targetId = state.focusedBlockId
            ?: state.blocks.firstOrNull { it.type == BlockType.PARAGRAPH }?.blockId
        val target = state.blocks.firstOrNull { it.blockId == targetId }
        if (target == null) {
            insertBlockAfterFocused(
                DocumentBlock(
                    text = snippet,
                    spans = if (linkUrl.isNotBlank()) listOf(TextSpan(0, snippet.length, underline = true, colorHex = "#1B56DB", linkUrl = linkUrl)) else emptyList()
                )
            )
            return
        }
        val pos = min(state.selectionStart, state.selectionEnd).coerceIn(0, target.text.length)
        val endPos = max(state.selectionStart, state.selectionEnd).coerceIn(0, target.text.length)
        val newText = target.text.substring(0, pos) + snippet + target.text.substring(endPos)
        val baseSpans = RichTextEngine.updateSpansForTextEdit(target.text, newText, target.spans, state.activeFormat)
        val finalSpans = if (linkUrl.isNotBlank()) {
            RichTextEngine.normalizeSpans(
                baseSpans + TextSpan(pos, pos + snippet.length, underline = true, colorHex = "#1B56DB", linkUrl = linkUrl),
                newText.length
            )
        } else baseSpans

        val newBlocks = state.blocks.map {
            if (it.blockId == target.blockId) it.copy(text = newText, spans = finalSpans) else it
        }
        val nextCursor = pos + snippet.length
        applyBlocksChange(
            newBlocks = newBlocks,
            focusedId = target.blockId,
            selStart = nextCursor,
            selEnd = nextCursor,
            bumpSelectionVersion = true
        )
    }

    fun insertCurrentDateTime() {
        val formatted = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
        insertTextAtCursor(formatted)
    }

    fun deleteBlock(blockId: String) {
        val state = _uiState.value
        if (state.blocks.size <= 1) return
        val newBlocks = state.blocks.filterNot { it.blockId == blockId }
        applyBlocksChange(
            newBlocks = newBlocks,
            focusedId = newBlocks.firstOrNull { it.type == BlockType.PARAGRAPH }?.blockId,
            bumpSelectionVersion = true
        )
    }

    // --- Find & Replace ---
    fun toggleFindBar(show: Boolean? = null) {
        val current = _uiState.value
        _uiState.value = current.copy(showFindBar = show ?: !current.showFindBar)
    }

    fun updateFindParams(find: String, replace: String, matchCase: Boolean) {
        _uiState.value = _uiState.value.copy(
            findQuery = find,
            replaceQuery = replace,
            matchCase = matchCase
        )
    }

    fun replaceNext() {
        val state = _uiState.value
        if (state.findQuery.isEmpty()) return
        for (block in state.blocks) {
            if (block.type != BlockType.PARAGRAPH) continue
            val idx = block.text.indexOf(state.findQuery, ignoreCase = !state.matchCase)
            if (idx >= 0) {
                val newText = block.text.replaceRange(idx, idx + state.findQuery.length, state.replaceQuery)
                val newSpans = RichTextEngine.updateSpansForTextEdit(block.text, newText, block.spans, ActiveTextFormat())
                val newBlocks = state.blocks.map {
                    if (it.blockId == block.blockId) it.copy(text = newText, spans = newSpans) else it
                }
                applyBlocksChange(newBlocks)
                return
            }
        }
        _uiState.value = state.copy(snackbarMessage = "Không tìm thấy kết quả phù hợp")
    }

    fun replaceAll() {
        val state = _uiState.value
        if (state.findQuery.isEmpty()) return
        var count = 0
        val newBlocks = state.blocks.map { block ->
            if (block.type != BlockType.PARAGRAPH) block
            else {
                var text = block.text
                var spans = block.spans
                var searchFrom = 0
                while (true) {
                    val idx = text.indexOf(state.findQuery, startIndex = searchFrom, ignoreCase = !state.matchCase)
                    if (idx < 0) break
                    val nextText = text.replaceRange(idx, idx + state.findQuery.length, state.replaceQuery)
                    spans = RichTextEngine.updateSpansForTextEdit(text, nextText, spans, ActiveTextFormat())
                    text = nextText
                    searchFrom = idx + state.replaceQuery.length
                    count++
                }
                block.copy(text = text, spans = spans)
            }
        }
        if (count > 0) {
            applyBlocksChange(newBlocks)
            _uiState.value = _uiState.value.copy(snackbarMessage = "Đã thay thế $count kết quả")
        } else {
            _uiState.value = state.copy(snackbarMessage = "Không tìm thấy kết quả nào")
        }
    }

    // --- Layout & View ---
    fun updateLayout(
        pageSize: PageSize? = null,
        margins: PageMargins? = null,
        orientation: PageOrientation? = null,
        pageColor: PageColor? = null,
        headerText: String? = null,
        footerText: String? = null,
        showPageNumbers: Boolean? = null,
        showRuler: Boolean? = null
    ) {
        val doc = _uiState.value.document ?: return
        val nextSize = pageSize ?: doc.pageSize
        val nextMargins = margins ?: doc.margins
        val nextOrient = orientation ?: doc.orientation
        val nextColor = pageColor ?: doc.pageColor
        val nextHeader = headerText ?: doc.headerText
        val nextFooter = footerText ?: doc.footerText
        val nextPageNums = showPageNumbers ?: doc.showPageNumbers
        val nextRuler = showRuler ?: doc.showRuler

        _uiState.value = _uiState.value.copy(
            document = doc.copy(
                pageSize = nextSize,
                margins = nextMargins,
                orientation = nextOrient,
                pageColor = nextColor,
                headerText = nextHeader,
                footerText = nextFooter,
                showPageNumbers = nextPageNums,
                showRuler = nextRuler
            )
        )
        viewModelScope.launch {
            repository.updateDocumentLayout(
                userId = currentUserId,
                docId = docId,
                pageSize = nextSize,
                margins = nextMargins,
                orientation = nextOrient,
                pageColor = nextColor,
                headerText = nextHeader,
                footerText = nextFooter,
                showPageNumbers = nextPageNums,
                showRuler = nextRuler
            ).onFailure {
                _uiState.value = _uiState.value.copy(snackbarMessage = it.localizedMessage ?: "Lỗi cập nhật bố cục")
            }
        }
    }

    fun togglePageOrientation() {
        val current = _uiState.value.document?.orientation ?: PageOrientation.PORTRAIT
        val next = if (current == PageOrientation.PORTRAIT) {
            PageOrientation.LANDSCAPE
        } else {
            PageOrientation.PORTRAIT
        }
        updateLayout(orientation = next)
        _uiState.value = _uiState.value.copy(
            snackbarMessage = if (next == PageOrientation.LANDSCAPE) {
                "Đã chuyển sang trang ngang (${_uiState.value.document?.pageSize?.name ?: "A4"} Ngang)"
            } else {
                "Đã chuyển về trang dọc (${_uiState.value.document?.pageSize?.name ?: "A4"} Dọc)"
            }
        )
    }

    fun setZoomScale(scale: Float) {
        _uiState.value = _uiState.value.copy(zoomScale = scale.coerceIn(0.75f, 1.45f))
    }

    fun toggleReadingMode() {
        _uiState.value = _uiState.value.copy(readingMode = !_uiState.value.readingMode)
    }

    fun toggleFocusMode() {
        _uiState.value = _uiState.value.copy(focusMode = !_uiState.value.focusMode)
    }

    fun toggleOutlinePane() {
        _uiState.value = _uiState.value.copy(showOutlinePane = !_uiState.value.showOutlinePane)
    }

    fun focusBlock(blockId: String) {
        _uiState.value = _uiState.value.copy(focusedBlockId = blockId, selectionStart = 0, selectionEnd = 0)
    }

    // --- Comments & Revisions ---
    fun addComment(content: String) {
        viewModelScope.launch {
            repository.addComment(currentUserId, docId, authorDisplayName, content)
                .onSuccess { _uiState.value = _uiState.value.copy(snackbarMessage = "Đã thêm nhận xét") }
                .onFailure { _uiState.value = _uiState.value.copy(snackbarMessage = it.localizedMessage ?: "Lỗi thêm nhận xét") }
        }
    }

    fun toggleCommentResolved(comment: DocumentComment) {
        viewModelScope.launch {
            repository.toggleCommentResolved(currentUserId, docId, comment.id, !comment.resolved)
        }
    }

    fun deleteComment(commentId: String) {
        viewModelScope.launch {
            repository.deleteComment(currentUserId, docId, commentId)
        }
    }

    fun saveVersionSnapshot(label: String) {
        val state = _uiState.value
        viewModelScope.launch {
            repository.saveRevision(currentUserId, docId, label, state.blocks)
                .onSuccess { _uiState.value = _uiState.value.copy(snackbarMessage = "Đã lưu phiên bản \"$label\"") }
                .onFailure { _uiState.value = _uiState.value.copy(snackbarMessage = it.localizedMessage ?: "Lỗi lưu phiên bản") }
        }
    }

    fun restoreRevision(revision: DocumentRevision) {
        applyBlocksChange(revision.blocks)
        _uiState.value = _uiState.value.copy(snackbarMessage = "Đã khôi phục phiên bản \"${revision.label}\"")
    }

    fun clearSnackbar() {
        _uiState.value = _uiState.value.copy(snackbarMessage = null)
    }

    // --- NPTAi Integration ---
    private fun buildDocumentPlainText(): String {
        return _uiState.value.blocks
            .filter { it.type == BlockType.PARAGRAPH && it.text.isNotBlank() }
            .joinToString("\n\n") { it.text }
    }

    fun resetNptAiState() {
        nptAiJob?.cancel()
        _nptAiState.value = NptAiUiState.Idle
    }

    fun runNptAiDraft(mode: NptAiDraftMode, prompt: String, tone: String) {
        nptAiJob?.cancel()
        nptAiJob = viewModelScope.launch {
            _nptAiState.value = NptAiUiState.Loading
            try {
                var finalText = ""
                nptAiService.streamDraft(
                    mode = mode,
                    userPrompt = prompt,
                    documentContext = buildDocumentPlainText(),
                    tone = tone
                ).collect { streamed ->
                    finalText = streamed
                    _nptAiState.value = NptAiUiState.StreamingDraft(streamed)
                }
                if (finalText.isBlank()) {
                    _nptAiState.value = NptAiUiState.Error("NPTAi không trả về nội dung nào. Vui lòng thử lại.")
                } else {
                    _nptAiState.value = NptAiUiState.DraftReady(finalText.trim())
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "NPTAi draft timed out", e)
                _nptAiState.value = NptAiUiState.Error("NPTAi phản hồi quá lâu (60 giây). Vui lòng thử lại.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "NPTAi draft failed", e)
                _nptAiState.value = NptAiUiState.Error(
                    e.localizedMessage ?: "Không thể kết nối NPTAi. Vui lòng thử lại."
                )
            }
        }
    }

    fun insertAiDraftIntoDocument(generatedText: String) {
        val paragraphs = generatedText
            .split(Regex("\\r?\\n\\s*\\r?\\n|\\r?\\n"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (paragraphs.isEmpty()) return

        val state = _uiState.value
        val activeFmt = state.activeFormat
        val newBlocksToInsert = paragraphs.map { line ->
            val spans = if (activeFmt != ActiveTextFormat()) {
                listOf(activeFmt.toSpan(0, line.length))
            } else {
                emptyList()
            }
            DocumentBlock(text = line, spans = spans)
        }

        val currentBlocks = state.blocks.toMutableList()
        val focusedIdx = currentBlocks.indexOfFirst { it.blockId == state.focusedBlockId }
        val updatedBlocks = if (currentBlocks.size == 1 &&
            currentBlocks.first().type == BlockType.PARAGRAPH &&
            currentBlocks.first().text.isBlank()
        ) {
            newBlocksToInsert
        } else {
            val insertAt = if (focusedIdx >= 0) focusedIdx + 1 else currentBlocks.size
            currentBlocks.addAll(insertAt, newBlocksToInsert)
            currentBlocks
        }

        val lastInserted = newBlocksToInsert.last()
        applyBlocksChange(
            newBlocks = updatedBlocks,
            focusedId = lastInserted.blockId,
            selStart = lastInserted.text.length,
            selEnd = lastInserted.text.length
        )
        _uiState.value = _uiState.value.copy(snackbarMessage = "NPTAi đã chèn ${newBlocksToInsert.size} đoạn vào tài liệu")
    }

    fun runNptAiSpellCheck() {
        nptAiJob?.cancel()
        nptAiJob = viewModelScope.launch {
            _nptAiState.value = NptAiUiState.Loading
            try {
                val result = nptAiService.checkSpellingAndGrammar(_uiState.value.blocks)
                _nptAiState.value = NptAiUiState.SpellChecked(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "NPTAi spell check error", e)
                _nptAiState.value = NptAiUiState.Error(
                    e.localizedMessage ?: "Lỗi kiểm tra chính tả với NPTAi. Vui lòng thử lại."
                )
            }
        }
    }

    fun applySingleSpellFix(issue: SpellIssue) {
        val state = _uiState.value
        val targetBlock = state.blocks.getOrNull(issue.blockIndex) ?: return
        if (targetBlock.type != BlockType.PARAGRAPH) return

        val matchIdx = targetBlock.text.indexOf(issue.original)
        if (matchIdx < 0) {
            _uiState.value = state.copy(snackbarMessage = "Không tìm thấy cụm từ cần sửa trong đoạn văn.")
            return
        }
        val newText = targetBlock.text.replaceRange(
            matchIdx,
            matchIdx + issue.original.length,
            issue.suggestion
        )
        val newSpans = RichTextEngine.updateSpansForTextEdit(
            oldText = targetBlock.text,
            newText = newText,
            oldSpans = targetBlock.spans,
            activeFormat = ActiveTextFormat()
        )
        val newBlocks = state.blocks.mapIndexed { idx, block ->
            if (idx == issue.blockIndex) block.copy(text = newText, spans = newSpans) else block
        }
        applyBlocksChange(newBlocks)

        val currentAi = _nptAiState.value
        if (currentAi is NptAiUiState.SpellChecked) {
            val remaining = currentAi.result.issues.filterNot { it == issue }
            val updatedCorrected = currentAi.result.correctedTexts.toMutableMap()
            if (remaining.none { it.blockIndex == issue.blockIndex }) {
                updatedCorrected.remove(issue.blockIndex)
            }
            _nptAiState.value = NptAiUiState.SpellChecked(
                SpellCheckResult(
                    summary = if (remaining.isEmpty()) "Đã sửa xong toàn bộ lỗi chính tả!" else currentAi.result.summary,
                    issues = remaining,
                    correctedTexts = updatedCorrected
                )
            )
        }
    }

    fun applyAllSpellFixes(correctedTexts: Map<Int, String>) {
        if (correctedTexts.isEmpty()) return
        val state = _uiState.value
        var modifiedCount = 0
        val newBlocks = state.blocks.mapIndexed { idx, block ->
            val fixed = correctedTexts[idx]
            if (block.type == BlockType.PARAGRAPH && !fixed.isNullOrBlank() && fixed != block.text) {
                modifiedCount++
                val newSpans = RichTextEngine.updateSpansForTextEdit(
                    oldText = block.text,
                    newText = fixed,
                    oldSpans = block.spans,
                    activeFormat = ActiveTextFormat()
                )
                block.copy(text = fixed, spans = newSpans)
            } else {
                block
            }
        }
        if (modifiedCount > 0) {
            applyBlocksChange(newBlocks)
            _uiState.value = _uiState.value.copy(
                snackbarMessage = "NPTAi đã sửa chính tả cho $modifiedCount đoạn văn"
            )
        }
        _nptAiState.value = NptAiUiState.Idle
    }

    fun runNptSearch(query: String) {
        val clean = query.trim()
        if (clean.isBlank()) return
        nptAiJob?.cancel()
        nptAiJob = viewModelScope.launch {
            _nptAiState.value = NptAiUiState.Loading
            try {
                val res = nptAiService.searchReferences(clean, buildDocumentPlainText())
                _nptAiState.value = NptAiUiState.SearchReady(res)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "NPT Search timed out", e)
                _nptAiState.value = NptAiUiState.Error("NPT Search quá thời gian chờ (60 giây). Vui lòng thử lại.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "NPT Search error", e)
                _nptAiState.value = NptAiUiState.Error(
                    e.localizedMessage ?: "Không thể tìm tài liệu tham khảo lúc này. Vui lòng thử lại."
                )
            }
        }
    }

    fun insertSearchReferenceIntoDocument(result: NptSearchResult) {
        val newBlocks = mutableListOf<DocumentBlock>()
        newBlocks.add(
            DocumentBlock(
                style = ParagraphStyleType.HEADING_2,
                text = "Tài liệu tham khảo: ${result.query}"
            )
        )
        result.answer
            .split(Regex("\\r?\\n\\s*\\r?\\n|\\r?\\n"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { para ->
                newBlocks.add(DocumentBlock(text = para))
            }

        if (result.sources.isNotEmpty()) {
            newBlocks.add(
                DocumentBlock(
                    style = ParagraphStyleType.HEADING_3,
                    text = "Nguồn trích dẫn (NPT Search)"
                )
            )
            result.sources.forEachIndexed { idx, src ->
                val line = "[${idx + 1}] ${src.title} — ${src.uri}"
                val uriIdx = line.indexOf(src.uri)
                val spans = if (uriIdx >= 0) {
                    listOf(
                        TextSpan(
                            start = uriIdx,
                            end = uriIdx + src.uri.length,
                            underline = true,
                            colorHex = "#1B56DB",
                            linkUrl = src.uri
                        )
                    )
                } else emptyList()
                newBlocks.add(DocumentBlock(text = line, spans = spans))
            }
        }

        val state = _uiState.value
        val currentBlocks = state.blocks.toMutableList()
        val focusedIdx = currentBlocks.indexOfFirst { it.blockId == state.focusedBlockId }
        val updatedBlocks = if (currentBlocks.size == 1 &&
            currentBlocks.first().type == BlockType.PARAGRAPH &&
            currentBlocks.first().text.isBlank()
        ) {
            newBlocks
        } else {
            val insertAt = if (focusedIdx >= 0) focusedIdx + 1 else currentBlocks.size
            currentBlocks.addAll(insertAt, newBlocks)
            currentBlocks
        }
        val lastInserted = newBlocks.last()
        applyBlocksChange(
            newBlocks = updatedBlocks,
            focusedId = lastInserted.blockId,
            selStart = lastInserted.text.length,
            selEnd = lastInserted.text.length
        )
        _uiState.value = _uiState.value.copy(
            snackbarMessage = "NPT Search đã chèn tài liệu tham khảo và ${result.sources.size} nguồn trích dẫn"
        )
    }

    private companion object {
        const val TAG = "EditorVM"
    }
}

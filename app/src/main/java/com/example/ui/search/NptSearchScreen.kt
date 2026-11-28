package com.example.ui.search

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.NptAiService
import com.example.ai.NptSearchResult
import com.example.ai.NptSearchSource
import com.example.data.WordRepository
import com.example.model.DocumentBlock
import com.example.model.ParagraphStyleType
import com.example.model.TextSpan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface NptSearchScreenState {
    data object Idle : NptSearchScreenState
    data object Loading : NptSearchScreenState
    data class Success(val result: NptSearchResult) : NptSearchScreenState
    data class Error(val message: String) : NptSearchScreenState
}

class NptSearchViewModel(
    private val repository: WordRepository,
    private val currentUserId: String
) : ViewModel() {

    private val aiService = NptAiService()
    private val _uiState = MutableStateFlow<NptSearchScreenState>(NptSearchScreenState.Idle)
    val uiState = _uiState.asStateFlow()

    private val _recentQueries = MutableStateFlow<List<String>>(emptyList())
    val recentQueries = _recentQueries.asStateFlow()

    private var searchJob: Job? = null

    fun search(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.value = NptSearchScreenState.Loading
            _recentQueries.value = (listOf(trimmed) + _recentQueries.value.filterNot { it == trimmed }).take(6)
            try {
                val res = aiService.searchReferences(trimmed)
                _uiState.value = NptSearchScreenState.Success(res)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "NPT Search timed out", e)
                _uiState.value = NptSearchScreenState.Error("Tìm kiếm quá thời gian chờ (60 giây). Vui lòng thử lại.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "NPT Search failed", e)
                _uiState.value = NptSearchScreenState.Error(
                    e.localizedMessage ?: "Không thể tìm kiếm tài liệu tham khảo. Vui lòng thử lại."
                )
            }
        }
    }

    fun createWordDocFromResult(
        result: NptSearchResult,
        onCreated: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val blocks = mutableListOf<DocumentBlock>()
            blocks.add(
                DocumentBlock(
                    style = ParagraphStyleType.TITLE,
                    text = result.query
                )
            )
            blocks.add(
                DocumentBlock(
                    style = ParagraphStyleType.SUBTITLE,
                    text = "Tài liệu tham khảo tổng hợp từ NPT Search (Google Search)"
                )
            )
            result.answer
                .split(Regex("\\r?\\n\\s*\\r?\\n|\\r?\\n"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .forEach { para ->
                    blocks.add(DocumentBlock(text = para))
                }

            if (result.sources.isNotEmpty()) {
                blocks.add(
                    DocumentBlock(
                        style = ParagraphStyleType.HEADING_2,
                        text = "Nguồn tài liệu tham khảo"
                    )
                )
                result.sources.forEachIndexed { idx, src ->
                    val line = "[${idx + 1}] ${src.title} (${src.domain}) — ${src.uri}"
                    val urlStart = line.indexOf(src.uri)
                    val spans = if (urlStart >= 0) {
                        listOf(
                            TextSpan(
                                start = urlStart,
                                end = urlStart + src.uri.length,
                                underline = true,
                                colorHex = "#1B56DB",
                                linkUrl = src.uri
                            )
                        )
                    } else emptyList()
                    blocks.add(DocumentBlock(text = line, spans = spans))
                }
            }

            repository.createDocument(
                userId = currentUserId,
                title = "Tham khảo: ${result.query.take(40)}",
                folder = "Học tập",
                blocks = blocks
            ).onSuccess { docId ->
                onCreated(docId)
            }.onFailure { err ->
                onError(err.localizedMessage ?: "Không thể tạo tài liệu Word.")
            }
        }
    }

    private companion object {
        const val TAG = "NptSearchVM"
    }
}

private val suggestedTopics = listOf(
    "Nghị định 30/2020 về công tác văn thư",
    "Chuẩn trích dẫn tài liệu APA 7 mới nhất",
    "Quy định hợp đồng lao động thử việc hiện hành",
    "Cấu trúc báo cáo nghiên cứu khoa học chuẩn"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NptSearchScreen(
    currentUserId: String,
    onNavigateBack: () -> Unit,
    onOpenCreatedDocument: (String) -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    val viewModel: NptSearchViewModel = viewModel(
        key = "npt_search_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                NptSearchViewModel(WordRepository(app), currentUserId)
            }
        }
    )

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val recentQueries by viewModel.recentQueries.collectAsStateWithLifecycle()

    var queryText by remember { mutableStateOf("") }

    fun triggerSearch(q: String = queryText) {
        if (q.isNotBlank()) {
            queryText = q
            viewModel.search(q)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("npt_search_back")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại")
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.TravelExplore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "NPT Search",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Tìm tài liệu tham khảo • Dữ liệu Google Search",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 820.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = queryText,
                        onValueChange = { queryText = it },
                        placeholder = { Text("Nhập chủ đề, văn bản pháp luật, kiến thức cần tra cứu...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (queryText.isNotEmpty()) {
                                IconButton(onClick = { queryText = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Xóa từ khóa")
                                }
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { triggerSearch() }),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("npt_search_input")
                    )
                    Button(
                        onClick = { triggerSearch() },
                        enabled = queryText.isNotBlank() && uiState !is NptSearchScreenState.Loading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("npt_search_submit")
                    ) {
                        Text("Tìm")
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val chips = if (recentQueries.isNotEmpty()) recentQueries else suggestedTopics
                    items(chips) { topic ->
                        FilterChip(
                            selected = queryText == topic,
                            onClick = { triggerSearch(topic) },
                            label = {
                                Text(
                                    text = topic,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 820.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                when (val state = uiState) {
                    is NptSearchScreenState.Idle -> {
                        NptSearchEmptyPrompt(onSelectTopic = { triggerSearch(it) })
                    }
                    is NptSearchScreenState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = "NPT Search đang tra cứu tài liệu qua Google Search...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    is NptSearchScreenState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.08f)
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = state.message,
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    OutlinedButton(onClick = { triggerSearch() }) {
                                        Text("Thử lại")
                                    }
                                }
                            }
                        }
                    }
                    is NptSearchScreenState.Success -> {
                        NptSearchResultsList(
                            result = state.result,
                            onCopyAnswer = {
                                copyTextToClipboard(context, "NPT Search", state.result.answer)
                                scope.launch { snackbarHostState.showSnackbar("Đã sao chép nội dung tham khảo") }
                            },
                            onCreateWordDoc = {
                                viewModel.createWordDocFromResult(
                                    result = state.result,
                                    onCreated = onOpenCreatedDocument,
                                    onError = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                                )
                            },
                            onOpenSource = { src ->
                                openExternalUrl(context, src.uri)
                            },
                            onCopySource = { src ->
                                copyTextToClipboard(context, src.title, "${src.title} - ${src.uri}")
                                scope.launch { snackbarHostState.showSnackbar("Đã chép liên kết nguồn") }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NptSearchEmptyPrompt(onSelectTopic: (String) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.TravelExplore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tra cứu tài liệu tham khảo chính xác",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "NPT Search kết nối trực tiếp dữ liệu Google Search cập nhật để tổng hợp kiến thức, trích dẫn nguồn uy tín và tạo ngay thành tài liệu Word.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item {
            Text(
                text = "Gợi ý tra cứu nhanh",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        items(suggestedTopics) { topic ->
            Card(
                onClick = { onSelectTopic(topic) },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = topic,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun NptSearchResultsList(
    result: NptSearchResult,
    onCopyAnswer: () -> Unit,
    onCreateWordDoc: () -> Unit,
    onOpenSource: (NptSearchSource) -> Unit,
    onCopySource: (NptSearchSource) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Tổng hợp tài liệu tham khảo",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onCopyAnswer) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Sao chép nội dung")
                        }
                    }

                    Text(
                        text = result.answer,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = onCreateWordDoc,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("npt_search_create_word")
                        ) {
                            Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tạo tài liệu Word từ kết quả", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        if (result.webSearchQueries.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Truy vấn Google Search đã kiểm chứng",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(result.webSearchQueries) { q ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = q,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (result.sources.isNotEmpty()) {
            item {
                Text(
                    text = "Nguồn tài liệu tham khảo (${result.sources.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            itemsIndexed(result.sources) { index, src ->
                Card(
                    onClick = { onOpenSource(src) },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("npt_search_source_$index")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = src.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Public,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = src.domain.ifBlank { src.uri },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(onClick = { onCopySource(src) }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Chép trích dẫn")
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Mở trang nguồn",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TravelExplore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Kết quả NPT Search được đối chiếu trực tiếp với dữ liệu Google Search.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun copyTextToClipboard(context: Context, label: String, text: String) {
    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cb.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun openExternalUrl(context: Context, uriString: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
    }
}

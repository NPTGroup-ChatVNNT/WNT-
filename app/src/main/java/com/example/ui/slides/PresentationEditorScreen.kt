package com.example.ui.slides

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddToDrive
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.NptAiService
import com.example.data.LocalPresentationStore
import com.example.drive.DriveAndFileHelper
import com.example.export.DocumentExporter
import com.example.model.PresentationDeck
import com.example.model.SlideItem
import com.example.model.SlideLayoutType
import com.example.model.TextAlignType
import com.example.voice.VoiceDictationBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PresentationEditorScreen(
    deckId: String,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { LocalPresentationStore.getInstance(context) }
    val aiService = remember { NptAiService() }
    val remoteDeck by store.observeDeck(deckId).collectAsStateWithLifecycle(initialValue = null)

    var localDeck by remember(deckId) { mutableStateOf<PresentationDeck?>(null) }
    LaunchedEffect(remoteDeck) {
        if (remoteDeck != null && localDeck == null) {
            localDeck = remoteDeck
        }
    }

    val deck = localDeck ?: remoteDeck
    val undoStack = remember(deckId) { mutableStateListOf<PresentationDeck>() }
    val redoStack = remember(deckId) { mutableStateListOf<PresentationDeck>() }

    var selectedSlideIndex by remember { mutableIntStateOf(0) }
    var activeRibbonTab by remember { mutableStateOf(PowerPointRibbonTab.HOME) }
    var focusedField by remember { mutableStateOf("body") } // "title" | "body" | "secondary"
    var isPresenting by remember { mutableStateOf(false) }
    var presentStartIndex by remember { mutableIntStateOf(0) }
    var showVoiceBar by remember { mutableStateOf(false) }
    var showAiDialog by remember { mutableStateOf(false) }
    var aiLoading by remember { mutableStateOf(false) }
    var aiError by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    fun commitDeckUpdate(updated: PresentationDeck, recordUndo: Boolean = true) {
        val current = deck
        if (recordUndo && current != null && current != updated) {
            undoStack.add(current)
            if (undoStack.size > 30) undoStack.removeAt(0)
            redoStack.clear()
        }
        localDeck = updated
        scope.launch {
            store.saveDeck(updated)
        }
    }

    fun performUndo() {
        val current = deck ?: return
        if (undoStack.isEmpty()) return
        val prev = undoStack.removeAt(undoStack.lastIndex)
        redoStack.add(current)
        commitDeckUpdate(prev, recordUndo = false)
        selectedSlideIndex = selectedSlideIndex.coerceIn(0, prev.slides.lastIndex)
    }

    fun performRedo() {
        val current = deck ?: return
        if (redoStack.isEmpty()) return
        val next = redoStack.removeAt(redoStack.lastIndex)
        undoStack.add(current)
        commitDeckUpdate(next, recordUndo = false)
        selectedSlideIndex = selectedSlideIndex.coerceIn(0, next.slides.lastIndex)
    }

    fun updateCurrentSlide(transform: (SlideItem) -> SlideItem) {
        val current = deck ?: return
        val idx = selectedSlideIndex.coerceIn(0, current.slides.lastIndex)
        val newSlides = current.slides.mapIndexed { i, slide ->
            if (i == idx) transform(slide) else slide
        }
        commitDeckUpdate(current.copy(slides = newSlides))
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val b64 = DocumentExporter.compressImageToBase64(context, uri)
                if (b64 != null) {
                    withContext(Dispatchers.Main) {
                        updateCurrentSlide {
                            it.copy(
                                imageDataBase64 = b64,
                                layout = SlideLayoutType.IMAGE_AND_TEXT
                            )
                        }
                    }
                }
            }
        }
    }

    val exportPdfToDriveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { targetUri: Uri? ->
        val current = deck
        if (targetUri != null && current != null) {
            scope.launch(Dispatchers.IO) {
                val ok = DriveAndFileHelper.writeDeckPdfToUri(context, current, targetUri)
                withContext(Dispatchers.Main) {
                    snackbarHostState.showSnackbar(
                        if (ok) "Đã xuất Slide PDF lên Google Drive / Tệp" else "Lỗi xuất PDF"
                    )
                }
            }
        }
    }

    BackHandler {
        if (isPresenting) {
            isPresenting = false
        } else {
            onNavigateBack()
        }
    }

    if (deck == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Đang nạp bài thuyết trình...")
        }
        return
    }

    val safeIndex = selectedSlideIndex.coerceIn(0, deck.slides.lastIndex)
    val activeSlide = deck.slides[safeIndex]

    if (isPresenting) {
        SlideshowPresenterOverlay(
            deck = deck,
            initialIndex = presentStartIndex.coerceIn(0, deck.slides.lastIndex),
            onExit = { isPresenting = false }
        )
        return
    }

    fun addSlideWithLayout(layout: SlideLayoutType) {
        val centered = layout == SlideLayoutType.TITLE_SLIDE ||
            layout == SlideLayoutType.QUOTE_SLIDE ||
            layout == SlideLayoutType.SECTION_HEADER
        val newSlide = SlideItem(
            layout = layout,
            title = when (layout) {
                SlideLayoutType.TITLE_SLIDE -> "TIÊU ĐỀ BÀI THUYẾT TRÌNH"
                SlideLayoutType.SECTION_HEADER -> "PHẦN ${deck.slides.size + 1}"
                SlideLayoutType.QUOTE_SLIDE -> "\"Thông điệp nổi bật của bạn\""
                SlideLayoutType.KEY_METRICS -> "Số liệu & Kết quả"
                else -> "Trang trình bày ${deck.slides.size + 1}"
            },
            body = when (layout) {
                SlideLayoutType.TITLE_SLIDE -> "Phụ đề hoặc tên người trình bày"
                SlideLayoutType.QUOTE_SLIDE -> "— Tác giả / Nguồn trích dẫn"
                SlideLayoutType.TWO_COLUMNS -> "Cột trái:\n• Ý chính 1\n• Ý chính 2"
                else -> "• Nhập nội dung chính tại đây"
            },
            secondaryBody = if (layout == SlideLayoutType.TWO_COLUMNS) "Cột phải:\n• Giải pháp 1\n• Giải pháp 2" else "",
            highlightMetric = if (layout == SlideLayoutType.KEY_METRICS) "+40%" else "",
            highlightCaption = if (layout == SlideLayoutType.KEY_METRICS) "Mức tăng trưởng kỳ vọng" else "",
            fontFamily = activeSlide.fontFamily,
            titleAlign = if (centered) TextAlignType.CENTER else TextAlignType.LEFT,
            bodyAlign = if (centered) TextAlignType.CENTER else TextAlignType.LEFT,
            transition = activeSlide.transition
        )
        val mutable = deck.slides.toMutableList()
        mutable.add(safeIndex + 1, newSlide)
        commitDeckUpdate(deck.copy(slides = mutable))
        selectedSlideIndex = safeIndex + 1
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("ppt_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại")
                    }
                },
                title = {
                    BasicTextField(
                        value = deck.title,
                        onValueChange = { commitDeckUpdate(deck.copy(title = it)) },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ppt_title_input")
                    )
                },
                actions = {
                    IconButton(
                        enabled = undoStack.isNotEmpty(),
                        onClick = ::performUndo,
                        modifier = Modifier.testTag("ppt_undo_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = "Hoàn tác",
                            tint = if (undoStack.isNotEmpty()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                        )
                    }
                    IconButton(
                        enabled = redoStack.isNotEmpty(),
                        onClick = ::performRedo,
                        modifier = Modifier.testTag("ppt_redo_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Redo,
                            contentDescription = "Làm lại",
                            tint = if (redoStack.isNotEmpty()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                        )
                    }
                    IconButton(
                        onClick = { showVoiceBar = !showVoiceBar },
                        modifier = Modifier.testTag("ppt_voice_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "Soạn thảo slide bằng giọng nói",
                            tint = if (showVoiceBar) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = { exportPdfToDriveLauncher.launch("${deck.title}.pdf") },
                        modifier = Modifier.testTag("ppt_export_drive_button")
                    ) {
                        Icon(Icons.Rounded.AddToDrive, contentDescription = "Lưu PDF lên Google Drive")
                    }
                    IconButton(
                        onClick = {
                            presentStartIndex = safeIndex
                            isPresenting = true
                        },
                        modifier = Modifier.testTag("ppt_present_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Trình chiếu toàn màn hình",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        },
        bottomBar = {
            Column(modifier = Modifier.imePadding()) {
                VoiceDictationBar(
                    visible = showVoiceBar,
                    onDictatedText = { spoken ->
                        updateCurrentSlide { slide ->
                            when (focusedField) {
                                "title" -> slide.copy(title = (slide.title + " " + spoken).trimStart())
                                "secondary" -> {
                                    val sep = if (slide.secondaryBody.isBlank() || slide.secondaryBody.endsWith("\n") || slide.secondaryBody.endsWith(" ")) "" else " "
                                    slide.copy(secondaryBody = slide.secondaryBody + sep + spoken)
                                }
                                else -> {
                                    val sep = if (slide.body.isBlank() || slide.body.endsWith("\n") || slide.body.endsWith(" ")) "" else " "
                                    slide.copy(body = slide.body + sep + spoken)
                                }
                            }
                        }
                    },
                    onDismiss = { showVoiceBar = false }
                )
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isWide = maxWidth >= 820.dp

            Column(modifier = Modifier.fillMaxSize()) {
                SlideRibbon(
                    activeTab = activeRibbonTab,
                    onSelectTab = { activeRibbonTab = it },
                    deck = deck,
                    activeSlide = activeSlide,
                    focusedField = focusedField,
                    onAddSlideWithLayout = ::addSlideWithLayout,
                    onDuplicateSlide = {
                        val copy = activeSlide.copy(slideId = UUID.randomUUID().toString().take(12))
                        val mutable = deck.slides.toMutableList()
                        mutable.add(safeIndex + 1, copy)
                        commitDeckUpdate(deck.copy(slides = mutable))
                        selectedSlideIndex = safeIndex + 1
                    },
                    onDeleteSlide = {
                        if (deck.slides.size > 1) {
                            val mutable = deck.slides.toMutableList()
                            mutable.removeAt(safeIndex)
                            commitDeckUpdate(deck.copy(slides = mutable))
                            selectedSlideIndex = (safeIndex - 1).coerceAtLeast(0)
                        }
                    },
                    onUpdateSlide = { updated -> updateCurrentSlide { updated } },
                    onChangeTheme = { preset -> commitDeckUpdate(deck.copy(theme = preset)) },
                    onToggleSlideNumbers = { commitDeckUpdate(deck.copy(showSlideNumbers = !deck.showSlideNumbers)) },
                    onApplyTransitionAll = { tr ->
                        commitDeckUpdate(deck.copy(slides = deck.slides.map { it.copy(transition = tr) }))
                        scope.launch {
                            snackbarHostState.showSnackbar("Đã áp dụng hiệu ứng \"${tr.label}\" cho tất cả trang.")
                        }
                    },
                    onPickImage = {
                        imagePickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onToggleVoice = { showVoiceBar = !showVoiceBar },
                    onPresentFromStart = {
                        presentStartIndex = 0
                        isPresenting = true
                    },
                    onPresentFromCurrent = {
                        presentStartIndex = safeIndex
                        isPresenting = true
                    },
                    onExportPdfToDrive = { exportPdfToDriveLauncher.launch("${deck.title}.pdf") },
                    onOpenAiGenerator = {
                        aiError = null
                        showAiDialog = true
                    }
                )

                HorizontalDivider()

                val moveSlide: (Int, Int) -> Unit = { from, to ->
                    if (from in deck.slides.indices && to in deck.slides.indices && from != to) {
                        val mutable = deck.slides.toMutableList()
                        val moved = mutable.removeAt(from)
                        mutable.add(to, moved)
                        commitDeckUpdate(deck.copy(slides = mutable))
                        selectedSlideIndex = to
                    }
                }

                if (isWide) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .weight(1.1f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SlideCanvasView(
                                slide = activeSlide,
                                theme = deck.theme,
                                slideNumber = safeIndex + 1,
                                totalSlides = deck.slides.size,
                                showSlideNumbers = deck.showSlideNumbers,
                                showHeaderBar = deck.showHeaderBar,
                                focusedField = focusedField,
                                onFocusField = { focusedField = it },
                                modifier = Modifier.fillMaxWidth()
                            )
                            SlideThumbnailStrip(
                                deck = deck,
                                selectedIndex = safeIndex,
                                onSelect = { selectedSlideIndex = it },
                                onMoveSlide = moveSlide,
                                onAddSlide = { addSlideWithLayout(SlideLayoutType.TITLE_AND_CONTENT) }
                            )
                        }
                        SlideInspectorColumn(
                            slide = activeSlide,
                            focusedField = focusedField,
                            onFocusField = { focusedField = it },
                            onUpdateSlide = { updated -> updateCurrentSlide { updated } },
                            modifier = Modifier
                                .weight(0.9f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SlideCanvasView(
                            slide = activeSlide,
                            theme = deck.theme,
                            slideNumber = safeIndex + 1,
                            totalSlides = deck.slides.size,
                            showSlideNumbers = deck.showSlideNumbers,
                            showHeaderBar = deck.showHeaderBar,
                            focusedField = focusedField,
                            onFocusField = { focusedField = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                        SlideThumbnailStrip(
                            deck = deck,
                            selectedIndex = safeIndex,
                            onSelect = { selectedSlideIndex = it },
                            onMoveSlide = moveSlide,
                            onAddSlide = { addSlideWithLayout(SlideLayoutType.TITLE_AND_CONTENT) }
                        )
                        SlideInspectorColumn(
                            slide = activeSlide,
                            focusedField = focusedField,
                            onFocusField = { focusedField = it },
                            onUpdateSlide = { updated -> updateCurrentSlide { updated } },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    if (showAiDialog) {
        NptAiSlideGeneratorDialog(
            isLoading = aiLoading,
            errorMessage = aiError,
            onDismiss = { showAiDialog = false },
            onGenerate = { topic, slideCount, replaceDeck ->
                aiLoading = true
                aiError = null
                scope.launch {
                    try {
                        val generated = aiService.generatePresentationSlides(
                            topic = topic,
                            slideCount = slideCount,
                            defaultFont = activeSlide.fontFamily
                        )
                        val newSlides = if (replaceDeck) {
                            generated
                        } else {
                            val mutable = deck.slides.toMutableList()
                            mutable.addAll(safeIndex + 1, generated)
                            mutable
                        }
                        commitDeckUpdate(deck.copy(slides = newSlides))
                        selectedSlideIndex = if (replaceDeck) 0 else safeIndex + 1
                        aiLoading = false
                        showAiDialog = false
                        snackbarHostState.showSnackbar("NPTAi đã tạo ${generated.size} slide cho chủ đề \"$topic\".")
                    } catch (e: Exception) {
                        aiLoading = false
                        aiError = e.message ?: "Không thể tạo slide lúc này. Vui lòng thử lại."
                    }
                }
            }
        )
    }
}

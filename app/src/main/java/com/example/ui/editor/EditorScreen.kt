package com.example.ui.editor

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Spellcheck
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.drive.DriveAndFileHelper
import com.example.export.DocumentExporter
import com.example.model.BlockType
import com.example.model.DocumentBlock
import com.example.model.ListType
import com.example.model.PageOrientation
import com.example.model.ParagraphStyleType
import com.example.model.TextAlignType
import com.example.ui.components.NptAiLogoPill
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SyncAmber
import com.example.ui.theme.SyncGreen
import com.example.voice.VoiceDictationBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    isGuestMode: Boolean = false,
    openNptAiOnStart: Boolean = false,
    onRequestSignIn: () -> Unit = {},
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val nptAiState by viewModel.nptAiState.collectAsStateWithLifecycle()
    val comments by viewModel.commentsState.collectAsStateWithLifecycle()
    val revisions by viewModel.revisionsState.collectAsStateWithLifecycle()

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedRibbonTab by remember { mutableStateOf(RibbonTab.HOME) }
    var showOverflowMenu by remember { mutableStateOf(false) }

    // Dialog states
    var showVoiceBar by remember { mutableStateOf(false) }
    var showFloatingToolbar by remember { mutableStateOf(true) }
    var floatingResetSignal by remember { mutableStateOf(0) }
    var showNptAiDialog by remember { mutableStateOf(openNptAiOnStart) }
    var nptAiInitialTab by remember { mutableStateOf(0) }
    LaunchedEffect(openNptAiOnStart) {
        if (openNptAiOnStart) {
            nptAiInitialTab = 0
            viewModel.resetNptAiState()
            showNptAiDialog = true
        }
    }
    var showTableDialog by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var showSymbolDialog by remember { mutableStateOf(false) }
    var showTextColorDialog by remember { mutableStateOf(false) }
    var showHighlightDialog by remember { mutableStateOf(false) }
    var showHeaderFooterDialog by remember { mutableStateOf(false) }
    var showStatsDialog by remember { mutableStateOf(false) }
    var showCommentsDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var editingImageBlock by remember { mutableStateOf<DocumentBlock?>(null) }

    // Zero-permission Photo Picker for inserting images
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val base64 = DocumentExporter.compressImageToBase64(context, uri)
            if (base64 != null) {
                viewModel.insertImage(base64)
            }
        }
    }

    // SAF CreateDocument launchers for HTML / Markdown / Plain Text export (supports Google Drive!)
    var pendingExportMime by remember { mutableStateOf("text/html") }
    var pendingExportContent by remember { mutableStateOf("") }
    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri: Uri? ->
        if (uri != null && pendingExportContent.isNotEmpty()) {
            try {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                    it.write(pendingExportContent)
                }
                scope.launch { snackbarHostState.showSnackbar("Đã lưu tệp lên Google Drive / Thiết bị") }
            } catch (_: Exception) {
            }
        }
    }

    // SAF CreateDocument launcher for direct binary PDF save to Google Drive
    val exportPdfToDriveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        val docToSave = uiState.document?.copy(title = uiState.title, blocks = uiState.blocks)
        if (uri != null && docToSave != null) {
            scope.launch(Dispatchers.IO) {
                val ok = DriveAndFileHelper.writeDocumentPdfToUri(context, docToSave, uri)
                withContext(Dispatchers.Main) {
                    snackbarHostState.showSnackbar(
                        if (ok) "Đã lưu PDF lên Google Drive / Thiết bị" else "Không thể xuất tệp PDF"
                    )
                }
            }
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    BackHandler {
        if (uiState.focusMode) {
            viewModel.toggleFocusMode()
        } else {
            viewModel.syncNow()
            onNavigateBack()
        }
    }

    val exportDoc = uiState.document?.copy(
        title = uiState.title,
        blocks = uiState.blocks
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.isCtrlPressed) {
                    when (event.key) {
                        Key.B -> { viewModel.toggleBold(); true }
                        Key.I -> { viewModel.toggleItalic(); true }
                        Key.U -> { viewModel.toggleUnderline(); true }
                        Key.Z -> { viewModel.undo(); true }
                        Key.Y -> { viewModel.redo(); true }
                        Key.F -> { viewModel.toggleFindBar(true); true }
                        Key.S -> { viewModel.syncNow(); true }
                        else -> false
                    }
                } else false
            }
    ) {
        val isWide = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = Color.Transparent,
            topBar = {
                if (!uiState.focusMode) {
                    Column {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                            ),
                            navigationIcon = {
                                IconButton(
                                    onClick = {
                                        viewModel.syncNow()
                                        onNavigateBack()
                                    },
                                    modifier = Modifier.testTag("editor_back_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại")
                                }
                            },
                            title = {
                                Column {
                                    BasicTextField(
                                        value = uiState.title,
                                        onValueChange = viewModel::updateTitle,
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("document_title_input")
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        val (syncIcon, syncLabel, syncTint) = if (isGuestMode) {
                                            when (uiState.syncStatus) {
                                                SyncStatus.SYNCED, SyncStatus.OFFLINE_CACHED -> Triple(Icons.Rounded.PhoneAndroid, "Đã lưu trên máy", SyncGreen)
                                                SyncStatus.SYNCING, SyncStatus.DIRTY -> Triple(Icons.Rounded.PhoneAndroid, "Đang lưu trên máy...", SyncAmber)
                                                SyncStatus.ERROR -> Triple(Icons.Rounded.CloudOff, "Lỗi lưu tệp", ErrorRed)
                                            }
                                        } else {
                                            when (uiState.syncStatus) {
                                                SyncStatus.SYNCED -> Triple(Icons.Rounded.CloudDone, "Đã đồng bộ đám mây", SyncGreen)
                                                SyncStatus.SYNCING -> Triple(Icons.Rounded.CloudSync, "Đang đồng bộ...", MaterialTheme.colorScheme.primary)
                                                SyncStatus.DIRTY -> Triple(Icons.Rounded.CloudSync, "Đã lưu đệm • Đang chờ...", SyncAmber)
                                                SyncStatus.OFFLINE_CACHED -> Triple(Icons.Rounded.CloudQueue, "Đã lưu ngoại tuyến • Chờ mạng", SyncAmber)
                                                SyncStatus.ERROR -> Triple(Icons.Rounded.CloudOff, "Lỗi đồng bộ", ErrorRed)
                                            }
                                        }
                                        Icon(syncIcon, null, Modifier.size(13.dp), tint = syncTint)
                                        Text(
                                            text = syncLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = syncTint
                                        )
                                    }
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = { showVoiceBar = !showVoiceBar },
                                    modifier = Modifier.testTag("editor_voice_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = "Soạn thảo bằng giọng nói",
                                        tint = if (showVoiceBar) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                NptAiLogoPill(
                                    height = 30.dp,
                                    selected = showNptAiDialog,
                                    onClick = {
                                        nptAiInitialTab = 0
                                        viewModel.resetNptAiState()
                                        showNptAiDialog = true
                                    },
                                    contentDescription = "Trợ lý NPTAi",
                                    modifier = Modifier
                                        .padding(horizontal = 2.dp)
                                        .testTag("nptai_topbar_button")
                                )
                                IconButton(
                                    onClick = { viewModel.undo() },
                                    enabled = uiState.canUndo
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Hoàn tác")
                                }
                                IconButton(
                                    onClick = { viewModel.redo() },
                                    enabled = uiState.canRedo
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Làm lại")
                                }
                                if (isWide && exportDoc != null) {
                                    IconButton(onClick = { DocumentExporter.printOrSavePdf(context, exportDoc) }) {
                                        Icon(Icons.Rounded.Print, contentDescription = "Xuất PDF / In")
                                    }
                                    IconButton(onClick = { DocumentExporter.sharePlainText(context, exportDoc) }) {
                                        Icon(Icons.Rounded.Share, contentDescription = "Chia sẻ")
                                    }
                                }
                                Box {
                                    IconButton(onClick = { showOverflowMenu = true }) {
                                        Icon(Icons.Rounded.MoreVert, contentDescription = "Menu tệp")
                                    }
                                    DropdownMenu(
                                        expanded = showOverflowMenu,
                                        onDismissRequest = { showOverflowMenu = false }
                                    ) {
                                        if (isGuestMode) {
                                            DropdownMenuItem(
                                                text = { Text("Đăng nhập Google để đồng bộ") },
                                                onClick = { showOverflowMenu = false; onRequestSignIn() }
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text(if (isGuestMode) "Lưu ngay" else "Đồng bộ ngay") },
                                            onClick = { showOverflowMenu = false; viewModel.syncNow() }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Lưu PDF lên Google Drive") },
                                            onClick = {
                                                showOverflowMenu = false
                                                if (exportDoc != null) exportPdfToDriveLauncher.launch("${exportDoc.title}.pdf")
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Xuất PDF / In") },
                                            onClick = {
                                                showOverflowMenu = false
                                                if (exportDoc != null) DocumentExporter.printOrSavePdf(context, exportDoc)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Xuất HTML (tương thích Word)") },
                                            onClick = {
                                                showOverflowMenu = false
                                                if (exportDoc != null) {
                                                    pendingExportMime = "text/html"
                                                    pendingExportContent = DocumentExporter.toHtml(exportDoc)
                                                    exportFileLauncher.launch("${exportDoc.title}.html")
                                                }
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Xuất Markdown (.md)") },
                                            onClick = {
                                                showOverflowMenu = false
                                                if (exportDoc != null) {
                                                    pendingExportMime = "text/markdown"
                                                    pendingExportContent = DocumentExporter.toMarkdown(exportDoc)
                                                    exportFileLauncher.launch("${exportDoc.title}.md")
                                                }
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Xuất Văn bản thuần (.txt)") },
                                            onClick = {
                                                showOverflowMenu = false
                                                if (exportDoc != null) {
                                                    pendingExportMime = "text/plain"
                                                    pendingExportContent = DocumentExporter.toPlainText(exportDoc)
                                                    exportFileLauncher.launch("${exportDoc.title}.txt")
                                                }
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    if (showFloatingToolbar) "Ẩn thanh công cụ nổi"
                                                    else "Hiện thanh công cụ nổi"
                                                )
                                            },
                                            onClick = {
                                                showOverflowMenu = false
                                                showFloatingToolbar = !showFloatingToolbar
                                            }
                                        )
                                        if (showFloatingToolbar) {
                                            DropdownMenuItem(
                                                text = { Text("Đặt lại vị trí thanh nổi") },
                                                onClick = {
                                                    showOverflowMenu = false
                                                    floatingResetSignal++
                                                }
                                            )
                                        }
                                        DropdownMenuItem(
                                            text = { Text("Chia sẻ nhanh") },
                                            onClick = {
                                                showOverflowMenu = false
                                                if (exportDoc != null) DocumentExporter.sharePlainText(context, exportDoc)
                                            }
                                        )
                                    }
                                }
                            }
                        )

                        if (!uiState.readingMode) {
                            WordRibbon(
                                selectedTab = selectedRibbonTab,
                                onSelectTab = { selectedRibbonTab = it },
                                uiState = uiState,
                                viewModel = viewModel,
                                onOpenTableDialog = { showTableDialog = true },
                                onPickImage = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onOpenLinkDialog = { showLinkDialog = true },
                                onOpenSymbolDialog = { showSymbolDialog = true },
                                onOpenTextColorDialog = { showTextColorDialog = true },
                                onOpenHighlightDialog = { showHighlightDialog = true },
                                onOpenHeaderFooterDialog = { showHeaderFooterDialog = true },
                                onOpenStatsDialog = { showStatsDialog = true },
                                onOpenCommentsPanel = { showCommentsDialog = true },
                                onOpenHistoryPanel = { showHistoryDialog = true },
                                onSaveSnapshotDialog = { viewModel.saveVersionSnapshot("Lưu nhanh ${uiState.stats.words} từ") },
                                onPrintPdf = { if (exportDoc != null) DocumentExporter.printOrSavePdf(context, exportDoc) },
                                onExportHtml = {
                                    if (exportDoc != null) {
                                        pendingExportContent = DocumentExporter.toHtml(exportDoc)
                                        exportFileLauncher.launch("${exportDoc.title}.html")
                                    }
                                },
                                onExportMarkdown = {
                                    if (exportDoc != null) {
                                        pendingExportContent = DocumentExporter.toMarkdown(exportDoc)
                                        exportFileLauncher.launch("${exportDoc.title}.md")
                                    }
                                },
                                onExportTxt = {
                                    if (exportDoc != null) {
                                        pendingExportContent = DocumentExporter.toPlainText(exportDoc)
                                        exportFileLauncher.launch("${exportDoc.title}.txt")
                                    }
                                },
                                onShare = { if (exportDoc != null) DocumentExporter.sharePlainText(context, exportDoc) },
                                onOpenNptAiDraft = {
                                    nptAiInitialTab = 0
                                    viewModel.resetNptAiState()
                                    showNptAiDialog = true
                                },
                                onOpenNptAiSpellCheck = {
                                    nptAiInitialTab = 1
                                    showNptAiDialog = true
                                    viewModel.runNptAiSpellCheck()
                                },
                                onQuickNptAiSummarize = {
                                    nptAiInitialTab = 0
                                    showNptAiDialog = true
                                    viewModel.runNptAiDraft(
                                        mode = com.example.ai.NptAiDraftMode.SUMMARIZE,
                                        prompt = "Tóm tắt ngắn gọn các ý chính của tài liệu hiện tại.",
                                        tone = "Ngắn gọn"
                                    )
                                },
                                onOpenNptSearch = {
                                    nptAiInitialTab = 2
                                    viewModel.resetNptAiState()
                                    showNptAiDialog = true
                                },
                                isVoiceActive = showVoiceBar,
                                onToggleVoiceDictation = { showVoiceBar = !showVoiceBar },
                                isFloatingToolbarVisible = showFloatingToolbar,
                                onToggleFloatingToolbar = { showFloatingToolbar = !showFloatingToolbar },
                                onSavePdfToDrive = {
                                    if (exportDoc != null) {
                                        exportPdfToDriveLauncher.launch("${exportDoc.title}.pdf")
                                    }
                                }
                            )
                        }

                        AnimatedVisibility(visible = uiState.showFindBar) {
                            FindAndReplaceBar(
                                findQuery = uiState.findQuery,
                                replaceQuery = uiState.replaceQuery,
                                matchCase = uiState.matchCase,
                                onUpdateParams = viewModel::updateFindParams,
                                onReplaceNext = viewModel::replaceNext,
                                onReplaceAll = viewModel::replaceAll,
                                onClose = { viewModel.toggleFindBar(false) }
                            )
                        }
                    }
                }
            },
            bottomBar = {
                Column(modifier = Modifier.imePadding()) {
                    VoiceDictationBar(
                        visible = showVoiceBar,
                        onDictatedText = { spoken -> viewModel.insertTextAtCursor(spoken) },
                        onDismiss = { showVoiceBar = false }
                    )

                    // Quick mobile formatting bar above keyboard on Compact screens
                    if (!isWide && !uiState.readingMode && !uiState.focusMode) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RibbonIconButton(
                                    icon = Icons.Rounded.Mic,
                                    contentDescription = "Nói để soạn thảo",
                                    selected = showVoiceBar,
                                    onClick = { showVoiceBar = !showVoiceBar },
                                    tag = "voice_quick_button"
                                )
                                RibbonIconButton(
                                    icon = Icons.Rounded.FormatBold,
                                    contentDescription = "Đậm",
                                    selected = uiState.activeFormat.bold,
                                    onClick = viewModel::toggleBold
                                )
                                RibbonIconButton(
                                    icon = Icons.Rounded.FormatItalic,
                                    contentDescription = "Nghiêng",
                                    selected = uiState.activeFormat.italic,
                                    onClick = viewModel::toggleItalic
                                )
                                RibbonIconButton(
                                    icon = Icons.Rounded.FormatUnderlined,
                                    contentDescription = "Gạch chân",
                                    selected = uiState.activeFormat.underline,
                                    onClick = viewModel::toggleUnderline
                                )
                                RibbonIconButton(
                                    icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                                    contentDescription = "Danh sách",
                                    onClick = { viewModel.toggleList(ListType.BULLET) }
                                )
                                RibbonIconButton(
                                    icon = Icons.Rounded.FormatAlignCenter,
                                    contentDescription = "Căn giữa",
                                    onClick = { viewModel.setAlignment(TextAlignType.CENTER) }
                                )
                                RibbonIconButton(
                                    icon = Icons.Rounded.TableChart,
                                    contentDescription = "Chèn bảng",
                                    onClick = { showTableDialog = true }
                                )
                                RibbonIconButton(
                                    icon = Icons.Rounded.Image,
                                    contentDescription = "Chèn ảnh",
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                )
                                NptAiLogoPill(
                                    height = 30.dp,
                                    selected = showNptAiDialog,
                                    onClick = {
                                        nptAiInitialTab = 0
                                        viewModel.resetNptAiState()
                                        showNptAiDialog = true
                                    },
                                    contentDescription = "NPTAi soạn thảo",
                                    modifier = Modifier.testTag("nptai_quick_button")
                                )
                                RibbonIconButton(
                                    icon = Icons.Rounded.TravelExplore,
                                    contentDescription = "NPT Search tài liệu tham khảo",
                                    onClick = {
                                        nptAiInitialTab = 2
                                        viewModel.resetNptAiState()
                                        showNptAiDialog = true
                                    },
                                    tag = "npt_search_quick_button"
                                )
                                RibbonIconButton(
                                    icon = Icons.Rounded.Spellcheck,
                                    contentDescription = "NPTAi sửa chính tả",
                                    onClick = {
                                        nptAiInitialTab = 1
                                        showNptAiDialog = true
                                        viewModel.runNptAiSpellCheck()
                                    },
                                    tag = "nptai_spell_quick_button"
                                )
                            }
                        }
                    }

                    // Word Status Bar
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.clickable { showStatsDialog = true }
                                ) {
                                    Text(
                                        text = "Trang ${uiState.stats.estimatedPages}",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    Text(
                                        text = "${uiState.stats.words} từ",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (isWide) {
                                        Text(
                                            text = "${uiState.stats.charsWithSpaces} ký tự",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                val docPage = uiState.document
                                if (docPage != null) {
                                    Surface(
                                        onClick = { viewModel.togglePageOrientation() },
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                        modifier = Modifier.testTag("status_orientation_toggle")
                                    ) {
                                        Text(
                                            text = "${docPage.pageSize.name} ${if (docPage.orientation == PageOrientation.LANDSCAPE) "Ngang" else "Dọc"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            if (uiState.focusMode) {
                                TextButton(onClick = { viewModel.toggleFocusMode() }) {
                                    Text("Thoát chế độ tập trung", style = MaterialTheme.typography.labelSmall)
                                }
                            } else if (isWide) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.width(190.dp)
                                ) {
                                    Slider(
                                        value = uiState.zoomScale,
                                        onValueChange = viewModel::setZoomScale,
                                        valueRange = 0.75f..1.45f,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "${(uiState.zoomScale * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            } else {
                                Text(
                                    text = "Thu phóng ${(uiState.zoomScale * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.clickable {
                                        val next = if (uiState.zoomScale >= 1.25f) 0.9f else uiState.zoomScale + 0.15f
                                        viewModel.setZoomScale(next)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                uiState.errorMessage != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = uiState.errorMessage ?: "Không thể mở tài liệu",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                uiState.document != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            if (uiState.showOutlinePane && isWide) {
                                OutlineNavigationPane(
                                    blocks = uiState.blocks,
                                    onSelectHeading = { viewModel.focusBlock(it) },
                                    onClose = { viewModel.toggleOutlinePane() }
                                )
                            }
                            PaperCanvas(
                                doc = uiState.document!!,
                                blocks = uiState.blocks,
                                focusedBlockId = uiState.focusedBlockId,
                                selectionStart = uiState.selectionStart,
                                selectionEnd = uiState.selectionEnd,
                                selectionVersion = uiState.selectionVersion,
                                zoomScale = uiState.zoomScale,
                                readingMode = uiState.readingMode,
                                findQuery = uiState.findQuery,
                                matchCase = uiState.matchCase,
                                viewModel = viewModel,
                                onEditImage = { editingImageBlock = it },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }

                        FloatingFormatToolbar(
                            visible = showFloatingToolbar && !uiState.readingMode,
                            activeFormat = uiState.activeFormat,
                            resetPositionSignal = floatingResetSignal,
                            onToggleBold = viewModel::toggleBold,
                            onToggleItalic = viewModel::toggleItalic,
                            onToggleUnderline = viewModel::toggleUnderline,
                            onSelectTextColor = viewModel::setTextColor,
                            onOpenMoreColors = { showTextColorDialog = true },
                            onClose = { showFloatingToolbar = false }
                        )
                    }
                }
            }
        }
    }

    // Dialogs
    if (showTableDialog) {
        InsertTableDialog(
            onConfirm = { r, c -> viewModel.insertTable(r, c) },
            onDismiss = { showTableDialog = false }
        )
    }
    if (showLinkDialog) {
        InsertLinkDialog(
            onConfirm = { lbl, url -> viewModel.insertTextAtCursor(lbl, linkUrl = url) },
            onDismiss = { showLinkDialog = false }
        )
    }
    if (showSymbolDialog) {
        SpecialSymbolsDialog(
            onInsert = { sym -> viewModel.insertTextAtCursor(sym) },
            onDismiss = { showSymbolDialog = false }
        )
    }
    if (showTextColorDialog) {
        ColorPickerDialog(
            title = "Chọn màu chữ",
            colors = listOf(
                "" to "Mặc định",
                "#0F172A" to "Đen mực",
                "#1B56DB" to "Xanh Word",
                "#DC2626" to "Đỏ",
                "#16A34A" to "Xanh lá",
                "#D97706" to "Cam",
                "#7C3AED" to "Tím",
                "#475569" to "Xám"
            ),
            onSelect = { viewModel.setTextColor(it) },
            onDismiss = { showTextColorDialog = false }
        )
    }
    if (showHighlightDialog) {
        ColorPickerDialog(
            title = "Chọn màu tô sáng (Highlight)",
            colors = listOf(
                "" to "Không màu",
                "#FEF08A" to "Vàng",
                "#BBF7D0" to "Xanh lá",
                "#BAE6FD" to "Xanh dương",
                "#FBCFE8" to "Hồng",
                "#E9D5FF" to "Tím nhạt"
            ),
            onSelect = { viewModel.setHighlightColor(it) },
            onDismiss = { showHighlightDialog = false }
        )
    }
    if (showHeaderFooterDialog) {
        val doc = uiState.document
        HeaderFooterDialog(
            initialHeader = doc?.headerText ?: "",
            initialFooter = doc?.footerText ?: "",
            initialShowPageNumbers = doc?.showPageNumbers ?: true,
            onConfirm = { h, f, showNum ->
                viewModel.updateLayout(headerText = h, footerText = f, showPageNumbers = showNum)
            },
            onDismiss = { showHeaderFooterDialog = false }
        )
    }
    if (showStatsDialog) {
        DocumentStatsDialog(
            stats = uiState.stats,
            onDismiss = { showStatsDialog = false }
        )
    }
    if (showCommentsDialog) {
        CommentsDialog(
            comments = comments,
            onAddComment = viewModel::addComment,
            onToggleResolved = viewModel::toggleCommentResolved,
            onDeleteComment = viewModel::deleteComment,
            onDismiss = { showCommentsDialog = false }
        )
    }
    if (showHistoryDialog) {
        VersionHistoryDialog(
            revisions = revisions,
            onSaveNew = viewModel::saveVersionSnapshot,
            onRestore = viewModel::restoreRevision,
            onDismiss = { showHistoryDialog = false }
        )
    }
    editingImageBlock?.let { imgBlock ->
        ImageOptionsDialog(
            block = imgBlock,
            onSave = { w, a, cap -> viewModel.updateImageConfig(imgBlock.blockId, w, a, cap) },
            onDelete = { viewModel.deleteBlock(imgBlock.blockId) },
            onDismiss = { editingImageBlock = null }
        )
    }
    if (showNptAiDialog) {
        NptAiAssistantDialog(
            initialTabIndex = nptAiInitialTab,
            nptAiState = nptAiState,
            onRunDraft = viewModel::runNptAiDraft,
            onInsertDraft = viewModel::insertAiDraftIntoDocument,
            onRunSpellCheck = viewModel::runNptAiSpellCheck,
            onApplySingleSpellFix = viewModel::applySingleSpellFix,
            onApplyAllSpellFixes = viewModel::applyAllSpellFixes,
            onRunSearch = viewModel::runNptSearch,
            onInsertSearchResult = viewModel::insertSearchReferenceIntoDocument,
            onResetState = viewModel::resetNptAiState,
            onDismiss = {
                showNptAiDialog = false
                viewModel.resetNptAiState()
            }
        )
    }
}

@Composable
private fun FindAndReplaceBar(
    findQuery: String,
    replaceQuery: String,
    matchCase: Boolean,
    onUpdateParams: (String, String, Boolean) -> Unit,
    onReplaceNext: () -> Unit,
    onReplaceAll: () -> Unit,
    onClose: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = findQuery,
                    onValueChange = { onUpdateParams(it, replaceQuery, matchCase) },
                    placeholder = { Text("Tìm kiếm...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = replaceQuery,
                    onValueChange = { onUpdateParams(findQuery, it, matchCase) },
                    placeholder = { Text("Thay thế bằng...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Đóng tìm kiếm")
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { onUpdateParams(findQuery, replaceQuery, !matchCase) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (matchCase) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "Phân biệt hoa/thường",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onReplaceNext) { Text("Thay 1") }
                TextButton(onClick = onReplaceAll) { Text("Thay tất cả") }
            }
        }
    }
}

@Composable
private fun OutlineNavigationPane(
    blocks: List<DocumentBlock>,
    onSelectHeading: (String) -> Unit,
    onClose: () -> Unit
) {
    val headings = remember(blocks) {
        blocks.filter {
            it.type == BlockType.PARAGRAPH &&
                it.style in listOf(
                    ParagraphStyleType.TITLE,
                    ParagraphStyleType.HEADING_1,
                    ParagraphStyleType.HEADING_2,
                    ParagraphStyleType.HEADING_3
                ) &&
                it.text.isNotBlank()
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .width(240.dp)
            .fillMaxHeight()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Ngăn điều hướng",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Đóng ngăn điều hướng")
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
            if (headings.isEmpty()) {
                Text(
                    text = "Áp dụng kiểu Tiêu đề 1–3 để tự động tạo mục lục tài liệu.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(headings, key = { it.blockId }) { h ->
                        val indent = when (h.style) {
                            ParagraphStyleType.HEADING_2 -> 12.dp
                            ParagraphStyleType.HEADING_3 -> 24.dp
                            else -> 0.dp
                        }
                        Text(
                            text = h.text,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (h.style == ParagraphStyleType.HEADING_1 || h.style == ParagraphStyleType.TITLE) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectHeading(h.blockId) }
                                .padding(start = indent, top = 4.dp, bottom = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

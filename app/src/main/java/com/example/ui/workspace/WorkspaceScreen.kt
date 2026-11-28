package com.example.ui.workspace

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddToDrive
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.auth.signOutUser
import com.example.data.LocalPresentationStore
import com.example.drive.DriveAndFileHelper
import com.example.drive.ImportedDriveFile
import com.example.export.DocumentExporter
import com.example.model.CloudDocument
import com.example.model.DocumentTemplates
import com.example.model.PresentationDeck
import com.example.model.PresentationTemplate
import com.example.model.PresentationTemplates
import com.example.model.WordTemplate
import com.example.ui.pdf.PdfSessionHolder
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.SyncAmber
import com.example.ui.theme.SyncGreen
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceScreen(
    viewModel: WorkspaceViewModel,
    isGuestMode: Boolean = false,
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    onChangeThemeMode: (AppThemeMode) -> Unit = {},
    onRequestSignIn: () -> Unit = {},
    onOpenDocument: (String) -> Unit,
    onOpenDocumentWithAi: (String) -> Unit = onOpenDocument,
    onOpenPresentation: (String) -> Unit = {},
    onOpenPdfReader: () -> Unit = {},
    onOpenNptSearch: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val user = Firebase.auth.currentUser
    val presentationStore = remember(context) { LocalPresentationStore.getInstance(context) }

    val uiState by viewModel.filteredState.collectAsStateWithLifecycle()
    val presentations by presentationStore.observeDecks().collectAsStateWithLifecycle(initialValue = emptyList())
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val selectedPreviewDocId by viewModel.selectedPreviewDocId.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var activeWorkspaceTab by remember { mutableStateOf("word") }
    var showTemplatesDialog by remember { mutableStateOf(false) }
    var showSlideTemplatesDialog by remember { mutableStateOf(false) }
    var showAccountMenu by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var docPendingRename by remember { mutableStateOf<CloudDocument?>(null) }
    var docPendingDriveSave by remember { mutableStateOf<CloudDocument?>(null) }
    var deckPendingDriveSave by remember { mutableStateOf<PresentationDeck?>(null) }

    val saveWordPdfToDriveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        val targetDoc = docPendingDriveSave
        docPendingDriveSave = null
        if (uri != null && targetDoc != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    DriveAndFileHelper.writeDocumentPdfToUri(context, targetDoc, uri)
                }
                snackbarHostState.showSnackbar(
                    if (ok) "Đã lưu \"${targetDoc.title}.pdf\" lên Google Drive / Thiết bị"
                    else "Không thể lưu PDF lên Google Drive."
                )
            }
        }
    }

    val saveDeckPdfToDriveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        val targetDeck = deckPendingDriveSave
        deckPendingDriveSave = null
        if (uri != null && targetDeck != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    DriveAndFileHelper.writeDeckPdfToUri(context, targetDeck, uri)
                }
                snackbarHostState.showSnackbar(
                    if (ok) "Đã lưu slide \"${targetDeck.title}.pdf\" lên Google Drive / Thiết bị"
                    else "Không thể lưu PowerPoint PDF."
                )
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val imported = withContext(Dispatchers.IO) {
                    DriveAndFileHelper.readImportedDriveFile(context, uri)
                }
                when (imported) {
                    is ImportedDriveFile.WordDocument -> {
                        viewModel.importDocument(imported.title, imported.blocks, onOpenDocument)
                    }
                    is ImportedDriveFile.PowerPointDeck -> {
                        val deckId = presentationStore.createImportedDeck(imported.title, imported.slides)
                        onOpenPresentation(deckId)
                    }
                    is ImportedDriveFile.PdfFile -> {
                        PdfSessionHolder.activeUri = imported.uri
                        PdfSessionHolder.activeTitle = imported.title
                        onOpenPdfReader()
                    }
                    null -> {
                        snackbarHostState.showSnackbar("Không thể đọc định dạng tệp đã chọn.")
                    }
                }
            }
        }
    }

    LaunchedEffect(actionMessage) {
        val msg = actionMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearMessage()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isMediumOrExpanded = maxWidth >= 680.dp
        val isExpandedDesktop = maxWidth >= 1000.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f)
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = Color(0xFFFEFFFF),
                                shape = CircleShape,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_wnt_logo),
                                    contentDescription = "Logo WNT",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .padding(4.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "WNT | Trình Chỉnh sửa, Xem & Soạn Thảo Word.",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = if (!isGuestMode) {
                                        Modifier.clickable { viewModel.triggerManualSync() }
                                    } else {
                                        Modifier
                                    }
                                ) {
                                    val (statusIcon, statusLabel, statusTint) = when {
                                        isGuestMode -> Triple(
                                            Icons.Rounded.PhoneAndroid,
                                            "Word • PowerPoint • PDF • Google Drive",
                                            MaterialTheme.colorScheme.primary
                                        )
                                        !isOnline && pendingSyncCount > 0 -> Triple(
                                            Icons.Rounded.CloudQueue,
                                            "Ngoại tuyến • $pendingSyncCount tệp chờ đồng bộ",
                                            SyncAmber
                                        )
                                        !isOnline -> Triple(
                                            Icons.Rounded.CloudOff,
                                            "Ngoại tuyến • Đã lưu bộ nhớ đệm",
                                            SyncAmber
                                        )
                                        pendingSyncCount > 0 -> Triple(
                                            Icons.Rounded.CloudSync,
                                            "Đang đồng bộ $pendingSyncCount thay đổi...",
                                            MaterialTheme.colorScheme.primary
                                        )
                                        else -> Triple(
                                            Icons.Rounded.CloudDone,
                                            "Đám mây & Drive • NPTAi",
                                            SyncGreen
                                        )
                                    }
                                    Icon(
                                        imageVector = statusIcon,
                                        contentDescription = null,
                                        tint = statusTint,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = statusLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusTint,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        if (isGuestMode) {
                            TextButton(
                                onClick = onRequestSignIn,
                                modifier = Modifier.testTag("guest_sign_in_button")
                            ) {
                                Text("Đăng nhập")
                            }
                        }
                        IconButton(
                            onClick = { showThemeDialog = true },
                            modifier = Modifier.testTag("theme_mode_button")
                        ) {
                            Icon(
                                imageVector = when (themeMode) {
                                    AppThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                                    AppThemeMode.LIGHT -> Icons.Rounded.LightMode
                                    AppThemeMode.DARK -> Icons.Rounded.DarkMode
                                },
                                contentDescription = "Chế độ sáng / tối",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = {
                                importLauncher.launch(
                                    arrayOf(
                                        "application/pdf",
                                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                        "text/plain",
                                        "text/markdown",
                                        "text/html",
                                        "*/*"
                                    )
                                )
                            },
                            modifier = Modifier.testTag("import_doc_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileUpload,
                                contentDescription = "Mở từ Google Drive / Thiết bị (Word, PPTX, PDF)"
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showAccountMenu = true },
                                modifier = Modifier.testTag("account_menu_button")
                            ) {
                                if (!isGuestMode && user?.photoUrl != null) {
                                    AsyncImage(
                                        model = user.photoUrl,
                                        contentDescription = "Tài khoản Google",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = if (isGuestMode) "Tài khoản khách" else "Tài khoản Google"
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showAccountMenu,
                                onDismissRequest = { showAccountMenu = false }
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                    Text(
                                        text = if (isGuestMode) "Chế độ cục bộ (Chưa đăng nhập)" else (user?.displayName ?: "Người dùng Google"),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (isGuestMode) "Tài liệu đang lưu an toàn trên thiết bị" else (user?.email ?: ""),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Chế độ sáng/tối: ${themeMode.label}") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = when (themeMode) {
                                                AppThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                                                AppThemeMode.LIGHT -> Icons.Rounded.LightMode
                                                AppThemeMode.DARK -> Icons.Rounded.DarkMode
                                            },
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showAccountMenu = false
                                        showThemeDialog = true
                                    },
                                    modifier = Modifier.testTag("theme_mode_menu_item")
                                )
                                if (isGuestMode) {
                                    DropdownMenuItem(
                                        text = { Text("Đăng nhập Google để đồng bộ") },
                                        leadingIcon = {
                                            Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null)
                                        },
                                        onClick = {
                                            showAccountMenu = false
                                            onRequestSignIn()
                                        },
                                        modifier = Modifier.testTag("sign_in_menu_item")
                                    )
                                } else {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.sign_out)) },
                                        leadingIcon = {
                                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                                        },
                                        onClick = {
                                            showAccountMenu = false
                                            signOutUser(credentialManager, scope)
                                        },
                                        modifier = Modifier.testTag("sign_out_menu_item")
                                    )
                                }
                            }
                        }
                    }
                )
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = {
                        if (activeWorkspaceTab == "slides") {
                            showSlideTemplatesDialog = true
                        } else {
                            showTemplatesDialog = true
                        }
                    },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = {
                        Text(
                            if (activeWorkspaceTab == "slides") "Tạo PowerPoint"
                            else stringResource(R.string.new_document)
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .testTag("new_document_fab")
                )
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isMediumOrExpanded) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.height(12.dp))
                        WorkspaceFilter.entries.forEach { filter ->
                            val icon = when (filter) {
                                WorkspaceFilter.ALL -> Icons.Rounded.Article
                                WorkspaceFilter.STARRED -> Icons.Rounded.Star
                                WorkspaceFilter.WORK -> Icons.Rounded.Work
                                WorkspaceFilter.STUDY -> Icons.Rounded.School
                                WorkspaceFilter.PERSONAL -> Icons.Rounded.Person
                                WorkspaceFilter.TRASH -> Icons.Rounded.Delete
                            }
                            NavigationRailItem(
                                selected = selectedFilter == filter,
                                onClick = { viewModel.setFilter(filter) },
                                icon = { Icon(icon, contentDescription = filter.label) },
                                label = { Text(filter.label, maxLines = 1) }
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    // Search + Filter Chips
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.78f))
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = viewModel::setSearchQuery,
                            placeholder = { Text(stringResource(R.string.search_documents_hint)) },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Xóa tìm kiếm")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_documents_input")
                        )

                        if (!isMediumOrExpanded && activeWorkspaceTab == "word") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(WorkspaceFilter.entries) { filter ->
                                    FilterChip(
                                        selected = selectedFilter == filter,
                                        onClick = { viewModel.setFilter(filter) },
                                        label = { Text(filter.label) }
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                    val wordDocsCount = (uiState as? WorkspaceUiState.Success)?.documents?.size ?: 0
                    val launchImportPicker: () -> Unit = {
                        importLauncher.launch(
                            arrayOf(
                                "application/pdf",
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                "text/plain",
                                "text/html",
                                "*/*"
                            )
                        )
                    }
                    val launchDriveAppAction: () -> Unit = {
                        if (!DriveAndFileHelper.openGoogleDriveApp(context)) {
                            scope.launch {
                                snackbarHostState.showSnackbar("Không tìm thấy ứng dụng Google Drive.")
                            }
                        }
                    }

                    @Composable
                    fun HomeLaunchpadBlock() {
                        WorkspaceFeatureLaunchpad(
                            activeWorkspaceTab = activeWorkspaceTab,
                            presentationsCount = presentations.size,
                            wordCount = wordDocsCount,
                            onSelectWord = { activeWorkspaceTab = "word" },
                            onSelectSlides = { activeWorkspaceTab = "slides" },
                            onCreateNewWord = { showTemplatesDialog = true },
                            onCreateNewSlides = { showSlideTemplatesDialog = true },
                            onOpenPdfReader = onOpenPdfReader,
                            onOpenNptSearch = onOpenNptSearch,
                            onOpenNptAiAssistant = {
                                viewModel.createFromTemplate(
                                    DocumentTemplates.all.first(),
                                    onCreated = onOpenDocumentWithAi
                                )
                            },
                            onOpenFromDrive = launchImportPicker,
                            onLaunchDriveApp = launchDriveAppAction
                        )
                    }

                    if (activeWorkspaceTab == "slides") {
                        val filteredDecks = remember(presentations, searchQuery) {
                            if (searchQuery.isBlank()) presentations
                            else presentations.filter {
                                it.title.contains(searchQuery, ignoreCase = true) ||
                                    it.slides.any { s ->
                                        s.title.contains(searchQuery, ignoreCase = true) ||
                                            s.body.contains(searchQuery, ignoreCase = true)
                                    }
                            }
                        }
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (searchQuery.isBlank()) {
                                item(key = "home_hub_slides") {
                                    HomeLaunchpadBlock()
                                }
                                item(key = "slide_templates_strip") {
                                    LargeSlideTemplatesStrip(
                                        onSelectTemplate = { tmpl ->
                                            scope.launch {
                                                val deckId = presentationStore.createFromTemplate(tmpl)
                                                onOpenPresentation(deckId)
                                            }
                                        }
                                    )
                                }
                            }
                            item(key = "slides_section_header") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Bài thuyết trình PowerPoint (${filteredDecks.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (filteredDecks.isEmpty()) {
                                item(key = "empty_slides") {
                                    Card(
                                        shape = RoundedCornerShape(18.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(24.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Slideshow,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(52.dp)
                                            )
                                            Text(
                                                text = "Chưa có bài thuyết trình PowerPoint",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Button(onClick = { showSlideTemplatesDialog = true }) {
                                                Icon(Icons.Rounded.Add, null)
                                                Spacer(Modifier.width(6.dp))
                                                Text("Tạo bài thuyết trình mới")
                                            }
                                        }
                                    }
                                }
                            } else {
                                items(filteredDecks, key = { it.id }) { deck ->
                                    LargePresentationDeckCard(
                                        deck = deck,
                                        onOpen = { onOpenPresentation(deck.id) },
                                        onSavePdfToDrive = {
                                            deckPendingDriveSave = deck
                                            saveDeckPdfToDriveLauncher.launch("${deck.title}.pdf")
                                        },
                                        onDelete = {
                                            scope.launch { presentationStore.deleteDeck(deck.id) }
                                        }
                                    )
                                }
                            }
                            item { Spacer(Modifier.height(76.dp)) }
                        }
                    } else {
                        when (val state = uiState) {
                            is WorkspaceUiState.Loading -> {
                                LazyColumn(
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    if (searchQuery.isBlank()) {
                                        item { HomeLaunchpadBlock() }
                                    }
                                    item {
                                        Box(
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(32.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator()
                                        }
                                    }
                                }
                            }
                            is WorkspaceUiState.Error -> {
                                LazyColumn(
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    if (searchQuery.isBlank()) {
                                        item { HomeLaunchpadBlock() }
                                    }
                                    item {
                                        Card(
                                            colors = CardDefaults.cardColors(
                                                containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.08f)
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = state.message,
                                                color = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.padding(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            is WorkspaceUiState.Success -> {
                                if (isMediumOrExpanded) {
                                    LazyVerticalGrid(
                                        columns = GridCells.Adaptive(minSize = 280.dp),
                                        contentPadding = PaddingValues(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        if (searchQuery.isBlank() && selectedFilter != WorkspaceFilter.TRASH) {
                                            item(span = { GridItemSpan(maxLineSpan) }, key = "home_hub_grid") {
                                                HomeLaunchpadBlock()
                                            }
                                            item(span = { GridItemSpan(maxLineSpan) }, key = "recent_drafts_grid") {
                                                RecentDraftsStrip(
                                                    docs = state.documents,
                                                    onOpenDocument = onOpenDocument
                                                )
                                            }
                                            item(span = { GridItemSpan(maxLineSpan) }, key = "word_templates_grid") {
                                                LargeWordTemplatesStrip(
                                                    onSelectTemplate = { tmpl ->
                                                        viewModel.createFromTemplate(tmpl, onCreated = onOpenDocument)
                                                    }
                                                )
                                            }
                                        }
                                        item(span = { GridItemSpan(maxLineSpan) }, key = "word_header_grid") {
                                            Text(
                                                text = "${selectedFilter.label} (${state.documents.size})",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        if (state.documents.isEmpty()) {
                                            item(span = { GridItemSpan(maxLineSpan) }, key = "word_empty_grid") {
                                                EmptyWorkspaceState(
                                                    isTrash = selectedFilter == WorkspaceFilter.TRASH,
                                                    onCreateBlank = {
                                                        viewModel.createFromTemplate(
                                                            DocumentTemplates.all.first(),
                                                            onCreated = onOpenDocument
                                                        )
                                                    },
                                                    onBrowseTemplates = { showTemplatesDialog = true }
                                                )
                                            }
                                        } else {
                                            items(state.documents, key = { it.id }) { doc ->
                                                DocumentCard(
                                                    doc = doc,
                                                    isSelected = selectedPreviewDocId == doc.id,
                                                    onClick = {
                                                        if (isExpandedDesktop) {
                                                            viewModel.selectPreviewDoc(doc.id)
                                                        } else {
                                                            onOpenDocument(doc.id)
                                                        }
                                                    },
                                                    onOpen = { onOpenDocument(doc.id) },
                                                    onToggleStar = { viewModel.toggleStar(doc) },
                                                    onSavePdfToDrive = {
                                                        docPendingDriveSave = doc
                                                        saveWordPdfToDriveLauncher.launch("${doc.title}.pdf")
                                                    },
                                                    onRename = { docPendingRename = doc },
                                                    onDuplicate = { viewModel.duplicateDocument(doc, onOpenDocument) },
                                                    onTrash = { viewModel.moveToTrash(doc) },
                                                    onRestore = { viewModel.restoreFromTrash(doc) },
                                                    onDeleteForever = { viewModel.deletePermanently(doc) }
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    LazyColumn(
                                        contentPadding = PaddingValues(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        if (searchQuery.isBlank() && selectedFilter != WorkspaceFilter.TRASH) {
                                            item(key = "home_hub_phone") {
                                                HomeLaunchpadBlock()
                                            }
                                            item(key = "recent_drafts_phone") {
                                                RecentDraftsStrip(
                                                    docs = state.documents,
                                                    onOpenDocument = onOpenDocument
                                                )
                                            }
                                            item(key = "word_templates_phone") {
                                                LargeWordTemplatesStrip(
                                                    onSelectTemplate = { tmpl ->
                                                        viewModel.createFromTemplate(tmpl, onCreated = onOpenDocument)
                                                    }
                                                )
                                            }
                                        }
                                        item(key = "word_header_phone") {
                                            Text(
                                                text = "${selectedFilter.label} (${state.documents.size})",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        if (state.documents.isEmpty()) {
                                            item(key = "word_empty_phone") {
                                                EmptyWorkspaceState(
                                                    isTrash = selectedFilter == WorkspaceFilter.TRASH,
                                                    onCreateBlank = {
                                                        viewModel.createFromTemplate(
                                                            DocumentTemplates.all.first(),
                                                            onCreated = onOpenDocument
                                                        )
                                                    },
                                                    onBrowseTemplates = { showTemplatesDialog = true }
                                                )
                                            }
                                        } else {
                                            items(state.documents, key = { it.id }) { doc ->
                                                DocumentCard(
                                                    doc = doc,
                                                    isSelected = false,
                                                    onClick = { onOpenDocument(doc.id) },
                                                    onOpen = { onOpenDocument(doc.id) },
                                                    onToggleStar = { viewModel.toggleStar(doc) },
                                                    onSavePdfToDrive = {
                                                        docPendingDriveSave = doc
                                                        saveWordPdfToDriveLauncher.launch("${doc.title}.pdf")
                                                    },
                                                    onRename = { docPendingRename = doc },
                                                    onDuplicate = { viewModel.duplicateDocument(doc, onOpenDocument) },
                                                    onTrash = { viewModel.moveToTrash(doc) },
                                                    onRestore = { viewModel.restoreFromTrash(doc) },
                                                    onDeleteForever = { viewModel.deletePermanently(doc) }
                                                )
                                            }
                                        }
                                        item { Spacer(Modifier.height(76.dp)) }
                                    }
                                }
                            }
                        }
                    }
                }

                // Desktop/Tablet Supporting Preview Pane
                if (isExpandedDesktop && activeWorkspaceTab == "word" && uiState is WorkspaceUiState.Success) {
                    val docs = (uiState as WorkspaceUiState.Success).documents
                    val previewDoc = docs.firstOrNull { it.id == selectedPreviewDocId } ?: docs.firstOrNull()
                    if (previewDoc != null) {
                        DocumentDesktopPreviewPane(
                            doc = previewDoc,
                            onOpen = { onOpenDocument(previewDoc.id) },
                            onPrintPdf = { DocumentExporter.printOrSavePdf(context, previewDoc) },
                            onSavePdfToDrive = {
                                docPendingDriveSave = previewDoc
                                saveWordPdfToDriveLauncher.launch("${previewDoc.title}.pdf")
                            }
                        )
                    }
                }
            }
        }
    }

    if (showTemplatesDialog) {
        TemplateGalleryDialog(
            onDismiss = { showTemplatesDialog = false },
            onSelectTemplate = { template, title ->
                showTemplatesDialog = false
                viewModel.createFromTemplate(template, customTitle = title, onCreated = onOpenDocument)
            }
        )
    }

    if (showSlideTemplatesDialog) {
        PresentationTemplateDialog(
            onDismiss = { showSlideTemplatesDialog = false },
            onSelectTemplate = { template, title ->
                showSlideTemplatesDialog = false
                scope.launch {
                    val deckId = presentationStore.createFromTemplate(template, customTitle = title)
                    onOpenPresentation(deckId)
                }
            }
        )
    }

    if (showThemeDialog) {
        ThemeModePickerDialog(
            currentMode = themeMode,
            onSelectMode = { mode ->
                onChangeThemeMode(mode)
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false }
        )
    }

    docPendingRename?.let { target ->
        RenameMoveDialog(
            doc = target,
            onDismiss = { docPendingRename = null },
            onConfirm = { newTitle, newFolder ->
                docPendingRename = null
                viewModel.renameAndMove(target, newTitle, newFolder)
            }
        )
    }
}

@Composable
private fun DocumentCard(
    doc: CloudDocument,
    isSelected: Boolean,
    onClick: () -> Unit,
    onOpen: () -> Unit,
    onToggleStar: () -> Unit,
    onSavePdfToDrive: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onTrash: () -> Unit,
    onRestore: () -> Unit,
    onDeleteForever: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }
    val dateText = (doc.updatedAt ?: doc.createdAt)?.toDate()?.let { dateFormat.format(it) } ?: "Vừa xong"

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.90f)
            }
        ),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("document_card_${doc.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = doc.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${doc.folder} • ${doc.wordCount} từ • $dateText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onToggleStar) {
                    Icon(
                        imageVector = if (doc.starred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = if (doc.starred) "Bỏ yêu thích" else "Đánh dấu yêu thích",
                        tint = if (doc.starred) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Tùy chọn tài liệu")
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        if (!doc.trashed) {
                            DropdownMenuItem(
                                text = { Text("Mở trình soạn thảo") },
                                leadingIcon = { Icon(Icons.Rounded.Description, null) },
                                onClick = { menuExpanded = false; onOpen() }
                            )
                            DropdownMenuItem(
                                text = { Text("Lưu PDF lên Google Drive") },
                                leadingIcon = { Icon(Icons.Rounded.AddToDrive, null) },
                                onClick = { menuExpanded = false; onSavePdfToDrive() }
                            )
                            DropdownMenuItem(
                                text = { Text("Đổi tên & Thư mục") },
                                leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, null) },
                                onClick = { menuExpanded = false; onRename() }
                            )
                            DropdownMenuItem(
                                text = { Text("Nhân bản") },
                                leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                                onClick = { menuExpanded = false; onDuplicate() }
                            )
                            DropdownMenuItem(
                                text = { Text("Chuyển vào thùng rác") },
                                leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                                onClick = { menuExpanded = false; onTrash() }
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text("Khôi phục") },
                                leadingIcon = { Icon(Icons.Rounded.RestoreFromTrash, null) },
                                onClick = { menuExpanded = false; onRestore() }
                            )
                            DropdownMenuItem(
                                text = { Text("Xóa vĩnh viễn") },
                                leadingIcon = { Icon(Icons.Rounded.DeleteForever, null) },
                                onClick = { menuExpanded = false; onDeleteForever() }
                            )
                        }
                    }
                }
            }

            if (doc.plainTextPreview.isNotBlank()) {
                Text(
                    text = doc.plainTextPreview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DocumentDesktopPreviewPane(
    doc: CloudDocument,
    onOpen: () -> Unit,
    onPrintPdf: () -> Unit,
    onSavePdfToDrive: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .width(340.dp)
            .fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Xem trước nhanh",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = doc.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Folder, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(doc.folder, style = MaterialTheme.typography.bodyMedium)
                Text("• ${doc.pageSize.name} • ${doc.wordCount} từ", style = MaterialTheme.typography.bodyMedium)
            }
            HorizontalDivider()
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Text(
                    text = doc.plainTextPreview.ifBlank { "(Tài liệu chưa có nội dung)" },
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp)
                )
            }
            Button(
                onClick = onOpen,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Mở soạn thảo")
            }
            OutlinedButton(
                onClick = onPrintPdf,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Xuất PDF / In")
            }
            OutlinedButton(
                onClick = onSavePdfToDrive,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Rounded.AddToDrive, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Lưu PDF lên Drive")
            }
        }
    }
}

@Composable
private fun EmptyWorkspaceState(
    isTrash: Boolean,
    onCreateBlank: () -> Unit,
    onBrowseTemplates: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_docs),
            contentDescription = "Không có tài liệu",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .widthIn(max = 260.dp)
                .height(180.dp)
                .clip(RoundedCornerShape(20.dp))
        )
        Spacer(Modifier.height(18.dp))
        Text(
            text = if (isTrash) "Thùng rác trống" else stringResource(R.string.empty_documents_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (isTrash) {
                "Các tài liệu bạn chuyển vào thùng rác sẽ xuất hiện tại đây để khôi phục khi cần."
            } else {
                stringResource(R.string.empty_documents_subtitle)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(max = 380.dp)
        )
        if (!isTrash) {
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onCreateBlank) {
                    Icon(Icons.Rounded.Add, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Tạo trang trắng")
                }
                OutlinedButton(onClick = onBrowseTemplates) {
                    Text("Chọn mẫu Word")
                }
            }
        }
    }
}

@Composable
private fun TemplateGalleryDialog(
    onDismiss: () -> Unit,
    onSelectTemplate: (WordTemplate, String?) -> Unit
) {
    var customTitle by remember { mutableStateOf("") }
    var chosen by remember { mutableStateOf(DocumentTemplates.all.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tạo tài liệu mới từ mẫu") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = customTitle,
                    onValueChange = { customTitle = it },
                    label = { Text("Tên tài liệu (tùy chọn)") },
                    placeholder = { Text(chosen.defaultTitle) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier.height(280.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(DocumentTemplates.all) { template ->
                        val selected = chosen.id == template.id
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = if (selected) {
                                BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                            } else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { chosen = template }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${template.name} (${template.category})",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = template.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSelectTemplate(chosen, customTitle.ifBlank { null }) },
                modifier = Modifier.testTag("confirm_create_template")
            ) {
                Text("Tạo ngay")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        }
    )
}

@Composable
private fun RenameMoveDialog(
    doc: CloudDocument,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var title by remember { mutableStateOf(doc.title) }
    var folder by remember { mutableStateOf(doc.folder) }
    val presetFolders = listOf("Chung", "Công việc", "Học tập", "Cá nhân")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Đổi tên & Thư mục") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Tiêu đề tài liệu") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Chọn thư mục:", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(presetFolders) { f ->
                        FilterChip(
                            selected = folder == f,
                            onClick = { folder = f },
                            label = { Text(f) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(title, folder) }) {
                Text("Lưu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        }
    )
}


@Composable
private fun PresentationTemplateDialog(
    onDismiss: () -> Unit,
    onSelectTemplate: (PresentationTemplate, String?) -> Unit
) {
    var customTitle by remember { mutableStateOf("") }
    var chosen by remember { mutableStateOf(PresentationTemplates.all.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tạo bài thuyết trình PowerPoint") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = customTitle,
                    onValueChange = { customTitle = it },
                    label = { Text("Tên bài thuyết trình (tùy chọn)") },
                    placeholder = { Text(chosen.name) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier.height(240.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(PresentationTemplates.all) { template ->
                        val selected = chosen.id == template.id
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = if (selected) {
                                BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                            } else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { chosen = template }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.Slideshow,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = template.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = template.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSelectTemplate(chosen, customTitle.ifBlank { null }) },
                modifier = Modifier.testTag("confirm_create_presentation")
            ) {
                Text("Tạo Slide")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        }
    )
}

@Composable
private fun ThemeModePickerDialog(
    currentMode: AppThemeMode,
    onSelectMode: (AppThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chế độ nền & Sáng / Tối") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Mặc định nền xanh trời nhạt có hologram khi sáng, hoặc tự động chuyển tối theo điện thoại để tiết kiệm pin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AppThemeMode.entries.forEach { mode ->
                    val selected = mode == currentMode
                    val icon = when (mode) {
                        AppThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                        AppThemeMode.LIGHT -> Icons.Rounded.LightMode
                        AppThemeMode.DARK -> Icons.Rounded.DarkMode
                    }
                    Surface(
                        onClick = { onSelectMode(mode) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        border = if (selected) {
                            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                        } else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("theme_option_${mode.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = mode.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Đang chọn",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Đóng") }
        }
    )
}


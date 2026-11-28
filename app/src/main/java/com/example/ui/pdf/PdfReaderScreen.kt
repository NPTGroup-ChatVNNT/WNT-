package com.example.ui.pdf

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddToDrive
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.drive.DriveAndFileHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

object PdfSessionHolder {
    var activeUri: Uri? by mutableStateOf(null)
    var activeTitle: String by mutableStateOf("Trình đọc PDF")
}

private class PdfRenderSession(
    val pfd: ParcelFileDescriptor,
    val renderer: PdfRenderer
) {
    val mutex = Mutex()
    val pageCount: Int get() = renderer.pageCount

    fun close() {
        try {
            renderer.close()
        } catch (_: Exception) {
        }
        try {
            pfd.close()
        } catch (_: Exception) {
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfReaderScreen(
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var currentUri by remember { mutableStateOf(PdfSessionHolder.activeUri) }
    var currentTitle by remember { mutableStateOf(PdfSessionHolder.activeTitle) }
    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    var nightMode by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var session by remember { mutableStateOf<PdfRenderSession?>(null) }

    val openPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            val title = DriveAndFileHelper.queryDisplayName(context, uri)
            PdfSessionHolder.activeUri = uri
            PdfSessionHolder.activeTitle = title
            currentUri = uri
            currentTitle = title
            loadError = null
        }
    }

    val saveToDriveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { targetUri: Uri? ->
        val src = currentUri
        if (targetUri != null && src != null) {
            scope.launch(Dispatchers.IO) {
                val ok = DriveAndFileHelper.copyUriToUri(context, src, targetUri)
                withContext(Dispatchers.Main) {
                    snackbarHostState.showSnackbar(
                        if (ok) "Đã lưu bản sao PDF lên Google Drive / Tệp" else "Không thể lưu tệp PDF"
                    )
                }
            }
        }
    }

    DisposableEffect(currentUri) {
        val uri = currentUri
        var createdSession: PdfRenderSession? = null
        if (uri != null) {
            try {
                val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                if (pfd != null) {
                    val renderer = PdfRenderer(pfd)
                    createdSession = PdfRenderSession(pfd, renderer)
                    session = createdSession
                    loadError = null
                } else {
                    session = null
                    loadError = "Không thể mở luồng tệp PDF đã chọn."
                }
            } catch (e: Exception) {
                session = null
                loadError = e.localizedMessage ?: "Tệp PDF không hợp lệ hoặc được bảo vệ mật khẩu."
            }
        } else {
            session = null
        }
        onDispose {
            createdSession?.close()
            if (session == createdSession) {
                session = null
            }
        }
    }

    BackHandler(onBack = onNavigateBack)

    val invertColorFilter = remember {
        ColorFilter.colorMatrix(
            androidx.compose.ui.graphics.ColorMatrix(
                floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    val listState = rememberLazyListState()
    val visiblePageIndex = listState.firstVisibleItemIndex + 1

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = if (nightMode) Color(0xFF090E17) else Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("pdf_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = currentTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val count = session?.pageCount ?: 0
                        Text(
                            text = if (count > 0) "Trang $visiblePageIndex / $count • Thu phóng ${(zoomScale * 100).toInt()}%" else "Trình đọc PDF WNT",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { openPdfLauncher.launch(arrayOf("application/pdf")) },
                        modifier = Modifier.testTag("pdf_open_drive_button")
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = "Mở PDF từ Drive / Máy")
                    }
                    if (currentUri != null) {
                        IconButton(
                            onClick = {
                                val fileName = if (currentTitle.endsWith(".pdf", true)) currentTitle else "$currentTitle.pdf"
                                saveToDriveLauncher.launch(fileName)
                            },
                            modifier = Modifier.testTag("pdf_save_drive_button")
                        ) {
                            Icon(Icons.Rounded.AddToDrive, contentDescription = "Lưu lên Google Drive")
                        }
                        IconButton(onClick = { nightMode = !nightMode }) {
                            Icon(
                                imageVector = if (nightMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = "Chế độ đọc ban đêm"
                            )
                        }
                        IconButton(
                            onClick = {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(Intent.EXTRA_STREAM, currentUri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Chia sẻ PDF"))
                            }
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Chia sẻ PDF")
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (session != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tổng ${session!!.pageCount} trang",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { zoomScale = max(0.8f, zoomScale - 0.2f) }) {
                                Icon(Icons.Rounded.ZoomOut, contentDescription = "Thu nhỏ PDF")
                            }
                            Text(
                                text = "${(zoomScale * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            IconButton(onClick = { zoomScale = min(2.2f, zoomScale + 0.2f) }) {
                                Icon(Icons.Rounded.ZoomIn, contentDescription = "Phóng to PDF")
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        val activeSession = session
        when {
            loadError != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(loadError!!, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(14.dp))
                        Button(onClick = { openPdfLauncher.launch(arrayOf("application/pdf")) }) {
                            Text("Chọn tệp PDF khác")
                        }
                    }
                }
            }
            activeSession == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.widthIn(max = 380.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(84.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.PictureAsPdf,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(44.dp)
                                )
                            }
                        }
                        Text(
                            text = "Trình đọc PDF WNT",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Mở, đọc và thu phóng tài liệu PDF trực tiếp từ Google Drive hoặc bộ nhớ thiết bị.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = { openPdfLauncher.launch(arrayOf("application/pdf")) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("pick_pdf_empty_button")
                        ) {
                            Icon(Icons.Rounded.AddToDrive, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Mở PDF từ Google Drive / Máy")
                        }
                    }
                }
            }
            else -> {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    items(activeSession.pageCount) { index ->
                        PdfPageCard(
                            session = activeSession,
                            pageIndex = index,
                            zoomScale = zoomScale,
                            colorFilter = if (nightMode) invertColorFilter else null
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPageCard(
    session: PdfRenderSession,
    pageIndex: Int,
    zoomScale: Float,
    colorFilter: ColorFilter?
) {
    var bitmap by remember(session, pageIndex, zoomScale) { mutableStateOf<Bitmap?>(null) }
    var aspectRatio by remember(session, pageIndex) { mutableFloatStateOf(0.707f) }

    LaunchedEffect(session, pageIndex, zoomScale) {
        val rendered = withContext(Dispatchers.IO) {
            session.mutex.withLock {
                try {
                    val page = session.renderer.openPage(pageIndex)
                    val targetW = (900 * zoomScale).toInt().coerceIn(480, 2000)
                    val ratio = page.width.toFloat() / max(1, page.height).toFloat()
                    aspectRatio = ratio
                    val targetH = max(1, (targetW / ratio).toInt())
                    val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()
                    bmp
                } catch (_: Exception) {
                    null
                }
            }
        }
        bitmap = rendered
    }

    Card(
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = (760 * zoomScale).dp)
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Trang PDF ${pageIndex + 1}",
                contentScale = ContentScale.FillWidth,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspectRatio)
                    .background(Color.White)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp))
            }
        }
    }
}

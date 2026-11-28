package com.example.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.editor.RichTextEngine
import com.example.model.DocumentBlock
import com.example.model.DocumentComment
import com.example.model.DocumentRevision
import com.example.model.DocumentStats
import com.example.model.TextAlignType
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorPickerDialog(
    title: String,
    colors: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                colors.forEach { (hex, name) ->
                    val parsed = RichTextEngine.parseHexColor(hex)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelect(hex); onDismiss() }
                            .padding(6.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = parsed ?: Color.Transparent,
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.size(34.dp)
                        ) {
                            if (parsed == null) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("×", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(name, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Đóng") }
        }
    )
}

@Composable
fun InsertTableDialog(
    onConfirm: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var rows by remember { mutableIntStateOf(3) }
    var cols by remember { mutableIntStateOf(3) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chèn bảng biểu") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Chọn nhanh kích thước hoặc tùy chỉnh số hàng & cột:", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2 to 2, 3 to 3, 4 to 4, 5 to 3).forEach { (r, c) ->
                        OutlinedButton(
                            onClick = { rows = r; cols = c },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)
                        ) {
                            Text("${r}×${c}")
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Số hàng: $rows", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { if (rows > 1) rows-- }) { Text("-") }
                            OutlinedButton(onClick = { if (rows < 15) rows++ }) { Text("+") }
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Số cột: $cols", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { if (cols > 1) cols-- }) { Text("-") }
                            OutlinedButton(onClick = { if (cols < 8) cols++ }) { Text("+") }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(rows, cols); onDismiss() }) {
                Text("Chèn bảng ${rows}×${cols}")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        }
    )
}

@Composable
fun InsertLinkDialog(
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var label by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chèn siêu liên kết") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Văn bản hiển thị") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Địa chỉ URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = url.isNotBlank(),
                onClick = {
                    val safeLabel = label.ifBlank { url }
                    onConfirm(safeLabel, url.trim())
                    onDismiss()
                }
            ) { Text("Chèn") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpecialSymbolsDialog(
    onInsert: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val symbols = listOf(
        "©", "®", "™", "€", "£", "¥", "₫", "§", "¶", "•",
        "→", "←", "↑", "↓", "✓", "✕", "★", "☆", "±", "≈",
        "≠", "≤", "≥", "∞", "°", "µ", "π", "∑", "√", "Ω"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chèn ký tự đặc biệt") },
        text = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                symbols.forEach { sym ->
                    Surface(
                        onClick = { onInsert(sym); onDismiss() },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(sym, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Đóng") } }
    )
}

@Composable
fun HeaderFooterDialog(
    initialHeader: String,
    initialFooter: String,
    initialShowPageNumbers: Boolean,
    onConfirm: (String, String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var header by remember { mutableStateOf(initialHeader) }
    var footer by remember { mutableStateOf(initialFooter) }
    var showNums by remember { mutableStateOf(initialShowPageNumbers) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Đầu trang & Chân trang") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = header,
                    onValueChange = { header = it },
                    label = { Text("Nội dung đầu trang (Header)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = footer,
                    onValueChange = { footer = it },
                    label = { Text("Nội dung chân trang (Footer)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { showNums = !showNums }
                ) {
                    Checkbox(checked = showNums, onCheckedChange = { showNums = it })
                    Text("Hiển thị số trang tự động")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(header, footer, showNums); onDismiss() }) { Text("Áp dụng") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}

@Composable
fun DocumentStatsDialog(
    stats: DocumentStats,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Thống kê tài liệu (Word Count)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatRow("Số từ", stats.words.toString())
                StatRow("Số trang (ước tính)", stats.estimatedPages.toString())
                StatRow("Ký tự (có khoảng trắng)", stats.charsWithSpaces.toString())
                StatRow("Ký tự (không khoảng trắng)", stats.charsWithoutSpaces.toString())
                StatRow("Số đoạn văn", stats.paragraphs.toString())
                StatRow("Bảng biểu", stats.tables.toString())
                StatRow("Hình ảnh", stats.images.toString())
                StatRow("Thời gian đọc ước tính", "${stats.readingMinutes} phút")
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("Đóng") } }
    )
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun CommentsDialog(
    comments: List<DocumentComment>,
    onAddComment: (String) -> Unit,
    onToggleResolved: (DocumentComment) -> Unit,
    onDeleteComment: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember { mutableStateOf("") }
    val fmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nhận xét & Đánh dấu (${comments.size})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = { Text("Nhập ghi chú nhận xét...") },
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        enabled = draft.isNotBlank(),
                        onClick = { onAddComment(draft); draft = "" }
                    ) { Text("Gửi") }
                }
                HorizontalDivider()
                if (comments.isEmpty()) {
                    Text("Chưa có nhận xét nào cho tài liệu này.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(
                        modifier = Modifier.height(240.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(comments, key = { it.id }) { item ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${item.authorName} • ${item.createdAt?.toDate()?.let { fmt.format(it) } ?: ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = item.content,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                    IconButton(onClick = { onToggleResolved(item) }) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = "Đánh dấu đã xử lý",
                                            tint = if (item.resolved) Color(0xFF16A34A) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeleteComment(item.id) }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Xóa nhận xét")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Đóng") } }
    )
}

@Composable
fun VersionHistoryDialog(
    revisions: List<DocumentRevision>,
    onSaveNew: (String) -> Unit,
    onRestore: (DocumentRevision) -> Unit,
    onDismiss: () -> Unit
) {
    var label by remember { mutableStateOf("Bản lưu thủ công") }
    val fmt = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Lịch sử phiên bản đám mây") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Tên bản lưu") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        enabled = label.isNotBlank(),
                        onClick = { onSaveNew(label) }
                    ) { Text("Lưu") }
                }
                HorizontalDivider()
                if (revisions.isEmpty()) {
                    Text("Chưa có phiên bản nào được lưu.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(
                        modifier = Modifier.height(240.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(revisions, key = { it.id }) { rev ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rev.label, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = "${rev.wordCount} từ • ${rev.createdAt?.toDate()?.let { fmt.format(it) } ?: ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    OutlinedButton(onClick = { onRestore(rev); onDismiss() }) {
                                        Icon(Icons.Rounded.Restore, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Khôi phục")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Đóng") } }
    )
}

@Composable
fun ImageOptionsDialog(
    block: DocumentBlock,
    onSave: (Float, TextAlignType, String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var widthFrac by remember { mutableStateOf(block.imageWidthFraction) }
    var align by remember { mutableStateOf(block.alignment) }
    var caption by remember { mutableStateOf(block.imageCaption) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tùy chỉnh hình ảnh") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Kích thước hiển thị:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.45f to "Nhỏ", 0.72f to "Vừa", 1.0f to "Đầy trang").forEach { (w, lbl) ->
                        OutlinedButton(onClick = { widthFrac = w }) {
                            Text(if (kotlin.math.abs(widthFrac - w) < 0.05f) "✓ $lbl" else lbl)
                        }
                    }
                }
                Text("Căn lề ảnh:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(TextAlignType.LEFT to "Trái", TextAlignType.CENTER to "Giữa", TextAlignType.RIGHT to "Phải").forEach { (a, lbl) ->
                        OutlinedButton(onClick = { align = a }) {
                            Text(if (align == a) "✓ $lbl" else lbl)
                        }
                    }
                }
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text("Chú thích ảnh") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(widthFrac, align, caption); onDismiss() }) { Text("Áp dụng") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onDelete(); onDismiss() }) {
                    Text("Xóa ảnh", color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = onDismiss) { Text("Hủy") }
            }
        }
    )
}

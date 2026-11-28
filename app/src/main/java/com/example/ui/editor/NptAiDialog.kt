package com.example.ui.editor

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Spellcheck
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.NptAiDraftMode
import com.example.ai.NptSearchResult
import com.example.ai.SpellCheckResult
import com.example.ai.SpellIssue
import com.example.ui.components.NptAiLogoPill
import com.example.ui.theme.SyncGreen

sealed interface NptAiUiState {
    data object Idle : NptAiUiState
    data object Loading : NptAiUiState
    data class StreamingDraft(val text: String) : NptAiUiState
    data class DraftReady(val text: String) : NptAiUiState
    data class SpellChecked(val result: SpellCheckResult) : NptAiUiState
    data class SearchReady(val result: NptSearchResult) : NptAiUiState
    data class Error(val message: String) : NptAiUiState
}

@Composable
fun NptAiAssistantDialog(
    initialTabIndex: Int,
    nptAiState: NptAiUiState,
    onRunDraft: (NptAiDraftMode, String, String) -> Unit,
    onInsertDraft: (String) -> Unit,
    onRunSpellCheck: () -> Unit,
    onApplySingleSpellFix: (SpellIssue) -> Unit,
    onApplyAllSpellFixes: (Map<Int, String>) -> Unit,
    onRunSearch: (String) -> Unit = {},
    onInsertSearchResult: (NptSearchResult) -> Unit = {},
    onResetState: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember(initialTabIndex) { mutableIntStateOf(initialTabIndex) }
    var draftMode by remember { mutableStateOf(NptAiDraftMode.DRAFT_NEW) }
    var prompt by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var tone by remember { mutableStateOf("Chuyên nghiệp & Mạch lạc") }
    val tones = listOf("Chuyên nghiệp & Mạch lạc", "Trang trọng", "Ngắn gọn", "Thân thiện")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (selectedTab == 2) {
                    Icon(
                        imageVector = Icons.Rounded.TravelExplore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "NPT Search • Tham khảo",
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    NptAiLogoPill(height = 28.dp)
                    Text(
                        text = "Trợ lý soạn thảo",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0; onResetState() },
                        text = { Text("Soạn thảo", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        icon = { Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(18.dp)) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1; onRunSpellCheck() },
                        text = { Text("Chính tả", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        icon = { Icon(Icons.Rounded.Spellcheck, null, Modifier.size(18.dp)) }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2; onResetState() },
                        text = { Text("NPT Search", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        icon = { Icon(Icons.Rounded.TravelExplore, null, Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("npt_search_dialog_tab")
                    )
                }

                when (selectedTab) {
                    0 -> {
                        // Quick Drafting Tab
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NptAiDraftMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = draftMode == mode,
                                    onClick = { draftMode = mode },
                                    label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            tones.forEach { t ->
                                FilterChip(
                                    selected = tone == t,
                                    onClick = { tone = t },
                                    label = { Text(t, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = prompt,
                            onValueChange = { prompt = it },
                            label = { Text("Mô tả nội dung bạn muốn NPTAi viết...") },
                            placeholder = { Text("VD: Viết email xin nghỉ phép 2 ngày gửi trưởng phòng...") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("nptai_prompt_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                enabled = nptAiState !is NptAiUiState.Loading &&
                                    (prompt.isNotBlank() || draftMode != NptAiDraftMode.DRAFT_NEW),
                                onClick = { onRunDraft(draftMode, prompt, tone) },
                                modifier = Modifier.testTag("nptai_generate_button")
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Tạo nội dung")
                            }
                        }

                        when (nptAiState) {
                            is NptAiUiState.Loading -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(vertical = 8.dp)
                                ) {
                                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                    Text("NPTAi đang suy nghĩ và soạn thảo...", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            is NptAiUiState.StreamingDraft, is NptAiUiState.DraftReady -> {
                                val generated = if (nptAiState is NptAiUiState.StreamingDraft) {
                                    nptAiState.text
                                } else {
                                    (nptAiState as NptAiUiState.DraftReady).text
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(170.dp)
                                ) {
                                    Text(
                                        text = generated,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier
                                            .verticalScroll(rememberScrollState())
                                            .padding(12.dp)
                                    )
                                }
                                if (nptAiState is NptAiUiState.DraftReady) {
                                    Button(
                                        onClick = {
                                            onInsertDraft(generated)
                                            onDismiss()
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("nptai_insert_button")
                                    ) {
                                        Text("Chèn vào tài liệu Word")
                                    }
                                }
                            }
                            is NptAiUiState.Error -> {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = nptAiState.message,
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                            else -> Unit
                        }
                    }

                    1 -> {
                        // Spell & Grammar Check Tab
                        when (nptAiState) {
                            is NptAiUiState.Loading -> {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator()
                                        Spacer(Modifier.height(10.dp))
                                        Text("NPTAi đang rà soát chính tả & ngữ pháp...")
                                    }
                                }
                            }
                            is NptAiUiState.SpellChecked -> {
                                val res = nptAiState.result
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = if (res.issues.isEmpty()) SyncGreen else MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = res.summary,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                if (res.issues.isNotEmpty()) {
                                    if (res.correctedTexts.isNotEmpty()) {
                                        Button(
                                            onClick = {
                                                onApplyAllSpellFixes(res.correctedTexts)
                                                onDismiss()
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("nptai_fix_all_button")
                                        ) {
                                            Icon(Icons.Rounded.DoneAll, null, Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Sửa tất cả (${res.issues.size} lỗi)")
                                        }
                                    }
                                    HorizontalDivider()
                                    LazyColumn(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(210.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(res.issues) { issue ->
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                            Text(
                                                                text = issue.original,
                                                                color = MaterialTheme.colorScheme.error,
                                                                textDecoration = TextDecoration.LineThrough,
                                                                style = MaterialTheme.typography.bodyMedium
                                                            )
                                                            Text("→", style = MaterialTheme.typography.bodyMedium)
                                                            Text(
                                                                text = issue.suggestion,
                                                                color = SyncGreen,
                                                                fontWeight = FontWeight.Bold,
                                                                style = MaterialTheme.typography.bodyMedium
                                                            )
                                                        }
                                                        if (issue.reason.isNotBlank()) {
                                                            Text(
                                                                text = issue.reason,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                    }
                                                    OutlinedButton(onClick = { onApplySingleSpellFix(issue) }) {
                                                        Text("Sửa")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            is NptAiUiState.Error -> {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = nptAiState.message,
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                                OutlinedButton(onClick = onRunSpellCheck) {
                                    Text("Kiểm tra lại")
                                }
                            }
                            else -> {
                                OutlinedButton(onClick = onRunSpellCheck, modifier = Modifier.fillMaxWidth()) {
                                    Text("Bắt đầu kiểm tra chính tả")
                                }
                            }
                        }
                    }

                    else -> {
                        // NPT Search Tab (Google Search Grounding)
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Tìm tài liệu tham khảo (Google Search)") },
                            placeholder = { Text("VD: Chuẩn trích dẫn APA 7, Nghị định 30/2020...") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = { if (searchQuery.isNotBlank()) onRunSearch(searchQuery) }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("npt_search_dialog_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                enabled = searchQuery.isNotBlank() && nptAiState !is NptAiUiState.Loading,
                                onClick = { onRunSearch(searchQuery) },
                                modifier = Modifier.testTag("npt_search_dialog_submit")
                            ) {
                                Icon(Icons.Rounded.Search, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Tìm tài liệu")
                            }
                        }

                        when (nptAiState) {
                            is NptAiUiState.Loading -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(vertical = 10.dp)
                                ) {
                                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                    Text(
                                        text = "NPT Search đang tìm kiếm trên Google Search...",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                            is NptAiUiState.SearchReady -> {
                                val res = nptAiState.result
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(220.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    item {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = res.answer,
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    }
                                    if (res.sources.isNotEmpty()) {
                                        item {
                                            Text(
                                                text = "Nguồn tham khảo (${res.sources.size}):",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        itemsIndexed(res.sources) { idx, src ->
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        try {
                                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(src.uri)).apply {
                                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                            }
                                                            context.startActivity(intent)
                                                        } catch (_: Exception) {
                                                        }
                                                    }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(
                                                        text = "[${idx + 1}]",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = src.title,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = src.domain.ifBlank { src.uri },
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                                        contentDescription = "Mở liên kết",
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                Button(
                                    onClick = {
                                        onInsertSearchResult(res)
                                        onDismiss()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("npt_search_insert_word_button")
                                ) {
                                    Text("Chèn nội dung & nguồn vào Word")
                                }
                            }
                            is NptAiUiState.Error -> {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = nptAiState.message,
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                            else -> Unit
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

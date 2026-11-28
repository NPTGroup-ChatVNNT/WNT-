package com.example.ui.workspace

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddToDrive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BlockType
import com.example.model.CloudDocument
import com.example.model.DocumentTemplates
import com.example.model.PageOrientation
import com.example.model.PresentationDeck
import com.example.model.PresentationTemplate
import com.example.model.PresentationTemplates
import com.example.model.WordTemplate
import com.example.ui.components.NptAiLogoPill
import java.text.SimpleDateFormat
import java.util.Locale

private data class HomeFeatureItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val containerColor: Color,
    val iconTint: Color,
    val isSelected: Boolean,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
fun WorkspaceFeatureLaunchpad(
    activeWorkspaceTab: String,
    presentationsCount: Int,
    wordCount: Int,
    onSelectWord: () -> Unit,
    onSelectSlides: () -> Unit,
    onCreateNewWord: () -> Unit,
    onCreateNewSlides: () -> Unit,
    onOpenPdfReader: () -> Unit,
    onOpenNptSearch: () -> Unit,
    onOpenNptAiAssistant: () -> Unit = {},
    onOpenFromDrive: () -> Unit,
    onLaunchDriveApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val features = listOf(
        HomeFeatureItem(
            id = "word",
            title = "Soạn thảo Word",
            subtitle = "$wordCount tài liệu • Sửa, xuất PDF & NPTAi",
            icon = Icons.Rounded.Description,
            containerColor = cs.primaryContainer,
            iconTint = cs.primary,
            isSelected = activeWorkspaceTab == "word",
            testTag = "workspace_tab_word",
            onClick = onSelectWord
        ),
        HomeFeatureItem(
            id = "slides",
            title = "PowerPoint",
            subtitle = "$presentationsCount bài • Bố cục, hiệu ứng & trình chiếu",
            icon = Icons.Rounded.Slideshow,
            containerColor = cs.secondaryContainer,
            iconTint = cs.onSecondaryContainer,
            isSelected = activeWorkspaceTab == "slides",
            testTag = "workspace_tab_slides",
            onClick = onSelectSlides
        ),
        HomeFeatureItem(
            id = "pdf",
            title = "Đọc tệp PDF",
            subtitle = "Mở và đọc tài liệu PDF rõ nét",
            icon = Icons.Rounded.PictureAsPdf,
            containerColor = cs.errorContainer,
            iconTint = cs.onErrorContainer,
            isSelected = false,
            testTag = "workspace_open_pdf_reader",
            onClick = onOpenPdfReader
        ),
        HomeFeatureItem(
            id = "npt_search",
            title = "NPT Search",
            subtitle = "Tìm kiếm tài liệu tham khảo chuẩn xác",
            icon = Icons.Rounded.TravelExplore,
            containerColor = cs.tertiaryContainer,
            iconTint = cs.onTertiaryContainer,
            isSelected = false,
            testTag = "workspace_open_npt_search",
            onClick = onOpenNptSearch
        ),
        HomeFeatureItem(
            id = "open_drive",
            title = "Mở từ Drive",
            subtitle = "Nhập Word, PPTX, PDF từ máy & Drive",
            icon = Icons.Rounded.FolderOpen,
            containerColor = cs.surfaceVariant,
            iconTint = cs.primary,
            isSelected = false,
            testTag = "workspace_open_from_drive",
            onClick = onOpenFromDrive
        ),
        HomeFeatureItem(
            id = "drive_app",
            title = "Google Drive",
            subtitle = "Mở kho lưu trữ Google Drive",
            icon = Icons.Rounded.AddToDrive,
            containerColor = cs.surfaceVariant,
            iconTint = cs.secondary,
            isSelected = false,
            testTag = "workspace_launch_drive_app",
            onClick = onLaunchDriveApp
        )
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Công cụ làm việc WNT",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Chọn nhanh tính năng",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val cols = if (maxWidth >= 700.dp) 3 else 2
            val rows = features.chunked(cols)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { item ->
                            LargeFeatureTile(
                                item = item,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowItems.size < cols) {
                            repeat(cols - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Large Quick Create Bar + NPTAi Visual Launch Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onCreateNewWord,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .testTag("home_quick_create_word")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "Tạo Word mới",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FilledTonalButton(
                onClick = onCreateNewSlides,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .testTag("home_quick_create_slides")
            ) {
                Icon(Icons.Rounded.Slideshow, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "Tạo PowerPoint",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Visual NPTAi Assistant Launch Strip using uploaded NPTAi logo
        Surface(
            onClick = onOpenNptAiAssistant,
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)),
            shadowElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("home_nptai_launch_card")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NptAiLogoPill(
                    height = 38.dp,
                    selected = true,
                    contentDescription = "Logo NPTAi"
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Trợ lý soạn thảo thông minh",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Chạm để mở tài liệu Word mới & viết nhanh, kiểm tra chính tả với NPTAi",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun RecentDraftsStrip(
    docs: List<CloudDocument>,
    onOpenDocument: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeDrafts = remember(docs) {
        docs.filter { doc ->
            !doc.trashed && (
                doc.blocks.any { it.text.isNotBlank() || it.type != BlockType.PARAGRAPH } ||
                    doc.title != "Tài liệu mới"
                )
        }.take(8)
    }
    if (activeDrafts.isEmpty()) return

    val dateFormat = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Đang soạn dở gần đây (${activeDrafts.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Chạm để tiếp tục",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            items(activeDrafts, key = { "recent_${it.id}" }) { doc ->
                val orientLabel = if (doc.orientation == PageOrientation.LANDSCAPE) "Ngang" else "Dọc"
                val pageBadge = "${doc.pageSize.name} $orientLabel"
                Card(
                    onClick = { onOpenDocument(doc.id) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
                    modifier = Modifier
                        .width(232.dp)
                        .testTag("recent_draft_card_${doc.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Description,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = doc.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${doc.wordCount} từ • $pageBadge",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1
                                )
                            }
                        }

                        Text(
                            text = doc.plainTextPreview.ifBlank { "Tài liệu trống — chạm để viết tiếp" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.heightIn(min = 32.dp)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = doc.updatedAt?.toDate()?.let { dateFormat.format(it) } ?: "Vừa sửa",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            ) {
                                Text(
                                    text = "Tiếp tục",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LargeFeatureTile(
    item: HomeFeatureItem,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = item.onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (item.isSelected) {
                item.containerColor.copy(alpha = 0.78f)
            } else {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
            }
        ),
        border = BorderStroke(
            width = if (item.isSelected) 2.dp else 1.dp,
            color = if (item.isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (item.isSelected) 3.dp else 1.dp),
        modifier = modifier
            .heightIn(min = 98.dp)
            .testTag(item.testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = item.containerColor,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.title,
                            tint = item.iconTint,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                if (item.isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Đang chọn",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun LargeWordTemplatesStrip(
    onSelectTemplate: (WordTemplate) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Mẫu tài liệu Word nhanh",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            items(DocumentTemplates.all) { template ->
                Surface(
                    onClick = { onSelectTemplate(template) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .width(172.dp)
                        .heightIn(min = 74.dp)
                        .testTag("template_quick_${template.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (template.id == "blank") Icons.Rounded.Add else Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = template.name,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = template.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LargeSlideTemplatesStrip(
    onSelectTemplate: (PresentationTemplate) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Mẫu PowerPoint nổi bật",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            items(PresentationTemplates.all) { template ->
                val bgColor = remember(template.theme) {
                    try {
                        Color(android.graphics.Color.parseColor(template.theme.backgroundHex))
                    } catch (_: Exception) {
                        Color.White
                    }
                }
                val accentColor = remember(template.theme) {
                    try {
                        Color(android.graphics.Color.parseColor(template.theme.accentHex))
                    } catch (_: Exception) {
                        Color.Blue
                    }
                }
                val titleColor = remember(template.theme) {
                    try {
                        Color(android.graphics.Color.parseColor(template.theme.titleHex))
                    } catch (_: Exception) {
                        Color.Black
                    }
                }

                Surface(
                    onClick = { onSelectTemplate(template) },
                    shape = RoundedCornerShape(16.dp),
                    color = bgColor,
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .width(184.dp)
                        .heightIn(min = 84.dp)
                        .testTag("slide_template_quick_${template.id}")
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .background(accentColor)
                        )
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = template.name,
                                color = titleColor,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${template.slides.size} trang • ${template.theme.label}",
                                color = accentColor,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LargePresentationDeckCard(
    deck: PresentationDeck,
    onOpen: () -> Unit,
    onSavePdfToDrive: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }
    val coverBg = remember(deck.theme) {
        try {
            Color(android.graphics.Color.parseColor(deck.theme.backgroundHex))
        } catch (_: Exception) {
            Color.White
        }
    }
    val coverAccent = remember(deck.theme) {
        try {
            Color(android.graphics.Color.parseColor(deck.theme.accentHex))
        } catch (_: Exception) {
            Color.Blue
        }
    }
    val coverTitle = remember(deck.theme) {
        try {
            Color(android.graphics.Color.parseColor(deck.theme.titleHex))
        } catch (_: Exception) {
            Color.Black
        }
    }

    Card(
        onClick = onOpen,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("presentation_card_${deck.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Miniature 16:9 slide cover thumbnail
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = coverBg,
                border = BorderStroke(1.dp, coverAccent.copy(alpha = 0.4f)),
                modifier = Modifier
                    .width(92.dp)
                    .height(54.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(coverAccent)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = deck.slides.firstOrNull()?.title?.ifBlank { deck.title } ?: deck.title,
                            color = coverTitle,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = deck.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${deck.slides.size} trang slide • ${deck.theme.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Cập nhật: ${dateFormat.format(deck.updatedAtMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Tùy chọn PowerPoint")
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Mở soạn thảo PowerPoint") },
                        leadingIcon = { Icon(Icons.Rounded.Slideshow, null) },
                        onClick = { menuExpanded = false; onOpen() }
                    )
                    DropdownMenuItem(
                        text = { Text("Lưu PDF lên Google Drive") },
                        leadingIcon = { Icon(Icons.Rounded.AddToDrive, null) },
                        onClick = { menuExpanded = false; onSavePdfToDrive() }
                    )
                    DropdownMenuItem(
                        text = { Text("Xóa bài thuyết trình") },
                        leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                        onClick = { menuExpanded = false; onDelete() }
                    )
                }
            }
        }
    }
}

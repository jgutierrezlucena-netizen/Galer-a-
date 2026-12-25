package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.media.MediaFormatUtils
import com.example.data.model.CleanupItem
import com.example.data.model.CleanupSummary
import com.example.data.model.MediaItem
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MediaThumbnail
import com.example.ui.i18n.LocalStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CleanupScreen(
    summary: CleanupSummary,
    onMoveSelectedToTrash: (List<MediaItem>) -> Unit,
    onPreviewItem: (List<MediaItem>, Int) -> Unit,
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current
    BackHandler(onBack = onBack)

    val selectedIds = remember { mutableStateListOf<String>() }
    val allCleanupMedia = remember(summary) { summary.allItems.map { it.media } }
    val selectedMedia = allCleanupMedia.filter { it.id in selectedIds }
    val selectedBytes = selectedMedia.sumOf { it.sizeBytes }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.actionBack)
                    }
                },
                title = {
                    Text(
                        text = strings.cleanupSuggestions,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    if (summary.totalCount > 0) {
                        TextButton(
                            onClick = {
                                if (selectedIds.size == summary.totalCount) {
                                    selectedIds.clear()
                                } else {
                                    selectedIds.clear()
                                    selectedIds.addAll(allCleanupMedia.map { it.id })
                                }
                            },
                        ) {
                            Text(
                                text = if (selectedIds.size == summary.totalCount) {
                                    strings.cleanupClearSelection
                                } else {
                                    strings.cleanupSelectAll
                                },
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (selectedMedia.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Button(
                            onClick = {
                                onMoveSelectedToTrash(selectedMedia)
                                selectedIds.clear()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 600.dp)
                                .height(52.dp)
                                .testTag("cleanup_move_trash_button"),
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${strings.cleanupMoveToTrash(selectedMedia.size)} (${MediaFormatUtils.formatSize(selectedBytes)})",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "cleanup_banner") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.secondary,
                                        MaterialTheme.colorScheme.primary,
                                    ),
                                ),
                            )
                            .padding(20.dp),
                    ) {
                        Column {
                            Text(
                                text = if (summary.totalBytes > 0) {
                                    strings.cleanupFreeUp(MediaFormatUtils.formatSize(summary.totalBytes))
                                } else {
                                    strings.cleanupEmptyTitle
                                },
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = strings.cleanupSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.88f),
                            )
                        }
                    }
                }

                if (summary.totalCount == 0) {
                    item(key = "cleanup_empty") {
                        EmptyStateCard(
                            icon = Icons.Rounded.CheckCircle,
                            title = strings.cleanupEmptyTitle,
                            description = strings.cleanupEmptyDesc,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                } else {
                    if (summary.duplicates.isNotEmpty()) {
                        item(key = "sec_dup") {
                            CleanupSectionTitle(Icons.Rounded.FileCopy, strings.cleanupDuplicates, summary.duplicates.size)
                        }
                        items(summary.duplicates, key = { "dup_${it.media.id}" }) { entry ->
                            CleanupRow(
                                entry = entry,
                                selected = entry.media.id in selectedIds,
                                onToggle = {
                                    if (entry.media.id in selectedIds) selectedIds.remove(entry.media.id)
                                    else selectedIds.add(entry.media.id)
                                },
                                onPreview = {
                                    val idx = allCleanupMedia.indexOfFirst { it.id == entry.media.id }.coerceAtLeast(0)
                                    onPreviewItem(allCleanupMedia, idx)
                                },
                            )
                        }
                    }

                    if (summary.oldScreenshots.isNotEmpty()) {
                        item(key = "sec_shot") {
                            CleanupSectionTitle(Icons.Rounded.Screenshot, strings.cleanupOldScreenshots, summary.oldScreenshots.size)
                        }
                        items(summary.oldScreenshots, key = { "shot_${it.media.id}" }) { entry ->
                            CleanupRow(
                                entry = entry,
                                selected = entry.media.id in selectedIds,
                                onToggle = {
                                    if (entry.media.id in selectedIds) selectedIds.remove(entry.media.id)
                                    else selectedIds.add(entry.media.id)
                                },
                                onPreview = {
                                    val idx = allCleanupMedia.indexOfFirst { it.id == entry.media.id }.coerceAtLeast(0)
                                    onPreviewItem(allCleanupMedia, idx)
                                },
                            )
                        }
                    }

                    if (summary.heavyVideos.isNotEmpty()) {
                        item(key = "sec_vid") {
                            CleanupSectionTitle(Icons.Rounded.Videocam, strings.cleanupHeavyVideos, summary.heavyVideos.size)
                        }
                        items(summary.heavyVideos, key = { "vid_${it.media.id}" }) { entry ->
                            CleanupRow(
                                entry = entry,
                                selected = entry.media.id in selectedIds,
                                onToggle = {
                                    if (entry.media.id in selectedIds) selectedIds.remove(entry.media.id)
                                    else selectedIds.add(entry.media.id)
                                },
                                onPreview = {
                                    val idx = allCleanupMedia.indexOfFirst { it.id == entry.media.id }.coerceAtLeast(0)
                                    onPreviewItem(allCleanupMedia, idx)
                                },
                            )
                        }
                    }
                }

                item(key = "cleanup_bottom") {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun CleanupSectionTitle(
    icon: ImageVector,
    title: String,
    count: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 2.dp, start = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = "$title ($count)",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun CleanupRow(
    entry: CleanupItem,
    selected: Boolean,
    onToggle: () -> Unit,
    onPreview: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onToggle),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = selected, onCheckedChange = { onToggle() })
            MediaThumbnail(
                item = entry.media,
                showBadges = true,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onPreview),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.media.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${entry.reasonTag} · ${MediaFormatUtils.formatSize(entry.media.sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

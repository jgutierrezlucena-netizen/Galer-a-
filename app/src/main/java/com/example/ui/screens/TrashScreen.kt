package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.media.MediaFormatUtils
import com.example.data.model.MediaItem
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MediaThumbnail
import com.example.ui.i18n.LocalStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    trashedItems: List<MediaItem>,
    onRestore: (List<MediaItem>) -> Unit,
    onDeletePermanently: (List<MediaItem>) -> Unit,
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current
    BackHandler(onBack = onBack)

    var showEmptyAllDialog by remember { mutableStateOf(false) }
    var pendingDeleteSingle by remember { mutableStateOf<MediaItem?>(null) }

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
                    Text(strings.trash, style = MaterialTheme.typography.titleLarge)
                },
                actions = {
                    if (trashedItems.isNotEmpty()) {
                        TextButton(onClick = { showEmptyAllDialog = true }) {
                            Text(strings.trashEmptyAll, color = MaterialTheme.colorScheme.error)
                        }
                    }
                },
            )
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
                if (trashedItems.isEmpty()) {
                    item(key = "trash_empty") {
                        EmptyStateCard(
                            icon = Icons.Rounded.DeleteOutline,
                            title = strings.trashEmptyTitle,
                            description = strings.trashEmptyDesc,
                            modifier = Modifier.padding(top = 16.dp),
                        )
                    }
                } else {
                    item(key = "trash_subtitle") {
                        Text(
                            text = strings.trashSubtitle(trashedItems.size),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp, start = 4.dp),
                        )
                    }
                    items(trashedItems, key = { it.id }) { item ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MediaThumbnail(
                                    item = item,
                                    showBadges = false,
                                    modifier = Modifier
                                        .size(58.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${item.bucketName} · ${MediaFormatUtils.formatSize(item.sizeBytes)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { onRestore(listOf(item)) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.RestoreFromTrash,
                                        contentDescription = strings.trashRestore,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                IconButton(onClick = { pendingDeleteSingle = item }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteForever,
                                        contentDescription = strings.trashDeletePermanently,
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
                item(key = "trash_bottom") { Spacer(modifier = Modifier.height(20.dp)) }
            }
        }
    }

    if (showEmptyAllDialog) {
        AlertDialog(
            onDismissRequest = { showEmptyAllDialog = false },
            title = { Text(strings.trashConfirmEmptyTitle) },
            text = { Text(strings.trashConfirmEmptyBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showEmptyAllDialog = false
                        onDeletePermanently(trashedItems)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyAllDialog = false }) { Text(strings.cancel) }
            },
        )
    }

    pendingDeleteSingle?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSingle = null },
            title = { Text(strings.trashConfirmDeleteTitle) },
            text = { Text(strings.trashConfirmDeleteBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteSingle = null
                        onDeletePermanently(listOf(target))
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSingle = null }) { Text(strings.cancel) }
            },
        )
    }
}

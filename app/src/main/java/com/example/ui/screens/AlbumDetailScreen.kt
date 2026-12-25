package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.media.MediaFormatUtils
import com.example.data.model.AlbumGroup
import com.example.data.model.MediaItem
import com.example.data.model.ViewLayoutMode
import com.example.ui.components.AlbumGridCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GridListToggleButton
import com.example.ui.components.MediaListRow
import com.example.ui.components.MediaThumbnail
import com.example.ui.components.SectionHeader
import com.example.ui.i18n.LocalStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumDetailScreen(
    title: String,
    items: List<MediaItem>,
    subAlbums: List<AlbumGroup>,
    layoutMode: ViewLayoutMode,
    onToggleLayout: () -> Unit,
    onOpenSubAlbum: (AlbumGroup) -> Unit,
    onOpenMedia: (List<MediaItem>, Int) -> Unit,
    onBack: () -> Unit,
) {
    val strings = LocalStrings.current
    BackHandler(onBack = onBack)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.actionBack,
                        )
                    }
                },
                title = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    Text(
                        text = MediaFormatUtils.formatSize(items.sumOf { it.sizeBytes }),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    GridListToggleButton(mode = layoutMode, onToggle = onToggleLayout)
                },
            )
        },
    ) { padding ->
        val columns = if (layoutMode == ViewLayoutMode.GRID) 3 else 1
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(if (columns == 3) 4.dp else 0.dp),
                verticalArrangement = Arrangement.spacedBy(if (columns == 3) 4.dp else 8.dp),
            ) {
                if (subAlbums.isNotEmpty()) {
                    item(span = { GridItemSpan(columns) }, key = "sub_header") {
                        SectionHeader(
                            title = strings.subFoldersInOthers,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }

                    val subSpan = if (columns == 3) 1 else 1
                    items(
                        items = subAlbums,
                        key = { "sub_${it.id}" },
                        span = { GridItemSpan(subSpan) },
                    ) { sub ->
                        AlbumGridCard(
                            album = sub,
                            onClick = { onOpenSubAlbum(sub) },
                            modifier = Modifier.padding(end = if (columns == 3) 6.dp else 0.dp, bottom = 10.dp),
                        )
                    }

                    item(span = { GridItemSpan(columns) }, key = "all_other_header") {
                        SectionHeader(
                            title = strings.otherMediaLabel,
                            modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
                        )
                    }
                }

                if (items.isEmpty()) {
                    item(span = { GridItemSpan(columns) }, key = "empty_detail") {
                        EmptyStateCard(
                            icon = Icons.Rounded.PhotoLibrary,
                            title = strings.emptyGalleryTitle,
                            description = strings.emptyGalleryDesc,
                        )
                    }
                } else {
                    itemsIndexed(
                        items = items,
                        key = { _, item -> item.id },
                    ) { index, item ->
                        if (layoutMode == ViewLayoutMode.GRID) {
                            MediaThumbnail(
                                item = item,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenMedia(items, index) },
                            )
                        } else {
                            MediaListRow(
                                item = item,
                                onClick = { onOpenMedia(items, index) },
                            )
                        }
                    }
                }

                item(span = { GridItemSpan(columns) }, key = "detail_bottom") {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

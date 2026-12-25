package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyRowItems
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import com.example.data.features.ExifGpsHelper
import com.example.data.media.MediaFormatUtils
import com.example.data.model.AppLanguage
import com.example.data.model.MediaItem
import com.example.data.model.PermissionStatus
import com.example.data.model.ViewLayoutMode
import com.example.ui.components.AllPhotosHeroCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MediaListRow
import com.example.ui.components.MediaShareUtils
import com.example.ui.components.MediaThumbnail
import com.example.ui.i18n.LocalStrings
import com.example.ui.viewmodel.GalleryUiState

@Composable
fun PhotosTabScreen(
    uiState: GalleryUiState,
    onOpenAllPhotos: () -> Unit,
    onOpenMedia: (List<MediaItem>, Int) -> Unit,
    onOpenMap: () -> Unit,
    onOpenSlideshow: () -> Unit,
    onOpenCollage: () -> Unit,
    onOpenScanner: () -> Unit,
    onManagePartialAccess: () -> Unit,
    onEnterDemo: () -> Unit,
    onExitDemo: () -> Unit,
) {
    val strings = LocalStrings.current
    val context = LocalContext.current

    val timelineItems = remember(uiState.allItems, uiState.settings.hiddenAllPhotosBuckets) {
        val hidden = uiState.settings.hiddenAllPhotosBuckets
        if (hidden.isEmpty()) uiState.allItems
        else uiState.allItems.filter { it.bucketName !in hidden }
    }

    val memories = remember(timelineItems, uiState.settings.language) {
        ExifGpsHelper.buildMemories(timelineItems, uiState.settings.language == AppLanguage.ES)
    }

    val groupedByDate = remember(timelineItems, uiState.settings.language) {
        timelineItems.groupBy { item ->
            MediaFormatUtils.formatSectionLabel(item.dateTakenMillis, strings, uiState.settings.language)
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (uiState.isLoading && uiState.allItems.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            return@Box
        }

        val gridColumns = if (uiState.layoutMode == ViewLayoutMode.GRID) 3 else 1

        LazyVerticalGrid(
            columns = GridCells.Fixed(gridColumns),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(if (gridColumns == 3) 4.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(if (gridColumns == 3) 4.dp else 8.dp),
        ) {
            if (uiState.isDemoMode) {
                item(span = { GridItemSpan(gridColumns) }, key = "demo_banner") {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = strings.demoBannerTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp),
                            )
                            TextButton(onClick = onExitDemo) {
                                Text(strings.demoBannerExit)
                            }
                        }
                    }
                }
            } else if (uiState.permissionStatus == PermissionStatus.Partial) {
                item(span = { GridItemSpan(gridColumns) }, key = "partial_banner") {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = strings.permissionPartialBanner,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onManagePartialAccess) {
                                Text(strings.permissionManage)
                            }
                        }
                    }
                }
            }

            item(span = { GridItemSpan(gridColumns) }, key = "hero_all_photos") {
                AllPhotosHeroCard(
                    photoCount = timelineItems.count { !it.isVideo },
                    videoCount = timelineItems.count { it.isVideo },
                    coverItem = timelineItems.firstOrNull(),
                    isDemoMode = uiState.isDemoMode,
                    onClick = onOpenAllPhotos,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }

            if (memories.isNotEmpty()) {
                item(span = { GridItemSpan(gridColumns) }, key = "memories_carousel") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                    ) {
                        lazyRowItems(memories, key = { it.id }) { mem ->
                            val cover = mem.items.firstOrNull()
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .width(168.dp)
                                    .height(104.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable { onOpenMedia(mem.items, 0) },
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    if (cover != null) {
                                        MediaThumbnail(item = cover, showBadges = false, modifier = Modifier.fillMaxSize())
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC0D1322)))),
                                    )
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(10.dp),
                                    ) {
                                        Text(mem.title, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(mem.subtitle, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(span = { GridItemSpan(gridColumns) }, key = "quick_tools_row") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                ) {
                    item {
                        AssistChip(
                            onClick = onOpenMap,
                            leadingIcon = { Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Mapa") },
                            shape = RoundedCornerShape(14.dp),
                        )
                    }
                    item {
                        AssistChip(
                            onClick = onOpenSlideshow,
                            leadingIcon = { Icon(Icons.Rounded.Slideshow, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Presentación") },
                            shape = RoundedCornerShape(14.dp),
                        )
                    }
                    item {
                        AssistChip(
                            onClick = onOpenCollage,
                            leadingIcon = { Icon(Icons.Rounded.Dashboard, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Collage") },
                            shape = RoundedCornerShape(14.dp),
                        )
                    }
                    item {
                        AssistChip(
                            onClick = onOpenScanner,
                            leadingIcon = { Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Escáner PDF") },
                            shape = RoundedCornerShape(14.dp),
                        )
                    }
                }
            }

            if (timelineItems.isEmpty()) {
                item(span = { GridItemSpan(gridColumns) }, key = "empty_photos") {
                    EmptyStateCard(
                        icon = Icons.Rounded.PhotoCamera,
                        title = strings.emptyGalleryTitle,
                        description = strings.emptyGalleryDesc,
                        primaryLabel = strings.openCamera,
                        onPrimaryClick = { MediaShareUtils.openCamera(context) },
                        secondaryLabel = strings.loadDemoPreview,
                        onSecondaryClick = onEnterDemo,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            } else {
                groupedByDate.forEach { (sectionLabel, itemsInSection) ->
                    item(
                        span = { GridItemSpan(gridColumns) },
                        key = "header_$sectionLabel",
                    ) {
                        Text(
                            text = sectionLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(top = 14.dp, bottom = 6.dp, start = 2.dp),
                        )
                    }

                    items(
                        items = itemsInSection,
                        key = { it.id },
                    ) { item ->
                        val globalIndex = uiState.allItems.indexOf(item).coerceAtLeast(0)
                        if (uiState.layoutMode == ViewLayoutMode.GRID) {
                            MediaThumbnail(
                                item = item,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenMedia(uiState.allItems, globalIndex) }
                                    .testTag("photo_tile_${item.id}"),
                            )
                        } else {
                            MediaListRow(
                                item = item,
                                onClick = { onOpenMedia(uiState.allItems, globalIndex) },
                            )
                        }
                    }
                }
            }

            item(span = { GridItemSpan(gridColumns) }, key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

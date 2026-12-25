package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.AlbumGroup
import com.example.data.model.SmartAlbum
import com.example.data.model.ViewLayoutMode
import com.example.ui.components.AlbumGridCard
import com.example.ui.components.AlbumListRow
import com.example.ui.components.AllPhotosHeroCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GridListToggleButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.SmartAlbumCard
import com.example.ui.i18n.LocalStrings
import com.example.ui.viewmodel.GalleryUiState

@Composable
fun AlbumsTabScreen(
    uiState: GalleryUiState,
    onToggleLayout: () -> Unit,
    onOpenAllPhotos: () -> Unit,
    onOpenAlbum: (AlbumGroup) -> Unit,
    onOpenSmartAlbum: (SmartAlbum) -> Unit,
    onEnterDemo: () -> Unit,
) {
    val strings = LocalStrings.current
    val columns = if (uiState.layoutMode == ViewLayoutMode.GRID) 2 else 1

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(if (columns == 2) 16.dp else 10.dp),
        ) {
            item(span = { GridItemSpan(columns) }, key = "hero_all") {
                AllPhotosHeroCard(
                    photoCount = uiState.photoCount,
                    videoCount = uiState.videoCount,
                    coverItem = uiState.allItems.firstOrNull(),
                    isDemoMode = uiState.isDemoMode,
                    onClick = onOpenAllPhotos,
                )
            }

            item(span = { GridItemSpan(columns) }, key = "header_folders") {
                SectionHeader(
                    title = strings.deviceFolders,
                    trailing = {
                        GridListToggleButton(
                            mode = uiState.layoutMode,
                            onToggle = onToggleLayout,
                        )
                    },
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            if (uiState.albums.isEmpty()) {
                item(span = { GridItemSpan(columns) }, key = "empty_albums") {
                    EmptyStateCard(
                        icon = Icons.Rounded.FolderOpen,
                        title = strings.emptyGalleryTitle,
                        description = strings.emptyGalleryDesc,
                        primaryLabel = strings.loadDemoPreview,
                        onPrimaryClick = onEnterDemo,
                    )
                }
            } else {
                items(
                    items = uiState.albums,
                    key = { it.id },
                ) { album ->
                    if (uiState.layoutMode == ViewLayoutMode.GRID) {
                        AlbumGridCard(
                            album = album,
                            onClick = { onOpenAlbum(album) },
                        )
                    } else {
                        AlbumListRow(
                            album = album,
                            onClick = { onOpenAlbum(album) },
                        )
                    }
                }
            }

            item(span = { GridItemSpan(columns) }, key = "header_smart") {
                SectionHeader(
                    title = strings.aiAlbumsTitle,
                    subtitle = strings.aiAlbumsSubtitle,
                    showSparkle = true,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }

            items(
                items = uiState.smartAlbums,
                key = { "smart_${it.type.name}" },
            ) { smart ->
                SmartAlbumCard(
                    smartAlbum = smart,
                    onClick = { onOpenSmartAlbum(smart) },
                )
            }

            item(span = { GridItemSpan(columns) }, key = "bottom_pad") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

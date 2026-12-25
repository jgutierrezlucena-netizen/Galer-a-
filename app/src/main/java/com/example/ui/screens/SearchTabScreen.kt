package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.MediaItem
import com.example.data.model.SearchFilter
import com.example.data.model.ViewLayoutMode
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MediaListRow
import com.example.ui.components.MediaThumbnail
import com.example.ui.i18n.LocalStrings
import com.example.ui.viewmodel.GalleryUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchTabScreen(
    uiState: GalleryUiState,
    onQueryChange: (String) -> Unit,
    onFilterChange: (SearchFilter) -> Unit,
    onOpenMedia: (List<MediaItem>, Int) -> Unit,
) {
    val strings = LocalStrings.current
    val filters = listOf(
        SearchFilter.ALL to strings.filterAll,
        SearchFilter.PHOTOS to strings.filterPhotos,
        SearchFilter.VIDEOS to strings.filterVideos,
        SearchFilter.FAVORITES to strings.filterFavorites,
        SearchFilter.SCREENSHOTS to strings.filterScreenshots,
        SearchFilter.DOCUMENTS to strings.filterDocuments,
    )
    val quickHints = listOf(
        strings.folderCamera,
        strings.folderWhatsApp,
        strings.folderScreenshots,
        strings.folderDownloads,
        "2026",
        "IMG_",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
        ) {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onQueryChange,
                placeholder = {
                    Text(
                        text = strings.searchHint,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = strings.tabSearch,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = strings.cleanupClearSelection,
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(22.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("search_input"),
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filters, key = { it.first.name }) { (filter, label) ->
                    FilterChip(
                        selected = uiState.searchFilter == filter,
                        onClick = { onFilterChange(filter) },
                        label = { Text(label) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}"),
                    )
                }
            }

            val gridColumns = if (uiState.layoutMode == ViewLayoutMode.GRID) 3 else 1
            LazyVerticalGrid(
                columns = GridCells.Fixed(gridColumns),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(if (gridColumns == 3) 4.dp else 0.dp),
                verticalArrangement = Arrangement.spacedBy(if (gridColumns == 3) 4.dp else 8.dp),
            ) {
                if (uiState.searchQuery.isBlank() && uiState.searchFilter == SearchFilter.ALL) {
                    item(span = { GridItemSpan(gridColumns) }, key = "quick_hints") {
                        Column(modifier = Modifier.padding(bottom = 12.dp)) {
                            Text(
                                text = strings.searchRecentTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 8.dp, start = 2.dp),
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                quickHints.forEach { hint ->
                                    AssistChip(
                                        onClick = { onQueryChange(hint) },
                                        label = { Text(hint) },
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                if (uiState.searchResults.isEmpty()) {
                    item(span = { GridItemSpan(gridColumns) }, key = "no_results") {
                        EmptyStateCard(
                            icon = Icons.Rounded.SearchOff,
                            title = if (uiState.searchQuery.isBlank()) strings.searchEmptyTitle else strings.searchNoResults,
                            description = strings.searchEmptyDesc,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                } else {
                    itemsIndexed(
                        items = uiState.searchResults,
                        key = { _, item -> item.id },
                    ) { index, item ->
                        if (uiState.layoutMode == ViewLayoutMode.GRID) {
                            MediaThumbnail(
                                item = item,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenMedia(uiState.searchResults, index) },
                            )
                        } else {
                            MediaListRow(
                                item = item,
                                onClick = { onOpenMedia(uiState.searchResults, index) },
                            )
                        }
                    }
                }

                item(span = { GridItemSpan(gridColumns) }, key = "search_bottom_pad") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

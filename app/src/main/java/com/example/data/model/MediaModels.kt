package com.example.data.model

import android.net.Uri
import androidx.annotation.DrawableRes

enum class MediaType {
    IMAGE,
    VIDEO,
}

data class MediaItem(
    val id: String,
    val mediaStoreId: Long?,
    val uri: Uri?,
    @DrawableRes val demoResId: Int? = null,
    val displayName: String,
    val bucketName: String,
    val relativePath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val dateTakenMillis: Long,
    val width: Int,
    val height: Int,
    val durationMillis: Long = 0L,
    val type: MediaType,
    val isFavorite: Boolean = false,
    val isDemo: Boolean = false,
    val isTrashed: Boolean = false,
    val trashedAtMillis: Long = 0L,
) {
    val key: String get() = id
    val isVideo: Boolean get() = type == MediaType.VIDEO
}

enum class FolderCategory(val sortOrder: Int) {
    CAMERA(0),
    WHATSAPP(1),
    WHATSAPP_VIDEO(2),
    SCREENSHOTS(3),
    FACEBOOK(4),
    DOWNLOADS(5),
    OTHER(6),
}

data class AlbumGroup(
    val id: String,
    val title: String,
    val bucketKey: String,
    val category: FolderCategory,
    val items: List<MediaItem>,
    val isOthersContainer: Boolean = false,
    val subAlbums: List<AlbumGroup> = emptyList(),
) {
    val count: Int get() = items.size
    val totalSizeBytes: Long get() = items.sumOf { it.sizeBytes }
    val coverItem: MediaItem? get() = items.firstOrNull()
    val collageItems: List<MediaItem>
        get() = if (isOthersContainer) {
            subAlbums.mapNotNull { it.coverItem }.ifEmpty { items }.take(4)
        } else {
            items.take(4)
        }
}

enum class SmartCategoryType {
    DOCUMENTS,
    SCREENSHOTS,
    VIDEOS,
    FAVORITES,
    LARGE_FILES,
}

data class SmartAlbum(
    val type: SmartCategoryType,
    val items: List<MediaItem>,
) {
    val count: Int get() = items.size
    val coverItem: MediaItem? get() = items.firstOrNull()
    val totalSizeBytes: Long get() = items.sumOf { it.sizeBytes }
}

enum class CleanupType {
    DUPLICATE,
    OLD_SCREENSHOT,
    HEAVY_VIDEO,
}

data class CleanupItem(
    val media: MediaItem,
    val type: CleanupType,
    val reasonTag: String,
)

data class CleanupSummary(
    val duplicates: List<CleanupItem> = emptyList(),
    val oldScreenshots: List<CleanupItem> = emptyList(),
    val heavyVideos: List<CleanupItem> = emptyList(),
) {
    val allItems: List<CleanupItem> get() = duplicates + oldScreenshots + heavyVideos
    val totalCount: Int get() = allItems.size
    val totalBytes: Long get() = allItems.sumOf { it.media.sizeBytes }
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class AppLanguage { ES, EN }
enum class ViewLayoutMode { GRID, LIST }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val language: AppLanguage = AppLanguage.ES,
    val defaultLayout: ViewLayoutMode = ViewLayoutMode.GRID,
    val githubRepo: String = "",
    val stripExifOnShare: Boolean = false,
    val hiddenAllPhotosBuckets: Set<String> = emptySet(),
)

enum class GalleryTab {
    PHOTOS,
    ALBUMS,
    SEARCH,
    MORE,
}

enum class SearchFilter {
    ALL,
    PHOTOS,
    VIDEOS,
    FAVORITES,
    SCREENSHOTS,
    DOCUMENTS,
}

sealed interface AppScreen {
    data object Home : AppScreen
    data class AlbumDetail(
        val id: String,
        val title: String,
        val isOthers: Boolean = false,
        val smartType: SmartCategoryType? = null,
        val isAllPhotos: Boolean = false,
    ) : AppScreen
    data object Cleanup : AppScreen
    data object Trash : AppScreen
    data object Settings : AppScreen
    data object MapView : AppScreen
    data object Slideshow : AppScreen
    data object CollageMaker : AppScreen
    data object DocumentScanner : AppScreen
    data object BatchTools : AppScreen
}

sealed interface PermissionStatus {
    data object Checking : PermissionStatus
    data object Denied : PermissionStatus
    data object Partial : PermissionStatus
    data object Granted : PermissionStatus
}

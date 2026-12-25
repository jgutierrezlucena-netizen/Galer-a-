package com.example.data.media

import com.example.data.model.AlbumGroup
import com.example.data.model.CleanupItem
import com.example.data.model.CleanupSummary
import com.example.data.model.CleanupType
import com.example.data.model.FolderCategory
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import com.example.data.model.SmartAlbum
import com.example.data.model.SmartCategoryType
import com.example.ui.i18n.AppStrings
import java.util.Locale

object GalleryAnalyzer {

    private val documentKeywords = listOf(
        "doc", "documento", "factura", "recibo", "ticket", "scan", "camscanner",
        "comprobante", "receipt", "invoice", "pdf", "id_", "dni", "ine", "nota", "apunte",
    )

    private val screenshotKeywords = listOf(
        "screenshot", "captura", "screen_shot", "screen shot",
    )

    fun classifyFolder(bucketName: String, relativePath: String): FolderCategory {
        val bucket = bucketName.lowercase(Locale.ROOT)
        val path = relativePath.lowercase(Locale.ROOT)
        return when {
            bucket == "camera" || path.contains("dcim/camera") -> FolderCategory.CAMERA
            bucket.contains("whatsapp") && bucket.contains("video") -> FolderCategory.WHATSAPP_VIDEO
            bucket.contains("whatsapp") -> FolderCategory.WHATSAPP
            bucket.contains("screenshot") || bucket.contains("captura") || path.contains("screenshots") -> FolderCategory.SCREENSHOTS
            bucket.contains("facebook") -> FolderCategory.FACEBOOK
            bucket == "download" || bucket == "downloads" || bucket == "descargas" -> FolderCategory.DOWNLOADS
            else -> FolderCategory.OTHER
        }
    }

    fun friendlyFolderName(
        bucketName: String,
        category: FolderCategory,
        strings: AppStrings,
    ): String = when (category) {
        FolderCategory.CAMERA -> strings.folderCamera
        FolderCategory.WHATSAPP -> strings.folderWhatsApp
        FolderCategory.WHATSAPP_VIDEO -> strings.folderWhatsAppVideo
        FolderCategory.SCREENSHOTS -> strings.folderScreenshots
        FolderCategory.FACEBOOK -> strings.folderFacebook
        FolderCategory.DOWNLOADS -> strings.folderDownloads
        FolderCategory.OTHER -> bucketName
    }

    /**
     * Groups real device folders into top-level Motorola Hello UI cards plus a single
     * "Otros" container card featuring a 2x2 collage preview of secondary folders.
     */
    fun buildAlbums(
        items: List<MediaItem>,
        strings: AppStrings,
    ): List<AlbumGroup> {
        if (items.isEmpty()) return emptyList()

        val grouped = items.groupBy { item ->
            val cat = classifyFolder(item.bucketName, item.relativePath)
            if (cat != FolderCategory.OTHER) cat.name else "OTHER_${item.bucketName.lowercase(Locale.ROOT)}"
        }

        val primaryAlbums = mutableListOf<AlbumGroup>()
        val otherSubAlbums = mutableListOf<AlbumGroup>()

        for ((key, list) in grouped) {
            val sample = list.first()
            val cat = classifyFolder(sample.bucketName, sample.relativePath)
            val sortedItems = list.sortedByDescending { it.dateTakenMillis }
            val album = AlbumGroup(
                id = "album_$key",
                title = friendlyFolderName(sample.bucketName, cat, strings),
                bucketKey = key,
                category = cat,
                items = sortedItems,
            )
            if (cat == FolderCategory.OTHER) {
                otherSubAlbums.add(album)
            } else {
                primaryAlbums.add(album)
            }
        }

        primaryAlbums.sortWith(compareBy<AlbumGroup> { it.category.sortOrder }.thenByDescending { it.count })
        otherSubAlbums.sortByDescending { it.count }

        val result = primaryAlbums.toMutableList()
        if (otherSubAlbums.size == 1) {
            result.add(otherSubAlbums.first())
        } else if (otherSubAlbums.size > 1) {
            val allOtherItems = otherSubAlbums.flatMap { it.items }.sortedByDescending { it.dateTakenMillis }
            result.add(
                AlbumGroup(
                    id = "album_others_container",
                    title = strings.folderOthers,
                    bucketKey = "OTHERS",
                    category = FolderCategory.OTHER,
                    items = allOtherItems,
                    isOthersContainer = true,
                    subAlbums = otherSubAlbums,
                ),
            )
        }
        return result
    }

    fun isDocument(item: MediaItem): Boolean {
        if (item.type != MediaType.IMAGE) return false
        val name = item.displayName.lowercase(Locale.ROOT)
        val path = item.relativePath.lowercase(Locale.ROOT)
        if (documentKeywords.any { name.contains(it) || path.contains(it) }) return true
        // Standard A4-like vertical scan ratio heuristic inside Download/Documents folders
        if (item.width > 0 && item.height > 0 && (path.contains("download") || path.contains("document"))) {
            val ratio = item.height.toFloat() / item.width.toFloat()
            if (ratio in 1.3f..1.5f) return true
        }
        return false
    }

    fun isScreenshot(item: MediaItem): Boolean {
        if (item.type != MediaType.IMAGE) return false
        val name = item.displayName.lowercase(Locale.ROOT)
        val bucket = item.bucketName.lowercase(Locale.ROOT)
        val path = item.relativePath.lowercase(Locale.ROOT)
        return screenshotKeywords.any { name.contains(it) || bucket.contains(it) || path.contains(it) }
    }

    fun buildSmartAlbums(items: List<MediaItem>): List<SmartAlbum> {
        val docs = items.filter(::isDocument)
        val shots = items.filter(::isScreenshot)
        val videos = items.filter { it.isVideo }
        val favorites = items.filter { it.isFavorite }
        val largeFiles = items.filter { it.sizeBytes >= 4_500_000L }

        return listOf(
            SmartAlbum(SmartCategoryType.DOCUMENTS, docs),
            SmartAlbum(SmartCategoryType.SCREENSHOTS, shots),
            SmartAlbum(SmartCategoryType.VIDEOS, videos),
            SmartAlbum(SmartCategoryType.FAVORITES, favorites),
            SmartAlbum(SmartCategoryType.LARGE_FILES, largeFiles),
        )
    }

    /**
     * Detects possible duplicates (same normalized base name + similar size),
     * old screenshots (> 30 days), and heavy videos (>= 25 MB).
     */
    fun buildCleanupSummary(items: List<MediaItem>, strings: AppStrings): CleanupSummary {
        val duplicateItems = mutableListOf<CleanupItem>()
        val usedIds = mutableSetOf<String>()

        val byNormalizedKey = items.groupBy { item ->
            val base = item.displayName
                .substringBeforeLast('.')
                .lowercase(Locale.ROOT)
                .replace(Regex("\\(\\d+\\)$"), "")
                .replace(Regex("[-_]copy$"), "")
                .trim()
            val ext = item.displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            "$base.$ext"
        }

        for ((_, group) in byNormalizedKey) {
            if (group.size >= 2) {
                // Keep the newest/largest original, suggest the extra copies for cleanup
                val ordered = group.sortedWith(compareByDescending<MediaItem> { it.sizeBytes }.thenByDescending { it.dateTakenMillis })
                ordered.drop(1).forEach { copy ->
                    usedIds.add(copy.id)
                    duplicateItems.add(
                        CleanupItem(
                            media = copy,
                            type = CleanupType.DUPLICATE,
                            reasonTag = strings.reasonDuplicate,
                        ),
                    )
                }
            }
        }

        // Also detect exact size collisions among images (> 100 KB) within the same album
        val byExactSize = items
            .filter { it.id !in usedIds && !it.isVideo && it.sizeBytes > 100_000L }
            .groupBy { "${it.bucketName}_${it.sizeBytes}_${it.width}x${it.height}" }

        for ((_, group) in byExactSize) {
            if (group.size >= 2) {
                group.sortedByDescending { it.dateTakenMillis }.drop(1).forEach { copy ->
                    usedIds.add(copy.id)
                    duplicateItems.add(
                        CleanupItem(
                            media = copy,
                            type = CleanupType.DUPLICATE,
                            reasonTag = strings.reasonDuplicate,
                        ),
                    )
                }
            }
        }

        val oldScreenshots = items
            .filter { it.id !in usedIds && isScreenshot(it) && MediaFormatUtils.daysAgo(it.dateTakenMillis) >= 30 }
            .sortedBy { it.dateTakenMillis }
            .map { shot ->
                usedIds.add(shot.id)
                CleanupItem(
                    media = shot,
                    type = CleanupType.OLD_SCREENSHOT,
                    reasonTag = strings.reasonOldScreenshot(MediaFormatUtils.daysAgo(shot.dateTakenMillis)),
                )
            }

        val heavyVideos = items
            .filter { it.id !in usedIds && it.isVideo && it.sizeBytes >= 25_000_000L }
            .sortedByDescending { it.sizeBytes }
            .map { video ->
                CleanupItem(
                    media = video,
                    type = CleanupType.HEAVY_VIDEO,
                    reasonTag = strings.reasonHeavyVideo(MediaFormatUtils.formatSize(video.sizeBytes)),
                )
            }

        return CleanupSummary(
            duplicates = duplicateItems,
            oldScreenshots = oldScreenshots,
            heavyVideos = heavyVideos,
        )
    }
}

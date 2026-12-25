package com.example.data.features

import android.content.Context
import com.example.data.editor.ExportFormat
import com.example.data.editor.PhotoEditorSnapshot
import com.example.data.editor.PhotoExportOptions
import com.example.data.editor.PhotoProcessingEngine
import com.example.data.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object BatchMediaEngine {

    /**
     * Batch resizes and compresses selected photos to Pictures/Galeria.
     */
    suspend fun compressBatch(
        context: Context,
        items: List<MediaItem>,
        maxDimension: Int,
        quality: Int,
        format: ExportFormat,
        onProgress: (Float) -> Unit,
        isCancelled: () -> Boolean,
    ): Int = withContext(Dispatchers.IO) {
        var success = 0
        items.forEachIndexed { idx, item ->
            if (isCancelled()) return@withContext success
            val bmp = PhotoProcessingEngine.loadEditableBitmap(context, item, maxDimension)
            if (bmp != null) {
                val ok = PhotoProcessingEngine.exportToGallery(
                    context = context,
                    bitmap = bmp,
                    baseName = "${item.displayName}_min",
                    options = PhotoExportOptions(format = format, quality = quality),
                ) {}
                if (ok) success++
            }
            onProgress((idx + 1).toFloat() / items.size.coerceAtLeast(1).toFloat())
        }
        success
    }

    /**
     * Applies a copied PhotoEditorSnapshot recipe across multiple selected photos.
     */
    suspend fun pasteEditsBatch(
        context: Context,
        items: List<MediaItem>,
        recipe: PhotoEditorSnapshot,
        onProgress: (Float) -> Unit,
        isCancelled: () -> Boolean,
    ): Int = withContext(Dispatchers.IO) {
        var success = 0
        items.forEachIndexed { idx, item ->
            if (isCancelled()) return@withContext success
            val bmp = PhotoProcessingEngine.loadEditableBitmap(context, item, 1600)
            if (bmp != null) {
                val edited = PhotoProcessingEngine.applyEdits(bmp, recipe)
                val ok = PhotoProcessingEngine.exportToGallery(
                    context = context,
                    bitmap = edited,
                    baseName = "${item.displayName}_batch",
                    options = PhotoExportOptions(format = ExportFormat.JPG, quality = 92),
                ) {}
                if (ok) success++
            }
            onProgress((idx + 1).toFloat() / items.size.coerceAtLeast(1).toFloat())
        }
        success
    }

    suspend fun computeCacheSizeBytes(context: Context): Long = withContext(Dispatchers.IO) {
        folderSize(context.cacheDir) + (context.externalCacheDir?.let { folderSize(it) } ?: 0L)
    }

    suspend fun clearCache(context: Context): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            context.externalCacheDir?.listFiles()?.forEach { it.deleteRecursively() }
            true
        }.getOrDefault(false)
    }

    private fun folderSize(dir: File): Long {
        if (!dir.exists()) return 0L
        var total = 0L
        dir.walkTopDown().forEach { f ->
            if (f.isFile) total += f.length()
        }
        return total
    }
}

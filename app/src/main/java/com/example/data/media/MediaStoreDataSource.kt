package com.example.data.media

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.data.model.MediaItem
import com.example.data.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MediaStoreDataSource(private val context: Context) {

    suspend fun loadDeviceMedia(): List<MediaItem> = withContext(Dispatchers.IO) {
        val images = queryCollection(
            collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            type = MediaType.IMAGE,
        )
        val videos = queryCollection(
            collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            type = MediaType.VIDEO,
        )
        (images + videos).sortedByDescending { it.dateTakenMillis }
    }

    private fun queryCollection(
        collection: Uri,
        type: MediaType,
    ): List<MediaItem> {
        val items = mutableListOf<MediaItem>()
        val isQOrHigher = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

        val projection = mutableListOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.WIDTH,
            MediaStore.MediaColumns.HEIGHT,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
        ).apply {
            if (isQOrHigher) {
                add(MediaStore.MediaColumns.RELATIVE_PATH)
                add(MediaStore.MediaColumns.DATE_TAKEN)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.MediaColumns.DATA)
            }
            if (type == MediaType.VIDEO) {
                add(MediaStore.Video.VideoColumns.DURATION)
            }
        }.toTypedArray()

        val sortOrder = "${MediaStore.MediaColumns.DATE_ADDED} DESC"

        val cursor = try {
            context.contentResolver.query(collection, projection, null, null, sortOrder)
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            null
        }

        cursor?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameCol = c.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
            val mimeCol = c.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
            val sizeCol = c.getColumnIndex(MediaStore.MediaColumns.SIZE)
            val dateAddedCol = c.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)
            val dateModCol = c.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
            val widthCol = c.getColumnIndex(MediaStore.MediaColumns.WIDTH)
            val heightCol = c.getColumnIndex(MediaStore.MediaColumns.HEIGHT)
            val bucketCol = c.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            val relPathCol = if (isQOrHigher) c.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH) else -1
            val dateTakenCol = if (isQOrHigher) c.getColumnIndex(MediaStore.MediaColumns.DATE_TAKEN) else -1
            @Suppress("DEPRECATION")
            val dataCol = if (!isQOrHigher) c.getColumnIndex(MediaStore.MediaColumns.DATA) else -1
            val durationCol = if (type == MediaType.VIDEO) {
                c.getColumnIndex(MediaStore.Video.VideoColumns.DURATION)
            } else {
                -1
            }

            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val uri = ContentUris.withAppendedId(collection, id)
                val name = if (nameCol >= 0) c.getString(nameCol) ?: "media_$id" else "media_$id"
                val mime = if (mimeCol >= 0) {
                    c.getString(mimeCol) ?: if (type == MediaType.VIDEO) "video/mp4" else "image/jpeg"
                } else {
                    if (type == MediaType.VIDEO) "video/mp4" else "image/jpeg"
                }
                val size = if (sizeCol >= 0) c.getLong(sizeCol) else 0L
                val dateAddedSec = if (dateAddedCol >= 0) c.getLong(dateAddedCol) else 0L
                val dateModSec = if (dateModCol >= 0) c.getLong(dateModCol) else 0L
                val rawDateTaken = if (dateTakenCol >= 0) c.getLong(dateTakenCol) else 0L
                val dateMillis = when {
                    rawDateTaken > 0L -> rawDateTaken
                    dateAddedSec > 0L -> dateAddedSec * 1000L
                    dateModSec > 0L -> dateModSec * 1000L
                    else -> System.currentTimeMillis()
                }
                val width = if (widthCol >= 0) c.getInt(widthCol) else 0
                val height = if (heightCol >= 0) c.getInt(heightCol) else 0
                val duration = if (durationCol >= 0) c.getLong(durationCol) else 0L

                val relPath = when {
                    relPathCol >= 0 -> c.getString(relPathCol).orEmpty()
                    dataCol >= 0 -> c.getString(dataCol).orEmpty().substringBeforeLast('/', "")
                    else -> ""
                }
                val bucket = if (bucketCol >= 0) {
                    c.getString(bucketCol)?.takeIf { it.isNotBlank() }
                } else {
                    null
                } ?: relPath.trimEnd('/').substringAfterLast('/').ifBlank { "Otros" }

                val prefix = if (type == MediaType.VIDEO) "vid" else "img"
                items.add(
                    MediaItem(
                        id = "${prefix}_$id",
                        mediaStoreId = id,
                        uri = uri,
                        displayName = name,
                        bucketName = bucket,
                        relativePath = relPath.ifBlank { "/$bucket/" },
                        mimeType = mime,
                        sizeBytes = size,
                        dateTakenMillis = dateMillis,
                        width = width,
                        height = height,
                        durationMillis = duration,
                        type = type,
                        isDemo = false,
                    ),
                )
            }
        }
        return items
    }

    suspend fun deletePermanently(items: List<MediaItem>): Int = withContext(Dispatchers.IO) {
        var deleted = 0
        for (item in items) {
            val uri = item.uri ?: continue
            runCatching {
                val rows = context.contentResolver.delete(uri, null, null)
                if (rows > 0) deleted++
            }
        }
        deleted
    }
}

package com.example.data.media

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.request.Options

/**
 * Lightweight custom Coil Fetcher that loads video thumbnails directly via
 * ContentResolver.loadThumbnail (API 29+) or MediaMetadataRetriever fallback
 * so video tiles in grids and collages show crisp real frames with zero extra libraries.
 */
data class VideoThumbnailRequest(
    val uri: Uri,
    val widthPx: Int = 512,
    val heightPx: Int = 512,
)

class VideoThumbnailFetcher(
    private val context: Context,
    private val data: VideoThumbnailRequest,
) : Fetcher {
    override suspend fun fetch(): FetchResult? {
        val bitmap: Bitmap? = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver.loadThumbnail(
                    data.uri,
                    Size(data.widthPx.coerceAtLeast(256), data.heightPx.coerceAtLeast(256)),
                    null,
                )
            } else {
                extractFrameLegacy(context.contentResolver, data.uri)
            }
        }.getOrElse {
            runCatching { extractFrameLegacy(context.contentResolver, data.uri) }.getOrNull()
        } ?: return null

        return DrawableResult(
            drawable = BitmapDrawable(context.resources, bitmap),
            isSampled = true,
            dataSource = DataSource.DISK,
        )
    }

    private fun extractFrameLegacy(resolver: ContentResolver, uri: Uri): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                retriever.setDataSource(pfd.fileDescriptor)
                retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.frameAtTime
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    class Factory(private val context: Context) : Fetcher.Factory<VideoThumbnailRequest> {
        override fun create(
            data: VideoThumbnailRequest,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher = VideoThumbnailFetcher(context, data)
    }
}

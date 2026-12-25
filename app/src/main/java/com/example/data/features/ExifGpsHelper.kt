package com.example.data.features

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar

data class GeoPhotoPoint(
    val item: MediaItem,
    val latitude: Double,
    val longitude: Double,
    val placeLabel: String,
)

data class MemoryGroup(
    val id: String,
    val title: String,
    val subtitle: String,
    val items: List<MediaItem>,
)

object ExifGpsHelper {

    suspend fun extractGeoPhotos(
        context: Context,
        items: List<MediaItem>,
    ): List<GeoPhotoPoint> = withContext(Dispatchers.IO) {
        val result = mutableListOf<GeoPhotoPoint>()
        for (item in items) {
            if (item.isVideo) continue
            if (item.isDemo) {
                // Curated preview coordinates only in demo mode so the map works out of the box
                val demoCoord = when {
                    item.id.contains("cam_1") -> Triple(39.6953, 3.0176, "Mallorca, ES")
                    item.id.contains("cam_2") -> Triple(40.4168, -3.7038, "Madrid, ES")
                    item.id.contains("cam_3") -> Triple(41.3874, 2.1686, "Barcelona, ES")
                    item.id.contains("fb_1") -> Triple(37.3891, -5.9845, "Sevilla, ES")
                    else -> null
                }
                if (demoCoord != null) {
                    result.add(GeoPhotoPoint(item, demoCoord.first, demoCoord.second, demoCoord.third))
                }
                continue
            }
            val uri = item.uri ?: continue
            val latLng = FloatArray(2)
            val found = runCatching {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    val exif = ExifInterface(pfd.fileDescriptor)
                    exif.getLatLong(latLng)
                } ?: false
            }.getOrDefault(false)

            if (found) {
                val lat = latLng[0].toDouble()
                val lon = latLng[1].toDouble()
                if (lat != 0.0 || lon != 0.0) {
                    val label = "%.3f, %.3f".format(lat, lon)
                    result.add(GeoPhotoPoint(item, lat, lon, label))
                }
            }
        }
        result
    }

    /**
     * Re-encodes image into a clean cache JPEG stripping ALL GPS, device, and EXIF metadata.
     */
    suspend fun stripExifToTempUri(context: Context, item: MediaItem): Uri? =
        withContext(Dispatchers.IO) {
            runCatching {
                val bitmap: Bitmap = when {
                    item.demoResId != null -> BitmapFactory.decodeResource(context.resources, item.demoResId)
                    item.uri != null -> context.contentResolver.openInputStream(item.uri)?.use {
                        BitmapFactory.decodeStream(it)
                    }
                    else -> null
                } ?: return@withContext null

                val sharedDir = File(context.cacheDir, "shared").apply { mkdirs() }
                val cleanName = "clean_${System.currentTimeMillis()}.jpg"
                val outFile = File(sharedDir, cleanName)
                FileOutputStream(outFile).use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 92, stream)
                }
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            }.getOrNull()
        }

    /**
     * Builds "Un día como hoy" / Recuerdos cards by finding anniversaries or past months.
     */
    fun buildMemories(items: List<MediaItem>, isSpanish: Boolean): List<MemoryGroup> {
        if (items.isEmpty()) return emptyList()
        val now = Calendar.getInstance()
        val currYear = now.get(Calendar.YEAR)
        val currDay = now.get(Calendar.DAY_OF_YEAR)

        val sameDayPastYears = items.filter { item ->
            val cal = Calendar.getInstance().apply { timeInMillis = item.dateTakenMillis }
            cal.get(Calendar.YEAR) < currYear && kotlin.math.abs(cal.get(Calendar.DAY_OF_YEAR) - currDay) <= 7
        }

        val monthsAgo = items.filter { item ->
            val days = ((System.currentTimeMillis() - item.dateTakenMillis) / 86_400_000L)
            days in 20..120
        }

        val highlights = items.filter { it.isFavorite }.ifEmpty { items.take(4) }

        return buildList {
            if (sameDayPastYears.isNotEmpty()) {
                add(
                    MemoryGroup(
                        id = "mem_on_this_day",
                        title = if (isSpanish) "Un día como hoy" else "On this day",
                        subtitle = if (isSpanish) "${sameDayPastYears.size} recuerdos" else "${sameDayPastYears.size} memories",
                        items = sameDayPastYears,
                    ),
                )
            }
            if (monthsAgo.isNotEmpty()) {
                add(
                    MemoryGroup(
                        id = "mem_months_ago",
                        title = if (isSpanish) "Hace unos meses" else "A few months ago",
                        subtitle = if (isSpanish) "${monthsAgo.size} fotos" else "${monthsAgo.size} photos",
                        items = monthsAgo.take(8),
                    ),
                )
            }
            if (highlights.isNotEmpty()) {
                add(
                    MemoryGroup(
                        id = "mem_highlights",
                        title = if (isSpanish) "Mejores momentos" else "Best moments",
                        subtitle = if (isSpanish) "${highlights.size} destacadas" else "${highlights.size} featured",
                        items = highlights.take(8),
                    ),
                )
            }
        }
    }
}

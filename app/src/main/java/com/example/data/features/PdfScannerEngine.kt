package com.example.data.features

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

enum class ScanFilterMode(val labelEs: String) {
    ORIGINAL("Original"),
    DOCUMENT_BW("Documento B/N"),
    HIGH_CONTRAST("Alto contraste"),
    MAGIC_COLOR("Color legible"),
}

data class ScannedPage(
    val id: String,
    val original: Bitmap,
    val corners: List<Offset>, // TL, TR, BR, BL normalized 0..1
    val filter: ScanFilterMode = ScanFilterMode.DOCUMENT_BW,
)

object PdfScannerEngine {

    /**
     * Warps quadrilateral selection (4 normalized corners) into a straight rectangle
     * and applies document readability enhancement.
     */
    suspend fun processPage(page: ScannedPage): Bitmap = withContext(Dispatchers.Default) {
        val srcBmp = page.original
        val w = srcBmp.width.toFloat()
        val h = srcBmp.height.toFloat()
        val c = if (page.corners.size == 4) page.corners else listOf(
            Offset(0.05f, 0.05f),
            Offset(0.95f, 0.05f),
            Offset(0.95f, 0.95f),
            Offset(0.05f, 0.95f),
        )

        val srcPts = floatArrayOf(
            c[0].x * w, c[0].y * h,
            c[1].x * w, c[1].y * h,
            c[2].x * w, c[2].y * h,
            c[3].x * w, c[3].y * h,
        )
        val outW = 1080
        val outH = 1528 // A4 proportion
        val dstPts = floatArrayOf(
            0f, 0f,
            outW.toFloat(), 0f,
            outW.toFloat(), outH.toFloat(),
            0f, outH.toFloat(),
        )
        val matrix = Matrix().apply { setPolyToPoly(srcPts, 0, dstPts, 0, 4) }
        val warped = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(warped)
        canvas.drawColor(Color.WHITE)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        paint.colorFilter = when (page.filter) {
            ScanFilterMode.ORIGINAL -> null
            ScanFilterMode.DOCUMENT_BW -> {
                val cm = ColorMatrix().apply { setSaturation(0f) }
                val contrast = 1.65f
                val translate = -85f
                cm.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            contrast, 0f, 0f, 0f, translate,
                            0f, contrast, 0f, 0f, translate,
                            0f, 0f, contrast, 0f, translate,
                            0f, 0f, 0f, 1f, 0f,
                        ),
                    ),
                )
                ColorMatrixColorFilter(cm)
            }
            ScanFilterMode.HIGH_CONTRAST -> {
                val contrast = 2.0f
                val translate = -110f
                ColorMatrixColorFilter(
                    ColorMatrix(
                        floatArrayOf(
                            contrast, 0f, 0f, 0f, translate,
                            0f, contrast, 0f, 0f, translate,
                            0f, 0f, contrast, 0f, translate,
                            0f, 0f, 0f, 1f, 0f,
                        ),
                    ),
                )
            }
            ScanFilterMode.MAGIC_COLOR -> {
                val contrast = 1.38f
                val translate = -40f
                ColorMatrixColorFilter(
                    ColorMatrix(
                        floatArrayOf(
                            contrast, 0f, 0f, 0f, translate,
                            0f, contrast, 0f, 0f, translate,
                            0f, 0f, contrast, 0f, translate,
                            0f, 0f, 0f, 1f, 0f,
                        ),
                    ),
                )
            }
        }
        canvas.drawBitmap(srcBmp, matrix, paint)
        warped
    }

    suspend fun exportPagesToPdf(
        context: Context,
        pages: List<ScannedPage>,
        docName: String = "Escaneo_${System.currentTimeMillis()}",
        onProgress: (Float) -> Unit,
    ): Boolean = withContext(Dispatchers.IO) {
        if (pages.isEmpty()) return@withContext false
        val pdf = PdfDocument()
        try {
            pages.forEachIndexed { idx, page ->
                val bmp = processPage(page)
                val info = PdfDocument.PageInfo.Builder(bmp.width, bmp.height, idx + 1).create()
                val pdfPage = pdf.startPage(info)
                pdfPage.canvas.drawBitmap(bmp, 0f, 0f, null)
                pdf.finishPage(pdfPage)
                onProgress(((idx + 1).toFloat() / pages.size.toFloat()) * 0.85f)
            }

            val fileName = "${docName.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.pdf"
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOCUMENTS}/Galeria")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Files.getContentUri("external")
            }
            val uri = context.contentResolver.insert(collection, values) ?: return@withContext false
            context.contentResolver.openOutputStream(uri)?.use { os -> pdf.writeTo(os) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
            }
            onProgress(1f)
            true
        } catch (_: Exception) {
            false
        } finally {
            pdf.close()
        }
    }

    fun formatPercent(p: Float): String = "${(p * 100).roundToInt()}%"
}

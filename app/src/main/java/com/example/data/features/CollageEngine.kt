package com.example.data.features

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.example.data.editor.ExportFormat
import com.example.data.editor.PhotoExportOptions
import com.example.data.editor.PhotoProcessingEngine
import com.example.data.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class CollageAspect(val label: String, val ratio: Float) {
    SQUARE("1:1", 1f),
    PORTRAIT("4:5", 4f / 5f),
    STORY("9:16", 9f / 16f),
    WIDE("16:9", 16f / 9f),
}

enum class CollageTemplate(val labelEs: String) {
    GRID("Cuadrícula"),
    STRIP_VERTICAL("Tira vertical"),
    STRIP_HORIZONTAL("Tira horizontal"),
    HERO_TOP("Destacada arriba"),
}

object CollageEngine {

    suspend fun renderCollage(
        context: Context,
        items: List<MediaItem>,
        template: CollageTemplate,
        aspect: CollageAspect,
        borderPx: Float,
        cornerRadiusPx: Float,
        bgColorArgb: Int,
        outWidth: Int = 1080,
    ): Bitmap = withContext(Dispatchers.Default) {
        val outHeight = (outWidth / aspect.ratio).roundToInt().coerceIn(540, 2200)
        val result = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        canvas.drawColor(bgColorArgb)

        val selected = items.take(9)
        if (selected.isEmpty()) return@withContext result

        val bitmaps = selected.mapNotNull {
            PhotoProcessingEngine.loadEditableBitmap(context, it, 640)
        }
        if (bitmaps.isEmpty()) return@withContext result

        val rects = computeSlots(bitmaps.size, template, outWidth.toFloat(), outHeight.toFloat(), borderPx)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        bitmaps.forEachIndexed { idx, bmp ->
            val slot = rects.getOrNull(idx) ?: return@forEachIndexed
            val path = Path().apply {
                addRoundRect(slot, cornerRadiusPx, cornerRadiusPx, Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(path)
            drawCenterCrop(canvas, bmp, slot, paint)
            canvas.restore()
        }
        result
    }

    private fun computeSlots(
        count: Int,
        template: CollageTemplate,
        w: Float,
        h: Float,
        pad: Float,
    ): List<RectF> = when (template) {
        CollageTemplate.STRIP_VERTICAL -> {
            val slotH = (h - pad * (count + 1)) / count
            List(count) { i ->
                RectF(pad, pad + i * (slotH + pad), w - pad, pad + i * (slotH + pad) + slotH)
            }
        }
        CollageTemplate.STRIP_HORIZONTAL -> {
            val slotW = (w - pad * (count + 1)) / count
            List(count) { i ->
                RectF(pad + i * (slotW + pad), pad, pad + i * (slotW + pad) + slotW, h - pad)
            }
        }
        CollageTemplate.HERO_TOP -> {
            if (count <= 1) {
                listOf(RectF(pad, pad, w - pad, h - pad))
            } else {
                val topH = (h - pad * 3) * 0.56f
                val bottomH = h - pad * 3 - topH
                val rest = count - 1
                val cellW = (w - pad * (rest + 1)) / rest
                buildList {
                    add(RectF(pad, pad, w - pad, pad + topH))
                    for (i in 0 until rest) {
                        val left = pad + i * (cellW + pad)
                        add(RectF(left, pad * 2 + topH, left + cellW, pad * 2 + topH + bottomH))
                    }
                }
            }
        }
        CollageTemplate.GRID -> {
            val cols = ceil(sqrt(count.toDouble())).toInt().coerceAtLeast(1)
            val rows = ceil(count.toDouble() / cols).toInt().coerceAtLeast(1)
            val cellW = (w - pad * (cols + 1)) / cols
            val cellH = (h - pad * (rows + 1)) / rows
            List(count) { i ->
                val r = i / cols
                val c = i % cols
                val left = pad + c * (cellW + pad)
                val top = pad + r * (cellH + pad)
                RectF(left, top, left + cellW, top + cellH)
            }
        }
    }

    private fun drawCenterCrop(canvas: Canvas, bmp: Bitmap, dst: RectF, paint: Paint) {
        val srcRatio = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
        val dstRatio = dst.width() / dst.height().coerceAtLeast(1f)
        val srcRect = if (srcRatio > dstRatio) {
            val newW = bmp.height * dstRatio
            val left = (bmp.width - newW) / 2f
            android.graphics.Rect(left.roundToInt(), 0, (left + newW).roundToInt(), bmp.height)
        } else {
            val newH = bmp.width / dstRatio
            val top = (bmp.height - newH) / 2f
            android.graphics.Rect(0, top.roundToInt(), bmp.width, (top + newH).roundToInt())
        }
        canvas.drawBitmap(bmp, srcRect, dst, paint)
    }

    suspend fun saveCollage(context: Context, bitmap: Bitmap): Boolean =
        PhotoProcessingEngine.exportToGallery(
            context = context,
            bitmap = bitmap,
            baseName = "Collage_${System.currentTimeMillis()}",
            options = PhotoExportOptions(ExportFormat.JPG, 95),
        ) {}
}

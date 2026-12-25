package com.example.data.editor

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

object PhotoProcessingEngine {

    suspend fun loadEditableBitmap(
        context: Context,
        item: MediaItem,
        maxDimension: Int = 1280,
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (item.demoResId != null) {
                BitmapFactory.decodeResource(context.resources, item.demoResId, bounds)
                bounds.inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
                bounds.inJustDecodeBounds = false
                BitmapFactory.decodeResource(context.resources, item.demoResId, bounds)
            } else {
                val uri = item.uri ?: return@withContext null
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                bounds.inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
                bounds.inJustDecodeBounds = false
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
            }
        }.getOrNull()?.let { decoded ->
            val maxSide = max(decoded.width, decoded.height)
            if (maxSide > maxDimension) {
                val ratio = maxDimension.toFloat() / maxSide.toFloat()
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * ratio).roundToInt().coerceAtLeast(1),
                    (decoded.height * ratio).roundToInt().coerceAtLeast(1),
                    true,
                )
            } else {
                decoded.copy(Bitmap.Config.ARGB_8888, true)
            }
        }
    }

    private fun computeSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        var w = width
        var h = height
        while (max(w, h) > maxDim * 2) {
            w /= 2
            h /= 2
            sample *= 2
        }
        return sample
    }

    fun computeHistogram(bitmap: Bitmap): HistogramData {
        val bins = 64
        val red = IntArray(bins)
        val green = IntArray(bins)
        val blue = IntArray(bins)
        val w = bitmap.width
        val h = bitmap.height
        val step = max(1, min(w, h) / 140)
        var totalSampled = 0
        var clipped = 0
        var crushed = 0

        for (y in 0 until h step step) {
            for (x in 0 until w step step) {
                val px = bitmap.getPixel(x, y)
                val r = Color.red(px)
                val g = Color.green(px)
                val b = Color.blue(px)
                red[(r * bins) / 256]++
                green[(g * bins) / 256]++
                blue[(b * bins) / 256]++
                if (r >= 250 || g >= 250 || b >= 250) clipped++
                if (r <= 6 && g <= 6 && b <= 6) crushed++
                totalSampled++
            }
        }

        val maxCount = max(1, max(red.maxOrNull() ?: 1, max(green.maxOrNull() ?: 1, blue.maxOrNull() ?: 1)))
        val denom = totalSampled.coerceAtLeast(1).toFloat()
        return HistogramData(
            red = red,
            green = green,
            blue = blue,
            maxCount = maxCount,
            clippedHighlightsPercent = (clipped / denom) * 100f,
            crushedShadowsPercent = (crushed / denom) * 100f,
        )
    }

    /**
     * Auto-enhances exposure, contrast, shadows, highlights, vibrance, and gray-world white balance.
     */
    fun computeAutoEnhance(bitmap: Bitmap): PhotoEditParams {
        val w = bitmap.width
        val h = bitmap.height
        val step = max(1, min(w, h) / 100)
        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var count = 0
        var lumaSum = 0.0
        var minL = 255
        var maxL = 0
        for (y in 0 until h step step) {
            for (x in 0 until w step step) {
                val px = bitmap.getPixel(x, y)
                val r = Color.red(px)
                val g = Color.green(px)
                val b = Color.blue(px)
                val l = (0.299 * r + 0.587 * g + 0.114 * b).toInt()
                sumR += r; sumG += g; sumB += b
                lumaSum += l
                if (l < minL) minL = l
                if (l > maxL) maxL = l
                count++
            }
        }
        val avgL = (lumaSum / count.coerceAtLeast(1)).toFloat()
        val avgR = sumR / count.coerceAtLeast(1)
        val avgB = sumB / count.coerceAtLeast(1)
        val exposureFix = ((128f - avgL) * 0.42f).coerceIn(-35f, 35f)
        val contrastFix = if (maxL - minL < 210) 18f else 8f
        val tempFix = ((avgB - avgR) * 0.35).toFloat().coerceIn(-25f, 25f)
        return PhotoEditParams(
            exposure = exposureFix,
            contrast = contrastFix,
            highlights = if (maxL > 240) -18f else -6f,
            shadows = if (avgL < 115) 24f else 10f,
            temperature = tempFix,
            vibrance = 18f,
            clarity = 12f,
        )
    }

    fun computeAutoWhiteBalance(bitmap: Bitmap, current: PhotoEditParams): PhotoEditParams {
        val step = max(1, min(bitmap.width, bitmap.height) / 100)
        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var count = 0
        for (y in 0 until bitmap.height step step) {
            for (x in 0 until bitmap.width step step) {
                val px = bitmap.getPixel(x, y)
                sumR += Color.red(px); sumG += Color.green(px); sumB += Color.blue(px)
                count++
            }
        }
        val avgR = sumR / count.coerceAtLeast(1)
        val avgG = sumG / count.coerceAtLeast(1)
        val avgB = sumB / count.coerceAtLeast(1)
        val gray = (avgR + avgG + avgB) / 3.0
        val temp = ((avgB - avgR) * 0.55).toFloat().coerceIn(-45f, 45f)
        val tint = ((avgG - gray) * 0.5).toFloat().coerceIn(-35f, 35f)
        return current.copy(temperature = temp, tint = tint)
    }

    suspend fun applyEdits(
        source: Bitmap,
        snapshot: PhotoEditorSnapshot,
    ): Bitmap = withContext(Dispatchers.Default) {
        val p = snapshot.params
        val geom = snapshot.geometry
        val retouch = snapshot.retouch

        // 1. Copy pixels to mutable bitmap
        var working = source.copy(Bitmap.Config.ARGB_8888, true)

        // 2. Apply healing / magic eraser patches before global tone grading
        if (retouch.healingStrokes.isNotEmpty()) {
            applyHealingStrokes(working, retouch.healingStrokes)
        }

        // 3. Apply tone, color, curve, HSL, LUT, clarity & grain in a single fast pass
        if (!p.isNeutral || !snapshot.curves.isNeutral || !snapshot.hsl.isNeutral) {
            applyPixelGrading(working, p, snapshot.curves, snapshot.hsl)
        }

        // 4. Optional noise reduction (fast edge-preserving blur) & sharpness / upscale
        if (retouch.noiseReduction > 1f) {
            working = applyFastBlurBlend(working, radius = 1, blend = (retouch.noiseReduction / 100f) * 0.65f)
        }
        if (retouch.sharpnessUpscale > 1f || p.clarity > 2f || p.texture > 2f) {
            val amount = (retouch.sharpnessUpscale / 100f) * 0.9f + (max(0f, p.clarity) + max(0f, p.texture)) / 300f
            working = applyUnsharpMask(working, amount.coerceIn(0f, 1.15f))
        }

        // 5. Optional portrait bokeh background blur with selective focus center
        if (retouch.portraitEnabled) {
            working = applyPortraitBlur(working, retouch.apertureFStop, retouch.focusCenter.x, retouch.focusCenter.y)
        }

        // 6. Geometry (rotate 90°, straighten, flip, perspective, aspect crop)
        working = applyGeometry(working, geom)

        // 7. Vignette overlay
        if (p.vignette > 0.5f) {
            applyVignette(working, p.vignette / 100f)
        }

        // 8. Vector drawing strokes, shapes, stickers, watermarks & text overlays
        if (retouch.strokes.isNotEmpty() || retouch.textOverlays.isNotEmpty() || retouch.stickers.isNotEmpty()) {
            drawOverlays(working, retouch)
        }

        working
    }

    private fun buildCurveLut(points: List<Float>): IntArray {
        val lut = IntArray(256)
        val pts = if (points.size == 5) points else listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        for (i in 0..255) {
            val t = i / 255f
            val seg = (t * 4f).toInt().coerceIn(0, 3)
            val localT = (t * 4f) - seg
            // Smoothstep interpolation between control points
            val smooth = localT * localT * (3f - 2f * localT)
            val y = pts[seg] + (pts[seg + 1] - pts[seg]) * smooth
            lut[i] = (y.coerceIn(0f, 1f) * 255f).roundToInt()
        }
        return lut
    }

    private fun applyPixelGrading(
        bitmap: Bitmap,
        p: PhotoEditParams,
        curves: ToneCurves,
        hslMixer: HslMixer,
    ) {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val rgbLut = buildCurveLut(curves.rgb)
        val rLut = buildCurveLut(curves.red)
        val gLut = buildCurveLut(curves.green)
        val bLut = buildCurveLut(curves.blue)

        val expGain = 2f.pow(p.exposure / 55f)
        val contrastFactor = ((p.contrast + 100f) / 100f).pow(1.45f)
        val satFactor = 1f + (p.saturation / 100f)
        val vibFactor = p.vibrance / 100f
        val tempShift = p.temperature * 0.58f
        val tintShift = p.tint * 0.48f
        val blacksShift = p.blacks * 0.45f
        val whitesShift = p.whites * 0.45f
        val shadowsShift = p.shadows * 0.55f
        val highlightsShift = p.highlights * 0.55f
        val grainStrength = (p.grain / 100f) * 28f
        val useHsl = !hslMixer.isNeutral
        val hsv = FloatArray(3)
        val rng = Random(42)

        for (i in pixels.indices) {
            val px = pixels[i]
            val a = px ushr 24
            var r = ((px shr 16) and 0xFF).toFloat()
            var g = ((px shr 8) and 0xFF).toFloat()
            var b = (px and 0xFF).toFloat()

            // Exposure
            r *= expGain; g *= expGain; b *= expGain

            // Whites / Blacks / Highlights / Shadows
            val luma = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
            val shadowMask = (1f - luma).coerceIn(0f, 1f).pow(2f)
            val highlightMask = luma.coerceIn(0f, 1f).pow(2f)
            val toneDelta = shadowsShift * shadowMask + highlightsShift * highlightMask +
                blacksShift * (1f - luma).pow(4f) + whitesShift * luma.pow(4f)
            r += toneDelta; g += toneDelta; b += toneDelta

            // Contrast
            r = (r - 128f) * contrastFactor + 128f
            g = (g - 128f) * contrastFactor + 128f
            b = (b - 128f) * contrastFactor + 128f

            // Temperature & Tint
            r += tempShift + tintShift * 0.35f
            g -= tintShift * 0.65f
            b -= tempShift - tintShift * 0.35f

            // Vibrance + Saturation
            val gray = 0.299f * r + 0.587f * g + 0.114f * b
            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val currSat = if (maxC > 1f) (maxC - minC) / maxC else 0f
            val vibGain = satFactor + vibFactor * (1f - currSat) * 0.85f
            r = gray + (r - gray) * vibGain
            g = gray + (g - gray) * vibGain
            b = gray + (b - gray) * vibGain

            // Tone Curves LUT
            r = rLut[rgbLut[r.roundToInt().coerceIn(0, 255)]].toFloat()
            g = gLut[rgbLut[g.roundToInt().coerceIn(0, 255)]].toFloat()
            b = bLut[rgbLut[b.roundToInt().coerceIn(0, 255)]].toFloat()

            // HSL Selective Color Mixer
            if (useHsl) {
                Color.RGBToHSV(
                    r.roundToInt().coerceIn(0, 255),
                    g.roundToInt().coerceIn(0, 255),
                    b.roundToInt().coerceIn(0, 255),
                    hsv,
                )
                val hue = hsv[0]
                var hDelta = 0f
                var sDelta = 0f
                var vDelta = 0f
                for (band in HslBand.entries) {
                    val adj = hslMixer.get(band)
                    if (adj.hueShift == 0f && adj.saturation == 0f && adj.luminance == 0f) continue
                    val dist = hueDistance(hue, band.centerHue)
                    if (dist < 42f) {
                        val weight = cos((dist / 42f) * (PI / 2.0)).toFloat().coerceAtLeast(0f)
                        hDelta += adj.hueShift * weight
                        sDelta += (adj.saturation / 100f) * weight
                        vDelta += (adj.luminance / 100f) * 0.55f * weight
                    }
                }
                if (hDelta != 0f || sDelta != 0f || vDelta != 0f) {
                    hsv[0] = (hsv[0] + hDelta + 360f) % 360f
                    hsv[1] = (hsv[1] * (1f + sDelta)).coerceIn(0f, 1f)
                    hsv[2] = (hsv[2] + vDelta * hsv[2]).coerceIn(0f, 1f)
                    val out = Color.HSVToColor(hsv)
                    r = Color.red(out).toFloat()
                    g = Color.green(out).toFloat()
                    b = Color.blue(out).toFloat()
                }
            }

            // Cinematic LUT Preset
            if (p.lutPreset != PhotoLutPreset.ORIGINAL && p.lutIntensity > 0f) {
                val (lr, lg, lb) = applyLutPreset(r, g, b, p.lutPreset)
                val k = p.lutIntensity
                r += (lr - r) * k
                g += (lg - g) * k
                b += (lb - b) * k
            }

            // Film grain
            if (grainStrength > 0.5f) {
                val noise = (rng.nextFloat() - 0.5f) * 2f * grainStrength
                r += noise; g += noise; b += noise
            }

            pixels[i] = (a shl 24) or
                (r.roundToInt().coerceIn(0, 255) shl 16) or
                (g.roundToInt().coerceIn(0, 255) shl 8) or
                b.roundToInt().coerceIn(0, 255)
        }

        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
    }

    private fun hueDistance(a: Float, b: Float): Float {
        val diff = abs(a - b) % 360f
        return if (diff > 180f) 360f - diff else diff
    }

    private fun applyLutPreset(r: Float, g: Float, b: Float, preset: PhotoLutPreset): Triple<Float, Float, Float> {
        val luma = 0.299f * r + 0.587f * g + 0.114f * b
        return when (preset) {
            PhotoLutPreset.ORIGINAL -> Triple(r, g, b)
            PhotoLutPreset.CINE_TEAL -> {
                val s = (1f - (luma / 255f)).coerceIn(0f, 1f)
                val h = (luma / 255f).coerceIn(0f, 1f)
                Triple(r + h * 26f - s * 18f, g + s * 6f, b + s * 28f - h * 14f)
            }
            PhotoLutPreset.KODAK_GOLD -> Triple(r * 1.09f + 8f, g * 1.02f + 2f, b * 0.86f)
            PhotoLutPreset.FUJI_VELVIA -> Triple(
                luma + (r - luma) * 1.28f,
                luma + (g - luma) * 1.32f + 5f,
                luma + (b - luma) * 1.22f + 8f,
            )
            PhotoLutPreset.NOIR_BW -> {
                val c = ((luma - 128f) * 1.32f + 128f)
                Triple(c, c, c)
            }
            PhotoLutPreset.WARM_SUNSET -> Triple(r * 1.14f + 12f, g * 0.96f, b * 0.82f + 12f)
            PhotoLutPreset.ARCTIC_MATTE -> Triple(r * 0.9f + 18f, g * 0.97f + 20f, b * 1.08f + 24f)
            PhotoLutPreset.VINTAGE_90S -> Triple(
                r * 0.94f + 22f,
                g * 0.93f + 16f,
                b * 0.84f + 18f,
            )
        }
    }

    private fun applyHealingStrokes(bitmap: Bitmap, strokes: List<DrawStroke>) {
        val w = bitmap.width
        val h = bitmap.height
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (stroke in strokes) {
            val radius = (stroke.strokeWidthNorm * min(w, h) * 0.6f).roundToInt().coerceIn(10, 80)
            for (pt in stroke.points) {
                val cx = (pt.x * w).roundToInt().coerceIn(0, w - 1)
                val cy = (pt.y * h).roundToInt().coerceIn(0, h - 1)
                // Sample clean ring around brush spot for local content-aware patch blending
                var sr = 0; var sg = 0; var sb = 0; var cnt = 0
                val ring = (radius * 1.4f).roundToInt()
                for (ang in 0 until 8) {
                    val rad = ang * (PI / 4.0)
                    val sx = (cx + cos(rad) * ring).roundToInt().coerceIn(0, w - 1)
                    val sy = (cy + sin(rad) * ring).roundToInt().coerceIn(0, h - 1)
                    val px = bitmap.getPixel(sx, sy)
                    sr += Color.red(px); sg += Color.green(px); sb += Color.blue(px)
                    cnt++
                }
                if (cnt > 0) {
                    val patchColor = Color.rgb(sr / cnt, sg / cnt, sb / cnt)
                    paint.shader = RadialGradient(
                        cx.toFloat(), cy.toFloat(), radius.toFloat(),
                        intArrayOf(patchColor, Color.argb(0, sr / cnt, sg / cnt, sb / cnt)),
                        floatArrayOf(0.35f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                    canvas.drawCircle(cx.toFloat(), cy.toFloat(), radius.toFloat(), paint)
                }
            }
        }
    }

    private fun applyFastBlurBlend(source: Bitmap, radius: Int, blend: Float): Bitmap {
        val smallW = (source.width / (2 + radius)).coerceAtLeast(16)
        val smallH = (source.height / (2 + radius)).coerceAtLeast(16)
        val down = Bitmap.createScaledBitmap(source, smallW, smallH, true)
        val blurred = Bitmap.createScaledBitmap(down, source.width, source.height, true)
        val out = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha = (blend.coerceIn(0f, 1f) * 255).roundToInt() }
        canvas.drawBitmap(blurred, 0f, 0f, paint)
        return out
    }

    private fun applyUnsharpMask(source: Bitmap, amount: Float): Bitmap {
        if (amount <= 0.02f) return source
        val w = source.width
        val h = source.height
        val blurred = Bitmap.createScaledBitmap(
            Bitmap.createScaledBitmap(source, (w / 2).coerceAtLeast(1), (h / 2).coerceAtLeast(1), true),
            w, h, true,
        )
        val srcPx = IntArray(w * h)
        val blurPx = IntArray(w * h)
        source.getPixels(srcPx, 0, w, 0, 0, w, h)
        blurred.getPixels(blurPx, 0, w, 0, 0, w, h)
        for (i in srcPx.indices) {
            val sp = srcPx[i]
            val bp = blurPx[i]
            val a = sp ushr 24
            val r = (((sp shr 16) and 0xFF) + (((sp shr 16) and 0xFF) - ((bp shr 16) and 0xFF)) * amount).roundToInt().coerceIn(0, 255)
            val g = (((sp shr 8) and 0xFF) + (((sp shr 8) and 0xFF) - ((bp shr 8) and 0xFF)) * amount).roundToInt().coerceIn(0, 255)
            val b = ((sp and 0xFF) + ((sp and 0xFF) - (bp and 0xFF)) * amount).roundToInt().coerceIn(0, 255)
            srcPx[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(srcPx, 0, w, 0, 0, w, h)
        return out
    }

    private fun applyPortraitBlur(source: Bitmap, fStop: Float, focusX: Float, focusY: Float): Bitmap {
        val blurStrength = ((16f - fStop) / 14.6f).coerceIn(0.05f, 1f)
        val scaleDown = (4 + (blurStrength * 10)).roundToInt().coerceIn(3, 14)
        val down = Bitmap.createScaledBitmap(
            source,
            (source.width / scaleDown).coerceAtLeast(16),
            (source.height / scaleDown).coerceAtLeast(16),
            true,
        )
        val blurred = Bitmap.createScaledBitmap(down, source.width, source.height, true)
        val result = blurred.copy(Bitmap.Config.ARGB_8888, true)

        val mask = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val maskCanvas = Canvas(mask)
        val cx = focusX * source.width
        val cy = focusY * source.height
        val radius = min(source.width, source.height) * (0.28f + (1f - blurStrength) * 0.25f)
        val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, radius * 1.4f,
                intArrayOf(Color.BLACK, Color.BLACK, Color.TRANSPARENT),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        maskCanvas.drawRect(0f, 0f, source.width.toFloat(), source.height.toFloat(), maskPaint)

        val sharpLayer = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val sharpCanvas = Canvas(sharpLayer)
        sharpCanvas.drawBitmap(source, 0f, 0f, null)
        sharpCanvas.drawBitmap(
            mask, 0f, 0f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) },
        )

        val finalCanvas = Canvas(result)
        finalCanvas.drawBitmap(sharpLayer, 0f, 0f, null)
        return result
    }

    private fun applyGeometry(source: Bitmap, geom: GeometryParams): Bitmap {
        var working = source
        val totalAngle = geom.rotation90Steps * 90f + geom.straightenDeg
        if (totalAngle != 0f || geom.flipHorizontal || geom.flipVertical) {
            val matrix = Matrix().apply {
                postScale(if (geom.flipHorizontal) -1f else 1f, if (geom.flipVertical) -1f else 1f)
                postRotate(totalAngle)
            }
            working = Bitmap.createBitmap(working, 0, 0, working.width, working.height, matrix, true)
        }

        if (geom.perspectiveX != 0f || geom.perspectiveY != 0f) {
            val w = working.width.toFloat()
            val h = working.height.toFloat()
            val dx = (geom.perspectiveX / 100f) * w * 0.35f
            val dy = (geom.perspectiveY / 100f) * h * 0.35f
            val src = floatArrayOf(0f, 0f, w, 0f, w, h, 0f, h)
            val dst = floatArrayOf(
                max(0f, dx), max(0f, dy),
                min(w, w + dx), max(0f, -dy),
                min(w, w - dx), min(h, h - dy),
                max(0f, -dx), min(h, h + dy),
            )
            val pMatrix = Matrix().apply { setPolyToPoly(src, 0, dst, 0, 4) }
            val out = Bitmap.createBitmap(working.width, working.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            canvas.drawColor(Color.BLACK)
            canvas.drawBitmap(working, pMatrix, Paint(Paint.FILTER_BITMAP_FLAG))
            working = out
        }

        val targetRatio = geom.aspectRatio.ratio
        if (targetRatio != null) {
            val w = working.width.toFloat()
            val h = working.height.toFloat()
            val currRatio = w / h
            val (cropW, cropH) = if (currRatio > targetRatio) {
                (h * targetRatio).roundToInt() to h.roundToInt()
            } else {
                w.roundToInt() to (w / targetRatio).roundToInt()
            }
            val startX = ((working.width - cropW) / 2).coerceAtLeast(0)
            val startY = ((working.height - cropH) / 2).coerceAtLeast(0)
            working = Bitmap.createBitmap(
                working,
                startX,
                startY,
                cropW.coerceAtMost(working.width - startX),
                cropH.coerceAtMost(working.height - startY),
            )
        }
        return working
    }

    private fun applyVignette(bitmap: Bitmap, strength: Float) {
        val canvas = Canvas(bitmap)
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        val radius = sqrt(w * w + h * h) * 0.56f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w / 2f, h / 2f, radius,
                intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb((strength * 200).roundToInt(), 0, 0, 0)),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w, h, paint)
    }

    private fun drawOverlays(bitmap: Bitmap, retouch: RetouchParams) {
        val canvas = Canvas(bitmap)
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        val minDim = min(w, h)

        for (stroke in retouch.strokes) {
            if (stroke.points.size < 2) continue
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (stroke.tool == RetouchTool.HIGHLIGHTER) {
                    Color.argb(115, Color.red(stroke.colorArgb), Color.green(stroke.colorArgb), Color.blue(stroke.colorArgb))
                } else {
                    stroke.colorArgb
                }
                strokeWidth = (stroke.strokeWidthNorm * minDim).coerceAtLeast(3f)
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val first = stroke.points.first()
            val last = stroke.points.last()
            when (stroke.tool) {
                RetouchTool.SHAPE_RECT -> {
                    canvas.drawRoundRect(
                        RectF(first.x * w, first.y * h, last.x * w, last.y * h),
                        12f, 12f, paint,
                    )
                }
                RetouchTool.SHAPE_CIRCLE -> {
                    canvas.drawOval(RectF(first.x * w, first.y * h, last.x * w, last.y * h), paint)
                }
                RetouchTool.SHAPE_ARROW -> {
                    canvas.drawLine(first.x * w, first.y * h, last.x * w, last.y * h, paint)
                    val angle = kotlin.math.atan2((last.y - first.y) * h, (last.x - first.x) * w)
                    val headLen = paint.strokeWidth * 4.5f
                    val x1 = last.x * w - headLen * cos(angle - 0.5).toFloat()
                    val y1 = last.y * h - headLen * sin(angle - 0.5).toFloat()
                    val x2 = last.x * w - headLen * cos(angle + 0.5).toFloat()
                    val y2 = last.y * h - headLen * sin(angle + 0.5).toFloat()
                    canvas.drawLine(last.x * w, last.y * h, x1, y1, paint)
                    canvas.drawLine(last.x * w, last.y * h, x2, y2, paint)
                }
                else -> {
                    val path = Path().apply {
                        moveTo(first.x * w, first.y * h)
                        for (idx in 1 until stroke.points.size) {
                            lineTo(stroke.points[idx].x * w, stroke.points[idx].y * h)
                        }
                    }
                    canvas.drawPath(path, paint)
                }
            }
        }

        for (sticker in retouch.stickers) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((sticker.alpha * 255).roundToInt(), 255, 255, 255)
                textSize = minDim * 0.065f * sticker.scale
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                setShadowLayer(8f, 0f, 3f, Color.argb(140, 0, 0, 0))
            }
            canvas.drawText(sticker.label, sticker.normalizedX * w, sticker.normalizedY * h, paint)
        }

        for (textItem in retouch.textOverlays) {
            val typeface = when (textItem.font) {
                OverlayFont.SANS -> Typeface.SANS_SERIF
                OverlayFont.DISPLAY -> Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                OverlayFont.SERIF -> Typeface.SERIF
                OverlayFont.MONO -> Typeface.MONOSPACE
            }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textItem.colorArgb
                textSize = minDim * 0.085f * textItem.scale
                this.typeface = typeface
                textAlign = Paint.Align.CENTER
                if (textItem.hasShadow) {
                    setShadowLayer(12f, 0f, 4f, Color.argb(190, 0, 0, 0))
                }
            }
            canvas.drawText(textItem.text, textItem.normalizedX * w, textItem.normalizedY * h, paint)
        }
    }

    suspend fun exportToGallery(
        context: Context,
        bitmap: Bitmap,
        baseName: String,
        options: PhotoExportOptions,
        onProgress: (Float) -> Unit,
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            onProgress(0.25f)
            val cleanBase = baseName.substringBeforeLast('.').replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val fileName = "${cleanBase}_edit_${System.currentTimeMillis()}.${options.format.extension}"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, options.format.mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Galeria")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext false
            onProgress(0.6f)
            val compressFormat = when (options.format) {
                ExportFormat.JPG -> Bitmap.CompressFormat.JPEG
                ExportFormat.PNG -> Bitmap.CompressFormat.PNG
                ExportFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSLESS
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
            }
            val stream: OutputStream = context.contentResolver.openOutputStream(uri) ?: return@withContext false
            stream.use { bitmap.compress(compressFormat, options.quality.coerceIn(1, 100), it) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
            }
            onProgress(1f)
            true
        }.getOrDefault(false)
    }
}

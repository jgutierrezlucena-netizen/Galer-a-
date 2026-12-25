package com.example.data.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color

enum class PhotoLutPreset(val labelEs: String, val labelEn: String) {
    ORIGINAL("Original", "Original"),
    CINE_TEAL("Cine Teal", "Cine Teal"),
    KODAK_GOLD("Kodak Gold", "Kodak Gold"),
    FUJI_VELVIA("Velvia", "Velvia"),
    NOIR_BW("Noir B/N", "Noir B&W"),
    WARM_SUNSET("Atardecer", "Sunset"),
    ARCTIC_MATTE("Ártico", "Arctic"),
    VINTAGE_90S("Vintage 90s", "Vintage 90s"),
}

data class PhotoEditParams(
    val exposure: Float = 0f,        // -100..100
    val contrast: Float = 0f,        // -100..100
    val highlights: Float = 0f,      // -100..100
    val shadows: Float = 0f,         // -100..100
    val whites: Float = 0f,          // -100..100
    val blacks: Float = 0f,          // -100..100
    val temperature: Float = 0f,     // -100..100
    val tint: Float = 0f,            // -100..100
    val vibrance: Float = 0f,        // -100..100
    val saturation: Float = 0f,      // -100..100
    val clarity: Float = 0f,         // -100..100
    val texture: Float = 0f,         // -100..100
    val vignette: Float = 0f,        // 0..100
    val grain: Float = 0f,           // 0..100
    val lutPreset: PhotoLutPreset = PhotoLutPreset.ORIGINAL,
    val lutIntensity: Float = 1f,    // 0..1
) {
    val isNeutral: Boolean
        get() = exposure == 0f && contrast == 0f && highlights == 0f && shadows == 0f &&
            whites == 0f && blacks == 0f && temperature == 0f && tint == 0f &&
            vibrance == 0f && saturation == 0f && clarity == 0f && texture == 0f &&
            vignette == 0f && grain == 0f && lutPreset == PhotoLutPreset.ORIGINAL
}

enum class ToneCurveChannel(val label: String) {
    RGB("RGB"),
    RED("R"),
    GREEN("G"),
    BLUE("B"),
}

data class ToneCurves(
    val rgb: List<Float> = listOf(0f, 0.25f, 0.5f, 0.75f, 1f),
    val red: List<Float> = listOf(0f, 0.25f, 0.5f, 0.75f, 1f),
    val green: List<Float> = listOf(0f, 0.25f, 0.5f, 0.75f, 1f),
    val blue: List<Float> = listOf(0f, 0.25f, 0.5f, 0.75f, 1f),
) {
    fun pointsFor(channel: ToneCurveChannel): List<Float> = when (channel) {
        ToneCurveChannel.RGB -> rgb
        ToneCurveChannel.RED -> red
        ToneCurveChannel.GREEN -> green
        ToneCurveChannel.BLUE -> blue
    }

    fun updatePoint(channel: ToneCurveChannel, index: Int, value: Float): ToneCurves {
        val clamped = value.coerceIn(0f, 1f)
        val updated = pointsFor(channel).toMutableList().apply {
            if (index in indices) this[index] = clamped
        }
        return when (channel) {
            ToneCurveChannel.RGB -> copy(rgb = updated)
            ToneCurveChannel.RED -> copy(red = updated)
            ToneCurveChannel.GREEN -> copy(green = updated)
            ToneCurveChannel.BLUE -> copy(blue = updated)
        }
    }

    val isNeutral: Boolean
        get() {
            val base = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
            return rgb == base && red == base && green == base && blue == base
        }
}

enum class HslBand(val labelEs: String, val centerHue: Float, val swatch: Color) {
    RED("Rojo", 0f, Color(0xFFE53935)),
    ORANGE("Naranja", 30f, Color(0xFFFB8C00)),
    YELLOW("Amarillo", 60f, Color(0xFFFDD835)),
    GREEN("Verde", 120f, Color(0xFF43A047)),
    AQUA("Cian", 180f, Color(0xFF00ACC1)),
    BLUE("Azul", 225f, Color(0xFF1E88E5)),
    PURPLE("Violeta", 275f, Color(0xFF8E24AA)),
    MAGENTA("Magenta", 320f, Color(0xFFD81B60)),
}

data class HslAdjustment(
    val hueShift: Float = 0f,      // -40..40 deg
    val saturation: Float = 0f,    // -100..100
    val luminance: Float = 0f,     // -100..100
)

data class HslMixer(
    val bands: Map<HslBand, HslAdjustment> = emptyMap(),
) {
    fun get(band: HslBand): HslAdjustment = bands[band] ?: HslAdjustment()
    fun update(band: HslBand, adj: HslAdjustment): HslMixer =
        copy(bands = bands.toMutableMap().apply { put(band, adj) })
    val isNeutral: Boolean
        get() = bands.values.all { it.hueShift == 0f && it.saturation == 0f && it.luminance == 0f }
}

enum class CropAspectRatio(val label: String, val ratio: Float?) {
    FREE("Libre", null),
    R_1_1("1:1", 1f),
    R_4_3("4:3", 4f / 3f),
    R_3_2("3:2", 3f / 2f),
    R_16_9("16:9", 16f / 9f),
    R_9_16("9:16", 9f / 16f),
    R_4_5("4:5", 4f / 5f),
}

data class GeometryParams(
    val aspectRatio: CropAspectRatio = CropAspectRatio.FREE,
    val straightenDeg: Float = 0f,     // -45..45
    val rotation90Steps: Int = 0,      // 0..3
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val perspectiveX: Float = 0f,      // -30..30
    val perspectiveY: Float = 0f,      // -30..30
)

enum class RetouchTool {
    NONE,
    MAGIC_ERASER,
    PORTRAIT_FOCUS,
    BRUSH,
    HIGHLIGHTER,
    SHAPE_RECT,
    SHAPE_CIRCLE,
    SHAPE_ARROW,
}

data class DrawStroke(
    val points: List<Offset>, // normalized 0..1 coordinates
    val colorArgb: Int,
    val strokeWidthNorm: Float,
    val tool: RetouchTool,
)

enum class OverlayFont(val label: String) {
    SANS("Sans"),
    DISPLAY("Moderna"),
    SERIF("Editorial"),
    MONO("Mono"),
}

data class TextOverlayItem(
    val id: String,
    val text: String,
    val colorArgb: Int,
    val font: OverlayFont = OverlayFont.DISPLAY,
    val hasShadow: Boolean = true,
    val normalizedX: Float = 0.5f,
    val normalizedY: Float = 0.5f,
    val scale: Float = 1f,
)

data class StickerOverlayItem(
    val id: String,
    val label: String,
    val normalizedX: Float = 0.5f,
    val normalizedY: Float = 0.82f,
    val alpha: Float = 0.9f,
    val scale: Float = 1f,
)

data class RetouchParams(
    val portraitEnabled: Boolean = false,
    val apertureFStop: Float = 2.8f,   // f/1.4 .. f/16
    val focusCenter: Offset = Offset(0.5f, 0.45f),
    val noiseReduction: Float = 0f,    // 0..100
    val sharpnessUpscale: Float = 0f,  // 0..100
    val strokes: List<DrawStroke> = emptyList(),
    val healingStrokes: List<DrawStroke> = emptyList(),
    val textOverlays: List<TextOverlayItem> = emptyList(),
    val stickers: List<StickerOverlayItem> = emptyList(),
)

data class HistogramData(
    val red: IntArray = IntArray(64),
    val green: IntArray = IntArray(64),
    val blue: IntArray = IntArray(64),
    val maxCount: Int = 1,
    val clippedHighlightsPercent: Float = 0f,
    val crushedShadowsPercent: Float = 0f,
)

enum class ExportFormat(val label: String, val mimeType: String, val extension: String) {
    JPG("JPG", "image/jpeg", "jpg"),
    PNG("PNG", "image/png", "png"),
    WEBP("WEBP", "image/webp", "webp"),
}

data class PhotoExportOptions(
    val format: ExportFormat = ExportFormat.JPG,
    val quality: Int = 92,
    val overwriteOriginal: Boolean = false,
)

data class PhotoEditorSnapshot(
    val params: PhotoEditParams = PhotoEditParams(),
    val curves: ToneCurves = ToneCurves(),
    val hsl: HslMixer = HslMixer(),
    val geometry: GeometryParams = GeometryParams(),
    val retouch: RetouchParams = RetouchParams(),
)

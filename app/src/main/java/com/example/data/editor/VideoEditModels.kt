package com.example.data.editor

import android.net.Uri
import com.example.data.model.MediaItem

enum class VideoAspectRatio(val label: String, val ratio: Float?) {
    ORIGINAL("Original", null),
    R_16_9("16:9", 16f / 9f),
    R_9_16("9:16", 9f / 16f),
    R_1_1("1:1", 1f),
    R_4_5("4:5", 4f / 5f),
}

enum class VideoTransition(val labelEs: String, val labelEn: String) {
    NONE("Ninguna", "None"),
    FADE("Fundido", "Fade"),
    SLIDE("Deslizar", "Slide"),
    ZOOM("Zoom", "Zoom"),
}

enum class VideoFilterPreset(val labelEs: String) {
    NONE("Original"),
    CINEMA("Cine"),
    WARM("Cálido"),
    COOL("Frío"),
    VIVID("Vívido"),
    NOIR("Noir"),
    VINTAGE("Vintage"),
}

enum class TextAnimation(val labelEs: String) {
    NONE("Fijo"),
    FADE("Fundido"),
    SLIDE("Deslizar"),
    POP("Pop"),
}

data class VideoClip(
    val id: String,
    val source: MediaItem,
    val startMs: Long,
    val endMs: Long,
    val totalDurationMs: Long,
    val speed: Float = 1f,          // 0.25, 0.5, 1, 1.5, 2, 4
    val isReversed: Boolean = false,
    val isBoomerang: Boolean = false,
    val isMuted: Boolean = false,
    val volume: Float = 1f,         // 0..1.5
    val rotation90Steps: Int = 0,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val kenBurnsEnabled: Boolean = false,
    val transitionIn: VideoTransition = VideoTransition.NONE,
) {
    val trimmedDurationMs: Long get() = ((endMs - startMs).coerceAtLeast(300L))
    val effectiveDurationMs: Long
        get() {
            val base = (trimmedDurationMs / speed.coerceAtLeast(0.25f)).toLong()
            return if (isBoomerang) base * 2 else base
        }
}

data class VideoColorParams(
    val brightness: Float = 0f,     // -50..50
    val contrast: Float = 0f,       // -50..50
    val saturation: Float = 0f,     // -100..100
    val temperature: Float = 0f,    // -50..50
    val vignette: Float = 0f,       // 0..100
    val filterPreset: VideoFilterPreset = VideoFilterPreset.NONE,
    val filterIntensity: Float = 1f,
)

data class VideoTextOverlay(
    val id: String,
    val text: String,
    val colorArgb: Int,
    val startMs: Long,
    val endMs: Long,
    val animation: TextAnimation = TextAnimation.FADE,
    val yFraction: Float = 0.78f,
)

data class VideoSubtitleCue(
    val id: String,
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

data class AudioTrackParams(
    val uri: Uri? = null,
    val displayName: String = "",
    val volume: Float = 0.8f,
    val fadeInSec: Float = 1.0f,
    val fadeOutSec: Float = 1.5f,
    val originalExtracted: Boolean = false,
)

enum class VideoExportResolution(val label: String, val heightPx: Int) {
    P720("720p HD", 720),
    P1080("1080p Full HD", 1080),
    P4K("4K UHD", 2160),
}

enum class VideoCompressionLevel(val labelEs: String, val bitrateFactor: Float) {
    HIGH("Alta calidad", 1.0f),
    BALANCED("Equilibrada", 0.68f),
    COMPACT("Tamaño reducido", 0.42f),
}

data class VideoExportOptions(
    val resolution: VideoExportResolution = VideoExportResolution.P1080,
    val fps: Int = 30,
    val compression: VideoCompressionLevel = VideoCompressionLevel.BALANCED,
)

data class VideoProjectState(
    val clips: List<VideoClip>,
    val aspectRatio: VideoAspectRatio = VideoAspectRatio.ORIGINAL,
    val stabilizeEnabled: Boolean = false,
    val color: VideoColorParams = VideoColorParams(),
    val textOverlays: List<VideoTextOverlay> = emptyList(),
    val subtitles: List<VideoSubtitleCue> = emptyList(),
    val audioTrack: AudioTrackParams = AudioTrackParams(),
) {
    val totalDurationMs: Long get() = clips.sumOf { it.effectiveDurationMs }.coerceAtLeast(1000L)
}

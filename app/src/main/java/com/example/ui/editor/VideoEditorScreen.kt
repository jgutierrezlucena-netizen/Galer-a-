package com.example.ui.editor

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.editor.ExportFormat
import com.example.data.editor.PhotoExportOptions
import com.example.data.editor.PhotoProcessingEngine
import com.example.data.editor.TextAnimation
import com.example.data.editor.VideoAspectRatio
import com.example.data.editor.VideoClip
import com.example.data.editor.VideoExportOptions
import com.example.data.editor.VideoFilterPreset
import com.example.data.editor.VideoProcessingEngine
import com.example.data.editor.VideoProjectState
import com.example.data.editor.VideoSubtitleCue
import com.example.data.editor.VideoTextOverlay
import com.example.data.editor.VideoTransition
import com.example.data.media.MediaFormatUtils
import com.example.data.model.MediaItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class VideoStudioTab(val label: String, val icon: ImageVector) {
    CLIPS("Clips", Icons.Rounded.ContentCut),
    SPEED("Velocidad", Icons.Rounded.Speed),
    COLOR("Color", Icons.Rounded.Palette),
    FRAME("Encuadre", Icons.Rounded.AspectRatio),
    AUDIO("Audio", Icons.Rounded.Audiotrack),
    TEXT("Texto/Sub", Icons.Rounded.Subtitles),
}

@Composable
fun VideoEditorScreen(
    initialItem: MediaItem,
    allGalleryItems: List<MediaItem>,
    onToast: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    BackHandler(onBack = onClose)

    val initialDuration = initialItem.durationMillis.takeIf { it > 0L } ?: 4000L
    var project by remember(initialItem.id) {
        mutableStateOf(
            VideoProjectState(
                clips = listOf(
                    VideoClip(
                        id = "clip_${System.currentTimeMillis()}",
                        source = initialItem,
                        startMs = 0L,
                        endMs = initialDuration,
                        totalDurationMs = initialDuration,
                    ),
                ),
            ),
        )
    }

    var selectedIndex by remember { mutableIntStateOf(0) }
    val selectedClip = project.clips.getOrElse(selectedIndex) { project.clips.first() }
    var activeTab by remember { mutableStateOf(VideoStudioTab.CLIPS) }

    val thumbnailsByClipId = remember { mutableStateMapOf<String, List<Bitmap>>() }
    var isPlaying by remember { mutableStateOf(false) }
    var playheadMs by remember { mutableStateOf(0L) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }

    var showAddMediaDialog by remember { mutableStateOf(false) }
    var showTextDialog by remember { mutableStateOf(false) }
    var textDraft by remember { mutableStateOf("") }
    var textAnim by remember { mutableStateOf(TextAnimation.FADE) }

    var showExportDialog by remember { mutableStateOf(false) }
    var exportOptions by remember { mutableStateOf(VideoExportOptions()) }
    var isExporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableFloatStateOf(0f) }
    var exportStatus by remember { mutableStateOf("Exportando") }
    var exportCancelled by remember { mutableStateOf(false) }
    var exportJob by remember { mutableStateOf<Job?>(null) }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri != null) {
            val label = uri.lastPathSegment?.substringAfterLast('/') ?: "Pista local"
            project = project.copy(audioTrack = project.audioTrack.copy(uri = uri, displayName = label))
            onToast("Música añadida: $label")
        }
    }

    LaunchedEffect(project.clips.map { it.id }) {
        project.clips.forEach { clip ->
            if (clip.id !in thumbnailsByClipId) {
                thumbnailsByClipId[clip.id] = VideoProcessingEngine.extractThumbnailStrip(context, clip.source, 5)
            }
        }
    }

    LaunchedEffect(isPlaying, selectedClip.id, selectedClip.speed) {
        while (isPlaying) {
            val vv = videoViewRef
            if (selectedClip.source.isVideo && selectedClip.source.uri != null && vv != null) {
                playheadMs = vv.currentPosition.toLong()
                if (playheadMs >= selectedClip.endMs) {
                    vv.seekTo(selectedClip.startMs.toInt())
                }
            } else {
                playheadMs = (playheadMs + (120 * selectedClip.speed).toLong()) % selectedClip.trimmedDurationMs
            }
            delay(120L)
        }
    }

    DisposableEffect(Unit) {
        onDispose { runCatching { videoViewRef?.stopPlayback() } }
    }

    fun updateSelectedClip(transform: (VideoClip) -> VideoClip) {
        val list = project.clips.toMutableList()
        if (selectedIndex in list.indices) {
            list[selectedIndex] = transform(list[selectedIndex])
            project = project.copy(clips = list)
        }
    }

    // Live ColorFilter for preview
    val previewColorFilter = remember(project.color) {
        val c = project.color
        val presetSat = when (c.filterPreset) {
            VideoFilterPreset.NOIR -> -100f
            VideoFilterPreset.VIVID -> 35f
            VideoFilterPreset.VINTAGE -> -25f
            else -> 0f
        }
        val sat = (1f + (c.saturation + presetSat) / 100f).coerceIn(0f, 2.5f)
        val matrix = ColorMatrix().apply { setToSaturation(sat) }
        val bright = c.brightness * 1.8f + when (c.filterPreset) {
            VideoFilterPreset.WARM -> 8f
            VideoFilterPreset.CINEMA -> -6f
            else -> 0f
        }
        val rBoost = c.temperature * 0.8f + if (c.filterPreset == VideoFilterPreset.WARM) 14f else 0f
        val bBoost = -c.temperature * 0.8f + if (c.filterPreset == VideoFilterPreset.COOL) 16f else 0f
        val values = matrix.values
        values[4] += bright + rBoost
        values[9] += bright
        values[14] += bright + bBoost
        ColorFilter.colorMatrix(matrix)
    }

    val kenBurnsScale by animateFloatAsState(
        targetValue = if (selectedClip.kenBurnsEnabled && isPlaying) 1.14f else 1f,
        animationSpec = tween(durationMillis = 2800),
        label = "ken_burns",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0D13))
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Top studio bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose, modifier = Modifier.testTag("video_editor_close")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver", tint = Color.White)
            }
            Text(
                text = "Editor de Video",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = {
                    scope.launch {
                        val bmp = VideoProcessingEngine.extractFrameAt(context, selectedClip.source, playheadMs)
                        if (bmp != null) {
                            val ok = PhotoProcessingEngine.exportToGallery(
                                context, bmp, "${selectedClip.source.displayName}_frame",
                                PhotoExportOptions(ExportFormat.JPG, 96),
                            ) {}
                            onToast(if (ok) "Fotograma HD guardado en Pictures/Galeria" else "Error al guardar fotograma")
                        }
                    }
                },
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = "Extraer fotograma HD", tint = Color.White)
            }
            IconButton(
                onClick = {
                    showExportDialog = true
                    isExporting = true
                    exportCancelled = false
                    exportProgress = 0.05f
                    exportStatus = "Creando GIF animado"
                    exportJob = scope.launch {
                        val ok = VideoProcessingEngine.exportAnimatedGif(
                            context = context,
                            clip = selectedClip,
                            fps = 8,
                            onProgress = { exportProgress = it },
                            isCancelled = { exportCancelled },
                        )
                        isExporting = false
                        showExportDialog = false
                        onToast(if (ok) "GIF animado guardado en Pictures/Galeria" else "Conversión a GIF cancelada o fallida")
                    }
                },
            ) {
                Icon(Icons.Rounded.GifBox, contentDescription = "Convertir a GIF", tint = Color.White)
            }
            Button(
                onClick = { showExportDialog = true },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier
                    .height(38.dp)
                    .testTag("video_editor_export_button"),
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Exportar", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Video Preview Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            val frameMod = Modifier
                .let { base ->
                    val ratio = project.aspectRatio.ratio
                    if (ratio != null) base.aspectRatio(ratio) else base.fillMaxSize()
                }
                .clip(RoundedCornerShape(18.dp))
                .background(Color.Black)

            Box(modifier = frameMod, contentAlignment = Alignment.Center) {
                val mediaMod = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        rotationZ = selectedClip.rotation90Steps * 90f,
                        scaleX = (if (selectedClip.flipHorizontal) -1f else 1f) * kenBurnsScale,
                        scaleY = (if (selectedClip.flipVertical) -1f else 1f) * kenBurnsScale,
                    )

                if (selectedClip.source.isVideo && selectedClip.source.uri != null) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setVideoURI(selectedClip.source.uri)
                                setOnPreparedListener { mp ->
                                    mediaPlayerRef = mp
                                    mp.isLooping = true
                                    val vol = if (selectedClip.isMuted) 0f else selectedClip.volume.coerceIn(0f, 1f)
                                    runCatching { mp.setVolume(vol, vol) }
                                    seekTo(selectedClip.startMs.toInt())
                                }
                                videoViewRef = this
                            }
                        },
                        modifier = mediaMod,
                    )
                } else {
                    val thumb = thumbnailsByClipId[selectedClip.id]?.firstOrNull()
                    if (thumb != null) {
                        Image(
                            bitmap = thumb.asImageBitmap(),
                            contentDescription = selectedClip.source.displayName,
                            colorFilter = previewColorFilter,
                            contentScale = ContentScale.Crop,
                            modifier = mediaMod,
                        )
                    }
                }

                // Vignette preview overlay
                if (project.color.vignette > 2f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = (project.color.vignette / 100f) * 0.72f),
                                    ),
                                ),
                            ),
                    )
                }

                // Active animated text overlays
                project.textOverlays.filter { playheadMs in it.startMs..it.endMs || !isPlaying }.take(2).forEach { ov ->
                    Text(
                        text = ov.text,
                        color = Color(ov.colorArgb),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 52.dp, start = 16.dp, end = 16.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.45f))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }

                // Active subtitles
                project.subtitles.firstOrNull { playheadMs in it.startMs..it.endMs }?.let { cue ->
                    Text(
                        text = cue.text,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp, start = 18.dp, end = 18.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.65f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }

        // Transport bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "${MediaFormatUtils.formatDuration(playheadMs)} / ${MediaFormatUtils.formatDuration(project.totalDurationMs)}",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFB7C2D9),
            )
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF2F5BFF))
                    .clickable {
                        val next = !isPlaying
                        isPlaying = next
                        videoViewRef?.let { vv ->
                            if (next) vv.start() else vv.pause()
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pausar" else "Reproducir",
                    tint = Color.White,
                )
            }
            IconButton(
                onClick = {
                    val muted = !selectedClip.isMuted
                    updateSelectedClip { it.copy(isMuted = muted) }
                    val vol = if (muted) 0f else selectedClip.volume.coerceIn(0f, 1f)
                    runCatching { mediaPlayerRef?.setVolume(vol, vol) }
                },
            ) {
                Icon(
                    imageVector = if (selectedClip.isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                    contentDescription = "Silenciar",
                    tint = Color.White,
                )
            }
        }

        // Multi-track timeline
        MultiTrackTimeline(
            clips = project.clips,
            selectedClipIndex = selectedIndex,
            thumbnailsByClipId = thumbnailsByClipId,
            hasMusicTrack = project.audioTrack.uri != null || project.audioTrack.originalExtracted,
            musicLabel = if (project.audioTrack.uri != null) project.audioTrack.displayName else "Audio extraído",
            textTrackCount = project.textOverlays.size + project.subtitles.size,
            onSelectClip = {
                selectedIndex = it
                playheadMs = 0L
            },
        )

        // Studio bottom tool panel
        Surface(
            color = Color(0xFF131822),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(165.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                ) {
                    when (activeTab) {
                        VideoStudioTab.CLIPS -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                StudioSlider(
                                    label = "Inicio (Trim)",
                                    value = selectedClip.startMs.toFloat(),
                                    range = 0f..(selectedClip.endMs - 400L).coerceAtLeast(1L).toFloat(),
                                    onValueChange = {
                                        updateSelectedClip { c -> c.copy(startMs = it.toLong()) }
                                    },
                                    valueFormatter = { MediaFormatUtils.formatDuration(it.toLong()) },
                                )
                                StudioSlider(
                                    label = "Fin (Trim)",
                                    value = selectedClip.endMs.toFloat(),
                                    range = (selectedClip.startMs + 400L).toFloat()..selectedClip.totalDurationMs.coerceAtLeast(selectedClip.startMs + 500L).toFloat(),
                                    onValueChange = {
                                        updateSelectedClip { c -> c.copy(endMs = it.toLong()) }
                                    },
                                    valueFormatter = { MediaFormatUtils.formatDuration(it.toLong()) },
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item {
                                        OutlinedButton(onClick = { showAddMediaDialog = true }) {
                                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Añadir")
                                        }
                                    }
                                    item {
                                        OutlinedButton(
                                            onClick = {
                                                val mid = (selectedClip.startMs + selectedClip.endMs) / 2L
                                                if (mid - selectedClip.startMs >= 350L) {
                                                    val firstHalf = selectedClip.copy(endMs = mid)
                                                    val secondHalf = selectedClip.copy(
                                                        id = "clip_split_${System.currentTimeMillis()}",
                                                        startMs = mid,
                                                    )
                                                    val list = project.clips.toMutableList()
                                                    list[selectedIndex] = firstHalf
                                                    list.add(selectedIndex + 1, secondHalf)
                                                    project = project.copy(clips = list)
                                                    onToast("Clip dividido en ${MediaFormatUtils.formatDuration(mid)}")
                                                }
                                            },
                                        ) {
                                            Icon(Icons.Rounded.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Dividir")
                                        }
                                    }
                                    item {
                                        OutlinedButton(
                                            onClick = {
                                                val dup = selectedClip.copy(id = "clip_dup_${System.currentTimeMillis()}")
                                                val list = project.clips.toMutableList()
                                                list.add(selectedIndex + 1, dup)
                                                project = project.copy(clips = list)
                                            },
                                        ) {
                                            Icon(Icons.Rounded.FileCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Duplicar")
                                        }
                                    }
                                    item {
                                        OutlinedButton(
                                            enabled = project.clips.size > 1,
                                            onClick = {
                                                val list = project.clips.toMutableList()
                                                val target = if (selectedIndex + 1 < list.size) selectedIndex + 1 else 0
                                                val tmp = list[selectedIndex]
                                                list[selectedIndex] = list[target]
                                                list[target] = tmp
                                                project = project.copy(clips = list)
                                                selectedIndex = target
                                            },
                                        ) {
                                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Reordenar")
                                        }
                                    }
                                    item {
                                        OutlinedButton(
                                            enabled = project.clips.size > 1,
                                            onClick = {
                                                val list = project.clips.toMutableList().apply { removeAt(selectedIndex) }
                                                project = project.copy(clips = list)
                                                selectedIndex = selectedIndex.coerceAtMost(list.lastIndex)
                                            },
                                        ) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Eliminar")
                                        }
                                    }
                                }
                            }
                        }

                        VideoStudioTab.SPEED -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Velocidad de reproducción", color = Color.White, style = MaterialTheme.typography.labelLarge)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(listOf(0.25f, 0.5f, 1f, 1.5f, 2f, 4f)) { spd ->
                                        FilterChip(
                                            selected = selectedClip.speed == spd,
                                            onClick = {
                                                updateSelectedClip { it.copy(speed = spd) }
                                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                                                    runCatching {
                                                        mediaPlayerRef?.let { mp ->
                                                            mp.playbackParams = mp.playbackParams.setSpeed(spd.coerceIn(0.25f, 4f))
                                                        }
                                                    }
                                                }
                                            },
                                            label = { Text("${spd}x") },
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Reproducir en reversa", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                    Switch(
                                        checked = selectedClip.isReversed,
                                        onCheckedChange = { updateSelectedClip { c -> c.copy(isReversed = it) } },
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Efecto Bumerán (ida y vuelta)", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                    Switch(
                                        checked = selectedClip.isBoomerang,
                                        onCheckedChange = { updateSelectedClip { c -> c.copy(isBoomerang = it) } },
                                    )
                                }
                            }
                        }

                        VideoStudioTab.COLOR -> {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                val c = project.color
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(VideoFilterPreset.entries) { preset ->
                                        FilterChip(
                                            selected = c.filterPreset == preset,
                                            onClick = { project = project.copy(color = c.copy(filterPreset = preset)) },
                                            label = { Text(preset.labelEs) },
                                        )
                                    }
                                }
                                StudioSlider("Brillo", c.brightness, -50f..50f, { project = project.copy(color = c.copy(brightness = it)) })
                                StudioSlider("Contraste", c.contrast, -50f..50f, { project = project.copy(color = c.copy(contrast = it)) })
                                StudioSlider("Saturación", c.saturation, -100f..100f, { project = project.copy(color = c.copy(saturation = it)) })
                                StudioSlider("Temperatura", c.temperature, -50f..50f, { project = project.copy(color = c.copy(temperature = it)) })
                                StudioSlider("Viñeta", c.vignette, 0f..100f, { project = project.copy(color = c.copy(vignette = it)) })
                            }
                        }

                        VideoStudioTab.FRAME -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(VideoAspectRatio.entries) { ar ->
                                        FilterChip(
                                            selected = project.aspectRatio == ar,
                                            onClick = { project = project.copy(aspectRatio = ar) },
                                            label = { Text(ar.label) },
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { updateSelectedClip { it.copy(rotation90Steps = (it.rotation90Steps + 1) % 4) } },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Rounded.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("90°")
                                    }
                                    OutlinedButton(
                                        onClick = { updateSelectedClip { it.copy(flipHorizontal = !it.flipHorizontal) } },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Rounded.Flip, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Voltear")
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Zoom suave (Ken Burns)", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                    Switch(
                                        checked = selectedClip.kenBurnsEnabled,
                                        onCheckedChange = { updateSelectedClip { c -> c.copy(kenBurnsEnabled = it) } },
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Estabilización visual", color = Color.White, style = MaterialTheme.typography.bodyMedium)
                                    Switch(
                                        checked = project.stabilizeEnabled,
                                        onCheckedChange = { project = project.copy(stabilizeEnabled = it) },
                                    )
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(VideoTransition.entries) { tr ->
                                        FilterChip(
                                            selected = selectedClip.transitionIn == tr,
                                            onClick = { updateSelectedClip { it.copy(transitionIn = tr) } },
                                            label = { Text(tr.labelEs) },
                                        )
                                    }
                                }
                            }
                        }

                        VideoStudioTab.AUDIO -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                StudioSlider(
                                    label = "Volumen del clip",
                                    value = selectedClip.volume * 100f,
                                    range = 0f..150f,
                                    onValueChange = { pct ->
                                        val vol = pct / 100f
                                        updateSelectedClip { it.copy(volume = vol, isMuted = vol <= 0.01f) }
                                        runCatching { mediaPlayerRef?.setVolume(vol.coerceIn(0f, 1f), vol.coerceIn(0f, 1f)) }
                                    },
                                    valueFormatter = { "${it.roundToInt()}%" },
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { audioPicker.launch("audio/*") },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Rounded.Audiotrack, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Añadir música")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            project = project.copy(audioTrack = project.audioTrack.copy(originalExtracted = true))
                                            updateSelectedClip { it.copy(isMuted = true) }
                                            onToast("Pista de audio extraída a la línea de tiempo")
                                        },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("Extraer audio")
                                    }
                                }
                                StudioSlider(
                                    label = "Fade In (s)",
                                    value = project.audioTrack.fadeInSec,
                                    range = 0f..5f,
                                    onValueChange = { project = project.copy(audioTrack = project.audioTrack.copy(fadeInSec = it)) },
                                    valueFormatter = { "${((it * 10).roundToInt() / 10f)}s" },
                                )
                                StudioSlider(
                                    label = "Fade Out (s)",
                                    value = project.audioTrack.fadeOutSec,
                                    range = 0f..5f,
                                    onValueChange = { project = project.copy(audioTrack = project.audioTrack.copy(fadeOutSec = it)) },
                                    valueFormatter = { "${((it * 10).roundToInt() / 10f)}s" },
                                )
                            }
                        }

                        VideoStudioTab.TEXT -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { showTextDialog = true },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Text("Texto animado")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val cue = VideoSubtitleCue(
                                                id = "sub_${System.currentTimeMillis()}",
                                                startMs = 0L,
                                                endMs = project.totalDurationMs,
                                                text = "Subtítulo automático local · Edita el texto",
                                            )
                                            project = project.copy(subtitles = project.subtitles + cue)
                                            onToast("Pista de subtítulos locales añadida")
                                        },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("Auto-subtítulos")
                                    }
                                }
                                project.textOverlays.forEach { ov ->
                                    Surface(color = Color(0xFF1E2636), shape = RoundedCornerShape(10.dp)) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(ov.text, color = Color.White, modifier = Modifier.weight(1f), maxLines = 1)
                                            Text(ov.animation.labelEs, color = Color(0xFF86A4FF), style = MaterialTheme.typography.labelSmall)
                                            IconButton(
                                                onClick = {
                                                    project = project.copy(textOverlays = project.textOverlays.filterNot { it.id == ov.id })
                                                },
                                            ) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Quitar", tint = Color(0xFFFF868D), modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom studio tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                ) {
                    VideoStudioTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { activeTab = tab }
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (selected) Color(0xFF86A4FF) else Color(0xFF8F9CB5),
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) Color(0xFF86A4FF) else Color(0xFF8F9CB5),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddMediaDialog) {
        AlertDialog(
            onDismissRequest = { showAddMediaDialog = false },
            containerColor = Color(0xFF181D28),
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Unir foto o video") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    allGalleryItems.take(8).forEach { media ->
                        Surface(
                            color = Color(0xFF232B3C),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val dur = if (media.isVideo && media.durationMillis > 0L) media.durationMillis else 3000L
                                    val newClip = VideoClip(
                                        id = "clip_${System.currentTimeMillis()}",
                                        source = media,
                                        startMs = 0L,
                                        endMs = dur,
                                        totalDurationMs = dur,
                                    )
                                    project = project.copy(clips = project.clips + newClip)
                                    showAddMediaDialog = false
                                    onToast("Clip añadido al proyecto")
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.MovieFilter, contentDescription = null, tint = Color(0xFF86A4FF))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(media.displayName, color = Color.White, maxLines = 1, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddMediaDialog = false }) { Text("Cerrar") }
            },
        )
    }

    if (showTextDialog) {
        AlertDialog(
            onDismissRequest = { showTextDialog = false },
            containerColor = Color(0xFF181D28),
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Texto animado") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = textDraft,
                        onValueChange = { textDraft = it },
                        placeholder = { Text("Escribe el título o subtítulo…") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TextAnimation.entries) { anim ->
                            FilterChip(
                                selected = textAnim == anim,
                                onClick = { textAnim = anim },
                                label = { Text(anim.labelEs) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (textDraft.isNotBlank()) {
                            project = project.copy(
                                textOverlays = project.textOverlays + VideoTextOverlay(
                                    id = "vtxt_${System.currentTimeMillis()}",
                                    text = textDraft.trim(),
                                    colorArgb = AndroidColor.WHITE,
                                    startMs = 0L,
                                    endMs = project.totalDurationMs,
                                    animation = textAnim,
                                ),
                            )
                            textDraft = ""
                        }
                        showTextDialog = false
                    },
                ) { Text("Añadir") }
            },
            dismissButton = { TextButton(onClick = { showTextDialog = false }) { Text("Cancelar") } },
        )
    }

    if (showExportDialog) {
        VideoExportDialog(
            options = exportOptions,
            sourceSupports4K = initialItem.width >= 3840 || initialItem.height >= 2160,
            isExporting = isExporting,
            progress = exportProgress,
            statusLabel = exportStatus,
            onOptionsChange = { exportOptions = it },
            onStartExport = {
                isExporting = true
                exportCancelled = false
                exportProgress = 0.04f
                exportStatus = "Exportando ${exportOptions.resolution.label} @ ${exportOptions.fps}fps"
                exportJob = scope.launch {
                    val ok = VideoProcessingEngine.exportVideoProject(
                        context = context,
                        project = project,
                        options = exportOptions,
                        onProgress = { exportProgress = it },
                        isCancelled = { exportCancelled },
                    )
                    isExporting = false
                    showExportDialog = false
                    onToast(if (ok) "Video exportado en Movies/Galeria (${exportOptions.resolution.label})" else "Exportación cancelada")
                }
            },
            onCancelExport = {
                exportCancelled = true
                exportJob?.cancel()
                isExporting = false
                exportProgress = 0f
            },
            onDismiss = { showExportDialog = false },
        )
    }
}

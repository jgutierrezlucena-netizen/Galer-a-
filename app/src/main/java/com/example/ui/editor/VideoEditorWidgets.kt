package com.example.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.example.data.editor.VideoClip
import com.example.data.editor.VideoCompressionLevel
import com.example.data.editor.VideoExportOptions
import com.example.data.editor.VideoExportResolution
import com.example.data.media.MediaFormatUtils
import kotlin.math.roundToInt

@Composable
fun MultiTrackTimeline(
    clips: List<VideoClip>,
    selectedClipIndex: Int,
    thumbnailsByClipId: Map<String, List<Bitmap>>,
    hasMusicTrack: Boolean,
    musicLabel: String,
    textTrackCount: Int,
    onSelectClip: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        // Primary video / photo clip filmstrip track
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            itemsIndexed(clips, key = { _, clip -> clip.id }) { index, clip ->
                val selected = index == selectedClipIndex
                val thumbs = thumbnailsByClipId[clip.id].orEmpty()
                val clipWidth = (92 + (clip.effectiveDurationMs / 1000L).toInt().coerceIn(0, 12) * 8).dp
                Box(
                    modifier = Modifier
                        .width(clipWidth)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1F2735))
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) Color(0xFF86A4FF) else Color(0xFF313B50),
                            shape = RoundedCornerShape(10.dp),
                        )
                        .clickable { onSelectClip(index) },
                ) {
                    if (thumbs.isNotEmpty()) {
                        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                            thumbs.take(4).forEach { bmp ->
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(3.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.65f))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = "${MediaFormatUtils.formatDuration(clip.effectiveDurationMs)}${if (clip.speed != 1f) " · ${clip.speed}x" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }
            }
        }

        // Secondary audio & text overlay mini-tracks
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(22.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (hasMusicTrack) Color(0xFF134E4A) else Color(0xFF191F2B))
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = if (hasMusicTrack) "♪ $musicLabel" else "♪ Sin música añadida",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasMusicTrack) Color(0xFF5EEAD4) else Color(0xFF7B879E),
                    maxLines = 1,
                )
            }
            Box(
                modifier = Modifier
                    .weight(0.8f)
                    .height(22.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (textTrackCount > 0) Color(0xFF1E3A8A) else Color(0xFF191F2B))
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = if (textTrackCount > 0) "T $textTrackCount capas" else "T Sin texto",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (textTrackCount > 0) Color(0xFF93C5FD) else Color(0xFF7B879E),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun VideoExportDialog(
    options: VideoExportOptions,
    sourceSupports4K: Boolean,
    isExporting: Boolean,
    progress: Float,
    statusLabel: String,
    onOptionsChange: (VideoExportOptions) -> Unit,
    onStartExport: () -> Unit,
    onCancelExport: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!isExporting) onDismiss() },
        containerColor = Color(0xFF181D28),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFDCE3F2),
        title = { Text("Exportar video") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Resolución", style = MaterialTheme.typography.labelLarge)
                val resolutions = VideoExportResolution.entries.filter {
                    it != VideoExportResolution.P4K || sourceSupports4K
                }
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    resolutions.forEachIndexed { idx, res ->
                        SegmentedButton(
                            selected = options.resolution == res,
                            onClick = { onOptionsChange(options.copy(resolution = res)) },
                            enabled = !isExporting,
                            shape = SegmentedButtonDefaults.itemShape(idx, resolutions.size),
                        ) { Text(res.label.substringBefore(' ')) }
                    }
                }

                Text("Fotogramas por segundo (FPS)", style = MaterialTheme.typography.labelLarge)
                val fpsList = listOf(24, 30, 60)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    fpsList.forEachIndexed { idx, fps ->
                        SegmentedButton(
                            selected = options.fps == fps,
                            onClick = { onOptionsChange(options.copy(fps = fps)) },
                            enabled = !isExporting,
                            shape = SegmentedButtonDefaults.itemShape(idx, fpsList.size),
                        ) { Text("${fps} fps") }
                    }
                }

                Text("Compresión", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    VideoCompressionLevel.entries.forEachIndexed { idx, lvl ->
                        SegmentedButton(
                            selected = options.compression == lvl,
                            onClick = { onOptionsChange(options.copy(compression = lvl)) },
                            enabled = !isExporting,
                            shape = SegmentedButtonDefaults.itemShape(idx, VideoCompressionLevel.entries.size),
                        ) { Text(lvl.labelEs.substringBefore(' '), maxLines = 1) }
                    }
                }

                if (isExporting) {
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp)),
                    )
                    Text(
                        text = "$statusLabel · ${(progress * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF86A4FF),
                    )
                }
            }
        },
        confirmButton = {
            if (isExporting) {
                TextButton(onClick = onCancelExport) { Text("Cancelar", color = Color(0xFFFF868D)) }
            } else {
                Button(onClick = onStartExport) { Text("Exportar MP4") }
            }
        },
        dismissButton = {
            if (!isExporting) {
                TextButton(onClick = onDismiss) { Text("Cerrar") }
            }
        },
    )
}

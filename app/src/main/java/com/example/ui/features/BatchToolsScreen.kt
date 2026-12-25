package com.example.ui.features

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.editor.ExportFormat
import com.example.data.editor.PhotoEditorSnapshot
import com.example.data.features.BatchMediaEngine
import com.example.data.model.MediaItem
import com.example.ui.components.MediaThumbnail
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchToolsScreen(
    galleryItems: List<MediaItem>,
    copiedEditRecipe: PhotoEditorSnapshot?,
    onFinished: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    BackHandler(onBack = onBack)

    val photos = remember(galleryItems) { galleryItems.filter { !it.isVideo } }
    val selectedIds = remember { mutableStateListOf<String>() }
    var activeMode by remember { mutableIntStateOf(0) } // 0 = Compress/Resize, 1 = Paste Edits

    var maxRes by remember { mutableIntStateOf(1600) }
    var quality by remember { mutableFloatStateOf(78f) }
    var format by remember { mutableStateOf(ExportFormat.JPG) }

    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var cancelled by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                    }
                },
                title = { Text("Acciones por lotes", style = MaterialTheme.typography.titleLarge) },
                actions = {
                    if (photos.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                if (selectedIds.size == photos.size) selectedIds.clear()
                                else {
                                    selectedIds.clear()
                                    selectedIds.addAll(photos.map { it.id })
                                }
                            },
                        ) { Text(if (selectedIds.size == photos.size) "Ninguna" else "Todas") }
                    }
                },
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (activeMode == 0) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1080 to "1080p", 1600 to "1600px", 2048 to "2K").forEach { (dim, label) ->
                                FilterChip(
                                    selected = maxRes == dim,
                                    onClick = { maxRes = dim },
                                    label = { Text(label) },
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Calidad ${quality.roundToInt()}%", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(104.dp))
                            Slider(value = quality, onValueChange = { quality = it }, valueRange = 40f..98f, modifier = Modifier.weight(1f))
                        }
                    } else {
                        Text(
                            text = if (copiedEditRecipe != null) {
                                "Ajustes listos para pegar (LUT: ${copiedEditRecipe.params.lutPreset.labelEs})"
                            } else {
                                "Primero abre una foto en el Editor Pro y toca 'Copiar ajustes'."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (isProcessing) {
                        LinearProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                        TextButton(
                            onClick = {
                                cancelled = true
                                job?.cancel()
                                isProcessing = false
                            },
                        ) { Text("Cancelar", color = MaterialTheme.colorScheme.error) }
                    } else {
                        Button(
                            enabled = selectedIds.isNotEmpty() && (activeMode == 0 || copiedEditRecipe != null),
                            onClick = {
                                val targets = photos.filter { it.id in selectedIds }
                                isProcessing = true
                                cancelled = false
                                progress = 0.05f
                                job = scope.launch {
                                    val count = if (activeMode == 0) {
                                        BatchMediaEngine.compressBatch(
                                            context, targets, maxRes, quality.roundToInt(), format,
                                            onProgress = { progress = it },
                                            isCancelled = { cancelled },
                                        )
                                    } else {
                                        BatchMediaEngine.pasteEditsBatch(
                                            context, targets, copiedEditRecipe!!,
                                            onProgress = { progress = it },
                                            isCancelled = { cancelled },
                                        )
                                    }
                                    isProcessing = false
                                    onFinished(
                                        if (activeMode == 0) "$count fotos comprimidas en Pictures/Galeria"
                                        else "Ajustes aplicados en $count fotos",
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Icon(
                                imageVector = if (activeMode == 0) Icons.Rounded.Compress else Icons.Rounded.AutoFixHigh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (activeMode == 0) "Comprimir (${selectedIds.size})"
                                else "Pegar ajustes (${selectedIds.size})",
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                SegmentedButton(
                    selected = activeMode == 0,
                    onClick = { activeMode = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                ) { Text("Comprimir") }
                SegmentedButton(
                    selected = activeMode == 1,
                    onClick = { activeMode = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                ) { Text("Pegar ajustes") }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(photos, key = { it.id }) { item ->
                    val chosen = item.id in selectedIds
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                                width = if (chosen) 3.dp else 0.dp,
                                color = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clickable {
                                if (chosen) selectedIds.remove(item.id) else selectedIds.add(item.id)
                            },
                    ) {
                        MediaThumbnail(item = item, showBadges = false, modifier = Modifier.fillMaxSize())
                        if (chosen) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

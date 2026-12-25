package com.example.ui.editor

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WbAuto
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.editor.CropAspectRatio
import com.example.data.editor.DrawStroke
import com.example.data.editor.HistogramData
import com.example.data.editor.HslAdjustment
import com.example.data.editor.HslBand
import com.example.data.editor.OverlayFont
import com.example.data.editor.PhotoEditorSnapshot
import com.example.data.editor.PhotoExportOptions
import com.example.data.editor.PhotoLutPreset
import com.example.data.editor.PhotoProcessingEngine
import com.example.data.editor.RetouchTool
import com.example.data.editor.StickerOverlayItem
import com.example.data.editor.TextOverlayItem
import com.example.data.editor.ToneCurveChannel
import com.example.data.model.MediaItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class PhotoStudioTab(val label: String, val icon: ImageVector) {
    DEVELOP("Revelado", Icons.Rounded.Tune),
    COLOR("Color", Icons.Rounded.Palette),
    LUTS("LUTs", Icons.Rounded.FilterVintage),
    CROP("Recorte", Icons.Rounded.Crop),
    RETOUCH("Retoque", Icons.Rounded.Brush),
}

@Composable
fun PhotoEditorScreen(
    item: MediaItem,
    onCopyRecipe: (PhotoEditorSnapshot) -> Unit = {},
    onSaved: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    BackHandler(onBack = onClose)

    var originalBitmap by remember(item.id) { mutableStateOf<Bitmap?>(null) }
    var previewBitmap by remember(item.id) { mutableStateOf<Bitmap?>(null) }
    var histogram by remember { mutableStateOf(HistogramData()) }
    var isLoading by remember { mutableStateOf(true) }
    var isRendering by remember { mutableStateOf(false) }

    var snapshot by remember { mutableStateOf(PhotoEditorSnapshot()) }
    val undoStack = remember { mutableStateListOf<PhotoEditorSnapshot>() }
    val redoStack = remember { mutableStateListOf<PhotoEditorSnapshot>() }

    var activeTab by remember { mutableStateOf(PhotoStudioTab.DEVELOP) }
    var showOriginal by remember { mutableStateOf(false) }
    var activeCurveChannel by remember { mutableStateOf(ToneCurveChannel.RGB) }
    var activeHslBand by remember { mutableStateOf(HslBand.RED) }
    var activeRetouchTool by remember { mutableStateOf(RetouchTool.NONE) }
    var activeBrushColor by remember { mutableStateOf(AndroidColor.WHITE) }

    var showTextDialog by remember { mutableStateOf(false) }
    var textDraft by remember { mutableStateOf("") }
    var selectedFont by remember { mutableStateOf(OverlayFont.DISPLAY) }

    var showExportDialog by remember { mutableStateOf(false) }
    var exportOptions by remember { mutableStateOf(PhotoExportOptions()) }
    var isExporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableFloatStateOf(0f) }
    var exportJob by remember { mutableStateOf<Job?>(null) }

    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }

    fun pushEdit(next: PhotoEditorSnapshot) {
        if (undoStack.size >= 20) undoStack.removeAt(0)
        undoStack.add(snapshot)
        redoStack.clear()
        snapshot = next
    }

    LaunchedEffect(item.id) {
        isLoading = true
        val bmp = PhotoProcessingEngine.loadEditableBitmap(context, item, 1080)
        originalBitmap = bmp
        previewBitmap = bmp
        if (bmp != null) {
            histogram = PhotoProcessingEngine.computeHistogram(bmp)
        }
        isLoading = false
    }

    LaunchedEffect(originalBitmap, snapshot) {
        val src = originalBitmap ?: return@LaunchedEffect
        delay(55L) // snappy debounce for smooth slider dragging
        isRendering = true
        val rendered = PhotoProcessingEngine.applyEdits(src, snapshot)
        previewBitmap = rendered
        histogram = PhotoProcessingEngine.computeHistogram(rendered)
        isRendering = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0D13))
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Studio top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose, modifier = Modifier.testTag("photo_editor_close")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver", tint = Color.White)
            }
            Text(
                text = "Editor Pro",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                enabled = undoStack.isNotEmpty(),
                onClick = {
                    val prev = undoStack.removeAt(undoStack.lastIndex)
                    redoStack.add(snapshot)
                    snapshot = prev
                },
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = "Deshacer",
                    tint = if (undoStack.isNotEmpty()) Color.White else Color(0x55FFFFFF),
                )
            }
            IconButton(
                enabled = redoStack.isNotEmpty(),
                onClick = {
                    val next = redoStack.removeAt(redoStack.lastIndex)
                    undoStack.add(snapshot)
                    snapshot = next
                },
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Redo,
                    contentDescription = "Rehacer",
                    tint = if (redoStack.isNotEmpty()) Color.White else Color(0x55FFFFFF),
                )
            }
            // Hold to compare Before / After
            Surface(
                color = if (showOriginal) Color(0xFF2F5BFF) else Color(0xFF1F2634),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .pointerInput(Unit) {
                        while (true) {
                            awaitPointerEventScope {
                                awaitFirstDown()
                                showOriginal = true
                                waitForUpOrCancellation()
                                showOriginal = false
                            }
                        }
                    }
                    .padding(horizontal = 2.dp),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Compare,
                        contentDescription = "Mantener para ver antes y después",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            TextButton(
                onClick = { onCopyRecipe(snapshot) },
                contentPadding = PaddingValues(horizontal = 6.dp),
            ) {
                Text("Copiar", color = Color(0xFF86A4FF), style = MaterialTheme.typography.labelMedium)
            }
            Spacer(modifier = Modifier.width(4.dp))
            Button(
                onClick = { showExportDialog = true },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier
                    .height(38.dp)
                    .testTag("photo_editor_export_button"),
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Exportar", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Preview canvas with real-time Histogram overlay
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF05070A)),
            contentAlignment = Alignment.Center,
        ) {
            val activeBitmap = if (showOriginal) originalBitmap else previewBitmap
            if (isLoading || activeBitmap == null) {
                CircularProgressIndicator(color = Color(0xFF86A4FF))
            } else {
                var livePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
                Image(
                    bitmap = activeBitmap.asImageBitmap(),
                    contentDescription = item.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { canvasSize = it }
                        .pointerInput(activeTab, activeRetouchTool, activeBrushColor, canvasSize) {
                            if (activeTab == PhotoStudioTab.RETOUCH && activeRetouchTool != RetouchTool.NONE) {
                                detectDragGestures(
                                    onDragStart = { start ->
                                        val norm = Offset(
                                            (start.x / canvasSize.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                            (start.y / canvasSize.height.coerceAtLeast(1)).coerceIn(0f, 1f),
                                        )
                                        if (activeRetouchTool == RetouchTool.PORTRAIT_FOCUS) {
                                            pushEdit(snapshot.copy(retouch = snapshot.retouch.copy(focusCenter = norm, portraitEnabled = true)))
                                        } else {
                                            livePoints = listOf(norm)
                                        }
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        if (activeRetouchTool != RetouchTool.PORTRAIT_FOCUS) {
                                            val norm = Offset(
                                                (change.position.x / canvasSize.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                                (change.position.y / canvasSize.height.coerceAtLeast(1)).coerceIn(0f, 1f),
                                            )
                                            livePoints = livePoints + norm
                                        }
                                    },
                                    onDragEnd = {
                                        if (livePoints.isNotEmpty() && activeRetouchTool != RetouchTool.PORTRAIT_FOCUS) {
                                            val stroke = DrawStroke(
                                                points = livePoints,
                                                colorArgb = activeBrushColor,
                                                strokeWidthNorm = when (activeRetouchTool) {
                                                    RetouchTool.HIGHLIGHTER -> 0.045f
                                                    RetouchTool.MAGIC_ERASER -> 0.06f
                                                    else -> 0.018f
                                                },
                                                tool = activeRetouchTool,
                                            )
                                            val updatedRetouch = if (activeRetouchTool == RetouchTool.MAGIC_ERASER) {
                                                snapshot.retouch.copy(healingStrokes = snapshot.retouch.healingStrokes + stroke)
                                            } else {
                                                snapshot.retouch.copy(strokes = snapshot.retouch.strokes + stroke)
                                            }
                                            pushEdit(snapshot.copy(retouch = updatedRetouch))
                                        }
                                        livePoints = emptyList()
                                    },
                                )
                            }
                        },
                )
            }

            RgbHistogramBar(
                histogram = histogram,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
            )

            if (showOriginal || isRendering) {
                Surface(
                    color = Color(0xBB0E1117),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                ) {
                    Text(
                        text = if (showOriginal) "ANTES" else "…",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }

        // Control panel container
        Surface(
            color = Color(0xFF131822),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(195.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                ) {
                    when (activeTab) {
                        PhotoStudioTab.DEVELOP -> {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            originalBitmap?.let { bmp ->
                                                pushEdit(snapshot.copy(params = PhotoProcessingEngine.computeAutoEnhance(bmp)))
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Auto-mejora", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            originalBitmap?.let { bmp ->
                                                pushEdit(
                                                    snapshot.copy(
                                                        params = PhotoProcessingEngine.computeAutoWhiteBalance(bmp, snapshot.params),
                                                    ),
                                                )
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Icon(Icons.Rounded.WbAuto, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Balance blanco", maxLines = 1)
                                    }
                                }
                                val p = snapshot.params
                                StudioSlider("Exposición", p.exposure, -100f..100f, { snapshot = snapshot.copy(params = p.copy(exposure = it)) })
                                StudioSlider("Contraste", p.contrast, -100f..100f, { snapshot = snapshot.copy(params = p.copy(contrast = it)) })
                                StudioSlider("Altas luces", p.highlights, -100f..100f, { snapshot = snapshot.copy(params = p.copy(highlights = it)) })
                                StudioSlider("Sombras", p.shadows, -100f..100f, { snapshot = snapshot.copy(params = p.copy(shadows = it)) })
                                StudioSlider("Blancos", p.whites, -100f..100f, { snapshot = snapshot.copy(params = p.copy(whites = it)) })
                                StudioSlider("Negros", p.blacks, -100f..100f, { snapshot = snapshot.copy(params = p.copy(blacks = it)) })
                                StudioSlider("Temperatura", p.temperature, -100f..100f, { snapshot = snapshot.copy(params = p.copy(temperature = it)) })
                                StudioSlider("Matiz", p.tint, -100f..100f, { snapshot = snapshot.copy(params = p.copy(tint = it)) })
                                StudioSlider("Intensidad", p.vibrance, -100f..100f, { snapshot = snapshot.copy(params = p.copy(vibrance = it)) })
                                StudioSlider("Saturación", p.saturation, -100f..100f, { snapshot = snapshot.copy(params = p.copy(saturation = it)) })
                                StudioSlider("Claridad", p.clarity, -100f..100f, { snapshot = snapshot.copy(params = p.copy(clarity = it)) })
                                StudioSlider("Textura", p.texture, -100f..100f, { snapshot = snapshot.copy(params = p.copy(texture = it)) })
                                StudioSlider("Viñeta", p.vignette, 0f..100f, { snapshot = snapshot.copy(params = p.copy(vignette = it)) })
                                StudioSlider("Grano", p.grain, 0f..100f, { snapshot = snapshot.copy(params = p.copy(grain = it)) })
                            }
                        }

                        PhotoStudioTab.COLOR -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                InteractiveToneCurveEditor(
                                    curves = snapshot.curves,
                                    channel = activeCurveChannel,
                                    onChannelChange = { activeCurveChannel = it },
                                    onCurveChange = { snapshot = snapshot.copy(curves = it) },
                                )
                                Text(
                                    text = "Mezclador HSL",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(HslBand.entries) { band ->
                                        val selected = band == activeHslBand
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(band.swatch)
                                                .border(
                                                    width = if (selected) 3.dp else 0.dp,
                                                    color = if (selected) Color.White else Color.Transparent,
                                                    shape = CircleShape,
                                                )
                                                .clickable { activeHslBand = band },
                                        )
                                    }
                                }
                                val adj = snapshot.hsl.get(activeHslBand)
                                StudioSlider(
                                    label = "${activeHslBand.labelEs} · Tono",
                                    value = adj.hueShift,
                                    range = -40f..40f,
                                    onValueChange = {
                                        snapshot = snapshot.copy(hsl = snapshot.hsl.update(activeHslBand, adj.copy(hueShift = it)))
                                    },
                                )
                                StudioSlider(
                                    label = "${activeHslBand.labelEs} · Saturación",
                                    value = adj.saturation,
                                    range = -100f..100f,
                                    onValueChange = {
                                        snapshot = snapshot.copy(hsl = snapshot.hsl.update(activeHslBand, adj.copy(saturation = it)))
                                    },
                                )
                                StudioSlider(
                                    label = "${activeHslBand.labelEs} · Luminancia",
                                    value = adj.luminance,
                                    range = -100f..100f,
                                    onValueChange = {
                                        snapshot = snapshot.copy(hsl = snapshot.hsl.update(activeHslBand, adj.copy(luminance = it)))
                                    },
                                )
                            }
                        }

                        PhotoStudioTab.LUTS -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(PhotoLutPreset.entries) { preset ->
                                        val selected = snapshot.params.lutPreset == preset
                                        FilterChip(
                                            selected = selected,
                                            onClick = { pushEdit(snapshot.copy(params = snapshot.params.copy(lutPreset = preset))) },
                                            label = { Text(preset.labelEs) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = Color(0xFF2F5BFF),
                                                selectedLabelColor = Color.White,
                                                labelColor = Color(0xFFD5DCEB),
                                            ),
                                        )
                                    }
                                }
                                if (snapshot.params.lutPreset != PhotoLutPreset.ORIGINAL) {
                                    StudioSlider(
                                        label = "Intensidad LUT",
                                        value = snapshot.params.lutIntensity * 100f,
                                        range = 0f..100f,
                                        onValueChange = {
                                            snapshot = snapshot.copy(params = snapshot.params.copy(lutIntensity = it / 100f))
                                        },
                                        valueFormatter = { "${it.roundToInt()}%" },
                                    )
                                }
                            }
                        }

                        PhotoStudioTab.CROP -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                val g = snapshot.geometry
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(CropAspectRatio.entries) { ratio ->
                                        FilterChip(
                                            selected = g.aspectRatio == ratio,
                                            onClick = { pushEdit(snapshot.copy(geometry = g.copy(aspectRatio = ratio))) },
                                            label = { Text(ratio.label) },
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { pushEdit(snapshot.copy(geometry = g.copy(rotation90Steps = (g.rotation90Steps + 1) % 4))) },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Rounded.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("90°")
                                    }
                                    OutlinedButton(
                                        onClick = { pushEdit(snapshot.copy(geometry = g.copy(flipHorizontal = !g.flipHorizontal))) },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Rounded.Flip, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Voltear H")
                                    }
                                    OutlinedButton(
                                        onClick = { pushEdit(snapshot.copy(geometry = g.copy(flipVertical = !g.flipVertical))) },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text("Voltear V")
                                    }
                                }
                                StudioSlider("Enderezar (°)", g.straightenDeg, -45f..45f, { snapshot = snapshot.copy(geometry = g.copy(straightenDeg = it)) })
                                StudioSlider("Perspectiva H", g.perspectiveX, -30f..30f, { snapshot = snapshot.copy(geometry = g.copy(perspectiveX = it)) })
                                StudioSlider("Perspectiva V", g.perspectiveY, -30f..30f, { snapshot = snapshot.copy(geometry = g.copy(perspectiveY = it)) })
                            }
                        }

                        PhotoStudioTab.RETOUCH -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                val r = snapshot.retouch
                                val tools = listOf(
                                    RetouchTool.MAGIC_ERASER to "Borrador IA",
                                    RetouchTool.PORTRAIT_FOCUS to "Enfoque",
                                    RetouchTool.BRUSH to "Pincel",
                                    RetouchTool.HIGHLIGHTER to "Resaltador",
                                    RetouchTool.SHAPE_RECT to "Marco",
                                    RetouchTool.SHAPE_CIRCLE to "Círculo",
                                    RetouchTool.SHAPE_ARROW to "Flecha",
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(tools) { (tool, label) ->
                                        FilterChip(
                                            selected = activeRetouchTool == tool,
                                            onClick = {
                                                activeRetouchTool = if (activeRetouchTool == tool) RetouchTool.NONE else tool
                                            },
                                            label = { Text(label) },
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        AndroidColor.WHITE,
                                        AndroidColor.rgb(47, 91, 255),
                                        AndroidColor.rgb(255, 82, 82),
                                        AndroidColor.rgb(255, 214, 0),
                                        AndroidColor.rgb(0, 230, 118),
                                    ).forEach { col ->
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(Color(col))
                                                .border(
                                                    if (activeBrushColor == col) 2.5.dp else 0.dp,
                                                    Color(0xFF86A4FF),
                                                    CircleShape,
                                                )
                                                .clickable { activeBrushColor = col },
                                        )
                                    }
                                    Spacer(modifier = Modifier.weight(1f))
                                    TextButton(onClick = { showTextDialog = true }) {
                                        Icon(Icons.Rounded.TextFields, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Texto")
                                    }
                                    TextButton(
                                        onClick = {
                                            pushEdit(
                                                snapshot.copy(
                                                    retouch = r.copy(
                                                        stickers = r.stickers + StickerOverlayItem(
                                                            id = "wm_${System.currentTimeMillis()}",
                                                            label = "© Galería",
                                                        ),
                                                    ),
                                                ),
                                            )
                                        },
                                    ) { Text("Marca") }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null, tint = Color(0xFF86A4FF), modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Modo Retrato (Bokeh)", color = Color.White, style = MaterialTheme.typography.labelLarge)
                                    }
                                    Switch(
                                        checked = r.portraitEnabled,
                                        onCheckedChange = { pushEdit(snapshot.copy(retouch = r.copy(portraitEnabled = it))) },
                                    )
                                }
                                if (r.portraitEnabled) {
                                    StudioSlider(
                                        label = "Apertura",
                                        value = r.apertureFStop,
                                        range = 1.4f..16f,
                                        onValueChange = { snapshot = snapshot.copy(retouch = r.copy(apertureFStop = it)) },
                                        valueFormatter = { "f/${((it * 10).roundToInt() / 10f)}" },
                                    )
                                }
                                StudioSlider("Reducción ruido", r.noiseReduction, 0f..100f, { snapshot = snapshot.copy(retouch = r.copy(noiseReduction = it)) })
                                StudioSlider("Nitidez / Upscale", r.sharpnessUpscale, 0f..100f, { snapshot = snapshot.copy(retouch = r.copy(sharpnessUpscale = it)) })
                            }
                        }
                    }
                }

                // Bottom studio tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                ) {
                    PhotoStudioTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { activeTab = tab }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (selected) Color(0xFF86A4FF) else Color(0xFF8F9CB5),
                                modifier = Modifier.size(21.dp),
                            )
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) Color(0xFF86A4FF) else Color(0xFF8F9CB5),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showTextDialog) {
        AlertDialog(
            onDismissRequest = { showTextDialog = false },
            containerColor = Color(0xFF181D28),
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Añadir texto") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = textDraft,
                        onValueChange = { textDraft = it },
                        placeholder = { Text("Escribe tu texto…") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(OverlayFont.entries) { f ->
                            FilterChip(
                                selected = selectedFont == f,
                                onClick = { selectedFont = f },
                                label = { Text(f.label) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (textDraft.isNotBlank()) {
                            pushEdit(
                                snapshot.copy(
                                    retouch = snapshot.retouch.copy(
                                        textOverlays = snapshot.retouch.textOverlays + TextOverlayItem(
                                            id = "txt_${System.currentTimeMillis()}",
                                            text = textDraft.trim(),
                                            colorArgb = activeBrushColor,
                                            font = selectedFont,
                                        ),
                                    ),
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
        PhotoExportDialog(
            options = exportOptions,
            isExporting = isExporting,
            progress = exportProgress,
            onOptionsChange = { exportOptions = it },
            onConfirm = {
                val src = originalBitmap ?: return@PhotoExportDialog
                isExporting = true
                exportProgress = 0.05f
                exportJob = scope.launch {
                    val finalBmp = PhotoProcessingEngine.applyEdits(src, snapshot)
                    val ok = PhotoProcessingEngine.exportToGallery(
                        context = context,
                        bitmap = finalBmp,
                        baseName = item.displayName,
                        options = exportOptions,
                        onProgress = { exportProgress = it },
                    )
                    isExporting = false
                    showExportDialog = false
                    onSaved(if (ok) "Imagen guardada en Pictures/Galeria (${exportOptions.format.label})" else "No se pudo guardar la imagen")
                }
            },
            onCancelExport = {
                exportJob?.cancel()
                isExporting = false
                exportProgress = 0f
            },
            onDismiss = { showExportDialog = false },
        )
    }
}

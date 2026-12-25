package com.example.ui.features

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.editor.PhotoProcessingEngine
import com.example.data.features.PdfScannerEngine
import com.example.data.features.ScanFilterMode
import com.example.data.features.ScannedPage
import com.example.data.model.MediaItem
import com.example.ui.components.MediaThumbnail
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentScannerScreen(
    galleryItems: List<MediaItem>,
    onSaved: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    BackHandler(onBack = onBack)

    val photos = remember(galleryItems) { galleryItems.filter { !it.isVideo } }
    val pages = remember { mutableStateListOf<ScannedPage>() }
    var activePageIndex by remember { mutableIntStateOf(0) }
    var isExporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableFloatStateOf(0f) }
    var showAddPicker by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (pages.isEmpty() && photos.isNotEmpty()) {
            val bmp = PhotoProcessingEngine.loadEditableBitmap(context, photos.first(), 1080)
            if (bmp != null) {
                pages.add(
                    ScannedPage(
                        id = "pg_${System.currentTimeMillis()}",
                        original = bmp,
                        corners = listOf(Offset(0.08f, 0.08f), Offset(0.92f, 0.08f), Offset(0.92f, 0.92f), Offset(0.08f, 0.92f)),
                    ),
                )
            }
        }
    }

    val activePage = pages.getOrNull(activePageIndex)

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
                title = { Text("Escáner a PDF (${pages.size})", style = MaterialTheme.typography.titleLarge) },
                actions = {
                    IconButton(onClick = { showAddPicker = !showAddPicker }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Añadir página")
                    }
                    Button(
                        enabled = pages.isNotEmpty() && !isExporting,
                        onClick = {
                            isExporting = true
                            exportProgress = 0.05f
                            scope.launch {
                                val ok = PdfScannerEngine.exportPagesToPdf(
                                    context = context,
                                    pages = pages.toList(),
                                    onProgress = { exportProgress = it },
                                )
                                isExporting = false
                                onSaved(if (ok) "PDF guardado en Documents/Galeria (${pages.size} págs.)" else "No se pudo crear el PDF")
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("PDF")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding(),
        ) {
            if (isExporting) {
                LinearProgressIndicator(
                    progress = { exportProgress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Draggable 4-point corner perspective selector
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF0E1117)),
                contentAlignment = Alignment.Center,
            ) {
                if (activePage != null) {
                    var dragCorner by remember { mutableIntStateOf(-1) }
                    Image(
                        bitmap = activePage.original.asImageBitmap(),
                        contentDescription = "Documento a escanear",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(activePage.id, activePage.corners) {
                                detectDragGestures(
                                    onDragStart = { pos ->
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val h = size.height.toFloat().coerceAtLeast(1f)
                                        var best = -1
                                        var bestDist = Float.MAX_VALUE
                                        activePage.corners.forEachIndexed { idx, pt ->
                                            val d = kotlin.math.hypot(pos.x - pt.x * w, pos.y - pt.y * h)
                                            if (d < bestDist && d < 120f) {
                                                bestDist = d
                                                best = idx
                                            }
                                        }
                                        dragCorner = best
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        if (dragCorner in 0..3) {
                                            val nx = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0.02f, 0.98f)
                                            val ny = (change.position.y / size.height.toFloat().coerceAtLeast(1f)).coerceIn(0.02f, 0.98f)
                                            val updated = activePage.corners.toMutableList()
                                            updated[dragCorner] = Offset(nx, ny)
                                            pages[activePageIndex] = activePage.copy(corners = updated)
                                        }
                                    },
                                    onDragEnd = { dragCorner = -1 },
                                )
                            },
                    ) {
                        val pts = activePage.corners.map { Offset(it.x * size.width, it.y * size.height) }
                        val quad = Path().apply {
                            moveTo(pts[0].x, pts[0].y)
                            lineTo(pts[1].x, pts[1].y)
                            lineTo(pts[2].x, pts[2].y)
                            lineTo(pts[3].x, pts[3].y)
                            close()
                        }
                        drawPath(quad, Color(0x332F5BFF))
                        drawPath(quad, Color(0xFF86A4FF), style = Stroke(width = 5f))
                        pts.forEach { p ->
                            drawCircle(Color(0xFF2F5BFF), radius = 18f, center = p)
                            drawCircle(Color.White, radius = 8f, center = p)
                        }
                    }
                } else {
                    Text("Añade una foto de un documento o recibo", color = Color.White)
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (activePage != null) {
                        Text("Arrastra las 4 esquinas para enderezar el documento", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ScanFilterMode.entries) { mode ->
                                FilterChip(
                                    selected = activePage.filter == mode,
                                    onClick = { pages[activePageIndex] = activePage.copy(filter = mode) },
                                    label = { Text(mode.labelEs) },
                                )
                            }
                        }
                    }

                    if (showAddPicker || pages.isEmpty()) {
                        Text("Añadir página desde galería:", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(photos.take(15), key = { it.id }) { item ->
                                MediaThumbnail(
                                    item = item,
                                    showBadges = false,
                                    modifier = Modifier
                                        .size(58.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            scope.launch {
                                                val bmp = PhotoProcessingEngine.loadEditableBitmap(context, item, 1080)
                                                if (bmp != null) {
                                                    pages.add(
                                                        ScannedPage(
                                                            id = "pg_${System.currentTimeMillis()}",
                                                            original = bmp,
                                                            corners = listOf(Offset(0.08f, 0.08f), Offset(0.92f, 0.08f), Offset(0.92f, 0.92f), Offset(0.08f, 0.92f)),
                                                        ),
                                                    )
                                                    activePageIndex = pages.lastIndex
                                                    showAddPicker = false
                                                }
                                            }
                                        },
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    }
}

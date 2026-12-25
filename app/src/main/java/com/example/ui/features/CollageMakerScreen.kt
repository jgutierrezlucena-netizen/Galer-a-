package com.example.ui.features

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.features.CollageAspect
import com.example.data.features.CollageEngine
import com.example.data.features.CollageTemplate
import com.example.data.model.MediaItem
import com.example.ui.components.MediaThumbnail
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollageMakerScreen(
    galleryItems: List<MediaItem>,
    onSaved: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    BackHandler(onBack = onBack)

    val photos = remember(galleryItems) { galleryItems.filter { !it.isVideo } }
    val selected = remember {
        mutableStateListOf<MediaItem>().apply { addAll(photos.take(4)) }
    }
    var template by remember { mutableStateOf(CollageTemplate.GRID) }
    var aspect by remember { mutableStateOf(CollageAspect.SQUARE) }
    var borderPx by remember { mutableFloatStateOf(16f) }
    var cornerPx by remember { mutableFloatStateOf(24f) }
    var bgColor by remember { mutableStateOf(AndroidColor.WHITE) }
    var previewBmp by remember { mutableStateOf<Bitmap?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(selected.toList(), template, aspect, borderPx, cornerPx, bgColor) {
        if (selected.size >= 2) {
            previewBmp = CollageEngine.renderCollage(
                context = context,
                items = selected.toList(),
                template = template,
                aspect = aspect,
                borderPx = borderPx,
                cornerRadiusPx = cornerPx,
                bgColorArgb = bgColor,
                outWidth = 720,
            )
        }
    }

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
                title = { Text("Creador de Collages", style = MaterialTheme.typography.titleLarge) },
                actions = {
                    Button(
                        enabled = selected.size >= 2 && !isSaving,
                        onClick = {
                            isSaving = true
                            scope.launch {
                                val hiRes = CollageEngine.renderCollage(
                                    context, selected.toList(), template, aspect, borderPx * 1.5f, cornerPx * 1.5f, bgColor, 1280,
                                )
                                val ok = CollageEngine.saveCollage(context, hiRes)
                                isSaving = false
                                onSaved(if (ok) "Collage guardado en Pictures/Galeria" else "Error al guardar collage")
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Guardar")
                        }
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
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                val bmp = previewBmp
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Vista previa de collage",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .aspectRatio(aspect.ratio)
                            .clip(RoundedCornerShape(18.dp)),
                    )
                } else {
                    Text(
                        text = "Selecciona entre 2 y 9 fotos",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CollageTemplate.entries) { t ->
                            FilterChip(
                                selected = template == t,
                                onClick = { template = t },
                                label = { Text(t.labelEs) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CollageAspect.entries.forEach { a ->
                            FilterChip(
                                selected = aspect == a,
                                onClick = { aspect = a },
                                label = { Text(a.label) },
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Borde", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(64.dp))
                        Slider(value = borderPx, onValueChange = { borderPx = it }, valueRange = 0f..40f, modifier = Modifier.weight(1f))
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Fondo", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(56.dp))
                        listOf(
                            AndroidColor.WHITE,
                            AndroidColor.rgb(18, 22, 32),
                            AndroidColor.rgb(224, 232, 255),
                            AndroidColor.rgb(255, 240, 220),
                            AndroidColor.rgb(215, 243, 236),
                        ).forEach { col ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(col))
                                    .border(
                                        width = if (bgColor == col) 2.5.dp else 1.dp,
                                        color = if (bgColor == col) MaterialTheme.colorScheme.primary else Color.LightGray,
                                        shape = CircleShape,
                                    )
                                    .clickable { bgColor = col },
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(photos.take(20), key = { it.id }) { item ->
                            val isChosen = selected.any { it.id == item.id }
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        width = if (isChosen) 2.5.dp else 0.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    .clickable {
                                        if (isChosen) {
                                            selected.removeAll { it.id == item.id }
                                        } else if (selected.size < 9) {
                                            selected.add(item)
                                        }
                                    },
                            ) {
                                MediaThumbnail(item = item, showBadges = false, modifier = Modifier.fillMaxSize())
                                if (isChosen) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(3.dp)
                                            .size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

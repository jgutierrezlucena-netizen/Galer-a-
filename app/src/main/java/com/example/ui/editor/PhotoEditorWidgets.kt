package com.example.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.editor.ExportFormat
import com.example.data.editor.HistogramData
import com.example.data.editor.PhotoExportOptions
import com.example.data.editor.ToneCurveChannel
import com.example.data.editor.ToneCurves
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun RgbHistogramBar(
    histogram: HistogramData,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color(0xCC121620),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Crushed shadows dot
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(
                        if (histogram.crushedShadowsPercent > 3f) Color(0xFF4C9AFF)
                        else Color(0x559AA4B8),
                    ),
            )
            Canvas(
                modifier = Modifier
                    .width(96.dp)
                    .height(28.dp),
            ) {
                val bins = histogram.red.size.coerceAtLeast(1)
                val stepX = size.width / (bins - 1).coerceAtLeast(1)
                val maxC = histogram.maxCount.coerceAtLeast(1).toFloat()

                fun drawChannel(values: IntArray, color: Color) {
                    val path = Path().apply {
                        moveTo(0f, size.height)
                        for (i in values.indices) {
                            val x = i * stepX
                            val y = size.height - (values[i] / maxC).coerceIn(0f, 1f) * size.height
                            lineTo(x, y)
                        }
                        lineTo(size.width, size.height)
                        close()
                    }
                    drawPath(path, color = color.copy(alpha = 0.4f))
                }

                drawChannel(histogram.red, Color(0xFFFF5252))
                drawChannel(histogram.green, Color(0xFF4CAF50))
                drawChannel(histogram.blue, Color(0xFF448AFF))
            }
            // Clipped highlights dot
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(
                        if (histogram.clippedHighlightsPercent > 3f) Color(0xFFFF5252)
                        else Color(0x559AA4B8),
                    ),
            )
        }
    }
}

@Composable
fun StudioSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    valueFormatter: (Float) -> String = { it.roundToInt().toString() },
    onReset: (() -> Unit)? = null,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFFE6ECF7),
                modifier = if (onReset != null) Modifier.clickable { onReset() } else Modifier,
            )
            Text(
                text = valueFormatter(value),
                style = MaterialTheme.typography.labelMedium,
                color = if (abs(value) > 0.05f) Color(0xFF86A4FF) else Color(0xFF8F9CB5),
                fontWeight = FontWeight.SemiBold,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color(0xFF4A78FF),
                inactiveTrackColor = Color(0xFF2B3447),
            ),
            modifier = Modifier.height(34.dp),
        )
    }
}

@Composable
fun InteractiveToneCurveEditor(
    curves: ToneCurves,
    channel: ToneCurveChannel,
    onChannelChange: (ToneCurveChannel) -> Unit,
    onCurveChange: (ToneCurves) -> Unit,
) {
    val activeColor = when (channel) {
        ToneCurveChannel.RGB -> Color.White
        ToneCurveChannel.RED -> Color(0xFFFF6161)
        ToneCurveChannel.GREEN -> Color(0xFF56D483)
        ToneCurveChannel.BLUE -> Color(0xFF66A3FF)
    }
    val points = curves.pointsFor(channel)
    var draggingIndex by remember(channel) { mutableIntStateOf(-1) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ToneCurveChannel.entries.forEach { ch ->
                    val selected = ch == channel
                    val chipColor = when (ch) {
                        ToneCurveChannel.RGB -> Color.White
                        ToneCurveChannel.RED -> Color(0xFFFF6161)
                        ToneCurveChannel.GREEN -> Color(0xFF56D483)
                        ToneCurveChannel.BLUE -> Color(0xFF66A3FF)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) chipColor.copy(alpha = 0.22f) else Color(0xFF1F2633))
                            .border(
                                1.dp,
                                if (selected) chipColor else Color.Transparent,
                                RoundedCornerShape(10.dp),
                            )
                            .clickable { onChannelChange(ch) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = ch.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) chipColor else Color(0xFF9EA9BF),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            TextButton(onClick = { onCurveChange(ToneCurves()) }) {
                Text("Reiniciar", color = Color(0xFF86A4FF))
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF141822))
                .border(1.dp, Color(0xFF283144), RoundedCornerShape(16.dp)),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .padding(14.dp)
                    .pointerInput(channel, points) {
                        detectDragGestures(
                            onDragStart = { start ->
                                val w = size.width.toFloat()
                                val h = size.height.toFloat()
                                var best = -1
                                var bestDist = Float.MAX_VALUE
                                for (i in points.indices) {
                                    val px = (i / 4f) * w
                                    val py = (1f - points[i]) * h
                                    val d = kotlin.math.hypot(start.x - px, start.y - py)
                                    if (d < bestDist && d < 90f) {
                                        bestDist = d
                                        best = i
                                    }
                                }
                                draggingIndex = best
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                if (draggingIndex in points.indices) {
                                    val newY = (1f - (change.position.y / size.height.toFloat())).coerceIn(0f, 1f)
                                    onCurveChange(curves.updatePoint(channel, draggingIndex, newY))
                                }
                            },
                            onDragEnd = { draggingIndex = -1 },
                        )
                    },
            ) {
                // Grid lines
                for (i in 1..3) {
                    val x = (size.width / 4f) * i
                    val y = (size.height / 4f) * i
                    drawLine(Color(0x28FFFFFF), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                    drawLine(Color(0x28FFFFFF), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                }
                // Diagonal baseline
                drawLine(Color(0x40FFFFFF), Offset(0f, size.height), Offset(size.width, 0f), strokeWidth = 1.5f)

                val path = Path().apply {
                    points.forEachIndexed { i, yVal ->
                        val x = (i / 4f) * size.width
                        val y = (1f - yVal) * size.height
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                }
                drawPath(path, color = activeColor, style = Stroke(width = 4f, cap = StrokeCap.Round))

                points.forEachIndexed { i, yVal ->
                    val x = (i / 4f) * size.width
                    val y = (1f - yVal) * size.height
                    drawCircle(color = activeColor, radius = if (i == draggingIndex) 12f else 9f, center = Offset(x, y))
                    drawCircle(color = Color(0xFF141822), radius = 4f, center = Offset(x, y))
                }
            }
        }
    }
}

@Composable
fun PhotoExportDialog(
    options: PhotoExportOptions,
    isExporting: Boolean,
    progress: Float,
    onOptionsChange: (PhotoExportOptions) -> Unit,
    onConfirm: () -> Unit,
    onCancelExport: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!isExporting) onDismiss() },
        containerColor = Color(0xFF181D28),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFDCE3F2),
        title = { Text("Exportar fotografía") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Formato", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ExportFormat.entries.forEachIndexed { index, fmt ->
                        SegmentedButton(
                            selected = options.format == fmt,
                            onClick = { onOptionsChange(options.copy(format = fmt)) },
                            enabled = !isExporting,
                            shape = SegmentedButtonDefaults.itemShape(index, ExportFormat.entries.size),
                        ) { Text(fmt.label) }
                    }
                }

                if (options.format != ExportFormat.PNG) {
                    StudioSlider(
                        label = if (options.quality >= 100) "Calidad (Sin pérdida)" else "Calidad",
                        value = options.quality.toFloat(),
                        range = 40f..100f,
                        onValueChange = { if (!isExporting) onOptionsChange(options.copy(quality = it.roundToInt())) },
                        valueFormatter = { "${it.roundToInt()}%" },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (options.overwriteOriginal) "Sobrescribir copia" else "Guardar como copia nueva",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Switch(
                        checked = options.overwriteOriginal,
                        onCheckedChange = { if (!isExporting) onOptionsChange(options.copy(overwriteOriginal = it)) },
                    )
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
                        text = "Procesando… ${(progress * 100).roundToInt()}%",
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
                Button(onClick = onConfirm) { Text("Guardar") }
            }
        },
        dismissButton = {
            if (!isExporting) {
                TextButton(onClick = onDismiss) { Text("Cerrar") }
            }
        },
    )
}

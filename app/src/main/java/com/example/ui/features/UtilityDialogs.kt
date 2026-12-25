package com.example.ui.features

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.features.ReleaseUpdateInfo
import com.example.data.media.MediaFormatUtils
import kotlin.math.roundToInt

@Composable
fun UpdateAvailableDialog(
    info: ReleaseUpdateInfo,
    isDownloading: Boolean,
    progress: Float,
    onDownloadInstall: () -> Unit,
    onCancelDownload: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        title = { Text("Actualización disponible (${info.tagName})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (info.sizeBytes > 0L) {
                    Text(
                        text = "Tamaño: ${MediaFormatUtils.formatSize(info.sizeBytes)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    text = info.releaseNotes,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .heightIn(max = 180.dp)
                        .verticalScroll(rememberScrollState()),
                )
                if (isDownloading) {
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp)),
                    )
                    Text(
                        text = "Descargando APK… ${(progress * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        },
        confirmButton = {
            if (isDownloading) {
                TextButton(onClick = onCancelDownload) {
                    Text("Cancelar", color = MaterialTheme.colorScheme.error)
                }
            } else if (info.apkDownloadUrl != null) {
                Button(onClick = onDownloadInstall) {
                    Text("Descargar e instalar")
                }
            }
        },
        dismissButton = {
            if (!isDownloading) {
                TextButton(onClick = onDismiss) { Text("Más tarde") }
            }
        },
    )
}

@Composable
fun HiddenFoldersDialog(
    allBucketNames: List<String>,
    currentlyHidden: Set<String>,
    onSave: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val hidden = remember {
        mutableStateListOf<String>().apply { addAll(currentlyHidden) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ocultar en Todas las fotos") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = "Las carpetas marcadas seguirán existiendo en Álbumes, pero no saturarán la línea de tiempo principal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(10.dp))
                allBucketNames.forEach { bucket ->
                    val checked = bucket in hidden
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (checked) hidden.remove(bucket) else hidden.add(bucket)
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = {
                                if (checked) hidden.remove(bucket) else hidden.add(bucket)
                            },
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(bucket, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(hidden.toSet()) }) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

@Composable
fun EncryptedBackupPasswordDialog(
    isExport: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isExport) "Cifrar respaldo (AES-256)" else "Restaurar respaldo cifrado") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isExport) {
                        "Elige una contraseña (mín. 4 caracteres) para cifrar tus preferencias, carpetas ocultas y favoritos."
                    } else {
                        "Introduce la contraseña usada al crear el respaldo."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    visualTransformation = PasswordVisualTransformation(),
                    placeholder = { Text("Contraseña") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = password.length >= 4,
                onClick = { onConfirm(password) },
            ) { Text(if (isExport) "Exportar" else "Importar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

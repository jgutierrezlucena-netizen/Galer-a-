package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.data.features.ExifGpsHelper
import com.example.data.model.MediaItem
import com.example.ui.i18n.AppStrings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

object MediaShareUtils {

    fun shareMedia(
        context: Context,
        item: MediaItem,
        strings: AppStrings,
        stripExif: Boolean = false,
    ) {
        if (stripExif && !item.isVideo) {
            CoroutineScope(Dispatchers.Main).launch {
                val strippedUri = ExifGpsHelper.stripExifToTempUri(context, item)
                if (strippedUri != null) {
                    dispatchShareIntent(context, strippedUri, "image/jpeg", strings.actionShare)
                } else {
                    shareDirect(context, item, strings)
                }
            }
        } else {
            shareDirect(context, item, strings)
        }
    }

    private fun shareDirect(context: Context, item: MediaItem, strings: AppStrings) {
        val shareUri: Uri = item.uri ?: run {
            val resId = item.demoResId ?: return
            exportDrawableToCacheUri(context, resId, item.displayName) ?: return
        }
        val mime = item.mimeType.ifBlank { if (item.isVideo) "video/*" else "image/*" }
        dispatchShareIntent(context, shareUri, mime, strings.actionShare)
    }

    private fun dispatchShareIntent(context: Context, uri: Uri, mimeType: String, title: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    fun openCastPicker(context: Context) {
        val intent = Intent(Settings.ACTION_CAST_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            val fallback = Intent("android.settings.WIFI_DISPLAY_SETTINGS").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallback) }
        }
    }

    fun openCamera(context: Context) {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            val fallback = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallback) }
        }
    }

    private fun exportDrawableToCacheUri(
        context: Context,
        resId: Int,
        fileName: String,
    ): Uri? = runCatching {
        val sharedDir = File(context.cacheDir, "shared").apply { mkdirs() }
        val safeName = fileName.substringBeforeLast('.').replace(Regex("[^a-zA-Z0-9_-]"), "_") + ".jpg"
        val outFile = File(sharedDir, safeName)
        val bitmap = BitmapFactory.decodeResource(context.resources, resId) ?: return null
        FileOutputStream(outFile).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, stream)
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }.getOrNull()
}

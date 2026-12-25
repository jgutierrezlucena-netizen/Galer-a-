package com.example.data.features

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class ReleaseUpdateInfo(
    val tagName: String,
    val versionName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String?,
    val htmlUrl: String,
    val sizeBytes: Long = 0L,
)

object GitHubUpdater {
    /**
     * Configure your GitHub repository ("owner/repo") here or directly from Ajustes.
     */
    const val DEFAULT_GITHUB_REPO = ""

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .build()
    }

    suspend fun checkLatestRelease(repoSlug: String): Result<ReleaseUpdateInfo?> =
        withContext(Dispatchers.IO) {
            val clean = repoSlug.trim().removePrefix("https://github.com/").trim('/')
            if (clean.isBlank() || !clean.contains('/')) {
                return@withContext Result.success(null)
            }
            runCatching {
                val request = Request.Builder()
                    .url("https://api.github.com/repos/$clean/releases/latest")
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "Galeria-Android/${BuildConfig.VERSION_NAME}")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@runCatching null
                    val body = response.body?.string().orEmpty()
                    val json = JSONObject(body)
                    val tag = json.optString("tag_name").trim()
                    val remoteVersion = tag.removePrefix("v").removePrefix("V")
                    if (!isNewerVersion(remoteVersion, BuildConfig.VERSION_NAME)) {
                        return@runCatching null
                    }
                    var apkUrl: String? = null
                    var apkSize = 0L
                    val assets = json.optJSONArray("assets")
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.getJSONObject(i)
                            val name = asset.optString("name")
                            if (name.endsWith(".apk", ignoreCase = true)) {
                                apkUrl = asset.optString("browser_download_url")
                                apkSize = asset.optLong("size", 0L)
                                break
                            }
                        }
                    }
                    ReleaseUpdateInfo(
                        tagName = tag,
                        versionName = remoteVersion,
                        releaseNotes = json.optString("body").ifBlank { "Mejoras y correcciones." },
                        apkDownloadUrl = apkUrl,
                        htmlUrl = json.optString("html_url"),
                        sizeBytes = apkSize,
                    )
                }
            }
        }

    fun isNewerVersion(remote: String, current: String): Boolean {
        val rParts = remote.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val cParts = current.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    suspend fun downloadAndInstallApk(
        context: Context,
        downloadUrl: String,
        onProgress: (Float) -> Unit,
        isCancelled: () -> Boolean,
    ): Boolean = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val apkFile = File(dir, "galeria_update.apk")
        val ok = runCatching {
            val request = Request.Builder().url(downloadUrl).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching false
                val body = response.body ?: return@runCatching false
                val total = body.contentLength().coerceAtLeast(1L)
                body.byteStream().use { input ->
                    FileOutputStream(apkFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var copied = 0L
                        while (true) {
                            if (isCancelled()) return@runCatching false
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            copied += read
                            onProgress((copied.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
                true
            }
        }.getOrDefault(false)

        if (ok && apkFile.exists()) {
            withContext(Dispatchers.Main) {
                launchApkInstaller(context, apkFile)
            }
        }
        ok
    }

    private fun launchApkInstaller(context: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}

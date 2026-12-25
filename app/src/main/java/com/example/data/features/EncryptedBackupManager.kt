package com.example.data.features

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.example.data.model.AppLanguage
import com.example.data.model.AppSettings
import com.example.data.model.ThemeMode
import com.example.data.model.ViewLayoutMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class DecryptedBackupData(
    val settings: AppSettings,
    val favoriteIds: Set<String>,
)

object EncryptedBackupManager {
    private const val ITERATIONS = 18_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_LEN = 16
    private const val IV_LEN = 12

    suspend fun exportEncryptedBackup(
        context: Context,
        destUri: Uri,
        password: String,
        settings: AppSettings,
        favoriteIds: Set<String>,
    ): Boolean = withContext(Dispatchers.IO) {
        if (password.length < 4) return@withContext false
        runCatching {
            val json = JSONObject().apply {
                put("version", 1)
                put("themeMode", settings.themeMode.name)
                put("dynamicColor", settings.dynamicColor)
                put("language", settings.language.name)
                put("defaultLayout", settings.defaultLayout.name)
                put("githubRepo", settings.githubRepo)
                put("stripExifOnShare", settings.stripExifOnShare)
                put("hiddenBuckets", JSONArray(settings.hiddenAllPhotosBuckets.toList()))
                put("favorites", JSONArray(favoriteIds.toList()))
            }.toString().toByteArray(Charsets.UTF_8)

            val rng = SecureRandom()
            val salt = ByteArray(SALT_LEN).also { rng.nextBytes(it) }
            val iv = ByteArray(IV_LEN).also { rng.nextBytes(it) }
            val key = deriveKey(password, salt)

            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
            val encrypted = cipher.doFinal(json)

            val envelope = JSONObject().apply {
                put("app", "galeria_backup")
                put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
                put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
                put("data", Base64.encodeToString(encrypted, Base64.NO_WRAP))
            }.toString()

            context.contentResolver.openOutputStream(destUri)?.use { it.write(envelope.toByteArray(Charsets.UTF_8)) }
                ?: return@withContext false
            true
        }.getOrDefault(false)
    }

    suspend fun importEncryptedBackup(
        context: Context,
        sourceUri: Uri,
        password: String,
    ): DecryptedBackupData? = withContext(Dispatchers.IO) {
        if (password.isBlank()) return@withContext null
        runCatching {
            val raw = context.contentResolver.openInputStream(sourceUri)?.bufferedReader()?.use { it.readText() }
                ?: return@withContext null
            val envelope = JSONObject(raw)
            if (envelope.optString("app") != "galeria_backup") return@withContext null

            val salt = Base64.decode(envelope.getString("salt"), Base64.NO_WRAP)
            val iv = Base64.decode(envelope.getString("iv"), Base64.NO_WRAP)
            val cipherBytes = Base64.decode(envelope.getString("data"), Base64.NO_WRAP)

            val key = deriveKey(password, salt)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            val plain = String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
            val json = JSONObject(plain)

            val hiddenSet = mutableSetOf<String>()
            json.optJSONArray("hiddenBuckets")?.let { arr ->
                for (i in 0 until arr.length()) hiddenSet.add(arr.getString(i))
            }
            val favSet = mutableSetOf<String>()
            json.optJSONArray("favorites")?.let { arr ->
                for (i in 0 until arr.length()) favSet.add(arr.getString(i))
            }
            DecryptedBackupData(
                settings = AppSettings(
                    themeMode = runCatching { ThemeMode.valueOf(json.optString("themeMode")) }.getOrDefault(ThemeMode.SYSTEM),
                    dynamicColor = json.optBoolean("dynamicColor", false),
                    language = runCatching { AppLanguage.valueOf(json.optString("language")) }.getOrDefault(AppLanguage.ES),
                    defaultLayout = runCatching { ViewLayoutMode.valueOf(json.optString("defaultLayout")) }.getOrDefault(ViewLayoutMode.GRID),
                    githubRepo = json.optString("githubRepo", ""),
                    stripExifOnShare = json.optBoolean("stripExifOnShare", false),
                    hiddenAllPhotosBuckets = hiddenSet,
                ),
                favoriteIds = favSet,
            )
        }.getOrNull()
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val bytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }
}

package com.chmouel.liseur.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.chmouel.liseur.BuildConfig
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

internal data class UpdateRelease(
    val versionCode: Int?,
    val versionName: String,
    val apkUrl: String,
    val notes: String,
    val isNewer: Boolean,
)

internal sealed interface UpdateCheckResult {
    data class Success(val release: UpdateRelease) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

/**
 * Lightweight in-app APK updater using standard Android SDK APIs.
 * Supports either a custom `version.json` manifest or a GitHub Releases
 * `/releases/latest` API endpoint.
 */
internal object AppUpdater {
    private const val PREFS = "app_updater"
    private const val KEY_FEED_URL = "feed_url"

    fun getFeedUrl(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_FEED_URL, "")
            .orEmpty()

    fun setFeedUrl(context: Context, url: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FEED_URL, url.trim())
            .apply()
    }

    suspend fun checkForUpdate(feedUrl: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        val trimmed = feedUrl.trim()
        if (trimmed.isEmpty()) {
            return@withContext UpdateCheckResult.Error("Enter an update URL first")
        }
        val normalized = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }

        val body = runCatching {
            val conn = (URL(normalized).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "Einkpot/${BuildConfig.VERSION_NAME}")
            }
            try {
                if (conn.responseCode !in 200..299) {
                    return@withContext UpdateCheckResult.Error("HTTP ${conn.responseCode}")
                }
                conn.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            } finally {
                conn.disconnect()
            }
        }.getOrElse {
            return@withContext UpdateCheckResult.Error(it.message ?: "Network error")
        }

        val json = runCatching { JSONObject(body) }.getOrElse {
            return@withContext UpdateCheckResult.Error("Invalid JSON response")
        }

        // Format A: GitHub Releases API (/repos/<owner>/<repo>/releases/latest)
        if (json.has("tag_name") && json.has("assets")) {
            val tag = json.optString("tag_name", "").removePrefix("v").trim()
            val notes = json.optString("body", "").trim()
            val assets = json.optJSONArray("assets")
            var apkUrl: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "").lowercase()
                    if (name.endsWith(".apk")) {
                        apkUrl = asset.optString("browser_download_url", "").takeIf { it.isNotBlank() }
                        break
                    }
                }
            }
            if (apkUrl == null) {
                return@withContext UpdateCheckResult.Error("No .apk asset found in release")
            }
            val newer = tag.isNotBlank() && tag != BuildConfig.VERSION_NAME
            return@withContext UpdateCheckResult.Success(
                UpdateRelease(
                    versionCode = null,
                    versionName = tag.ifBlank { "latest" },
                    apkUrl = apkUrl,
                    notes = notes,
                    isNewer = newer,
                ),
            )
        }

        // Format B: Simple version.json { versionCode, versionName, apkUrl, notes }
        val apkUrl = json.optString("apkUrl", "").trim()
        if (apkUrl.isEmpty()) {
            return@withContext UpdateCheckResult.Error("Missing apkUrl in version.json")
        }
        val code = if (json.has("versionCode")) json.optInt("versionCode", -1).takeIf { it > 0 } else null
        val name = json.optString("versionName", code?.toString() ?: "latest")
        val notes = json.optString("notes", "")
        val newer = when {
            code != null -> code > BuildConfig.VERSION_CODE
            name.isNotBlank() -> name != BuildConfig.VERSION_NAME
            else -> true
        }
        UpdateCheckResult.Success(
            UpdateRelease(
                versionCode = code,
                versionName = name,
                apkUrl = apkUrl,
                notes = notes,
                isNewer = newer,
            ),
        )
    }

    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        onProgress: (Float) -> Unit,
    ): File? = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val outFile = File(dir, "Einkpot-update.apk")
        runCatching {
            val conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 60_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Einkpot/${BuildConfig.VERSION_NAME}")
            }
            try {
                if (conn.responseCode !in 200..299) return@withContext null
                val total = conn.contentLengthLong
                var downloaded = 0L
                val buf = ByteArray(16 * 1024)
                conn.inputStream.use { input ->
                    outFile.outputStream().use { output ->
                        while (true) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            output.write(buf, 0, read)
                            downloaded += read
                            if (total > 0) {
                                onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }
            outFile
        }.getOrNull()
    }

    fun installApk(context: Context, apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permIntent)
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.book-share", apkFile)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(installIntent)
    }
}

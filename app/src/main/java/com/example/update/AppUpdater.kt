package com.example.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** A newer build published as a GitHub Release. */
data class AppUpdate(
    val versionCode: Int,
    val versionName: String,
    val notes: String,
    val apkUrl: String,
    val sizeBytes: Long
)

/**
 * Checks GitHub Releases of [BuildConfig.UPDATE_REPO] for a newer APK, downloads it and hands it
 * to the Android installer. Releases are tagged `v<name>` where the last number is the versionCode
 * (e.g. v1.1.107 → versionCode 107), which the release workflow guarantees.
 */
object AppUpdater {

    private const val TIMEOUT_MS = 15_000

    /** Latest release if it is newer than the installed app, otherwise null. Throws on network errors. */
    suspend fun checkForUpdate(): AppUpdate? = withContext(Dispatchers.IO) {
        val conn = (URL("https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest").openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "HisabBondhu-Android/${BuildConfig.VERSION_NAME}")
        }
        try {
            when (conn.responseCode) {
                HttpURLConnection.HTTP_OK -> Unit
                HttpURLConnection.HTTP_NOT_FOUND -> return@withContext null // no release yet
                else -> error("GitHub responded ${conn.responseCode}")
            }
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val tag = json.optString("tag_name")
            val code = tag.substringAfterLast('.').filter { it.isDigit() }.toIntOrNull() ?: return@withContext null
            if (code <= BuildConfig.VERSION_CODE) return@withContext null

            val assets = json.optJSONArray("assets") ?: return@withContext null
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                    return@withContext AppUpdate(
                        versionCode = code,
                        versionName = tag.removePrefix("v"),
                        notes = cleanNotes(json.optString("body")),
                        apkUrl = asset.getString("browser_download_url"),
                        sizeBytes = asset.optLong("size")
                    )
                }
            }
            null
        } finally {
            conn.disconnect()
        }
    }

    /** Downloads the APK into cacheDir/updates and returns it. [onProgress] gets 0f..1f (or -1f if size unknown). */
    suspend fun download(context: Context, update: AppUpdate, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() } // keep only the newest download
        val target = File(dir, "HisabBondhu-${update.versionCode}.apk")
        val partial = File(dir, target.name + ".part")

        val conn = (URL(update.apkUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = 60_000
            instanceFollowRedirects = true // GitHub redirects release downloads to its file CDN
            setRequestProperty("User-Agent", "HisabBondhu-Android/${BuildConfig.VERSION_NAME}")
        }
        try {
            if (conn.responseCode != HttpURLConnection.HTTP_OK) error("Download failed (${conn.responseCode})")
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: update.sizeBytes
            var done = 0L
            conn.inputStream.use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        done += n
                        onProgress(if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else -1f)
                    }
                }
            }
            if (!partial.renameTo(target)) error("Could not save the update")
            target
        } finally {
            conn.disconnect()
        }
    }

    /** Android 8+: the user must allow this app to install updates once. */
    fun canInstallPackages(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    /** Opens the "Install unknown apps" switch for this app. */
    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    /** Hands the APK to the system installer (the user confirms the update). */
    fun install(context: Context, apk: File): Boolean {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }

    /** Release notes without git trailers, kept short for the dialog. */
    private fun cleanNotes(body: String): String =
        body.lines()
            .filterNot { it.startsWith("Co-Authored-By:", true) || it.startsWith("Claude-Session:", true) }
            .joinToString("\n")
            .trim()
            .take(600)
}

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

/** Thrown when neither GitHub route answered; [message] is a short technical reason. */
class UpdateCheckException(message: String) : Exception(message)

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

    /**
     * Latest release if it is newer than the installed app, otherwise null.
     * Tries the GitHub API first (has release notes and size); if that fails — e.g. HTTP 403 because
     * the API allows only 60 anonymous requests per hour per IP and mobile networks share IPs — it
     * falls back to the github.com "latest release" redirect, which has no such limit.
     * Throws [UpdateCheckException] (with a short reason) when both fail.
     */
    suspend fun checkForUpdate(): AppUpdate? = withContext(Dispatchers.IO) {
        val apiError = try {
            return@withContext checkViaApi()
        } catch (e: Exception) {
            reason(e)
        }
        try {
            checkViaWebRedirect()
        } catch (e: Exception) {
            throw UpdateCheckException("API: $apiError · Web: ${reason(e)}")
        }
    }

    private fun checkViaApi(): AppUpdate? {
        val conn = open("https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest").apply {
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        try {
            when (conn.responseCode) {
                HttpURLConnection.HTTP_OK -> Unit
                HttpURLConnection.HTTP_NOT_FOUND -> return null // no release yet
                else -> throw HttpStatusException(conn.responseCode)
            }
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val tag = json.optString("tag_name")
            val code = versionCodeOf(tag) ?: return null
            if (code <= BuildConfig.VERSION_CODE) return null

            val assets = json.optJSONArray("assets") ?: return null
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                    return AppUpdate(
                        versionCode = code,
                        versionName = tag.removePrefix("v"),
                        notes = cleanNotes(json.optString("body")),
                        apkUrl = asset.getString("browser_download_url"),
                        sizeBytes = asset.optLong("size")
                    )
                }
            }
            return null
        } finally {
            conn.disconnect()
        }
    }

    /** github.com/<repo>/releases/latest → 302 to …/releases/tag/v1.1.N. APK name follows the release workflow. */
    private fun checkViaWebRedirect(): AppUpdate? {
        val conn = open("https://github.com/${BuildConfig.UPDATE_REPO}/releases/latest").apply {
            instanceFollowRedirects = false
        }
        try {
            val status = conn.responseCode
            if (status !in 300..399) {
                if (status == HttpURLConnection.HTTP_NOT_FOUND) return null
                throw HttpStatusException(status)
            }
            val location = conn.getHeaderField("Location") ?: throw HttpStatusException(status)
            if (!location.contains("/releases/tag/")) return null // no release yet
            val tag = location.substringAfterLast("/releases/tag/").substringBefore('?')
            val code = versionCodeOf(tag) ?: return null
            if (code <= BuildConfig.VERSION_CODE) return null
            val versionName = tag.removePrefix("v")
            return AppUpdate(
                versionCode = code,
                versionName = versionName,
                notes = "",
                apkUrl = "https://github.com/${BuildConfig.UPDATE_REPO}/releases/download/$tag/HisabBondhu-$versionName.apk",
                sizeBytes = 0L
            )
        } finally {
            conn.disconnect()
        }
    }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            useCaches = false
            setRequestProperty("User-Agent", "HisabBondhu-Android/${BuildConfig.VERSION_NAME}")
        }

    /** "v1.1.107" → 107 */
    private fun versionCodeOf(tag: String): Int? = tag.substringAfterLast('.').filter { it.isDigit() }.toIntOrNull()

    private fun reason(e: Exception): String = when (e) {
        is HttpStatusException -> "HTTP ${e.status}"
        is java.net.UnknownHostException -> "no DNS"
        is java.net.SocketTimeoutException -> "timeout"
        is javax.net.ssl.SSLException -> "SSL"
        is java.io.IOException -> e.javaClass.simpleName
        else -> e.javaClass.simpleName
    }

    private class HttpStatusException(val status: Int) : java.io.IOException("HTTP $status")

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

package com.diaadia.app.logic

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.diaadia.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

data class SemVer(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val preRelease: String = "",
) : Comparable<SemVer> {
    override fun compareTo(other: SemVer): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        if (patch != other.patch) return patch.compareTo(other.patch)
        if (preRelease.isEmpty() && other.preRelease.isNotEmpty()) return 1
        if (preRelease.isNotEmpty() && other.preRelease.isEmpty()) return -1
        return preRelease.compareTo(other.preRelease)
    }

    companion object {
        private val REGEX = Regex("""^[vV]?(\d+)(?:\.(\d+))?(?:\.(\d+))?(?:-([0-9A-Za-z.\-]+))?$""")

        fun parse(raw: String): SemVer? {
            val match = REGEX.matchEntire(raw.trim()) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].toIntOrNull() ?: 0
            val patch = match.groupValues[3].toIntOrNull() ?: 0
            val pre = match.groupValues[4]
            return SemVer(major, minor, patch, pre)
        }
    }
}

fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
    val remote = SemVer.parse(remoteTag) ?: return false
    val current = SemVer.parse(currentVersion) ?: return false
    return remote > current
}

fun isTrustedDownloadUrl(rawUrl: String): Boolean {
    val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return false
    if (!uri.scheme.equals("https", ignoreCase = true)) return false
    val host = uri.host?.lowercase() ?: return false
    return host == "github.com" ||
        host.endsWith(".github.com") ||
        host == "githubusercontent.com" ||
        host.endsWith(".githubusercontent.com")
}

data class ReleaseInfo(
    val tagName: String,
    val title: String,
    val notes: String,
    val apkName: String,
    val downloadUrl: String,
    val apkSizeBytes: Long,
    val htmlUrl: String,
)

sealed interface UpdateCheckResult {
    data class Available(val release: ReleaseInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data object NoReleases : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

internal fun parseLatestReleaseJson(rawJson: String): ReleaseInfo? {
    val obj = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
    if (obj.optBoolean("draft", false) || obj.optBoolean("prerelease", false)) return null
    val tag = obj.optString("tag_name").trim()
    if (tag.isEmpty() || SemVer.parse(tag) == null) return null
    val title = obj.optString("name").trim().ifEmpty { tag }
    val notes = obj.optString("body").trim()
    val htmlUrl = obj.optString("html_url").trim()
    val assets = obj.optJSONArray("assets") ?: return null
    var apkName = ""
    var downloadUrl = ""
    var apkSize = 0L
    for (i in 0 until assets.length()) {
        val asset = assets.optJSONObject(i) ?: continue
        val name = asset.optString("name").trim()
        val url = asset.optString("browser_download_url").trim()
        if (name.endsWith(".apk", ignoreCase = true) && isTrustedDownloadUrl(url)) {
            apkName = name
            downloadUrl = url
            apkSize = asset.optLong("size", 0L)
            break
        }
    }
    if (downloadUrl.isEmpty()) return null
    return ReleaseInfo(
        tagName = tag,
        title = title,
        notes = notes,
        apkName = apkName,
        downloadUrl = downloadUrl,
        apkSizeBytes = apkSize,
        htmlUrl = htmlUrl,
    )
}

object AppUpdater {
    const val REPO_OWNER = "jsalanova"
    const val REPO_NAME = "day-tracker"
    private const val LATEST_API_URL = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
    private const val PREFS_NAME = "app_updater"
    private const val KEY_AUTO_CHECK = "auto_check"
    private const val KEY_LAST_CHECK_MS = "last_check_ms"
    private const val KEY_SKIPPED_TAG = "skipped_tag"
    private const val CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L
    private const val MAX_APK_BYTES = 120L * 1024L * 1024L

    val currentVersion: String get() = BuildConfig.VERSION_NAME

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isAutoCheckEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_AUTO_CHECK, true)

    fun setAutoCheckEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_CHECK, enabled).apply()
    }

    fun skippedTag(context: Context): String? = prefs(context).getString(KEY_SKIPPED_TAG, null)

    fun skipTag(context: Context, tag: String) {
        prefs(context).edit().putString(KEY_SKIPPED_TAG, tag).apply()
    }

    fun clearSkippedTag(context: Context) {
        prefs(context).edit().remove(KEY_SKIPPED_TAG).apply()
    }

    fun shouldAutoCheck(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (context.packageName.endsWith(".e2e")) return false
        if (!isAutoCheckEnabled(context)) return false
        val last = prefs(context).getLong(KEY_LAST_CHECK_MS, 0L)
        return nowMs - last >= CHECK_INTERVAL_MS
    }

    fun markChecked(context: Context, nowMs: Long = System.currentTimeMillis()) {
        prefs(context).edit().putLong(KEY_LAST_CHECK_MS, nowMs).apply()
    }

    suspend fun checkForUpdate(
        context: Context,
        current: String = currentVersion,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(LATEST_API_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "DiaADia-Android/$current")
            }
            val code = conn.responseCode
            markChecked(context)
            when (code) {
                HttpURLConnection.HTTP_OK -> {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val release = parseLatestReleaseJson(body) ?: return@withContext UpdateCheckResult.NoReleases
                    if (isNewerVersion(release.tagName, current)) {
                        UpdateCheckResult.Available(release)
                    } else {
                        UpdateCheckResult.UpToDate(current)
                    }
                }
                HttpURLConnection.HTTP_NOT_FOUND -> UpdateCheckResult.NoReleases
                HttpURLConnection.HTTP_FORBIDDEN -> UpdateCheckResult.Error("Límite temporal de GitHub alcanzado. Inténtalo más tarde.")
                else -> UpdateCheckResult.Error("No se pudo comprobar (HTTP $code).")
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error("Sin conexión o error al contactar con GitHub.")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun downloadApk(
        context: Context,
        release: ReleaseInfo,
        onProgress: (Float) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(isTrustedDownloadUrl(release.downloadUrl)) { "URL de descarga no permitida" }
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val safeTag = release.tagName.replace(Regex("[^0-9A-Za-z._-]"), "_")
            val target = File(dir, "dia-a-dia-$safeTag.apk")

            var currentUrl = release.downloadUrl
            var conn: HttpURLConnection? = null
            var redirects = 0
            try {
                while (true) {
                    require(isTrustedDownloadUrl(currentUrl)) { "Redirección fuera de GitHub bloqueada" }
                    conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                        instanceFollowRedirects = false
                        connectTimeout = 15_000
                        readTimeout = 30_000
                        setRequestProperty("User-Agent", "DiaADia-Android/$currentVersion")
                    }
                    val code = conn.responseCode
                    if (code in 301..303 || code == 307 || code == 308) {
                        val location = conn.getHeaderField("Location") ?: error("Redirección inválida")
                        conn.disconnect()
                        redirects++
                        require(redirects <= 5) { "Demasiadas redirecciones" }
                        currentUrl = location
                        continue
                    }
                    require(code == HttpURLConnection.HTTP_OK) { "Error al descargar APK (HTTP $code)" }
                    break
                }

                val totalBytes = conn!!.contentLengthLong.takeIf { it > 0L } ?: release.apkSizeBytes
                var downloaded = 0L
                conn.inputStream.use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            downloaded += read
                            require(downloaded <= MAX_APK_BYTES) { "El APK supera el tamaño máximo permitido" }
                            output.write(buffer, 0, read)
                            if (totalBytes > 0L) {
                                onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
                onProgress(1f)
                target
            } finally {
                conn?.disconnect()
            }
        }
    }

    fun canInstallPackages(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.packageManager.canRequestPackageInstalls() else true

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun installApk(context: Context, apkFile: File): Boolean {
        if (!canInstallPackages(context)) {
            openInstallPermissionSettings(context)
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return true
    }
}

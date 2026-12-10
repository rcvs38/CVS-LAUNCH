package com.cvs.launch.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.cvs.launch.BuildConfig
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val tag: String,
    val name: String,
    val notes: String,
    val apkUrl: String,
    val apkName: String,
    val apkSize: Long,
    val publishedAt: String,
    val htmlUrl: String
)

sealed interface UpdateCheckResult {
    data class Available(val info: UpdateInfo) : UpdateCheckResult
    data class UpToDate(val latestTag: String) : UpdateCheckResult
    data object NoRelease : UpdateCheckResult
    data class Failed(val message: String) : UpdateCheckResult
}

enum class InstallOutcome { STARTED, NEED_PERMISSION, FAILED }

/**
 * GitHub Releases based OTA updater.
 *  - check: GET /repos/{owner}/{repo}/releases (latest published APK asset)
 *  - download: streams the APK asset into cacheDir/updates
 *  - install: PackageInstaller session (+ FileProvider intent fallback)
 */
object OtaUpdater {

    fun isNewerVersion(latest: String, current: String): Boolean {
        fun numeric(version: String): List<Int> = version.trim()
            .removePrefix("v").removePrefix("V")
            .split('.', '-', '+', '_')
            .mapNotNull { part -> part.takeWhile { it.isDigit() }.toIntOrNull() }

        val a = numeric(latest)
        val b = numeric(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    fun checkForUpdate(repo: String, token: String?): UpdateCheckResult {
        val slug = com.cvs.launch.data.AppPrefs.repoSlug(repo)
        val url = "https://api.github.com/repos/$slug/releases?per_page=20"
        val response = Http.request(
            url = url,
            headers = buildMap {
                put("Accept", "application/vnd.github+json")
                put("X-GitHub-Api-Version", "2022-11-28")
                if (!token.isNullOrBlank()) put("Authorization", "Bearer ${token.trim()}")
            }
        )
        if (response.code == 404) return UpdateCheckResult.NoRelease
        if (response.code == 403 || response.code == 429) {
            val message = runCatching {
                JSONObject(response.body).optString("message")
            }.getOrDefault("HTTP ${response.code}")
            return UpdateCheckResult.Failed("GitHub API: $message")
        }
        if (response.code !in 200..299) {
            return UpdateCheckResult.Failed("HTTP ${response.code}")
        }
        return runCatching {
            val releases = JSONArray(response.body)
            for (i in 0 until releases.length()) {
                val release = releases.getJSONObject(i)
                if (release.optBoolean("draft")) continue
                val tag = release.optString("tag_name")
                val assets = release.optJSONArray("assets") ?: JSONArray()
                var apkUrl: String? = null
                var apkName = ""
                var apkSize = 0L
                for (j in 0 until assets.length()) {
                    val asset = assets.getJSONObject(j)
                    val name = asset.optString("name")
                    val contentType = asset.optString("content_type")
                    if (name.endsWith(".apk", true) ||
                        contentType == "application/vnd.android.package-archive"
                    ) {
                        apkUrl = asset.optString("browser_download_url")
                        apkName = name
                        apkSize = asset.optLong("size")
                        break
                    }
                }
                if (apkUrl.isNullOrBlank()) continue
                if (!isNewerVersion(tag, BuildConfig.VERSION_NAME)) {
                    return@runCatching UpdateCheckResult.UpToDate(tag)
                }
                return@runCatching UpdateCheckResult.Available(
                    UpdateInfo(
                        tag = tag,
                        name = release.optString("name").ifBlank { tag },
                        notes = release.optString("body"),
                        apkUrl = apkUrl,
                        apkName = apkName.ifBlank { "cvs-launcher-$tag.apk" },
                        apkSize = apkSize,
                        publishedAt = release.optString("published_at"),
                        htmlUrl = release.optString("html_url")
                    )
                )
            }
            UpdateCheckResult.NoRelease
        }.getOrElse { UpdateCheckResult.Failed(it.message ?: "parse error") }
    }

    fun download(
        context: Context,
        info: UpdateInfo,
        onProgress: (Int) -> Unit
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val safeName = info.apkName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "update.apk" }
        val target = File(dir, safeName)
        if (target.exists()) target.delete()
        Http.download(info.apkUrl, target, onProgress)
        if (!target.exists() || target.length() == 0L) error("empty download")
        target
    }

    fun canInstall(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(
                    android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun install(context: Context, apk: File): InstallOutcome {
        if (!canInstall(context)) return InstallOutcome.NEED_PERMISSION
        return runCatching {
            val installer = context.packageManager.packageInstaller
            val params = android.content.pm.PackageInstaller.SessionParams(
                android.content.pm.PackageInstaller.SessionParams.MODE_FULL_INSTALL
            ).apply {
                setAppPackageName(context.packageName)
            }
            val sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                session.openWrite("base.apk", 0, apk.length()).use { out ->
                    apk.inputStream().use { input -> input.copyTo(out) }
                    session.fsync(out)
                }
                val callbackIntent = Intent(context, InstallResultReceiver::class.java)
                    .setPackage(context.packageName)
                val pendingIntent = android.app.PendingIntent.getBroadcast(
                    context,
                    sessionId,
                    callbackIntent,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                        android.app.PendingIntent.FLAG_MUTABLE
                )
                session.commit(pendingIntent.intentSender)
            }
            InstallOutcome.STARTED
        }.getOrElse {
            // Fallback: hand the APK to the system package installer.
            runCatching {
                val uri = androidx.core.content.FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    apk
                )
                context.startActivity(
                    Intent(Intent.ACTION_VIEW)
                        .setDataAndType(uri, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                InstallOutcome.STARTED
            }.getOrDefault(InstallOutcome.FAILED)
        }
    }
}

/** Small HTTP helper with redirect handling (GitHub release assets redirect). */
object Http {

    data class Response(val code: Int, val body: String)

    fun request(
        url: String,
        method: String = "GET",
        headers: Map<String, String> = emptyMap(),
        jsonBody: String? = null
    ): Response {
        var current = URL(url)
        var redirects = 0
        while (true) {
            val conn = (current.openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 25_000
                requestMethod = method
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "CVS-Launcher/${BuildConfig.VERSION_NAME}")
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
                if (jsonBody != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
            }
            try {
                if (jsonBody != null) {
                    conn.outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
                }
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308) && redirects < 5) {
                    val location = conn.getHeaderField("Location")
                    if (!location.isNullOrBlank()) {
                        current = URL(current, location)
                        redirects++
                        continue
                    }
                }
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() } ?: ""
                return Response(code, body)
            } finally {
                conn.disconnect()
            }
        }
    }

    fun download(url: String, target: File, onProgress: (Int) -> Unit) {
        var current = URL(url)
        var redirects = 0
        while (true) {
            val conn = (current.openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 60_000
                requestMethod = "GET"
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "CVS-Launcher/${BuildConfig.VERSION_NAME}")
                setRequestProperty("Accept", "application/octet-stream")
            }
            try {
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308) && redirects < 5) {
                    val location = conn.getHeaderField("Location")
                    if (!location.isNullOrBlank()) {
                        current = URL(current, location)
                        redirects++
                        continue
                    }
                }
                if (code !in 200..299) error("HTTP $code")
                val total = conn.contentLengthLong
                var read = 0L
                conn.inputStream.use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var lastPercent = -1
                        while (true) {
                            val count = input.read(buffer)
                            if (count <= 0) break
                            output.write(buffer, 0, count)
                            read += count
                            if (total > 0) {
                                val percent = ((read * 100) / total).toInt().coerceIn(0, 100)
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    onProgress(percent)
                                }
                            }
                        }
                    }
                }
                onProgress(100)
                return
            } finally {
                conn.disconnect()
            }
        }
    }
}

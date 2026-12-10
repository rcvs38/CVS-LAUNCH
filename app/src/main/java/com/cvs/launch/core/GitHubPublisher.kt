package com.cvs.launch.core

import com.cvs.launch.BuildConfig
import com.cvs.launch.data.AppPrefs
import org.json.JSONObject
import java.io.File

/**
 * Publishes a GitHub release (tag + notes + current APK asset) with a personal
 * access token. Called from the admin panel under
 * "Yeni Güncelleme Yayınla / Neue Version veröffentlichen".
 */
object GitHubPublisher {

    data class PublishResult(val htmlUrl: String, val tag: String)

    fun publish(
        context: android.content.Context,
        repoInput: String,
        token: String,
        tag: String,
        notes: String,
        apkFile: File
    ): Result<PublishResult> = runCatching {
        require(token.isNotBlank()) { "token-required" }
        val slug = AppPrefs.repoSlug(repoInput)
        val versionTag = tag.trim().ifBlank { "v${BuildConfig.VERSION_NAME}" }
        val api = "https://api.github.com/repos/$slug"
        val headers = mapOf(
            "Accept" to "application/vnd.github+json",
            "X-GitHub-Api-Version" to "2022-11-28",
            "Authorization" to "Bearer ${token.trim()}"
        )

        var uploadUrl: String? = null
        var htmlUrl = ""
        var existingAsset = false

        val createBody = JSONObject()
            .put("tag_name", versionTag)
            .put("name", "CVS Launcher $versionTag")
            .put("body", notes.ifBlank { "CVS Launcher release $versionTag" })
            .put("draft", false)
            .put("prerelease", false)
            .toString()

        val created = Http.request("$api/releases", "POST", headers, createBody)
        val releaseJson = when (created.code) {
            201 -> JSONObject(created.body)
            422 -> {
                // Release for this tag already exists -> reuse it.
                val existing = Http.request("$api/releases/tags/$versionTag", headers = headers)
                if (existing.code !in 200..299) error("HTTP ${existing.code}")
                JSONObject(existing.body)
            }
            else -> error("HTTP ${created.code}: ${parseError(created.body)}")
        }

        uploadUrl = releaseJson.optString("upload_url")
        htmlUrl = releaseJson.optString("html_url")
        val assets = releaseJson.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                if (assets.getJSONObject(i).optString("name").endsWith(".apk", true)) {
                    existingAsset = true
                    break
                }
            }
        }

        if (!existingAsset && uploadUrl.isNotBlank()) {
            val endpoint = uploadUrl.substringBefore("{") +
                "?name=" + java.net.URLEncoder.encode("CVS-Launcher-$versionTag.apk", "UTF-8")
            val uploadHeaders = headers + mapOf(
                "Content-Type" to "application/vnd.android.package-archive"
            )
            val body = apkFile.readBytes()
            val conn = (java.net.URL(endpoint).openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 25_000
                readTimeout = 180_000
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("User-Agent", "CVS-Launcher/${BuildConfig.VERSION_NAME}")
                uploadHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
                setFixedLengthStreamingMode(body.size)
            }
            try {
                conn.outputStream.use { it.write(body) }
                val code = conn.responseCode
                if (code !in 200..299) {
                    val error = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    error("HTTP $code: ${parseError(error)}")
                }
            } finally {
                conn.disconnect()
            }
        }

        PublishResult(htmlUrl = htmlUrl, tag = versionTag)
    }

    private fun parseError(body: String): String = runCatching {
        JSONObject(body).optString("message")
    }.getOrDefault(body.take(120))

    fun currentApkFile(context: android.content.Context): File =
        File(context.applicationInfo.sourceDir)
}

package com.fbarcellos.foxlauncher.data

import com.fbarcellos.foxlauncher.BuildConfig
import com.fbarcellos.foxlauncher.data.model.ReleaseInfo
import com.fbarcellos.foxlauncher.data.model.UpdateCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * Verificador leve de atualizações via API pública de Releases do GitHub.
 * Usa apenas HttpURLConnection + org.json nativos do Android (0 KB de dependências extras).
 */
object UpdateChecker {

    private const val TIMEOUT_MS = 6000

    suspend fun checkLatestRelease(
        currentVersion: String = BuildConfig.VERSION_NAME,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val endpoint =
            "https://api.github.com/repos/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}/releases/latest"

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "FoxLauncher/$currentVersion")
            }

            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                return@withContext UpdateCheckResult.UpToDate
            }
            if (code !in 200..299) {
                return@withContext UpdateCheckResult.Error("GitHub retornou HTTP $code")
            }

            val body = BufferedReader(InputStreamReader(connection.inputStream)).use { reader ->
                reader.readText()
            }

            val json = JSONObject(body)
            val tagName = json.optString("tag_name").trim()
            if (tagName.isEmpty()) {
                return@withContext UpdateCheckResult.UpToDate
            }

            val remoteVersion = tagName.removePrefix("v").removePrefix("V")
            val title = json.optString("name").ifBlank { tagName }
            val releaseNotes = json.optString("body").trim()
            val htmlUrl = json.optString("html_url").ifBlank {
                "https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}/releases"
            }

            var apkUrl: String? = null
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url").takeIf { it.isNotBlank() }
                        break
                    }
                }
            }

            if (isNewerVersion(remote = remoteVersion, current = currentVersion)) {
                UpdateCheckResult.Available(
                    ReleaseInfo(
                        versionName = remoteVersion,
                        tagName = tagName,
                        title = title,
                        releaseNotes = releaseNotes,
                        htmlUrl = htmlUrl,
                        apkDownloadUrl = apkUrl,
                    ),
                )
            } else {
                UpdateCheckResult.UpToDate
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.localizedMessage ?: "Sem conexão com o GitHub")
        } finally {
            connection?.disconnect()
        }
    }

    internal fun isNewerVersion(remote: String, current: String): Boolean {
        val remoteParts = parseVersionParts(remote)
        val currentParts = parseVersionParts(current)
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    private fun parseVersionParts(version: String): List<Int> {
        return version
            .trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
            .split(".")
            .map { it.toIntOrNull() ?: 0 }
    }
}

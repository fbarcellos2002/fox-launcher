package com.fbarcellos.foxlauncher.data

import com.fbarcellos.foxlauncher.BuildConfig
import com.fbarcellos.foxlauncher.data.model.ReleaseInfo
import com.fbarcellos.foxlauncher.data.model.UpdateCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * Verificador leve de atualizações e histórico de versões via API pública de Releases do GitHub.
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
            connection = openGitHubConnection(endpoint, currentVersion)
            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                return@withContext UpdateCheckResult.UpToDate
            }
            if (code == HttpURLConnection.HTTP_FORBIDDEN || code == 429) {
                // Fallback sem API REST caso o IP compartilhado da operadora atinja rate-limit do GitHub
                val fallback = checkLatestViaRedirect(currentVersion)
                if (fallback != null) return@withContext fallback
            }
            if (code !in 200..299) {
                return@withContext UpdateCheckResult.Error("GitHub retornou HTTP $code")
            }

            val body = BufferedReader(InputStreamReader(connection.inputStream)).use { it.readText() }
            val release = parseReleaseJson(JSONObject(body))
                ?: return@withContext UpdateCheckResult.UpToDate

            if (isNewerVersion(remote = release.versionName, current = currentVersion)) {
                UpdateCheckResult.Available(release)
            } else {
                UpdateCheckResult.UpToDate
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.localizedMessage ?: "Sem conexão com o GitHub")
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Busca o histórico de releases publicadas sob demanda (apenas quando o usuário abre o Log de Atualizações).
     */
    suspend fun fetchReleaseHistory(
        limit: Int = 15,
        currentVersion: String = BuildConfig.VERSION_NAME,
    ): Result<List<ReleaseInfo>> = withContext(Dispatchers.IO) {
        val endpoint =
            "https://api.github.com/repos/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}/releases?per_page=$limit"

        var connection: HttpURLConnection? = null
        try {
            connection = openGitHubConnection(endpoint, currentVersion)
            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(IllegalStateException("GitHub retornou HTTP $code"))
            }

            val body = BufferedReader(InputStreamReader(connection.inputStream)).use { it.readText() }
            val array = JSONArray(body)
            val releases = buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    if (obj.optBoolean("draft", false)) continue
                    parseReleaseJson(obj)?.let(::add)
                }
            }
            Result.success(releases)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }

    private fun openGitHubConnection(endpoint: String, currentVersion: String): HttpURLConnection {
        return (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            useCaches = false
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("Cache-Control", "no-cache")
            setRequestProperty("User-Agent", "FoxLauncher/$currentVersion")
        }
    }

    private fun checkLatestViaRedirect(currentVersion: String): UpdateCheckResult? {
        val base = "https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}"
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL("$base/releases/latest").openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "HEAD"
                useCaches = false
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("User-Agent", "FoxLauncher/$currentVersion")
            }
            val location = conn.getHeaderField("Location") ?: return null
            val tagMarker = "/releases/tag/"
            val tagIdx = location.indexOf(tagMarker)
            if (tagIdx < 0) return null
            val tagName = location.substring(tagIdx + tagMarker.length).substringBefore("?").substringBefore("#").trim()
            if (tagName.isEmpty()) return null
            val remoteVersion = tagName.removePrefix("v").removePrefix("V")
            if (isNewerVersion(remote = remoteVersion, current = currentVersion)) {
                UpdateCheckResult.Available(
                    ReleaseInfo(
                        versionName = remoteVersion,
                        tagName = tagName,
                        title = "Fox Launcher $tagName",
                        releaseNotes = "Nova versão disponível nas Releases oficiais do GitHub.",
                        htmlUrl = location,
                        apkDownloadUrl = "$base/releases/download/$tagName/FoxLauncher-$tagName.apk",
                    ),
                )
            } else {
                UpdateCheckResult.UpToDate
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun parseReleaseJson(json: JSONObject): ReleaseInfo? {
        val tagName = json.optString("tag_name").trim()
        if (tagName.isEmpty()) return null

        val remoteVersion = tagName.removePrefix("v").removePrefix("V")
        val title = json.optString("name").ifBlank { tagName }
        val rawBody = json.optString("body").trim()
        val cleanNotes = rawBody.substringBefore("### Verificação").trim()
        val htmlUrl = json.optString("html_url").ifBlank {
            "https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}/releases"
        }
        val publishedDate = formatIsoDate(json.optString("published_at"))

        var apkUrl: String? = null
        var apkSize = -1L
        val assets = json.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url").takeIf { it.isNotBlank() }
                    apkSize = asset.optLong("size", -1L)
                    break
                }
            }
        }

        return ReleaseInfo(
            versionName = remoteVersion,
            tagName = tagName,
            title = title,
            releaseNotes = cleanNotes,
            htmlUrl = htmlUrl,
            apkDownloadUrl = apkUrl,
            apkSizeBytes = apkSize,
            publishedAt = publishedDate,
        )
    }

    private fun formatIsoDate(iso: String): String {
        val datePart = iso.substringBefore("T")
        val parts = datePart.split("-")
        return if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else ""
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

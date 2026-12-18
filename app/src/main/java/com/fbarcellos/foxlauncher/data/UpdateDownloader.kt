package com.fbarcellos.foxlauncher.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.fbarcellos.foxlauncher.BuildConfig
import com.fbarcellos.foxlauncher.data.model.ReleaseInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.coroutineContext

/**
 * Baixador e instalador nativo de atualizações das GitHub Releases:
 * - Segue redirects cross-domain do GitHub (github.com -> objects.githubusercontent.com).
 * - Grava em cacheDir/updates/ limpando versões antigas automaticamente.
 * - Abre o instalador oficial do Android via FileProvider (sem aba vazia no navegador).
 */
object UpdateDownloader {

    private const val UPDATES_DIR = "updates"
    private const val MAX_REDIRECTS = 6
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 20_000

    fun updatesDir(context: Context): File {
        val dir = File(context.applicationContext.cacheDir, UPDATES_DIR)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun cleanupOldApks(context: Context, keepFileName: String? = null) {
        runCatching {
            updatesDir(context).listFiles()?.forEach { file ->
                if (file.name != keepFileName) file.delete()
            }
        }
    }

    suspend fun downloadReleaseApk(
        context: Context,
        release: ReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        val urlString = release.apkDownloadUrl
            ?: return@withContext Result.failure(IllegalStateException("Nenhum APK encontrado nesta release."))

        val safeTag = release.tagName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val fileName = "FoxLauncher-$safeTag.apk"
        val dir = updatesDir(context)
        val destFile = File(dir, fileName)
        val tmpFile = File(dir, "$fileName.part")

        var connection: HttpURLConnection? = null
        try {
            cleanupOldApks(context, keepFileName = fileName)

            connection = openFollowingRedirects(urlString)
            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(IllegalStateException("Servidor retornou HTTP $code"))
            }

            val totalBytes = connection.contentLengthLong.takeIf { it > 0L } ?: release.apkSizeBytes
            var downloaded = 0L
            var lastReported = 0L
            var checkedMagic = false

            connection.inputStream.use { input ->
                FileOutputStream(tmpFile).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        if (!checkedMagic && read >= 2) {
                            // Todo APK válido é um arquivo ZIP que começa com "PK" (0x50 0x4B)
                            if (buffer[0] != 0x50.toByte() || buffer[1] != 0x4B.toByte()) {
                                throw IllegalStateException("O link não retornou um arquivo APK válido.")
                            }
                            checkedMagic = true
                        }
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (downloaded - lastReported >= 48 * 1024 || (totalBytes > 0L && downloaded >= totalBytes)) {
                            lastReported = downloaded
                            onProgress(downloaded, totalBytes)
                        }
                    }
                    output.flush()
                }
            }

            if (downloaded < 200 * 1024L || !checkedMagic) {
                tmpFile.delete()
                return@withContext Result.failure(IllegalStateException("Arquivo baixado incompleto."))
            }

            if (destFile.exists()) destFile.delete()
            if (!tmpFile.renameTo(destFile)) {
                tmpFile.copyTo(destFile, overwrite = true)
                tmpFile.delete()
            }

            onProgress(downloaded, if (totalBytes > 0L) totalBytes else downloaded)
            Result.success(destFile)
        } catch (e: CancellationException) {
            runCatching { tmpFile.delete() }
            throw e
        } catch (e: Exception) {
            runCatching { tmpFile.delete() }
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            String.format(Locale.forLanguageTag("pt-BR"), "%.1f MB", mb)
        } else {
            "${(bytes / 1024L).coerceAtLeast(1L)} KB"
        }
    }

    fun isValidCachedApk(file: File): Boolean {
        return file.exists() && file.isFile && file.length() >= 200 * 1024L
    }

    fun canInstallPackages(context: Context): Boolean {
        return runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
    }

    fun createUnknownSourcesSettingsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createInstallApkIntent(context: Context, apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            context.applicationContext,
            "${context.packageName}.fileprovider",
            apkFile,
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            clipData = ClipData.newRawUri("FoxLauncherUpdate", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private suspend fun openFollowingRedirects(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        for (hop in 0..MAX_REDIRECTS) {
            coroutineContext.ensureActive()
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                useCaches = false
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", "FoxLauncher/${BuildConfig.VERSION_NAME}")
                setRequestProperty("Accept", "application/octet-stream, */*")
            }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 ||
                code == 308
            ) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Redirecionamento inválido do GitHub.")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Muitos redirecionamentos ao baixar o APK.")
    }
}

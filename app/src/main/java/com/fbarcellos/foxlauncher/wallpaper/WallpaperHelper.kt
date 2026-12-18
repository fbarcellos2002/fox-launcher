package com.fbarcellos.foxlauncher.wallpaper

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.view.WindowManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

enum class WallpaperTarget {
    HOME,
    LOCK,
    BOTH,
}

/**
 * Gerenciador próprio de papel de parede do Fox Launcher:
 * - Aplica fotos da galeria direto na Tela Inicial, Tela de Bloqueio ou Ambas (sem abrir loja de fabricante).
 * - Gerencia cópia local segura do vídeo sem som para Live Wallpaper nativo ou camada de vídeo da Home.
 */
object WallpaperHelper {

    private const val WALLPAPER_DIR = "wallpaper"
    private const val VIDEO_FILE_NAME = "live_wallpaper.mp4"

    fun videoWallpaperFile(context: Context): File {
        val dir = File(context.applicationContext.filesDir, WALLPAPER_DIR)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, VIDEO_FILE_NAME)
    }

    fun hasSavedVideoWallpaper(context: Context): Boolean {
        val file = videoWallpaperFile(context)
        return file.exists() && file.length() > 0L
    }

    fun removeSavedVideoWallpaper(context: Context) {
        val file = videoWallpaperFile(context)
        if (file.exists()) runCatching { file.delete() }
    }

    suspend fun copyVideoWallpaper(context: Context, sourceUri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val target = videoWallpaperFile(context)
            val tmp = File(target.parentFile, "$VIDEO_FILE_NAME.tmp")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                tmp.outputStream().use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: return@withContext false

            if (!tmp.exists() || tmp.length() == 0L) {
                tmp.delete()
                return@withContext false
            }
            if (target.exists()) target.delete()
            tmp.renameTo(target)
            target.setLastModified(System.currentTimeMillis())
            true
        }.getOrDefault(false)
    }

    suspend fun loadVideoThumbnail(context: Context): Bitmap? = withContext(Dispatchers.IO) {
        val file = videoWallpaperFile(context)
        if (!file.exists() || file.length() == 0L) return@withContext null
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun loadPreviewBitmap(context: Context, uri: Uri, maxSidePx: Int = 720): Bitmap? =
        withContext(Dispatchers.IO) {
            decodeSampledRotatedBitmap(context, uri, maxSidePx, maxSidePx)
        }

    suspend fun applyImageWallpaper(
        context: Context,
        uri: Uri,
        target: WallpaperTarget,
    ): Boolean = withContext(Dispatchers.IO) {
        var decoded: Bitmap? = null
        var cropped: Bitmap? = null
        try {
            val wm = context.getSystemService(WindowManager::class.java)
            val bounds = wm?.currentWindowMetrics?.bounds
            val screenW = (bounds?.width() ?: 1080).coerceIn(480, 2160)
            val screenH = (bounds?.height() ?: 2400).coerceIn(800, 3840)

            decoded = decodeSampledRotatedBitmap(context, uri, screenW, screenH) ?: return@withContext false
            cropped = centerCropBitmap(decoded, screenW, screenH)

            val wallpaperManager = WallpaperManager.getInstance(context.applicationContext)
            val flags = when (target) {
                WallpaperTarget.HOME -> WallpaperManager.FLAG_SYSTEM
                WallpaperTarget.LOCK -> WallpaperManager.FLAG_LOCK
                WallpaperTarget.BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
            }
            wallpaperManager.setBitmap(cropped, null, true, flags)
            true
        } catch (_: Exception) {
            false
        } finally {
            if (cropped != null && cropped !== decoded) cropped.recycle()
            decoded?.recycle()
        }
    }

    fun openLiveWallpaperSetter(context: Context): Boolean {
        val component = ComponentName(context.applicationContext, FoxVideoWallpaperService::class.java)
        val direct = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component)
        }
        if (runCatching { context.startActivity(direct) }.isSuccess) return true

        val fallback = Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)
        return runCatching { context.startActivity(fallback) }.isSuccess
    }

    private fun decodeSampledRotatedBitmap(
        context: Context,
        uri: Uri,
        reqWidth: Int,
        reqHeight: Int,
    ): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        } ?: return null

        val srcW = boundsOpts.outWidth
        val srcH = boundsOpts.outHeight
        if (srcW <= 0 || srcH <= 0) return null

        var sampleSize = 1
        while ((srcW / (sampleSize * 2)) >= reqWidth && (srcH / (sampleSize * 2)) >= reqHeight) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val rotationDegrees = readExifRotation(context, uri)
        if (rotationDegrees == 0) return raw

        val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
        val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (rotated !== raw) raw.recycle()
        return rotated
    }

    private fun readExifRotation(context: Context, uri: Uri): Int {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        }.getOrDefault(0)
    }

    private fun centerCropBitmap(source: Bitmap, targetW: Int, targetH: Int): Bitmap {
        val scale = max(targetW.toFloat() / source.width, targetH.toFloat() / source.height)
        val scaledW = (source.width * scale).roundToInt().coerceAtLeast(targetW)
        val scaledH = (source.height * scale).roundToInt().coerceAtLeast(targetH)
        val scaled = Bitmap.createScaledBitmap(source, scaledW, scaledH, true)
        val cropX = ((scaledW - targetW) / 2).coerceAtLeast(0)
        val cropY = ((scaledH - targetH) / 2).coerceAtLeast(0)
        val cropped = Bitmap.createBitmap(
            scaled,
            cropX,
            cropY,
            targetW.coerceAtMost(scaled.width - cropX),
            targetH.coerceAtMost(scaled.height - cropY),
        )
        if (scaled !== source && scaled !== cropped) scaled.recycle()
        return cropped
    }
}

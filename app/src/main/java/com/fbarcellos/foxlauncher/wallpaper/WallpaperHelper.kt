package com.fbarcellos.foxlauncher.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import android.view.WindowManager
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

enum class WallpaperTarget {
    LOCK,
    HOME,
}

@Immutable
data class WallpaperCropSpec(
    val scale: Float = 1f,
    val offsetXFraction: Float = 0f,
    val offsetYFraction: Float = 0f,
)

/**
 * Gerenciador próprio de papel de parede do Fox Launcher:
 * - Recorte matemático exato (compartilhado entre preview e salvamento) com suporte a zoom e posição.
 * - Aplica direto na Tela de Bloqueio e/ou Tela Inicial sem abrir lojas de fabricantes.
 * - Mantém miniaturas compactas (~30 KB) para exibir o preview lado a lado do que já está aplicado.
 */
object WallpaperHelper {

    private const val WALLPAPER_DIR = "wallpaper"
    private const val PREVIEW_LOCK_FILE = "preview_lock.jpg"
    private const val PREVIEW_HOME_FILE = "preview_home.jpg"
    private const val LEGACY_VIDEO_FILE = "live_wallpaper.mp4"

    fun getScreenAspectRatio(context: Context): Float {
        val (w, h) = getScreenDimensions(context)
        return (w.toFloat() / h.toFloat()).coerceIn(0.35f, 0.75f)
    }

    fun cleanupLegacyFiles(context: Context) {
        val dir = File(context.applicationContext.filesDir, WALLPAPER_DIR)
        val legacy = File(dir, LEGACY_VIDEO_FILE)
        if (legacy.exists()) runCatching { legacy.delete() }
    }

    /**
     * Calcula o retângulo exato de recorte dentro do bitmap original, garantindo que o
     * preview lado a lado seja fiel ao papel de parede aplicado.
     */
    fun computeCropRect(
        srcW: Int,
        srcH: Int,
        targetAspect: Float,
        crop: WallpaperCropSpec,
    ): Rect {
        if (srcW <= 0 || srcH <= 0) return Rect(0, 0, 1, 1)
        val srcAspect = srcW.toFloat() / srcH.toFloat()

        val baseW: Float
        val baseH: Float
        if (srcAspect > targetAspect) {
            baseH = srcH.toFloat()
            baseW = baseH * targetAspect
        } else {
            baseW = srcW.toFloat()
            baseH = baseW / targetAspect
        }

        val safeScale = crop.scale.coerceIn(1f, 3f)
        val cropW = (baseW / safeScale).coerceIn(1f, srcW.toFloat())
        val cropH = (baseH / safeScale).coerceIn(1f, srcH.toFloat())

        val maxShiftX = ((srcW - cropW) / 2f).coerceAtLeast(0f)
        val maxShiftY = ((srcH - cropH) / 2f).coerceAtLeast(0f)

        val centerX = srcW / 2f - crop.offsetXFraction.coerceIn(-1f, 1f) * maxShiftX
        val centerY = srcH / 2f - crop.offsetYFraction.coerceIn(-1f, 1f) * maxShiftY

        val left = (centerX - cropW / 2f).roundToInt().coerceIn(0, (srcW - 1).coerceAtLeast(0))
        val top = (centerY - cropH / 2f).roundToInt().coerceIn(0, (srcH - 1).coerceAtLeast(0))
        val right = (left + cropW.roundToInt()).coerceIn(left + 1, srcW)
        val bottom = (top + cropH.roundToInt()).coerceIn(top + 1, srcH)
        return Rect(left, top, right, bottom)
    }

    suspend fun loadPreviewBitmap(context: Context, uri: Uri, maxSidePx: Int = 720): Bitmap? =
        withContext(Dispatchers.IO) {
            decodeSampledRotatedBitmap(context, uri, maxSidePx, maxSidePx, preferRgb565 = true)
        }

    suspend fun loadSavedPreview(context: Context, target: WallpaperTarget): Bitmap? =
        withContext(Dispatchers.IO) {
            val file = previewFile(context, target)
            if (!file.exists() || file.length() == 0L) return@withContext null
            val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
            runCatching { BitmapFactory.decodeFile(file.absolutePath, opts) }.getOrNull()
        }

    suspend fun applyWallpaper(
        context: Context,
        uri: Uri,
        target: WallpaperTarget,
        crop: WallpaperCropSpec,
    ): Boolean = withContext(Dispatchers.IO) {
        var decoded: Bitmap? = null
        var cropped: Bitmap? = null
        var scaled: Bitmap? = null
        try {
            val (screenW, screenH) = getScreenDimensions(context)
            val aspect = screenW.toFloat() / screenH.toFloat()

            // Decodifica com margem de resolução para manter nitidez mesmo com zoom de até 3x
            val decodeMaxW = (screenW * crop.scale.coerceIn(1f, 2f)).roundToInt().coerceAtMost(2400)
            val decodeMaxH = (screenH * crop.scale.coerceIn(1f, 2f)).roundToInt().coerceAtMost(3840)

            decoded = decodeSampledRotatedBitmap(context, uri, decodeMaxW, decodeMaxH)
                ?: return@withContext false

            val rect = computeCropRect(decoded.width, decoded.height, aspect, crop)
            cropped = Bitmap.createBitmap(decoded, rect.left, rect.top, rect.width(), rect.height())
            scaled = if (cropped.width != screenW || cropped.height != screenH) {
                Bitmap.createScaledBitmap(cropped, screenW, screenH, true)
            } else {
                cropped
            }

            val flag = when (target) {
                WallpaperTarget.LOCK -> WallpaperManager.FLAG_LOCK
                WallpaperTarget.HOME -> WallpaperManager.FLAG_SYSTEM
            }
            WallpaperManager.getInstance(context.applicationContext)
                .setBitmap(scaled, null, true, flag)

            saveCompactPreview(context, target, scaled)
            true
        } catch (_: Exception) {
            false
        } finally {
            if (scaled != null && scaled !== cropped && scaled !== decoded) scaled.recycle()
            if (cropped != null && cropped !== decoded) cropped.recycle()
            decoded?.recycle()
        }
    }

    private fun getScreenDimensions(context: Context): Pair<Int, Int> {
        val wm = context.getSystemService(WindowManager::class.java)
        val bounds = wm?.currentWindowMetrics?.bounds
        val rawW = bounds?.width() ?: 1080
        val rawH = bounds?.height() ?: 2400
        // Sempre usa a proporção vertical nativa do aparelho para manter fidelidade mesmo se aberto em paisagem
        val portraitW = minOf(rawW, rawH).coerceIn(480, 2160)
        val portraitH = maxOf(rawW, rawH).coerceIn(800, 3840)
        return portraitW to portraitH
    }

    private fun previewFile(context: Context, target: WallpaperTarget): File {
        val dir = File(context.applicationContext.filesDir, WALLPAPER_DIR)
        if (!dir.exists()) dir.mkdirs()
        val name = if (target == WallpaperTarget.LOCK) PREVIEW_LOCK_FILE else PREVIEW_HOME_FILE
        return File(dir, name)
    }

    private fun saveCompactPreview(context: Context, target: WallpaperTarget, source: Bitmap) {
        runCatching {
            val thumbW = 360
            val thumbH = (thumbW * (source.height.toFloat() / source.width.toFloat()))
                .roundToInt()
                .coerceIn(480, 900)
            val thumb = Bitmap.createScaledBitmap(source, thumbW, thumbH, true)
            try {
                FileOutputStream(previewFile(context, target)).use { out ->
                    thumb.compress(Bitmap.CompressFormat.JPEG, 82, out)
                }
            } finally {
                if (thumb !== source) thumb.recycle()
            }
        }
    }

    private fun decodeSampledRotatedBitmap(
        context: Context,
        uri: Uri,
        reqWidth: Int,
        reqHeight: Int,
        preferRgb565: Boolean = false,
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
            inPreferredConfig = if (preferRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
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
}

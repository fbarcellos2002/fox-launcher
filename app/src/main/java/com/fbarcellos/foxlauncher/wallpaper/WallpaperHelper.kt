package com.fbarcellos.foxlauncher.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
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
import kotlin.math.max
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
 * - Copia a foto escolhida 1 única vez para rascunho local (evita revogação de URI em galerias MIUI/HyperOS).
 * - Decodifica via ImageDecoder nativo (suporta JPEG, PNG, WebP, HEIC/HEIF e rotação EXIF automática).
 * - Recorte matemático exato compartilhado entre preview lado a lado e aplicação no WallpaperManager.
 */
object WallpaperHelper {

    private const val WALLPAPER_DIR = "wallpaper"
    private const val PREVIEW_LOCK_FILE = "preview_lock.jpg"
    private const val PREVIEW_HOME_FILE = "preview_home.jpg"
    private const val DRAFT_LOCK_FILE = "draft_lock.img"
    private const val DRAFT_HOME_FILE = "draft_home.img"
    private const val LEGACY_VIDEO_FILE = "live_wallpaper.mp4"

    fun getScreenAspectRatio(context: Context): Float {
        val (w, h) = getScreenDimensions(context)
        return (w.toFloat() / h.toFloat()).coerceIn(0.35f, 0.75f)
    }

    fun cleanupLegacyAndDrafts(context: Context) {
        val dir = wallpaperDir(context)
        listOf(LEGACY_VIDEO_FILE, DRAFT_LOCK_FILE, DRAFT_HOME_FILE).forEach { name ->
            val file = File(dir, name)
            if (file.exists()) runCatching { file.delete() }
        }
    }

    fun draftFile(context: Context, target: WallpaperTarget): File {
        val name = if (target == WallpaperTarget.LOCK) DRAFT_LOCK_FILE else DRAFT_HOME_FILE
        return File(wallpaperDir(context), name)
    }

    fun clearDraft(context: Context, target: WallpaperTarget) {
        val f = draftFile(context, target)
        if (f.exists()) runCatching { f.delete() }
    }

    suspend fun copyUriToDraft(
        context: Context,
        uri: Uri,
        target: WallpaperTarget,
    ): File? = withContext(Dispatchers.IO) {
        runCatching {
            val dest = draftFile(context, target)
            val tmp = File(dest.parentFile, "${dest.name}.tmp")
            val copiedBytes = context.contentResolver.openInputStream(uri)?.use { input ->
                tmp.outputStream().use { output -> input.copyTo(output, bufferSize = 64 * 1024) }
            } ?: 0L

            if (copiedBytes <= 0L || !tmp.exists()) {
                tmp.delete()
                return@withContext null
            }
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            dest
        }.getOrNull()
    }

    suspend fun copyDraftToOther(
        context: Context,
        from: WallpaperTarget,
    ): File? = withContext(Dispatchers.IO) {
        runCatching {
            val src = draftFile(context, from)
            if (!src.exists() || src.length() == 0L) return@withContext null
            val to = if (from == WallpaperTarget.LOCK) WallpaperTarget.HOME else WallpaperTarget.LOCK
            val dest = draftFile(context, to)
            src.copyTo(dest, overwrite = true)
            dest
        }.getOrNull()
    }

    /**
     * Calcula o retângulo exato de recorte dentro do bitmap original, garantindo que o
     * preview lado a lado seja 100% fiel ao papel de parede aplicado.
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

    suspend fun loadDraftPreview(file: File, maxSidePx: Int = 800): Bitmap? =
        withContext(Dispatchers.IO) {
            if (!file.exists() || file.length() == 0L) return@withContext null
            decodeSoftwareBitmapFromFile(file, maxSidePx, maxSidePx)
        }

    suspend fun loadSavedPreview(context: Context, target: WallpaperTarget): Bitmap? =
        withContext(Dispatchers.IO) {
            val file = previewFile(context, target)
            if (!file.exists() || file.length() == 0L) return@withContext null
            runCatching {
                BitmapFactory.decodeFile(
                    file.absolutePath,
                    BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 },
                )
            }.getOrNull()
        }

    suspend fun applyWallpaperFromFile(
        context: Context,
        file: File,
        target: WallpaperTarget,
        crop: WallpaperCropSpec,
    ): Boolean = withContext(Dispatchers.IO) {
        if (!file.exists() || file.length() == 0L) return@withContext false
        var decoded: Bitmap? = null
        var cropped: Bitmap? = null
        var scaled: Bitmap? = null
        try {
            val (screenW, screenH) = getScreenDimensions(context)
            val aspect = screenW.toFloat() / screenH.toFloat()

            val decodeMaxW = (screenW * crop.scale.coerceIn(1f, 2f)).roundToInt().coerceAtMost(2400)
            val decodeMaxH = (screenH * crop.scale.coerceIn(1f, 2f)).roundToInt().coerceAtMost(3840)

            decoded = decodeSoftwareBitmapFromFile(file, decodeMaxW, decodeMaxH)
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

    private fun decodeSoftwareBitmapFromFile(
        file: File,
        maxWidth: Int,
        maxHeight: Int,
    ): Bitmap? {
        // 1) ImageDecoder nativo (Android 12+): suporta JPEG, PNG, WebP, HEIC/HEIF e EXIF automático!
        val viaDecoder = runCatching {
            val source = ImageDecoder.createSource(file)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
                val srcW = info.size.width.coerceAtLeast(1)
                val srcH = info.size.height.coerceAtLeast(1)
                val scale = max(srcW.toFloat() / maxWidth, srcH.toFloat() / maxHeight)
                if (scale > 1f) {
                    val dstW = (srcW / scale).roundToInt().coerceAtLeast(1)
                    val dstH = (srcH / scale).roundToInt().coerceAtLeast(1)
                    decoder.setTargetSize(dstW, dstH)
                }
            }
        }.getOrNull()

        if (viaDecoder != null) return viaDecoder

        // 2) Fallback seguro via BitmapFactory + ExifInterface
        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
            val srcW = boundsOpts.outWidth
            val srcH = boundsOpts.outHeight
            if (srcW <= 0 || srcH <= 0) return@runCatching null

            var sample = 1
            while ((srcW / (sample * 2)) >= maxWidth && (srcH / (sample * 2)) >= maxHeight) {
                sample *= 2
            }
            val raw = BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                },
            ) ?: return@runCatching null

            val rotation = readExifRotation(file)
            if (rotation == 0) return@runCatching raw
            val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
            val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
            if (rotated !== raw) raw.recycle()
            rotated
        }.getOrNull()
    }

    private fun readExifRotation(file: File): Int {
        return runCatching {
            val exif = ExifInterface(file.absolutePath)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        }.getOrDefault(0)
    }

    private fun wallpaperDir(context: Context): File {
        val dir = File(context.applicationContext.filesDir, WALLPAPER_DIR)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun getScreenDimensions(context: Context): Pair<Int, Int> {
        val wm = context.getSystemService(WindowManager::class.java)
        val bounds = wm?.currentWindowMetrics?.bounds
        val rawW = bounds?.width() ?: 1080
        val rawH = bounds?.height() ?: 2400
        val portraitW = minOf(rawW, rawH).coerceIn(480, 2160)
        val portraitH = maxOf(rawW, rawH).coerceIn(800, 3840)
        return portraitW to portraitH
    }

    private fun previewFile(context: Context, target: WallpaperTarget): File {
        val name = if (target == WallpaperTarget.LOCK) PREVIEW_LOCK_FILE else PREVIEW_HOME_FILE
        return File(wallpaperDir(context), name)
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
                    thumb.compress(Bitmap.CompressFormat.JPEG, 84, out)
                }
            } finally {
                if (thumb !== source) thumb.recycle()
            }
        }
    }
}

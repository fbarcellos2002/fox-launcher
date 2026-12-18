package com.fbarcellos.foxlauncher.data

import android.content.ComponentCallbacks2
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Cache LRU compacto de ícones em memória com suporte a:
 * - Icon Packs externos da Play Store
 * - Ícones Temáticos Material You (camada monochrome no Android 13+ com fallback tonalizado)
 * Limite rígido de até 10 MB e liberação automática em onTrimMemory.
 */
class IconMemoryCache(
    context: Context,
    private val iconPackManager: IconPackManager,
) {

    private val appContext = context.applicationContext
    private val packageManager = appContext.packageManager

    private val maxCacheKb: Int = run {
        val maxHeapKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        minOf(maxHeapKb / 16, 10 * 1024).coerceAtLeast(2 * 1024)
    }

    private data class CachedIcon(
        val imageBitmap: ImageBitmap,
        val sizeKb: Int,
    )

    private val cache = object : LruCache<String, CachedIcon>(maxCacheKb) {
        override fun sizeOf(key: String, value: CachedIcon): Int = value.sizeKb
    }

    private fun cacheKey(
        componentKey: String,
        themed: Boolean,
        bgArgb: Int,
        fgArgb: Int,
        packVersion: Int,
    ): String {
        if (!themed && packVersion == 0) return componentKey
        return if (themed) {
            "t:$packVersion:$bgArgb:$fgArgb:$componentKey"
        } else {
            "n:$packVersion:$componentKey"
        }
    }

    fun getCached(
        componentKey: String,
        themed: Boolean = false,
        bgArgb: Int = 0,
        fgArgb: Int = 0,
        packVersion: Int = 0,
    ): ImageBitmap? {
        return cache.get(cacheKey(componentKey, themed, bgArgb, fgArgb, packVersion))?.imageBitmap
    }

    suspend fun loadIcon(
        componentKey: String,
        packageName: String,
        activityName: String,
        themed: Boolean = false,
        bgArgb: Int = 0,
        fgArgb: Int = 0,
        packVersion: Int = 0,
    ): ImageBitmap? {
        val key = cacheKey(componentKey, themed, bgArgb, fgArgb, packVersion)
        cache.get(key)?.let { return it.imageBitmap }

        return withContext(Dispatchers.IO) {
            cache.get(key)?.let { return@withContext it.imageBitmap }

            val packDrawable = iconPackManager.loadIconForComponent(packageName, activityName)
            val baseDrawable = packDrawable ?: runCatching {
                packageManager.getActivityIcon(ComponentName(packageName, activityName))
            }.getOrElse {
                runCatching { packageManager.getApplicationIcon(packageName) }.getOrNull()
            } ?: return@withContext null

            val bitmap = if (themed && packDrawable == null) {
                renderThemedBitmap(baseDrawable, ICON_SIZE_PX, bgArgb, fgArgb)
            } else {
                drawableToBoundedBitmap(baseDrawable, ICON_SIZE_PX)
            }

            val imageBitmap = bitmap.asImageBitmap()
            val sizeKb = (bitmap.allocationByteCount / 1024).coerceAtLeast(1)
            cache.put(key, CachedIcon(imageBitmap, sizeKb))
            imageBitmap
        }
    }

    fun invalidatePackage(packageName: String) {
        if (cache.size() == 0) return
        val prefix = "$packageName/"
        val snapshot = cache.snapshot()
        for (key in snapshot.keys) {
            if (key.startsWith(prefix) || key.contains(prefix)) {
                cache.remove(key)
            }
        }
    }

    @Suppress("DEPRECATION")
    fun onTrimMemory(level: Int) {
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE -> cache.evictAll()
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
                level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> {
                cache.trimToSize(cache.size() / 2)
            }
        }
    }

    fun clear() {
        cache.evictAll()
    }

    private fun renderThemedBitmap(
        drawable: Drawable,
        targetPx: Int,
        bgArgb: Int,
        fgArgb: Int,
    ): Bitmap {
        val out = Bitmap.createBitmap(targetPx, targetPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(bgArgb)

        // Android 13+: usa a camada monochrome oficial do AdaptiveIconDrawable quando disponível
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && drawable is AdaptiveIconDrawable) {
            val mono = drawable.monochrome?.constantState?.newDrawable()?.mutate()
            if (mono != null) {
                val inset = (-targetPx * 0.22f).toInt()
                mono.setBounds(inset, inset, targetPx - inset, targetPx - inset)
                mono.colorFilter = PorterDuffColorFilter(fgArgb, PorterDuff.Mode.SRC_IN)
                mono.draw(canvas)
                return out
            }
        }

        // Fallback elegante: dessatura e tonaliza o ícone sobre o fundo Material You
        val raw = drawableToBoundedBitmap(drawable, (targetPx * 0.66f).toInt())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val satMatrix = ColorMatrix().apply { setSaturation(0f) }
        val r = ((fgArgb shr 16) and 0xFF) / 255f
        val g = ((fgArgb shr 8) and 0xFF) / 255f
        val b = (fgArgb and 0xFF) / 255f
        val tintMatrix = ColorMatrix(
            floatArrayOf(
                r * 0.85f, 0f, 0f, 0f, r * 38f,
                0f, g * 0.85f, 0f, 0f, g * 38f,
                0f, 0f, b * 0.85f, 0f, b * 38f,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        satMatrix.postConcat(tintMatrix)
        paint.colorFilter = ColorMatrixColorFilter(satMatrix)

        val offset = (targetPx - raw.width) / 2f
        canvas.drawBitmap(raw, offset, offset, paint)
        raw.recycle()
        return out
    }

    private fun drawableToBoundedBitmap(drawable: Drawable, targetPx: Int): Bitmap {
        if (drawable is AdaptiveIconDrawable) {
            val bitmap = Bitmap.createBitmap(targetPx, targetPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            // Desenha background + foreground sem a máscara circular padrão do sistema,
            // preenchendo 100% do quadrado para nosso recorte com bordas arredondadas.
            val inset = -(targetPx * 0.25f).toInt()
            val right = targetPx - inset
            val bottom = targetPx - inset

            drawable.background?.constantState?.newDrawable()?.mutate()?.let { bg ->
                bg.setBounds(inset, inset, right, bottom)
                bg.draw(canvas)
            }
            drawable.foreground?.constantState?.newDrawable()?.mutate()?.let { fg ->
                fg.setBounds(inset, inset, right, bottom)
                fg.draw(canvas)
            }
            return bitmap
        }

        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            if (src.width <= targetPx && src.height <= targetPx) {
                return src.copy(Bitmap.Config.ARGB_8888, false)
            }
            return Bitmap.createScaledBitmap(src, targetPx, targetPx, true)
        }

        val bitmap = Bitmap.createBitmap(targetPx, targetPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, targetPx, targetPx)
        drawable.draw(canvas)
        return bitmap
    }

    companion object {
        private const val ICON_SIZE_PX = 128
    }
}

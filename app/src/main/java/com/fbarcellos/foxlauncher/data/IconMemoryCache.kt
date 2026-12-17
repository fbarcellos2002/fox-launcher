package com.fbarcellos.foxlauncher.data

import android.content.ComponentCallbacks2
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Cache LRU compacto de ícones em memória.
 * Redimensiona cada ícone para 128x128px (~64 KB) e respeita um teto máximo de 10 MB,
 * liberando memória automaticamente quando o sistema precisa de RAM para outros apps.
 */
class IconMemoryCache(context: Context) {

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

    fun getCached(componentKey: String): ImageBitmap? = cache.get(componentKey)?.imageBitmap

    suspend fun loadIcon(
        componentKey: String,
        packageName: String,
        activityName: String,
    ): ImageBitmap? {
        cache.get(componentKey)?.let { return it.imageBitmap }

        return withContext(Dispatchers.IO) {
            cache.get(componentKey)?.let { return@withContext it.imageBitmap }

            val drawable = runCatching {
                packageManager.getActivityIcon(ComponentName(packageName, activityName))
            }.getOrElse {
                runCatching { packageManager.getApplicationIcon(packageName) }.getOrNull()
            } ?: return@withContext null

            val bitmap = drawableToBoundedBitmap(drawable, ICON_SIZE_PX)
            val imageBitmap = bitmap.asImageBitmap()
            val sizeKb = (bitmap.allocationByteCount / 1024).coerceAtLeast(1)
            cache.put(componentKey, CachedIcon(imageBitmap, sizeKb))
            imageBitmap
        }
    }

    fun invalidatePackage(packageName: String) {
        val snapshot = cache.snapshot()
        for (key in snapshot.keys) {
            if (key.startsWith("$packageName/")) {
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

    private fun drawableToBoundedBitmap(drawable: Drawable, targetPx: Int): Bitmap {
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

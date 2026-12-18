package com.fbarcellos.foxlauncher.data

import android.content.ComponentCallbacks2
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import com.fbarcellos.foxlauncher.data.model.AppInfo

/**
 * Cache LRU compacto de ícones em memória com suporte a Icon Packs externos da Play Store.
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
        minOf(maxHeapKb / 16, 12 * 1024).coerceAtLeast(3 * 1024)
    }

    private data class CachedIcon(
        val imageBitmap: ImageBitmap,
        val sizeKb: Int,
    )

    private val cache = object : LruCache<String, CachedIcon>(maxCacheKb) {
        override fun sizeOf(key: String, value: CachedIcon): Int = value.sizeKb
    }

    private fun cacheKey(componentKey: String, packVersion: Int): String {
        return if (packVersion == 0) componentKey else "p$packVersion:$componentKey"
    }

    fun getCached(componentKey: String, packVersion: Int = 0): ImageBitmap? {
        return cache.get(cacheKey(componentKey, packVersion))?.imageBitmap
    }

    suspend fun loadIcon(
        componentKey: String,
        packageName: String,
        activityName: String,
        packVersion: Int = 0,
    ): ImageBitmap? {
        val key = cacheKey(componentKey, packVersion)
        cache.get(key)?.let { return it.imageBitmap }

        return withContext(Dispatchers.IO) {
            cache.get(key)?.let { return@withContext it.imageBitmap }

            val baseDrawable = iconPackManager.loadIconForComponent(packageName, activityName)
                ?: runCatching {
                    packageManager.getActivityIcon(ComponentName(packageName, activityName))
                }.getOrElse {
                    runCatching { packageManager.getApplicationIcon(packageName) }.getOrNull()
                }
                ?: return@withContext null

            val bitmap = drawableToBoundedBitmap(baseDrawable, ICON_SIZE_PX)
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

    /**
     * Pré-aquece os ícones mais visíveis (Home, Dock e topo da Gaveta) em background,
     * evitando que apareçam letras cinzas ao abrir a gaveta ou voltar da limpeza de RAM.
     */
    suspend fun prewarm(apps: List<AppInfo>, packVersion: Int = 0) = withContext(Dispatchers.IO) {
        for (app in apps) {
            if (getCached(app.componentKey, packVersion) == null) {
                loadIcon(
                    componentKey = app.componentKey,
                    packageName = app.packageName,
                    activityName = app.activityName,
                    packVersion = packVersion,
                )
                yield()
            }
        }
    }

    @Suppress("DEPRECATION")
    fun onTrimMemory(level: Int) {
        // Preserva os ícones da Home/Dock quando o usuário limpa memória do celular!
        // Só reduz metade do cache sob pressão crítica extrema.
        if (level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE) {
            cache.trimToSize(cache.size() / 2)
        }
    }

    fun clear() {
        cache.evictAll()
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

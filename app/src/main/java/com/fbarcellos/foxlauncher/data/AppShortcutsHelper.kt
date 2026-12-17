package com.fbarcellos.foxlauncher.data

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Process
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class AppShortcutItem(
    val id: String,
    val label: String,
    val icon: ImageBitmap?,
    val shortcutInfo: ShortcutInfo,
)

class AppShortcutsHelper(context: Context) {

    private val appContext = context.applicationContext
    private val launcherApps = appContext.getSystemService(LauncherApps::class.java)
    private val densityDpi = appContext.resources.displayMetrics.densityDpi

    fun hasHostPermission(): Boolean {
        return runCatching { launcherApps?.hasShortcutHostPermission() == true }.getOrDefault(false)
    }

    suspend fun loadShortcuts(packageName: String, maxCount: Int = 4): List<AppShortcutItem> =
        withContext(Dispatchers.IO) {
            val service = launcherApps ?: return@withContext emptyList()
            if (!runCatching { service.hasShortcutHostPermission() }.getOrDefault(false)) {
                return@withContext emptyList()
            }

            val query = LauncherApps.ShortcutQuery().apply {
                setPackage(packageName)
                setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED,
                )
            }

            val raw = runCatching {
                service.getShortcuts(query, Process.myUserHandle()).orEmpty()
            }.getOrDefault(emptyList())

            raw.filter { it.isEnabled }
                .sortedWith(compareBy<ShortcutInfo>({ !it.isDeclaredInManifest }, { it.rank }))
                .take(maxCount)
                .map { info ->
                    val label = (info.shortLabel ?: info.longLabel)?.toString()?.trim()
                        ?.takeIf { it.isNotEmpty() } ?: info.id
                    val drawable = runCatching {
                        service.getShortcutIconDrawable(info, densityDpi)
                    }.getOrNull()
                    AppShortcutItem(
                        id = info.id,
                        label = label,
                        icon = drawable?.toCompactImageBitmap(72),
                        shortcutInfo = info,
                    )
                }
        }

    fun launchShortcut(info: ShortcutInfo): Boolean {
        val service = launcherApps ?: return false
        return runCatching {
            service.startShortcut(info, null, null)
            true
        }.getOrDefault(false)
    }

    private fun Drawable.toCompactImageBitmap(sizePx: Int): ImageBitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        setBounds(0, 0, sizePx, sizePx)
        draw(canvas)
        return bitmap.asImageBitmap()
    }
}

package com.fbarcellos.foxlauncher.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.Xml
import androidx.compose.runtime.Immutable
import androidx.core.content.res.ResourcesCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.text.Collator
import java.util.Locale

@Immutable
data class IconPackInfo(
    val packageName: String,
    val label: String,
)

/**
 * Carregador leve de Icon Packs padrão da Play Store (ADW / Nova / Apex / Go)
 * via parsing direto de appfilter.xml sem dependências externas.
 */
class IconPackManager(context: Context) {

    private val appContext = context.applicationContext
    private val packageManager = appContext.packageManager

    @Volatile
    private var activePackPackage: String? = null

    @Volatile
    private var activeResources: Resources? = null

    @Volatile
    private var componentToDrawable: Map<String, String> = emptyMap()

    @Volatile
    private var packageFallbackToDrawable: Map<String, String> = emptyMap()

    suspend fun getInstalledIconPacks(): List<IconPackInfo> = withContext(Dispatchers.IO) {
        val actions = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.gau.go.launcherex.theme",
        )
        val found = LinkedHashMap<String, IconPackInfo>()

        for (action in actions) {
            val intent = Intent(action)
            val list = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    packageManager.queryIntentActivities(
                        intent,
                        PackageManager.ResolveInfoFlags.of(0L),
                    )
                } else {
                    @Suppress("DEPRECATION")
                    packageManager.queryIntentActivities(intent, 0)
                }
            }.getOrDefault(emptyList())

            for (ri in list) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (pkg == appContext.packageName || found.containsKey(pkg)) continue
                val label = runCatching {
                    val appInfo = packageManager.getApplicationInfo(pkg, 0)
                    packageManager.getApplicationLabel(appInfo).toString()
                }.getOrDefault(pkg)
                found[pkg] = IconPackInfo(packageName = pkg, label = label)
            }
        }

        val collator = Collator.getInstance(Locale.forLanguageTag("pt-BR"))
        found.values.sortedWith { a, b -> collator.compare(a.label, b.label) }
    }

    suspend fun setActivePack(packPackageName: String?): Boolean = withContext(Dispatchers.IO) {
        val normalized = packPackageName?.takeIf { it.isNotBlank() }
        if (normalized == activePackPackage) return@withContext false

        if (normalized == null) {
            activePackPackage = null
            activeResources = null
            componentToDrawable = emptyMap()
            packageFallbackToDrawable = emptyMap()
            return@withContext true
        }

        val resources = runCatching {
            packageManager.getResourcesForApplication(normalized)
        }.getOrNull()

        if (resources == null) {
            activePackPackage = null
            activeResources = null
            componentToDrawable = emptyMap()
            packageFallbackToDrawable = emptyMap()
            return@withContext true
        }

        val compMap = HashMap<String, String>(512)
        val pkgMap = HashMap<String, String>(512)
        parseAppFilter(resources, normalized, compMap, pkgMap)

        activePackPackage = normalized
        activeResources = resources
        componentToDrawable = compMap
        packageFallbackToDrawable = pkgMap
        true
    }

    @SuppressLint("DiscouragedApi")
    fun loadIconForComponent(packageName: String, activityName: String): Drawable? {
        val pkg = activePackPackage ?: return null
        val resources = activeResources ?: return null

        val exactKey = "$packageName/$activityName"
        val drawableName = componentToDrawable[exactKey]
            ?: packageFallbackToDrawable[packageName]
            ?: return null

        val resId = resources.getIdentifier(drawableName, "drawable", pkg)
        if (resId == 0) return null

        return runCatching {
            ResourcesCompat.getDrawable(resources, resId, null)
        }.getOrNull()
    }

    @SuppressLint("DiscouragedApi")
    private fun parseAppFilter(
        resources: Resources,
        packPkg: String,
        compMap: MutableMap<String, String>,
        pkgMap: MutableMap<String, String>,
    ) {
        val xmlResId = resources.getIdentifier("appfilter", "xml", packPkg)
        if (xmlResId != 0) {
            runCatching {
                resources.getXml(xmlResId).use { parser ->
                    readParser(parser, compMap, pkgMap)
                }
            }
            if (compMap.isNotEmpty()) return
        }

        runCatching {
            resources.assets.open("appfilter.xml").use { stream ->
                val parser = Xml.newPullParser()
                parser.setInput(stream, "UTF-8")
                readParser(parser, compMap, pkgMap)
            }
        }
    }

    private fun readParser(
        parser: XmlPullParser,
        compMap: MutableMap<String, String>,
        pkgMap: MutableMap<String, String>,
    ) {
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG && parser.name == "item") {
                val component = parser.getAttributeValue(null, "component")
                val drawable = parser.getAttributeValue(null, "drawable")
                if (!component.isNullOrBlank() && !drawable.isNullOrBlank()) {
                    // Formato padrão: ComponentInfo{com.pkg/com.pkg.Activity}
                    val cleaned = component
                        .removePrefix("ComponentInfo{")
                        .removeSuffix("}")
                    val slashIndex = cleaned.indexOf('/')
                    if (slashIndex > 0) {
                        val pkg = cleaned.substring(0, slashIndex)
                        val rawAct = cleaned.substring(slashIndex + 1)
                        val fullAct = if (rawAct.startsWith(".")) "$pkg$rawAct" else rawAct
                        compMap["$pkg/$fullAct"] = drawable
                        if (!pkgMap.containsKey(pkg)) {
                            pkgMap[pkg] = drawable
                        }
                    }
                }
            }
            eventType = parser.next()
        }
    }
}

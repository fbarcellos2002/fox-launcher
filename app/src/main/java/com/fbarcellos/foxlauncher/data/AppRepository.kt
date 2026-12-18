package com.fbarcellos.foxlauncher.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.fbarcellos.foxlauncher.data.model.AppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale

data class PackageChangeEvent(
    val refreshIconPacks: Boolean,
)

class AppRepository(
    context: Context,
    private val iconCache: IconMemoryCache,
) {
    private val appContext = context.applicationContext
    private val packageManager = appContext.packageManager
    private val selfPackageName = appContext.packageName
    private val ptBrCollator = Collator.getInstance(Locale.forLanguageTag("pt-BR")).apply {
        strength = Collator.PRIMARY
    }

    suspend fun loadInstalledApps(): List<AppInfo> = withContext(Dispatchers.IO) {
        val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolved: List<ResolveInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                launcherIntent,
                PackageManager.ResolveInfoFlags.of(0L),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(launcherIntent, 0)
        }

        val seenKeys = HashSet<String>(resolved.size)
        val apps = ArrayList<AppInfo>(resolved.size)

        for (info in resolved) {
            val activityInfo = info.activityInfo ?: continue
            val pkg = activityInfo.packageName ?: continue
            val act = activityInfo.name ?: continue
            if (pkg == selfPackageName) continue

            val key = "$pkg/$act"
            if (!seenKeys.add(key)) continue

            val label = info.loadLabel(packageManager)?.toString()?.trim()
                ?.takeIf { it.isNotEmpty() } ?: pkg

            apps.add(
                AppInfo(
                    label = label,
                    packageName = pkg,
                    activityName = act,
                ),
            )
        }

        apps.sortWith { a, b -> ptBrCollator.compare(a.label, b.label) }
        apps
    }

    /**
     * Detecta até 4 apps essenciais (Telefone, Mensagens, Navegador, Câmera)
     * para montar o Dock padrão na primeira abertura do Fox Launcher.
     */
    fun suggestDefaultDock(installedApps: List<AppInfo>): List<String> {
        val byPackage = installedApps.associateBy { it.packageName }
        val result = LinkedHashSet<String>()

        val candidateIntents = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")),
            Intent(MediaStore.ACTION_IMAGE_CAPTURE),
        )

        for (intent in candidateIntents) {
            val pkg = resolveDefaultPackage(intent)
            if (pkg != null) {
                byPackage[pkg]?.let { result.add(it.componentKey) }
            }
        }

        if (result.size < 4) {
            val fallbackKeywords = listOf("dialer", "phone", "messaging", "whatsapp", "chrome", "browser", "camera")
            for (keyword in fallbackKeywords) {
                if (result.size >= 4) break
                installedApps.firstOrNull {
                    it.packageName.contains(keyword, ignoreCase = true) &&
                        !result.contains(it.componentKey)
                }?.let { result.add(it.componentKey) }
            }
        }

        if (result.size < 4) {
            for (app in installedApps) {
                if (result.size >= 4) break
                result.add(app.componentKey)
            }
        }

        return result.take(4)
    }

    private fun resolveDefaultPackage(intent: Intent): String? {
        val resolved = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.resolveActivity(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }
        }.getOrNull()
        val pkg = resolved?.activityInfo?.packageName ?: return null
        if (pkg == "android" || pkg == selfPackageName) return null
        return pkg
    }

    fun observePackageChanges(): Flow<PackageChangeEvent> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val action = intent?.action ?: return
                val changedPkg = intent.data?.schemeSpecificPart

                // No HyperOS/MIUI e One UI, serviços do sistema (Play Services, Security, Game Turbo)
                // disparam ACTION_PACKAGE_CHANGED apenas para componentes internos que não alteram
                // os ícones do launcher. Ignorar esses eventos elimina engasgos aleatórios em 2º plano.
                if (action == Intent.ACTION_PACKAGE_CHANGED) {
                    val changedComponents = intent.getStringArrayExtra(Intent.EXTRA_CHANGED_COMPONENT_NAME_LIST)
                    if (changedComponents != null && changedComponents.none { it == changedPkg }) {
                        return
                    }
                }

                if (!changedPkg.isNullOrBlank()) {
                    iconCache.invalidatePackage(changedPkg)
                }
                val isInstallOrRemove = action == Intent.ACTION_PACKAGE_ADDED ||
                    action == Intent.ACTION_PACKAGE_REMOVED ||
                    action == Intent.ACTION_PACKAGE_REPLACED
                trySend(PackageChangeEvent(refreshIconPacks = isInstallOrRemove))
            }
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }

        ContextCompat.registerReceiver(
            appContext,
            receiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED,
        )

        awaitClose {
            runCatching { appContext.unregisterReceiver(receiver) }
        }
    }
}

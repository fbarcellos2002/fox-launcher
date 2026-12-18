package com.fbarcellos.foxlauncher.system

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.view.WindowManager
import androidx.compose.runtime.Immutable
import com.fbarcellos.foxlauncher.data.model.CompatibilityProfile

enum class RomFamily {
    HYPEROS_MIUI,
    ONE_UI,
    COLOROS_OXYGENOS,
    FUNTOUCH_ORIGINOS,
    STANDARD_AOSP,
}

@Immutable
data class DeviceEnvironment(
    val romFamily: RomFamily,
    val detectedLabel: String,
    val isLowRamDevice: Boolean,
    val supportsCrossWindowBlur: Boolean,
)

@Immutable
data class CompatibilityPolicy(
    val environment: DeviceEnvironment,
    val useCrossWindowBlur: Boolean,
    val useHomeGpuBlur: Boolean,
    val useSoftRefreshRateOnly: Boolean,
)

/**
 * Camada de compatibilidade universal para diferentes sistemas Android
 * (Xiaomi HyperOS/MIUI, Samsung One UI, Oppo/Realme/OnePlus ColorOS/OxygenOS,
 * Vivo FuntouchOS/OriginOS, Pixel/Motorola/Nothing/AOSP).
 *
 * Evita conflitos conhecidos de SurfaceFlinger (FLAG_BLUR_BEHIND / cross-window blur),
 * handshakes agressivos de displayModeId em telas LTPO/120Hz dinâmicas e sobrecarga
 * de GPU em dispositivos com menos memória.
 */
object SystemCompatibility {

    @Volatile
    private var cachedRomInfo: Pair<RomFamily, String>? = null

    fun inspectDevice(context: Context): DeviceEnvironment {
        val (family, label) = detectRomFamily()
        val am = context.getSystemService(ActivityManager::class.java)
        val isLowRam = am?.isLowRamDevice == true
        val wm = context.getSystemService(WindowManager::class.java)
        val crossWindowBlur = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { wm?.isCrossWindowBlurEnabled == true }.getOrDefault(false)
        } else {
            false
        }
        return DeviceEnvironment(
            romFamily = family,
            detectedLabel = label,
            isLowRamDevice = isLowRam,
            supportsCrossWindowBlur = crossWindowBlur,
        )
    }

    fun resolvePolicy(
        environment: DeviceEnvironment,
        profile: CompatibilityProfile,
        enableBlur: Boolean,
    ): CompatibilityPolicy {
        val hasAggressiveCompositor = when (environment.romFamily) {
            RomFamily.HYPEROS_MIUI,
            RomFamily.COLOROS_OXYGENOS,
            RomFamily.FUNTOUCH_ORIGINOS -> true
            RomFamily.ONE_UI,
            RomFamily.STANDARD_AOSP -> false
        }
        val hasDynamicOemRefreshController = environment.romFamily != RomFamily.STANDARD_AOSP

        return when (profile) {
            CompatibilityProfile.AUTO -> CompatibilityPolicy(
                environment = environment,
                useCrossWindowBlur = enableBlur &&
                    environment.supportsCrossWindowBlur &&
                    !environment.isLowRamDevice &&
                    !hasAggressiveCompositor,
                useHomeGpuBlur = enableBlur && !environment.isLowRamDevice,
                useSoftRefreshRateOnly = hasDynamicOemRefreshController,
            )

            CompatibilityProfile.MAXIMUM_FLUIDITY -> CompatibilityPolicy(
                environment = environment,
                useCrossWindowBlur = false,
                useHomeGpuBlur = false,
                useSoftRefreshRateOnly = true,
            )

            CompatibilityProfile.FULL_VISUAL -> CompatibilityPolicy(
                environment = environment,
                useCrossWindowBlur = enableBlur && environment.supportsCrossWindowBlur,
                useHomeGpuBlur = enableBlur,
                useSoftRefreshRateOnly = false,
            )
        }
    }

    private fun detectRomFamily(): Pair<RomFamily, String> {
        cachedRomInfo?.let { return it }

        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase()
        val brand = Build.BRAND.orEmpty().lowercase()

        val hyperOsVer = getSystemProperty("ro.mi.os.version.name")
        val miuiVer = getSystemProperty("ro.miui.ui.version.name")
        val oneUiVer = getSystemProperty("ro.build.version.oneui")
        val oplusVer = getSystemProperty("ro.build.version.oplusrom")
            .ifBlank { getSystemProperty("ro.build.version.opporom") }
        val vivoVer = getSystemProperty("ro.vivo.os.version")

        val detected = when {
            hyperOsVer.isNotBlank() -> RomFamily.HYPEROS_MIUI to "Xiaomi HyperOS"
            miuiVer.isNotBlank() ||
                manufacturer.contains("xiaomi") ||
                brand.contains("xiaomi") ||
                brand.contains("poco") ||
                brand.contains("redmi") -> RomFamily.HYPEROS_MIUI to "Xiaomi HyperOS / MIUI"

            oneUiVer.isNotBlank() || manufacturer.contains("samsung") ->
                RomFamily.ONE_UI to "Samsung One UI"

            oplusVer.isNotBlank() ||
                manufacturer.contains("oppo") ||
                manufacturer.contains("oneplus") ||
                brand.contains("realme") -> RomFamily.COLOROS_OXYGENOS to "ColorOS / OxygenOS"

            vivoVer.isNotBlank() ||
                manufacturer.contains("vivo") ||
                brand.contains("iqoo") -> RomFamily.FUNTOUCH_ORIGINOS to "FuntouchOS / OriginOS"

            else -> RomFamily.STANDARD_AOSP to "Android padrão"
        }

        cachedRomInfo = detected
        return detected
    }

    @SuppressLint("PrivateApi")
    private fun getSystemProperty(key: String): String {
        return runCatching {
            val clazz = Class.forName("android.os.SystemProperties")
            val method = clazz.getMethod("get", String::class.java, String::class.java)
            (method.invoke(null, key, "") as? String).orEmpty().trim()
        }.getOrDefault("")
    }
}

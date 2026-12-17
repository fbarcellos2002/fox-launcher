package com.fbarcellos.foxlauncher.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import java.lang.ref.WeakReference

/**
 * Serviço de acessibilidade mínimo dedicado exclusivamente a executar
 * GLOBAL_ACTION_LOCK_SCREEN no duplo toque da Home (preservando biometria/digital).
 */
class FoxAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Não monitora eventos de acessibilidade
    }

    override fun onInterrupt() {
        // Nenhuma ação necessária
    }

    override fun onDestroy() {
        if (instanceRef?.get() === this) {
            instanceRef = null
        }
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var instanceRef: WeakReference<FoxAccessibilityService>? = null

        fun lockScreen(): Boolean {
            val service = instanceRef?.get() ?: return false
            return runCatching {
                service.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            }.getOrDefault(false)
        }

        fun isEnabled(context: Context): Boolean {
            if (instanceRef?.get() != null) return true
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
            val expected = ComponentName(context, FoxAccessibilityService::class.java)
                .flattenToString()
            val expectedShort = ComponentName(context, FoxAccessibilityService::class.java)
                .flattenToShortString()
            return enabled.split(':').any {
                it.equals(expected, ignoreCase = true) ||
                    it.equals(expectedShort, ignoreCase = true)
            }
        }
    }
}

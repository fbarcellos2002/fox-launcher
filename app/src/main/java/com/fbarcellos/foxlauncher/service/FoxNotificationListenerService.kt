package com.fbarcellos.foxlauncher.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Serviço ultraleve que conta apenas notificações ativas por pacote
 * para exibir badges (bolinha ou número) nos ícones do Fox Launcher.
 */
class FoxNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
        refreshCounts()
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _isConnected.value = false
        _badgeCounts.value = emptyMap()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshCounts()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshCounts()
    }

    private fun refreshCounts() {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        val counts = HashMap<String, Int>()
        for (sbn in active) {
            val notification = sbn.notification ?: continue
            // Ignora notificações fixas/em andamento (player de música, downloads, serviço) e resumos de grupo
            if (sbn.isOngoing) continue
            if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) continue
            val pkg = sbn.packageName ?: continue
            if (pkg == packageName) continue
            val increment = notification.number.takeIf { it > 0 } ?: 1
            counts[pkg] = (counts[pkg] ?: 0) + increment
        }
        _badgeCounts.value = counts
    }

    companion object {
        private val _badgeCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
        val badgeCounts: StateFlow<Map<String, Int>> = _badgeCounts.asStateFlow()

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun isPermissionGranted(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners",
            ) ?: return false
            val expected = ComponentName(context, FoxNotificationListenerService::class.java)
                .flattenToString()
            val expectedShort = ComponentName(context, FoxNotificationListenerService::class.java)
                .flattenToShortString()
            return enabled.split(':').any { it == expected || it == expectedShort }
        }
    }
}

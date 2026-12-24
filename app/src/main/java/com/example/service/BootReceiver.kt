package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.SessionManager
import com.example.worker.CloudSyncWorker

/**
 * Restarts the instant notification service and periodic backup worker after device reboot
 * or app update, so messages keep arriving without opening the app.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val sessionManager = SessionManager(context.applicationContext)
            if (sessionManager.isNotificationsEnabled()) {
                CloudSyncWorker.schedule(context.applicationContext)
                RealtimeNotificationService.startIfAllowed(context.applicationContext)
            }
        }
    }
}

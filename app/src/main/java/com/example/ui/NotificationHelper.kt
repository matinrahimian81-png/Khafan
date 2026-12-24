package com.example.ui

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

class NotificationHelper(private val context: Context) {

    private val appContext: Context = context.applicationContext

    init {
        ensureChannel()
        ensureServiceChannel()
    }

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "اعلان‌های پایگاه پ۵",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "اطلاعیه‌ها، برنامه‌ها و ثبت‌نام‌های جدید در پایگاه پ۵"
                enableVibration(true)
            }
            val manager = appContext.getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    fun ensureServiceChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                SERVICE_CHANNEL_ID,
                "سرویس دریافت لحظه‌ای پیام‌ها",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "اتصال بی‌صدا برای دریافت فوری اطلاعیه‌ها حتی وقتی برنامه بسته است"
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
                setSound(null, null)
            }
            val manager = appContext.getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    fun buildServiceNotification(statusText: String): android.app.Notification {
        ensureServiceChannel()
        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            SERVICE_NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(appContext, SERVICE_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("پ۵ • اعلان لحظه‌ای فعال")
            .setContentText(statusText)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(pendingIntent)
            .build()
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(appContext).areNotificationsEnabled()
        }
    }

    fun notifyNewNotice(id: Long, title: String, body: String, isUrgent: Boolean) {
        val prefix = if (isUrgent) "اطلاعیه فوری: " else "اطلاعیه جدید: "
        postNotification(
            notificationId = (NOTICE_ID_OFFSET + (id.toInt() and 0x0FFF)),
            title = "$prefix$title",
            message = body,
            priority = if (isUrgent) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT
        )
    }

    fun notifyNewProgram(id: Long, title: String, dateFa: String, location: String) {
        val detail = listOf(dateFa, location).filter { it.isNotBlank() }.joinToString(" • ")
        postNotification(
            notificationId = (PROGRAM_ID_OFFSET + (id.toInt() and 0x0FFF)),
            title = "برنامه جدید: $title",
            message = detail.ifBlank { "برای مشاهده جزئیات و ثبت حضور وارد برنامه شوید." },
            priority = NotificationCompat.PRIORITY_DEFAULT
        )
    }

    fun notifyParticipantJoined(programId: Long, programTitle: String, participantName: String) {
        postNotification(
            notificationId = (REGISTRATION_ID_OFFSET + ((programId.toInt() + participantName.hashCode()) and 0x0FFF)),
            title = "ثبت‌نام جدید در «$programTitle»",
            message = "$participantName حضور خود را در این برنامه ثبت کرد.",
            priority = NotificationCompat.PRIORITY_DEFAULT
        )
    }

    private fun postNotification(
        notificationId: Int,
        title: String,
        message: String,
        priority: Int
    ) {
        if (!hasNotificationPermission()) return
        ensureChannel()

        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(appContext).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    companion object {
        const val CHANNEL_ID = "p5_updates"
        const val SERVICE_CHANNEL_ID = "p5_live_service"
        const val SERVICE_NOTIFICATION_ID = 42
        private const val NOTICE_ID_OFFSET = 1000
        private const val PROGRAM_ID_OFFSET = 5000
        private const val REGISTRATION_ID_OFFSET = 9000
    }
}

package com.example.data

import android.content.Context
import android.content.SharedPreferences

sealed interface SavedSession {
    data object None : SavedSession
    data object Admin : SavedSession
    data class Member(
        val memberId: Long,
        val accessAddress: String,
        val enteredFromAdmin: Boolean = false
    ) : SavedSession
}

class SessionManager(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveAdminSession() {
        prefs.edit()
            .putString(KEY_SESSION_TYPE, TYPE_ADMIN)
            .remove(KEY_MEMBER_ID)
            .remove(KEY_MEMBER_ADDRESS)
            .putBoolean(KEY_ENTERED_FROM_ADMIN, false)
            .apply()
    }

    fun saveMemberSession(memberId: Long, accessAddress: String, enteredFromAdmin: Boolean) {
        prefs.edit()
            .putString(KEY_SESSION_TYPE, TYPE_MEMBER)
            .putLong(KEY_MEMBER_ID, memberId)
            .putString(KEY_MEMBER_ADDRESS, accessAddress)
            .putBoolean(KEY_ENTERED_FROM_ADMIN, enteredFromAdmin)
            .apply()
    }

    fun clearSession() {
        prefs.edit()
            .putString(KEY_SESSION_TYPE, TYPE_NONE)
            .remove(KEY_MEMBER_ID)
            .remove(KEY_MEMBER_ADDRESS)
            .putBoolean(KEY_ENTERED_FROM_ADMIN, false)
            .apply()
    }

    fun loadSession(): SavedSession {
        return when (prefs.getString(KEY_SESSION_TYPE, TYPE_NONE)) {
            TYPE_ADMIN -> SavedSession.Admin
            TYPE_MEMBER -> {
                val id = prefs.getLong(KEY_MEMBER_ID, 0L)
                val address = prefs.getString(KEY_MEMBER_ADDRESS, "").orEmpty()
                val enteredFromAdmin = prefs.getBoolean(KEY_ENTERED_FROM_ADMIN, false)
                if (id > 0L || address.isNotBlank()) {
                    SavedSession.Member(id, address, enteredFromAdmin)
                } else {
                    SavedSession.None
                }
            }
            else -> SavedSession.None
        }
    }

    fun isNotificationsEnabled(): Boolean = prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, true)

    fun setNotificationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled).apply()
    }

    fun isInstantNotificationsEnabled(): Boolean = prefs.getBoolean(KEY_INSTANT_NOTIFICATIONS, true)

    fun setInstantNotificationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_INSTANT_NOTIFICATIONS, enabled).apply()
    }

    fun hasBaselineNotificationSnapshot(): Boolean = prefs.getBoolean(KEY_NOTIF_BASELINE_DONE, false)

    fun markBaselineNotificationSnapshotDone() {
        prefs.edit().putBoolean(KEY_NOTIF_BASELINE_DONE, true).apply()
    }

    fun getNotifiedNoticeIds(): Set<Long> = readIdSet(KEY_NOTIFIED_NOTICE_IDS)

    fun addNotifiedNoticeIds(ids: Collection<Long>) {
        if (ids.isEmpty()) return
        val next = getNotifiedNoticeIds() + ids.filter { it > 0L }
        writeIdSet(KEY_NOTIFIED_NOTICE_IDS, next)
    }

    fun getNotifiedProgramIds(): Set<Long> = readIdSet(KEY_NOTIFIED_PROGRAM_IDS)

    fun addNotifiedProgramIds(ids: Collection<Long>) {
        if (ids.isEmpty()) return
        val next = getNotifiedProgramIds() + ids.filter { it > 0L }
        writeIdSet(KEY_NOTIFIED_PROGRAM_IDS, next)
    }

    fun getNotifiedRegistrationIds(): Set<Long> = readIdSet(KEY_NOTIFIED_REGISTRATION_IDS)

    fun addNotifiedRegistrationIds(ids: Collection<Long>) {
        if (ids.isEmpty()) return
        val next = getNotifiedRegistrationIds() + ids.filter { it > 0L }
        writeIdSet(KEY_NOTIFIED_REGISTRATION_IDS, next)
    }

    fun resetNotificationHistory() {
        prefs.edit()
            .remove(KEY_NOTIFIED_NOTICE_IDS)
            .remove(KEY_NOTIFIED_PROGRAM_IDS)
            .remove(KEY_NOTIFIED_REGISTRATION_IDS)
            .putBoolean(KEY_NOTIF_BASELINE_DONE, false)
            .apply()
    }

    private fun readIdSet(key: String): Set<Long> {
        val raw = prefs.getStringSet(key, emptySet()).orEmpty()
        return raw.mapNotNull { it.toLongOrNull() }.toSet()
    }

    private fun writeIdSet(key: String, ids: Set<Long>) {
        // Keep last 500 IDs so prefs stay compact over time
        val trimmed = ids.sortedDescending().take(500).map { it.toString() }.toSet()
        prefs.edit().putStringSet(key, trimmed).apply()
    }

    companion object {
        private const val PREFS_NAME = "p5_session_prefs"
        private const val KEY_SESSION_TYPE = "session_type"
        private const val KEY_MEMBER_ID = "member_id"
        private const val KEY_MEMBER_ADDRESS = "member_access_address"
        private const val KEY_ENTERED_FROM_ADMIN = "entered_from_admin"
        private const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"
        private const val KEY_INSTANT_NOTIFICATIONS = "instant_notifications_enabled"
        private const val KEY_NOTIF_BASELINE_DONE = "notif_baseline_done"
        private const val KEY_NOTIFIED_NOTICE_IDS = "notified_notice_ids"
        private const val KEY_NOTIFIED_PROGRAM_IDS = "notified_program_ids"
        private const val KEY_NOTIFIED_REGISTRATION_IDS = "notified_registration_ids"

        private const val TYPE_NONE = "NONE"
        private const val TYPE_ADMIN = "ADMIN"
        private const val TYPE_MEMBER = "MEMBER"
    }
}

package com.example.swarajlibrary.notifications

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DevicePreferences {
    private const val PREFS = "swaraj_device_prefs"
    private const val KEY_ACTIVE_ROLE = "active_role" // "ADMIN", "STUDENT", or ""
    private const val KEY_NOTIFS_ENABLED = "notifs_enabled"
    private const val KEY_LINKED_STUDENT_ID = "linked_student_id"
    private const val KEY_LINKED_PHONE = "linked_phone"
    private const val KEY_LINKED_NAME = "linked_name"
    private const val KEY_LINKED_HALL_ID = "linked_hall_id"
    private const val KEY_LINKED_SEAT_NUMBER = "linked_seat_number"
    private const val KEY_READ_IDS = "read_notification_ids"
    private const val KEY_DISMISSED_ALERT_IDS = "dismissed_alert_ids"
    private const val KEY_DISMISSED_NOTICE_IDS = "dismissed_notice_ids"
    private const val KEY_DISMISSED_BANNER_KEY = "dismissed_banner_key"
    private const val KEY_SENT_TODAY_KEYS = "sent_system_alert_keys"

    private val _changes = MutableStateFlow(0)
    val changes: StateFlow<Int> = _changes.asStateFlow()

    const val ROLE_ADMIN = "ADMIN"
    const val ROLE_STUDENT = "STUDENT"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun getActiveRole(context: Context): String =
        prefs(context).getString(KEY_ACTIVE_ROLE, "") ?: ""

    fun setActiveRole(context: Context, role: String) {
        prefs(context).edit().putString(KEY_ACTIVE_ROLE, role).apply()
    }

    fun areNotificationsEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_NOTIFS_ENABLED, true)

    fun setNotificationsEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_NOTIFS_ENABLED, enabled).apply()
    }

    fun linkStudent(
        context: Context,
        studentId: String,
        name: String,
        phone: String,
        hallId: Int,
        seatNumber: Int
    ) {
        prefs(context).edit()
            .putString(KEY_LINKED_STUDENT_ID, studentId)
            .putString(KEY_LINKED_NAME, name)
            .putString(KEY_LINKED_PHONE, phone)
            .putInt(KEY_LINKED_HALL_ID, hallId)
            .putInt(KEY_LINKED_SEAT_NUMBER, seatNumber)
            .apply()
    }

    fun clearLinkedStudent(context: Context) {
        prefs(context).edit()
            .remove(KEY_LINKED_STUDENT_ID)
            .remove(KEY_LINKED_NAME)
            .remove(KEY_LINKED_PHONE)
            .remove(KEY_LINKED_HALL_ID)
            .remove(KEY_LINKED_SEAT_NUMBER)
            .apply()
    }

    fun getLinkedStudentId(context: Context): String =
        prefs(context).getString(KEY_LINKED_STUDENT_ID, "") ?: ""

    fun getLinkedPhone(context: Context): String =
        prefs(context).getString(KEY_LINKED_PHONE, "") ?: ""

    fun getLinkedName(context: Context): String =
        prefs(context).getString(KEY_LINKED_NAME, "") ?: ""

    fun getLinkedHallId(context: Context): Int =
        prefs(context).getInt(KEY_LINKED_HALL_ID, 0)

    fun getLinkedSeatNumber(context: Context): Int =
        prefs(context).getInt(KEY_LINKED_SEAT_NUMBER, 0)

    private const val MAX_STORED_IDS = 1200

    private fun getStringSet(context: Context, key: String): Set<String> =
        HashSet(prefs(context).getStringSet(key, emptySet()) ?: emptySet())

    private fun addToStringSet(context: Context, key: String, ids: Collection<String>) {
        if (ids.isEmpty()) return
        val existing = getStringSet(context, key)
        val updated = LinkedHashSet<String>(minOf(existing.size + ids.size, MAX_STORED_IDS))
        val keepOldCount = (MAX_STORED_IDS - ids.size).coerceAtLeast(0)
        if (existing.size > keepOldCount) {
            updated.addAll(existing.drop(existing.size - keepOldCount))
        } else {
            updated.addAll(existing)
        }
        updated.addAll(ids)
        prefs(context).edit().putStringSet(key, updated).apply()
        _changes.value++
    }

    private fun removePrefKey(context: Context, key: String) {
        prefs(context).edit().remove(key).apply()
        _changes.value++
    }

    fun getDismissedBannerKey(context: Context): String =
        prefs(context).getString(KEY_DISMISSED_BANNER_KEY, "") ?: ""

    fun setDismissedBannerKey(context: Context, key: String) {
        prefs(context).edit().putString(KEY_DISMISSED_BANNER_KEY, key).apply()
        _changes.value++
    }

    fun getReadIds(context: Context): Set<String> =
        getStringSet(context, KEY_READ_IDS)

    fun markAsRead(context: Context, id: String) {
        addToStringSet(context, KEY_READ_IDS, listOf(id))
    }

    fun getDismissedAlertIds(context: Context): Set<String> =
        getStringSet(context, KEY_DISMISSED_ALERT_IDS)

    fun dismissAlert(context: Context, alertId: String) {
        if (alertId.isNotBlank()) {
            addToStringSet(context, KEY_DISMISSED_ALERT_IDS, listOf(alertId))
            addToStringSet(context, KEY_READ_IDS, listOf(alertId))
        }
    }

    fun dismissAlerts(context: Context, alertIds: Collection<String>) {
        val clean = alertIds.filter { it.isNotBlank() }
        if (clean.isEmpty()) return
        addToStringSet(context, KEY_DISMISSED_ALERT_IDS, clean)
        addToStringSet(context, KEY_READ_IDS, clean)
    }

    fun clearDismissedAlerts(context: Context) {
        removePrefKey(context, KEY_DISMISSED_ALERT_IDS)
        removePrefKey(context, KEY_DISMISSED_BANNER_KEY)
    }

    fun getDismissedNoticeIds(context: Context): Set<String> =
        getStringSet(context, KEY_DISMISSED_NOTICE_IDS)

    fun dismissNotice(context: Context, noticeId: String) {
        if (noticeId.isNotBlank()) {
            addToStringSet(context, KEY_DISMISSED_NOTICE_IDS, listOf(noticeId))
            addToStringSet(context, KEY_READ_IDS, listOf(noticeId))
        }
    }

    fun dismissNotices(context: Context, noticeIds: Collection<String>) {
        val clean = noticeIds.filter { it.isNotBlank() }
        if (clean.isEmpty()) return
        addToStringSet(context, KEY_DISMISSED_NOTICE_IDS, clean)
        addToStringSet(context, KEY_READ_IDS, clean)
    }

    fun clearDismissedNotices(context: Context) {
        removePrefKey(context, KEY_DISMISSED_NOTICE_IDS)
        removePrefKey(context, KEY_DISMISSED_BANNER_KEY)
    }

    fun markAllAsRead(context: Context, ids: List<String>) {
        addToStringSet(context, KEY_READ_IDS, ids)
    }

    fun todayDateKey(): String =
        SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())

    fun hasSentSystemAlertToday(context: Context, key: String): Boolean {
        val dailyKey = "${key}_${todayDateKey()}"
        val set = prefs(context).getStringSet(KEY_SENT_TODAY_KEYS, emptySet()) ?: emptySet()
        return set.contains(dailyKey)
    }

    fun markSystemAlertSentToday(context: Context, key: String) {
        val todaySuffix = "_${todayDateKey()}"
        val existing = prefs(context).getStringSet(KEY_SENT_TODAY_KEYS, emptySet()) ?: emptySet()
        // Prune keys from previous days so SharedPreferences stays compact
        val updated = existing.filter { it.endsWith(todaySuffix) }.toMutableSet()
        updated.add("${key}$todaySuffix")
        prefs(context).edit().putStringSet(KEY_SENT_TODAY_KEYS, updated).apply()
    }

    fun clearTodaySentMarkers(context: Context) {
        prefs(context).edit().remove(KEY_SENT_TODAY_KEYS).apply()
    }
}

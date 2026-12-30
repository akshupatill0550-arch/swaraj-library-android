package com.example.swarajlibrary.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.swarajlibrary.data.AlertSeverity
import com.example.swarajlibrary.data.FirestoreRepository
import com.example.swarajlibrary.data.LibraryNotification
import com.example.swarajlibrary.data.ReminderEngine
import com.example.swarajlibrary.data.Student
import java.util.concurrent.TimeUnit

class MembershipReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            runCheckNow(applicationContext, forceResend = false)
            Result.success()
        } catch (e: Exception) {
            e.printStackTrace()
            Result.retry()
        }
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "swaraj_membership_reminder_periodic"
        private const val IMMEDIATE_WORK_NAME = "swaraj_membership_reminder_immediate"

        fun schedule(context: Context) {
            NotificationHelper.ensureChannels(context)
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val periodicRequest = PeriodicWorkRequestBuilder<MembershipReminderWorker>(
                6, TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                periodicRequest
            )
        }

        fun runImmediateCheck(context: Context) {
            NotificationHelper.ensureChannels(context)
            val request = OneTimeWorkRequestBuilder<MembershipReminderWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        suspend fun runCheckNow(context: Context, forceResend: Boolean = false): Int {
            if (!DevicePreferences.areNotificationsEnabled(context)) return 0
            if (!NotificationHelper.hasNotificationPermission(context)) return 0

            val activeRole = DevicePreferences.getActiveRole(context)
            if (activeRole.isBlank()) return 0

            val repository = FirestoreRepository()
            val settings = repository.getLibrarySettingsOnce()
            val students = repository.getAllStudentsOnce()
            val firestoreNotifs = repository.getNotificationsOnce()

            var postedCount = 0
            val dismissedAlerts = DevicePreferences.getDismissedAlertIds(context)
            val dismissedNotices = DevicePreferences.getDismissedNoticeIds(context)

            if (activeRole == DevicePreferences.ROLE_ADMIN) {
                val alerts = ReminderEngine.filterVisibleAlerts(
                    ReminderEngine.generateAlerts(students, settings.reminderDaysBefore),
                    dismissedAlerts
                )
                if (alerts.isNotEmpty()) {
                    val urgentCount = alerts.count { it.severity == AlertSeverity.CRITICAL || it.severity == AlertSeverity.WARNING }
                    val soonCount = alerts.count { it.severity == AlertSeverity.INFO }
                    val summaryKey = "admin_summary_${urgentCount}_${soonCount}_${alerts.first().student.id}"

                    if (forceResend || !DevicePreferences.hasSentSystemAlertToday(context, summaryKey)) {
                        val previewNames = alerts.take(3).joinToString(", ") {
                            "${it.student.name} (${it.hallName} #${it.student.seatNumber})"
                        }
                        val extra = if (alerts.size > 3) " +${alerts.size - 3} more" else ""
                        val title = when {
                            urgentCount > 0 && soonCount > 0 -> "⚠️ $urgentCount Fee Due & $soonCount Expiring Soon"
                            urgentCount > 0 -> "🔔 $urgentCount Student Fee(s) Due / Overdue"
                            else -> "⏰ $soonCount Membership(s) Ending Soon"
                        }
                        val body = "Tap to remind & manage: $previewNames$extra"
                        val channel = if (urgentCount > 0) NotificationHelper.CHANNEL_URGENT else NotificationHelper.CHANNEL_REMINDERS
                        if (NotificationHelper.showNotification(context, 1001, title, body, channel, DevicePreferences.ROLE_ADMIN)) {
                            DevicePreferences.markSystemAlertSentToday(context, summaryKey)
                            postedCount++
                        }
                    }

                    // Also notify individually for top 3 urgent items today
                    alerts.filter { it.severity != AlertSeverity.INFO }.take(3).forEachIndexed { idx, alert ->
                        val itemKey = "admin_item_${alert.id}"
                        if (forceResend || !DevicePreferences.hasSentSystemAlertToday(context, itemKey)) {
                            if (NotificationHelper.showNotification(
                                    context,
                                    1100 + idx,
                                    alert.title,
                                    alert.adminMessage,
                                    NotificationHelper.CHANNEL_URGENT,
                                    DevicePreferences.ROLE_ADMIN
                                )
                            ) {
                                DevicePreferences.markSystemAlertSentToday(context, itemKey)
                                postedCount++
                            }
                        }
                    }
                }

                // Also deliver unread ADMIN notifications (e.g. permanent seat vacations)
                val readIds = DevicePreferences.getReadIds(context)
                ReminderEngine.filterVisibleNotices(
                    notices = firestoreNotifs,
                    isAdmin = true,
                    dismissedNoticeIds = dismissedNotices
                )
                    .filter { !readIds.contains(it.id) }
                    .take(3)
                    .forEachIndexed { index, notif ->
                        val adminNotifKey = "fs_admin_${notif.id}"
                        if (forceResend || !DevicePreferences.hasSentSystemAlertToday(context, adminNotifKey)) {
                            if (NotificationHelper.showNotification(
                                    context,
                                    1200 + index,
                                    notif.title,
                                    notif.message,
                                    NotificationHelper.CHANNEL_REMINDERS,
                                    DevicePreferences.ROLE_ADMIN
                                )
                            ) {
                                DevicePreferences.markSystemAlertSentToday(context, adminNotifKey)
                                postedCount++
                            }
                        }
                    }
            } else if (activeRole == DevicePreferences.ROLE_STUDENT) {
                val linkedStudent = resolveLinkedStudent(context, students)
                if (linkedStudent != null) {
                    val alerts = ReminderEngine.filterVisibleAlerts(
                        ReminderEngine.generateAlerts(listOf(linkedStudent), settings.reminderDaysBefore),
                        dismissedAlerts
                    )
                    alerts.forEach { alert ->
                        val studentAlertKey = "student_${alert.id}"
                        if (forceResend || !DevicePreferences.hasSentSystemAlertToday(context, studentAlertKey)) {
                            val ch = if (alert.severity == AlertSeverity.INFO) NotificationHelper.CHANNEL_REMINDERS else NotificationHelper.CHANNEL_URGENT
                            if (NotificationHelper.showNotification(
                                    context,
                                    2001,
                                    "Swaraj Library • Membership Reminder",
                                    alert.studentMessage,
                                    ch,
                                    DevicePreferences.ROLE_STUDENT
                                )
                            ) {
                                DevicePreferences.markSystemAlertSentToday(context, studentAlertKey)
                                postedCount++
                            }
                        }
                    }
                }

                // Also deliver targeted notices or ALL-student broadcasts created by Admin
                val readIds = DevicePreferences.getReadIds(context)
                val linkedId = linkedStudent?.id ?: DevicePreferences.getLinkedStudentId(context)
                val linkedPhone = normalizePhone(linkedStudent?.phone ?: DevicePreferences.getLinkedPhone(context))

                ReminderEngine.filterVisibleNotices(
                    notices = firestoreNotifs,
                    isAdmin = false,
                    linkedStudentId = linkedId,
                    linkedPhone = linkedPhone,
                    dismissedNoticeIds = dismissedNotices
                )
                    .filter { !readIds.contains(it.id) }
                    .take(3)
                    .forEachIndexed { index, notif ->
                        val notifKey = "fs_notif_${notif.id}"
                        if (forceResend || !DevicePreferences.hasSentSystemAlertToday(context, notifKey)) {
                            val ch = when (notif.type) {
                                LibraryNotification.TYPE_FEE_DUE,
                                LibraryNotification.TYPE_EXPIRED,
                                LibraryNotification.TYPE_EXPIRING_TODAY -> NotificationHelper.CHANNEL_URGENT
                                LibraryNotification.TYPE_SEAT_VACATED -> NotificationHelper.CHANNEL_REMINDERS
                                else -> NotificationHelper.CHANNEL_NOTICES
                            }
                            if (NotificationHelper.showNotification(
                                    context,
                                    3000 + index,
                                    notif.title,
                                    notif.message,
                                    ch,
                                    DevicePreferences.ROLE_STUDENT
                                )
                            ) {
                                DevicePreferences.markSystemAlertSentToday(context, notifKey)
                                postedCount++
                            }
                        }
                    }
            }

            return postedCount
        }

        fun resolveLinkedStudent(context: Context, students: List<Student>): Student? {
            val linkedId = DevicePreferences.getLinkedStudentId(context)
            val linkedPhone = normalizePhone(DevicePreferences.getLinkedPhone(context))
            val linkedHallId = DevicePreferences.getLinkedHallId(context)
            val linkedSeat = DevicePreferences.getLinkedSeatNumber(context)

            if (linkedId.isNotBlank()) {
                return students.firstOrNull { it.id == linkedId }
                    ?: students.firstOrNull { linkedPhone.isNotBlank() && normalizePhone(it.phone) == linkedPhone }
            }
            if (linkedPhone.isNotBlank()) {
                return students.firstOrNull { normalizePhone(it.phone) == linkedPhone }
            }
            return if (linkedHallId > 0 && linkedSeat > 0) {
                students.firstOrNull { it.hallId == linkedHallId && it.seatNumber == linkedSeat }
            } else {
                null
            }
        }

        fun isNoticeRelevantForStudent(
            notif: LibraryNotification,
            linkedStudentId: String,
            normalizedLinkedPhone: String
        ): Boolean = ReminderEngine.isNoticeRelevantForStudent(notif, linkedStudentId, normalizedLinkedPhone)

        fun normalizePhone(phone: String): String =
            ReminderEngine.normalizePhone(phone)
    }
}

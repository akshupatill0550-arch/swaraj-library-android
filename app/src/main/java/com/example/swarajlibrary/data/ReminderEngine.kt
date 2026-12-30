package com.example.swarajlibrary.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

object ReminderEngine {

    private const val DAY_MS = 86_400_000L

    fun toMidnight(millis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    /**
     * Adds [days] calendar days and normalizes to local midnight (safe across year-end Dec -> Jan and DST).
     */
    fun addCalendarDaysMidnight(millis: Long, days: Int): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, days)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    /**
     * Computes exact whole calendar days between two local midnights (immune to 23h/25h DST transitions).
     */
    fun daysBetweenMidnights(startMidnight: Long, targetMidnight: Long): Int =
        ((targetMidnight - startMidnight).toDouble() / DAY_MS).roundToInt()

    fun getExpiryDateMillis(student: Student): Long =
        addCalendarDaysMidnight(student.feeLastPaidDate, 30)

    fun getDaysRemaining(
        student: Student,
        nowMillis: Long = System.currentTimeMillis(),
        todayMidnight: Long = toMidnight(nowMillis)
    ): Int {
        val expiryMidnight = getExpiryDateMillis(student)
        return daysBetweenMidnights(todayMidnight, expiryMidnight)
    }

    fun getStudentStatus(
        student: Student,
        nowMillis: Long = System.currentTimeMillis(),
        reminderDaysBefore: Int = 2,
        todayMidnight: Long = toMidnight(nowMillis)
    ): StudentStatus {
        val safeWindow = reminderDaysBefore.coerceIn(1, 10)
        val days = getDaysRemaining(student, nowMillis, todayMidnight)
        return when {
            days < 0 -> StudentStatus.EXPIRED
            days == 0 -> StudentStatus.EXPIRING_TODAY
            days <= safeWindow -> StudentStatus.EXPIRING_SOON
            else -> StudentStatus.ACTIVE
        }
    }

    fun generateAlerts(
        students: List<Student>,
        reminderDaysBefore: Int = 3,
        nowMillis: Long = System.currentTimeMillis(),
        todayMidnight: Long = toMidnight(nowMillis)
    ): List<MembershipAlert> {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        val safeWindow = reminderDaysBefore.coerceIn(1, 10)
        val alerts = mutableListOf<MembershipAlert>()

        for (student in students) {
            val hall = HallConfig.getHall(student.hallId)
            val expiryMillis = getExpiryDateMillis(student)
            val days = daysBetweenMidnights(todayMidnight, expiryMillis)
            val expiryStr = sdf.format(Date(expiryMillis))
            val seatLabel = "Seat ${String.format("%02d", student.seatNumber)}"
            val isPending = student.feeStatus.equals("PENDING", ignoreCase = true)

            when {
                days < 0 -> {
                    val overdueDays = Math.abs(days)
                    alerts += MembershipAlert(
                        id = "alert_${student.id}_EXPIRED",
                        student = student,
                        hallName = hall.name,
                        daysRemaining = days,
                        expiryDateMillis = expiryMillis,
                        severity = AlertSeverity.CRITICAL,
                        title = "Membership Expired • ${student.name}",
                        adminMessage = "${hall.name} ($seatLabel) expired $overdueDays day(s) ago on $expiryStr. Fee ₹${student.feeAmount} is due.",
                        studentMessage = "Your monthly membership for ${hall.name} ($seatLabel) expired $overdueDays day(s) ago ($expiryStr). Please pay ₹${student.feeAmount} to keep your seat.",
                        alertCategory = "EXPIRED"
                    )
                }
                days == 0 -> {
                    alerts += MembershipAlert(
                        id = "alert_${student.id}_TODAY",
                        student = student,
                        hallName = hall.name,
                        daysRemaining = days,
                        expiryDateMillis = expiryMillis,
                        severity = AlertSeverity.WARNING,
                        title = "Ends Today • ${student.name}",
                        adminMessage = "${hall.name} ($seatLabel) monthly plan ends TODAY. Collect ₹${student.feeAmount} renewal fee.",
                        studentMessage = "Reminder: Your monthly membership for ${hall.name} ($seatLabel) ends TODAY! Fee due: ₹${student.feeAmount}.",
                        alertCategory = "EXPIRING_TODAY"
                    )
                }
                days in 1..safeWindow -> {
                    alerts += MembershipAlert(
                        id = "alert_${student.id}_SOON",
                        student = student,
                        hallName = hall.name,
                        daysRemaining = days,
                        expiryDateMillis = expiryMillis,
                        severity = AlertSeverity.INFO,
                        title = "Ending in $days day(s) • ${student.name}",
                        adminMessage = "${hall.name} ($seatLabel) membership ends on $expiryStr ($days day(s) left). Renewal: ₹${student.feeAmount}.",
                        studentMessage = "Your 30-day membership for ${hall.name} ($seatLabel) ends in $days day(s) on $expiryStr. Kindly renew ₹${student.feeAmount}.",
                        alertCategory = "EXPIRING_SOON"
                    )
                }
                isPending -> {
                    alerts += MembershipAlert(
                        id = "alert_${student.id}_PENDING",
                        student = student,
                        hallName = hall.name,
                        daysRemaining = days,
                        expiryDateMillis = expiryMillis,
                        severity = AlertSeverity.CRITICAL,
                        title = "Fee Pending • ${student.name}",
                        adminMessage = "${hall.name} ($seatLabel) fee of ₹${student.feeAmount} is marked PENDING.",
                        studentMessage = "Your monthly fee of ₹${student.feeAmount} for ${hall.name} ($seatLabel) is currently marked PENDING. Please complete payment.",
                        alertCategory = "FEE_PENDING"
                    )
                }
            }
        }

        return alerts.sortedWith(
            compareBy<MembershipAlert> {
                when (it.severity) {
                    AlertSeverity.CRITICAL -> 0
                    AlertSeverity.WARNING -> 1
                    AlertSeverity.INFO -> 2
                }
            }.thenBy { it.daysRemaining }.thenBy { it.student.name.lowercase() }
        )
    }

    fun buildWhatsAppFeeReminderText(
        student: Student,
        libraryName: String = "Swaraj Library",
        upiId: String = "",
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val hall = HallConfig.getHall(student.hallId)
        val days = getDaysRemaining(student, nowMillis)
        val expiryStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(getExpiryDateMillis(student)))
        val seatLabel = String.format("%02d", student.seatNumber)

        val statusLine = when {
            days < 0 -> "expired ${Math.abs(days)} day(s) ago ($expiryStr)"
            days == 0 -> "ending TODAY ($expiryStr)"
            days <= 3 -> "ending in $days day(s) on $expiryStr"
            student.feeStatus == "PENDING" -> "due for payment (valid till $expiryStr)"
            else -> "due for monthly renewal on $expiryStr"
        }

        val upiLine = if (upiId.isNotBlank()) "\nUPI ID: $upiId" else ""
        return "Hello ${student.name},\n\nThis is a friendly reminder from *$libraryName*. Your monthly membership for *${hall.name}, Seat $seatLabel* (${student.shift}) is $statusLine.\n\n*Monthly Fee Due:* ₹${student.feeAmount}$upiLine\n\nKindly pay your fee to continue enjoying your study seat. Thank you! 🙏"
    }

    fun buildFeeReceiptText(
        student: Student,
        libraryName: String = "Swaraj Library"
    ): String {
        val hall = HallConfig.getHall(student.hallId)
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        val paidStr = sdf.format(Date(student.feeLastPaidDate))
        val validUntilStr = sdf.format(Date(getExpiryDateMillis(student)))
        val seatLabel = String.format("%02d", student.seatNumber)

        return "*$libraryName — Fee Receipt* ✅\n" +
                "────────────────────\n" +
                "Student: *${student.name}*\n" +
                "Hall & Seat: *${hall.name} • Seat $seatLabel*\n" +
                "Shift: ${student.shift} (${if (hall.hasAC) "AC" else "Non-AC"})\n" +
                "Amount Paid: *₹${student.feeAmount}* (${student.paymentMode})\n" +
                "Paid Date: $paidStr\n" +
                "Valid Until: *$validUntilStr*\n" +
                "Status: ${student.feeStatus}\n" +
                "────────────────────\n" +
                "Thank you for studying with $libraryName! 📚"
    }

    /**
     * Normalizes a phone number to its last 10 digits for flexible notice matching.
     */
    fun normalizePhone(phone: String): String =
        phone.filter { it.isDigit() }.takeLast(10)

    /**
     * Returns true when a Firestore notice applies to the linked student device.
     */
    fun isNoticeRelevantForStudent(
        notif: LibraryNotification,
        linkedStudentId: String,
        normalizedLinkedPhone: String
    ): Boolean {
        if (notif.targetRole == LibraryNotification.ROLE_ADMIN) return false
        if (notif.targetRole == LibraryNotification.ROLE_ALL) return true
        if (notif.targetRole == LibraryNotification.ROLE_STUDENT) {
            if (notif.targetStudentId.isBlank() && notif.targetPhone.isBlank()) return true
            if (linkedStudentId.isNotBlank() && notif.targetStudentId == linkedStudentId) return true
            if (normalizedLinkedPhone.isNotBlank() && normalizePhone(notif.targetPhone) == normalizedLinkedPhone) return true
        }
        return false
    }

    /**
     * Filters out alerts whose IDs have been deleted or dismissed on this device.
     */
    fun filterVisibleAlerts(
        alerts: List<MembershipAlert>,
        dismissedAlertIds: Set<String>
    ): List<MembershipAlert> =
        if (dismissedAlertIds.isEmpty()) alerts else alerts.filterNot { dismissedAlertIds.contains(it.id) }

    /**
     * Filters Firestore notices for the current role while excluding locally dismissed IDs.
     */
    fun filterVisibleNotices(
        notices: List<LibraryNotification>,
        isAdmin: Boolean,
        linkedStudentId: String = "",
        linkedPhone: String = "",
        dismissedNoticeIds: Set<String> = emptySet(),
        includeAllStudentBroadcastsForAdmin: Boolean = false
    ): List<LibraryNotification> {
        val normPhone = normalizePhone(linkedPhone)
        return notices.filter { notif ->
            if (dismissedNoticeIds.contains(notif.id)) return@filter false
            if (isAdmin) {
                if (includeAllStudentBroadcastsForAdmin) {
                    !(notif.targetRole == LibraryNotification.ROLE_ALL && notif.type == LibraryNotification.TYPE_SEAT_VACATED)
                } else {
                    notif.targetRole == LibraryNotification.ROLE_ADMIN
                }
            } else {
                isNoticeRelevantForStudent(notif, linkedStudentId, normPhone)
            }
        }
    }
}

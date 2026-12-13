package com.example.swarajlibrary.data

import androidx.annotation.Keep

@Keep
data class LibraryNotification(
    val id: String = "",
    val title: String = "",
    val message: String = "",
    val type: String = TYPE_NOTICE,
    val targetRole: String = ROLE_ALL,        // "ADMIN", "STUDENT", "ALL"
    val targetStudentId: String = "",
    val targetStudentName: String = "",
    val targetPhone: String = "",
    val hallId: Int = 0,
    val seatNumber: Int = 0,
    val feeAmount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val TYPE_FEE_DUE = "FEE_DUE"
        const val TYPE_EXPIRING_SOON = "EXPIRING_SOON"
        const val TYPE_EXPIRING_TODAY = "EXPIRING_TODAY"
        const val TYPE_EXPIRED = "EXPIRED"
        const val TYPE_NOTICE = "NOTICE"
        const val TYPE_SEAT_VACATED = "SEAT_VACATED"

        const val ROLE_ADMIN = "ADMIN"
        const val ROLE_STUDENT = "STUDENT"
        const val ROLE_ALL = "ALL"
    }
}

@Keep
data class PaymentRecord(
    val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val phone: String = "",
    val hallId: Int = 1,
    val seatNumber: Int = 1,
    val amount: Int = 800,
    val paymentMode: String = "Cash",
    val paidDate: Long = System.currentTimeMillis(),
    val validUntilDate: Long = System.currentTimeMillis(),
    val type: String = "RENEWAL", // "ADMISSION", "RENEWAL", "MARKED_PAID"
    val notes: String = ""
)

@Keep
data class LibrarySettings(
    val libraryName: String = "Swaraj Library",
    val adminPhone: String = "",
    val reminderDaysBefore: Int = 3,
    val upiId: String = "",
    val updatedAt: Long = 0L
)

@Keep
data class SecurityAuditLog(
    val id: String = "",
    val eventType: String = "",
    val summary: String = "",
    val previousUpiMasked: String = "",
    val newUpiMasked: String = "",
    val actorEmail: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

enum class AlertSeverity {
    CRITICAL,   // Expired or Fee Pending
    WARNING,    // Expiring Today
    INFO        // Expiring in 1..reminderDaysBefore days
}

data class SyncState(
    val isLiveFromServer: Boolean = false,
    val hasPendingWrites: Boolean = false,
    val lastSyncedAt: Long = 0L,
    val errorMessage: String? = null
)

data class MembershipAlert(
    val id: String,
    val student: Student,
    val hallName: String,
    val daysRemaining: Int,
    val expiryDateMillis: Long,
    val severity: AlertSeverity,
    val title: String,
    val adminMessage: String,
    val studentMessage: String,
    val alertCategory: String // "EXPIRED", "EXPIRING_TODAY", "EXPIRING_SOON", "FEE_PENDING"
)

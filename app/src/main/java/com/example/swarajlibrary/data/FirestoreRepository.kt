package com.example.swarajlibrary.data

import android.content.Context
import com.example.swarajlibrary.security.SecureVault
import com.example.swarajlibrary.security.SecurityGuard
import com.google.firebase.Firebase
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap

class FirestoreRepository {

    private val db = Firebase.firestore
    private val studentsCol = db.collection("students")
    private val notificationsCol = db.collection("notifications")
    private val paymentsCol = db.collection("payments")
    private val securityAuditCol = db.collection("security_audit")
    private val librarySettingsDoc = db.collection("settings").document("library")

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _syncState = MutableStateFlow(SyncState())
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    // ── Student Mapping Helpers ───────────────────

    private fun docToStudent(doc: com.google.firebase.firestore.DocumentSnapshot): Student? {
        return try {
            val hallId = (doc.getLong("hallId") ?: 1L).toInt()
            val defaultFee = HallConfig.getHall(hallId).monthlyFee
            Student(
                id = doc.id,
                name = doc.getString("name") ?: "",
                phone = doc.getString("phone") ?: "",
                hallId = hallId,
                seatNumber = (doc.getLong("seatNumber") ?: 1L).toInt(),
                admissionDate = doc.getLong("admissionDate") ?: System.currentTimeMillis(),
                feeLastPaidDate = doc.getLong("feeLastPaidDate") ?: System.currentTimeMillis(),
                notes = doc.getString("notes") ?: "",
                feeAmount = (doc.getLong("feeAmount") ?: defaultFee.toLong()).toInt(),
                feeStatus = doc.getString("feeStatus") ?: "PAID",
                shift = doc.getString("shift") ?: "Full Day",
                paymentMode = doc.getString("paymentMode") ?: "Cash",
                examGoal = doc.getString("examGoal") ?: ""
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun studentToMap(student: Student): Map<String, Any> = mapOf(
        "name" to student.name,
        "phone" to student.phone,
        "hallId" to student.hallId,
        "seatNumber" to student.seatNumber,
        "admissionDate" to student.admissionDate,
        "feeLastPaidDate" to student.feeLastPaidDate,
        "notes" to student.notes,
        "feeAmount" to student.feeAmount,
        "feeStatus" to student.feeStatus,
        "shift" to student.shift,
        "paymentMode" to student.paymentMode,
        "examGoal" to student.examGoal
    )

    // ── Students CRUD & Live Sync ─────────────────

    private val allStudentsShared: SharedFlow<List<Student>> = callbackFlow {
        var hasEmitted = false
        val listener = studentsCol.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) {
                _syncState.value = SyncState(
                    isLiveFromServer = false,
                    hasPendingWrites = false,
                    lastSyncedAt = _syncState.value.lastSyncedAt,
                    errorMessage = error.localizedMessage ?: "Firestore sync error"
                )
                if (!hasEmitted) {
                    trySend(emptyList())
                }
                return@addSnapshotListener
            }
            if (snapshot != null) {
                _syncState.value = SyncState(
                    isLiveFromServer = !snapshot.metadata.isFromCache,
                    hasPendingWrites = snapshot.metadata.hasPendingWrites(),
                    lastSyncedAt = System.currentTimeMillis(),
                    errorMessage = null
                )
                hasEmitted = true
                val list = snapshot.documents.mapNotNull { docToStudent(it) }
                trySend(list)
            }
        }
        awaitClose { listener.remove() }
    }.shareIn(
        scope = repoScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 10_000, replayExpirationMillis = 0),
        replay = 1
    )

    private val hallStudentFlows = ConcurrentHashMap<Int, SharedFlow<List<Student>>>()

    fun getAllStudents(): Flow<List<Student>> = allStudentsShared

    fun getStudentsByHall(hallId: Int): Flow<List<Student>> = hallStudentFlows.getOrPut(hallId) {
        allStudentsShared
            .map { students -> students.filter { it.hallId == hallId } }
            .distinctUntilChanged()
            .shareIn(
                scope = repoScope,
                started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 10_000, replayExpirationMillis = 0),
                replay = 1
            )
    }

    suspend fun getAllStudentsOnce(): List<Student> {
        return try {
            studentsCol.get().await().documents.mapNotNull { docToStudent(it) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun verifyFirebaseConnection(): Pair<Boolean, String> {
        return try {
            val snap = studentsCol.get(Source.SERVER).await()
            _syncState.value = SyncState(
                isLiveFromServer = true,
                hasPendingWrites = snap.metadata.hasPendingWrites(),
                lastSyncedAt = System.currentTimeMillis(),
                errorMessage = null
            )
            val authState = if (AuthManager.isUserAuthenticated()) {
                "Firebase Auth active (${AuthManager.getCurrentUserEmail()})"
            } else {
                "Read synced (${snap.size()} students). Note: Admin Firebase Auth session not signed in."
            }
            true to "Connected to Firebase server ($authState)"
        } catch (e: Exception) {
            _syncState.value = _syncState.value.copy(
                isLiveFromServer = false,
                errorMessage = e.localizedMessage
            )
            false to (e.localizedMessage ?: "Failed to reach Firebase server")
        }
    }

    suspend fun getStudentById(id: String): Student? {
        return try {
            val doc = studentsCol.document(id).get().await()
            if (!doc.exists()) null else docToStudent(doc)
        } catch (e: Exception) {
            null
        }
    }

    suspend fun findStudentAtSeat(hallId: Int, seatNumber: Int): Student? {
        return try {
            val snapshot = studentsCol
                .whereEqualTo("hallId", hallId)
                .whereEqualTo("seatNumber", seatNumber)
                .get()
                .await()
            snapshot.documents.firstOrNull()?.let { docToStudent(it) }
        } catch (e: Exception) {
            null
        }
    }

    suspend fun addStudent(student: Student): String {
        val ref = studentsCol.add(studentToMap(student)).await()
        if (student.feeStatus == "PAID") {
            logPaymentRecordSafe(
                PaymentRecord(
                    studentId = ref.id,
                    studentName = student.name,
                    phone = student.phone,
                    hallId = student.hallId,
                    seatNumber = student.seatNumber,
                    amount = student.feeAmount,
                    paymentMode = student.paymentMode,
                    paidDate = student.feeLastPaidDate,
                    validUntilDate = ReminderEngine.getExpiryDateMillis(student),
                    type = "ADMISSION",
                    notes = "New Admission"
                )
            )
        }
        return ref.id
    }

    suspend fun updateStudent(student: Student, logMarkedPaid: Boolean = false) {
        studentsCol.document(student.id).set(studentToMap(student)).await()
        if (logMarkedPaid && student.feeStatus == "PAID") {
            logPaymentRecordSafe(
                PaymentRecord(
                    studentId = student.id,
                    studentName = student.name,
                    phone = student.phone,
                    hallId = student.hallId,
                    seatNumber = student.seatNumber,
                    amount = student.feeAmount,
                    paymentMode = student.paymentMode,
                    paidDate = student.feeLastPaidDate,
                    validUntilDate = ReminderEngine.getExpiryDateMillis(student),
                    type = "MARKED_PAID",
                    notes = "Fee Marked Paid"
                )
            )
        }
    }

    suspend fun renewStudentMembership(
        student: Student,
        amount: Int,
        paymentMode: String,
        paidDate: Long = System.currentTimeMillis()
    ) {
        val updated = student.copy(
            feeLastPaidDate = paidDate,
            feeStatus = "PAID",
            feeAmount = amount,
            paymentMode = paymentMode
        )
        updateStudent(updated)
        logPaymentRecordSafe(
            PaymentRecord(
                studentId = updated.id,
                studentName = updated.name,
                phone = updated.phone,
                hallId = updated.hallId,
                seatNumber = updated.seatNumber,
                amount = amount,
                paymentMode = paymentMode,
                paidDate = paidDate,
                validUntilDate = ReminderEngine.getExpiryDateMillis(updated),
                type = "RENEWAL",
                notes = "30-Day Monthly Renewal"
            )
        )
    }

    suspend fun deleteStudent(studentId: String) {
        studentsCol.document(studentId).delete().await()
    }

    /**
     * Permanently vacates a student's seat in Firestore and broadcasts notifications
     * to both ALL students (privacy-safe) and Admin so everyone knows the seat is now empty.
     */
    suspend fun vacateStudentSeat(student: Student, libraryName: String = "Swaraj Library") {
        studentsCol.document(student.id).delete().await()

        val hall = HallConfig.getHall(student.hallId)
        val seatLabel = String.format("%02d", student.seatNumber)
        val now = System.currentTimeMillis()

        // 1. Public notice for all students (privacy-safe: no departing student name)
        try {
            sendNotification(
                LibraryNotification(
                    title = "🟢 Seat Available • ${hall.name} (Seat $seatLabel)",
                    message = "Seat $seatLabel in ${hall.name} (${hall.seatType}, ${if (hall.hasAC) "AC" else "Non-AC"}, ₹${hall.monthlyFee}/mo) is now empty and open for admission! — $libraryName",
                    type = LibraryNotification.TYPE_SEAT_VACATED,
                    targetRole = LibraryNotification.ROLE_ALL,
                    hallId = hall.id,
                    seatNumber = student.seatNumber,
                    feeAmount = hall.monthlyFee,
                    createdAt = now
                )
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // 2. Admin notice including departing student name
        try {
            sendNotification(
                LibraryNotification(
                    title = "🪑 Seat Vacated • ${hall.name} (Seat $seatLabel)",
                    message = "${student.name} left Seat $seatLabel in ${hall.name} permanently. Seat is now marked empty across Admin & Student portals.",
                    type = LibraryNotification.TYPE_SEAT_VACATED,
                    targetRole = LibraryNotification.ROLE_ADMIN,
                    targetStudentId = student.id,
                    targetStudentName = student.name,
                    targetPhone = student.phone,
                    hallId = hall.id,
                    seatNumber = student.seatNumber,
                    feeAmount = hall.monthlyFee,
                    createdAt = now + 1
                )
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // ── Notifications CRUD & Real-Time Stream ─────

    private fun docToNotification(doc: com.google.firebase.firestore.DocumentSnapshot): LibraryNotification? {
        return try {
            val title = doc.getString("title") ?: ""
            val message = doc.getString("message") ?: ""
            if (title.isBlank() && message.isBlank()) return null
            LibraryNotification(
                id = doc.id,
                title = title,
                message = message,
                type = doc.getString("type") ?: LibraryNotification.TYPE_NOTICE,
                targetRole = doc.getString("targetRole") ?: LibraryNotification.ROLE_ALL,
                targetStudentId = doc.getString("targetStudentId") ?: "",
                targetStudentName = doc.getString("targetStudentName") ?: "",
                targetPhone = doc.getString("targetPhone") ?: "",
                hallId = (doc.getLong("hallId") ?: 0L).toInt(),
                seatNumber = (doc.getLong("seatNumber") ?: 0L).toInt(),
                feeAmount = (doc.getLong("feeAmount") ?: 0L).toInt(),
                createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
            )
        } catch (e: Exception) {
            null
        }
    }

    private val notificationsShared: SharedFlow<List<LibraryNotification>> = callbackFlow {
        var hasEmitted = false
        val listener = notificationsCol
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(500)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    if (!hasEmitted) trySend(emptyList())
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    hasEmitted = true
                    val list = snapshot.documents.mapNotNull { docToNotification(it) }
                    trySend(list)
                }
            }
        awaitClose { listener.remove() }
    }.shareIn(
        scope = repoScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 10_000, replayExpirationMillis = 0),
        replay = 1
    )

    fun getNotificationsFlow(): Flow<List<LibraryNotification>> = notificationsShared

    suspend fun getNotificationsOnce(): List<LibraryNotification> {
        return try {
            notificationsCol
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(500)
                .get()
                .await()
                .documents
                .mapNotNull { docToNotification(it) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun sendNotification(notification: LibraryNotification): String {
        val ref = notificationsCol.add(notificationToMap(notification)).await()
        return ref.id
    }

    /**
     * Sends multiple notifications atomically in Firestore WriteBatch chunks so bulk alerts across
     * hundreds of students finish in one fast round-trip instead of sequential writes.
     */
    suspend fun sendNotificationsBatch(notifications: List<LibraryNotification>): Result<Int> {
        if (notifications.isEmpty()) return Result.success(0)
        return try {
            notifications.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { notif ->
                    batch.set(notificationsCol.document(), notificationToMap(notif))
                }
                batch.commit().await()
            }
            Result.success(notifications.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun notificationToMap(notification: LibraryNotification): Map<String, Any> = mapOf(
        "title" to notification.title,
        "message" to notification.message,
        "type" to notification.type,
        "targetRole" to notification.targetRole,
        "targetStudentId" to notification.targetStudentId,
        "targetStudentName" to notification.targetStudentName,
        "targetPhone" to notification.targetPhone,
        "hallId" to notification.hallId,
        "seatNumber" to notification.seatNumber,
        "feeAmount" to notification.feeAmount,
        "createdAt" to notification.createdAt
    )

    /**
     * Deletes a single notice document from Firestore and returns a [Result] so callers can report failures.
     */
    suspend fun deleteNotification(notificationId: String): Result<Unit> {
        return try {
            require(notificationId.isNotBlank()) { "Notification ID is missing" }
            notificationsCol.document(notificationId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Deletes multiple notice documents in Firestore batches and returns the deleted count.
     */
    suspend fun deleteNotifications(notificationIds: Collection<String>): Result<Int> {
        val cleanIds = notificationIds.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return Result.success(0)
        return try {
            cleanIds.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id -> batch.delete(notificationsCol.document(id)) }
                batch.commit().await()
            }
            Result.success(cleanIds.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ── Payment Records (Revenue & Audit Trail) ───

    private fun docToPaymentRecord(doc: com.google.firebase.firestore.DocumentSnapshot): PaymentRecord? {
        return try {
            PaymentRecord(
                id = doc.id,
                studentId = doc.getString("studentId") ?: "",
                studentName = doc.getString("studentName") ?: "",
                phone = doc.getString("phone") ?: "",
                hallId = (doc.getLong("hallId") ?: 1L).toInt(),
                seatNumber = (doc.getLong("seatNumber") ?: 1L).toInt(),
                amount = (doc.getLong("amount") ?: 0L).toInt(),
                paymentMode = doc.getString("paymentMode") ?: "Cash",
                paidDate = doc.getLong("paidDate") ?: System.currentTimeMillis(),
                validUntilDate = doc.getLong("validUntilDate") ?: System.currentTimeMillis(),
                type = doc.getString("type") ?: "RENEWAL",
                notes = doc.getString("notes") ?: ""
            )
        } catch (e: Exception) {
            null
        }
    }

    private suspend fun logPaymentRecordSafe(record: PaymentRecord) {
        try {
            val map = mapOf(
                "studentId" to record.studentId,
                "studentName" to record.studentName,
                "phone" to record.phone,
                "hallId" to record.hallId,
                "seatNumber" to record.seatNumber,
                "amount" to record.amount,
                "paymentMode" to record.paymentMode,
                "paidDate" to record.paidDate,
                "validUntilDate" to record.validUntilDate,
                "type" to record.type,
                "notes" to record.notes
            )
            paymentsCol.add(map).await()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private val paymentRecordsShared: SharedFlow<List<PaymentRecord>> = callbackFlow {
        var hasEmitted = false
        val listener = paymentsCol
            .orderBy("paidDate", Query.Direction.DESCENDING)
            .limit(1000)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    if (!hasEmitted) trySend(emptyList())
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    hasEmitted = true
                    val list = snapshot.documents.mapNotNull { docToPaymentRecord(it) }
                    trySend(list)
                }
            }
        awaitClose { listener.remove() }
    }.shareIn(
        scope = repoScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 3_000, replayExpirationMillis = 0),
        replay = 1
    )

    fun getPaymentRecordsFlow(): Flow<List<PaymentRecord>> = paymentRecordsShared

    // ── Library Settings ──────────────────────────

    private val librarySettingsShared: SharedFlow<LibrarySettings> = callbackFlow {
        var hasEmitted = false
        val listener = librarySettingsDoc.addSnapshotListener { snapshot, error ->
            if (error != null || snapshot == null || !snapshot.exists()) {
                if (!hasEmitted || snapshot?.exists() == false) {
                    trySend(LibrarySettings())
                }
                return@addSnapshotListener
            }
            hasEmitted = true
            val rawUpi = snapshot.getString("upiId") ?: ""
            val safeUpi = if (SecurityGuard.isValidUpiId(rawUpi)) SecurityGuard.normalizeUpiId(rawUpi) else ""
            trySend(
                LibrarySettings(
                    libraryName = snapshot.getString("libraryName") ?: "Swaraj Library",
                    adminPhone = snapshot.getString("adminPhone") ?: "",
                    reminderDaysBefore = (snapshot.getLong("reminderDaysBefore") ?: 3L).toInt(),
                    upiId = safeUpi,
                    updatedAt = snapshot.getLong("updatedAt") ?: 0L
                )
            )
        }
        awaitClose { listener.remove() }
    }.shareIn(
        scope = repoScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 10_000, replayExpirationMillis = 0),
        replay = 1
    )

    fun getLibrarySettingsFlow(): Flow<LibrarySettings> = librarySettingsShared

    suspend fun getLibrarySettingsOnce(): LibrarySettings {
        return try {
            val doc = librarySettingsDoc.get().await()
            if (!doc.exists()) {
                LibrarySettings()
            } else {
                val rawUpi = doc.getString("upiId") ?: ""
                val safeUpi = if (SecurityGuard.isValidUpiId(rawUpi)) SecurityGuard.normalizeUpiId(rawUpi) else ""
                LibrarySettings(
                    libraryName = doc.getString("libraryName") ?: "Swaraj Library",
                    adminPhone = doc.getString("adminPhone") ?: "",
                    reminderDaysBefore = (doc.getLong("reminderDaysBefore") ?: 3L).toInt(),
                    upiId = safeUpi,
                    updatedAt = doc.getLong("updatedAt") ?: 0L
                )
            }
        } catch (e: Exception) {
            LibrarySettings()
        }
    }

    suspend fun updateLibrarySettings(
        context: Context,
        currentPassword: String,
        settings: LibrarySettings
    ): Result<Unit> {
        val cleanUpi = SecurityGuard.normalizeUpiId(settings.upiId)
        if (!SecurityGuard.isValidUpiId(cleanUpi)) {
            return Result.failure(IllegalArgumentException("Invalid UPI ID format (expected e.g. name@okaxis)"))
        }
        if (!AuthManager.isUserAuthenticated()) {
            return Result.failure(SecurityException("Active Firebase Auth Admin session required"))
        }

        val reauth = AuthManager.reauthenticateCurrentAdmin(
            email = AuthManager.getCurrentUserEmail().ifBlank { AuthManager.defaultAdminEmail },
            currentPassword = currentPassword
        )
        if (reauth.isFailure) {
            return Result.failure(reauth.exceptionOrNull() ?: SecurityException("Password verification failed"))
        }

        val previous = getLibrarySettingsOnce()
        val now = System.currentTimeMillis()
        val cleanPhone = settings.adminPhone.trim()
        val cleanName = settings.libraryName.trim().ifBlank { "Swaraj Library" }
        val cleanReminder = settings.reminderDaysBefore.coerceIn(1, 30)

        return try {
            librarySettingsDoc.set(
                mapOf(
                    "libraryName" to cleanName,
                    "adminPhone" to cleanPhone,
                    "reminderDaysBefore" to cleanReminder,
                    "upiId" to cleanUpi,
                    "updatedAt" to now
                )
            ).await()

            SecureVault.setTrustedUpi(context, cleanUpi)
            logSecurityAuditSafe(
                eventType = "SETTINGS_UPDATED",
                summary = if (previous.upiId != cleanUpi) {
                    "Admin updated UPI ID & library settings"
                } else {
                    "Admin verified/updated library settings"
                },
                previousUpiMasked = SecurityGuard.maskUpiId(previous.upiId),
                newUpiMasked = SecurityGuard.maskUpiId(cleanUpi),
                createdAt = now
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun pinExistingCloudUpiWithPassword(
        context: Context,
        currentPassword: String,
        cloudUpiId: String
    ): Result<Unit> {
        val cleanUpi = SecurityGuard.normalizeUpiId(cloudUpiId)
        if (!SecurityGuard.isValidUpiId(cleanUpi)) {
            return Result.failure(IllegalArgumentException("Cannot pin malformed UPI ID"))
        }
        val reauth = AuthManager.reauthenticateCurrentAdmin(
            email = AuthManager.getCurrentUserEmail().ifBlank { AuthManager.defaultAdminEmail },
            currentPassword = currentPassword
        )
        if (reauth.isFailure) {
            return Result.failure(reauth.exceptionOrNull() ?: SecurityException("Password verification failed"))
        }
        SecureVault.setTrustedUpi(context, cleanUpi)
        logSecurityAuditSafe(
            eventType = "UPI_VERIFIED",
            summary = "Admin verified and pinned cloud UPI fingerprint on device",
            previousUpiMasked = SecurityGuard.maskUpiId(cleanUpi),
            newUpiMasked = SecurityGuard.maskUpiId(cleanUpi)
        )
        return Result.success(Unit)
    }

    private suspend fun logSecurityAuditSafe(
        eventType: String,
        summary: String,
        previousUpiMasked: String = "",
        newUpiMasked: String = "",
        createdAt: Long = System.currentTimeMillis()
    ) {
        try {
            val actor = AuthManager.getCurrentUserEmail().ifBlank { AuthManager.defaultAdminEmail }
            securityAuditCol.add(
                mapOf(
                    "eventType" to eventType,
                    "summary" to summary,
                    "previousUpiMasked" to previousUpiMasked,
                    "newUpiMasked" to newUpiMasked,
                    "actorEmail" to actor,
                    "createdAt" to createdAt
                )
            ).await()
        } catch (_: Exception) {
        }
    }

    private val securityAuditLogsShared: SharedFlow<List<SecurityAuditLog>> = callbackFlow {
        var hasEmitted = false
        val listener = securityAuditCol
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(20)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    if (!hasEmitted) trySend(emptyList())
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    hasEmitted = true
                    val list = snapshot.documents.mapNotNull { doc ->
                        try {
                            SecurityAuditLog(
                                id = doc.id,
                                eventType = doc.getString("eventType") ?: "",
                                summary = doc.getString("summary") ?: "",
                                previousUpiMasked = doc.getString("previousUpiMasked") ?: "",
                                newUpiMasked = doc.getString("newUpiMasked") ?: "",
                                actorEmail = doc.getString("actorEmail") ?: "",
                                createdAt = doc.getLong("createdAt") ?: 0L
                            )
                        } catch (_: Exception) {
                            null
                        }
                    }
                    trySend(list)
                }
            }
        awaitClose { listener.remove() }
    }.shareIn(
        scope = repoScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 3_000, replayExpirationMillis = 0),
        replay = 1
    )

    fun getSecurityAuditLogsFlow(): Flow<List<SecurityAuditLog>> = securityAuditLogsShared

    // ── Status & Days (delegated to ReminderEngine) ─

    fun getExpiryDateMillis(student: Student): Long =
        ReminderEngine.getExpiryDateMillis(student)

    fun getDaysRemaining(student: Student): Int =
        ReminderEngine.getDaysRemaining(student)

    fun getStudentStatus(student: Student): StudentStatus =
        ReminderEngine.getStudentStatus(student)

    fun getFeePaymentStatus(student: Student): FeePaymentStatus {
        return if (student.feeStatus == "PAID") FeePaymentStatus.PAID else FeePaymentStatus.PENDING
    }

    // ── Admin Auth (Strictly Firebase Auth Server-Verified) ──

    suspend fun verifyAdminLogin(
        context: Context,
        email: String,
        enteredPassword: String
    ): Result<Boolean> {
        if (!AuthManager.isAuthorizedAdminEmail(email)) {
            return Result.failure(Exception(AuthManager.unauthorizedEmailMessage()))
        }
        val trimmed = enteredPassword.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(Exception("Please enter the admin password"))
        }

        val lockoutMs = SecurityGuard.calculateLockoutRemainingMs(
            failedCount = SecureVault.getFailedLoginCount(context),
            lastFailedAtMs = SecureVault.getLastFailedLoginAt(context)
        )
        if (lockoutMs > 0L) {
            val waitSec = ((lockoutMs + 999L) / 1000L).toInt()
            return Result.failure(Exception("Too many failed login attempts. Try again in ${waitSec}s."))
        }

        val authResult = AuthManager.signInAdmin(email = email, password = trimmed)
        return if (authResult.isSuccess) {
            SecureVault.resetFailedAdminLogins(context)
            AuthManager.setAdminLoggedIn(context, true)
            Result.success(true)
        } else {
            val errMsg = authResult.exceptionOrNull()?.localizedMessage ?: "Incorrect admin password"
            if (!AuthManager.isFirebaseConfigMissingError(errMsg)) {
                val failures = SecureVault.recordFailedAdminLogin(context)
                val remainingBeforeLock = (SecurityGuard.MAX_FAILED_ATTEMPTS_TIER1 - failures).coerceAtLeast(0)
                if (remainingBeforeLock in 1..2) {
                    return Result.failure(Exception("$errMsg ($remainingBeforeLock attempt(s) left before temporary lock)"))
                }
            }
            Result.failure(Exception(errMsg))
        }
    }

    suspend fun changeAdminPassword(
        context: Context,
        email: String,
        currentPassword: String,
        newPassword: String
    ): Result<Boolean> {
        if (!AuthManager.isAuthorizedAdminEmail(email)) {
            return Result.failure(Exception(AuthManager.unauthorizedEmailMessage()))
        }
        val inputErr = AuthManager.validatePasswordChangeInputs(currentPassword, newPassword, newPassword)
        if (inputErr != null) {
            return Result.failure(Exception(inputErr))
        }

        val trimmedCur = currentPassword.trim()
        val trimmedNew = newPassword.trim()

        val authUpdateResult = AuthManager.reauthenticateAndUpdatePassword(email, trimmedCur, trimmedNew)
        if (authUpdateResult.isFailure) {
            return Result.failure(
                authUpdateResult.exceptionOrNull() ?: Exception("Previous password verification failed")
            )
        }

        logSecurityAuditSafe(
            eventType = "PASSWORD_CHANGED",
            summary = "Admin password updated via Firebase Auth re-authentication"
        )
        return Result.success(true)
    }
}

enum class StudentStatus { ACTIVE, EXPIRING_SOON, EXPIRING_TODAY, EXPIRED }

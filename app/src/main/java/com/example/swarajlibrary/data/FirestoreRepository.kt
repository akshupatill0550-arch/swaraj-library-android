package com.example.swarajlibrary.data

import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

class FirestoreRepository {

    private val db = Firebase.firestore
    private val studentsCol = db.collection("students")
    private val settingsDoc = db.collection("settings").document("admin")

    val defaultPassword = "7588@"

    // ── Helpers ───────────────────────────────────

    private fun docToStudent(doc: com.google.firebase.firestore.DocumentSnapshot): Student? {
        return try {
            Student(
                id = doc.id,
                name = doc.getString("name") ?: "",
                phone = doc.getString("phone") ?: "",
                hallId = (doc.getLong("hallId") ?: 1L).toInt(),
                seatNumber = (doc.getLong("seatNumber") ?: 1L).toInt(),
                admissionDate = doc.getLong("admissionDate") ?: System.currentTimeMillis(),
                feeLastPaidDate = doc.getLong("feeLastPaidDate") ?: System.currentTimeMillis(),
                notes = doc.getString("notes") ?: "",
                feeAmount = (doc.getLong("feeAmount") ?: 800L).toInt(),
                feeStatus = doc.getString("feeStatus") ?: "PAID"
            )
        } catch (e: Exception) { null }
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
        "feeStatus" to student.feeStatus
    )

    // ── Students CRUD ─────────────────────────────

    fun getAllStudents(): Flow<List<Student>> = callbackFlow {
        val listener = studentsCol.addSnapshotListener { snapshot, error ->
            if (error != null) {
                trySend(emptyList())
                return@addSnapshotListener
            }
            val list = snapshot?.documents?.mapNotNull { docToStudent(it) } ?: emptyList()
            trySend(list)
        }
        awaitClose { listener.remove() }
    }

    fun getStudentsByHall(hallId: Int): Flow<List<Student>> = callbackFlow {
        val listener = studentsCol.whereEqualTo("hallId", hallId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snapshot?.documents?.mapNotNull { docToStudent(it) } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun getStudentById(id: String): Student? {
        return try {
            val doc = studentsCol.document(id).get().await()
            if (!doc.exists()) null else docToStudent(doc)
        } catch (e: Exception) { null }
    }

    suspend fun addStudent(student: Student): String {
        val ref = studentsCol.add(studentToMap(student)).await()
        return ref.id
    }

    suspend fun updateStudent(student: Student) {
        studentsCol.document(student.id).set(studentToMap(student)).await()
    }

    suspend fun deleteStudent(studentId: String) {
        studentsCol.document(studentId).delete().await()
    }

    // ── Status & Days ─────────────────────────────

    private fun toMidnight(millis: Long): Long {
        return java.util.Calendar.getInstance().apply {
            timeInMillis = millis
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun getExpiryDateMillis(student: Student): Long =
        toMidnight(student.feeLastPaidDate) + TimeUnit.DAYS.toMillis(30)

    fun getDaysRemaining(student: Student): Int {
        val todayMidnight = toMidnight(System.currentTimeMillis())
        val expiryMidnight = getExpiryDateMillis(student)
        return ((expiryMidnight - todayMidnight) / TimeUnit.DAYS.toMillis(1)).toInt()
    }

    fun getStudentStatus(student: Student): StudentStatus {
        val days = getDaysRemaining(student)
        return when {
            days < 0  -> StudentStatus.EXPIRED
            days == 0 -> StudentStatus.EXPIRING_TODAY
            days <= 2 -> StudentStatus.EXPIRING_SOON
            else      -> StudentStatus.ACTIVE
        }
    }

    fun getFeePaymentStatus(student: Student): FeePaymentStatus {
        return if (student.feeStatus == "PAID") FeePaymentStatus.PAID else FeePaymentStatus.PENDING
    }

    // ── Admin Auth ────────────────────────────────

    suspend fun getAdminPasswordHash(): String {
        return try {
            val doc = settingsDoc.get().await()
            val savedHash = doc.getString("passwordHash")
            if (savedHash.isNullOrBlank()) {
                val defaultHash = AuthManager.hashPassword(defaultPassword)
                settingsDoc.set(mapOf("passwordHash" to defaultHash)).await()
                defaultHash
            } else {
                savedHash
            }
        } catch (e: Exception) {
            AuthManager.hashPassword(defaultPassword)
        }
    }

    suspend fun updateAdminPassword(newPassword: String) {
        settingsDoc.set(mapOf("passwordHash" to AuthManager.hashPassword(newPassword))).await()
    }

    suspend fun clearAllNotificationsFromFirestore() {
        try {
            val snapshot = db.collection("notifications").get().await()
            for (doc in snapshot.documents) {
                doc.reference.delete().await()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

enum class StudentStatus { ACTIVE, EXPIRING_SOON, EXPIRING_TODAY, EXPIRED }

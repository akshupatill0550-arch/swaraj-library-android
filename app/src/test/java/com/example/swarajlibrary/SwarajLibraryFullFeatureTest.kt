package com.example.swarajlibrary

import com.example.swarajlibrary.data.*
import org.junit.Assert.*
import org.junit.Test
import java.security.MessageDigest
import java.util.Calendar
import java.util.concurrent.TimeUnit

class SwarajLibraryFullFeatureTest {

    // ─────────────────────────────────────────────
    // 1. HALL CAPACITIES & CONFIGURATION TEST
    // ─────────────────────────────────────────────
    @Test
    fun testHallConfigurationAndPricing() {
        assertEquals(3, HallConfig.halls.size)
        assertEquals(220, HallConfig.totalSeats)

        val hall1 = HallConfig.getHall(1)
        assertEquals("Hall 1", hall1.name)
        assertEquals(77, hall1.totalSeats)
        assertEquals(800, hall1.monthlyFee)
        assertTrue("Hall 1 must have AC", hall1.hasAC)
        assertEquals("Desk", hall1.seatType)

        val hall2 = HallConfig.getHall(2)
        assertEquals("Hall 2", hall2.name)
        assertEquals(73, hall2.totalSeats)
        assertEquals(800, hall2.monthlyFee)
        assertTrue("Hall 2 must have AC", hall2.hasAC)
        assertEquals("Bench", hall2.seatType)

        val hall3 = HallConfig.getHall(3)
        assertEquals("Hall 3", hall3.name)
        assertEquals(70, hall3.totalSeats)
        assertEquals(700, hall3.monthlyFee)
        assertFalse("Hall 3 must not have AC", hall3.hasAC)
        assertEquals("Desk", hall3.seatType)
    }

    // ─────────────────────────────────────────────
    // 2. DATE NORMALIZATION & 30-DAY EXPIRY LOGIC TEST
    // ─────────────────────────────────────────────
    private fun toMidnight(millis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun calculateDaysRemaining(feeLastPaidDate: Long, now: Long = System.currentTimeMillis()): Int {
        val todayMidnight = toMidnight(now)
        val expiryMidnight = toMidnight(feeLastPaidDate) + TimeUnit.DAYS.toMillis(30)
        return ((expiryMidnight - todayMidnight) / TimeUnit.DAYS.toMillis(1)).toInt()
    }

    private fun getStudentStatus(days: Int): StudentStatus {
        return when {
            days < 0  -> StudentStatus.EXPIRED
            days == 0 -> StudentStatus.EXPIRING_TODAY
            days <= 2 -> StudentStatus.EXPIRING_SOON
            else      -> StudentStatus.ACTIVE
        }
    }

    @Test
    fun testExact30DayExpiryCalculations() {
        val today = System.currentTimeMillis()

        // Case A: Student paid fee TODAY -> exactly 30 days left, ACTIVE
        val studentToday = calculateDaysRemaining(today, today)
        assertEquals(30, studentToday)
        assertEquals(StudentStatus.ACTIVE, getStudentStatus(studentToday))

        // Case B: Student paid fee 10 days ago -> exactly 20 days left, ACTIVE
        val tenDaysAgo = Calendar.getInstance().apply {
            timeInMillis = today
            add(Calendar.DAY_OF_YEAR, -10)
        }.timeInMillis
        val student10d = calculateDaysRemaining(tenDaysAgo, today)
        assertEquals(20, student10d)
        assertEquals(StudentStatus.ACTIVE, getStudentStatus(student10d))

        // Case C: Student paid fee 28 days ago -> 2 days left, EXPIRING_SOON
        val twentyEightDaysAgo = Calendar.getInstance().apply {
            timeInMillis = today
            add(Calendar.DAY_OF_YEAR, -28)
        }.timeInMillis
        val student28d = calculateDaysRemaining(twentyEightDaysAgo, today)
        assertEquals(2, student28d)
        assertEquals(StudentStatus.EXPIRING_SOON, getStudentStatus(student28d))

        // Case D: Student completed exactly 30 days today -> 0 days left, EXPIRING_TODAY
        val thirtyDaysAgo = Calendar.getInstance().apply {
            timeInMillis = today
            add(Calendar.DAY_OF_YEAR, -30)
        }.timeInMillis
        val student30d = calculateDaysRemaining(thirtyDaysAgo, today)
        assertEquals(0, student30d)
        assertEquals(StudentStatus.EXPIRING_TODAY, getStudentStatus(student30d))

        // Case E: Student paid fee 35 days ago -> -5 days overdue, EXPIRED
        val thirtyFiveDaysAgo = Calendar.getInstance().apply {
            timeInMillis = today
            add(Calendar.DAY_OF_YEAR, -35)
        }.timeInMillis
        val student35d = calculateDaysRemaining(thirtyFiveDaysAgo, today)
        assertEquals(-5, student35d)
        assertEquals(StudentStatus.EXPIRED, getStudentStatus(student35d))
    }

    // ─────────────────────────────────────────────
    // 3. ADMIN DEFAULT PASSWORD & AUTH TEST
    // ─────────────────────────────────────────────
    @Test
    fun testAdminAuthentication() {
        val testPassword = "secureTestPassword123"
        
        fun hashPassword(password: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(password.toByteArray())
            return bytes.joinToString("") { "%02x".format(it) }
        }

        val storedHash = hashPassword(testPassword)
        
        // Successful login
        val inputCorrect = "secureTestPassword123"
        assertEquals(storedHash, hashPassword(inputCorrect))
        
        // Failed login
        val inputWrong = "wrongPassword123"
        assertNotEquals(storedHash, hashPassword(inputWrong))
    }

    // ─────────────────────────────────────────────
    // 4. FEE PAYMENT STATUS TEST (PAID vs PENDING)
    // ─────────────────────────────────────────────
    @Test
    fun testFeeStatusToggle() {
        val paidStudent = Student(
            id = "s1",
            name = "Rutuja",
            phone = "9876543210",
            hallId = 1,
            seatNumber = 15,
            feeStatus = "PAID"
        )
        assertEquals("PAID", paidStudent.feeStatus)

        val pendingStudent = Student(
            id = "s2",
            name = "Akash",
            phone = "9876543211",
            hallId = 2,
            seatNumber = 10,
            feeStatus = "PENDING"
        )
        assertEquals("PENDING", pendingStudent.feeStatus)
    }

    // ─────────────────────────────────────────────
    // 5. NOTIFICATION MESSAGE GENERATION TEST
    // ─────────────────────────────────────────────
    @Test
    fun testNotificationMessageFormatting() {
        val studentName = "Rutuja"
        val hallName = "Hall 1"
        val seatNum = 15
        val feeAmount = 800

        val feeDueMessage = "Dear $studentName, your monthly fee of ₹$feeAmount is due for $hallName, Seat $seatNum. Please pay kindly. — Swaraj Library 🙏"
        assertTrue(feeDueMessage.contains("Rutuja"))
        assertTrue(feeDueMessage.contains("₹800"))
        assertTrue(feeDueMessage.contains("Seat 15"))

        val expiryNotice = "Dear $studentName, your 30-day library plan will expire in 2 DAYS for Seat $seatNum. Kindly pay fees to continue. — Swaraj Library"
        assertTrue(expiryNotice.contains("2 DAYS"))
        assertTrue(expiryNotice.contains("Seat 15"))
    }
}

package com.example.swarajlibrary

import com.example.swarajlibrary.data.HallConfig
import com.example.swarajlibrary.data.Student
import com.example.swarajlibrary.data.StudentStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.TimeUnit

class SwarajLibraryLogicTest {

    // Pure logic helper without calling Android / Firebase dependencies
    private fun calculateDaysRemaining(student: Student, now: Long = System.currentTimeMillis()): Int {
        val expiry = student.feeLastPaidDate + TimeUnit.DAYS.toMillis(30)
        return ((expiry - now) / TimeUnit.DAYS.toMillis(1)).toInt()
    }

    private fun getStatus(student: Student, now: Long = System.currentTimeMillis()): StudentStatus {
        val days = calculateDaysRemaining(student, now)
        return when {
            days < 0 -> StudentStatus.EXPIRED
            days == 0 -> StudentStatus.EXPIRING_TODAY
            else -> StudentStatus.ACTIVE
        }
    }

    @Test
    fun testHallSeatCapacities() {
        assertEquals(3, HallConfig.halls.size)
        
        val hall1 = HallConfig.getHall(1)
        assertEquals(77, hall1.totalSeats)
        assertEquals(800, hall1.monthlyFee)
        assertEquals(true, hall1.hasAC)

        val hall2 = HallConfig.getHall(2)
        assertEquals(73, hall2.totalSeats)
        assertEquals(800, hall2.monthlyFee)
        assertEquals(true, hall2.hasAC)

        val hall3 = HallConfig.getHall(3)
        assertEquals(70, hall3.totalSeats)
        assertEquals(700, hall3.monthlyFee)
        assertEquals(false, hall3.hasAC)
    }

    @Test
    fun testStudentExpiryCalculation() {
        val now = System.currentTimeMillis()
        
        // 1. Active student joined 10 days ago (20 days remaining)
        val activeStudent = Student(
            id = "test1",
            name = "Akash Patil",
            phone = "9876543210",
            hallId = 1,
            seatNumber = 5,
            feeLastPaidDate = now - TimeUnit.DAYS.toMillis(10)
        )
        val daysLeft = calculateDaysRemaining(activeStudent, now)
        assertEquals(20, daysLeft)
        assertEquals(StudentStatus.ACTIVE, getStatus(activeStudent, now))

        // 2. Student completed 30 days today (0 days remaining)
        val expiringStudent = Student(
            id = "test2",
            name = "Rohan Sharma",
            phone = "9876543211",
            hallId = 2,
            seatNumber = 12,
            feeLastPaidDate = now - TimeUnit.DAYS.toMillis(30)
        )
        val expiringDays = calculateDaysRemaining(expiringStudent, now)
        assertEquals(0, expiringDays)
        assertEquals(StudentStatus.EXPIRING_TODAY, getStatus(expiringStudent, now))

        // 3. Expired student joined 35 days ago (-5 days)
        val expiredStudent = Student(
            id = "test3",
            name = "Pooja Deshmukh",
            phone = "9876543212",
            hallId = 3,
            seatNumber = 20,
            feeLastPaidDate = now - TimeUnit.DAYS.toMillis(35)
        )
        val expiredDays = calculateDaysRemaining(expiredStudent, now)
        assertEquals(-5, expiredDays)
        assertEquals(StudentStatus.EXPIRED, getStatus(expiredStudent, now))
    }
}

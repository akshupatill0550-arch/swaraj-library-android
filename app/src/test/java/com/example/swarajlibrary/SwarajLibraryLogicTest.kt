package com.example.swarajlibrary

import com.example.swarajlibrary.data.AlertSeverity
import com.example.swarajlibrary.data.HallConfig
import com.example.swarajlibrary.data.ReminderEngine
import com.example.swarajlibrary.data.Student
import com.example.swarajlibrary.data.StudentStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class SwarajLibraryLogicTest {

    @Test
    fun testHallSeatCapacities() {
        assertEquals(5, HallConfig.halls.size)
        assertEquals(358, HallConfig.totalSeats)

        val hall1 = HallConfig.getHall(1)
        assertEquals(77, hall1.totalSeats)
        assertEquals(800, hall1.monthlyFee)
        assertEquals(true, hall1.hasAC)

        val hall2 = HallConfig.getHall(2)
        assertEquals(73, hall2.totalSeats)
        assertEquals(800, hall2.monthlyFee)
        assertEquals(true, hall2.hasAC)

        val hall3 = HallConfig.getHall(3)
        assertEquals(84, hall3.totalSeats)
        assertEquals(800, hall3.monthlyFee)
        assertEquals(false, hall3.hasAC)

        val hall4 = HallConfig.getHall(4)
        assertEquals("Hall 4", hall4.name)
        assertEquals(70, hall4.totalSeats)
        assertEquals(700, hall4.monthlyFee)
        assertEquals(false, hall4.hasAC)

        val hall5 = HallConfig.getHall(5)
        assertEquals("Hall 5", hall5.name)
        assertEquals(54, hall5.totalSeats)
        assertEquals(800, hall5.monthlyFee)
        assertEquals(false, hall5.hasAC)
    }

    @Test
    fun testStudentExpiryCalculation() {
        val now = ReminderEngine.toMidnight(System.currentTimeMillis())

        // 1. Active student joined 10 days ago (20 days remaining)
        val activeStudent = Student(
            id = "test1",
            name = "Akash Patil",
            phone = "9876543210",
            hallId = 1,
            seatNumber = 5,
            feeLastPaidDate = now - TimeUnit.DAYS.toMillis(10)
        )
        assertEquals(20, ReminderEngine.getDaysRemaining(activeStudent, now))
        assertEquals(StudentStatus.ACTIVE, ReminderEngine.getStudentStatus(activeStudent, now))

        // 2. Student completed 30 days today (0 days remaining)
        val expiringStudent = Student(
            id = "test2",
            name = "Rohan Sharma",
            phone = "9876543211",
            hallId = 2,
            seatNumber = 12,
            feeLastPaidDate = now - TimeUnit.DAYS.toMillis(30)
        )
        assertEquals(0, ReminderEngine.getDaysRemaining(expiringStudent, now))
        assertEquals(StudentStatus.EXPIRING_TODAY, ReminderEngine.getStudentStatus(expiringStudent, now))

        // 3. Expired student joined 35 days ago (-5 days)
        val expiredStudent = Student(
            id = "test3",
            name = "Pooja Deshmukh",
            phone = "9876543212",
            hallId = 5,
            seatNumber = 20,
            feeLastPaidDate = now - TimeUnit.DAYS.toMillis(35)
        )
        assertEquals(-5, ReminderEngine.getDaysRemaining(expiredStudent, now))
        assertEquals(StudentStatus.EXPIRED, ReminderEngine.getStudentStatus(expiredStudent, now))

        val alerts = ReminderEngine.generateAlerts(
            listOf(activeStudent, expiringStudent, expiredStudent),
            reminderDaysBefore = 3,
            nowMillis = now
        )
        assertEquals(2, alerts.size)
        assertEquals(AlertSeverity.CRITICAL, alerts[0].severity)
        assertEquals("EXPIRED", alerts[0].alertCategory)
        assertEquals(AlertSeverity.WARNING, alerts[1].severity)
        assertTrue(alerts[1].adminMessage.contains("Seat 12"))
    }
}

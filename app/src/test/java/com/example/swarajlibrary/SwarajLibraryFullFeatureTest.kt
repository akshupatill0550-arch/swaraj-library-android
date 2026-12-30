package com.example.swarajlibrary

import com.example.swarajlibrary.data.*
import com.example.swarajlibrary.notifications.DevicePreferences
import com.example.swarajlibrary.security.SecurityGuard
import com.example.swarajlibrary.security.UpiIntegrityStatus
import com.example.swarajlibrary.ui.Screen
import com.example.swarajlibrary.ui.resolveSavedPortalDestination
import org.junit.Assert.*
import org.junit.Test
import java.security.MessageDigest
import java.util.Calendar
import java.util.concurrent.TimeUnit

class SwarajLibraryFullFeatureTest {

    // ─────────────────────────────────────────────
    // 1. HALL CAPACITIES & CONFIGURATION TEST (HALLS 1-5)
    // ─────────────────────────────────────────────
    @Test
    fun testHallConfigurationAndPricing() {
        assertEquals(5, HallConfig.halls.size)
        assertEquals(358, HallConfig.totalSeats)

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
        assertEquals("Desk", hall2.seatType)

        val hall3 = HallConfig.getHall(3)
        assertEquals("Hall 3", hall3.name)
        assertEquals(84, hall3.totalSeats)
        assertEquals(800, hall3.monthlyFee)
        assertFalse("Hall 3 must not have AC", hall3.hasAC)
        assertEquals("Desk", hall3.seatType)

        val hall4 = HallConfig.getHall(4)
        assertEquals("Hall 4", hall4.name)
        assertEquals(70, hall4.totalSeats)
        assertEquals(700, hall4.monthlyFee)
        assertFalse("Hall 4 must not have AC", hall4.hasAC)
        assertEquals("Desk", hall4.seatType)

        val hall5 = HallConfig.getHall(5)
        assertEquals("Hall 5", hall5.name)
        assertEquals(54, hall5.totalSeats)
        assertEquals(800, hall5.monthlyFee)
        assertFalse("Hall 5 must not have AC", hall5.hasAC)
        assertEquals("Desk", hall5.seatType)
    }

    // ─────────────────────────────────────────────
    // 2. DATE NORMALIZATION & 30-DAY EXPIRY LOGIC TEST
    // ─────────────────────────────────────────────
    @Test
    fun testExact30DayExpiryCalculations() {
        val today = System.currentTimeMillis()

        // Case A: Student paid fee TODAY -> exactly 30 days left, ACTIVE
        val studentToday = Student(id = "a", feeLastPaidDate = today)
        assertEquals(30, ReminderEngine.getDaysRemaining(studentToday, today))
        assertEquals(StudentStatus.ACTIVE, ReminderEngine.getStudentStatus(studentToday, today))

        // Case B: Student paid fee 10 days ago -> exactly 20 days left, ACTIVE
        val tenDaysAgo = Calendar.getInstance().apply {
            timeInMillis = today
            add(Calendar.DAY_OF_YEAR, -10)
        }.timeInMillis
        val student10d = Student(id = "b", feeLastPaidDate = tenDaysAgo)
        assertEquals(20, ReminderEngine.getDaysRemaining(student10d, today))
        assertEquals(StudentStatus.ACTIVE, ReminderEngine.getStudentStatus(student10d, today))

        // Case C: Student paid fee 28 days ago -> 2 days left, EXPIRING_SOON
        val twentyEightDaysAgo = Calendar.getInstance().apply {
            timeInMillis = today
            add(Calendar.DAY_OF_YEAR, -28)
        }.timeInMillis
        val student28d = Student(id = "c", feeLastPaidDate = twentyEightDaysAgo)
        assertEquals(2, ReminderEngine.getDaysRemaining(student28d, today))
        assertEquals(StudentStatus.EXPIRING_SOON, ReminderEngine.getStudentStatus(student28d, today))

        // Case D: Student completed exactly 30 days today -> 0 days left, EXPIRING_TODAY
        val thirtyDaysAgo = Calendar.getInstance().apply {
            timeInMillis = today
            add(Calendar.DAY_OF_YEAR, -30)
        }.timeInMillis
        val student30d = Student(id = "d", feeLastPaidDate = thirtyDaysAgo)
        assertEquals(0, ReminderEngine.getDaysRemaining(student30d, today))
        assertEquals(StudentStatus.EXPIRING_TODAY, ReminderEngine.getStudentStatus(student30d, today))

        // Case E: Student paid fee 35 days ago -> -5 days overdue, EXPIRED
        val thirtyFiveDaysAgo = Calendar.getInstance().apply {
            timeInMillis = today
            add(Calendar.DAY_OF_YEAR, -35)
        }.timeInMillis
        val student35d = Student(id = "e", feeLastPaidDate = thirtyFiveDaysAgo)
        assertEquals(-5, ReminderEngine.getDaysRemaining(student35d, today))
        assertEquals(StudentStatus.EXPIRED, ReminderEngine.getStudentStatus(student35d, today))
    }

    // ─────────────────────────────────────────────
    // 3. ADMIN AUTH & SECURITY GUARD TEST (NO HARDCODED PASSWORD IN APK)
    // ─────────────────────────────────────────────
    @Test
    fun testAdminAuthValidationAndNoHardcodedSecret() {
        fun sha256(text: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
            return bytes.joinToString("") { "%02x".format(it) }
        }

        val sampleSecret = "StrongPass@2026"
        assertEquals(sha256(sampleSecret), AuthManager.hashPassword(sampleSecret))
        assertNotEquals(AuthManager.hashPassword("wrongPass"), AuthManager.hashPassword(sampleSecret))

        assertTrue(AuthManager.isAuthorizedAdminEmail("admin"))
        assertTrue(AuthManager.isAuthorizedAdminEmail("admin@swarajlibrary.com"))
        assertTrue(AuthManager.isAuthorizedAdminEmail("akshupatill0550@gmail.com"))
        assertTrue(AuthManager.isAuthorizedAdminEmail("  AKSHUPATILL0550@GMAIL.COM  "))
        assertFalse(AuthManager.isAuthorizedAdminEmail("other@gmail.com"))
        assertFalse(AuthManager.isAuthorizedAdminEmail("hacker@evil.com"))
        assertFalse(AuthManager.isAuthorizedAdminEmail("akshupatill0550+tag@gmail.com"))

        assertNotNull(AuthManager.validatePasswordChangeInputs("", "StrongNew123!", "StrongNew123!"))
        assertNotNull(AuthManager.validatePasswordChangeInputs(sampleSecret, "short7!", "short7!"))
        assertNotNull(AuthManager.validatePasswordChangeInputs(sampleSecret, "StrongNew123!", "mismatch123!"))
        assertNotNull(AuthManager.validatePasswordChangeInputs(sampleSecret, sampleSecret, sampleSecret))
        assertNull(AuthManager.validatePasswordChangeInputs(sampleSecret, "StrongNew123!", "StrongNew123!"))
    }

    // ─────────────────────────────────────────────
    // 3B. UPI VALIDATION, INTEGRITY PINNING & LOCKOUT TEST
    // ─────────────────────────────────────────────
    @Test
    fun testUpiValidationPinningAndLockout() {
        assertTrue(SecurityGuard.isValidUpiId(""))
        assertTrue(SecurityGuard.isValidUpiId("swarajlibrary@okaxis"))
        assertTrue(SecurityGuard.isValidUpiId("akshay.patil_01@ybl"))

        // Reject URI injection, spaces, missing @, or spoofed query params
        assertFalse(SecurityGuard.isValidUpiId("upi://pay?pa=hacker@ybl"))
        assertFalse(SecurityGuard.isValidUpiId("swaraj@okaxis&am=9999"))
        assertFalse(SecurityGuard.isValidUpiId("bad upi@ybl"))
        assertFalse(SecurityGuard.isValidUpiId("invalid..name@okaxis"))
        assertFalse(SecurityGuard.isValidUpiId("nohandle"))

        assertEquals("sw***@okaxis", SecurityGuard.maskUpiId("swarajlibrary@okaxis"))

        val trusted = "swaraj@okaxis"
        val trustedHash = SecurityGuard.sha256Hex(trusted)

        val verified = SecurityGuard.evaluateUpiIntegrity(trusted, trusted, trustedHash)
        assertEquals(UpiIntegrityStatus.VERIFIED, verified.status)

        val tampered = SecurityGuard.evaluateUpiIntegrity("hacker@ybl", trusted, trustedHash)
        assertEquals(UpiIntegrityStatus.TAMPERED_OR_CHANGED, tampered.status)

        val wiped = SecurityGuard.evaluateUpiIntegrity("", trusted, trustedHash)
        assertEquals(UpiIntegrityStatus.TAMPERED_OR_CHANGED, wiped.status)

        val injected = SecurityGuard.evaluateUpiIntegrity("swaraj@okaxis&am=5000", trusted, trustedHash)
        assertEquals(UpiIntegrityStatus.INVALID_FORMAT, injected.status)

        val now = 1_000_000L
        assertEquals(0L, SecurityGuard.calculateLockoutRemainingMs(4, now - 1000L, now))
        assertEquals(20_000L, SecurityGuard.calculateLockoutRemainingMs(5, now - 10_000L, now))
        assertEquals(0L, SecurityGuard.calculateLockoutRemainingMs(5, now - 35_000L, now))
        assertEquals(90_000L, SecurityGuard.calculateLockoutRemainingMs(8, now - 30_000L, now))
    }

    // ─────────────────────────────────────────────
    // 4. REMINDER ENGINE & FEE RECEIPT GENERATION TEST
    // ─────────────────────────────────────────────
    @Test
    fun testReminderEngineAndMessages() {
        val now = ReminderEngine.toMidnight(System.currentTimeMillis())

        val dueSoon = Student(
            id = "s1",
            name = "Rutuja",
            phone = "9876543210",
            hallId = 5,
            seatNumber = 15,
            feeLastPaidDate = now - TimeUnit.DAYS.toMillis(28),
            feeAmount = 800,
            feeStatus = "PAID",
            shift = "Morning",
            paymentMode = "UPI"
        )
        val pendingFee = Student(
            id = "s2",
            name = "Akash",
            phone = "9876543211",
            hallId = 2,
            seatNumber = 10,
            feeLastPaidDate = now - TimeUnit.DAYS.toMillis(5),
            feeAmount = 800,
            feeStatus = "PENDING"
        )

        val alerts = ReminderEngine.generateAlerts(
            students = listOf(dueSoon, pendingFee),
            reminderDaysBefore = 3,
            nowMillis = now
        )
        assertEquals(2, alerts.size)
        assertEquals("FEE_PENDING", alerts[0].alertCategory)
        assertEquals("EXPIRING_SOON", alerts[1].alertCategory)
        assertTrue(alerts[1].studentMessage.contains("Hall 5"))
        assertTrue(alerts[1].studentMessage.contains("Seat 15"))

        val waReminder = ReminderEngine.buildWhatsAppFeeReminderText(
            student = dueSoon,
            libraryName = "Swaraj Library",
            upiId = "swaraj@upi",
            nowMillis = now
        )
        assertTrue(waReminder.contains("Rutuja"))
        assertTrue(waReminder.contains("Hall 5"))
        assertTrue(waReminder.contains("₹800"))
        assertTrue(waReminder.contains("swaraj@upi"))

        val receipt = ReminderEngine.buildFeeReceiptText(dueSoon, "Swaraj Library")
        assertTrue(receipt.contains("Fee Receipt"))
        assertTrue(receipt.contains("Hall 5"))
        assertTrue(receipt.contains("UPI"))
    }

    // ─────────────────────────────────────────────
    // 5. SAVED PORTAL SESSION PERSISTENCE TEST
    // ─────────────────────────────────────────────
    @Test
    fun testSavedPortalSessionRouting() {
        assertEquals(Screen.Welcome, resolveSavedPortalDestination("", isAdminLoggedIn = false))
        assertEquals(Screen.StudentDashboard, resolveSavedPortalDestination(DevicePreferences.ROLE_STUDENT, isAdminLoggedIn = false))
        assertEquals(Screen.StudentDashboard, resolveSavedPortalDestination(DevicePreferences.ROLE_STUDENT, isAdminLoggedIn = true))
        assertEquals(Screen.AdminDashboard, resolveSavedPortalDestination(DevicePreferences.ROLE_ADMIN, isAdminLoggedIn = true))
        assertEquals(Screen.Welcome, resolveSavedPortalDestination(DevicePreferences.ROLE_ADMIN, isAdminLoggedIn = false))
    }

    // ─────────────────────────────────────────────
    // 6. ALERT & NOTICE DELETE / DISMISS FILTERING TEST
    // ─────────────────────────────────────────────
    @Test
    fun testAlertAndNoticeDeletionFiltering() {
        val now = ReminderEngine.toMidnight(System.currentTimeMillis())
        val s1 = Student(id = "s1", name = "Asha", phone = "9876543210", hallId = 1, seatNumber = 1, feeLastPaidDate = now - TimeUnit.DAYS.toMillis(32))
        val s2 = Student(id = "s2", name = "Bharat", phone = "9876543211", hallId = 4, seatNumber = 10, feeLastPaidDate = now - TimeUnit.DAYS.toMillis(5), feeStatus = "PENDING")

        val generated = ReminderEngine.generateAlerts(listOf(s1, s2), reminderDaysBefore = 3, nowMillis = now)
        assertEquals(2, generated.size)

        // Deleting a single alert hides only that alert ID
        val afterSingleDelete = ReminderEngine.filterVisibleAlerts(generated, setOf("alert_s1_EXPIRED"))
        assertEquals(1, afterSingleDelete.size)
        assertEquals("s2", afterSingleDelete.first().student.id)

        // Deleting all alerts leaves none visible; restoring returns both
        val afterClearAll = ReminderEngine.filterVisibleAlerts(generated, generated.map { it.id }.toSet())
        assertTrue(afterClearAll.isEmpty())
        assertEquals(2, ReminderEngine.filterVisibleAlerts(generated, emptySet()).size)

        // Notice filtering for Student & Admin with deletion support
        val nAll = LibraryNotification(id = "n1", title = "Holiday", targetRole = LibraryNotification.ROLE_ALL)
        val nVacated = LibraryNotification(id = "n2", title = "Seat Free", type = LibraryNotification.TYPE_SEAT_VACATED, targetRole = LibraryNotification.ROLE_ALL)
        val nAdmin = LibraryNotification(id = "n3", title = "Admin Only", targetRole = LibraryNotification.ROLE_ADMIN)
        val nStudentTarget = LibraryNotification(id = "n4", title = "Pay Fee", targetRole = LibraryNotification.ROLE_STUDENT, targetStudentId = "s1", targetPhone = "+91 98765-43210")
        val nOtherStudent = LibraryNotification(id = "n5", title = "Other Fee", targetRole = LibraryNotification.ROLE_STUDENT, targetStudentId = "s99", targetPhone = "9111111111")
        val allNotices = listOf(nAll, nVacated, nAdmin, nStudentTarget, nOtherStudent)

        val studentVisible = ReminderEngine.filterVisibleNotices(
            notices = allNotices,
            isAdmin = false,
            linkedStudentId = "s1",
            linkedPhone = "9876543210",
            dismissedNoticeIds = emptySet()
        )
        assertEquals(listOf("n1", "n2", "n4"), studentVisible.map { it.id })

        val studentAfterDelete = ReminderEngine.filterVisibleNotices(
            notices = allNotices,
            isAdmin = false,
            linkedStudentId = "s1",
            linkedPhone = "9876543210",
            dismissedNoticeIds = setOf("n1", "n4")
        )
        assertEquals(listOf("n2"), studentAfterDelete.map { it.id })

        val adminCenterVisible = ReminderEngine.filterVisibleNotices(
            notices = allNotices,
            isAdmin = true,
            dismissedNoticeIds = setOf("n1"),
            includeAllStudentBroadcastsForAdmin = true
        )
        assertEquals(listOf("n3", "n4", "n5"), adminCenterVisible.map { it.id })
        assertEquals("9876543210", ReminderEngine.normalizePhone("+91 98765-43210"))
    }

    // ─────────────────────────────────────────────
    // 7. WHATSAPP & PHONE NORMALIZATION TEST
    // ─────────────────────────────────────────────
    @Test
    fun testWhatsAppPhoneFormatting() {
        assertEquals("919876543210", com.example.swarajlibrary.ui.common.ContactActions.normalizeWhatsAppDigits("9876543210"))
        assertEquals("919876543210", com.example.swarajlibrary.ui.common.ContactActions.normalizeWhatsAppDigits("09876543210"))
        assertEquals("919876543210", com.example.swarajlibrary.ui.common.ContactActions.normalizeWhatsAppDigits("+91 98765-43210"))
        assertEquals("", com.example.swarajlibrary.ui.common.ContactActions.normalizeWhatsAppDigits("12345"))
    }

    // ─────────────────────────────────────────────
    // 8. IN-APP UPDATER MANIFEST & SECURITY TESTS
    // ─────────────────────────────────────────────
    @Test
    fun testInAppUpdateManifestAndSecurityValidation() {
        val sampleJson = """
            {
              "latestVersionCode": 7,
              "latestVersionName": "3.4",
              "apkUrl": "https://drive.usercontent.google.com/download?id=1UPYmDfszE0R4o_ln6SVAqQ8f5qHxbJIC&export=download&confirm=t",
              "portalUrl": "https://swaraj-library-akshu.web.app",
              "apkSizeBytes": 17098201,
              "apkSha256": "1be1233931fd6151ac95695fc6ef73e425a7ac6f8849b0152167cf14a6464949",
              "releaseNotes": "Faster alerts\nBug fixes",
              "minRequiredVersionCode": 6
            }
        """.trimIndent()

        val manifest = com.example.swarajlibrary.update.AppUpdateManager.parseManifestJson(sampleJson)
        assertNotNull(manifest)
        assertEquals(7, manifest!!.latestVersionCode)
        assertEquals("3.4", manifest.latestVersionName)
        assertEquals(17098201L, manifest.apkSizeBytes)
        assertEquals("Faster alerts\nBug fixes", manifest.releaseNotes)
        assertTrue(manifest.isUpdateAvailable(6))
        assertFalse(manifest.isUpdateAvailable(7))
        assertFalse(manifest.isMandatory(6))
        assertTrue(manifest.isMandatory(5))

        val outcomeNewer = com.example.swarajlibrary.update.AppUpdateManager.evaluateUpdate(manifest, 6, "3.3")
        assertTrue(outcomeNewer is com.example.swarajlibrary.update.UpdateCheckOutcome.Available)

        val outcomeSame = com.example.swarajlibrary.update.AppUpdateManager.evaluateUpdate(manifest, 7, "3.4")
        assertTrue(outcomeSame is com.example.swarajlibrary.update.UpdateCheckOutcome.UpToDate)

        // Security: reject plain HTTP or untrusted third-party APK domains
        assertFalse(com.example.swarajlibrary.update.AppUpdateManager.isTrustedHttpsUrl("http://drive.usercontent.google.com/app.apk"))
        assertFalse(com.example.swarajlibrary.update.AppUpdateManager.isTrustedHttpsUrl("https://evil-mirror.example.com/fake.apk"))
        assertTrue(com.example.swarajlibrary.update.AppUpdateManager.isTrustedHttpsUrl("https://swaraj-library-akshu.web.app/version.json"))

        val tamperedJson = sampleJson.replace("drive.usercontent.google.com", "evil.example.org")
        assertNull(com.example.swarajlibrary.update.AppUpdateManager.parseManifestJson(tamperedJson))

        val badHashJson = sampleJson.replace(
            "1be1233931fd6151ac95695fc6ef73e425a7ac6f8849b0152167cf14a6464949",
            "not-a-sha256"
        )
        assertNull(com.example.swarajlibrary.update.AppUpdateManager.parseManifestJson(badHashJson))
    }

    // ─────────────────────────────────────────────
    // 9. 330-STUDENT SCALE, BILLING & REMINDER TEST
    // ─────────────────────────────────────────────
    @Test
    fun testScale330StudentsAcrossFiveHallsAndReminderPerformance() {
        val hallTargets = mapOf(1 to 70, 2 to 68, 3 to 78, 4 to 64, 5 to 50)
        assertEquals(330, hallTargets.values.sum())

        val now = System.currentTimeMillis()
        val todayMid = ReminderEngine.toMidnight(now)
        val dayMs = TimeUnit.DAYS.toMillis(1)

        val students = mutableListOf<Student>()
        var globalIdx = 0
        for ((hallId, count) in hallTargets) {
            val hall = HallConfig.getHall(hallId)
            for (seat in 1..count) {
                globalIdx++
                val (paidDaysAgo, feeStatus) = when {
                    globalIdx <= 200 -> 5 to "PAID"       // Active (25 days remaining)
                    globalIdx <= 250 -> 27 to "PAID"      // Expiring Soon (3 days remaining)
                    globalIdx <= 270 -> 30 to "PAID"      // Expiring Today (0 days remaining)
                    globalIdx <= 310 -> 35 to "PAID"      // Expired (-5 days overdue)
                    else -> 2 to "PENDING"                // Fee Pending (active dates, payment pending)
                }
                val phoneSuffix = String.format("%04d", globalIdx)
                students += Student(
                    id = "stu_$globalIdx",
                    name = "Student $globalIdx",
                    phone = "+91 98765-$phoneSuffix",
                    hallId = hallId,
                    seatNumber = seat,
                    admissionDate = todayMid - paidDaysAgo * dayMs,
                    feeLastPaidDate = todayMid - paidDaysAgo * dayMs,
                    feeAmount = hall.monthlyFee,
                    feeStatus = feeStatus,
                    paymentMode = if (globalIdx % 2 == 0) "UPI" else "Cash"
                )
            }
        }

        assertEquals(330, students.size)
        assertEquals(358 - 330, HallConfig.totalSeats - students.distinctBy { "${it.hallId}_${it.seatNumber}" }.size)

        // Expected monthly billing: Hall 4 (64 * 700) + remaining 4 halls (266 * 800) = 44,800 + 212,800 = 257,600
        assertEquals(257_600, students.sumOf { it.feeAmount })

        // Paid & active count (200 active + 50 expiring soon + 20 today = 270)
        val collectedActive = students.filter {
            it.feeStatus == "PAID" && ReminderEngine.getDaysRemaining(it, todayMidnight = todayMid) >= 0
        }.sumOf { it.feeAmount }
        val dueCount = students.count {
            it.feeStatus == "PENDING" || ReminderEngine.getDaysRemaining(it, todayMidnight = todayMid) < 0
        }
        assertEquals(60, dueCount) // 40 expired + 20 pending
        assertTrue(collectedActive > 200_000)

        // Alert generation at 330 scale with reminderDaysBefore = 5 must include all 130 non-active students
        val startNs = System.nanoTime()
        val alerts = ReminderEngine.generateAlerts(students, reminderDaysBefore = 5, nowMillis = now)
        val sortedByExpiry = students
            .map { it to ReminderEngine.getDaysRemaining(it, todayMidnight = todayMid) }
            .sortedWith(compareBy<Pair<Student, Int>> { it.second }.thenBy { it.first.hallId }.thenBy { it.first.seatNumber })
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L

        assertEquals(130, alerts.size) // 40 expired + 20 pending + 20 today + 50 soon
        assertEquals(AlertSeverity.CRITICAL, alerts.first().severity)
        assertEquals(330, sortedByExpiry.size)
        assertTrue("330-student alert + sort took ${elapsedMs}ms (>500ms)", elapsedMs < 500L)

        // Hall status alignment check for custom 5-day reminder window
        val soonStudent = students[210] // paid 27 days ago -> 3 days left
        assertEquals(
            StudentStatus.EXPIRING_SOON,
            ReminderEngine.getStudentStatus(soonStudent, reminderDaysBefore = 5, todayMidnight = todayMid)
        )
    }

    @Test
    fun testNewYearTransitionDec31ToJan1AndDstSafety() {
        fun midnightOf(year: Int, monthZeroBased: Int, day: Int): Long =
            Calendar.getInstance().apply {
                set(year, monthZeroBased, day, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

        val dec01_2026 = midnightOf(2026, Calendar.DECEMBER, 1)
        val dec02_2026 = midnightOf(2026, Calendar.DECEMBER, 2)
        val dec30_2026 = midnightOf(2026, Calendar.DECEMBER, 30)
        val dec31_2026 = midnightOf(2026, Calendar.DECEMBER, 31)
        val jan01_2027 = midnightOf(2027, Calendar.JANUARY, 1)
        val jan29_2027 = midnightOf(2027, Calendar.JANUARY, 29)

        // Paid Dec 01 2026 -> expires Dec 31 2026 (0 days on Dec 31, -1 EXPIRED on Jan 01 2027)
        val yearEndStudent = Student(id = "ny1", name = "Aarav", hallId = 1, seatNumber = 1, feeLastPaidDate = dec01_2026)
        assertEquals(dec31_2026, ReminderEngine.getExpiryDateMillis(yearEndStudent))
        assertEquals(0, ReminderEngine.getDaysRemaining(yearEndStudent, todayMidnight = dec31_2026))
        assertEquals(StudentStatus.EXPIRING_TODAY, ReminderEngine.getStudentStatus(yearEndStudent, todayMidnight = dec31_2026))
        assertEquals(-1, ReminderEngine.getDaysRemaining(yearEndStudent, todayMidnight = jan01_2027))
        assertEquals(StudentStatus.EXPIRED, ReminderEngine.getStudentStatus(yearEndStudent, todayMidnight = jan01_2027))

        // Paid Dec 02 2026 -> expires Jan 01 2027 (crosses year 2026 -> 2027 cleanly)
        val newYearExpiryStudent = Student(id = "ny2", name = "Diya", hallId = 2, seatNumber = 2, feeLastPaidDate = dec02_2026)
        assertEquals(jan01_2027, ReminderEngine.getExpiryDateMillis(newYearExpiryStudent))
        assertEquals(2, ReminderEngine.getDaysRemaining(newYearExpiryStudent, todayMidnight = dec30_2026))
        assertEquals(StudentStatus.EXPIRING_SOON, ReminderEngine.getStudentStatus(newYearExpiryStudent, reminderDaysBefore = 3, todayMidnight = dec30_2026))
        assertEquals(1, ReminderEngine.getDaysRemaining(newYearExpiryStudent, todayMidnight = dec31_2026))
        assertEquals(0, ReminderEngine.getDaysRemaining(newYearExpiryStudent, todayMidnight = jan01_2027))

        // Paid Dec 30 2026 -> expires Jan 29 2027 (30 calendar days across New Year)
        val dec30Student = Student(id = "ny3", name = "Kabir", hallId = 5, seatNumber = 5, feeLastPaidDate = dec30_2026)
        assertEquals(jan29_2027, ReminderEngine.getExpiryDateMillis(dec30Student))
        assertEquals(30, ReminderEngine.getDaysRemaining(dec30Student, todayMidnight = dec30_2026))
        assertEquals(28, ReminderEngine.getDaysRemaining(dec30Student, todayMidnight = jan01_2027))

        val jan01Alerts = ReminderEngine.generateAlerts(
            students = listOf(yearEndStudent, newYearExpiryStudent, dec30Student),
            reminderDaysBefore = 3,
            nowMillis = jan01_2027,
            todayMidnight = jan01_2027
        )
        assertEquals(2, jan01Alerts.size)
        assertTrue(jan01Alerts.any { it.id == "alert_ny1_EXPIRED" && it.adminMessage.contains("2026") })
        assertTrue(jan01Alerts.any { it.id == "alert_ny2_TODAY" })

        // Verify DST 23h / 25h calendar-day rounding never truncates -23h to 0 or +29d23h to 29
        assertEquals(-1, ReminderEngine.daysBetweenMidnights(0L, -82_800_000L))
        assertEquals(30, ReminderEngine.daysBetweenMidnights(0L, 30L * 86_400_000L - 3_600_000L))
    }
}

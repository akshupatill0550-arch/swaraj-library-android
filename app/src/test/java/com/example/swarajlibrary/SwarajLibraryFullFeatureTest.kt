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
}

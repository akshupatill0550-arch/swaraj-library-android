package com.example.swarajlibrary.security

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest

enum class UpiIntegrityStatus {
    UNPINNED,
    VERIFIED,
    INVALID_FORMAT,
    TAMPERED_OR_CHANGED
}

data class UpiIntegrityReport(
    val status: UpiIntegrityStatus,
    val cloudUpi: String,
    val pinnedUpi: String?,
    val message: String
)

object SecurityGuard {

    @Volatile
    var appCheckStatus: String = "Not Initialized"

    // Strict UPI VPA regex: local@handle with safe alphanumeric / . _ - only; blocks URI params (&, ?, //, spaces)
    private val UPI_VPA_REGEX = Regex("^[a-zA-Z0-9._-]{2,64}@[a-zA-Z0-9]{2,64}$")

    const val MAX_FAILED_ATTEMPTS_TIER1 = 5
    const val LOCKOUT_DURATION_TIER1_MS = 30_000L
    const val MAX_FAILED_ATTEMPTS_TIER2 = 8
    const val LOCKOUT_DURATION_TIER2_MS = 120_000L

    fun normalizeUpiId(upiId: String): String = upiId.trim()

    fun isValidUpiId(upiId: String): Boolean {
        val clean = normalizeUpiId(upiId)
        if (clean.isEmpty()) return true
        if (!UPI_VPA_REGEX.matches(clean)) return false
        val local = clean.substringBefore('@')
        if (local.contains("..") || local.startsWith('.') || local.endsWith('.')) return false
        return true
    }

    fun maskUpiId(upiId: String): String {
        val clean = normalizeUpiId(upiId)
        if (clean.isEmpty()) return "(none)"
        val atIdx = clean.indexOf('@')
        if (atIdx <= 0) return "***"
        val local = clean.substring(0, atIdx)
        val handle = clean.substring(atIdx)
        val visible = if (local.length <= 2) local.take(1) else local.take(2)
        return "$visible***$handle"
    }

    fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(value.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    /**
     * Checks whether the live cloud UPI ID matches the cryptographically pinned UPI on this device
     * and conforms strictly to safe UPI VPA syntax (preventing UPI URI parameter injection).
     */
    fun evaluateUpiIntegrity(
        cloudUpiId: String,
        pinnedUpiId: String?,
        pinnedUpiHash: String?
    ): UpiIntegrityReport {
        val cleanCloud = normalizeUpiId(cloudUpiId)
        if (!isValidUpiId(cleanCloud)) {
            return UpiIntegrityReport(
                status = UpiIntegrityStatus.INVALID_FORMAT,
                cloudUpi = cleanCloud,
                pinnedUpi = pinnedUpiId,
                message = "Cloud UPI ID failed strict VPA validation and was blocked from display."
            )
        }

        val cleanPinned = pinnedUpiId?.let { normalizeUpiId(it) }.orEmpty()
        val hasPin = cleanPinned.isNotEmpty() && !pinnedUpiHash.isNullOrBlank()
        if (!hasPin) {
            return UpiIntegrityReport(
                status = UpiIntegrityStatus.UNPINNED,
                cloudUpi = cleanCloud,
                pinnedUpi = cleanPinned.ifEmpty { null },
                message = if (cleanCloud.isEmpty()) {
                    "No UPI ID configured yet. Saving one with your password will lock and pin it."
                } else {
                    "UPI loaded from Firebase. Verify & re-save in Settings to pin its fingerprint on this device."
                }
            )
        }

        val cloudHash = sha256Hex(cleanCloud)
        return if (cleanCloud == cleanPinned && cloudHash == pinnedUpiHash) {
            UpiIntegrityReport(
                status = UpiIntegrityStatus.VERIFIED,
                cloudUpi = cleanCloud,
                pinnedUpi = cleanPinned,
                message = "UPI matches your Keystore-pinned fingerprint (${maskUpiId(cleanPinned)})."
            )
        } else {
            UpiIntegrityReport(
                status = UpiIntegrityStatus.TAMPERED_OR_CHANGED,
                cloudUpi = cleanCloud,
                pinnedUpi = cleanPinned,
                message = "SECURITY WARNING: Cloud UPI (${maskUpiId(cleanCloud)}) differs from your pinned UPI (${maskUpiId(cleanPinned)})!"
            )
        }
    }

    fun calculateLockoutRemainingMs(
        failedCount: Int,
        lastFailedAtMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Long {
        if (lastFailedAtMs <= 0L) return 0L
        val duration = when {
            failedCount >= MAX_FAILED_ATTEMPTS_TIER2 -> LOCKOUT_DURATION_TIER2_MS
            failedCount >= MAX_FAILED_ATTEMPTS_TIER1 -> LOCKOUT_DURATION_TIER1_MS
            else -> 0L
        }
        if (duration <= 0L) return 0L
        val elapsed = (nowMs - lastFailedAtMs).coerceAtLeast(0L)
        return (duration - elapsed).coerceAtLeast(0L)
    }

    fun isAppDebuggable(context: Context): Boolean =
        (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    @Suppress("DEPRECATION")
    fun getAppSignatureSha256(context: Context): String {
        return try {
            val pm = context.packageManager
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val pkg = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val info = pkg.signingInfo
                if (info == null) emptyArray()
                else if (info.hasMultipleSigners()) info.apkContentsSigners
                else info.signingCertificateHistory
            } else {
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures ?: emptyArray()
            }
            val firstCert = signatures.firstOrNull() ?: return "Unavailable"
            val digest = MessageDigest.getInstance("SHA-256").digest(firstCert.toByteArray())
            digest.joinToString(":") { "%02X".format(it) }
        } catch (_: Exception) {
            "Unavailable"
        }
    }
}

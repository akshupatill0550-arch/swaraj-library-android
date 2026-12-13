package com.example.swarajlibrary.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware/OS-backed Android Keystore AES-256-GCM encrypted local vault.
 * Protects admin session binding, pinned UPI fingerprint, and login lockout counters
 * from plain SharedPreferences inspection on-device.
 */
object SecureVault {

    private const val PREFS_NAME = "swaraj_secure_vault"
    private const val KEY_ALIAS = "swaraj_library_aes_v1"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    private const val FIELD_ADMIN_UID = "enc_admin_uid"
    private const val FIELD_TRUSTED_UPI = "enc_trusted_upi"
    private const val FIELD_TRUSTED_UPI_HASH = "enc_trusted_upi_hash"
    private const val FIELD_FAILED_ATTEMPTS = "enc_failed_attempts"
    private const val FIELD_LAST_FAILED_MS = "enc_last_failed_ms"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    private fun getOrCreateAesKey(): SecretKey? {
        return try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
            if (existing != null) return existing.secretKey

            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            generator.init(spec)
            generator.generateKey()
        } catch (_: Exception) {
            null
        }
    }

    private fun encrypt(plainText: String): String? {
        val key = getOrCreateAesKey() ?: return null
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + encrypted.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
            Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    private fun decrypt(cipherBase64: String?): String? {
        if (cipherBase64.isNullOrBlank()) return null
        val key = getOrCreateAesKey() ?: return null
        return try {
            val combined = Base64.decode(cipherBase64, Base64.NO_WRAP)
            if (combined.size <= GCM_IV_BYTES) return null
            val iv = combined.copyOfRange(0, GCM_IV_BYTES)
            val encrypted = combined.copyOfRange(GCM_IV_BYTES, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    private fun putEncrypted(context: Context, field: String, value: String?) {
        val editor = prefs(context).edit()
        if (value == null) {
            editor.remove(field)
        } else {
            val enc = encrypt(value) ?: return
            editor.putString(field, enc)
        }
        editor.commit()
    }

    private fun getDecrypted(context: Context, field: String): String? =
        decrypt(prefs(context).getString(field, null))

    fun setAdminSessionUid(context: Context, uid: String?) {
        putEncrypted(context, FIELD_ADMIN_UID, uid?.takeIf { it.isNotBlank() })
    }

    fun getAdminSessionUid(context: Context): String? =
        getDecrypted(context, FIELD_ADMIN_UID)

    fun setTrustedUpi(context: Context, upiId: String) {
        val clean = SecurityGuard.normalizeUpiId(upiId)
        if (clean.isEmpty()) {
            clearTrustedUpi(context)
        } else {
            putEncrypted(context, FIELD_TRUSTED_UPI, clean)
            putEncrypted(context, FIELD_TRUSTED_UPI_HASH, SecurityGuard.sha256Hex(clean))
        }
    }

    fun clearTrustedUpi(context: Context) {
        prefs(context).edit()
            .remove(FIELD_TRUSTED_UPI)
            .remove(FIELD_TRUSTED_UPI_HASH)
            .commit()
    }

    fun getTrustedUpi(context: Context): String? =
        getDecrypted(context, FIELD_TRUSTED_UPI)

    fun getTrustedUpiHash(context: Context): String? =
        getDecrypted(context, FIELD_TRUSTED_UPI_HASH)

    fun getFailedLoginCount(context: Context): Int =
        getDecrypted(context, FIELD_FAILED_ATTEMPTS)?.toIntOrNull() ?: 0

    fun getLastFailedLoginAt(context: Context): Long =
        getDecrypted(context, FIELD_LAST_FAILED_MS)?.toLongOrNull() ?: 0L

    fun recordFailedAdminLogin(context: Context, nowMs: Long = System.currentTimeMillis()): Int {
        val next = getFailedLoginCount(context) + 1
        putEncrypted(context, FIELD_FAILED_ATTEMPTS, next.toString())
        putEncrypted(context, FIELD_LAST_FAILED_MS, nowMs.toString())
        return next
    }

    fun resetFailedAdminLogins(context: Context) {
        prefs(context).edit()
            .remove(FIELD_FAILED_ATTEMPTS)
            .remove(FIELD_LAST_FAILED_MS)
            .commit()
    }
}

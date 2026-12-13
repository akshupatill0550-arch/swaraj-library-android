package com.example.swarajlibrary.data

import android.content.Context
import com.example.swarajlibrary.security.SecureVault
import com.example.swarajlibrary.security.SecurityGuard
import com.google.firebase.Firebase
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

object AuthManager {

    private val auth: FirebaseAuth get() = Firebase.auth
    private const val LEGACY_PREFS = "swaraj_auth"

    const val defaultAdminEmail = "admin@swarajlibrary.com"
    const val secondaryAdminEmail = "akshupatill0550@gmail.com"
    val authorizedAdminEmails: Set<String> = setOf(defaultAdminEmail, secondaryAdminEmail)

    fun formatEmail(input: String): String {
        val trimmed = input.trim().lowercase()
        return when {
            trimmed.isEmpty() -> defaultAdminEmail
            trimmed == "admin" -> defaultAdminEmail
            !trimmed.contains("@") -> "$trimmed@swarajlibrary.com"
            else -> trimmed
        }
    }

    fun isAuthorizedAdminEmail(input: String): Boolean {
        val formatted = formatEmail(input)
        return authorizedAdminEmails.any { formatted.equals(it, ignoreCase = true) }
    }

    fun unauthorizedEmailMessage(): String =
        "Unauthorized email. Use $defaultAdminEmail or $secondaryAdminEmail"

    fun validatePasswordChangeInputs(
        currentPassword: String,
        newPassword: String,
        confirmNewPassword: String
    ): String? {
        val cur = currentPassword.trim()
        val next = newPassword.trim()
        val confirm = confirmNewPassword.trim()
        return when {
            cur.isEmpty() -> "Please enter your current password"
            next.length < 8 -> "New password must be at least 8 characters"
            next != confirm -> "New passwords do not match"
            next == cur -> "New password must be different from current password"
            else -> null
        }
    }

    fun isUserAuthenticated(): Boolean {
        val user = auth.currentUser ?: return false
        return !user.isAnonymous && isAuthorizedAdminEmail(user.email ?: "")
    }

    fun getCurrentUserEmail(): String = auth.currentUser?.email ?: ""

    fun getCurrentUserUid(): String = auth.currentUser?.uid ?: ""

    /**
     * Admin mode requires BOTH an active, non-anonymous Firebase Auth token for the authorized
     * admin email AND an Android Keystore-bound UID match in SecureVault.
     */
    fun isAdminLoggedIn(context: Context): Boolean {
        val user = auth.currentUser ?: return false
        if (user.isAnonymous) return false
        if (!isAuthorizedAdminEmail(user.email ?: "")) return false
        return SecureVault.getAdminSessionUid(context) == user.uid
    }

    fun setAdminLoggedIn(context: Context, value: Boolean) {
        // Purge any legacy unencrypted auth flags/hashes from earlier versions
        context.applicationContext.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE)
            .edit().clear().commit()

        if (value) {
            val uid = auth.currentUser?.uid
            SecureVault.setAdminSessionUid(context, uid)
        } else {
            SecureVault.setAdminSessionUid(context, null)
            signOut()
        }
    }

    /**
     * Authenticates directly against Firebase Authentication servers.
     * Auto-registration is intentionally disabled so attackers cannot provision accounts.
     */
    suspend fun signInAdmin(
        email: String,
        password: String
    ): Result<Boolean> {
        val validEmail = formatEmail(email)
        if (!isAuthorizedAdminEmail(validEmail)) {
            return Result.failure(Exception(unauthorizedEmailMessage()))
        }
        val trimmedPass = password.trim()
        return try {
            auth.signInWithEmailAndPassword(validEmail, trimmedPass).await()
            val signedInUser = auth.currentUser
            if (signedInUser == null || !isAuthorizedAdminEmail(signedInUser.email ?: "")) {
                signOut()
                Result.failure(Exception("Unauthorized Firebase Auth account"))
            } else {
                Result.success(true)
            }
        } catch (e: Exception) {
            Result.failure(Exception(formatFriendlyAuthError(e)))
        }
    }

    suspend fun reauthenticateCurrentAdmin(
        email: String,
        currentPassword: String
    ): Result<Boolean> {
        val validEmail = formatEmail(email)
        val trimmedCur = currentPassword.trim()
        if (trimmedCur.isEmpty()) {
            return Result.failure(Exception("Please enter your current admin password"))
        }
        if (!isAuthorizedAdminEmail(validEmail)) {
            return Result.failure(Exception(unauthorizedEmailMessage()))
        }
        return try {
            val currentUser = auth.currentUser
                ?: return Result.failure(Exception("Admin Firebase session expired. Please log in again."))
            val credential = EmailAuthProvider.getCredential(currentUser.email ?: validEmail, trimmedCur)
            currentUser.reauthenticate(credential).await()
            Result.success(true)
        } catch (e: Exception) {
            Result.failure(Exception(formatFriendlyAuthError(e)))
        }
    }

    suspend fun reauthenticateAndUpdatePassword(
        email: String,
        currentPassword: String,
        newPassword: String
    ): Result<Boolean> {
        val validEmail = formatEmail(email)
        val trimmedCur = currentPassword.trim()
        val trimmedNew = newPassword.trim()
        return try {
            val currentUser = auth.currentUser
            if (currentUser != null) {
                val credential = EmailAuthProvider.getCredential(currentUser.email ?: validEmail, trimmedCur)
                currentUser.reauthenticate(credential).await()
                currentUser.updatePassword(trimmedNew).await()
                Result.success(true)
            } else {
                val signInRes = signInAdmin(validEmail, trimmedCur)
                if (signInRes.isSuccess) {
                    auth.currentUser?.updatePassword(trimmedNew)?.await()
                    Result.success(true)
                } else {
                    Result.failure(signInRes.exceptionOrNull() ?: Exception("Authentication failed"))
                }
            }
        } catch (e: Exception) {
            Result.failure(Exception(formatFriendlyAuthError(e)))
        }
    }

    fun signOut() {
        try {
            auth.signOut()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun isFirebaseConfigMissingError(errorMessage: String): Boolean =
        errorMessage.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) ||
            errorMessage.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ||
            errorMessage.contains("Firebase Console Setup", ignoreCase = true)

    fun formatFriendlyAuthError(e: Exception): String {
        val raw = e.message ?: "Authentication failed"
        return when {
            raw.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) ||
                raw.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ->
                "Firebase Console Setup Required: Enable Authentication -> Email/Password and add $defaultAdminEmail or $secondaryAdminEmail."
            raw.contains("INVALID_LOGIN_CREDENTIALS", ignoreCase = true) ||
                raw.contains("WRONG_PASSWORD", ignoreCase = true) ||
                raw.contains("password is invalid", ignoreCase = true) ||
                raw.contains("USER_NOT_FOUND", ignoreCase = true) ||
                raw.contains("no user record", ignoreCase = true) ->
                "Incorrect admin password or account not created in Firebase Auth."
            raw.contains("TOO_MANY_ATTEMPTS", ignoreCase = true) ->
                "Too many failed attempts. Temporarily blocked by Firebase Auth."
            raw.contains("NETWORK", ignoreCase = true) ->
                "Network error. Internet connection is required for verified Admin login."
            else -> e.localizedMessage ?: raw
        }
    }

    fun hashPassword(password: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(password.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyPassword(input: String, storedHash: String): Boolean =
        SecurityGuard.sha256Hex(input) == storedHash
}

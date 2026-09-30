package com.example.swarajlibrary.data

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.ktx.auth
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

object AuthManager {

    private val auth: FirebaseAuth get() = Firebase.auth
    private const val PREFS = "swaraj_auth"
    private const val KEY_LOGGED_IN = "admin_logged_in"

    val defaultAdminEmail = "admin@swarajlibrary.com"
    val defaultAdminPassword = "7588@"

    fun isUserAuthenticated(): Boolean = auth.currentUser != null

    fun getCurrentUserEmail(): String = auth.currentUser?.email ?: ""

    fun isAdminLoggedIn(context: Context): Boolean =
        auth.currentUser != null || context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_LOGGED_IN, false)

    fun setAdminLoggedIn(context: Context, value: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_LOGGED_IN, value).apply()
        if (!value) {
            signOut()
        }
    }

    suspend fun signInAdmin(email: String, password: String): Result<Boolean> {
        return try {
            auth.signInWithEmailAndPassword(email.trim(), password.trim()).await()
            Result.success(true)
        } catch (e: Exception) {
            // If user not found, auto-initialize admin account on first setup
            val errorMsg = e.message ?: ""
            if (errorMsg.contains("no user record", ignoreCase = true) ||
                errorMsg.contains("user-not-found", ignoreCase = true) ||
                errorMsg.contains("INVALID_LOGIN_CREDENTIALS", ignoreCase = true)
            ) {
                try {
                    auth.createUserWithEmailAndPassword(email.trim(), password.trim()).await()
                    Result.success(true)
                } catch (createEx: Exception) {
                    Result.failure(e)
                }
            } else {
                Result.failure(e)
            }
        }
    }

    suspend fun updatePassword(newPassword: String): Result<Boolean> {
        return try {
            val user = auth.currentUser ?: return Result.failure(Exception("No admin user logged in"))
            user.updatePassword(newPassword.trim()).await()
            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun signOut() {
        try {
            auth.signOut()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun hashPassword(password: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(password.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyPassword(input: String, storedHash: String): Boolean =
        hashPassword(input) == storedHash
}

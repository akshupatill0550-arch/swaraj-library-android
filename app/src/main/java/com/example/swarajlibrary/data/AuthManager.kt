package com.example.swarajlibrary.data

import android.content.Context
import java.security.MessageDigest

object AuthManager {
    private const val PREFS = "swaraj_auth"
    private const val KEY_LOGGED_IN = "admin_logged_in"

    fun isAdminLoggedIn(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_LOGGED_IN, false)

    fun setAdminLoggedIn(context: Context, value: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_LOGGED_IN, value).apply()
    }

    fun hashPassword(password: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(password.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyPassword(input: String, storedHash: String): Boolean =
        hashPassword(input) == storedHash
}

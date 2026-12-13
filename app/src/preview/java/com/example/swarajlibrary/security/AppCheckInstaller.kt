package com.example.swarajlibrary.security

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

object AppCheckInstaller {
    fun install(context: Context): String {
        return try {
            FirebaseApp.initializeApp(context)
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            "Debug Provider Active"
        } catch (e: Exception) {
            "Unavailable (${e.localizedMessage ?: "init error"})"
        }
    }
}

package com.example.swarajlibrary.security

import android.content.Context
import com.example.swarajlibrary.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore

object AppCheckInstaller {
    fun install(context: Context): String {
        return try {
            FirebaseApp.initializeApp(context)
            if (BuildConfig.USE_LOCAL_FIREBASE_EMULATOR) {
                Firebase.auth.useEmulator("10.0.2.2", 9099)
                Firebase.firestore.useEmulator("10.0.2.2", 8080)
                return "Local Firebase Emulator (10.0.2.2)"
            }
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            "Debug Provider Active"
        } catch (e: Exception) {
            "Unavailable (${e.localizedMessage ?: "init error"})"
        }
    }
}

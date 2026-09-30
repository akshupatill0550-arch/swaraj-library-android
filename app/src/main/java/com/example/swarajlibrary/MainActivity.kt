package com.example.swarajlibrary

import android.app.NotificationManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.example.swarajlibrary.data.FirestoreRepository
import com.example.swarajlibrary.theme.SwarajLibraryTheme
import com.example.swarajlibrary.ui.AppNavigation
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Completely dismiss any active system notifications and clear tracking prefs
        try {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.cancelAll()
            getSharedPreferences("swaraj_notif_tracking", Context.MODE_PRIVATE).edit().clear().apply()
            getSharedPreferences("student_prefs", Context.MODE_PRIVATE).edit().clear().apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }

        val repository = FirestoreRepository()

        // Clean out any leftover notification records from Firestore
        lifecycleScope.launch {
            repository.clearAllNotificationsFromFirestore()
        }

        setContent {
            SwarajLibraryTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNavigation(repository = repository)
                }
            }
        }
    }
}

package com.example.swarajlibrary

import android.Manifest
import android.animation.ObjectAnimator
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.animation.OvershootInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.animation.doOnEnd
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.example.swarajlibrary.data.FirestoreRepository
import com.example.swarajlibrary.notifications.DevicePreferences
import com.example.swarajlibrary.notifications.MembershipReminderWorker
import com.example.swarajlibrary.notifications.NotificationHelper
import com.example.swarajlibrary.security.AppCheckInstaller
import com.example.swarajlibrary.security.SecurityGuard
import com.example.swarajlibrary.theme.NavyBlueDark
import com.example.swarajlibrary.theme.SwarajLibraryTheme
import com.example.swarajlibrary.ui.AppNavigation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val openNotificationsState = mutableStateOf(false)
    private val targetRoleState = mutableStateOf("")
    private var showIntroSplash by mutableStateOf(true)

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            MembershipReminderWorker.schedule(this)
            MembershipReminderWorker.runImmediateCheck(this)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Google AndroidX Core SplashScreen (API 23 -> 36)
        val splashScreen = installSplashScreen()
        splashScreen.setOnExitAnimationListener { splashProvider ->
            val splashView = splashProvider.view
            val iconView = try {
                splashProvider.iconView
            } catch (_: Exception) {
                null
            }
            iconView?.animate()
                ?.scaleX(1.12f)
                ?.scaleY(1.12f)
                ?.alpha(0f)
                ?.setDuration(180L)
                ?.setInterpolator(OvershootInterpolator(1.05f))
                ?.start()

            ObjectAnimator.ofFloat(splashView, View.ALPHA, 1f, 0f).apply {
                duration = 180L
                doOnEnd { splashProvider.remove() }
                start()
            }
        }

        super.onCreate(savedInstanceState)

        // Install Firebase App Check before Firebase listeners/Auth start
        SecurityGuard.appCheckStatus = AppCheckInstaller.install(applicationContext)

        handleDeepLink(intent)

        // Skip splash overlay immediately when opened straight into notifications
        if (openNotificationsState.value) {
            showIntroSplash = false
        }

        setContent {
            val repository = androidx.compose.runtime.remember { FirestoreRepository() }
            SwarajLibraryTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = NavyBlueDark) {
                    AppNavigation(
                        repository = repository,
                        openNotificationsTrigger = openNotificationsState.value,
                        deepLinkTargetRole = targetRoleState.value,
                        onDeepLinkHandled = {
                            openNotificationsState.value = false
                            targetRoleState.value = ""
                        },
                        showIntroSplash = showIntroSplash,
                        onIntroSplashFinished = { showIntroSplash = false }
                    )
                }
            }
        }

        // Request Android 13+ notification permission after the first UI frame draws cleanly
        window.decorView.post {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !NotificationHelper.hasNotificationPermission(this)
            ) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        // Defer WorkManager SQLite init and channel setup off the cold-start UI thread
        lifecycleScope.launch(Dispatchers.IO) {
            delay(350L)
            val appCtx = applicationContext
            NotificationHelper.ensureChannels(appCtx)
            MembershipReminderWorker.schedule(appCtx)
            if (DevicePreferences.getActiveRole(appCtx).isNotBlank()) {
                MembershipReminderWorker.runImmediateCheck(appCtx)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
        if (openNotificationsState.value) {
            showIntroSplash = false
        }
    }

    private fun handleDeepLink(intent: Intent?) {
        if (intent?.getBooleanExtra(NotificationHelper.EXTRA_OPEN_NOTIFICATIONS, false) == true) {
            openNotificationsState.value = true
            targetRoleState.value = intent.getStringExtra(NotificationHelper.EXTRA_TARGET_ROLE) ?: ""
        }
    }
}

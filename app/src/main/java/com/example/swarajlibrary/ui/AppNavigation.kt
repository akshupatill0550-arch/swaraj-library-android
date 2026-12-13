package com.example.swarajlibrary.ui

import android.app.Activity
import android.content.Context
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.example.swarajlibrary.data.AuthManager
import com.example.swarajlibrary.data.FirestoreRepository
import com.example.swarajlibrary.notifications.DevicePreferences
import com.example.swarajlibrary.notifications.MembershipReminderWorker
import com.example.swarajlibrary.ui.animations.LaunchSplashOverlay
import com.example.swarajlibrary.ui.auth.AdminLoginScreen
import com.example.swarajlibrary.ui.dashboard.DashboardScreen
import com.example.swarajlibrary.ui.hall.HallScreen
import com.example.swarajlibrary.ui.notifications.NotificationCenterScreen
import com.example.swarajlibrary.ui.revenue.RevenueScreen
import com.example.swarajlibrary.ui.student.StudentFormScreen
import com.example.swarajlibrary.ui.student.StudentListScreen

sealed class Screen {
    object LaunchSplash : Screen()
    object Welcome : Screen()
    object AdminLogin : Screen()
    object AdminDashboard : Screen()
    object StudentDashboard : Screen()
    data class Hall(val hallId: Int, val isAdmin: Boolean) : Screen()
    data class StudentForm(val hallId: Int, val seatNumber: Int, val studentId: String? = null) : Screen()
    object StudentList : Screen()
    data class Notifications(val isAdmin: Boolean) : Screen()
    object Revenue : Screen()
}

internal fun resolveSavedPortalDestination(activeRole: String, isAdminLoggedIn: Boolean): Screen {
    return when (activeRole) {
        DevicePreferences.ROLE_ADMIN -> {
            if (isAdminLoggedIn) Screen.AdminDashboard else Screen.Welcome
        }
        DevicePreferences.ROLE_STUDENT -> Screen.StudentDashboard
        else -> Screen.Welcome
    }
}

private fun resolveStartDestination(context: Context): Screen =
    resolveSavedPortalDestination(
        activeRole = DevicePreferences.getActiveRole(context),
        isAdminLoggedIn = AuthManager.isAdminLoggedIn(context)
    )

private fun screenDepth(screen: Screen): Int = when (screen) {
    is Screen.LaunchSplash -> -1
    is Screen.Welcome -> 0
    is Screen.AdminLogin -> 1
    is Screen.AdminDashboard, is Screen.StudentDashboard -> 2
    is Screen.Hall, is Screen.StudentList, is Screen.Notifications, is Screen.Revenue -> 3
    is Screen.StudentForm -> 4
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun AppNavigation(
    repository: FirestoreRepository,
    openNotificationsTrigger: Boolean = false,
    deepLinkTargetRole: String = "",
    onDeepLinkHandled: () -> Unit = {},
    showIntroSplash: Boolean = true,
    onIntroSplashFinished: () -> Unit = {}
) {
    val context = LocalContext.current

    var currentScreen by remember {
        mutableStateOf<Screen>(
            if (showIntroSplash && !openNotificationsTrigger) Screen.LaunchSplash
            else resolveStartDestination(context)
        )
    }

    // Prevent screenshots, screen recording, and Android Recents previews on Admin/sensitive screens
    val isSensitiveScreen = currentScreen is Screen.AdminLogin ||
        currentScreen is Screen.AdminDashboard ||
        currentScreen is Screen.StudentForm ||
        currentScreen is Screen.StudentList ||
        currentScreen is Screen.Revenue ||
        (currentScreen as? Screen.Hall)?.isAdmin == true ||
        (currentScreen as? Screen.Notifications)?.isAdmin == true
    LaunchedEffect(isSensitiveScreen) {
        val window = (context as? Activity)?.window ?: return@LaunchedEffect
        if (isSensitiveScreen) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    LaunchedEffect(openNotificationsTrigger) {
        if (openNotificationsTrigger) {
            val isAdmin = when (deepLinkTargetRole) {
                DevicePreferences.ROLE_ADMIN -> AuthManager.isAdminLoggedIn(context)
                DevicePreferences.ROLE_STUDENT -> false
                else -> DevicePreferences.getActiveRole(context) == DevicePreferences.ROLE_ADMIN &&
                        AuthManager.isAdminLoggedIn(context)
            }
            currentScreen = Screen.Notifications(isAdmin = isAdmin)
            onDeepLinkHandled()
        }
    }

    // Pressing Back on StudentDashboard or AdminDashboard lets Android close/minimize the app
    // directly instead of returning to the Student/Admin portal selector.
    BackHandler(
        enabled = currentScreen !is Screen.Welcome &&
            currentScreen !is Screen.LaunchSplash &&
            currentScreen !is Screen.AdminDashboard &&
            currentScreen !is Screen.StudentDashboard
    ) {
        currentScreen = when (val s = currentScreen) {
            is Screen.AdminLogin -> Screen.Welcome
            is Screen.Hall -> if (s.isAdmin) Screen.AdminDashboard else Screen.StudentDashboard
            is Screen.StudentForm -> Screen.Hall(s.hallId, isAdmin = true)
            is Screen.StudentList -> Screen.AdminDashboard
            is Screen.Notifications -> if (s.isAdmin) Screen.AdminDashboard else Screen.StudentDashboard
            is Screen.Revenue -> Screen.AdminDashboard
            else -> Screen.Welcome
        }
    }

    val smoothDecel = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }

    AnimatedContent(
        targetState = currentScreen,
        transitionSpec = {
            val fromSplash = initialState is Screen.LaunchSplash
            val forward = screenDepth(targetState) >= screenDepth(initialState)
            val isModalTarget = targetState is Screen.StudentForm
            val isModalExit = initialState is Screen.StudentForm

            when {
                fromSplash -> {
                    (fadeIn(tween(340, easing = smoothDecel)) +
                        scaleIn(initialScale = 0.98f, animationSpec = tween(340, easing = smoothDecel)))
                        .togetherWith(fadeOut(tween(220, easing = FastOutLinearInEasing)))
                }
                isModalTarget -> {
                    (slideInVertically(tween(260, easing = smoothDecel)) { it / 4 } +
                        fadeIn(tween(220)))
                        .togetherWith(fadeOut(tween(180)))
                }
                isModalExit -> {
                    fadeIn(tween(220))
                        .togetherWith(
                            slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it / 4 } +
                                fadeOut(tween(180))
                        )
                }
                forward -> {
                    (slideInHorizontally(tween(250, easing = smoothDecel)) { (it * 0.14f).toInt() } +
                        fadeIn(tween(220)))
                        .togetherWith(
                            slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { -(it * 0.08f).toInt() } +
                                fadeOut(tween(160))
                        )
                }
                else -> {
                    (slideInHorizontally(tween(240, easing = smoothDecel)) { -(it * 0.14f).toInt() } +
                        fadeIn(tween(210)))
                        .togetherWith(
                            slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { (it * 0.14f).toInt() } +
                                fadeOut(tween(160))
                        )
                }
            }
        },
        label = "ScreenTransition"
    ) { screen ->
        when (screen) {
            is Screen.LaunchSplash -> LaunchSplashOverlay(
                onFinished = {
                    onIntroSplashFinished()
                    currentScreen = resolveStartDestination(context)
                }
            )

            is Screen.Welcome -> WelcomeScreen(
                onStudentClick = {
                    DevicePreferences.setActiveRole(context, DevicePreferences.ROLE_STUDENT)
                    MembershipReminderWorker.runImmediateCheck(context)
                    currentScreen = Screen.StudentDashboard
                },
                onAdminClick = { currentScreen = Screen.AdminLogin }
            )

            is Screen.AdminLogin -> AdminLoginScreen(
                repository = repository,
                onLoginSuccess = {
                    AuthManager.setAdminLoggedIn(context, true)
                    DevicePreferences.setActiveRole(context, DevicePreferences.ROLE_ADMIN)
                    MembershipReminderWorker.runImmediateCheck(context)
                    currentScreen = Screen.AdminDashboard
                },
                onBack = { currentScreen = Screen.Welcome }
            )

            is Screen.AdminDashboard -> DashboardScreen(
                repository = repository,
                isAdmin = true,
                onHallClick = { hallId -> currentScreen = Screen.Hall(hallId, isAdmin = true) },
                onViewAllStudents = { currentScreen = Screen.StudentList },
                onOpenNotifications = { currentScreen = Screen.Notifications(isAdmin = true) },
                onOpenRevenue = { currentScreen = Screen.Revenue },
                onEditStudent = { student ->
                    currentScreen = Screen.StudentForm(student.hallId, student.seatNumber, student.id)
                },
                onLogout = {
                    AuthManager.setAdminLoggedIn(context, false)
                    DevicePreferences.setActiveRole(context, "")
                    currentScreen = Screen.Welcome
                }
            )

            is Screen.StudentDashboard -> DashboardScreen(
                repository = repository,
                isAdmin = false,
                onHallClick = { hallId -> currentScreen = Screen.Hall(hallId, isAdmin = false) },
                onViewAllStudents = {},
                onOpenNotifications = { currentScreen = Screen.Notifications(isAdmin = false) },
                onOpenRevenue = {},
                onLogout = {
                    DevicePreferences.setActiveRole(context, "")
                    currentScreen = Screen.Welcome
                }
            )

            is Screen.Hall -> HallScreen(
                hallId = screen.hallId,
                isAdmin = screen.isAdmin,
                repository = repository,
                onSeatClick = { hallId, seatNumber, studentId ->
                    if (screen.isAdmin) {
                        currentScreen = Screen.StudentForm(hallId, seatNumber, studentId)
                    }
                },
                onBack = {
                    currentScreen = if (screen.isAdmin) Screen.AdminDashboard else Screen.StudentDashboard
                }
            )

            is Screen.StudentForm -> StudentFormScreen(
                hallId = screen.hallId,
                seatNumber = screen.seatNumber,
                studentId = screen.studentId,
                repository = repository,
                onBack = { currentScreen = Screen.Hall(screen.hallId, isAdmin = true) },
                onSaved = { targetHallId -> currentScreen = Screen.Hall(targetHallId, isAdmin = true) }
            )

            is Screen.StudentList -> StudentListScreen(
                repository = repository,
                onBack = { currentScreen = Screen.AdminDashboard },
                onEditStudent = { student ->
                    currentScreen = Screen.StudentForm(student.hallId, student.seatNumber, student.id)
                }
            )

            is Screen.Notifications -> NotificationCenterScreen(
                repository = repository,
                isAdmin = screen.isAdmin,
                onBack = {
                    currentScreen = if (screen.isAdmin) Screen.AdminDashboard else Screen.StudentDashboard
                },
                onOpenStudent = { student ->
                    currentScreen = Screen.StudentForm(student.hallId, student.seatNumber, student.id)
                }
            )

            is Screen.Revenue -> RevenueScreen(
                repository = repository,
                onBack = { currentScreen = Screen.AdminDashboard }
            )
        }
    }
}

package com.example.swarajlibrary.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.example.swarajlibrary.data.AuthManager
import com.example.swarajlibrary.data.FirestoreRepository
import com.example.swarajlibrary.ui.auth.AdminLoginScreen
import com.example.swarajlibrary.ui.dashboard.DashboardScreen
import com.example.swarajlibrary.ui.hall.HallScreen
import com.example.swarajlibrary.ui.student.StudentFormScreen
import com.example.swarajlibrary.ui.student.StudentListScreen

sealed class Screen {
    object Welcome : Screen()
    object AdminLogin : Screen()
    object AdminDashboard : Screen()
    object StudentDashboard : Screen()
    data class Hall(val hallId: Int, val isAdmin: Boolean) : Screen()
    data class StudentForm(val hallId: Int, val seatNumber: Int, val studentId: String? = null) : Screen()
    object StudentList : Screen()
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun AppNavigation(repository: FirestoreRepository) {
    val context = LocalContext.current
    var currentScreen by remember { mutableStateOf<Screen>(Screen.Welcome) }

    // Back button handling — never close the app unexpectedly
    BackHandler(enabled = currentScreen !is Screen.Welcome) {
        currentScreen = when (val s = currentScreen) {
            is Screen.AdminLogin -> Screen.Welcome
            is Screen.StudentDashboard -> Screen.Welcome
            is Screen.AdminDashboard -> Screen.Welcome
            is Screen.Hall -> if (s.isAdmin) Screen.AdminDashboard else Screen.StudentDashboard
            is Screen.StudentForm -> Screen.Hall(s.hallId, isAdmin = true)
            is Screen.StudentList -> Screen.AdminDashboard
            else -> Screen.Welcome
        }
    }

    // Smooth animated transitions between all screens
    AnimatedContent(
        targetState = currentScreen,
        transitionSpec = {
            (fadeIn(animationSpec = tween(320, easing = FastOutSlowInEasing)) +
             slideInHorizontally(animationSpec = tween(320, easing = FastOutSlowInEasing)) { it / 8 })
                .togetherWith(
             fadeOut(animationSpec = tween(250, easing = FastOutLinearInEasing)) +
             slideOutHorizontally(animationSpec = tween(250, easing = FastOutLinearInEasing)) { -it / 8 }
            )
        },
        label = "ScreenTransition"
    ) { screen ->
        when (screen) {
            is Screen.Welcome -> WelcomeScreen(
                onStudentClick = { currentScreen = Screen.StudentDashboard },
                onAdminClick = { currentScreen = Screen.AdminLogin }
            )

            is Screen.AdminLogin -> AdminLoginScreen(
                repository = repository,
                onLoginSuccess = {
                    AuthManager.setAdminLoggedIn(context, true)
                    currentScreen = Screen.AdminDashboard
                },
                onBack = { currentScreen = Screen.Welcome }
            )

            is Screen.AdminDashboard -> DashboardScreen(
                repository = repository,
                isAdmin = true,
                onHallClick = { hallId -> currentScreen = Screen.Hall(hallId, isAdmin = true) },
                onViewAllStudents = { currentScreen = Screen.StudentList },
                onLogout = {
                    AuthManager.setAdminLoggedIn(context, false)
                    currentScreen = Screen.Welcome
                }
            )

            is Screen.StudentDashboard -> DashboardScreen(
                repository = repository,
                isAdmin = false,
                onHallClick = { hallId -> currentScreen = Screen.Hall(hallId, isAdmin = false) },
                onViewAllStudents = {},
                onLogout = { currentScreen = Screen.Welcome }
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
                onSaved = { currentScreen = Screen.Hall(screen.hallId, isAdmin = true) }
            )

            is Screen.StudentList -> StudentListScreen(
                repository = repository,
                onBack = { currentScreen = Screen.AdminDashboard },
                onEditStudent = { student ->
                    currentScreen = Screen.StudentForm(student.hallId, student.seatNumber, student.id)
                }
            )
        }
    }
}

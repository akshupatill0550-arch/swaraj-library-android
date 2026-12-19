package com.example.swarajlibrary.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.swarajlibrary.data.AuthManager
import com.example.swarajlibrary.data.FirestoreRepository
import com.example.swarajlibrary.theme.*
import com.example.swarajlibrary.ui.animations.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminLoginScreen(
    repository: FirestoreRepository,
    onLoginSuccess: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf(AuthManager.defaultAdminEmail) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf("") }
    var infoMsg by remember { mutableStateOf("") }
    var showChangePasswordDialog by remember { mutableStateOf(false) }

    // Physics shake offset triggered on invalid password attempts
    val cardShakeX = remember { Animatable(0f) }
    var shakeNonce by remember { mutableIntStateOf(0) }
    LaunchedEffect(shakeNonce) {
        if (shakeNonce > 0) {
            listOf(-18f, 18f, -12f, 12f, -6f, 0f).forEach { target ->
                cardShakeX.animateTo(
                    target,
                    animationSpec = spring(stiffness = Spring.StiffnessHigh)
                )
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AuroraCanvasBackground(
            modifier = Modifier.fillMaxSize(),
            intense = false,
            showParticles = true
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = White)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .align(Alignment.Center)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 56.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
            FloatingHeroEmblem(size = 96.dp, accentColor = Gold) {
                Icon(Icons.Default.AdminPanelSettings, null, tint = Gold, modifier = Modifier.size(42.dp))
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.staggeredEntrance(index = 0, delayStepMs = 60)
            ) {
                Text(
                    "Admin Authentication",
                    color = White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Firebase Auth • App Check • Keystore Vault 🔒",
                    color = GoldLight,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredEntrance(index = 1, delayStepMs = 80)
                    .graphicsLayer { translationX = cardShakeX.value * density },
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = White),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it; errorMsg = "" },
                        label = { Text("Admin Email / Username") },
                        placeholder = { Text("admin@swarajlibrary.com or akshupatill0550@gmail.com") },
                        leadingIcon = { Icon(Icons.Default.Email, null, tint = NavyBlue) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NavyBlue, focusedLabelColor = NavyBlue)
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; errorMsg = ""; infoMsg = "" },
                        label = { Text("Admin Password") },
                        placeholder = { Text("Enter admin password") },
                        leadingIcon = { Icon(Icons.Default.Lock, null, tint = NavyBlue) },
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    null, tint = MediumGray
                                )
                            }
                        },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NavyBlue, focusedLabelColor = NavyBlue)
                    )

                    AnimatedVisibility(
                        visible = errorMsg.isNotBlank(),
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(errorMsg, color = StatusRed, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            if (AuthManager.isFirebaseConfigMissingError(errorMsg)) {
                                Surface(
                                    color = StatusOrangeLight,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, GoldDark.copy(alpha = 0.5f))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            "One-Time Firebase Console Setup",
                                            fontWeight = FontWeight.Bold,
                                            color = NavyBlue,
                                            fontSize = 12.sp
                                        )
                                        Text(
                                            "1. Open console.firebase.google.com -> swaraj-library-akshu\n" +
                                                "2. Authentication -> Enable Email/Password\n" +
                                                "3. Users -> Add: ${AuthManager.defaultAdminEmail} or ${AuthManager.secondaryAdminEmail}\n" +
                                                "4. Settings -> Turn OFF 'Enable create (sign-up)'\n" +
                                                "5. Firestore -> Rules -> Publish firestore.rules",
                                            fontSize = 11.sp,
                                            color = DarkGray,
                                            lineHeight = 15.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = infoMsg.isNotBlank(),
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Text(infoMsg, color = StatusGreenDark, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = {
                            if (password.isBlank()) {
                                errorMsg = "Please enter the admin password"
                                shakeNonce++
                                return@Button
                            }
                            val resolvedEmail = AuthManager.formatEmail(email)
                            scope.launch {
                                isLoading = true
                                val result = repository.verifyAdminLogin(context, resolvedEmail, password)
                                isLoading = false
                                if (result.isSuccess) {
                                    onLoginSuccess()
                                } else {
                                    val err = result.exceptionOrNull()?.localizedMessage ?: "Authentication failed"
                                    errorMsg = "❌ $err"
                                    shakeNonce++
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .bouncyPressScale(enabled = !isLoading),
                        colors = ButtonDefaults.buttonColors(containerColor = NavyBlue),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(color = White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Text("Secure Login 🚀", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    TextButton(
                        onClick = { showChangePasswordDialog = true },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Icon(Icons.Default.Key, null, tint = NavyBlue, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Change Password", color = NavyBlue, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            }
        }
    }

    // Change Password Dialog (requires previous password before updating)
    if (showChangePasswordDialog) {
        ChangeAdminPasswordDialog(
            repository = repository,
            emailInput = email,
            keepSignedInAfterUpdate = false,
            onDismiss = { showChangePasswordDialog = false },
            onPasswordChanged = {
                showChangePasswordDialog = false
                password = ""
                errorMsg = ""
                infoMsg = "✅ Password updated! Enter your new password to sign in."
            }
        )
    }
}

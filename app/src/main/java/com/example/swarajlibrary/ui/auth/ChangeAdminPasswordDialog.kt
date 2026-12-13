package com.example.swarajlibrary.ui.auth

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.swarajlibrary.data.AuthManager
import com.example.swarajlibrary.data.FirestoreRepository
import com.example.swarajlibrary.theme.*
import com.example.swarajlibrary.ui.animations.bouncyPressScale
import kotlinx.coroutines.launch

/**
 * Shared dialog requiring verification of the current (previous) admin password
 * right before setting a new password. Used both on AdminLoginScreen and inside Admin Settings.
 */
@Composable
fun ChangeAdminPasswordDialog(
    repository: FirestoreRepository,
    emailInput: String = AuthManager.defaultAdminEmail,
    keepSignedInAfterUpdate: Boolean = false,
    onDismiss: () -> Unit,
    onPasswordChanged: (newPassword: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val resolvedEmail = AuthManager.formatEmail(emailInput.ifBlank { AuthManager.defaultAdminEmail })

    var currentPass by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    var confirmNewPass by remember { mutableStateOf("") }

    var showCurrent by remember { mutableStateOf(false) }
    var showNew by remember { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }

    var dialogError by remember { mutableStateOf("") }
    var isUpdating by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isUpdating) onDismiss() },
        shape = RoundedCornerShape(18.dp),
        containerColor = White,
        icon = {
            Icon(Icons.Default.LockReset, contentDescription = null, tint = GoldDark, modifier = Modifier.size(32.dp))
        },
        title = {
            Text(
                "Change Admin Password",
                fontWeight = FontWeight.ExtraBold,
                color = NavyBlue,
                fontSize = 18.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Enter your current password to verify identity, then choose a new password (min 8 chars) for $resolvedEmail.",
                    fontSize = 12.sp,
                    color = MediumGray
                )

                OutlinedTextField(
                    value = currentPass,
                    onValueChange = { currentPass = it; dialogError = "" },
                    label = { Text("Current (Previous) Password") },
                    leadingIcon = { Icon(Icons.Default.Lock, null, tint = NavyBlue) },
                    trailingIcon = {
                        IconButton(onClick = { showCurrent = !showCurrent }) {
                            Icon(
                                if (showCurrent) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle password",
                                tint = MediumGray
                            )
                        }
                    },
                    visualTransformation = if (showCurrent) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = newPass,
                    onValueChange = { newPass = it; dialogError = "" },
                    label = { Text("New Password (min 8 chars)") },
                    leadingIcon = { Icon(Icons.Default.Key, null, tint = NavyBlue) },
                    trailingIcon = {
                        IconButton(onClick = { showNew = !showNew }) {
                            Icon(
                                if (showNew) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle password",
                                tint = MediumGray
                            )
                        }
                    },
                    visualTransformation = if (showNew) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = confirmNewPass,
                    onValueChange = { confirmNewPass = it; dialogError = "" },
                    label = { Text("Confirm New Password") },
                    leadingIcon = { Icon(Icons.Default.VerifiedUser, null, tint = NavyBlue) },
                    trailingIcon = {
                        IconButton(onClick = { showConfirm = !showConfirm }) {
                            Icon(
                                if (showConfirm) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle password",
                                tint = MediumGray
                            )
                        }
                    },
                    visualTransformation = if (showConfirm) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                AnimatedVisibility(
                    visible = dialogError.isNotBlank(),
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Text(dialogError, color = StatusRed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isUpdating,
                onClick = {
                    val validationErr = AuthManager.validatePasswordChangeInputs(
                        currentPassword = currentPass,
                        newPassword = newPass,
                        confirmNewPassword = confirmNewPass
                    )
                    if (validationErr != null) {
                        dialogError = validationErr
                        return@Button
                    }

                    scope.launch {
                        isUpdating = true
                        val result = repository.changeAdminPassword(
                            context = context,
                            email = resolvedEmail,
                            currentPassword = currentPass,
                            newPassword = newPass
                        )
                        isUpdating = false
                        if (result.isSuccess) {
                            if (!keepSignedInAfterUpdate) {
                                AuthManager.signOut()
                            }
                            Toast.makeText(
                                context,
                                "Admin password updated successfully!",
                                Toast.LENGTH_SHORT
                            ).show()
                            onPasswordChanged(newPass.trim())
                        } else {
                            dialogError = result.exceptionOrNull()?.localizedMessage
                                ?: "Failed to update password"
                        }
                    }
                },
                modifier = Modifier.bouncyPressScale(enabled = !isUpdating),
                colors = ButtonDefaults.buttonColors(containerColor = NavyBlue),
                shape = RoundedCornerShape(10.dp)
            ) {
                if (isUpdating) {
                    CircularProgressIndicator(color = White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Text("Update Password", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !isUpdating, onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

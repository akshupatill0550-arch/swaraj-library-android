package com.example.swarajlibrary.ui.dashboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.swarajlibrary.data.*
import com.example.swarajlibrary.security.SecureVault
import com.example.swarajlibrary.security.SecurityGuard
import com.example.swarajlibrary.security.UpiIntegrityReport
import com.example.swarajlibrary.security.UpiIntegrityStatus
import com.example.swarajlibrary.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun UpiTamperAlertBanner(
    report: UpiIntegrityReport,
    onOpenSettings: () -> Unit,
    onOpenSecurityCenter: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = StatusRedLight),
        border = BorderStroke(1.5.dp, StatusRed)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.GppMaybe, contentDescription = null, tint = StatusRedDark, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "UPI Security Integrity Alert",
                    fontWeight = FontWeight.ExtraBold,
                    color = StatusRedDark,
                    fontSize = 14.sp
                )
            }
            Text(report.message, fontSize = 12.sp, color = DarkGray, lineHeight = 16.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onOpenSettings,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusRed),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("Inspect / Fix UPI", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onOpenSecurityCenter,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, StatusRedDark.copy(alpha = 0.5f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("Security Center", fontSize = 11.sp, color = StatusRedDark, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun SecureLibrarySettingsDialog(
    repository: FirestoreRepository,
    settings: LibrarySettings,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    onOpenChangePassword: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var libraryName by remember(settings) { mutableStateOf(settings.libraryName) }
    var adminPhone by remember(settings) { mutableStateOf(settings.adminPhone) }
    var upiId by remember(settings) { mutableStateOf(settings.upiId) }
    var reminderDays by remember(settings) { mutableStateOf(settings.reminderDaysBefore.toString()) }
    var confirmPassword by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf("") }
    var syncDiagnostic by remember { mutableStateOf("") }

    val upiValid = SecurityGuard.isValidUpiId(upiId)

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        shape = RoundedCornerShape(18.dp),
        containerColor = White,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.VerifiedUser, null, tint = NavyBlue, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Protected Library Settings", fontWeight = FontWeight.Bold, color = NavyBlue, fontSize = 17.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = libraryName,
                    onValueChange = { libraryName = it; errorMsg = "" },
                    label = { Text("Library Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = adminPhone,
                    onValueChange = { if (it.length <= 13) adminPhone = it; errorMsg = "" },
                    label = { Text("Admin Contact / WhatsApp Phone") },
                    placeholder = { Text("Shown on vacant seats for inquiry") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = upiId,
                    onValueChange = { upiId = it; errorMsg = "" },
                    label = { Text("Verified UPI ID (Pinned on Save)") },
                    placeholder = { Text("e.g., swarajlibrary@okaxis") },
                    isError = !upiValid,
                    supportingText = {
                        if (!upiValid) {
                            Text("Invalid UPI VPA format (use name@bankhandle, no spaces/links)", color = StatusRed, fontSize = 11.sp)
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reminderDays,
                    onValueChange = { reminderDays = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Remind Before Expiry (days, 1–7)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    color = OffWhite,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, NavyBlue.copy(alpha = 0.18f))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Re-Authentication Required to Save UPI / Settings",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = NavyBlue
                        )
                        OutlinedTextField(
                            value = confirmPassword,
                            onValueChange = { confirmPassword = it; errorMsg = "" },
                            label = { Text("Enter Admin Password *") },
                            leadingIcon = { Icon(Icons.Default.Lock, null, tint = NavyBlue) },
                            trailingIcon = {
                                IconButton(onClick = { showPass = !showPass }) {
                                    Icon(
                                        if (showPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Toggle password",
                                        tint = MediumGray
                                    )
                                }
                            },
                            visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                if (errorMsg.isNotBlank()) {
                    Text(errorMsg, color = StatusRed, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val (ok, msg) = repository.verifyFirebaseConnection()
                            syncDiagnostic = (if (ok) "✅ " else "❌ ") + msg
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.CloudDone, null, modifier = Modifier.size(16.dp), tint = NavyBlue)
                    Spacer(Modifier.width(6.dp))
                    Text("Test Firebase Live Connection", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NavyBlue)
                }
                if (syncDiagnostic.isNotBlank()) {
                    Text(syncDiagnostic, fontSize = 11.sp, color = if (syncDiagnostic.startsWith("✅")) StatusGreenDark else StatusRed)
                }

                HorizontalDivider(color = LightGray.copy(alpha = 0.6f))
                OutlinedButton(
                    onClick = onOpenChangePassword,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.LockReset, null, modifier = Modifier.size(16.dp), tint = GoldDark)
                    Spacer(Modifier.width(6.dp))
                    Text("Change Admin Password", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NavyBlue)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !saving && upiValid,
                onClick = {
                    if (confirmPassword.isBlank()) {
                        errorMsg = "Please enter your Admin Password to authorize settings/UPI changes."
                        return@Button
                    }
                    scope.launch {
                        saving = true
                        errorMsg = ""
                        val res = repository.updateLibrarySettings(
                            context = context,
                            currentPassword = confirmPassword,
                            settings = LibrarySettings(
                                libraryName = libraryName.trim().ifBlank { "Swaraj Library" },
                                adminPhone = adminPhone.trim(),
                                reminderDaysBefore = (reminderDays.toIntOrNull() ?: 3).coerceIn(1, 7),
                                upiId = upiId.trim()
                            )
                        )
                        saving = false
                        if (res.isSuccess) {
                            Toast.makeText(context, "Settings verified, saved & UPI pinned!", Toast.LENGTH_SHORT).show()
                            onSaved()
                        } else {
                            errorMsg = res.exceptionOrNull()?.localizedMessage ?: "Failed to verify or save settings"
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NavyBlue)
            ) {
                Text(if (saving) "Verifying..." else "Verify & Save")
            }
        },
        dismissButton = {
            TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AdminSecurityCenterDialog(
    repository: FirestoreRepository,
    settings: LibrarySettings,
    upiIntegrity: UpiIntegrityReport,
    auditLogs: List<SecurityAuditLog>,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    onUpiPinned: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sigSha256 = remember { SecurityGuard.getAppSignatureSha256(context) }
    val isDebugBuild = remember { SecurityGuard.isAppDebuggable(context) }
    val isFirebaseAuthed = AuthManager.isUserAuthenticated()

    var pinPassword by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf("") }
    var pinning by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(18.dp),
        containerColor = White,
        icon = {
            Icon(
                imageVector = if (upiIntegrity.status == UpiIntegrityStatus.TAMPERED_OR_CHANGED || upiIntegrity.status == UpiIntegrityStatus.INVALID_FORMAT) {
                    Icons.Default.GppMaybe
                } else {
                    Icons.Default.VerifiedUser
                },
                contentDescription = null,
                tint = if (upiIntegrity.status == UpiIntegrityStatus.TAMPERED_OR_CHANGED) StatusRed else NavyBlue,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text("High-Security Defense Status", fontWeight = FontWeight.ExtraBold, color = NavyBlue, fontSize = 17.sp)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SecurityStatusRow(
                    title = "Firebase Auth Server Session",
                    detail = if (isFirebaseAuthed) "Verified (${AuthManager.getCurrentUserEmail()})" else "Not signed in",
                    ok = isFirebaseAuthed
                )
                SecurityStatusRow(
                    title = "UPI Integrity & Pinning",
                    detail = upiIntegrity.message,
                    ok = upiIntegrity.status == UpiIntegrityStatus.VERIFIED
                )
                SecurityStatusRow(
                    title = "Firebase App Check",
                    detail = SecurityGuard.appCheckStatus,
                    ok = SecurityGuard.appCheckStatus.contains("Active")
                )
                SecurityStatusRow(
                    title = "Screen Capture Shield",
                    detail = "FLAG_SECURE active on Admin, UPI & Revenue screens",
                    ok = true
                )
                SecurityStatusRow(
                    title = "Keystore Vault & Network",
                    detail = "AES-256-GCM Keystore • Backups Off • HTTPS Only",
                    ok = true
                )
                SecurityStatusRow(
                    title = "APK Build & Signing SHA-256",
                    detail = "${if (isDebugBuild) "Debug APK" else "Release Obfuscated (R8)"} • ${sigSha256.take(23)}...",
                    ok = !isDebugBuild,
                    onClickCopy = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("APK SHA-256", sigSha256))
                        Toast.makeText(context, "APK Signing SHA-256 copied!", Toast.LENGTH_SHORT).show()
                    }
                )

                if (settings.upiId.isNotBlank() && upiIntegrity.status == UpiIntegrityStatus.UNPINNED) {
                    Surface(
                        color = StatusOrangeLight,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, GoldDark.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "Pin Existing UPI (${SecurityGuard.maskUpiId(settings.upiId)}) to This Device",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = NavyBlue
                            )
                            OutlinedTextField(
                                value = pinPassword,
                                onValueChange = { pinPassword = it; pinError = "" },
                                label = { Text("Confirm Admin Password") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (pinError.isNotBlank()) {
                                Text(pinError, color = StatusRed, fontSize = 11.sp)
                            }
                            Button(
                                enabled = !pinning && pinPassword.isNotBlank(),
                                onClick = {
                                    scope.launch {
                                        pinning = true
                                        val res = repository.pinExistingCloudUpiWithPassword(
                                            context = context,
                                            currentPassword = pinPassword,
                                            cloudUpiId = settings.upiId
                                        )
                                        pinning = false
                                        if (res.isSuccess) {
                                            Toast.makeText(context, "UPI pinned securely!", Toast.LENGTH_SHORT).show()
                                            onUpiPinned()
                                        } else {
                                            pinError = res.exceptionOrNull()?.localizedMessage ?: "Verification failed"
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NavyBlue),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (pinning) "Pinning..." else "Verify Password & Pin UPI", fontSize = 12.sp)
                            }
                        }
                    }
                }

                if (auditLogs.isNotEmpty()) {
                    HorizontalDivider(color = LightGray.copy(alpha = 0.6f))
                    Text("Recent Immutable Security Audit", fontWeight = FontWeight.Bold, color = NavyBlue, fontSize = 12.sp)
                    val sdf = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }
                    auditLogs.take(5).forEach { log ->
                        Text(
                            "• ${sdf.format(Date(log.createdAt))} — ${log.summary}" +
                                if (log.newUpiMasked.isNotBlank()) " (${log.newUpiMasked})" else "",
                            fontSize = 11.sp,
                            color = DarkGray,
                            lineHeight = 15.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onOpenSettings,
                colors = ButtonDefaults.buttonColors(containerColor = NavyBlue)
            ) {
                Text("UPI & Settings")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun SecurityStatusRow(
    title: String,
    detail: String,
    ok: Boolean,
    onClickCopy: (() -> Unit)? = null
) {
    Surface(
        color = if (ok) Color(0xFFF0FDF4) else StatusOrangeLight.copy(alpha = 0.65f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, (if (ok) StatusGreen else GoldDark).copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = if (ok) StatusGreenDark else GoldDark,
                modifier = Modifier.size(16.dp).padding(top = 2.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = NavyBlue)
                Text(detail, fontSize = 11.sp, color = DarkGray, lineHeight = 14.sp)
            }
            if (onClickCopy != null) {
                IconButton(onClick = onClickCopy, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy SHA-256", tint = NavyBlue, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

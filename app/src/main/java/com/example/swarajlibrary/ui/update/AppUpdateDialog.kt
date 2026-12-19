package com.example.swarajlibrary.ui.update

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.swarajlibrary.BuildConfig
import com.example.swarajlibrary.theme.*
import com.example.swarajlibrary.update.*
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private enum class UpdateModalStage {
    CHECKING,
    UP_TO_DATE,
    AVAILABLE,
    DOWNLOADING,
    NEEDS_INSTALL_PERMISSION,
    READY_TO_INSTALL,
    ERROR
}

private fun formatMb(bytes: Long): String {
    if (bytes <= 0L) return "—"
    return String.format(Locale.US, "%.1f MB", bytes.toDouble() / (1024.0 * 1024.0))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppUpdateBannerCard(
    manifest: AppUpdateManifest,
    isMandatory: Boolean,
    onUpdateNow: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = NavyBlue),
        border = BorderStroke(1.5.dp, Gold)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Gold.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.SystemUpdate, null, tint = GoldLight, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "App Update Available • v${manifest.latestVersionName}",
                        color = White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        maxLines = 2
                    )
                    val sizeText = if (manifest.apkSizeBytes > 0L) " (${formatMb(manifest.apkSizeBytes)})" else ""
                    Text(
                        "Installed: v${BuildConfig.VERSION_NAME}$sizeText",
                        color = GoldLight,
                        fontSize = 11.sp
                    )
                }
                if (!isMandatory) {
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Dismiss update", tint = White.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                    }
                }
            }
            if (manifest.releaseNotes.isNotBlank()) {
                Text(
                    manifest.releaseNotes,
                    color = White.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onUpdateNow,
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = NavyBlueDark),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.heightIn(min = 38.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Download, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Update Now", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppVersionFooterCard(
    availableManifest: AppUpdateManifest?,
    isChecking: Boolean,
    onCheckUpdates: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasUpdate = availableManifest != null &&
        availableManifest.isUpdateAvailable(BuildConfig.VERSION_CODE)
    val latestVersionLabel = availableManifest?.latestVersionName

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = White),
        border = BorderStroke(1.dp, if (hasUpdate) Gold else LightGray.copy(alpha = 0.55f))
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (hasUpdate) Gold.copy(alpha = 0.18f) else OffWhite),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (hasUpdate) Icons.Default.SystemUpdate else Icons.Default.Verified,
                        contentDescription = null,
                        tint = if (hasUpdate) GoldDark else NavyBlue,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        "Swaraj Library v${BuildConfig.VERSION_NAME}",
                        fontWeight = FontWeight.Bold,
                        color = NavyBlue,
                        fontSize = 13.sp
                    )
                    Text(
                        when {
                            isChecking -> "Checking for latest release..."
                            hasUpdate && latestVersionLabel != null -> "Update v$latestVersionLabel ready"
                            else -> "Tap to check or install app updates"
                        },
                        color = if (hasUpdate) GoldDark else MediumGray,
                        fontSize = 11.sp
                    )
                }
            }

            FilledTonalButton(
                onClick = onCheckUpdates,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (hasUpdate) NavyBlue else OffWhite,
                    contentColor = if (hasUpdate) White else NavyBlue
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.heightIn(min = 38.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = if (hasUpdate) "Install Update" else "Check Updates",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun AppUpdateDialog(
    initialManifest: AppUpdateManifest?,
    onManifestLoaded: (AppUpdateManifest?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var manifest by remember(initialManifest) { mutableStateOf(initialManifest) }
    var stage by remember(initialManifest) {
        mutableStateOf(
            if (initialManifest != null && initialManifest.isUpdateAvailable(BuildConfig.VERSION_CODE)) {
                UpdateModalStage.AVAILABLE
            } else {
                UpdateModalStage.CHECKING
            }
        )
    }
    var downloadedBytes by remember { mutableLongStateOf(0L) }
    var totalBytes by remember { mutableLongStateOf(0L) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }
    var errorMessage by remember { mutableStateOf("") }
    var waitingPermissionReturn by remember { mutableStateOf(false) }

    fun runCheck() {
        stage = UpdateModalStage.CHECKING
        errorMessage = ""
        scope.launch {
            when (val res = AppUpdateManager.checkForUpdates()) {
                is UpdateCheckOutcome.Available -> {
                    manifest = res.manifest
                    onManifestLoaded(res.manifest)
                    stage = UpdateModalStage.AVAILABLE
                }
                is UpdateCheckOutcome.UpToDate -> {
                    manifest = res.manifest
                    onManifestLoaded(null)
                    stage = UpdateModalStage.UP_TO_DATE
                }
                is UpdateCheckOutcome.Error -> {
                    errorMessage = res.message
                    stage = UpdateModalStage.ERROR
                }
            }
        }
    }

    fun startDownload(targetManifest: AppUpdateManifest) {
        stage = UpdateModalStage.DOWNLOADING
        downloadedBytes = 0L
        totalBytes = targetManifest.apkSizeBytes
        errorMessage = ""
        scope.launch {
            when (val outcome = AppUpdateManager.downloadAndVerifyApk(context, targetManifest) { read, total ->
                downloadedBytes = read
                if (total > 0L) totalBytes = total
            }) {
                is ApkDownloadOutcome.Ready -> {
                    downloadedApk = outcome.apkFile
                    when (val launchRes = AppUpdateManager.launchPackageInstaller(context, outcome.apkFile)) {
                        is InstallLaunchResult.Launched -> {
                            stage = UpdateModalStage.READY_TO_INSTALL
                        }
                        is InstallLaunchResult.NeedsUnknownSourcePermission -> {
                            stage = UpdateModalStage.NEEDS_INSTALL_PERMISSION
                        }
                        is InstallLaunchResult.Error -> {
                            errorMessage = launchRes.message
                            stage = UpdateModalStage.ERROR
                        }
                    }
                }
                is ApkDownloadOutcome.Error -> {
                    errorMessage = outcome.message
                    stage = UpdateModalStage.ERROR
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (stage == UpdateModalStage.CHECKING) {
            runCheck()
        }
    }

    // Automatically re-check permission when user toggles "Allow from this source" and returns
    DisposableEffect(lifecycleOwner, downloadedApk, waitingPermissionReturn) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && waitingPermissionReturn) {
                waitingPermissionReturn = false
                val apk = downloadedApk
                if (apk != null && apk.exists() && AppUpdateManager.canRequestPackageInstalls(context)) {
                    when (val res = AppUpdateManager.launchPackageInstaller(context, apk)) {
                        is InstallLaunchResult.Launched -> stage = UpdateModalStage.READY_TO_INSTALL
                        is InstallLaunchResult.NeedsUnknownSourcePermission -> stage = UpdateModalStage.NEEDS_INSTALL_PERMISSION
                        is InstallLaunchResult.Error -> {
                            errorMessage = res.message
                            stage = UpdateModalStage.ERROR
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isDownloading = stage == UpdateModalStage.DOWNLOADING

    Dialog(onDismissRequest = { if (!isDownloading) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = White,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(NavyBlue.copy(alpha = 0.08f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.SystemUpdate, null, tint = NavyBlue, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Swaraj Library Updates",
                            fontWeight = FontWeight.ExtraBold,
                            color = NavyBlue,
                            fontSize = 16.sp
                        )
                        Text(
                            "Installed: v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                            color = MediumGray,
                            fontSize = 11.sp
                        )
                    }
                    if (!isDownloading) {
                        IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = MediumGray)
                        }
                    }
                }

                when (stage) {
                    UpdateModalStage.CHECKING -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp, color = NavyBlue)
                            Spacer(Modifier.width(12.dp))
                            Text("Checking for latest release...", color = DarkGray, fontSize = 13.sp)
                        }
                    }

                    UpdateModalStage.UP_TO_DATE -> {
                        Surface(
                            color = StatusGreenLight,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.CheckCircle, null, tint = StatusGreen, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "You are running the latest version (v${BuildConfig.VERSION_NAME}).",
                                    color = StatusGreenDark,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { runCheck() },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 42.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Re-check", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = onDismiss,
                                colors = ButtonDefaults.buttonColors(containerColor = NavyBlue),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 42.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Done", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    UpdateModalStage.AVAILABLE -> {
                        val m = manifest
                        if (m != null) {
                            Surface(
                                color = OffWhite,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Gold.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        "New Version: v${m.latestVersionName} (${formatMb(m.apkSizeBytes)})",
                                        fontWeight = FontWeight.ExtraBold,
                                        color = NavyBlue,
                                        fontSize = 14.sp
                                    )
                                    if (m.releaseNotes.isNotBlank()) {
                                        Text(
                                            m.releaseNotes,
                                            color = DarkGray,
                                            fontSize = 12.sp,
                                            lineHeight = 17.sp
                                        )
                                    }
                                    Text(
                                        "SHA-256 & signature verified before install.",
                                        color = StatusGreenDark,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            Button(
                                onClick = { startDownload(m) },
                                colors = ButtonDefaults.buttonColors(containerColor = NavyBlue),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp)
                            ) {
                                Icon(Icons.Default.Download, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Download & Install v${m.latestVersionName}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            OutlinedButton(
                                onClick = { AppUpdateManager.openUrlInBrowser(context, m.portalUrl) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 40.dp)
                            ) {
                                Text("Open Download Page in Browser", fontSize = 12.sp, color = NavyBlue)
                            }
                        }
                    }

                    UpdateModalStage.DOWNLOADING -> {
                        val fraction = if (totalBytes > 0L) {
                            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        val pct = (fraction * 100f).toInt()
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                if (totalBytes > 0L && downloadedBytes >= totalBytes) {
                                    "Verifying signature & SHA-256..."
                                } else {
                                    "Downloading verified APK ($pct%)..."
                                },
                                fontWeight = FontWeight.Bold,
                                color = NavyBlue,
                                fontSize = 13.sp
                            )
                            if (totalBytes > 0L) {
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = GoldDark,
                                    trackColor = OffWhite
                                )
                                Text(
                                    "${formatMb(downloadedBytes)} / ${formatMb(totalBytes)}",
                                    color = MediumGray,
                                    fontSize = 11.sp
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = GoldDark,
                                    trackColor = OffWhite
                                )
                            }
                        }
                    }

                    UpdateModalStage.NEEDS_INSTALL_PERMISSION -> {
                        Surface(
                            color = OffWhite,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Gold),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    "One-Time Permission Needed",
                                    fontWeight = FontWeight.Bold,
                                    color = NavyBlue,
                                    fontSize = 13.sp
                                )
                                Text(
                                    "Tap below to turn ON 'Allow from this source' for Swaraj Library, then press Back to start the update.",
                                    color = DarkGray,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp
                                )
                            }
                        }
                        Button(
                            onClick = {
                                waitingPermissionReturn = true
                                context.startActivity(AppUpdateManager.createUnknownSourcesSettingsIntent(context))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = NavyBlueDark),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                        ) {
                            Icon(Icons.Default.Settings, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Allow App Updates", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                        }
                    }

                    UpdateModalStage.READY_TO_INSTALL -> {
                        val apk = downloadedApk
                        Surface(
                            color = StatusGreenLight,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.VerifiedUser, null, tint = StatusGreen, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Verified update package ready. Tap Install below if the installer didn't open.",
                                    color = StatusGreenDark,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        if (apk != null) {
                            Button(
                                onClick = {
                                    when (val res = AppUpdateManager.launchPackageInstaller(context, apk)) {
                                        is InstallLaunchResult.Launched -> {}
                                        is InstallLaunchResult.NeedsUnknownSourcePermission -> stage = UpdateModalStage.NEEDS_INSTALL_PERMISSION
                                        is InstallLaunchResult.Error -> {
                                            errorMessage = res.message
                                            stage = UpdateModalStage.ERROR
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NavyBlue),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp)
                            ) {
                                Text("Install Now", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }

                    UpdateModalStage.ERROR -> {
                        Surface(
                            color = StatusRedLight,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                errorMessage.ifBlank { "Update check or download failed." },
                                color = StatusRedDark,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { AppUpdateManager.openUrlInBrowser(context, manifest?.portalUrl ?: AppUpdateManager.PORTAL_FALLBACK_URL) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 42.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Web Portal", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = {
                                    val m = manifest
                                    if (m != null && m.isUpdateAvailable(BuildConfig.VERSION_CODE)) {
                                        startDownload(m)
                                    } else {
                                        runCheck()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NavyBlue),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 42.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Retry", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

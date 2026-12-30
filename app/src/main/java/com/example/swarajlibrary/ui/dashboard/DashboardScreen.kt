package com.example.swarajlibrary.ui.dashboard

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.swarajlibrary.BuildConfig
import com.example.swarajlibrary.data.*
import com.example.swarajlibrary.notifications.DevicePreferences
import com.example.swarajlibrary.notifications.MembershipReminderWorker
import com.example.swarajlibrary.notifications.NotificationHelper
import com.example.swarajlibrary.security.SecureVault
import com.example.swarajlibrary.security.SecurityGuard
import com.example.swarajlibrary.security.UpiIntegrityStatus
import com.example.swarajlibrary.theme.*
import com.example.swarajlibrary.ui.animations.*
import com.example.swarajlibrary.ui.auth.ChangeAdminPasswordDialog
import com.example.swarajlibrary.ui.common.ContactActions
import com.example.swarajlibrary.ui.common.rememberCurrentDayMidnight
import com.example.swarajlibrary.ui.update.*
import com.example.swarajlibrary.update.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.absoluteValue

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    repository: FirestoreRepository,
    isAdmin: Boolean = false,
    onHallClick: (Int) -> Unit,
    onViewAllStudents: () -> Unit,
    onOpenNotifications: () -> Unit = {},
    onOpenRevenue: () -> Unit = {},
    onEditStudent: (Student) -> Unit = {},
    onLogout: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val allStudents by repository.getAllStudents().collectAsState(initial = emptyList())
    val firestoreNotifs by repository.getNotificationsFlow().collectAsState(initial = emptyList())
    val settings by repository.getLibrarySettingsFlow().collectAsState(initial = LibrarySettings())
    val auditLogs by if (isAdmin) {
        repository.getSecurityAuditLogsFlow().collectAsState(initial = emptyList())
    } else {
        remember { mutableStateOf(emptyList()) }
    }
    val syncState by repository.syncState.collectAsState()

    val prefsVersion by DevicePreferences.changes.collectAsState()
    val readIds = remember(prefsVersion) { DevicePreferences.getReadIds(context) }
    val dismissedAlertIds = remember(prefsVersion) { DevicePreferences.getDismissedAlertIds(context) }
    val dismissedNoticeIds = remember(prefsVersion) { DevicePreferences.getDismissedNoticeIds(context) }
    val dismissedBannerKey = remember(prefsVersion) { DevicePreferences.getDismissedBannerKey(context) }
    var linkedRefreshKey by remember { mutableIntStateOf(0) }
    var vaultRefreshKey by remember { mutableIntStateOf(0) }
    var showLinkSeatDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showSecurityCenterDialog by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showLogoutConfirmDialog by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var availableUpdateManifest by remember { mutableStateOf<AppUpdateManifest?>(null) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateBannerDismissed by rememberSaveable { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    val expandedAlertSections = remember { mutableStateMapOf<String, Boolean>() }
    val renewingStudentIds = remember { mutableStateListOf<String>() }
    val isCompactTopBar = LocalConfiguration.current.screenWidthDp < 440
    val currentDayMidnight = rememberCurrentDayMidnight()

    val upiIntegrity = remember(settings.upiId, vaultRefreshKey) {
        SecurityGuard.evaluateUpiIntegrity(
            cloudUpiId = settings.upiId,
            pinnedUpiId = SecureVault.getTrustedUpi(context),
            pinnedUpiHash = SecureVault.getTrustedUpiHash(context)
        )
    }

    val linkedStudent = remember(allStudents, linkedRefreshKey, isAdmin) {
        if (isAdmin) null else MembershipReminderWorker.resolveLinkedStudent(context, allStudents)
    }

    val rawAlerts = remember(allStudents, settings, linkedStudent, isAdmin, currentDayMidnight) {
        if (isAdmin) {
            ReminderEngine.generateAlerts(allStudents, settings.reminderDaysBefore, todayMidnight = currentDayMidnight)
        } else if (linkedStudent != null) {
            ReminderEngine.generateAlerts(listOf(linkedStudent), settings.reminderDaysBefore, todayMidnight = currentDayMidnight)
        } else {
            emptyList()
        }
    }
    val alerts = remember(rawAlerts, dismissedAlertIds) {
        ReminderEngine.filterVisibleAlerts(rawAlerts, dismissedAlertIds)
    }

    val relevantNotices = remember(firestoreNotifs, isAdmin, linkedStudent, dismissedNoticeIds) {
        val linkedId = linkedStudent?.id ?: DevicePreferences.getLinkedStudentId(context)
        val linkedPhone = linkedStudent?.phone ?: DevicePreferences.getLinkedPhone(context)
        ReminderEngine.filterVisibleNotices(
            notices = firestoreNotifs,
            isAdmin = isAdmin,
            linkedStudentId = linkedId,
            linkedPhone = linkedPhone,
            dismissedNoticeIds = dismissedNoticeIds,
            includeAllStudentBroadcastsForAdmin = false
        )
    }

    val unreadNotices = relevantNotices.filter { !readIds.contains(it.id) }
    val latestBannerKey = "${alerts.firstOrNull()?.id ?: "none"}_${unreadNotices.firstOrNull()?.id ?: "none"}"
    val isBannerDismissed = dismissedBannerKey == latestBannerKey

    val unreadAlertCount = alerts.count { !readIds.contains(it.id) } + unreadNotices.size

    // Trigger system heads-up notifications after initial UI frame renders smoothly
    LaunchedEffect(allStudents, firestoreNotifs, isAdmin, linkedRefreshKey) {
        if (allStudents.isNotEmpty() || firestoreNotifs.isNotEmpty()) {
            delay(850L)
            MembershipReminderWorker.runCheckNow(context, forceResend = false)
        }
    }

    // Check hosted version.json in the background for app updates
    LaunchedEffect(Unit) {
        delay(1100L)
        isCheckingUpdate = true
        try {
            when (val res = AppUpdateManager.checkForUpdates()) {
                is UpdateCheckOutcome.Available -> availableUpdateManifest = res.manifest
                is UpdateCheckOutcome.UpToDate -> availableUpdateManifest = null
                is UpdateCheckOutcome.Error -> {}
            }
        } finally {
            isCheckingUpdate = false
        }
    }

    val expiredAlerts = remember(alerts) { alerts.filter { it.alertCategory == "EXPIRED" } }
    val expiringTodayAlerts = remember(alerts) { alerts.filter { it.alertCategory == "EXPIRING_TODAY" } }
    val expiringSoonAlerts = remember(alerts) { alerts.filter { it.alertCategory == "EXPIRING_SOON" } }
    val pendingFeeAlerts = remember(alerts) { alerts.filter { it.alertCategory == "FEE_PENDING" } }

    val (bellTilt, badgePulse) = if (unreadAlertCount > 0) {
        val infiniteBell = rememberInfiniteTransition(label = "bell_pulse")
        val tilt by infiniteBell.animateFloat(
            initialValue = -7f,
            targetValue = 7f,
            animationSpec = infiniteRepeatable(
                animation = tween(650, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bell_tilt"
        )
        val pulse by infiniteBell.animateFloat(
            initialValue = 1f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "badge_pulse"
        )
        tilt to pulse
    } else {
        0f to 1f
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Gold.copy(alpha = 0.2f))
                                .border(1.dp, Gold, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.AutoMirrored.Filled.MenuBook, null, tint = Gold, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                settings.libraryName.ifBlank { "Swaraj Library" },
                                style = MaterialTheme.typography.titleMedium,
                                color = White,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                if (isAdmin) "Admin Mode" else "Student Portal",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldLight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    // Notification Bell with Live Pulsing Badge
                    IconButton(onClick = onOpenNotifications) {
                        BadgedBox(
                            badge = {
                                if (unreadAlertCount > 0) {
                                    Badge(
                                        containerColor = StatusRed,
                                        contentColor = White,
                                        modifier = Modifier.graphicsLayer {
                                            scaleX = badgePulse
                                            scaleY = badgePulse
                                        }
                                    ) {
                                        Text(
                                            if (unreadAlertCount > 99) "99+" else unreadAlertCount.toString(),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                Icons.Default.Notifications,
                                contentDescription = "Notifications",
                                tint = White,
                                modifier = Modifier.graphicsLayer {
                                    if (unreadAlertCount > 0) rotationZ = bellTilt
                                }
                            )
                        }
                    }

                    if (isAdmin) {
                        IconButton(onClick = { showSecurityCenterDialog = true }) {
                            Icon(
                                imageVector = if (upiIntegrity.status == UpiIntegrityStatus.TAMPERED_OR_CHANGED || upiIntegrity.status == UpiIntegrityStatus.INVALID_FORMAT) {
                                    Icons.Default.GppMaybe
                                } else {
                                    Icons.Default.VerifiedUser
                                },
                                contentDescription = "Security Center",
                                tint = when (upiIntegrity.status) {
                                    UpiIntegrityStatus.TAMPERED_OR_CHANGED, UpiIntegrityStatus.INVALID_FORMAT -> StatusRed
                                    UpiIntegrityStatus.VERIFIED -> Color(0xFF4ADE80)
                                    UpiIntegrityStatus.UNPINNED -> GoldLight
                                }
                            )
                        }
                        if (isCompactTopBar) {
                            IconButton(onClick = { showSettingsDialog = true }) {
                                Icon(Icons.Default.Settings, contentDescription = "Library Settings", tint = White)
                            }
                            Box {
                                IconButton(onClick = { showOverflowMenu = true }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "More actions", tint = White)
                                }
                                DropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Revenue & Payments") },
                                        leadingIcon = { Icon(Icons.Default.CurrencyRupee, null, tint = GoldDark) },
                                        onClick = { showOverflowMenu = false; onOpenRevenue() }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Student Directory") },
                                        leadingIcon = { Icon(Icons.Default.People, null, tint = NavyBlue) },
                                        onClick = { showOverflowMenu = false; onViewAllStudents() }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Check App Updates") },
                                        leadingIcon = { Icon(Icons.Default.SystemUpdate, null, tint = GoldDark) },
                                        onClick = { showOverflowMenu = false; showUpdateDialog = true }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Log Out", color = StatusRed) },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.Logout, null, tint = StatusRed) },
                                        onClick = { showOverflowMenu = false; showLogoutConfirmDialog = true }
                                    )
                                }
                            }
                        } else {
                            IconButton(onClick = onOpenRevenue) {
                                Icon(Icons.Default.CurrencyRupee, contentDescription = "Revenue & Payments", tint = GoldLight)
                            }
                            IconButton(onClick = { showSettingsDialog = true }) {
                                Icon(Icons.Default.Settings, contentDescription = "Library Settings", tint = White)
                            }
                            IconButton(onClick = onViewAllStudents) {
                                Icon(Icons.Default.People, contentDescription = "All Students", tint = White)
                            }
                            IconButton(onClick = { showLogoutConfirmDialog = true }) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "Log Out",
                                    tint = White
                                )
                            }
                        }
                    } else {
                        IconButton(onClick = { showLogoutConfirmDialog = true }) {
                            Icon(
                                Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Switch Portal",
                                tint = White
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NavyBlue)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(OffWhite)
                .padding(padding),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            // Header Welcome Banner
            item {
                HeaderWelcomeBanner(
                    isAdmin = isAdmin,
                    unreadCount = unreadAlertCount,
                    syncState = syncState,
                    dayMidnight = currentDayMidnight,
                    onBellClick = onOpenNotifications
                )
            }

            // In-App Update Available Banner (when a newer verified build is published)
            val updateManifest = availableUpdateManifest
            if (updateManifest != null &&
                updateManifest.isUpdateAvailable(BuildConfig.VERSION_CODE) &&
                (!updateBannerDismissed || updateManifest.isMandatory(BuildConfig.VERSION_CODE))
            ) {
                item {
                    AppUpdateBannerCard(
                        manifest = updateManifest,
                        isMandatory = updateManifest.isMandatory(BuildConfig.VERSION_CODE),
                        onUpdateNow = { showUpdateDialog = true },
                        onDismiss = { updateBannerDismissed = true },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }

            // Security Tamper Warning if Cloud UPI was altered outside this Admin device
            if (isAdmin && (upiIntegrity.status == UpiIntegrityStatus.TAMPERED_OR_CHANGED || upiIntegrity.status == UpiIntegrityStatus.INVALID_FORMAT)) {
                item {
                    UpiTamperAlertBanner(
                        report = upiIntegrity,
                        onOpenSettings = { showSettingsDialog = true },
                        onOpenSecurityCenter = { showSecurityCenterDialog = true },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            // Live In-App Floating Notification Banner (on-screen alert)
            item {
                AnimatedVisibility(
                    visible = !isBannerDismissed && (alerts.isNotEmpty() || unreadNotices.isNotEmpty()),
                    enter = expandVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) + fadeIn(tween(300)),
                    exit = shrinkVertically(tween(240)) + fadeOut(tween(200))
                ) {
                    LiveOnScreenNotificationCard(
                        isAdmin = isAdmin,
                        alerts = alerts,
                        unreadNotices = unreadNotices,
                        onOpenCenter = onOpenNotifications,
                        onDismiss = {
                            val showingNotice = unreadNotices.isNotEmpty() &&
                                (unreadNotices.first().type == LibraryNotification.TYPE_SEAT_VACATED || alerts.isEmpty())
                            if (showingNotice) {
                                DevicePreferences.dismissNotice(context, unreadNotices.first().id)
                                Toast.makeText(context, "Notice deleted", Toast.LENGTH_SHORT).show()
                            } else if (alerts.isNotEmpty() && (!isAdmin || alerts.size == 1)) {
                                DevicePreferences.dismissAlert(context, alerts.first().id)
                                Toast.makeText(context, "Alert deleted", Toast.LENGTH_SHORT).show()
                            } else {
                                DevicePreferences.setDismissedBannerKey(context, latestBannerKey)
                            }
                        }
                    )
                }
            }

            // Student Mode: Personal Linked Seat & Monthly Fee Card + Notices
            if (!isAdmin) {
                item {
                    StudentMembershipTrackerCard(
                        linkedStudent = linkedStudent,
                        settings = settings,
                        todayMidnight = currentDayMidnight,
                        onLinkClick = { showLinkSeatDialog = true },
                        onUnlinkClick = {
                            DevicePreferences.clearLinkedStudent(context)
                            linkedRefreshKey++
                            Toast.makeText(context, "Seat unlinked from this device", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }

                if (relevantNotices.isNotEmpty()) {
                    item {
                        StudentNoticesStrip(
                            notices = relevantNotices.take(2),
                            readIds = readIds,
                            onViewAll = onOpenNotifications,
                            onDismissLatest = { notice ->
                                DevicePreferences.dismissNotice(context, notice.id)
                                Toast.makeText(context, "Notice deleted", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Stats Row
            item {
                StatsRow(
                    allStudents = allStudents,
                    repository = repository,
                    isAdmin = isAdmin,
                    todayMidnight = currentDayMidnight,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            // Admin Revenue Quick Card + Student Directory Quick Button
            if (isAdmin) {
                item {
                    AdminQuickActionsRow(
                        allStudents = allStudents,
                        repository = repository,
                        onOpenRevenue = onOpenRevenue,
                        onViewAllStudents = onViewAllStudents,
                        onOpenAlerts = onOpenNotifications,
                        alertCount = alerts.size,
                        todayMidnight = currentDayMidnight,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
            }

            // Study Halls Carousel + Quick Jump Chips
            item {
                HallSlidesSection(
                    allStudents = allStudents,
                    isAdmin = isAdmin,
                    onHallClick = onHallClick
                )
            }

            // Admin Actionable Expiry & Fee Due Lists
            if (isAdmin) {
                val alertSections = listOf(
                    DashboardAlertSectionSpec(
                        alerts = expiredAlerts,
                        icon = Icons.Default.Warning,
                        tint = StatusRed,
                        title = "Expired & Overdue (${expiredAlerts.size})",
                        isPendingFeeSection = false
                    ),
                    DashboardAlertSectionSpec(
                        alerts = expiringTodayAlerts,
                        icon = Icons.Default.NotificationsActive,
                        tint = StatusOrange,
                        title = "Ending Today (${expiringTodayAlerts.size})",
                        isPendingFeeSection = false
                    ),
                    DashboardAlertSectionSpec(
                        alerts = expiringSoonAlerts,
                        icon = Icons.Default.Schedule,
                        tint = GoldDark,
                        title = "Ending in Next ${settings.reminderDaysBefore} Days (${expiringSoonAlerts.size})",
                        isPendingFeeSection = false
                    ),
                    DashboardAlertSectionSpec(
                        alerts = pendingFeeAlerts,
                        icon = Icons.Default.AccountBalanceWallet,
                        tint = StatusPurple,
                        title = "Pending Fee Payments (${pendingFeeAlerts.size})",
                        isPendingFeeSection = true
                    )
                )
                alertSections.filter { it.alerts.isNotEmpty() }.forEach { section ->
                    val sectionExpanded = expandedAlertSections[section.title] == true
                    val visibleAlerts = if (sectionExpanded || section.alerts.size <= 10) {
                        section.alerts
                    } else {
                        section.alerts.take(10)
                    }
                    item {
                        SectionTitleRow(
                            icon = section.icon,
                            tint = section.tint,
                            title = section.title
                        )
                    }
                    items(visibleAlerts, key = { it.id }) { alert ->
                        AdminAlertStudentCard(
                            alert = alert,
                            settings = settings,
                            onEdit = { onEditStudent(alert.student) },
                            onRenew = {
                                if (renewingStudentIds.contains(alert.student.id)) return@AdminAlertStudentCard
                                renewingStudentIds.add(alert.student.id)
                                scope.launch {
                                    try {
                                        repository.renewStudentMembership(
                                            student = alert.student,
                                            amount = alert.student.feeAmount,
                                            paymentMode = alert.student.paymentMode
                                        )
                                        val msg = if (section.isPendingFeeSection) {
                                            "Fee marked PAID for ${alert.student.name}!"
                                        } else {
                                            "${alert.student.name} renewed for 30 days!"
                                        }
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Error: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                                    } finally {
                                        renewingStudentIds.remove(alert.student.id)
                                    }
                                }
                            },
                            onNotifyApp = {
                                scope.launch {
                                    sendAppReminder(context, repository, alert)
                                }
                            },
                            onDelete = {
                                DevicePreferences.dismissAlert(context, alert.id)
                                Toast.makeText(context, "Alert deleted", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                    if (section.alerts.size > 10) {
                        item(key = "toggle_${section.title}") {
                            TextButton(
                                onClick = { expandedAlertSections[section.title] = !sectionExpanded },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            ) {
                                Text(
                                    text = if (sectionExpanded) "Show Less" else "Show All ${section.alerts.size} (${section.alerts.size - 10} more)",
                                    color = NavyBlue,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            // Built-in App Version & Update Card (accessible for both Admin & Students)
            item {
                AppVersionFooterCard(
                    availableManifest = availableUpdateManifest,
                    isChecking = isCheckingUpdate,
                    onCheckUpdates = { showUpdateDialog = true },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }

    // ── Link Student Seat Dialog ──
    if (showLinkSeatDialog) {
        var phoneInput by remember { mutableStateOf(DevicePreferences.getLinkedPhone(context)) }
        var selectedHallId by remember { mutableIntStateOf(HallConfig.halls.first().id) }
        var seatInput by remember { mutableStateOf("") }
        var linkError by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showLinkSeatDialog = false },
            title = { Text("Track Your Seat & Fees", fontWeight = FontWeight.Bold, color = NavyBlue) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Enter your registered 10-digit phone number OR pick your Hall & Seat to get automatic monthly renewal & fee alerts.",
                        fontSize = 12.sp, color = MediumGray
                    )
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { if (it.length <= 16) phoneInput = it; linkError = "" },
                        label = { Text("Registered Phone Number") },
                        leadingIcon = { Icon(Icons.Default.Phone, null, tint = NavyBlue) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("— OR verify by Hall & Seat —", fontSize = 11.sp, color = MediumGray)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(HallConfig.halls) { h ->
                            FilterChip(
                                selected = selectedHallId == h.id,
                                onClick = { selectedHallId = h.id },
                                label = { Text(h.name, fontSize = 11.sp) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = seatInput,
                        onValueChange = { seatInput = it; linkError = "" },
                        label = { Text("Seat Number (optional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (linkError.isNotBlank()) {
                        Text(linkError, color = StatusRed, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val normPhone = MembershipReminderWorker.normalizePhone(phoneInput)
                        val seatNum = seatInput.toIntOrNull()
                        val match = when {
                            normPhone.length >= 10 -> allStudents.firstOrNull {
                                MembershipReminderWorker.normalizePhone(it.phone) == normPhone
                            }
                            seatNum != null -> allStudents.firstOrNull {
                                it.hallId == selectedHallId && it.seatNumber == seatNum
                            }
                            else -> null
                        }

                        if (match != null) {
                            DevicePreferences.linkStudent(
                                context = context,
                                studentId = match.id,
                                name = match.name,
                                phone = match.phone,
                                hallId = match.hallId,
                                seatNumber = match.seatNumber
                            )
                            linkedRefreshKey++
                            DevicePreferences.clearTodaySentMarkers(context)
                            MembershipReminderWorker.runImmediateCheck(context)
                            showLinkSeatDialog = false
                            Toast.makeText(context, "Linked Seat ${match.seatNumber} (${HallConfig.getHall(match.hallId).name})!", Toast.LENGTH_SHORT).show()
                        } else {
                            linkError = "No active admission found matching those details."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyBlue)
                ) {
                    Text("Link My Seat")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLinkSeatDialog = false }) { Text("Cancel") }
            }
        )
    }

    // ── Admin Library Settings Dialog (Re-Authentication + UPI Pinning Required) ──
    if (showSettingsDialog) {
        SecureLibrarySettingsDialog(
            repository = repository,
            settings = settings,
            onDismiss = { showSettingsDialog = false },
            onSaved = {
                vaultRefreshKey++
                showSettingsDialog = false
            },
            onOpenChangePassword = {
                showSettingsDialog = false
                showChangePasswordDialog = true
            }
        )
    }

    // ── Admin High-Security Defense Center Dialog ──
    if (showSecurityCenterDialog && isAdmin) {
        AdminSecurityCenterDialog(
            repository = repository,
            settings = settings,
            upiIntegrity = upiIntegrity,
            auditLogs = auditLogs,
            onDismiss = { showSecurityCenterDialog = false },
            onOpenSettings = {
                showSecurityCenterDialog = false
                showSettingsDialog = true
            },
            onUpiPinned = {
                vaultRefreshKey++
            }
        )
    }

    if (showChangePasswordDialog) {
        ChangeAdminPasswordDialog(
            repository = repository,
            emailInput = AuthManager.getCurrentUserEmail().ifBlank { AuthManager.defaultAdminEmail },
            keepSignedInAfterUpdate = true,
            onDismiss = { showChangePasswordDialog = false },
            onPasswordChanged = { showChangePasswordDialog = false }
        )
    }

    if (showLogoutConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirmDialog = false },
            icon = {
                Icon(
                    Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    tint = if (isAdmin) StatusRed else NavyBlue
                )
            },
            title = {
                Text(
                    text = if (isAdmin) "Log Out of Admin Mode?" else "Switch Portal?",
                    fontWeight = FontWeight.Bold,
                    color = NavyBlue
                )
            },
            text = {
                Text(
                    text = if (isAdmin) {
                        "You will return to the portal chooser and need the admin password next time."
                    } else {
                        "You will return to the Student / Admin chooser screen."
                    },
                    fontSize = 13.sp,
                    color = DarkGray
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirmDialog = false
                        if (isAdmin) {
                            AuthManager.setAdminLoggedIn(context, false)
                        }
                        DevicePreferences.setActiveRole(context, "")
                        onLogout()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isAdmin) StatusRed else NavyBlue
                    )
                ) {
                    Text(if (isAdmin) "Log Out" else "Switch Portal")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirmDialog = false }) {
                    Text("Stay")
                }
            }
        )
    }

    if (showUpdateDialog) {
        AppUpdateDialog(
            initialManifest = availableUpdateManifest,
            onManifestLoaded = { loaded ->
                availableUpdateManifest = loaded
                if (loaded == null) updateBannerDismissed = false
            },
            onDismiss = { showUpdateDialog = false }
        )
    }
}

private suspend fun sendAppReminder(
    context: android.content.Context,
    repository: FirestoreRepository,
    alert: MembershipAlert
) {
    try {
        repository.sendNotification(
            LibraryNotification(
                title = "Fee & Membership Reminder",
                message = alert.studentMessage,
                type = when (alert.alertCategory) {
                    "EXPIRED" -> LibraryNotification.TYPE_EXPIRED
                    "EXPIRING_TODAY" -> LibraryNotification.TYPE_EXPIRING_TODAY
                    "EXPIRING_SOON" -> LibraryNotification.TYPE_EXPIRING_SOON
                    else -> LibraryNotification.TYPE_FEE_DUE
                },
                targetRole = LibraryNotification.ROLE_STUDENT,
                targetStudentId = alert.student.id,
                targetStudentName = alert.student.name,
                targetPhone = alert.student.phone,
                hallId = alert.student.hallId,
                seatNumber = alert.student.seatNumber,
                feeAmount = alert.student.feeAmount
            )
        )
        Toast.makeText(context, "App reminder sent to ${alert.student.name}!", Toast.LENGTH_SHORT).show()
    } catch (e: Exception) {
        Toast.makeText(context, "Failed to send reminder: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
    }
}

// ─────────────────────────────────────────
// HEADER BANNER
// ─────────────────────────────────────────
@Composable
fun HeaderWelcomeBanner(
    isAdmin: Boolean,
    unreadCount: Int,
    syncState: SyncState,
    dayMidnight: Long = ReminderEngine.toMidnight(System.currentTimeMillis()),
    onBellClick: () -> Unit
) {
    val sdf = remember { SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault()) }
    val currentDate = remember(dayMidnight) { sdf.format(Date(dayMidnight)) }

    val headerBgBrush = remember {
        Brush.verticalGradient(listOf(NavyBlue, Color(0xFF1E3A68)))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(headerBgBrush)
            .goldShimmerSweep(shimmerColor = GoldLight, alpha = 0.08f, durationMs = 2400)
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isAdmin) "Welcome back, Admin 👋" else "Find Your Perfect Study Seat ✨",
                        color = White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CalendarToday, null, tint = GoldLight, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "$currentDate • ${HallConfig.halls.size} Halls (${HallConfig.totalSeats} Seats)",
                            color = White.copy(alpha = 0.8f),
                            fontSize = 12.sp
                        )
                    }
                }

                if (unreadCount > 0) {
                    Surface(
                        onClick = onBellClick,
                        color = StatusRed,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.NotificationsActive, null, tint = White, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("$unreadCount Alert(s)", color = White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }

            // Real-time Firebase sync indicator strip
            val syncDotColor = when {
                syncState.errorMessage != null -> StatusRed
                syncState.isLiveFromServer && !syncState.hasPendingWrites -> Color(0xFF4ADE80)
                else -> GoldLight
            }
            val syncText = when {
                syncState.errorMessage != null -> "Firebase Sync Issue: ${syncState.errorMessage}"
                syncState.hasPendingWrites -> "Syncing changes to Firebase..."
                syncState.isLiveFromServer -> "Firebase Cloud Synced Live"
                else -> "Connecting to Firebase..."
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                LivePulseBeacon(
                    color = syncDotColor,
                    dotSize = 7.dp,
                    pulseActive = syncState.hasPendingWrites || (!syncState.isLiveFromServer && syncState.errorMessage == null)
                )
                Spacer(Modifier.width(4.dp))
                Text(syncText, color = White.copy(alpha = 0.82f), fontSize = 10.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

private data class DashboardAlertSectionSpec(
    val alerts: List<MembershipAlert>,
    val icon: ImageVector,
    val tint: Color,
    val title: String,
    val isPendingFeeSection: Boolean
)

// ─────────────────────────────────────────
// LIVE IN-APP NOTIFICATION POPUP BANNER
// ─────────────────────────────────────────
@Composable
fun LiveOnScreenNotificationCard(
    isAdmin: Boolean,
    alerts: List<MembershipAlert>,
    unreadNotices: List<LibraryNotification>,
    onOpenCenter: () -> Unit,
    onDismiss: () -> Unit
) {
    val headline: String
    val subline: String
    val isUrgent: Boolean

    if (unreadNotices.isNotEmpty() && (unreadNotices.first().type == LibraryNotification.TYPE_SEAT_VACATED || alerts.isEmpty())) {
        val topNotice = unreadNotices.first()
        isUrgent = topNotice.type == LibraryNotification.TYPE_FEE_DUE ||
                topNotice.type == LibraryNotification.TYPE_EXPIRED ||
                topNotice.type == LibraryNotification.TYPE_EXPIRING_TODAY
        headline = topNotice.title
        subline = topNotice.message
    } else {
        val top = alerts.first()
        isUrgent = top.severity != AlertSeverity.INFO
        headline = if (isAdmin) {
            "🔔 ${alerts.size} Membership / Fee Alert(s) Need Attention"
        } else {
            "🔔 ${top.title}"
        }
        subline = if (isAdmin) {
            "${top.student.name} (${top.hallName} #${top.student.seatNumber}): ${top.adminMessage}"
        } else {
            top.studentMessage
        }
    }

    Card(
        onClick = onOpenCenter,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .bouncyPressScale()
            .shadow(6.dp, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(
            containerColor = if (isUrgent) StatusRedLight else Color(0xFFFEF3C7)
        ),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (isUrgent) StatusRed.copy(alpha = 0.5f) else Gold)
    ) {
        Row(
            modifier = Modifier
                .goldShimmerSweep(
                    shimmerColor = if (isUrgent) White else Gold,
                    alpha = 0.20f,
                    durationMs = 2800
                )
                .padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (isUrgent) StatusRed else GoldDark),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.NotificationsActive, null, tint = White, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    headline,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isUrgent) StatusRedDark else NavyBlueDark,
                    fontSize = 13.sp
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    subline,
                    color = DarkGray,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Tap to view all reminders & take action ➔",
                    color = if (isUrgent) StatusRedDark else NavyBlue,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Dismiss banner", tint = MediumGray, modifier = Modifier.size(16.dp))
            }
        }
    }
}

// ─────────────────────────────────────────
// STUDENT PERSONAL TRACKER & NOTICES
// ─────────────────────────────────────────
@Composable
fun StudentMembershipTrackerCard(
    linkedStudent: Student?,
    settings: LibrarySettings,
    onLinkClick: () -> Unit,
    onUnlinkClick: () -> Unit,
    modifier: Modifier = Modifier,
    todayMidnight: Long = ReminderEngine.toMidnight(System.currentTimeMillis())
) {
    if (linkedStudent == null) {
        Card(
            onClick = onLinkClick,
            modifier = modifier.fillMaxWidth().shadow(3.dp, RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = White),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Gold.copy(alpha = 0.6f))
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Gold.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Badge, null, tint = GoldDark, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Track My Seat & Fee Reminders", fontWeight = FontWeight.ExtraBold, color = NavyBlue, fontSize = 14.sp)
                    Text("Link your phone or seat to receive monthly expiry & due alerts", color = MediumGray, fontSize = 11.sp)
                }
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = NavyBlue, modifier = Modifier.size(18.dp))
            }
        }
    } else {
        val hall = HallConfig.getHall(linkedStudent.hallId)
        val daysLeft = ReminderEngine.getDaysRemaining(linkedStudent, todayMidnight = todayMidnight)
        val sdf = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
        val expiryStr = remember(linkedStudent.feeLastPaidDate) {
            sdf.format(Date(ReminderEngine.getExpiryDateMillis(linkedStudent)))
        }
        val isDueOrExpired = daysLeft <= 0 || linkedStudent.feeStatus == "PENDING"
        val progress = (daysLeft.coerceIn(0, 30) / 30f)

        Card(
            modifier = modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(18.dp)),
            colors = CardDefaults.cardColors(containerColor = NavyBlueDark),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, if (isDueOrExpired) StatusRed else Gold)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("MY MEMBERSHIP PASS", color = GoldLight, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Text(linkedStudent.name, color = White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                        Text("${hall.name} • Seat ${String.format("%02d", linkedStudent.seatNumber)} • ${linkedStudent.shift}", color = White.copy(alpha = 0.8f), fontSize = 12.sp)
                    }
                    Surface(
                        color = if (isDueOrExpired) StatusRed else StatusGreen,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            when {
                                daysLeft < 0 -> "EXPIRED"
                                daysLeft == 0 -> "ENDS TODAY"
                                linkedStudent.feeStatus == "PENDING" -> "FEE DUE"
                                else -> "$daysLeft DAYS LEFT"
                            },
                            color = White, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = if (isDueOrExpired) StatusRed else Gold,
                    trackColor = White.copy(alpha = 0.2f)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Next Due: $expiryStr • ₹${linkedStudent.feeAmount}/mo",
                        color = White.copy(alpha = 0.85f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold
                    )
                    TextButton(
                        onClick = onUnlinkClick,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                    ) {
                        Text("Switch Seat", color = GoldLight, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun StudentNoticesStrip(
    notices: List<LibraryNotification>,
    readIds: Set<String>,
    onViewAll: () -> Unit,
    onDismissLatest: (LibraryNotification) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val latest = notices.first()
    Card(
        onClick = onViewAll,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = StatusBlueLight),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, StatusBlue.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Campaign, null, tint = StatusBlue, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Latest Library Notice", fontWeight = FontWeight.ExtraBold, color = NavyBlue, fontSize = 12.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("See All ➔", color = StatusBlue, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    IconButton(onClick = { onDismissLatest(latest) }, modifier = Modifier.size(24.dp)) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Delete notice",
                            tint = MediumGray,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Text(latest.title, fontWeight = FontWeight.Bold, color = DarkGray, fontSize = 13.sp)
            Text(latest.message, color = DarkGray.copy(alpha = 0.85f), fontSize = 11.sp, maxLines = 2)
        }
    }
}

// ─────────────────────────────────────────
// ADMIN QUICK ACTIONS & REVENUE SNAPSHOT
// ─────────────────────────────────────────
@Composable
fun AdminQuickActionsRow(
    allStudents: List<Student>,
    repository: FirestoreRepository,
    onOpenRevenue: () -> Unit,
    onViewAllStudents: () -> Unit,
    onOpenAlerts: () -> Unit,
    alertCount: Int,
    modifier: Modifier = Modifier,
    todayMidnight: Long = ReminderEngine.toMidnight(System.currentTimeMillis())
) {
    val (collected, pendingDue) = remember(allStudents, todayMidnight) {
        var coll = 0
        var due = 0
        for (st in allStudents) {
            val days = ReminderEngine.getDaysRemaining(st, todayMidnight = todayMidnight)
            if (st.feeStatus == "PAID" && days >= 0) {
                coll += st.feeAmount
            } else if (st.feeStatus == "PENDING" || days < 0) {
                due += st.feeAmount
            }
        }
        coll to due
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Card(
            onClick = onOpenRevenue,
            modifier = Modifier.weight(1.3f).fillMaxHeight().shadow(2.dp, RoundedCornerShape(14.dp)),
            colors = CardDefaults.cardColors(containerColor = White),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, LightGray)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Collected • Due", fontSize = 10.sp, color = MediumGray, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("₹$collected", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = StatusGreenDark)
                        Text(" / ", fontSize = 12.sp, color = MediumGray)
                        Text("₹$pendingDue", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = StatusRed)
                    }
                }
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = NavyBlue, modifier = Modifier.size(16.dp))
            }
        }

        Card(
            onClick = onViewAllStudents,
            modifier = Modifier.weight(1f).fillMaxHeight().shadow(2.dp, RoundedCornerShape(14.dp)),
            colors = CardDefaults.cardColors(containerColor = NavyBlue),
            shape = RoundedCornerShape(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.People, null, tint = Gold, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Directory", color = White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    }
}

// ─────────────────────────────────────────
// HALL SLIDES SECTION (INCLUDING HALL 5!)
// ─────────────────────────────────────────
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HallSlidesSection(
    allStudents: List<Student>,
    isAdmin: Boolean = false,
    onHallClick: (Int) -> Unit
) {
    val halls = HallConfig.halls
    val pagerState = rememberPagerState(pageCount = { halls.size })
    val scope = rememberCoroutineScope()

    Column(modifier = Modifier.padding(vertical = 10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.MeetingRoom, null, tint = NavyBlue, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text("Study Halls (${halls.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = NavyBlue)
            }
            Text(
                if (isAdmin) "Tap hall to manage ➔" else "Tap hall to view seats ➔",
                style = MaterialTheme.typography.labelSmall,
                color = MediumGray,
                fontWeight = FontWeight.SemiBold
            )
        }

        val studentsByHall = remember(allStudents) {
            allStudents.groupBy { it.hallId }.mapValues { (_, list) -> list.distinctBy { it.seatNumber } }
        }

        // Quick-Jump Pills for all halls
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(halls) { index, hall ->
                val occupied = studentsByHall[hall.id]?.size ?: 0
                val free = (hall.totalSeats - occupied).coerceAtLeast(0)
                val selected = pagerState.currentPage == index
                FilterChip(
                    selected = selected,
                    onClick = {
                        scope.launch { pagerState.animateScrollToPage(index) }
                    },
                    label = {
                        Text(
                            "${hall.name} ($free free)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NavyBlue,
                        selectedLabelColor = GoldLight,
                        containerColor = White,
                        labelColor = NavyBlue
                    )
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp
        ) { page ->
            val hall = halls[page]
            val occupiedCount = studentsByHall[hall.id]?.size ?: 0
            val availableCount = (hall.totalSeats - occupiedCount).coerceAtLeast(0)

            HallSlideCard(
                hall = hall,
                occupiedCount = occupiedCount,
                availableCount = availableCount,
                onClick = { onHallClick(hall.id) },
                modifier = Modifier.graphicsLayer {
                    val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).coerceIn(-1f, 1f)
                    val absOffset = pageOffset.absoluteValue
                    val scale = 0.94f + 0.06f * (1f - absOffset)
                    scaleX = scale
                    scaleY = scale
                    alpha = 0.78f + 0.22f * (1f - absOffset)
                }
            )
        }

        // Pager indicator dots
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            halls.forEachIndexed { index, _ ->
                val isSelected = pagerState.currentPage == index
                val width by animateDpAsState(
                    targetValue = if (isSelected) 26.dp else 8.dp,
                    label = "dot_width"
                )
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .height(6.dp)
                        .width(width)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (isSelected) NavyBlue else LightGray)
                )
            }
        }
    }
}

// ─────────────────────────────────────────
// HALL SLIDE CARD
// ─────────────────────────────────────────
@Composable
fun HallSlideCard(
    hall: HallInfo,
    occupiedCount: Int,
    availableCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val occupancyRate = if (hall.totalSeats > 0) occupiedCount.toFloat() / hall.totalSeats else 0f
    val animatedOccupancy by animateFloatAsState(
        targetValue = occupancyRate,
        animationSpec = tween(750, easing = FastOutSlowInEasing),
        label = "hall_progress"
    )
    val isAC = hall.hasAC

    val radialGlowBrush = remember {
        Brush.radialGradient(
            listOf(Color(0xFF1E3A8A).copy(alpha = 0.55f), Color.Transparent),
            radius = 700f
        )
    }

    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 200.dp)
            .bouncyPressScale(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = NavyBlue),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        border = BorderStroke(1.dp, Color(0xFF2A4365))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(radialGlowBrush)
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
                        Text(
                            hall.name,
                            fontSize = 22.sp,
                            color = White,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${hall.totalSeats} ${hall.seatType}s",
                                color = White.copy(alpha = 0.85f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                color = if (isAC) Color(0xFF0284C7).copy(alpha = 0.3f) else Color.White.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, if (isAC) Color(0xFF38BDF8) else Color.White.copy(alpha = 0.3f))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    if (isAC) {
                                        Icon(Icons.Default.AcUnit, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(12.dp))
                                        Spacer(Modifier.width(3.dp))
                                    }
                                    Text(
                                        if (isAC) "AC Hall" else "Non-AC",
                                        color = if (isAC) Color(0xFFBAE6FD) else White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        color = Gold,
                        shape = RoundedCornerShape(12.dp),
                        shadowElevation = 4.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                "₹${hall.monthlyFee}",
                                color = NavyBlueDark,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 17.sp
                            )
                            Text(
                                "/ month",
                                color = NavyBlueDark.copy(alpha = 0.8f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AnimatedCounterText(
                            targetValue = occupiedCount,
                            color = White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 24.sp
                        )
                        Text(
                            "Occupied",
                            color = White.copy(alpha = 0.7f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(34.dp)
                            .background(White.copy(alpha = 0.2f))
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AnimatedCounterText(
                            targetValue = availableCount,
                            color = Color(0xFF4ADE80),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 24.sp
                        )
                        Text(
                            "Available",
                            color = Color(0xFF4ADE80).copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Column {
                    LinearProgressIndicator(
                        progress = { animatedOccupancy },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = Gold,
                        trackColor = White.copy(alpha = 0.2f),
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${(occupancyRate * 100).toInt()}% Occupied",
                            color = White.copy(alpha = 0.7f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "View Seat Matrix",
                                color = GoldLight,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = GoldLight, modifier = Modifier.size(13.dp))
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────
// STATS ROW
// ─────────────────────────────────────────
@Composable
fun StatsRow(
    allStudents: List<Student>,
    repository: FirestoreRepository,
    isAdmin: Boolean,
    modifier: Modifier = Modifier,
    todayMidnight: Long = ReminderEngine.toMidnight(System.currentTimeMillis())
) {
    val totalSeats = HallConfig.totalSeats
    val (occupied, available, activeCount) = remember(allStudents, todayMidnight) {
        val uniqueSeated = allStudents.distinctBy { "${it.hallId}_${it.seatNumber}" }
        val occ = uniqueSeated.size
        val avail = (totalSeats - occ).coerceAtLeast(0)
        val act = uniqueSeated.count {
            ReminderEngine.getStudentStatus(it, todayMidnight = todayMidnight) == StudentStatus.ACTIVE &&
                it.feeStatus == "PAID"
        }
        Triple(occ, avail, act)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ModernStatCard(
            label = "Total Capacity",
            targetValue = totalSeats,
            icon = Icons.Default.Chair,
            accentColor = NavyBlue,
            bgColor = Color(0xFFEEF2F6),
            modifier = Modifier.weight(1f).fillMaxHeight().staggeredEntrance(index = 0, delayStepMs = 60)
        )
        ModernStatCard(
            label = "Available",
            targetValue = available,
            icon = Icons.Default.EventSeat,
            accentColor = StatusGreen,
            bgColor = StatusGreenLight,
            modifier = Modifier.weight(1f).fillMaxHeight().staggeredEntrance(index = 1, delayStepMs = 60)
        )
        if (isAdmin) {
            ModernStatCard(
                label = "Active Paid",
                targetValue = activeCount,
                icon = Icons.Default.CheckCircle,
                accentColor = StatusBlue,
                bgColor = StatusBlueLight,
                modifier = Modifier.weight(1f).fillMaxHeight().staggeredEntrance(index = 2, delayStepMs = 60)
            )
        } else {
            ModernStatCard(
                label = "Occupied",
                targetValue = occupied,
                icon = Icons.Default.Person,
                accentColor = NavyBlue,
                bgColor = Color(0xFFF1F5F9),
                modifier = Modifier.weight(1f).fillMaxHeight().staggeredEntrance(index = 2, delayStepMs = 60)
            )
        }
    }
}

@Composable
fun ModernStatCard(
    label: String,
    targetValue: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    bgColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.shadow(2.dp, RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = White),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, LightGray)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 11.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(bgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = accentColor, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(6.dp))
            AnimatedCounterText(targetValue = targetValue, fontSize = 20.sp, color = DarkGray, fontWeight = FontWeight.ExtraBold)
            Text(
                label,
                fontSize = 10.sp,
                lineHeight = 13.sp,
                color = MediumGray,
                fontWeight = FontWeight.Bold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 2
            )
        }
    }
}

@Composable
fun SectionTitleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    title: String
) {
    Row(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = NavyBlue
        )
    }
}

// ─────────────────────────────────────────
// ADMIN ACTIONABLE ALERT CARD
// ─────────────────────────────────────────
@Composable
fun AdminAlertStudentCard(
    alert: MembershipAlert,
    settings: LibrarySettings,
    onEdit: () -> Unit,
    onRenew: () -> Unit,
    onNotifyApp: () -> Unit,
    onDelete: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val sdf = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val expiryDateStr = sdf.format(Date(alert.expiryDateMillis))

    val (accentColor, bgColor, statusLabel) = when (alert.alertCategory) {
        "EXPIRED" -> Triple(StatusRed, StatusRedLight, "Expired ${Math.abs(alert.daysRemaining)}d ago")
        "EXPIRING_TODAY" -> Triple(StatusOrange, StatusOrangeLight, "Ends Today")
        "EXPIRING_SOON" -> Triple(GoldDark, Color(0xFFFEF3C7), "${alert.daysRemaining}d left")
        else -> Triple(StatusPurple, StatusPurpleLight, "Fee Pending")
    }

    Card(
        onClick = onEdit,
        modifier = modifier
            .fillMaxWidth()
            .bouncyPressScale()
            .shadow(2.dp, RoundedCornerShape(14.dp)),
        colors = CardDefaults.cardColors(containerColor = White),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, bgColor)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(bgColor),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        String.format("%02d", alert.student.seatNumber),
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor,
                        fontSize = 15.sp
                    )
                }

                Spacer(Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(alert.student.name, fontWeight = FontWeight.Bold, color = DarkGray, fontSize = 14.sp)
                    Text(
                        "${alert.hallName} • Due $expiryDateStr • ₹${alert.student.feeAmount}",
                        color = MediumGray, fontSize = 11.sp
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(color = bgColor, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            statusLabel,
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Delete alert",
                            tint = MediumGray,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (alert.student.phone.isNotBlank()) {
                    FilledTonalButton(
                        onClick = { ContactActions.dialPhone(context, alert.student.phone) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFFE0F2FE)),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Call, null, tint = StatusBlue, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Call", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = StatusBlue, maxLines = 1)
                    }

                    FilledTonalButton(
                        onClick = {
                            val msg = ReminderEngine.buildWhatsAppFeeReminderText(
                                student = alert.student,
                                libraryName = settings.libraryName,
                                upiId = settings.upiId
                            )
                            ContactActions.openWhatsApp(context, alert.student.phone, msg)
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = StatusGreenLight),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, null, tint = StatusGreenDark, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("WhatsApp", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = StatusGreenDark, maxLines = 1)
                    }
                }

                FilledTonalButton(
                    onClick = onNotifyApp,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = StatusBlueLight),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.Notifications, null, tint = StatusBlue, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Notify", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = StatusBlue, maxLines = 1)
                }

                FilledTonalButton(
                    onClick = onRenew,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFFFEF3C7)),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.Refresh, null, tint = GoldDark, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Renew", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = GoldDark, maxLines = 1)
                }
            }
        }
    }
}

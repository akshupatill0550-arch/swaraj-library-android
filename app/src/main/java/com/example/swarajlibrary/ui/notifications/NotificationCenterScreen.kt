package com.example.swarajlibrary.ui.notifications

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.swarajlibrary.data.*
import com.example.swarajlibrary.notifications.DevicePreferences
import com.example.swarajlibrary.notifications.MembershipReminderWorker
import com.example.swarajlibrary.notifications.NotificationHelper
import com.example.swarajlibrary.theme.*
import com.example.swarajlibrary.ui.animations.*
import com.example.swarajlibrary.ui.common.ContactActions
import kotlinx.coroutines.launch
import com.example.swarajlibrary.ui.common.rememberCurrentDayMidnight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NotificationCenterScreen(
    repository: FirestoreRepository,
    isAdmin: Boolean,
    onBack: () -> Unit,
    onOpenStudent: (Student) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val allStudents by repository.getAllStudents().collectAsState(initial = emptyList())
    val firestoreNotifs by repository.getNotificationsFlow().collectAsState(initial = emptyList())
    val settings by repository.getLibrarySettingsFlow().collectAsState(initial = LibrarySettings())

    val prefsVersion by DevicePreferences.changes.collectAsState()
    val readIds = remember(prefsVersion) { DevicePreferences.getReadIds(context) }
    val dismissedAlertIds = remember(prefsVersion) { DevicePreferences.getDismissedAlertIds(context) }
    val dismissedNoticeIds = remember(prefsVersion) { DevicePreferences.getDismissedNoticeIds(context) }
    var notificationsEnabled by remember { mutableStateOf(DevicePreferences.areNotificationsEnabled(context)) }
    var hasPermission by remember { mutableStateOf(NotificationHelper.hasNotificationPermission(context)) }
    var showBroadcastDialog by remember { mutableStateOf(false) }
    var showClearAlertsDialog by remember { mutableStateOf(false) }
    var showClearNoticesDialog by remember { mutableStateOf(false) }
    var isSendingBulk by remember { mutableStateOf(false) }
    var isDeletingBulk by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Reminders, 1 = Library Notices
    val currentDayMidnight = rememberCurrentDayMidnight()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        if (granted) {
            scope.launch {
                val count = MembershipReminderWorker.runCheckNow(context, forceResend = true)
                Toast.makeText(context, "Notifications enabled! $count alert(s) checked.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val linkedStudent = remember(allStudents) {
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
    val hiddenAlertCount = (rawAlerts.size - alerts.size).coerceAtLeast(0)

    val rawRelevantNotifs = remember(firestoreNotifs, isAdmin, linkedStudent) {
        val linkedId = linkedStudent?.id ?: DevicePreferences.getLinkedStudentId(context)
        val linkedPhone = linkedStudent?.phone ?: DevicePreferences.getLinkedPhone(context)
        ReminderEngine.filterVisibleNotices(
            notices = firestoreNotifs,
            isAdmin = isAdmin,
            linkedStudentId = linkedId,
            linkedPhone = linkedPhone,
            dismissedNoticeIds = emptySet(),
            includeAllStudentBroadcastsForAdmin = true
        )
    }
    val visibleNotifs = remember(rawRelevantNotifs, dismissedNoticeIds) {
        rawRelevantNotifs.filterNot { dismissedNoticeIds.contains(it.id) }
    }
    val hiddenNoticeCount = (rawRelevantNotifs.size - visibleNotifs.size).coerceAtLeast(0)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            if (isAdmin) "Alerts & Reminders" else "Notifications & Reminders",
                            color = White, fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            "${alerts.size} active reminder(s) • ${visibleNotifs.size} notice(s)",
                            color = GoldLight, fontSize = 11.sp
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = White)
                    }
                },
                actions = {
                    IconButton(onClick = {
                        scope.launch {
                            DevicePreferences.clearTodaySentMarkers(context)
                            val posted = MembershipReminderWorker.runCheckNow(context, forceResend = true)
                            if (posted == 0 && hasPermission && notificationsEnabled) {
                                NotificationHelper.showNotification(
                                    context,
                                    9001,
                                    "Swaraj Library Notifications Active ✅",
                                    if (alerts.isEmpty()) "All memberships and fees are up to date."
                                    else "${alerts.size} membership reminder(s) active.",
                                    NotificationHelper.CHANNEL_REMINDERS,
                                    if (isAdmin) DevicePreferences.ROLE_ADMIN else DevicePreferences.ROLE_STUDENT
                                )
                            }
                            Toast.makeText(
                                context,
                                if (!hasPermission) "Please allow notification permission first!"
                                else "Reminder notification triggered!",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }) {
                        Icon(Icons.Default.NotificationAdd, contentDescription = "Test Notification", tint = GoldLight)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NavyBlue)
            )
        },
        floatingActionButton = {
            if (isAdmin) {
                ExtendedFloatingActionButton(
                    onClick = { showBroadcastDialog = true },
                    containerColor = NavyBlue,
                    contentColor = White,
                    icon = { Icon(Icons.Default.Campaign, null, tint = Gold) },
                    text = { Text("Send Notice", fontWeight = FontWeight.Bold) }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(OffWhite)
                .padding(padding)
        ) {
            // Permission warning banner on Android 13+ if denied
            if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = StatusRedLight),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, StatusRed.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Notifications Permission Blocked", fontWeight = FontWeight.Bold, color = StatusRedDark, fontSize = 13.sp)
                            Text("Enable permission to get phone screen & tray fee alerts.", fontSize = 11.sp, color = DarkGray)
                        }
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusRed),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Allow", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Control strip: Toggle System Alerts & Bulk Remind (Admin)
            Surface(
                color = White,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.NotificationsActive, null, tint = NavyBlue, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("Daily Auto Reminders", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = NavyBlue)
                                Text(
                                    "Alerts ${settings.reminderDaysBefore}d before monthly expiry & on dues",
                                    fontSize = 10.sp, color = MediumGray
                                )
                            }
                        }
                        Switch(
                            checked = notificationsEnabled,
                            onCheckedChange = { enabled ->
                                notificationsEnabled = enabled
                                DevicePreferences.setNotificationsEnabled(context, enabled)
                                if (enabled) {
                                    MembershipReminderWorker.schedule(context)
                                    MembershipReminderWorker.runImmediateCheck(context)
                                }
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = White, checkedTrackColor = StatusGreen)
                        )
                    }

                    if (selectedTab == 0 && (alerts.isNotEmpty() || hiddenAlertCount > 0)) {
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (isAdmin && alerts.isNotEmpty()) {
                                OutlinedButton(
                                    enabled = !isSendingBulk,
                                    onClick = {
                                        if (isSendingBulk) return@OutlinedButton
                                        isSendingBulk = true
                                        scope.launch {
                                            try {
                                                val now = System.currentTimeMillis()
                                                val batchItems = alerts.mapIndexed { idx, alert ->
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
                                                        feeAmount = alert.student.feeAmount,
                                                        createdAt = now + idx
                                                    )
                                                }
                                                repository.sendNotificationsBatch(batchItems)
                                                    .onSuccess { count ->
                                                        Toast.makeText(context, "Sent app reminder to $count due student(s)!", Toast.LENGTH_LONG).show()
                                                    }
                                                    .onFailure { err ->
                                                        Toast.makeText(context, "Bulk send failed: ${err.localizedMessage ?: "Check Firebase auth"}", Toast.LENGTH_LONG).show()
                                                    }
                                            } finally {
                                                isSendingBulk = false
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, null, modifier = Modifier.size(14.dp), tint = NavyBlue)
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        if (isSendingBulk) "Sending..." else "Notify All (${alerts.size})",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NavyBlue
                                    )
                                }
                            }
                            if (alerts.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { showClearAlertsDialog = true },
                                    modifier = if (isAdmin) Modifier else Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, StatusRed.copy(alpha = 0.5f)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.DeleteSweep, null, modifier = Modifier.size(14.dp), tint = StatusRed)
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        if (isAdmin) "Clear Alerts" else "Clear All Alerts (${alerts.size})",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = StatusRed
                                    )
                                }
                            }
                            if (hiddenAlertCount > 0) {
                                TextButton(
                                    onClick = {
                                        DevicePreferences.clearDismissedAlerts(context)
                                        Toast.makeText(context, "Restored $hiddenAlertCount deleted alert(s)", Toast.LENGTH_SHORT).show()
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.RestoreFromTrash, null, modifier = Modifier.size(14.dp), tint = NavyBlue)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Restore ($hiddenAlertCount)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NavyBlue)
                                }
                            }
                        }
                    } else if (selectedTab == 1 && (visibleNotifs.isNotEmpty() || (!isAdmin && hiddenNoticeCount > 0))) {
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (visibleNotifs.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { showClearNoticesDialog = true },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, StatusRed.copy(alpha = 0.5f)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.DeleteSweep, null, modifier = Modifier.size(14.dp), tint = StatusRed)
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        if (isAdmin) "Delete All Notices (${visibleNotifs.size})"
                                        else "Clear All Notices (${visibleNotifs.size})",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = StatusRed
                                    )
                                }
                            }
                            if (!isAdmin && hiddenNoticeCount > 0) {
                                TextButton(
                                    onClick = {
                                        DevicePreferences.clearDismissedNotices(context)
                                        Toast.makeText(context, "Restored $hiddenNoticeCount cleared notice(s)", Toast.LENGTH_SHORT).show()
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.RestoreFromTrash, null, modifier = Modifier.size(14.dp), tint = NavyBlue)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Restore ($hiddenNoticeCount)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NavyBlue)
                                }
                            }
                        }
                    }
                }
            }

            // Tabs: Reminders vs Sent Notices
            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = White,
                contentColor = NavyBlue
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Text(
                            "Fee & Expiry (${alerts.size})",
                            fontWeight = if (selectedTab == 0) FontWeight.ExtraBold else FontWeight.Medium,
                            fontSize = 13.sp
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = {
                        selectedTab = 1
                        val ids = visibleNotifs.map { it.id }
                        DevicePreferences.markAllAsRead(context, ids)
                    },
                    text = {
                        val unreadNotices = visibleNotifs.count { !readIds.contains(it.id) }
                        Text(
                            if (unreadNotices > 0) "Notices ($unreadNotices new)" else "Notices (${visibleNotifs.size})",
                            fontWeight = if (selectedTab == 1) FontWeight.ExtraBold else FontWeight.Medium,
                            fontSize = 13.sp
                        )
                    }
                )
            }

            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    val forward = targetState > initialState
                    (slideInHorizontally(tween(280)) { if (forward) it / 4 else -it / 4 } + fadeIn(tween(240)))
                        .togetherWith(slideOutHorizontally(tween(220)) { if (forward) -it / 4 else it / 4 } + fadeOut(tween(180)))
                },
                label = "NotifTabs"
            ) { currentTab ->
                if (currentTab == 0) {
                    if (alerts.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                                Icon(Icons.Default.Verified, null, tint = StatusGreen, modifier = Modifier.size(64.dp))
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    if (isAdmin) "All Clear! No Fees Due"
                                    else if (linkedStudent == null) "Link Your Seat on Dashboard"
                                    else "Your Membership is Up to Date!",
                                    fontWeight = FontWeight.Bold, color = NavyBlue, fontSize = 16.sp
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    if (isAdmin) "No student memberships are expiring within ${settings.reminderDaysBefore} days or overdue."
                                    else if (linkedStudent == null) "Enter your registered phone number on the Student Dashboard to receive automatic personal monthly renewal alerts."
                                    else "We will notify you automatically ${settings.reminderDaysBefore} days before your monthly renewal date.",
                                    color = MediumGray, fontSize = 12.sp, lineHeight = 18.sp
                                )
                                if (hiddenAlertCount > 0) {
                                    Spacer(Modifier.height(12.dp))
                                    OutlinedButton(
                                        onClick = {
                                            DevicePreferences.clearDismissedAlerts(context)
                                            Toast.makeText(context, "Restored $hiddenAlertCount alert(s)", Toast.LENGTH_SHORT).show()
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.RestoreFromTrash, null, modifier = Modifier.size(16.dp), tint = NavyBlue)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Restore $hiddenAlertCount Deleted Alert(s)", color = NavyBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(alerts, key = { it.id }) { alert ->
                                AlertItemCard(
                                    alert = alert,
                                    isAdmin = isAdmin,
                                    isRead = readIds.contains(alert.id),
                                    settings = settings,
                                    onCardClick = {
                                        DevicePreferences.markAsRead(context, alert.id)
                                        if (isAdmin) onOpenStudent(alert.student)
                                    },
                                    onDelete = {
                                        DevicePreferences.dismissAlert(context, alert.id)
                                        Toast.makeText(context, "Alert deleted", Toast.LENGTH_SHORT).show()
                                    },
                                    onNotifyStudentApp = {
                                        scope.launch {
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
                                                Toast.makeText(
                                                    context,
                                                    "Reminder sent to ${alert.student.name}'s app!",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            } catch (e: Exception) {
                                                Toast.makeText(
                                                    context,
                                                    "Failed to send notice: ${e.localizedMessage}",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }
                                        }
                                    },
                                    onQuickRenew = {
                                        scope.launch {
                                            try {
                                                repository.renewStudentMembership(
                                                    student = alert.student,
                                                    amount = alert.student.feeAmount,
                                                    paymentMode = alert.student.paymentMode
                                                )
                                                Toast.makeText(
                                                    context,
                                                    "${alert.student.name} renewed for 30 days!",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            } catch (e: Exception) {
                                                Toast.makeText(context, "Renew failed: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    }
                                )
                            }
                            item { Spacer(Modifier.height(64.dp)) }
                        }
                    }
                } else {
                    if (visibleNotifs.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                                Icon(Icons.Default.MarkEmailRead, null, tint = LightGray, modifier = Modifier.size(64.dp))
                                Spacer(Modifier.height(8.dp))
                                Text("No Library Notices Yet", color = MediumGray, fontWeight = FontWeight.Bold)
                                Text(
                                    if (isAdmin) "Tap 'Send Notice' to broadcast announcements or reminders to students."
                                    else "Important announcements and targeted fee reminders from the library will show here.",
                                    color = MediumGray, fontSize = 12.sp
                                )
                                if (!isAdmin && hiddenNoticeCount > 0) {
                                    Spacer(Modifier.height(12.dp))
                                    OutlinedButton(
                                        onClick = {
                                            DevicePreferences.clearDismissedNotices(context)
                                            Toast.makeText(context, "Restored $hiddenNoticeCount notice(s)", Toast.LENGTH_SHORT).show()
                                        },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.RestoreFromTrash, null, modifier = Modifier.size(16.dp), tint = NavyBlue)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Restore $hiddenNoticeCount Cleared Notice(s)", color = NavyBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(visibleNotifs, key = { it.id }) { notif ->
                                FirestoreNoticeCard(
                                    notif = notif,
                                    isUnread = !readIds.contains(notif.id),
                                    onDelete = {
                                        if (isAdmin) {
                                            scope.launch {
                                                repository.deleteNotification(notif.id)
                                                    .onSuccess {
                                                        Toast.makeText(context, "Notice deleted", Toast.LENGTH_SHORT).show()
                                                    }
                                                    .onFailure { err ->
                                                        Toast.makeText(
                                                            context,
                                                            "Delete failed: ${err.localizedMessage}",
                                                            Toast.LENGTH_LONG
                                                        ).show()
                                                    }
                                            }
                                        } else {
                                            DevicePreferences.dismissNotice(context, notif.id)
                                            Toast.makeText(context, "Notice deleted", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                )
                            }
                            item { Spacer(Modifier.height(64.dp)) }
                        }
                    }
                }
            }
        }
    }

    if (showClearAlertsDialog) {
        AlertDialog(
            onDismissRequest = { showClearAlertsDialog = false },
            title = { Text("Delete All Visible Alerts?", fontWeight = FontWeight.Bold, color = NavyBlue) },
            text = {
                Text(
                    "Remove all ${alerts.size} current alert(s) from this screen? You can restore them anytime using the Restore button.",
                    fontSize = 13.sp,
                    color = DarkGray
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val ids = alerts.map { it.id }
                        DevicePreferences.dismissAlerts(context, ids)
                        showClearAlertsDialog = false
                        Toast.makeText(context, "Deleted ${ids.size} alert(s)", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusRed)
                ) {
                    Text("Delete All", color = White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAlertsDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showClearNoticesDialog) {
        AlertDialog(
            onDismissRequest = { showClearNoticesDialog = false },
            title = {
                Text(
                    if (isAdmin) "Delete All Library Notices?" else "Clear All Notices?",
                    fontWeight = FontWeight.Bold,
                    color = NavyBlue
                )
            },
            text = {
                Text(
                    if (isAdmin) "This will permanently delete all ${visibleNotifs.size} notice(s) from Firebase for everyone."
                    else "Remove all ${visibleNotifs.size} notice(s) from your device? You can restore them anytime.",
                    fontSize = 13.sp,
                    color = DarkGray
                )
            },
            confirmButton = {
                Button(
                    enabled = !isDeletingBulk,
                    onClick = {
                        if (isDeletingBulk) return@Button
                        val ids = visibleNotifs.map { it.id }
                        if (isAdmin) {
                            isDeletingBulk = true
                            scope.launch {
                                try {
                                    repository.deleteNotifications(ids)
                                        .onSuccess { deleted ->
                                            showClearNoticesDialog = false
                                            Toast.makeText(context, "Deleted $deleted notice(s)", Toast.LENGTH_SHORT).show()
                                        }
                                        .onFailure { err ->
                                            Toast.makeText(context, "Delete failed: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
                                        }
                                } finally {
                                    isDeletingBulk = false
                                }
                            }
                        } else {
                            showClearNoticesDialog = false
                            DevicePreferences.dismissNotices(context, ids)
                            Toast.makeText(context, "Cleared ${ids.size} notice(s)", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusRed)
                ) {
                    Text(
                        when {
                            isDeletingBulk -> "Deleting..."
                            isAdmin -> "Delete All"
                            else -> "Clear All"
                        },
                        color = White,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearNoticesDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showBroadcastDialog) {
        var title by remember { mutableStateOf("Swaraj Library Notice") }
        var message by remember { mutableStateOf("") }
        var isSending by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showBroadcastDialog = false },
            title = { Text("Send Notice to Students", fontWeight = FontWeight.Bold, color = NavyBlue) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Notice Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text("Message (e.g., Library timings, holiday, fee notice)") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSending && title.isNotBlank() && message.isNotBlank(),
                    onClick = {
                        scope.launch {
                            isSending = true
                            try {
                                repository.sendNotification(
                                    LibraryNotification(
                                        title = title.trim(),
                                        message = message.trim(),
                                        type = LibraryNotification.TYPE_NOTICE,
                                        targetRole = LibraryNotification.ROLE_ALL
                                    )
                                )
                                Toast.makeText(context, "Broadcast sent to all students!", Toast.LENGTH_SHORT).show()
                                showBroadcastDialog = false
                            } catch (e: Exception) {
                                Toast.makeText(context, "Send failed: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                            } finally {
                                isSending = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyBlue)
                ) {
                    Text(if (isSending) "Sending..." else "Send to All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBroadcastDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AlertItemCard(
    alert: MembershipAlert,
    isAdmin: Boolean,
    isRead: Boolean,
    settings: LibrarySettings,
    onCardClick: () -> Unit,
    onDelete: () -> Unit,
    onNotifyStudentApp: () -> Unit,
    onQuickRenew: () -> Unit
) {
    val context = LocalContext.current
    val (accentColor, bgColor, badgeText) = when (alert.alertCategory) {
        "EXPIRED" -> Triple(StatusRed, StatusRedLight, "OVERDUE")
        "EXPIRING_TODAY" -> Triple(StatusOrange, StatusOrangeLight, "ENDS TODAY")
        "EXPIRING_SOON" -> Triple(GoldDark, Color(0xFFFEF3C7), "${alert.daysRemaining}D LEFT")
        else -> Triple(StatusPurple, StatusPurpleLight, "FEE PENDING")
    }

    Card(
        onClick = onCardClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = White),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, if (!isRead) accentColor.copy(alpha = 0.5f) else LightGray)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(bgColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            String.format("%02d", alert.student.seatNumber),
                            color = accentColor,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            if (isAdmin) alert.title else "Membership & Fee Alert",
                            fontWeight = FontWeight.ExtraBold,
                            color = DarkGray,
                            fontSize = 14.sp
                        )
                        Text(
                            "${alert.hallName} • ₹${alert.student.feeAmount}/mo",
                            color = MediumGray,
                            fontSize = 11.sp
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(color = bgColor, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            badgeText,
                            color = accentColor,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Delete alert",
                            tint = MediumGray,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Text(
                if (isAdmin) alert.adminMessage else alert.studentMessage,
                color = DarkGray,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )

            if (isAdmin) {
                HorizontalDivider(color = LightGray.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (alert.student.phone.isNotBlank()) {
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
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Chat, null, tint = StatusGreenDark, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("WhatsApp", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StatusGreenDark)
                        }
                    }

                    FilledTonalButton(
                        onClick = onNotifyStudentApp,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = StatusBlueLight),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Notifications, null, tint = StatusBlue, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Notify App", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StatusBlue)
                    }

                    FilledTonalButton(
                        onClick = onQuickRenew,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFFFEF3C7)),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Refresh, null, tint = GoldDark, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Renew", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = GoldDark)
                    }
                }
            }
        }
    }
}

@Composable
private fun FirestoreNoticeCard(
    notif: LibraryNotification,
    isUnread: Boolean,
    onDelete: () -> Unit
) {
    val sdf = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
    val timeStr = sdf.format(Date(notif.createdAt))
    val targetLabel = when (notif.targetRole) {
        LibraryNotification.ROLE_ALL -> "All Students"
        LibraryNotification.ROLE_STUDENT -> notif.targetStudentName.ifBlank { "Student Reminder" }
        else -> "Admin"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = White),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, if (isUnread) Gold else LightGray)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        when (notif.type) {
                            LibraryNotification.TYPE_SEAT_VACATED -> Icons.Default.EventSeat
                            LibraryNotification.TYPE_NOTICE -> Icons.Default.Campaign
                            else -> Icons.Default.Notifications
                        },
                        null,
                        tint = if (notif.type == LibraryNotification.TYPE_SEAT_VACATED) StatusGreenDark else NavyBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(notif.title, fontWeight = FontWeight.Bold, color = NavyBlue, fontSize = 14.sp)
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete notice", tint = MediumGray, modifier = Modifier.size(18.dp))
                }
            }
            Text(notif.message, color = DarkGray, fontSize = 12.sp, lineHeight = 18.sp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(color = SlateLight, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        "To: $targetLabel",
                        color = MediumGray,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(timeStr, color = MediumGray, fontSize = 10.sp)
            }
        }
    }
}

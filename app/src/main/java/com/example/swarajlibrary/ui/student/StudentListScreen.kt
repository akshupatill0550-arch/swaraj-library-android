package com.example.swarajlibrary.ui.student

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.swarajlibrary.data.*
import com.example.swarajlibrary.theme.*
import com.example.swarajlibrary.ui.animations.*
import com.example.swarajlibrary.ui.common.ContactActions
import com.example.swarajlibrary.ui.common.rememberCurrentDayMidnight
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StudentListScreen(
    repository: FirestoreRepository,
    onBack: () -> Unit,
    onEditStudent: (Student) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val allStudents by repository.getAllStudents().collectAsState(initial = emptyList())
    val settings by repository.getLibrarySettingsFlow().collectAsState(initial = LibrarySettings())

    var searchQuery by remember { mutableStateOf("") }
    var selectedHallFilter by remember { mutableIntStateOf(0) } // 0 = All
    var selectedStatusFilter by remember { mutableStateOf("All") }
    val todayMidnight = rememberCurrentDayMidnight()

    val filteredEntries = remember(allStudents, searchQuery, selectedHallFilter, selectedStatusFilter, settings.reminderDaysBefore, todayMidnight) {
        val q = searchQuery.trim()
        val qDigits = q.filter { it.isDigit() }

        allStudents.mapNotNull { student ->
            val hall = HallConfig.getHall(student.hallId)
            val seatFormatted = String.format("%02d", student.seatNumber)
            val matchesSearch = q.isBlank() ||
                    student.name.contains(q, ignoreCase = true) ||
                    student.phone.contains(q) ||
                    (qDigits.length >= 3 && student.phone.filter { it.isDigit() }.contains(qDigits)) ||
                    student.seatNumber.toString() == q ||
                    seatFormatted.contains(q) ||
                    hall.name.contains(q, ignoreCase = true) ||
                    student.examGoal.contains(q, ignoreCase = true)
            if (!matchesSearch) return@mapNotNull null
            if (selectedHallFilter != 0 && student.hallId != selectedHallFilter) return@mapNotNull null

            val days = ReminderEngine.getDaysRemaining(student, todayMidnight = todayMidnight)
            val status = ReminderEngine.getStudentStatus(
                student = student,
                reminderDaysBefore = settings.reminderDaysBefore,
                todayMidnight = todayMidnight
            )
            val matchesStatus = when (selectedStatusFilter) {
                "Active" -> status == StudentStatus.ACTIVE && student.feeStatus == "PAID"
                "Expiring Soon" -> status == StudentStatus.EXPIRING_SOON
                "Ending Today" -> status == StudentStatus.EXPIRING_TODAY
                "Expired" -> status == StudentStatus.EXPIRED
                "Fee Pending" -> student.feeStatus == "PENDING"
                else -> true
            }
            if (!matchesStatus) null else Triple(student, days, status)
        }.sortedWith(compareBy<Triple<Student, Int, StudentStatus>> { it.second }.thenBy { it.first.hallId }.thenBy { it.first.seatNumber })
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Student Directory", color = White, fontWeight = FontWeight.ExtraBold)
                        Text(
                            "${allStudents.size} registered students across ${HallConfig.halls.size} halls",
                            color = GoldLight,
                            fontSize = 11.sp
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NavyBlue)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(OffWhite)
                .padding(padding)
        ) {
            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search by name, phone, seat or exam...") },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = NavyBlue) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, null)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NavyBlue,
                    unfocusedBorderColor = LightGray,
                    focusedContainerColor = White,
                    unfocusedContainerColor = White
                )
            )

            // Hall filter chips (now includes Hall 5!)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedHallFilter == 0,
                        onClick = { selectedHallFilter = 0 },
                        label = { Text("All Halls", fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NavyBlue,
                            selectedLabelColor = White
                        )
                    )
                }
                items(HallConfig.halls) { hall ->
                    FilterChip(
                        selected = selectedHallFilter == hall.id,
                        onClick = { selectedHallFilter = hall.id },
                        label = { Text(hall.name, fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NavyBlue,
                            selectedLabelColor = White
                        )
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // Status filter chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(listOf("All", "Active", "Expiring Soon", "Ending Today", "Expired", "Fee Pending")) { status ->
                    val chipColor = when (status) {
                        "Active" -> StatusGreen
                        "Expiring Soon" -> GoldDark
                        "Ending Today" -> StatusOrange
                        "Expired" -> StatusRed
                        "Fee Pending" -> StatusPurple
                        else -> NavyBlue
                    }
                    FilterChip(
                        selected = selectedStatusFilter == status,
                        onClick = { selectedStatusFilter = status },
                        label = { Text(status, fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = chipColor,
                            selectedLabelColor = White
                        )
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                "Showing ${filteredEntries.size} student(s)",
                modifier = Modifier.padding(horizontal = 16.dp),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MediumGray
            )

            Spacer(Modifier.height(6.dp))

            if (filteredEntries.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.PersonSearch, null, tint = LightGray, modifier = Modifier.size(64.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("No students found", color = MediumGray, fontWeight = FontWeight.Medium)
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(filteredEntries, key = { _, entry -> entry.first.id }) { _, (student, days, status) ->
                        ModernStudentListItem(
                            student = student,
                            daysRemaining = days,
                            status = status,
                            settings = settings,
                            onClick = { onEditStudent(student) },
                            onSendAppAlert = {
                                scope.launch {
                                    try {
                                        val hall = HallConfig.getHall(student.hallId)
                                        val msg = when {
                                            days < 0 -> "Your monthly membership for ${hall.name}, Seat ${String.format("%02d", student.seatNumber)} expired ${Math.abs(days)} day(s) ago. Fee ₹${student.feeAmount} is due."
                                            days == 0 -> "Reminder: Your monthly membership for ${hall.name}, Seat ${String.format("%02d", student.seatNumber)} ends TODAY. Fee ₹${student.feeAmount}."
                                            else -> "Reminder from ${settings.libraryName}: ${hall.name}, Seat ${String.format("%02d", student.seatNumber)} ($days days left). Monthly fee: ₹${student.feeAmount}."
                                        }
                                        repository.sendNotification(
                                            LibraryNotification(
                                                title = "Fee & Membership Reminder",
                                                message = msg,
                                                type = LibraryNotification.TYPE_FEE_DUE,
                                                targetRole = LibraryNotification.ROLE_STUDENT,
                                                targetStudentId = student.id,
                                                targetStudentName = student.name,
                                                targetPhone = student.phone,
                                                hallId = student.hallId,
                                                seatNumber = student.seatNumber,
                                                feeAmount = student.feeAmount
                                            )
                                        )
                                        Toast.makeText(context, "Reminder sent to ${student.name}'s app!", Toast.LENGTH_SHORT).show()
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Error: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        )
                    }
                    item { Spacer(Modifier.height(20.dp)) }
                }
            }
        }
    }
}

@Composable
fun ModernStudentListItem(
    student: Student,
    daysRemaining: Int,
    status: StudentStatus,
    settings: LibrarySettings,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onSendAppAlert: () -> Unit
) {
    val context = LocalContext.current
    val hall = remember(student.hallId) { HallConfig.getHall(student.hallId) }
    val days = daysRemaining

    val statusColor = when (status) {
        StudentStatus.ACTIVE -> StatusGreen
        StudentStatus.EXPIRING_SOON -> StatusOrange
        StudentStatus.EXPIRING_TODAY -> StatusOrange
        StudentStatus.EXPIRED -> StatusRed
    }
    val statusText = when (status) {
        StudentStatus.ACTIVE -> "$days days left"
        StudentStatus.EXPIRING_SOON -> "$days days left ⚠️"
        StudentStatus.EXPIRING_TODAY -> "Expires today! 🔔"
        StudentStatus.EXPIRED -> "Expired ${Math.abs(days)}d ago"
    }
    val statusBgColor = when (status) {
        StudentStatus.ACTIVE -> StatusGreenLight
        StudentStatus.EXPIRING_SOON -> StatusOrangeLight
        StudentStatus.EXPIRING_TODAY -> StatusOrangeLight
        StudentStatus.EXPIRED -> StatusRedLight
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = White),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, LightGray)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(NavyBlue, Color(0xFF1E3A8A)))),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        student.name.take(1).uppercase(),
                        color = GoldLight,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(Modifier.weight(1f)) {
                    Text(student.name, fontWeight = FontWeight.ExtraBold, color = DarkGray, fontSize = 15.sp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = Color(0xFFF1F5F9),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                "${hall.name} • Seat ${String.format("%02d", student.seatNumber)}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyBlue,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (student.shift.isNotBlank()) {
                            Text(student.shift, fontSize = 10.sp, color = MediumGray, fontWeight = FontWeight.Medium)
                        }
                    }
                    if (student.examGoal.isNotBlank()) {
                        Text("Goal: ${student.examGoal}", fontSize = 10.sp, color = StatusBlue, fontWeight = FontWeight.SemiBold)
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Surface(color = statusBgColor, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            statusText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            color = statusColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        color = if (student.feeStatus == "PAID") StatusGreenLight else StatusPurpleLight,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            if (student.feeStatus == "PAID") "✅ PAID (${student.paymentMode})" else "⏳ PENDING",
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (student.feeStatus == "PAID") StatusGreenDark else StatusPurple
                        )
                    }
                }
            }

            HorizontalDivider(color = LightGray.copy(alpha = 0.5f))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Monthly: ₹${student.feeAmount}",
                    color = GoldDark,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = onSendAppAlert,
                        color = Color(0xFFFEF3C7),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Icon(Icons.Default.Notifications, null, tint = GoldDark, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Remind", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = GoldDark)
                        }
                    }

                    if (student.phone.isNotBlank()) {
                        Surface(
                            onClick = { ContactActions.dialPhone(context, student.phone) },
                            color = StatusBlueLight,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Icon(Icons.Default.Phone, null, tint = StatusBlue, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Call", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StatusBlue)
                            }
                        }

                        Surface(
                            onClick = {
                                val msg = ReminderEngine.buildWhatsAppFeeReminderText(
                                    student = student,
                                    libraryName = settings.libraryName,
                                    upiId = settings.upiId
                                )
                                ContactActions.openWhatsApp(context, student.phone, msg)
                            },
                            color = StatusGreenLight,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Chat, null, tint = StatusGreenDark, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("WhatsApp", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StatusGreenDark)
                            }
                        }
                    }
                }
            }
        }
    }
}

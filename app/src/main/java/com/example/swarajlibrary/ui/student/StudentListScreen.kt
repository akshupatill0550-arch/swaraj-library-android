package com.example.swarajlibrary.ui.student

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import com.example.swarajlibrary.data.FirestoreRepository
import com.example.swarajlibrary.data.HallConfig
import com.example.swarajlibrary.data.Student
import com.example.swarajlibrary.data.StudentStatus
import com.example.swarajlibrary.theme.*
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentListScreen(
    repository: FirestoreRepository,
    onBack: () -> Unit,
    onEditStudent: (Student) -> Unit
) {
    val allStudents by repository.getAllStudents().collectAsState(initial = emptyList())
    var searchQuery by remember { mutableStateOf("") }
    var selectedHallFilter by remember { mutableStateOf(0) } // 0 = All
    var selectedStatusFilter by remember { mutableStateOf("All") }

    val filtered = allStudents.filter { student ->
        val matchesSearch = searchQuery.isBlank() ||
                student.name.contains(searchQuery, ignoreCase = true) ||
                student.phone.contains(searchQuery)
        val matchesHall = selectedHallFilter == 0 || student.hallId == selectedHallFilter
        val status = repository.getStudentStatus(student)
        val matchesStatus = selectedStatusFilter == "All" ||
                (selectedStatusFilter == "Active" && status == StudentStatus.ACTIVE) ||
                (selectedStatusFilter == "Expiring" && status == StudentStatus.EXPIRING_TODAY) ||
                (selectedStatusFilter == "Expired" && status == StudentStatus.EXPIRED)
        matchesSearch && matchesHall && matchesStatus
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Student Directory", color = White, fontWeight = FontWeight.ExtraBold)
                        Text(
                            "${allStudents.size} registered students",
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
                placeholder = { Text("Search by name, phone or seat...") },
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

            // Hall filter chips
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
                items(listOf("All", "Active", "Expiring", "Expired")) { status ->
                    val chipColor = when (status) {
                        "Active" -> StatusGreen
                        "Expiring" -> StatusOrange
                        "Expired" -> StatusRed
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

            // Count
            Text(
                "Showing ${filtered.size} student(s)",
                modifier = Modifier.padding(horizontal = 16.dp),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MediumGray
            )

            Spacer(Modifier.height(6.dp))

            if (filtered.isEmpty()) {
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
                    items(filtered) { student ->
                        ModernStudentListItem(
                            student = student,
                            repository = repository,
                            onClick = { onEditStudent(student) }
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
    repository: FirestoreRepository,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val hall = HallConfig.getHall(student.hallId)
    val days = repository.getDaysRemaining(student)
    val status = repository.getStudentStatus(student)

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
        modifier = Modifier
            .fillMaxWidth()
            .shadow(3.dp, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = White),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Avatar with Gradient
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(NavyBlue, Color(0xFF1E3A8A)))
                        ),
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

                // Student Info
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
                    }
                }

                // Status Badge & Fee
                Column(horizontalAlignment = Alignment.End) {
                    Surface(
                        color = statusBgColor,
                        shape = RoundedCornerShape(6.dp)
                    ) {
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
                            if (student.feeStatus == "PAID") "✅ PAID" else "⏳ PENDING",
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (student.feeStatus == "PAID") StatusGreenDark else StatusPurple
                        )
                    }
                }
            }

            HorizontalDivider(color = LightGray.copy(alpha = 0.5f))

            // Action Row: Phone Call & WhatsApp Shortcuts
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Monthly: ₹${student.feeAmount}",
                    color = GoldDark,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (student.phone.isNotBlank()) {
                        // Phone Call Button
                        Surface(
                            onClick = {
                                try {
                                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${student.phone}"))
                                    context.startActivity(intent)
                                } catch (e: Exception) { e.printStackTrace() }
                            },
                            color = StatusBlueLight,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.Phone, null, tint = StatusBlue, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Call", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StatusBlue)
                            }
                        }

                        // WhatsApp Button
                        Surface(
                            onClick = {
                                try {
                                    val cleanPhone = student.phone.replace("+", "").replace(" ", "").trim()
                                    val formatted = if (cleanPhone.length == 10) "91$cleanPhone" else cleanPhone
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$formatted"))
                                    context.startActivity(intent)
                                } catch (e: Exception) { e.printStackTrace() }
                            },
                            color = StatusGreenLight,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.Chat, null, tint = StatusGreenDark, modifier = Modifier.size(13.dp))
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

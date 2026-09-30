package com.example.swarajlibrary.ui.hall

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.swarajlibrary.data.FirestoreRepository
import com.example.swarajlibrary.data.HallConfig
import com.example.swarajlibrary.data.Student
import com.example.swarajlibrary.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HallScreen(
    hallId: Int,
    isAdmin: Boolean,
    repository: FirestoreRepository,
    onSeatClick: (hallId: Int, seatNumber: Int, studentId: String?) -> Unit,
    onBack: () -> Unit
) {
    val hall = HallConfig.getHall(hallId)
    val students by repository.getStudentsByHall(hallId).collectAsState(initial = emptyList())
    val seatMap = students.associateBy { it.seatNumber }

    var selectedSeatForStudent by remember { mutableStateOf<Int?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(hall.name, color = White, fontWeight = FontWeight.ExtraBold)
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                color = if (hall.hasAC) Color(0xFF0284C7).copy(alpha = 0.35f) else White.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, if (hall.hasAC) Color(0xFF38BDF8) else White.copy(alpha = 0.3f))
                            ) {
                                Text(
                                    if (hall.hasAC) "❄️ AC" else "Non-AC",
                                    color = if (hall.hasAC) Color(0xFFBAE6FD) else White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            "${hall.totalSeats} ${hall.seatType}s • ₹${hall.monthlyFee}/month",
                            color = White.copy(alpha = 0.8f), fontSize = 12.sp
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
            // ── Occupancy Header Bar ──
            Surface(
                color = White,
                modifier = Modifier.fillMaxWidth(),
                shadowElevation = 2.dp
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(NavyBlue))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Occupied: ${students.size}",
                                fontSize = 13.sp,
                                color = NavyBlue,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(StatusGreen))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Available: ${hall.totalSeats - students.size}",
                                fontSize = 13.sp,
                                color = StatusGreen,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Surface(
                            color = Gold.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                "${((students.size.toFloat() / hall.totalSeats) * 100).toInt()}% Full",
                                color = GoldDark,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // Legend
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ModernLegendItem(color = SeatAvailable, label = "Available", borderColor = SeatAvailableBorder)
                        ModernLegendItem(color = SeatOccupied, label = "Occupied", textColor = White)
                        if (isAdmin) {
                            ModernLegendItem(color = SeatExpiringSoon, label = "2d Left", textColor = White)
                            ModernLegendItem(color = SeatPending, label = "Pending", textColor = White)
                            ModernLegendItem(color = SeatExpired, label = "Expired", textColor = White)
                        }
                    }
                }
            }

            // ── Seat Grid ──
            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items((1..hall.totalSeats).toList()) { seatNum ->
                    val student = seatMap[seatNum]
                    ModernSeatCell(
                        seatNumber = seatNum,
                        student = student,
                        isAdmin = isAdmin,
                        repository = repository,
                        onClick = {
                            if (isAdmin) {
                                onSeatClick(hallId, seatNum, student?.id)
                            } else {
                                selectedSeatForStudent = seatNum
                            }
                        }
                    )
                }
            }
        }
    }

    // ── Student Seat Info Dialog ──
    val seatNum = selectedSeatForStudent
    if (seatNum != null) {
        val student = seatMap[seatNum]
        val isOccupied = student != null

        AlertDialog(
            onDismissRequest = { selectedSeatForStudent = null },
            shape = RoundedCornerShape(20.dp),
            containerColor = White,
            icon = {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(if (isOccupied) NavyBlue else StatusGreenLight)
                        .border(2.dp, if (isOccupied) Gold else StatusGreen, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        String.format("%02d", seatNum),
                        color = if (isOccupied) GoldLight else StatusGreen,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 22.sp
                    )
                }
            },
            title = {
                Text(
                    text = "${hall.name} • Seat ${String.format("%02d", seatNum)}",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    color = NavyBlue,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = if (isOccupied) Color(0xFFF1F5F9) else StatusGreenLight,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    if (isOccupied) Icons.Default.Lock else Icons.Default.CheckCircle,
                                    null,
                                    tint = if (isOccupied) NavyBlue else StatusGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (isOccupied) "CURRENTLY OCCUPIED" else "SEAT AVAILABLE FOR ADMISSION",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                    color = if (isOccupied) NavyBlue else StatusGreen
                                )
                            }
                            Text(
                                "Type: ${hall.seatType} • ${if (hall.hasAC) "❄️ Air Conditioned (AC)" else "Non-AC"}",
                                fontSize = 12.sp,
                                color = DarkGray,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                "Monthly Fee: ₹${hall.monthlyFee} / month",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = GoldDark
                            )
                        }
                    }

                    // Amenities list
                    Text("Included Amenities:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = DarkGray)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AmenityRow("⚡ High Speed 5G WiFi & Mobile Charging")
                        AmenityRow("💡 Ergonomic Desk with LED Reading Light")
                        AmenityRow("💧 Pure Filtered Drinking Water")
                        AmenityRow("🤫 Silent & Distraction-Free Study Zone")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { selectedSeatForStudent = null },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyBlue),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Close", color = White, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
fun AmenityRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("•", color = Gold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Spacer(Modifier.width(6.dp))
        Text(text, fontSize = 11.sp, color = MediumGray)
    }
}

@Composable
fun ModernSeatCell(
    seatNumber: Int,
    student: Student?,
    isAdmin: Boolean,
    repository: FirestoreRepository,
    onClick: () -> Unit
) {
    val bgColor: Color
    val textColor: Color
    val borderColor: Color

    if (student == null) {
        bgColor = SeatAvailable
        textColor = SeatAvailableText
        borderColor = SeatAvailableBorder
    } else {
        if (isAdmin) {
            val days = repository.getDaysRemaining(student)
            val isPending = student.feeStatus == "PENDING"
            when {
                isPending -> { bgColor = SeatPending; textColor = White; borderColor = SeatPending }
                days < 0 -> { bgColor = SeatExpired; textColor = White; borderColor = SeatExpired }
                days == 0 -> { bgColor = SeatExpiring; textColor = White; borderColor = SeatExpiring }
                days <= 2 -> { bgColor = SeatExpiringSoon; textColor = White; borderColor = SeatExpiringSoon }
                else -> { bgColor = SeatOccupied; textColor = White; borderColor = SeatOccupiedBorder }
            }
        } else {
            bgColor = SeatOccupied
            textColor = White
            borderColor = SeatOccupiedBorder
        }
    }

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .shadow(2.dp, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = String.format("%02d", seatNumber),
                color = textColor,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp,
                textAlign = TextAlign.Center
            )
            if (student != null && !isAdmin) {
                Spacer(Modifier.height(2.dp))
                Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(Gold))
            }
        }
    }
}

@Composable
fun ModernLegendItem(
    color: Color,
    label: String,
    borderColor: Color? = null,
    textColor: Color = DarkGray
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color)
                .then(if (borderColor != null) Modifier.border(1.dp, borderColor, RoundedCornerShape(4.dp)) else Modifier)
        )
        Text(label, fontSize = 10.sp, color = textColor, fontWeight = FontWeight.Bold)
    }
}

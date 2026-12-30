package com.example.swarajlibrary.ui.hall

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.swarajlibrary.data.FirestoreRepository
import com.example.swarajlibrary.data.HallConfig
import com.example.swarajlibrary.data.LibrarySettings
import com.example.swarajlibrary.data.ReminderEngine
import com.example.swarajlibrary.data.Student
import com.example.swarajlibrary.theme.*
import com.example.swarajlibrary.ui.animations.*
import com.example.swarajlibrary.ui.common.ContactActions
import com.example.swarajlibrary.ui.common.rememberCurrentDayMidnight
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HallScreen(
    hallId: Int,
    isAdmin: Boolean,
    repository: FirestoreRepository,
    onSeatClick: (hallId: Int, seatNumber: Int, studentId: String?) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val hall = remember(hallId) { HallConfig.getHall(hallId) }
    val students by repository.getStudentsByHall(hallId).collectAsState(initial = emptyList())
    val settings by repository.getLibrarySettingsFlow().collectAsState(initial = LibrarySettings())
    val syncState by repository.syncState.collectAsState()
    val seatMap = remember(students) { students.associateBy { it.seatNumber } }

    var previousOccupiedSeats by remember(hallId) { mutableStateOf<Set<Int>?>(null) }
    var newlyVacatedSeats by remember(hallId) { mutableStateOf<List<Int>>(emptyList()) }

    LaunchedEffect(seatMap) {
        val currentOccupied = seatMap.keys.toSet()
        val prev = previousOccupiedSeats
        if (prev != null) {
            val freed = prev.filter { !currentOccupied.contains(it) }.sorted()
            if (freed.isNotEmpty()) {
                newlyVacatedSeats = freed
            }
        }
        previousOccupiedSeats = currentOccupied
    }

    var selectedSeatForStudent by remember { mutableStateOf<Int?>(null) }
    var seatFilter by remember { mutableStateOf("All") }
    val todayMidnight = rememberCurrentDayMidnight()

    val filterOptions = remember(isAdmin) {
        if (isAdmin) {
            listOf("All", "Vacant", "Occupied", "Due / Expiring")
        } else {
            listOf("All", "Vacant", "Occupied")
        }
    }

    val displayedSeats = remember(seatMap, seatFilter, hall.totalSeats, isAdmin, settings.reminderDaysBefore, todayMidnight) {
        (1..hall.totalSeats).filter { seatNum ->
            val st = seatMap[seatNum]
            when (seatFilter) {
                "Vacant" -> st == null
                "Occupied" -> st != null
                "Due / Expiring" -> st != null && (st.feeStatus == "PENDING" || ReminderEngine.getDaysRemaining(st, todayMidnight = todayMidnight) <= settings.reminderDaysBefore)
                else -> true
            }
        }
    }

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
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(NavyBlue))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Occupied: ",
                                fontSize = 13.sp,
                                color = NavyBlue,
                                fontWeight = FontWeight.Bold
                            )
                            AnimatedCounterText(
                                targetValue = seatMap.size,
                                color = NavyBlue,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(StatusGreen))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Available: ",
                                fontSize = 13.sp,
                                color = StatusGreen,
                                fontWeight = FontWeight.Bold
                            )
                            AnimatedCounterText(
                                targetValue = (hall.totalSeats - seatMap.size).coerceAtLeast(0),
                                color = StatusGreen,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        if (syncState.errorMessage != null) {
                            Surface(
                                color = StatusRedLight,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    "Sync Err",
                                    color = StatusRed,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        } else {
                            CircularOccupancyGauge(
                                progress = if (hall.totalSeats > 0) seatMap.size.toFloat() / hall.totalSeats else 0f,
                                color = Gold,
                                size = 40.dp,
                                strokeWidth = 4.5.dp,
                                labelColor = NavyBlue
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = newlyVacatedSeats.isNotEmpty(),
                        enter = expandVertically(spring(dampingRatio = Spring.DampingRatioLowBouncy)) + fadeIn(tween(260)),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column {
                            Spacer(Modifier.height(8.dp))
                            Surface(
                                color = StatusGreenLight,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    LivePulseBeacon(color = StatusGreenDark, dotSize = 7.dp)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "Seat ${newlyVacatedSeats.joinToString(", ") { String.format("%02d", it) }} just vacated & synced as empty!",
                                        color = StatusGreenDark,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // Legend (wraps cleanly on narrow phones or large fonts)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ModernLegendItem(color = SeatAvailable, label = "Available", borderColor = SeatAvailableBorder, textColor = DarkGray)
                        ModernLegendItem(color = SeatOccupied, label = "Occupied", textColor = DarkGray)
                        if (isAdmin) {
                            ModernLegendItem(color = SeatExpiringSoon, label = "Soon", textColor = DarkGray)
                            ModernLegendItem(color = SeatPending, label = "Pending", textColor = DarkGray)
                            ModernLegendItem(color = SeatExpired, label = "Expired", textColor = DarkGray)
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // Seat Filter Chips
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(filterOptions) { option ->
                            FilterChip(
                                selected = seatFilter == option,
                                onClick = { seatFilter = option },
                                label = { Text(option, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NavyBlue,
                                    selectedLabelColor = White
                                )
                            )
                        }
                    }
                }
            }

            // ── Seat Grid ──
            if (displayedSeats.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.EventSeat, null, tint = LightGray, modifier = Modifier.size(56.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("No seats match '$seatFilter'", color = MediumGray, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val gridColumns = when {
                        maxWidth < 340.dp -> 4
                        maxWidth <= 540.dp -> 5
                        else -> (maxWidth / 76.dp).toInt().coerceIn(6, 10)
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(gridColumns),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = if (maxWidth < 340.dp) 10.dp else 14.dp),
                        contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(if (maxWidth < 340.dp) 8.dp else 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(if (maxWidth < 340.dp) 8.dp else 10.dp)
                    ) {
                        items(displayedSeats, key = { it }) { seatNum ->
                            val student = seatMap[seatNum]
                            ModernSeatCell(
                                seatNumber = seatNum,
                                student = student,
                                isAdmin = isAdmin,
                                isNewlyVacated = seatNum in newlyVacatedSeats,
                                reminderDaysBefore = settings.reminderDaysBefore,
                                todayMidnight = todayMidnight,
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
        }
    }

    // ── Student Seat Info Dialog ──
    val seatNum = selectedSeatForStudent
    if (seatNum != null) {
        val student = seatMap[seatNum]
        val isOccupied = student != null

        Dialog(onDismissRequest = { selectedSeatForStudent = null }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = White,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 400.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(if (isOccupied) NavyBlue else StatusGreenLight)
                            .border(2.dp, if (isOccupied) Gold else StatusGreen, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            String.format("%02d", seatNum),
                            color = if (isOccupied) GoldLight else StatusGreen,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp
                        )
                    }
                    Text(
                        text = "${hall.name} • Seat ${String.format("%02d", seatNum)}",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        color = NavyBlue,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Surface(
                        color = if (isOccupied) Color(0xFFF1F5F9) else StatusGreenLight,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    if (isOccupied) Icons.Default.Lock else Icons.Default.CheckCircle,
                                    null,
                                    tint = if (isOccupied) NavyBlue else StatusGreen,
                                    modifier = Modifier.size(17.dp)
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

                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Included Amenities:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = DarkGray)
                        AmenityRow("⚡ High Speed 5G WiFi & Mobile Charging")
                        AmenityRow("💡 Ergonomic Desk with LED Reading Light")
                        AmenityRow("💧 Pure Filtered Drinking Water")
                        AmenityRow("🤫 Silent & Distraction-Free Study Zone")
                    }

                    if (!isOccupied && settings.adminPhone.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { ContactActions.dialPhone(context, settings.adminPhone) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 42.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(containerColor = StatusBlueLight),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Default.Call, null, tint = StatusBlue, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Call", color = StatusBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = {
                                    val inquiry = "Hello, I want to book *${hall.name}, Seat ${String.format("%02d", seatNum)}* (₹${hall.monthlyFee}/mo) at ${settings.libraryName}. Is it free?"
                                    ContactActions.openWhatsApp(context, settings.adminPhone, inquiry)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 42.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(containerColor = StatusGreenLight),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Chat, null, tint = StatusGreenDark, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("WhatsApp", color = StatusGreenDark, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    }

                    Button(
                        onClick = { selectedSeatForStudent = null },
                        colors = ButtonDefaults.buttonColors(containerColor = NavyBlue),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                    ) {
                        Text("Close", color = White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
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
    isNewlyVacated: Boolean = false,
    reminderDaysBefore: Int = 3,
    todayMidnight: Long = remember { ReminderEngine.toMidnight(System.currentTimeMillis()) },
    onClick: () -> Unit
) {
    val safeWindow = reminderDaysBefore.coerceIn(1, 10)
    val (bgColor, textColor, borderColor) = remember(student, isAdmin, isNewlyVacated, safeWindow, todayMidnight) {
        if (student == null) {
            Triple(
                if (isNewlyVacated) StatusGreenLight else SeatAvailable,
                if (isNewlyVacated) StatusGreenDark else SeatAvailableText,
                if (isNewlyVacated) StatusGreen else SeatAvailableBorder
            )
        } else if (isAdmin) {
            val days = ReminderEngine.getDaysRemaining(student, todayMidnight = todayMidnight)
            val isPending = student.feeStatus == "PENDING"
            when {
                isPending -> Triple(SeatPending, White, SeatPending)
                days < 0 -> Triple(SeatExpired, White, SeatExpired)
                days == 0 -> Triple(SeatExpiring, White, SeatExpiring)
                days <= safeWindow -> Triple(SeatExpiringSoon, White, SeatExpiringSoon)
                else -> Triple(SeatOccupied, White, SeatOccupiedBorder)
            }
        } else {
            Triple(SeatOccupied, White, SeatOccupiedBorder)
        }
    }

    val pulseScale = if (isNewlyVacated) {
        val inf = rememberInfiniteTransition(label = "vacated_seat_pulse")
        val p by inf.animateFloat(
            initialValue = 1f,
            targetValue = 1.05f,
            animationSpec = infiniteRepeatable(tween(750, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "vacated_scale"
        )
        p
    } else 1f

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .then(
                if (isNewlyVacated) {
                    Modifier.graphicsLayer {
                        scaleX = pulseScale
                        scaleY = pulseScale
                    }
                } else Modifier
            )
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(if (isNewlyVacated) 2.dp else 1.dp, borderColor, RoundedCornerShape(12.dp))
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
            if (student != null) {
                Spacer(Modifier.height(2.dp))
                Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(Gold))
            } else if (isNewlyVacated) {
                Spacer(Modifier.height(2.dp))
                Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(StatusGreenDark))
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

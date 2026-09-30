package com.example.swarajlibrary.ui.dashboard

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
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
import com.example.swarajlibrary.data.*
import com.example.swarajlibrary.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DashboardScreen(
    repository: FirestoreRepository,
    isAdmin: Boolean = false,
    onHallClick: (Int) -> Unit,
    onViewAllStudents: () -> Unit,
    onLogout: () -> Unit = {}
) {
    val allStudents by repository.getAllStudents().collectAsState(initial = emptyList())
    val expiringToday = allStudents.filter { repository.getDaysRemaining(it) == 0 }
    val expired = allStudents.filter { repository.getDaysRemaining(it) < 0 }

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
                            Text("Swaraj Library", style = MaterialTheme.typography.titleMedium, color = White, fontWeight = FontWeight.ExtraBold)
                            Text(
                                if (isAdmin) "Admin Dashboard ⚡" else "Student View 📖",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldLight
                            )
                        }
                    }
                },
                actions = {
                    if (isAdmin) {
                        Surface(
                            onClick = onViewAllStudents,
                            color = White.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.People, null, tint = White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Students", color = White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    IconButton(onClick = {
                        if (isAdmin) {
                            AuthManager.signOut()
                        }
                        onLogout()
                    }) {
                        Icon(
                            if (isAdmin) Icons.AutoMirrored.Filled.Logout else Icons.Default.Home,
                            contentDescription = "Back", tint = White
                        )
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
                HeaderWelcomeBanner(isAdmin = isAdmin)
            }

            // Alert Banner — admin only
            if (isAdmin && (expiringToday.isNotEmpty() || expired.isNotEmpty())) {
                item {
                    AlertBanner(
                        expiringToday = expiringToday,
                        expired = expired,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }

            // Stats Row
            item {
                StatsRow(
                    allStudents = allStudents,
                    repository = repository,
                    isAdmin = isAdmin,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            // Hall Slides
            item {
                HallSlidesSection(
                    allStudents = allStudents,
                    repository = repository,
                    isAdmin = isAdmin,
                    onHallClick = onHallClick
                )
            }

            // Expiring Today — admin only
            if (isAdmin && expiringToday.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.NotificationsActive, null, tint = StatusOrange, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Expiring Today", style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold, color = NavyBlue)
                    }
                }
                items(expiringToday) { student ->
                    ExpiringStudentCard(student, repository, false,
                        Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                }
            }

            // Expired — admin only
            if (isAdmin && expired.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Warning, null, tint = StatusRed, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Expired Memberships", style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold, color = NavyBlue)
                    }
                }
                items(expired) { student ->
                    ExpiringStudentCard(student, repository, true,
                        Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                }
            }
        }
    }
}

// ─────────────────────────────────────────
// HEADER BANNER
// ─────────────────────────────────────────
@Composable
fun HeaderWelcomeBanner(isAdmin: Boolean) {
    val sdf = SimpleDateFormat("EEEE, dd MMMM", Locale.getDefault())
    val currentDate = sdf.format(Date())

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(NavyBlue, Color(0xFF1E3A68))
                )
            )
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isAdmin) "Welcome back, Admin 👋" else "Find Your Perfect Study Seat ✨",
                    color = White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CalendarToday, null, tint = GoldLight, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = currentDate,
                    color = White.copy(alpha = 0.8f),
                    fontSize = 12.sp
                )
            }
        }
    }
}

// ─────────────────────────────────────────
// HALL SLIDES SECTION
// ─────────────────────────────────────────
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HallSlidesSection(
    allStudents: List<Student>,
    repository: FirestoreRepository,
    isAdmin: Boolean,
    onHallClick: (Int) -> Unit
) {
    val halls = HallConfig.halls
    val pagerState = rememberPagerState(pageCount = { halls.size })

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
                Text("Study Halls", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = NavyBlue)
            }
            Text("Swipe to explore ➔", style = MaterialTheme.typography.labelSmall, color = MediumGray, fontWeight = FontWeight.SemiBold)
        }

        Spacer(Modifier.height(8.dp))

        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 14.dp
        ) { page ->
            val hall = halls[page]
            val hallStudents = allStudents.filter { it.hallId == hall.id }
            val occupiedCount = hallStudents.size
            val availableCount = hall.totalSeats - occupiedCount

            HallSlideCard(
                hall = hall,
                occupiedCount = occupiedCount,
                availableCount = availableCount,
                onClick = { onHallClick(hall.id) }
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
// HALL SLIDE CARD (LUXURY GLASS DESIGN)
// ─────────────────────────────────────────
@Composable
fun HallSlideCard(
    hall: HallInfo,
    occupiedCount: Int,
    availableCount: Int,
    onClick: () -> Unit
) {
    val occupancyRate = if (hall.totalSeats > 0) occupiedCount.toFloat() / hall.totalSeats else 0f
    val isAC = hall.hasAC

    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .shadow(10.dp, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = NavyBlue),
        border = BorderStroke(1.dp, Color(0xFF2A4365))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Gradient Overlay
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            listOf(Color(0xFF1E3A8A).copy(alpha = 0.6f), Color.Transparent),
                            radius = 700f
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Header Row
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

                    // Price Badge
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

                // Center Seat Metric Counters
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            occupiedCount.toString(),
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
                        Text(
                            availableCount.toString(),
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

                // Progress Bar & Action CTA
                Column {
                    LinearProgressIndicator(
                        progress = { occupancyRate },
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
// STATS ROW (3D GRADIENT CARDS)
// ─────────────────────────────────────────
@Composable
fun StatsRow(
    allStudents: List<Student>,
    repository: FirestoreRepository,
    isAdmin: Boolean,
    modifier: Modifier = Modifier
) {
    val totalSeats = HallConfig.totalSeats
    val occupied = allStudents.size
    val available = totalSeats - occupied
    val activeCount = allStudents.count { repository.getStudentStatus(it) == StudentStatus.ACTIVE }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ModernStatCard(
            label = "Total Capacity",
            value = totalSeats.toString(),
            icon = Icons.Default.Chair,
            accentColor = NavyBlue,
            bgColor = Color(0xFFEEF2F6),
            modifier = Modifier.weight(1f)
        )
        ModernStatCard(
            label = "Available",
            value = available.toString(),
            icon = Icons.Default.EventSeat,
            accentColor = StatusGreen,
            bgColor = StatusGreenLight,
            modifier = Modifier.weight(1f)
        )
        if (isAdmin) {
            ModernStatCard(
                label = "Active Paid",
                value = activeCount.toString(),
                icon = Icons.Default.CheckCircle,
                accentColor = StatusBlue,
                bgColor = StatusBlueLight,
                modifier = Modifier.weight(1f)
            )
        } else {
            ModernStatCard(
                label = "Occupied",
                value = occupied.toString(),
                icon = Icons.Default.Person,
                accentColor = NavyBlue,
                bgColor = Color(0xFFF1F5F9),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun ModernStatCard(
    label: String,
    value: String,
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
            modifier = Modifier.padding(12.dp),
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
            Text(value, fontSize = 20.sp, color = DarkGray, fontWeight = FontWeight.ExtraBold)
            Text(label, fontSize = 10.sp, color = MediumGray, fontWeight = FontWeight.Bold)
        }
    }
}

// ─────────────────────────────────────────
// ALERT BANNER (ADMIN ONLY)
// ─────────────────────────────────────────
@Composable
fun AlertBanner(
    expiringToday: List<Student>,
    expired: List<Student>,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = StatusRedLight),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, StatusRed.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(StatusRed.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Warning, null, tint = StatusRed, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                if (expired.isNotEmpty()) {
                    Text(
                        "${expired.size} student(s) have EXPIRED fees!",
                        fontWeight = FontWeight.ExtraBold, color = StatusRedDark, fontSize = 13.sp
                    )
                }
                if (expiringToday.isNotEmpty()) {
                    Text(
                        "${expiringToday.size} student(s) membership expires TODAY!",
                        fontWeight = FontWeight.Bold, color = StatusOrange, fontSize = 12.sp
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────
// EXPIRING / EXPIRED STUDENT CARD
// ─────────────────────────────────────────
@Composable
fun ExpiringStudentCard(
    student: Student,
    repository: FirestoreRepository,
    isExpired: Boolean,
    modifier: Modifier = Modifier
) {
    val days = repository.getDaysRemaining(student)
    val hall = HallConfig.getHall(student.hallId)
    val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    val expiryDateStr = sdf.format(Date(repository.getExpiryDateMillis(student)))

    Card(
        modifier = modifier.fillMaxWidth().shadow(2.dp, RoundedCornerShape(12.dp)),
        colors = CardDefaults.cardColors(containerColor = White),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (isExpired) StatusRedLight else StatusOrangeLight)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isExpired) StatusRedLight else StatusOrangeLight),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    String.format("%02d", student.seatNumber),
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isExpired) StatusRed else StatusOrange,
                    fontSize = 16.sp
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(student.name, fontWeight = FontWeight.Bold, color = DarkGray, fontSize = 14.sp)
                Text("${hall.name} • Seat ${student.seatNumber} • $expiryDateStr", color = MediumGray, fontSize = 12.sp)
            }

            Column(horizontalAlignment = Alignment.End) {
                Surface(
                    color = if (isExpired) StatusRedLight else StatusOrangeLight,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        if (isExpired) "Expired ${Math.abs(days)}d ago" else "Expires Today",
                        color = if (isExpired) StatusRed else StatusOrange,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

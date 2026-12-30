package com.example.swarajlibrary.ui.revenue

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.swarajlibrary.data.*
import com.example.swarajlibrary.theme.*
import com.example.swarajlibrary.ui.animations.*
import com.example.swarajlibrary.ui.common.rememberCurrentDayMidnight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RevenueScreen(
    repository: FirestoreRepository,
    onBack: () -> Unit
) {
    val allStudents by repository.getAllStudents().collectAsState(initial = emptyList())
    val paymentHistory by repository.getPaymentRecordsFlow().collectAsState(initial = emptyList())
    val todayMidnight = rememberCurrentDayMidnight()

    val summary = remember(allStudents, todayMidnight) {
        var expected = 0
        var collected = 0
        var due = 0
        var dueCount = 0
        var cash = 0
        var upi = 0
        val byHall = mutableMapOf<Int, MutableList<Student>>()

        for (s in allStudents) {
            expected += s.feeAmount
            val days = ReminderEngine.getDaysRemaining(s, todayMidnight = todayMidnight)
            if (s.feeStatus == "PAID" && days >= 0) {
                collected += s.feeAmount
            }
            if (s.feeStatus == "PENDING" || days < 0) {
                due += s.feeAmount
                dueCount++
            }
            if (s.paymentMode.equals("Cash", ignoreCase = true)) cash++
            else if (s.paymentMode.equals("UPI", ignoreCase = true)) upi++
            byHall.getOrPut(s.hallId) { mutableListOf() }.add(s)
        }
        RevenueSummary(expected, collected, due, dueCount, cash, upi, byHall)
    }
    val expectedMonthlyTotal = summary.expectedMonthlyTotal
    val collectedActive = summary.collectedActive
    val dueAmountTotal = summary.dueAmountTotal
    val pendingOrExpiredCount = summary.pendingOrExpiredCount
    val cashCount = summary.cashCount
    val upiCount = summary.upiCount
    val studentsByHall = summary.studentsByHall

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Revenue & Fee Collections", color = White, fontWeight = FontWeight.ExtraBold)
                        Text("Live Hall Analytics & Receipts", color = GoldLight, fontSize = 11.sp)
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(OffWhite)
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ── Hero Revenue Card ──
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredEntrance(index = 0, delayStepMs = 50)
                        .shadow(8.dp, RoundedCornerShape(20.dp)),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = NavyBlue)
                ) {
                    Column(
                        modifier = Modifier
                            .background(Brush.linearGradient(listOf(NavyBlueDark, NavyBlue, Sapphire)))
                            .goldShimmerSweep(shimmerColor = GoldLight, alpha = 0.12f, durationMs = 3600)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Expected Monthly Billing", color = White.copy(alpha = 0.75f), fontSize = 12.sp)
                                AnimatedCounterText(
                                    targetValue = expectedMonthlyTotal,
                                    prefix = "₹",
                                    color = Gold,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 28.sp
                                )
                            }
                            Surface(color = Gold.copy(alpha = 0.2f), shape = RoundedCornerShape(10.dp)) {
                                Text(
                                    "${allStudents.size} / ${HallConfig.totalSeats} Seats",
                                    color = GoldLight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = White.copy(alpha = 0.15f))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("Paid & Active", color = White.copy(alpha = 0.7f), fontSize = 11.sp)
                                AnimatedCounterText(
                                    targetValue = collectedActive,
                                    prefix = "₹",
                                    color = Color(0xFF4ADE80),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Pending / Overdue ($pendingOrExpiredCount)", color = White.copy(alpha = 0.7f), fontSize = 11.sp)
                                AnimatedCounterText(
                                    targetValue = dueAmountTotal,
                                    prefix = "₹",
                                    color = Color(0xFFFCA5A5),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(color = White.copy(alpha = 0.1f), shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    "💵 Cash: $cashCount",
                                    color = White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Surface(color = White.copy(alpha = 0.1f), shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    "📱 UPI: $upiCount",
                                    color = White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // ── Hall-by-Hall Breakdown ──
            item {
                Text(
                    "Hall-by-Hall Breakdown",
                    fontWeight = FontWeight.ExtraBold,
                    color = NavyBlue,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            itemsIndexed(HallConfig.halls, key = { _, hall -> hall.id }) { idx, hall ->
                val hallStudents = studentsByHall[hall.id].orEmpty()
                val hallRev = remember(hallStudents) { hallStudents.sumOf { it.feeAmount } }
                val hallPotential = hall.totalSeats * hall.monthlyFee
                val ratio = if (hall.totalSeats > 0) hallStudents.size.toFloat() / hall.totalSeats else 0f
                val animatedRatio by animateFloatAsState(
                    targetValue = ratio,
                    animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
                    label = "hall_rev_progress"
                )

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredEntrance(index = idx + 1, delayStepMs = 60),
                    colors = CardDefaults.cardColors(containerColor = White),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, LightGray)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(hall.name, fontWeight = FontWeight.ExtraBold, color = NavyBlue, fontSize = 15.sp)
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    color = if (hall.hasAC) StatusBlueLight else SlateLight,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        if (hall.hasAC) "AC" else "Non-AC",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (hall.hasAC) StatusBlue else MediumGray,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                "₹$hallRev / ₹$hallPotential",
                                fontWeight = FontWeight.Bold,
                                color = GoldDark,
                                fontSize = 13.sp
                            )
                        }

                        LinearProgressIndicator(
                            progress = { animatedRatio },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = if (hall.hasAC) NavyBlue else Gold,
                            trackColor = SlateLight
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${hallStudents.size}/${hall.totalSeats} seats filled", fontSize = 11.sp, color = MediumGray)
                            Text("${(ratio * 100).toInt()}% capacity", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NavyBlue)
                        }
                    }
                }
            }

            // ── Recent Payments & Renewals Log ──
            item {
                Text(
                    "Recent Payments & Renewals (${paymentHistory.size})",
                    fontWeight = FontWeight.ExtraBold,
                    color = NavyBlue,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            if (paymentHistory.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = White),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, LightGray)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ReceiptLong, null, tint = LightGray, modifier = Modifier.size(44.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("No payment logs recorded yet", color = MediumGray, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Payments are automatically logged whenever you admit a student or renew a membership.",
                                color = MediumGray, fontSize = 11.sp
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(paymentHistory, key = { _, it -> it.id }) { _, record ->
                    PaymentHistoryCard(record = record)
                }
            }
        }
    }
}

private data class RevenueSummary(
    val expectedMonthlyTotal: Int,
    val collectedActive: Int,
    val dueAmountTotal: Int,
    val pendingOrExpiredCount: Int,
    val cashCount: Int,
    val upiCount: Int,
    val studentsByHall: Map<Int, List<Student>>
)

@Composable
private fun PaymentHistoryCard(record: PaymentRecord, modifier: Modifier = Modifier) {
    val sdf = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val hall = remember(record.hallId) { HallConfig.getHall(record.hallId) }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = White),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, LightGray)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(StatusGreenLight),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.CurrencyRupee, null, tint = StatusGreenDark, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(record.studentName, fontWeight = FontWeight.Bold, color = DarkGray, fontSize = 14.sp)
                Text(
                    "${hall.name} • Seat ${String.format("%02d", record.seatNumber)} • ${record.paymentMode}",
                    color = MediumGray, fontSize = 11.sp
                )
                Text(
                    "Paid: ${sdf.format(Date(record.paidDate))} • Valid till ${sdf.format(Date(record.validUntilDate))}",
                    color = MediumGray, fontSize = 10.sp
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("+₹${record.amount}", fontWeight = FontWeight.ExtraBold, color = StatusGreenDark, fontSize = 15.sp)
                Surface(color = SlateLight, shape = RoundedCornerShape(4.dp)) {
                    Text(
                        record.type,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyBlue,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

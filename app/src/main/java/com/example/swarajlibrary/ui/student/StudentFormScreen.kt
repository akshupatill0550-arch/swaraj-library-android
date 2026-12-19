package com.example.swarajlibrary.ui.student

import android.app.DatePickerDialog
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.swarajlibrary.data.*
import com.example.swarajlibrary.theme.*
import com.example.swarajlibrary.ui.animations.*
import com.example.swarajlibrary.ui.common.ContactActions
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentFormScreen(
    hallId: Int,
    seatNumber: Int,
    studentId: String?,
    repository: FirestoreRepository,
    onBack: () -> Unit,
    onSaved: (Int) -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val settings by repository.getLibrarySettingsFlow().collectAsState(initial = LibrarySettings())

    var existingStudent by remember { mutableStateOf<Student?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var isVacating by remember { mutableStateOf(false) }
    var showRenewDialog by remember { mutableStateOf(false) }

    // Form fields
    var selectedHallId by remember { mutableIntStateOf(hallId) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var examGoal by remember { mutableStateOf("") }
    var seatNum by remember { mutableStateOf(seatNumber.toString()) }
    var shift by remember { mutableStateOf("Full Day") }
    var paymentMode by remember { mutableStateOf("Cash") }
    var feeStatus by remember { mutableStateOf("PAID") }
    var nameError by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf("") }

    // Editable dates
    var admissionDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var feeLastPaidMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val hall = HallConfig.getHall(selectedHallId)
    val sdf = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    fun showDatePicker(initialMillis: Long, onDateSelected: (Long) -> Unit) {
        val cal = Calendar.getInstance().apply { timeInMillis = initialMillis }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                val selected = Calendar.getInstance().apply {
                    set(year, month, day, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                onDateSelected(selected.timeInMillis)
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    LaunchedEffect(studentId) {
        if (studentId != null) {
            existingStudent = repository.getStudentById(studentId)
            existingStudent?.let { s ->
                selectedHallId = s.hallId
                name = s.name
                phone = s.phone
                notes = s.notes
                examGoal = s.examGoal
                seatNum = s.seatNumber.toString()
                admissionDateMillis = s.admissionDate
                feeLastPaidMillis = s.feeLastPaidDate
                feeStatus = s.feeStatus
                shift = s.shift
                paymentMode = s.paymentMode
            }
        }
        isLoading = false
    }

    val isEdit = existingStudent != null
    val currentStudentPreview = (existingStudent ?: Student(
        name = name, phone = phone, hallId = selectedHallId,
        seatNumber = seatNum.toIntOrNull() ?: seatNumber,
        admissionDate = admissionDateMillis, feeLastPaidDate = feeLastPaidMillis,
        feeAmount = hall.monthlyFee, feeStatus = feeStatus,
        shift = shift, paymentMode = paymentMode, examGoal = examGoal
    ))
    val daysRemaining = repository.getDaysRemaining(currentStudentPreview)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (isEdit) "Edit Student" else "Add Student — Seat ${String.format("%02d", seatNumber)}",
                        color = White, fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = White)
                    }
                },
                actions = {
                    if (isEdit) {
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = White)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = NavyBlue)
            )
        }
    ) { padding ->

        if (isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = NavyBlue)
            }
            return@Scaffold
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(OffWhite)
                .padding(padding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ── Hall Info Card ──
            Card(
                colors = CardDefaults.cardColors(containerColor = NavyBlue),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(hall.name, color = White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(
                            "Seat No. ${String.format("%02d", seatNum.toIntOrNull() ?: seatNumber)} • ${hall.seatType} • ${if (hall.hasAC) "AC" else "Non-AC"}",
                            color = White.copy(alpha = 0.8f), fontSize = 12.sp
                        )
                    }
                    Text("₹${hall.monthlyFee}/month", color = Gold, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }

            // ── Membership Status & Quick Tools (edit mode only) ──
            if (isEdit && existingStudent != null) {
                val expiryMillis = repository.getExpiryDateMillis(existingStudent!!)
                val expiryDateStr = sdf.format(Date(expiryMillis))
                val statusBg = when {
                    daysRemaining < 0 -> StatusRedLight
                    daysRemaining <= 2 -> StatusOrangeLight
                    else -> StatusGreenLight
                }
                val statusColor = when {
                    daysRemaining < 0 -> StatusRed
                    daysRemaining <= 2 -> StatusOrange
                    else -> StatusGreen
                }
                val statusText = when {
                    daysRemaining < 0 -> "❌ Expired ${Math.abs(daysRemaining)} day(s) ago"
                    daysRemaining == 0 -> "🔔 Expires TODAY — renew now!"
                    daysRemaining <= 2 -> "⚠️ $daysRemaining day(s) remaining — expires $expiryDateStr"
                    else -> "✅ $daysRemaining days remaining — expires $expiryDateStr"
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = statusBg),
                    shape = RoundedCornerShape(12.dp),
                    elevation = CardDefaults.cardElevation(2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(statusText, color = statusColor, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(
                            "📅 Fee paid on: ${sdf.format(Date(existingStudent!!.feeLastPaidDate))}   •   Expires: $expiryDateStr",
                            color = statusColor.copy(alpha = 0.85f),
                            fontSize = 12.sp
                        )
                    }
                }

                // Dedicated Renew Button
                Button(
                    onClick = { showRenewDialog = true },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Gold),
                    shape = RoundedCornerShape(12.dp),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp)
                ) {
                    Icon(Icons.Default.Refresh, null, tint = NavyBlueDark, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Renew Membership (₹${hall.monthlyFee})",
                        color = NavyBlueDark,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp
                    )
                }

                // Communication & Receipt Quick Actions Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = White),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, LightGray)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Contact, Reminders & Receipt", fontWeight = FontWeight.Bold, color = NavyBlue, fontSize = 14.sp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Call Student Directly
                            FilledTonalButton(
                                onClick = { ContactActions.dialPhone(context, phone) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.filledTonalButtonColors(containerColor = StatusBlueLight),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Default.Call, null, tint = StatusBlue, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Call Student", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = StatusBlue, maxLines = 1)
                            }

                            // WhatsApp Fee Reminder
                            FilledTonalButton(
                                onClick = {
                                    val msg = ReminderEngine.buildWhatsAppFeeReminderText(
                                        student = existingStudent!!.copy(
                                            name = name.trim().ifBlank { existingStudent!!.name },
                                            hallId = selectedHallId,
                                            seatNumber = seatNum.toIntOrNull() ?: seatNumber,
                                            feeAmount = hall.monthlyFee,
                                            feeLastPaidDate = feeLastPaidMillis,
                                            feeStatus = feeStatus,
                                            shift = shift
                                        ),
                                        libraryName = settings.libraryName,
                                        upiId = settings.upiId
                                    )
                                    ContactActions.openWhatsApp(context, phone, msg)
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.filledTonalButtonColors(containerColor = StatusGreenLight),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Chat, null, tint = StatusGreenDark, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("WhatsApp", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = StatusGreenDark, maxLines = 1)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // App Reminder Notice
                            FilledTonalButton(
                                onClick = {
                                    scope.launch {
                                        try {
                                            val target = existingStudent!!.copy(
                                                name = name.trim().ifBlank { existingStudent!!.name },
                                                phone = phone.trim(),
                                                hallId = selectedHallId,
                                                seatNumber = seatNum.toIntOrNull() ?: seatNumber,
                                                feeAmount = hall.monthlyFee
                                            )
                                            val expiry = sdf.format(Date(repository.getExpiryDateMillis(target)))
                                            repository.sendNotification(
                                                LibraryNotification(
                                                    title = "Fee & Membership Reminder",
                                                    message = "Dear ${target.name}, your monthly fee of ₹${hall.monthlyFee} for ${hall.name}, Seat ${String.format("%02d", target.seatNumber)} (due $expiry) is ready for renewal. — ${settings.libraryName}",
                                                    type = LibraryNotification.TYPE_FEE_DUE,
                                                    targetRole = LibraryNotification.ROLE_STUDENT,
                                                    targetStudentId = target.id,
                                                    targetStudentName = target.name,
                                                    targetPhone = target.phone,
                                                    hallId = hall.id,
                                                    seatNumber = target.seatNumber,
                                                    feeAmount = hall.monthlyFee
                                                )
                                            )
                                            Toast.makeText(context, "App reminder sent to ${target.name}!", Toast.LENGTH_SHORT).show()
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "Error: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFFEEF2FF)),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Default.NotificationsActive, null, tint = NavyBlue, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("App Alert", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = NavyBlue, maxLines = 1)
                            }

                            // Share Fee Receipt
                            FilledTonalButton(
                                onClick = {
                                    val receipt = ReminderEngine.buildFeeReceiptText(
                                        student = existingStudent!!.copy(
                                            name = name.trim().ifBlank { existingStudent!!.name },
                                            hallId = selectedHallId,
                                            seatNumber = seatNum.toIntOrNull() ?: seatNumber,
                                            feeAmount = hall.monthlyFee,
                                            feeLastPaidDate = feeLastPaidMillis,
                                            feeStatus = feeStatus,
                                            shift = shift,
                                            paymentMode = paymentMode
                                        ),
                                        libraryName = settings.libraryName
                                    )
                                    ContactActions.shareText(context, "Fee Receipt - ${name.trim()}", receipt)
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFFFEF3C7)),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Default.Receipt, null, tint = GoldDark, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Fee Receipt", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = GoldDark, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // ── Student Details ──
            Card(
                colors = CardDefaults.cardColors(containerColor = White),
                shape = RoundedCornerShape(12.dp),
                elevation = CardDefaults.cardElevation(2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Student Details", fontWeight = FontWeight.Bold, color = NavyBlue, fontSize = 15.sp)

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; nameError = false; saveError = "" },
                        label = { Text("Student Name *") },
                        isError = nameError,
                        supportingText = if (nameError) {{ Text("Name is required") }} else null,
                        leadingIcon = { Icon(Icons.Default.Person, null, tint = NavyBlue) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NavyBlue, focusedLabelColor = NavyBlue)
                    )

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { if (it.length <= 16) phone = it },
                        label = { Text("Phone Number (for Call, WhatsApp & Seat Link)") },
                        leadingIcon = { Icon(Icons.Default.Phone, null, tint = NavyBlue) },
                        trailingIcon = {
                            if (phone.count { it.isDigit() } >= 10) {
                                IconButton(onClick = { ContactActions.dialPhone(context, phone) }) {
                                    Icon(Icons.Default.Call, contentDescription = "Call student", tint = StatusBlue)
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NavyBlue, focusedLabelColor = NavyBlue)
                    )

                    if (isEdit) {
                        Text("Hall Transfer & Seat", fontWeight = FontWeight.SemiBold, color = NavyBlue, fontSize = 13.sp)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(HallConfig.halls) { h ->
                                FilterChip(
                                    selected = selectedHallId == h.id,
                                    onClick = { selectedHallId = h.id; saveError = "" },
                                    label = { Text("${h.name} (₹${h.monthlyFee})", fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = NavyBlue,
                                        selectedLabelColor = White
                                    )
                                )
                            }
                        }

                        OutlinedTextField(
                            value = seatNum,
                            onValueChange = { seatNum = it; saveError = "" },
                            label = { Text("Seat Number (1–${hall.totalSeats})") },
                            leadingIcon = { Icon(Icons.Default.Chair, null, tint = NavyBlue) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NavyBlue, focusedLabelColor = NavyBlue)
                        )
                    }

                    // Shift Selector
                    Text("Study Shift", fontWeight = FontWeight.SemiBold, color = NavyBlue, fontSize = 13.sp)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("Full Day", "Morning", "Afternoon", "Evening", "Night")) { shiftOption ->
                            FilterChip(
                                selected = shift == shiftOption,
                                onClick = { shift = shiftOption },
                                label = { Text(shiftOption, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NavyBlue,
                                    selectedLabelColor = White
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = examGoal,
                        onValueChange = { examGoal = it },
                        label = { Text("Exam / Course Prep (optional, e.g. MPSC, NEET, Banking)") },
                        leadingIcon = { Icon(Icons.Default.School, null, tint = NavyBlue) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NavyBlue, focusedLabelColor = NavyBlue)
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes (optional)") },
                        leadingIcon = { Icon(Icons.Default.Edit, null, tint = NavyBlue) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2, maxLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NavyBlue, focusedLabelColor = NavyBlue)
                    )

                    // Payment Mode
                    Text("Payment Mode", fontWeight = FontWeight.SemiBold, color = NavyBlue, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Cash", "UPI", "Card").forEach { mode ->
                            FilterChip(
                                selected = paymentMode == mode,
                                onClick = { paymentMode = mode },
                                label = { Text(mode, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Gold,
                                    selectedLabelColor = NavyBlueDark
                                )
                            )
                        }
                    }

                    // Fee Payment Status Toggle
                    val paidBg by animateColorAsState(
                        if (feeStatus == "PAID") StatusGreen else Color(0xFFE8E8E8),
                        animationSpec = tween(260),
                        label = "paid_bg"
                    )
                    val paidFg by animateColorAsState(
                        if (feeStatus == "PAID") White else DarkGray,
                        animationSpec = tween(220),
                        label = "paid_fg"
                    )
                    val pendBg by animateColorAsState(
                        if (feeStatus == "PENDING") SeatPending else Color(0xFFE8E8E8),
                        animationSpec = tween(260),
                        label = "pend_bg"
                    )
                    val pendFg by animateColorAsState(
                        if (feeStatus == "PENDING") White else DarkGray,
                        animationSpec = tween(220),
                        label = "pend_fg"
                    )
                    Text("Fee Status", fontWeight = FontWeight.SemiBold, color = NavyBlue, fontSize = 13.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { feeStatus = "PAID" },
                            modifier = Modifier.weight(1f).height(46.dp).bouncyPressScale(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = paidBg,
                                contentColor = paidFg
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PAID", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        Button(
                            onClick = { feeStatus = "PENDING" },
                            modifier = Modifier.weight(1f).height(46.dp).bouncyPressScale(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = pendBg,
                                contentColor = pendFg
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.Warning, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PENDING", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }

            // ── Editable Dates Card ──
            Card(
                colors = CardDefaults.cardColors(containerColor = White),
                shape = RoundedCornerShape(12.dp),
                elevation = CardDefaults.cardElevation(2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.CalendarMonth, null, tint = Gold, modifier = Modifier.size(20.dp))
                        Text("Dates", fontWeight = FontWeight.Bold, color = NavyBlue, fontSize = 15.sp)
                        Spacer(Modifier.weight(1f))
                        Surface(color = StatusOrangeLight, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                "Tap to change",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                fontSize = 10.sp, color = StatusOrange
                            )
                        }
                    }

                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth().clickable {
                            showDatePicker(admissionDateMillis) { admissionDateMillis = it }
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = CardDefaults.outlinedCardBorder()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Admission Date", fontSize = 11.sp, color = MediumGray)
                                Text(sdf.format(Date(admissionDateMillis)), fontWeight = FontWeight.SemiBold, color = DarkGray, fontSize = 15.sp)
                            }
                            Icon(Icons.Default.EditCalendar, null, tint = NavyBlue)
                        }
                    }

                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth().clickable {
                            showDatePicker(feeLastPaidMillis) { feeLastPaidMillis = it }
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = CardDefaults.outlinedCardBorder()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Fee Paid Date (30-day timer starts here)", fontSize = 11.sp, color = MediumGray)
                                Text(sdf.format(Date(feeLastPaidMillis)), fontWeight = FontWeight.SemiBold, color = DarkGray, fontSize = 15.sp)
                                val previewExpiry = ReminderEngine.toMidnight(feeLastPaidMillis) + 30L * 24 * 60 * 60 * 1000
                                val todayMidnight = ReminderEngine.toMidnight(System.currentTimeMillis())
                                val previewDays = ((previewExpiry - todayMidnight) / (24L * 60 * 60 * 1000)).toInt()
                                val previewExpiryStr = sdf.format(Date(previewExpiry))
                                Text(
                                    when {
                                        previewDays < 0 -> "❌ Expired ${Math.abs(previewDays)} days ago"
                                        previewDays == 0 -> "🔔 Expires TODAY"
                                        else -> "⏰ Expires in $previewDays days ($previewExpiryStr)"
                                    },
                                    fontSize = 11.sp,
                                    color = when {
                                        previewDays <= 0 -> StatusRed
                                        previewDays <= 5 -> StatusOrange
                                        else -> StatusGreen
                                    }
                                )
                            }
                            Icon(Icons.Default.EditCalendar, null, tint = Gold)
                        }
                    }

                    Text("Quick set Last Paid date to:", fontSize = 11.sp, color = MediumGray)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickDateBtn("Today (30d)", 0, Modifier.weight(1f)) { feeLastPaidMillis = it }
                        QuickDateBtn("10d ago (20d left)", -10, Modifier.weight(1f)) { feeLastPaidMillis = it }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickDateBtn("28d ago (2d left)", -28, Modifier.weight(1f)) { feeLastPaidMillis = it }
                        QuickDateBtn("30d ago (Today)", -30, Modifier.weight(1f)) { feeLastPaidMillis = it }
                    }
                }
            }

            AnimatedVisibility(
                visible = saveError.isNotBlank(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = StatusRedLight),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        saveError,
                        color = StatusRedDark,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // ── Save Button ──
            Button(
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth().height(52.dp).bouncyPressScale(enabled = !isSaving),
                onClick = {
                    if (name.isBlank()) { nameError = true; return@Button }
                    scope.launch {
                        isSaving = true
                        saveError = ""
                        try {
                            val parsedSeat = seatNum.trim().toIntOrNull()
                            if (parsedSeat == null || parsedSeat !in 1..hall.totalSeats) {
                                saveError = "Enter a valid seat number between 1 and ${hall.totalSeats} for ${hall.name}."
                                isSaving = false
                                return@launch
                            }
                            val newSeatNum = parsedSeat
                            val occupant = repository.findStudentAtSeat(selectedHallId, newSeatNum)
                            if (occupant != null && occupant.id != existingStudent?.id) {
                                saveError = "Seat ${String.format("%02d", newSeatNum)} in ${hall.name} is already occupied by ${occupant.name}!"
                                isSaving = false
                                return@launch
                            }

                            if (isEdit && existingStudent != null) {
                                repository.updateStudent(
                                    existingStudent!!.copy(
                                        name = name.trim(),
                                        phone = phone.trim(),
                                        hallId = selectedHallId,
                                        seatNumber = newSeatNum,
                                        notes = notes.trim(),
                                        examGoal = examGoal.trim(),
                                        shift = shift,
                                        paymentMode = paymentMode,
                                        feeAmount = hall.monthlyFee,
                                        admissionDate = admissionDateMillis,
                                        feeLastPaidDate = feeLastPaidMillis,
                                        feeStatus = feeStatus
                                    )
                                )
                            } else {
                                repository.addStudent(
                                    Student(
                                        name = name.trim(),
                                        phone = phone.trim(),
                                        hallId = selectedHallId,
                                        seatNumber = newSeatNum,
                                        admissionDate = admissionDateMillis,
                                        feeLastPaidDate = feeLastPaidMillis,
                                        notes = notes.trim(),
                                        examGoal = examGoal.trim(),
                                        shift = shift,
                                        paymentMode = paymentMode,
                                        feeAmount = hall.monthlyFee,
                                        feeStatus = feeStatus
                                    )
                                )
                            }
                            onSaved(selectedHallId)
                        } catch (e: Exception) {
                            saveError = "Save failed: ${e.localizedMessage ?: "Check Firestore permissions & internet"}"
                        } finally {
                            isSaving = false
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NavyBlue),
                shape = RoundedCornerShape(10.dp)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(color = White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.Save, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isEdit) "Save Changes" else "Add Student", fontSize = 16.sp)
                }
            }

            if (isEdit) {
                OutlinedButton(
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusRed),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.PersonRemove, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Vacate Seat / Remove Student", fontSize = 14.sp)
                }
            }

            Spacer(Modifier.height(16.dp))
        }
        }
    }

    if (showDeleteDialog) {
        val currentSeatNum = seatNum.trim().toIntOrNull()?.takeIf { it in 1..hall.totalSeats } ?: seatNumber
        AlertDialog(
            onDismissRequest = { if (!isVacating) showDeleteDialog = false },
            icon = { Icon(Icons.Default.Warning, null, tint = StatusRed) },
            title = { Text("Vacate Seat Permanently?") },
            text = {
                Text(
                    "This will permanently vacate Seat ${String.format("%02d", currentSeatNum)} in ${hall.name}, sync it as empty on Admin & Student panels, and notify all students & admin that this seat is available."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isVacating,
                    onClick = {
                        if (isVacating) return@TextButton
                        scope.launch {
                            isVacating = true
                            try {
                                existingStudent?.let {
                                    repository.vacateStudentSeat(
                                        student = it.copy(
                                            name = name.trim().ifBlank { it.name },
                                            hallId = selectedHallId,
                                            seatNumber = currentSeatNum
                                        ),
                                        libraryName = settings.libraryName
                                    )
                                }
                                showDeleteDialog = false
                                Toast.makeText(
                                    context,
                                    "Seat ${String.format("%02d", currentSeatNum)} vacated! Students & Admin notified.",
                                    Toast.LENGTH_LONG
                                ).show()
                                onBack()
                            } catch (e: Exception) {
                                isVacating = false
                                Toast.makeText(context, "Vacate failed: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                ) { Text(if (isVacating) "Vacating..." else "Vacate & Notify", color = StatusRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(enabled = !isVacating, onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showRenewDialog) {
        AlertDialog(
            onDismissRequest = { showRenewDialog = false },
            icon = { Icon(Icons.Default.Refresh, null, tint = Gold) },
            title = { Text("Renew Membership") },
            text = {
                Text("Renew $name's membership for ₹${hall.monthlyFee} ($paymentMode)? This marks fees PAID, logs the payment, and resets the 30-day timer from today.")
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        try {
                            val now = System.currentTimeMillis()
                            existingStudent?.let {
                                repository.renewStudentMembership(
                                    student = it.copy(
                                        name = name.trim().ifBlank { it.name },
                                        phone = phone.trim(),
                                        hallId = selectedHallId,
                                        seatNumber = seatNum.toIntOrNull() ?: seatNumber
                                    ),
                                    amount = hall.monthlyFee,
                                    paymentMode = paymentMode,
                                    paidDate = now
                                )
                            }
                            feeLastPaidMillis = now
                            feeStatus = "PAID"
                            showRenewDialog = false
                            Toast.makeText(context, "Membership renewed for 30 days!", Toast.LENGTH_SHORT).show()
                        } catch (e: Exception) {
                            Toast.makeText(context, "Renew failed: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                        }
                    }
                }) { Text("Renew Now", color = GoldDark, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showRenewDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun QuickDateBtn(
    label: String,
    dayOffset: Int,
    modifier: Modifier = Modifier,
    onPicked: (Long) -> Unit
) {
    OutlinedButton(
        onClick = {
            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, dayOffset)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            onPicked(cal.timeInMillis)
        },
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

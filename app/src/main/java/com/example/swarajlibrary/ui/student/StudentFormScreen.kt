package com.example.swarajlibrary.ui.student

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import com.example.swarajlibrary.data.HallConfig
import com.example.swarajlibrary.data.Student
import com.example.swarajlibrary.data.FirestoreRepository
import com.example.swarajlibrary.theme.*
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
    onSaved: () -> Unit
) {
    val hall = HallConfig.getHall(hallId)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var existingStudent by remember { mutableStateOf<Student?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showRenewDialog by remember { mutableStateOf(false) }
    var testNotifSent by remember { mutableStateOf(false) }

    // Form fields
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var seatNum by remember { mutableStateOf(seatNumber.toString()) }
    var nameError by remember { mutableStateOf(false) }

    // Editable dates
    var admissionDateMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var feeLastPaidMillis by remember { mutableStateOf(System.currentTimeMillis()) }

    val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    // Date picker helpers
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

    // Fee status toggle
    var feeStatus by remember { mutableStateOf("PAID") }

    LaunchedEffect(studentId) {
        if (studentId != null) {
            existingStudent = repository.getStudentById(studentId)
            existingStudent?.let { s ->
                name = s.name
                phone = s.phone
                notes = s.notes
                seatNum = s.seatNumber.toString()
                admissionDateMillis = s.admissionDate
                feeLastPaidMillis = s.feeLastPaidDate
                feeStatus = s.feeStatus
            }
        }
        isLoading = false
    }

    val isEdit = existingStudent != null
    val daysRemaining = repository.getDaysRemaining(
        existingStudent ?: Student(
            name = "", phone = "", hallId = hallId, seatNumber = seatNumber,
            admissionDate = admissionDateMillis, feeLastPaidDate = feeLastPaidMillis, feeAmount = hall.monthlyFee
        )
    )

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
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = White)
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

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(OffWhite)
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            // ── Hall Info Card ──
            Card(
                colors = CardDefaults.cardColors(containerColor = NavyBlue),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(hall.name, color = White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(
                            "Seat No. ${String.format("%02d", seatNumber)} • ${hall.seatType}",
                            color = White.copy(alpha = 0.8f), fontSize = 12.sp
                        )
                    }
                    Text("₹${hall.monthlyFee}/month", color = Gold, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }

            // ── Membership Status (edit mode only) ──
            if (isEdit && existingStudent != null) {
                val expiryMillis = repository.getExpiryDateMillis(existingStudent!!)
                val expiryDateStr = sdf.format(java.util.Date(expiryMillis))
                val statusBg = when {
                    daysRemaining < 0  -> StatusRedLight
                    daysRemaining <= 2 -> StatusOrangeLight
                    else               -> StatusGreenLight
                }
                val statusColor = when {
                    daysRemaining < 0  -> StatusRed
                    daysRemaining <= 2 -> StatusOrange
                    else               -> StatusGreen
                }
                val statusText = when {
                    daysRemaining < 0  -> "❌ Expired ${Math.abs(daysRemaining)} day(s) ago"
                    daysRemaining == 0 -> "🔔 Expires TODAY — renew now!"
                    daysRemaining <= 2 -> "⚠️ $daysRemaining day(s) remaining — expires $expiryDateStr"
                    else               -> "✅ $daysRemaining days remaining — expires $expiryDateStr"
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = statusBg),
                    shape = RoundedCornerShape(12.dp),
                    elevation = CardDefaults.cardElevation(2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(statusText, color = statusColor, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(
                            "📅 Fee paid on: ${sdf.format(java.util.Date(existingStudent!!.feeLastPaidDate))}   •   Expires: $expiryDateStr",
                            color = statusColor.copy(alpha = 0.8f),
                            fontSize = 12.sp
                        )
                    }
                }

                // ── Dedicated Renew Button ──
                Button(
                    onClick = { showRenewDialog = true },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Gold),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp)
                ) {
                    Icon(Icons.Default.Refresh, null, tint = White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "🔄 Renew Membership (₹${hall.monthlyFee})",
                        color = White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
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
                        onValueChange = { name = it; nameError = false },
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
                        onValueChange = { if (it.length <= 10) phone = it },
                        label = { Text("Phone Number") },
                        leadingIcon = { Icon(Icons.Default.Phone, null, tint = NavyBlue) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NavyBlue, focusedLabelColor = NavyBlue)
                    )

                    if (isEdit) {
                        OutlinedTextField(
                            value = seatNum,
                            onValueChange = { seatNum = it },
                            label = { Text("Seat Number (1–${hall.totalSeats})") },
                            leadingIcon = { Icon(Icons.Default.Chair, null, tint = NavyBlue) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NavyBlue, focusedLabelColor = NavyBlue)
                        )
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes (optional)") },
                        leadingIcon = { Icon(Icons.Default.Edit, null, tint = NavyBlue) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2, maxLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NavyBlue, focusedLabelColor = NavyBlue)
                    )

                    // ── Fee Payment Status Toggle ──
                    Text("Fee Status", fontWeight = FontWeight.SemiBold, color = NavyBlue, fontSize = 14.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // PAID button
                        Button(
                            onClick = { feeStatus = "PAID" },
                            modifier = Modifier.weight(1f).height(46.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (feeStatus == "PAID") StatusGreen else Color(0xFFE8E8E8),
                                contentColor = if (feeStatus == "PAID") White else DarkGray
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PAID", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        // PENDING button
                        Button(
                            onClick = { feeStatus = "PENDING" },
                            modifier = Modifier.weight(1f).height(46.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (feeStatus == "PENDING") SeatPending else Color(0xFFE8E8E8),
                                contentColor = if (feeStatus == "PENDING") White else DarkGray
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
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

                    // Admission Date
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

                    // Fee Last Paid Date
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
                                Text("Fee Paid Date  (30-day timer starts here)", fontSize = 11.sp, color = MediumGray)
                                Text(sdf.format(Date(feeLastPaidMillis)), fontWeight = FontWeight.SemiBold, color = DarkGray, fontSize = 15.sp)
                                // Live preview: midnight-normalized so it shows exactly 30 days when date = today
                                val previewExpiry = run {
                                    val cal = java.util.Calendar.getInstance().apply {
                                        timeInMillis = feeLastPaidMillis
                                        set(java.util.Calendar.HOUR_OF_DAY, 0)
                                        set(java.util.Calendar.MINUTE, 0)
                                        set(java.util.Calendar.SECOND, 0)
                                        set(java.util.Calendar.MILLISECOND, 0)
                                    }
                                    cal.timeInMillis + 30L * 24 * 60 * 60 * 1000
                                }
                                val todayMidnight = run {
                                    java.util.Calendar.getInstance().apply {
                                        set(java.util.Calendar.HOUR_OF_DAY, 0)
                                        set(java.util.Calendar.MINUTE, 0)
                                        set(java.util.Calendar.SECOND, 0)
                                        set(java.util.Calendar.MILLISECOND, 0)
                                    }.timeInMillis
                                }
                                val previewDays = ((previewExpiry - todayMidnight) / (24L * 60 * 60 * 1000)).toInt()
                                val previewExpiryStr = sdf.format(java.util.Date(previewExpiry))
                                Text(
                                    when {
                                        previewDays < 0  -> "❌ Expired ${Math.abs(previewDays)} days ago"
                                        previewDays == 0 -> "🔔 Expires TODAY"
                                        else             -> "⏰ Expires in $previewDays days ($previewExpiryStr)"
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

                    // Quick-set buttons in 2 clean rows
                    Text("Quick set Last Paid date to:", fontSize = 11.sp, color = MediumGray)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val cal = Calendar.getInstance()
                                cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
                                cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
                                feeLastPaidMillis = cal.timeInMillis
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Today (30d)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val cal = Calendar.getInstance().apply {
                                    add(Calendar.DAY_OF_YEAR, -10)
                                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                                    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                                }
                                feeLastPaidMillis = cal.timeInMillis
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("10d ago (20d left)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val cal = Calendar.getInstance().apply {
                                    add(Calendar.DAY_OF_YEAR, -28)
                                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                                    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                                }
                                feeLastPaidMillis = cal.timeInMillis
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("28d ago (2d left)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val cal = Calendar.getInstance().apply {
                                    add(Calendar.DAY_OF_YEAR, -30)
                                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                                    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                                }
                                feeLastPaidMillis = cal.timeInMillis
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("30d ago (Today)", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
            }



            // ── Save Button ──
            Button(
                onClick = {
                    if (name.isBlank()) { nameError = true; return@Button }
                    scope.launch {
                        val newSeatNum = seatNum.toIntOrNull()?.coerceIn(1, hall.totalSeats) ?: seatNumber
                        if (isEdit && existingStudent != null) {
                            repository.updateStudent(
                                existingStudent!!.copy(
                                    name = name.trim(),
                                    phone = phone.trim(),
                                    seatNumber = newSeatNum,
                                    notes = notes.trim(),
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
                                    hallId = hallId,
                                    seatNumber = seatNumber,
                                    admissionDate = admissionDateMillis,
                                    feeLastPaidDate = feeLastPaidMillis,
                                    notes = notes.trim(),
                                    feeAmount = hall.monthlyFee,
                                    feeStatus = feeStatus
                                )
                            )
                        }
                        onSaved()
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NavyBlue),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.Save, null)
                Spacer(Modifier.width(8.dp))
                Text(if (isEdit) "Save Changes" else "Add Student", fontSize = 16.sp)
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

    // Delete Dialog
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            icon = { Icon(Icons.Default.Warning, null, tint = StatusRed) },
            title = { Text("Remove Student?") },
            text = { Text("This will vacate Seat ${String.format("%02d", seatNumber)} in ${hall.name}. Are you sure?") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        existingStudent?.let { repository.deleteStudent(it.id) }
                        onBack()
                    }
                }) { Text("Remove", color = StatusRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Renew Dialog
    if (showRenewDialog) {
        AlertDialog(
            onDismissRequest = { showRenewDialog = false },
            icon = { Icon(Icons.Default.Refresh, null, tint = Gold) },
            title = { Text("Renew Membership") },
            text = { Text("Renew $name's membership for ₹${hall.monthlyFee}? This resets the 30-day timer from today.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        val now = System.currentTimeMillis()
                        existingStudent?.let {
                            repository.updateStudent(it.copy(feeLastPaidDate = now))
                        }
                        feeLastPaidMillis = now
                        showRenewDialog = false
                    }
                }) { Text("Renew", color = Gold, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showRenewDialog = false }) { Text("Cancel") }
            }
        )
    }
}

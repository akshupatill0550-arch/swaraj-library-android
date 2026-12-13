package com.example.swarajlibrary.data

import androidx.annotation.Keep

@Keep
data class Student(
    val id: String = "",
    val name: String = "",
    val phone: String = "",
    val hallId: Int = 1,
    val seatNumber: Int = 1,
    val admissionDate: Long = System.currentTimeMillis(),
    val feeLastPaidDate: Long = System.currentTimeMillis(),
    val notes: String = "",
    val feeAmount: Int = 800,
    val feeStatus: String = "PAID",   // "PAID" or "PENDING"
    val shift: String = "Full Day",   // "Full Day", "Morning", "Afternoon", "Evening", "Night"
    val paymentMode: String = "Cash", // "Cash", "UPI"
    val examGoal: String = ""
)

enum class FeePaymentStatus { PAID, PENDING }

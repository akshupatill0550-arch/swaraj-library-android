package com.example.swarajlibrary.data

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
    val feeStatus: String = "PAID"   // "PAID" or "PENDING"
)

enum class FeePaymentStatus { PAID, PENDING }

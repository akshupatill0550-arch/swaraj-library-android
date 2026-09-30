package com.example.swarajlibrary.data

data class HallInfo(
    val id: Int,
    val name: String,
    val totalSeats: Int,
    val seatType: String,
    val monthlyFee: Int,
    val hasAC: Boolean
)

object HallConfig {
    val halls = listOf(
        HallInfo(id = 1, name = "Hall 1", totalSeats = 77, seatType = "Desk",   monthlyFee = 800, hasAC = true),
        HallInfo(id = 2, name = "Hall 2", totalSeats = 73, seatType = "Bench",  monthlyFee = 800, hasAC = true),
        HallInfo(id = 3, name = "Hall 3", totalSeats = 70, seatType = "Desk",   monthlyFee = 700, hasAC = false)
    )

    val totalSeats: Int get() = halls.sumOf { it.totalSeats }

    fun getHall(id: Int): HallInfo = halls.first { it.id == id }
}

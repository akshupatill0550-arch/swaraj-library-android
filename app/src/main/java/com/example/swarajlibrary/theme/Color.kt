package com.example.swarajlibrary.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// ── Primary Luxury Theme Colors ──
val NavyBlue = Color(0xFF0F1E36)
val NavyBlueDark = Color(0xFF080F1E)
val NavyBlueLight = Color(0xFF1E355B)
val Sapphire = Color(0xFF1A365D)
val SlateDark = Color(0xFF1E293B)
val SlateLight = Color(0xFFF1F5F9)

// ── Premium Metallic Gold & Amber Accents ──
val Gold = Color(0xFFD4AF37)
val GoldLight = Color(0xFFF3E5AB)
val GoldDark = Color(0xFFAA820A)
val AmberGlow = Color(0xFFF59E0B)

// ── Vibrant Status & Indicator Colors ──
val StatusGreen = Color(0xFF10B981)
val StatusGreenDark = Color(0xFF059669)
val StatusGreenLight = Color(0xFFD1FAE5)

val StatusRed = Color(0xFFEF4444)
val StatusRedDark = Color(0xFFDC2626)
val StatusRedLight = Color(0xFFFEE2E2)

val StatusOrange = Color(0xFFF97316)
val StatusOrangeLight = Color(0xFFFFEDD5)

val StatusBlue = Color(0xFF0284C7)
val StatusBlueLight = Color(0xFFE0F2FE)

val StatusPurple = Color(0xFF8B5CF6)
val StatusPurpleLight = Color(0xFFEDE9FE)

// ── Clean Backgrounds & Neutrals ──
val White = Color(0xFFFFFFFF)
val OffWhite = Color(0xFFF8FAFC)
val SurfaceCard = Color(0xFFFFFFFF)
val LightGray = Color(0xFFE2E8F0)
val MediumGray = Color(0xFF64748B)
val DarkGray = Color(0xFF0F172A)

// ── Seat Grid Colors ──
val SeatAvailable = Color(0xFFF1F5F9)
val SeatAvailableBorder = Color(0xFFCBD5E1)
val SeatAvailableText = Color(0xFF334155)

val SeatOccupied = Color(0xFF0F1E36)
val SeatOccupiedBorder = Color(0xFF1E355B)

val SeatExpiringSoon = Color(0xFFF59E0B)  // 2 days left
val SeatExpiring = Color(0xFFD4AF37)      // Today
val SeatExpired = Color(0xFFEF4444)       // Expired
val SeatPending = Color(0xFF8B5CF6)       // Fee pending

// ── Gradients ──
val GradientNavy = Brush.verticalGradient(
    listOf(NavyBlueDark, NavyBlue, NavyBlueLight)
)

val GradientLuxuryCard = Brush.linearGradient(
    listOf(Color(0xFF1E293B), Color(0xFF0F172A))
)

val GradientGold = Brush.horizontalGradient(
    listOf(Color(0xFFF59E0B), Color(0xFFD4AF37), Color(0xFFFBBF24))
)

val GradientEmerald = Brush.horizontalGradient(
    listOf(Color(0xFF059669), Color(0xFF10B981))
)

val GradientSapphire = Brush.horizontalGradient(
    listOf(Color(0xFF0F1E36), Color(0xFF1E3A8A))
)

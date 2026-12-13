package com.example.swarajlibrary.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.swarajlibrary.data.HallConfig
import com.example.swarajlibrary.theme.*
import com.example.swarajlibrary.ui.animations.*

@Composable
fun WelcomeScreen(
    onStudentClick: () -> Unit,
    onAdminClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "welcome_motion")
    val arrowNudge by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "arrow_nudge"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        AuroraCanvasBackground(
            modifier = Modifier.fillMaxSize(),
            intense = false,
            showParticles = true
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 36.dp)
        ) {
            // ── Top Header Section ──
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .staggeredEntrance(index = 0, delayStepMs = 50)
            ) {
                FloatingHeroEmblem(size = 114.dp, accentColor = Gold) {
                    Icon(
                        Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        tint = Gold,
                        modifier = Modifier.size(44.dp)
                    )
                }

                Spacer(Modifier.height(16.dp))

                Text(
                    "SWARAJ LIBRARY",
                    color = White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.sp
                )
                Spacer(Modifier.height(6.dp))
                Surface(
                    color = Gold.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, Gold.copy(alpha = 0.4f)),
                    modifier = Modifier.goldShimmerSweep(alpha = 0.20f)
                ) {
                    Text(
                        "PREMIUM STUDY SPACES • LIVE SEAT SYSTEM",
                        color = GoldLight,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            // ── Staggered Feature Badges Row ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                FeatureBadge(
                    icon = Icons.Default.NotificationsActive,
                    label = "Fee Alerts",
                    modifier = Modifier.staggeredEntrance(index = 1, delayStepMs = 70)
                )
                Spacer(Modifier.width(8.dp))
                FeatureBadge(
                    icon = Icons.Default.AcUnit,
                    label = "${HallConfig.halls.size} Halls",
                    modifier = Modifier.staggeredEntrance(index = 2, delayStepMs = 70)
                )
                Spacer(Modifier.width(8.dp))
                FeatureBadge(
                    icon = Icons.Default.EventSeat,
                    label = "${HallConfig.totalSeats} Seats",
                    modifier = Modifier.staggeredEntrance(index = 3, delayStepMs = 70)
                )
            }

            // ── Access Cards Section ──
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Choose Portal:",
                    color = White.copy(alpha = 0.85f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .staggeredEntrance(index = 3, delayStepMs = 60)
                )

                // Student Portal Card
                Card(
                    onClick = onStudentClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredEntrance(index = 4, delayStepMs = 65)
                        .bouncyPressScale()
                        .shadow(10.dp, RoundedCornerShape(18.dp)),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = White),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.85f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .goldShimmerSweep(shimmerColor = StatusBlue, alpha = 0.08f, durationMs = 4000)
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(StatusBlueLight),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.School, null, tint = StatusBlue, modifier = Modifier.size(26.dp))
                            }
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text("Student Portal", fontWeight = FontWeight.ExtraBold, color = NavyBlue, fontSize = 17.sp)
                                Text("View live seats & study halls", color = MediumGray, fontSize = 12.sp)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(OffWhite),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                null,
                                tint = NavyBlue,
                                modifier = Modifier
                                    .size(16.dp)
                                    .graphicsLayer { translationX = arrowNudge * density }
                            )
                        }
                    }
                }

                // Admin Portal Card
                Card(
                    onClick = onAdminClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredEntrance(index = 5, delayStepMs = 65)
                        .bouncyPressScale()
                        .shadow(10.dp, RoundedCornerShape(18.dp)),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                    border = BorderStroke(1.5.dp, Gold.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .goldShimmerSweep(shimmerColor = GoldLight, alpha = 0.14f, durationMs = 3400)
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Gold.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.AdminPanelSettings, null, tint = Gold, modifier = Modifier.size(26.dp))
                            }
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text("Admin Portal", fontWeight = FontWeight.ExtraBold, color = White, fontSize = 17.sp)
                                Text("Manage seats, students & fees", color = GoldLight.copy(alpha = 0.85f), fontSize = 12.sp)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Gold),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                null,
                                tint = NavyBlueDark,
                                modifier = Modifier
                                    .size(16.dp)
                                    .graphicsLayer { translationX = arrowNudge * density }
                            )
                        }
                    }
                }
            }

            // ── Live Cloud Sync Footer ──
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.staggeredEntrance(index = 6, delayStepMs = 60)
            ) {
                LivePulseBeacon(color = Color(0xFF4ADE80), dotSize = 6.dp)
                Spacer(Modifier.width(6.dp))
                Text(
                    "Secure Firebase Real-Time Cloud Sync",
                    color = White.copy(alpha = 0.65f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun FeatureBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = White.copy(alpha = 0.09f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(0.6.dp, White.copy(alpha = 0.22f))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(icon, null, tint = Gold, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(label, color = White.copy(alpha = 0.92f), fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
    }
}

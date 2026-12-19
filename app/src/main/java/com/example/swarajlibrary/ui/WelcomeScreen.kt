package com.example.swarajlibrary.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.swarajlibrary.data.HallConfig
import com.example.swarajlibrary.theme.*
import com.example.swarajlibrary.ui.animations.*

@OptIn(ExperimentalLayoutApi::class)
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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompactHeight = maxHeight < 680.dp
        val isNarrow = maxWidth < 360.dp
        val horizontalPad = if (isNarrow) 16.dp else 24.dp
        val verticalPad = if (isCompactHeight) 16.dp else 28.dp
        val emblemSize = if (isCompactHeight) 88.dp else 112.dp
        val titleSize = if (isCompactHeight || isNarrow) 23.sp else 28.sp

        AuroraCanvasBackground(
            modifier = Modifier.fillMaxSize(),
            intense = false,
            showParticles = true
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 18.dp else 26.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(horizontal = horizontalPad, vertical = verticalPad)
            ) {
                // ── Top Header Section ──
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.staggeredEntrance(index = 0, delayStepMs = 50)
                ) {
                    FloatingHeroEmblem(size = emblemSize, accentColor = Gold) {
                        Icon(
                            Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = null,
                            tint = Gold,
                            modifier = Modifier.size(if (isCompactHeight) 36.dp else 44.dp)
                        )
                    }

                    Spacer(Modifier.height(if (isCompactHeight) 10.dp else 16.dp))

                    Text(
                        "SWARAJ LIBRARY",
                        color = White,
                        fontSize = titleSize,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = if (isNarrow) 1.2.sp else 2.sp,
                        textAlign = TextAlign.Center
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
                            fontSize = if (isNarrow) 9.sp else 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = if (isNarrow) 1.sp else 1.5.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }

                // ── Staggered Feature Badges Row (wraps gracefully on small screens) ──
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FeatureBadge(
                        icon = Icons.Default.NotificationsActive,
                        label = "Fee Alerts",
                        modifier = Modifier.staggeredEntrance(index = 1, delayStepMs = 70)
                    )
                    FeatureBadge(
                        icon = Icons.Default.AcUnit,
                        label = "${HallConfig.halls.size} Halls",
                        modifier = Modifier.staggeredEntrance(index = 2, delayStepMs = 70)
                    )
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
                                .padding(if (isNarrow) 14.dp else 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isNarrow) 42.dp else 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(StatusBlueLight),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.School, null, tint = StatusBlue, modifier = Modifier.size(24.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Student Portal", fontWeight = FontWeight.ExtraBold, color = NavyBlue, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("View live seats & study halls", color = MediumGray, fontSize = 12.sp)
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
                                .padding(if (isNarrow) 14.dp else 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isNarrow) 42.dp else 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Gold.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.AdminPanelSettings, null, tint = Gold, modifier = Modifier.size(24.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Admin Portal", fontWeight = FontWeight.ExtraBold, color = White, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Manage seats, students & fees", color = GoldLight.copy(alpha = 0.85f), fontSize = 12.sp)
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

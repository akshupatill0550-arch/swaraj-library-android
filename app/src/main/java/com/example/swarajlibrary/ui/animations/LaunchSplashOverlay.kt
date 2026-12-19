package com.example.swarajlibrary.ui.animations

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.swarajlibrary.data.HallConfig
import com.example.swarajlibrary.theme.*
import kotlinx.coroutines.delay

/**
 * Fluid hardware-accelerated app-opening reveal:
 * - Zero PathMeasure / per-frame shader allocations so launch stays locked at 60/120 FPS
 * - Fast 1.15s choreographed reveal before smoothly transitioning to Welcome / Dashboard
 * - Tap anywhere to continue immediately.
 */
@Composable
fun LaunchSplashOverlay(
    onFinished: () -> Unit
) {
    var triggered by remember { mutableStateOf(false) }

    val emblemScale = remember { Animatable(0.35f) }
    val ringDrawTrim = remember { Animatable(0f) }
    val shockwave = remember { Animatable(0f) }
    val lineWidthProgress = remember { Animatable(0f) }

    var showTitle by remember { mutableStateOf(false) }
    var showBadge by remember { mutableStateOf(false) }
    var showFooter by remember { mutableStateOf(false) }

    val infinite = rememberInfiniteTransition(label = "splash_orbit")
    val outerRotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing)),
        label = "outer_rot"
    )
    val innerRotation by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(5500, easing = LinearEasing)),
        label = "inner_rot"
    )

    fun finishOnce() {
        if (!triggered) {
            triggered = true
            onFinished()
        }
    }

    LaunchedEffect(Unit) {
        ringDrawTrim.animateTo(
            1f,
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
        )
    }

    LaunchedEffect(Unit) {
        emblemScale.animateTo(
            1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            )
        )
    }

    LaunchedEffect(Unit) {
        delay(100)
        showTitle = true
        lineWidthProgress.animateTo(1f, animationSpec = tween(340, easing = FastOutSlowInEasing))
    }

    LaunchedEffect(Unit) {
        delay(120)
        shockwave.animateTo(1f, animationSpec = tween(480, easing = FastOutSlowInEasing))
    }

    LaunchedEffect(Unit) {
        delay(220)
        showBadge = true
        delay(120)
        showFooter = true
        delay(760)
        finishOnce()
    }

    val ringBrush = remember { Brush.sweepGradient(listOf(Color.Transparent, Gold.copy(alpha = 0.85f), GoldLight, Color.Transparent)) }
    val sealBrush = remember { Brush.linearGradient(listOf(Gold, GoldLight, GoldDark)) }
    val emblemBgBrush = remember { Brush.linearGradient(listOf(SlateDark, NavyBlueDark)) }
    val lineBrush = remember { Brush.horizontalGradient(listOf(Color.Transparent, Gold, GoldLight, Color.Transparent)) }
    val interactionSource = remember { MutableInteractionSource() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) { finishOnce() },
        contentAlignment = Alignment.Center
    ) {
        val isNarrowWidth = maxWidth < 360.dp
        val isCompact = maxHeight < 640.dp || isNarrowWidth
        val emblemBoxSize = if (isCompact) 126.dp else 164.dp
        val innerCircleSize = if (isCompact) 68.dp else 86.dp
        val bookIconSize = if (isCompact) 34.dp else 44.dp
        val titleSize = if (isNarrowWidth) 23.sp else 29.sp

        AuroraCanvasBackground(
            modifier = Modifier.fillMaxSize(),
            intense = true,
            showParticles = false
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .systemBarsPadding()
                .padding(horizontal = 24.dp)
        ) {
            Box(
                modifier = Modifier.size(emblemBoxSize),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val c = center
                    val outerR = size.minDimension * 0.46f
                    val midR = size.minDimension * 0.37f

                    if (shockwave.value in 0.01f..0.99f) {
                        val sRadius = midR + (outerR * 0.36f) * shockwave.value
                        drawCircle(
                            color = Gold.copy(alpha = (1f - shockwave.value) * 0.50f),
                            radius = sRadius,
                            style = Stroke(width = 2.4.dp.toPx())
                        )
                    }

                    rotate(degrees = outerRotation) {
                        drawCircle(
                            color = GoldLight.copy(alpha = 0.30f),
                            radius = outerR,
                            style = Stroke(width = 1.4.dp.toPx())
                        )
                        drawCircle(
                            color = StatusGreen.copy(alpha = 0.9f),
                            radius = 3.2.dp.toPx(),
                            center = Offset(c.x + outerR, c.y)
                        )
                    }

                    rotate(degrees = innerRotation) {
                        drawCircle(
                            brush = ringBrush,
                            radius = midR,
                            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    val crestR = size.minDimension * 0.30f
                    drawArc(
                        brush = sealBrush,
                        startAngle = -90f,
                        sweepAngle = 360f * ringDrawTrim.value,
                        useCenter = false,
                        topLeft = Offset(c.x - crestR, c.y - crestR),
                        size = Size(crestR * 2f, crestR * 2f),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = emblemScale.value
                            scaleY = emblemScale.value
                        }
                        .size(innerCircleSize)
                        .clip(CircleShape)
                        .background(emblemBgBrush),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = "Swaraj Library",
                        tint = Gold,
                        modifier = Modifier.size(bookIconSize)
                    )
                }
            }

            Spacer(Modifier.height(if (isCompact) 14.dp else 22.dp))

            AnimatedVisibility(
                visible = showTitle,
                enter = fadeIn(tween(320)) + slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 3 }
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "SWARAJ LIBRARY",
                        color = White,
                        fontSize = titleSize,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = if (isNarrowWidth) 1.5.sp else 2.6.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f * lineWidthProgress.value)
                            .height(2.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(lineBrush)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            AnimatedVisibility(
                visible = showBadge,
                enter = fadeIn(tween(300)) + slideInVertically(tween(300, easing = FastOutSlowInEasing)) { it / 3 }
            ) {
                Surface(
                    color = Gold.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, Gold.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "PREMIUM STUDY SPACES • ${HallConfig.halls.size} HALLS • ${HallConfig.totalSeats} SEATS",
                        color = GoldLight,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(Modifier.height(if (isCompact) 18.dp else 34.dp))

            AnimatedVisibility(
                visible = showFooter,
                enter = fadeIn(tween(350)) + slideInVertically(tween(350)) { it / 3 }
            ) {
                Surface(
                    color = White.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(0.8.dp, White.copy(alpha = 0.16f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        LivePulseBeacon(color = Color(0xFF4ADE80), dotSize = 7.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Connecting Live Cloud Seat Matrix...",
                            color = White.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

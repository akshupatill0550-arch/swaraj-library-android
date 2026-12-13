package com.example.swarajlibrary.ui.animations

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.swarajlibrary.theme.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class AmbientParticle(
    val xFraction: Float,
    val yOffset: Float,
    val radiusDp: Float,
    val speedFactor: Float,
    val alpha: Float,
    val isGold: Boolean
)

/**
 * Silky 120FPS hardware-cached liquid aurora background:
 * All gradient shaders are compiled once inside drawWithCache and shifted via zero-allocation
 * canvas transforms so frames never trigger GC or shader recompilation.
 */
@Composable
fun AuroraCanvasBackground(
    modifier: Modifier = Modifier,
    intense: Boolean = false,
    showParticles: Boolean = true
) {
    val infinite = rememberInfiniteTransition(label = "aurora")
    val timePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (intense) 9000 else 13000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_time"
    )
    val particlePhase by if (showParticles) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 11000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "particle_phase"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val particles = remember {
        listOf(
            AmbientParticle(0.14f, 0.18f, 2.0f, 1.0f, 0.42f, true),
            AmbientParticle(0.32f, 0.65f, 1.6f, 0.85f, 0.28f, false),
            AmbientParticle(0.54f, 0.36f, 2.4f, 1.15f, 0.38f, true),
            AmbientParticle(0.76f, 0.78f, 1.8f, 0.9f, 0.30f, false),
            AmbientParticle(0.86f, 0.26f, 2.2f, 1.1f, 0.44f, true),
            AmbientParticle(0.24f, 0.88f, 1.6f, 1.25f, 0.26f, true)
        )
    }

    Box(
        modifier = modifier.drawWithCache {
            val bgBrush = Brush.verticalGradient(listOf(NavyBlueDark, NavyBlue, NavyBlueLight))
            val r1 = size.maxDimension * 0.56f
            val r2 = size.maxDimension * 0.46f
            val r3 = size.maxDimension * 0.42f

            // Build radial gradient shaders ONCE per size change, anchored at (0, 0), and translate at draw time
            val orb1Brush = Brush.radialGradient(
                colors = listOf(Color(0xFF2563EB).copy(alpha = if (intense) 0.40f else 0.24f), Color.Transparent),
                center = Offset.Zero,
                radius = r1
            )
            val orb2Brush = Brush.radialGradient(
                colors = listOf(Gold.copy(alpha = if (intense) 0.22f else 0.13f), Color.Transparent),
                center = Offset.Zero,
                radius = r2
            )
            val orb3Brush = Brush.radialGradient(
                colors = listOf(Color(0xFF0EA5E9).copy(alpha = if (intense) 0.16f else 0.09f), Color.Transparent),
                center = Offset.Zero,
                radius = r3
            )

            onDrawBehind {
                drawRect(bgBrush)

                val cx1 = size.width * (0.28f + 0.16f * cos(timePhase))
                val cy1 = size.height * (0.24f + 0.09f * sin(timePhase))
                translate(left = cx1, top = cy1) {
                    drawCircle(brush = orb1Brush, radius = r1, center = Offset.Zero)
                }

                val cx2 = size.width * (0.76f - 0.14f * sin(timePhase))
                val cy2 = size.height * (0.62f + 0.10f * cos(timePhase))
                translate(left = cx2, top = cy2) {
                    drawCircle(brush = orb2Brush, radius = r2, center = Offset.Zero)
                }

                val cx3 = size.width * (0.50f + 0.12f * sin(timePhase * 0.7f))
                val cy3 = size.height * (0.42f - 0.07f * cos(timePhase * 0.9f))
                translate(left = cx3, top = cy3) {
                    drawCircle(brush = orb3Brush, radius = r3, center = Offset.Zero)
                }

                if (showParticles) {
                    val densityPx = density
                    particles.forEach { p ->
                        val driftY = (p.yOffset - particlePhase * p.speedFactor + 2f) % 1f
                        val swayX = sin(particlePhase * 2f * PI.toFloat() + p.xFraction * 8f) * (12f * densityPx)
                        drawCircle(
                            color = (if (p.isGold) GoldLight else Color(0xFF93C5FD)).copy(alpha = p.alpha),
                            radius = p.radiusDp * densityPx,
                            center = Offset(size.width * p.xFraction + swayX, size.height * driftY)
                        )
                    }
                }
            }
        }
    )
}

// ─────────────────────────────────────────────────────────────────
// Zero-subcomposition Modifier.Node entrance animation (RenderThread layer only)
// ─────────────────────────────────────────────────────────────────

fun Modifier.staggeredEntrance(
    index: Int,
    delayStepMs: Int = 35,
    maxDelayMs: Int = 150,
    slideOffsetDp: Dp = 14.dp
): Modifier = this then StaggeredEntranceElement(
    delayMs = (index * delayStepMs).coerceIn(0, maxDelayMs).toLong(),
    slideOffsetDp = slideOffsetDp
)

private data class StaggeredEntranceElement(
    val delayMs: Long,
    val slideOffsetDp: Dp
) : ModifierNodeElement<StaggeredEntranceNode>() {
    override fun create() = StaggeredEntranceNode(delayMs, slideOffsetDp)
    override fun update(node: StaggeredEntranceNode) {
        node.delayMs = delayMs
        node.slideOffsetDp = slideOffsetDp
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "staggeredEntrance"
        properties["delayMs"] = delayMs
    }
}

private class StaggeredEntranceNode(
    var delayMs: Long,
    var slideOffsetDp: Dp
) : Modifier.Node(), LayoutModifierNode {
    private val progress = Animatable(0f)

    override fun onAttach() {
        coroutineScope.launch {
            if (delayMs > 0L) delay(delayMs)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            )
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val v = progress.value.coerceIn(0f, 1f)
                alpha = v
                translationY = (1f - v) * slideOffsetDp.toPx()
                val s = 0.97f + 0.03f * v
                scaleX = s
                scaleY = s
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────
// Zero-subcomposition Modifier.Node spring press scale (ticks ONLY while pressed)
// ─────────────────────────────────────────────────────────────────

fun Modifier.bouncyPressScale(
    enabled: Boolean = true,
    pressedScale: Float = 0.965f
): Modifier = this then BouncyPressScaleElement(enabled = enabled, pressedScale = pressedScale)

private data class BouncyPressScaleElement(
    val enabled: Boolean,
    val pressedScale: Float
) : ModifierNodeElement<BouncyPressScaleNode>() {
    override fun create() = BouncyPressScaleNode(enabled, pressedScale)
    override fun update(node: BouncyPressScaleNode) {
        node.enabled = enabled
        node.pressedScale = pressedScale
        if (!enabled) node.resetScale()
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "bouncyPressScale"
        properties["enabled"] = enabled
    }
}

private class BouncyPressScaleNode(
    var enabled: Boolean,
    var pressedScale: Float
) : Modifier.Node(), LayoutModifierNode, PointerInputModifierNode {
    private val scale = Animatable(1f)
    private var animJob: Job? = null

    fun resetScale() {
        if (scale.targetValue != 1f) animateTo(1f)
    }

    private fun animateTo(target: Float) {
        if (!isAttached) return
        animJob?.cancel()
        animJob = coroutineScope.launch {
            scale.animateTo(
                targetValue = target,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize
    ) {
        if (!enabled || pass != PointerEventPass.Initial) return
        when (pointerEvent.type) {
            PointerEventType.Press -> animateTo(pressedScale)
            PointerEventType.Release, PointerEventType.Exit -> animateTo(1f)
        }
    }

    override fun onCancelPointerInput() {
        animateTo(1f)
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val s = scale.value
                scaleX = s
                scaleY = s
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────
// Cached-shader diagonal metallic shimmer sweep (zero per-frame allocations)
// ─────────────────────────────────────────────────────────────────

fun Modifier.goldShimmerSweep(
    shimmerColor: Color = GoldLight,
    alpha: Float = 0.14f,
    durationMs: Int = 3400
): Modifier = this then GoldShimmerSweepElement(shimmerColor, alpha, durationMs)

private data class GoldShimmerSweepElement(
    val shimmerColor: Color,
    val alpha: Float,
    val durationMs: Int
) : ModifierNodeElement<GoldShimmerSweepNode>() {
    override fun create() = GoldShimmerSweepNode(shimmerColor, alpha, durationMs)
    override fun update(node: GoldShimmerSweepNode) {
        node.shimmerColor = shimmerColor
        node.alpha = alpha
        node.durationMs = durationMs
        node.invalidateBrushCache()
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "goldShimmerSweep"
    }
}

private class GoldShimmerSweepNode(
    var shimmerColor: Color,
    var alpha: Float,
    var durationMs: Int
) : Modifier.Node(), DrawModifierNode {
    private val progress = Animatable(-0.4f)
    private var loopJob: Job? = null
    private var cachedBrush: Brush? = null
    private var cachedSize: Size = Size.Unspecified

    fun invalidateBrushCache() {
        cachedBrush = null
    }

    override fun onAttach() {
        loopJob = coroutineScope.launch {
            delay(280L)
            repeat(2) {
                progress.snapTo(-0.45f)
                progress.animateTo(
                    targetValue = 1.45f,
                    animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing)
                )
                delay(700L)
            }
            progress.snapTo(-1f)
        }
    }

    override fun onDetach() {
        loopJob?.cancel()
        loopJob = null
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val p = progress.value
        if (p in -0.40f..1.40f && size.width > 0f && size.height > 0f) {
            val bandWidth = (size.width * 0.42f).coerceAtLeast(1f)
            if (cachedBrush == null || cachedSize != size) {
                cachedSize = size
                cachedBrush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, shimmerColor.copy(alpha = alpha), Color.Transparent),
                    startX = 0f,
                    endX = bandWidth
                )
            }
            val startX = size.width * p - bandWidth
            val brush = cachedBrush ?: return
            clipRect {
                translate(left = startX) {
                    rotate(degrees = 14f, pivot = Offset(bandWidth / 2f, size.height / 2f)) {
                        drawRect(
                            brush = brush,
                            topLeft = Offset(0f, -size.height * 0.35f),
                            size = Size(bandWidth, size.height * 1.7f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Smooth rolling integer counter with a subtle pop when targetValue changes live.
 */
@Composable
fun AnimatedCounterText(
    targetValue: Int,
    modifier: Modifier = Modifier,
    prefix: String = "",
    suffix: String = "",
    color: Color = DarkGray,
    fontSize: TextUnit = 20.sp,
    fontWeight: FontWeight = FontWeight.ExtraBold
) {
    val animatedInt by animateIntAsState(
        targetValue = targetValue,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "counter"
    )
    val bumpScale = remember { Animatable(1f) }
    var initialized by remember { mutableStateOf(false) }
    LaunchedEffect(targetValue) {
        if (initialized) {
            bumpScale.snapTo(1.10f)
            bumpScale.animateTo(
                1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
        initialized = true
    }

    Text(
        text = "$prefix$animatedInt$suffix",
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        modifier = modifier.graphicsLayer {
            scaleX = bumpScale.value
            scaleY = bumpScale.value
        }
    )
}

/**
 * Radar/sonar pulsing beacon dot for Live Firebase Sync & urgent notifications.
 */
@Composable
fun LivePulseBeacon(
    color: Color,
    dotSize: Dp = 8.dp,
    pulseActive: Boolean = true,
    modifier: Modifier = Modifier
) {
    val pulse by if (pulseActive) {
        val infinite = rememberInfiniteTransition(label = "beacon")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "beacon_ring"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    Box(
        modifier = modifier.size(dotSize * 2.4f),
        contentAlignment = Alignment.Center
    ) {
        if (pulseActive) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseR = dotSize.toPx() / 2f
                val maxR = size.minDimension / 2f
                drawCircle(
                    color = color.copy(alpha = (1f - pulse) * 0.50f),
                    radius = baseR + (maxR - baseR) * pulse
                )
            }
        }
        Box(
            modifier = Modifier
                .size(dotSize)
                .clip(CircleShape)
                .background(color)
        )
    }
}

/**
 * Animated radial occupancy arc gauge for Hall header & analytics cards.
 */
@Composable
fun CircularOccupancyGauge(
    progress: Float,
    color: Color = Gold,
    trackColor: Color = LightGray.copy(alpha = 0.5f),
    size: Dp = 44.dp,
    strokeWidth: Dp = 5.dp,
    labelColor: Color = NavyBlue
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "gauge_sweep"
    )
    val arcBrush = remember(color) { Brush.sweepGradient(listOf(color, GoldLight, color)) }

    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (animatedProgress > 0f) {
                drawArc(
                    brush = arcBrush,
                    startAngle = -90f,
                    sweepAngle = animatedProgress * 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Text(
            text = "${(animatedProgress * 100).toInt()}%",
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            color = labelColor
        )
    }
}

/**
 * Rotating golden orbital halo crest with cached shaders for Welcome & Login screens.
 */
@Composable
fun FloatingHeroEmblem(
    size: Dp = 112.dp,
    accentColor: Color = Gold,
    content: @Composable BoxScope.() -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "emblem_orbit")
    val angle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_angle"
    )
    val breathe by infinite.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbit_breathe"
    )
    val innerBgBrush = remember { Brush.linearGradient(listOf(SlateDark, NavyBlueDark)) }
    val ringSweepBrush = remember(accentColor) {
        Brush.sweepGradient(
            listOf(
                Color.Transparent,
                accentColor.copy(alpha = 0.75f),
                GoldLight,
                Color.Transparent
            )
        )
    }

    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val r = this.size.minDimension * 0.45f
                    val haloBrush = Brush.radialGradient(
                        listOf(accentColor.copy(alpha = 0.28f), Color.Transparent),
                        center = Offset(this.size.width / 2f, this.size.height / 2f),
                        radius = r * 1.15f
                    )
                    onDrawBehind {
                        drawCircle(brush = haloBrush, radius = r * 1.15f)
                    }
                }
                .graphicsLayer {
                    scaleX = breathe
                    scaleY = breathe
                }
        ) {
            val r = this.size.minDimension * 0.45f
            rotate(degrees = angle) {
                drawCircle(
                    brush = ringSweepBrush,
                    radius = r,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                )
                drawCircle(
                    color = GoldLight,
                    radius = 3.2.dp.toPx(),
                    center = Offset(center.x + r, center.y)
                )
            }
        }

        Box(
            modifier = Modifier
                .size(size * 0.76f)
                .clip(CircleShape)
                .background(innerBgBrush)
                .border(1.8.dp, accentColor, CircleShape),
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}

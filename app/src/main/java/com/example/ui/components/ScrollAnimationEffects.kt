package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.example.core.location.IndiaLocationNode
import com.example.core.location.SearchRadius
import com.example.ui.viewmodel.ListingWithDistance
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Scroll-driven 60fps card entrance, 3D tilt, & viewport-center depth modulation.
 * Reads LazyListState layoutInfo inside graphicsLayer so it never triggers recomposition on scroll.
 */
fun Modifier.scrollFocusMotion(
    listState: LazyListState,
    itemKey: Any
): Modifier = composed {
    graphicsLayer {
        val layoutInfo = listState.layoutInfo
        val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == itemKey }
        if (itemInfo != null && layoutInfo.viewportSize.height > 0) {
            val viewportHeight = layoutInfo.viewportSize.height.toFloat()
            val viewportCenter = viewportHeight * 0.46f
            val itemCenter = itemInfo.offset + (itemInfo.size / 2f)
            val signedDelta = ((itemCenter - viewportCenter) / viewportHeight).coerceIn(-1f, 1f)
            val normalizedDistance = abs(signedDelta)

            val scale = 1f - (normalizedDistance * 0.048f)
            val alphaValue = (1f - (normalizedDistance * 0.18f)).coerceIn(0.80f, 1f)
            val shiftY = signedDelta * 14f

            scaleX = scale
            scaleY = scale
            alpha = alphaValue
            translationY = shiftY
            rotationX = -signedDelta * 3.8f
            cameraDistance = 12f * density
        }
    }
}

/**
 * Smooth horizontal carousel depth & rotationY modulation at 60fps.
 */
fun Modifier.horizontalParallaxCardMotion(
    listState: LazyListState,
    itemKey: Any
): Modifier = composed {
    graphicsLayer {
        val layoutInfo = listState.layoutInfo
        val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == itemKey }
        if (itemInfo != null && layoutInfo.viewportSize.width > 0) {
            val viewportWidth = layoutInfo.viewportSize.width.toFloat()
            val viewportCenter = viewportWidth * 0.45f
            val itemCenter = itemInfo.offset + (itemInfo.size / 2f)
            val signedDelta = ((itemCenter - viewportCenter) / viewportWidth).coerceIn(-1f, 1f)
            val absDist = abs(signedDelta)

            val scale = 1f - (absDist * 0.06f)
            scaleX = scale
            scaleY = scale
            alpha = (1f - absDist * 0.18f).coerceIn(0.82f, 1f)
            rotationY = signedDelta * -4.5f
            cameraDistance = 14f * density
        }
    }
}

/**
 * Computes smooth 0f..1f collapse progress for the hero header as item 0 scrolls out.
 */
@Composable
fun rememberHeroCollapseProgress(
    listState: LazyListState,
    collapseRangePx: Float = 420f
): State<Float> {
    return remember(listState, collapseRangePx) {
        derivedStateOf {
            when {
                listState.firstVisibleItemIndex > 0 -> 1f
                else -> (listState.firstVisibleItemScrollOffset / collapseRangePx).coerceIn(0f, 1f)
            }
        }
    }
}

/**
 * Smooth continuous scroll progress (0f..1f) across the list for the top progress hairline.
 */
@Composable
fun rememberListScrollFraction(listState: LazyListState): State<Float> {
    return remember(listState) {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            if (total <= 1) 0f
            else {
                val idx = listState.firstVisibleItemIndex.toFloat()
                val offsetFrac = (listState.firstVisibleItemScrollOffset / 500f).coerceIn(0f, 0.99f)
                ((idx + offsetFrac) / (total - 1).coerceAtLeast(1)).coerceIn(0f, 1f)
            }
        }
    }
}

/**
 * Live Canvas Distance Radar showing the user's selected India location center,
 * concentric search radius rings, animated pulse wave, and real nearby listings.
 */
@Composable
fun NearbyDistanceRadar(
    centerLocation: IndiaLocationNode,
    radius: SearchRadius,
    nearbyListings: List<ListingWithDistance>,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant

    val infiniteTransition = rememberInfiniteTransition(label = "radar_pulse")
    val pulseFraction by infiniteTransition.animateFloat(
        initialValue = 0.15f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_radius"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(165.dp)
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val maxR = size.minDimension * 0.44f

        // Background glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primaryColor.copy(alpha = 0.14f), Color.Transparent),
                center = center,
                radius = maxR * 1.15f
            ),
            radius = maxR * 1.15f,
            center = center
        )

        // Concentric distance rings
        listOf(0.33f, 0.66f, 1f).forEach { factor ->
            drawCircle(
                color = surfaceVariant.copy(alpha = 0.9f),
                radius = maxR * factor,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )
        }

        // Animated radar pulse wave
        drawCircle(
            color = primaryColor.copy(alpha = (1f - pulseFraction) * 0.45f),
            radius = maxR * pulseFraction,
            center = center,
            style = Stroke(width = 2.dp.toPx())
        )

        // Plot nearby listings by bearing & normalized distance
        val maxKm = radius.km ?: 100.0
        nearbyListings.take(24).forEach { item ->
            val dLat = item.listing.latitude - centerLocation.latitude
            val dLng = item.listing.longitude - centerLocation.longitude
            val angle = kotlin.math.atan2(dLat, dLng).toFloat()
            val normDist = (item.distanceKm / maxKm).toFloat().coerceIn(0.12f, 0.96f)
            val px = center.x + cos(angle) * maxR * normDist
            val py = center.y - sin(angle) * maxR * normDist
            val dotColor = if (item.listing.isDevSample) tertiaryColor else secondaryColor
            drawCircle(
                color = dotColor.copy(alpha = 0.25f),
                radius = 9.dp.toPx(),
                center = Offset(px, py)
            )
            drawCircle(
                color = dotColor,
                radius = 4.5.dp.toPx(),
                center = Offset(px, py)
            )
        }

        // User center beacon
        drawCircle(
            color = primaryColor.copy(alpha = 0.24f),
            radius = 12.dp.toPx(),
            center = center
        )
        drawCircle(
            color = primaryColor,
            radius = 6.dp.toPx(),
            center = center
        )
    }
}

/**
 * Staggered spring-based entrance reveal for cards, banners, and list sections.
 */
@Composable
fun StaggeredSpringReveal(
    delayMillis: Int = 0,
    offsetYDp: Float = 26f,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (delayMillis > 0) kotlinx.coroutines.delay(delayMillis.toLong())
        visible = true
    }
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "stagger_reveal"
    )
    Box(
        modifier = modifier.graphicsLayer {
            alpha = progress.coerceIn(0f, 1f)
            translationY = (1f - progress) * offsetYDp * density
            val scale = 0.96f + (progress * 0.04f)
            scaleX = scale
            scaleY = scale
        }
    ) {
        content()
    }
}

/**
 * Tactile spring press scale feedback (shrinks subtly on touch down and springs back on release).
 */
fun Modifier.bouncyPressScale(
    pressed: Boolean,
    pressedScale: Float = 0.96f
): Modifier = composed {
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bouncy_press"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Breathing concentric pulsing beacon dot for Live Map, GPS active, and live provider badges.
 */
@Composable
fun PulsingBeaconDot(
    color: Color = MaterialTheme.colorScheme.secondary,
    sizeDp: Float = 14f,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "beacon_pulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "beacon_ring"
    )
    Canvas(
        modifier = modifier
            .size(sizeDp.dp)
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val maxR = size.minDimension / 2f
        drawCircle(
            color = color.copy(alpha = (1f - pulse) * 0.55f),
            radius = maxR * (0.45f + pulse * 0.55f),
            center = center
        )
        drawCircle(
            color = color,
            radius = maxR * 0.36f,
            center = center
        )
    }
}

/**
 * Animated Gemini AI thinking wave dots with staggered phase bounce.
 */
@Composable
fun AiThinkingWaveDots(
    color: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "ai_wave")
    val dots = listOf(0, 160, 320).map { delay ->
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = 900
                    0f at 0 using FastOutSlowInEasing
                    1f at 300 using FastOutSlowInEasing
                    0f at 600 using FastOutSlowInEasing
                    0f at 900
                },
                repeatMode = RepeatMode.Restart,
                initialStartOffset = StartOffset(delay)
            ),
            label = "dot_$delay"
        )
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        dots.forEach { anim ->
            val lift = anim.value
            Canvas(
                modifier = Modifier
                    .size(8.dp)
                    .graphicsLayer {
                        translationY = -lift * 5f * density
                        val s = 0.85f + lift * 0.3f
                        scaleX = s
                        scaleY = s
                    }
            ) {
                drawCircle(color = color.copy(alpha = 0.55f + lift * 0.45f))
            }
        }
    }
}

/**
 * Custom Canvas Celebration animation: draws an expanding emerald ring, self-drawing checkmark,
 * and radiant celebratory confetti/sparkle dots on booking or partner registration confirmation.
 */
@Composable
fun BookingCelebrationBadge(
    ringColor: Color = Color(0xFF197A4B),
    sparkleColor: Color = Color(0xFFD15614),
    accentColor: Color = Color(0xFFF5B747),
    modifier: Modifier = Modifier
) {
    val drawProgress = remember { Animatable(0f) }
    val burstProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        drawProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 580, easing = FastOutSlowInEasing)
        )
        burstProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessLow
            )
        )
    }

    Canvas(
        modifier = modifier.size(84.dp)
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.34f
        val ringSweep = 360f * drawProgress.value

        // Soft glowing backdrop
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(ringColor.copy(alpha = 0.22f), Color.Transparent),
                center = center,
                radius = radius * 1.45f
            ),
            radius = radius * 1.45f,
            center = center
        )

        // Radiating celebration sparkles
        if (burstProgress.value > 0.02f) {
            val sparkleCount = 10
            val p = burstProgress.value
            for (i in 0 until sparkleCount) {
                val angle = (i * (360f / sparkleCount)) * (Math.PI / 180.0)
                val dist = radius * (1.05f + p * 0.42f)
                val sx = center.x + cos(angle).toFloat() * dist
                val sy = center.y + sin(angle).toFloat() * dist
                val sColor = when (i % 3) {
                    0 -> sparkleColor
                    1 -> accentColor
                    else -> ringColor
                }
                drawCircle(
                    color = sColor.copy(alpha = (1f - p * 0.45f).coerceIn(0f, 1f)),
                    radius = (3.8.dp.toPx() * (1.15f - p * 0.35f)).coerceAtLeast(1.5f),
                    center = Offset(sx, sy)
                )
            }
        }

        // Animated ring arc
        drawArc(
            color = ringColor,
            startAngle = -90f,
            sweepAngle = ringSweep,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
        )

        // Progressive self-drawing checkmark
        val checkFrac = ((drawProgress.value - 0.35f) / 0.65f).coerceIn(0f, 1f)
        if (checkFrac > 0f) {
            val p1 = Offset(center.x - radius * 0.42f, center.y + radius * 0.04f)
            val p2 = Offset(center.x - radius * 0.08f, center.y + radius * 0.38f)
            val p3 = Offset(center.x + radius * 0.46f, center.y - radius * 0.30f)

            val leg1Frac = (checkFrac * 2f).coerceIn(0f, 1f)
            val leg2Frac = ((checkFrac - 0.5f) * 2f).coerceIn(0f, 1f)

            val cur1 = Offset(
                p1.x + (p2.x - p1.x) * leg1Frac,
                p1.y + (p2.y - p1.y) * leg1Frac
            )
            drawLine(
                color = ringColor,
                start = p1,
                end = cur1,
                strokeWidth = 4.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            if (leg2Frac > 0f) {
                val cur2 = Offset(
                    p2.x + (p3.x - p2.x) * leg2Frac,
                    p2.y + (p3.y - p2.y) * leg2Frac
                )
                drawLine(
                    color = ringColor,
                    start = p2,
                    end = cur2,
                    strokeWidth = 4.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

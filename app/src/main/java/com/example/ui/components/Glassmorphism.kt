package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurfaceDark
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import kotlin.math.sin

/**
 * Premium glassmorphic container displaying custom gradient shadows, 
 * thin outer highlights, and high-performance translucent background.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    borderWidth: Dp = 1.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val isLight = MaterialTheme.colorScheme.background == Color.White
    // Ultra luxurious translucent glass background with fine highlight border
    val glassBg = if (isLight) Color(0x66FFFFFF) else Color(0x110D1527)
    val glassBdr = if (isLight) Color(0x26000000) else Color(0x2200F0FF)

    Surface(
        color = glassBg,
        shape = RoundedCornerShape(cornerRadius),
        border = androidx.compose.foundation.BorderStroke(borderWidth, glassBdr),
        shadowElevation = 8.dp,
        tonalElevation = 4.dp,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.padding(16.dp),
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}

/**
 * Highly responsive live transfer graph drawing bezier curves on canvas.
 * Renders speed variations over time, grid overlays, and neon glow points.
 */
@Composable
fun SpeedWaveGraph(
    speeds: List<Float>,
    modifier: Modifier = Modifier,
    maxSpeed: Float = 1000f // Mbps
) {
    val isLight = MaterialTheme.colorScheme.background == Color.White
    val gridColor = if (isLight) Color(0x1F0F172A) else Color(0x1200F0FF)
    val lineColor = MaterialTheme.colorScheme.secondary
    val gradientColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f)

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height

        // 1. Draw horizontal grid divisions
        val gridRows = 4
        for (i in 0..gridRows) {
            val y = (height / gridRows) * i
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(width, y),
                strokeWidth = 1f
            )
        }

        // 2. Draw vertical grid divisions
        val gridCols = 6
        for (i in 0..gridCols) {
            val x = (width / gridCols) * i
            drawLine(
                color = gridColor,
                start = Offset(x, 0f),
                end = Offset(x, height),
                strokeWidth = 1f
            )
        }

        if (speeds.isEmpty()) return@Canvas

        // 3. Generate points and bezier path
        val points = mutableListOf<Offset>()
        val pointSpacer = width / maxOf(1, speeds.size - 1)

        for (i in speeds.indices) {
            val x = i * pointSpacer
            // Normalize speed value to graph coordinates
            val normalizedSpeed = (speeds[i] / maxSpeed).coerceIn(0f, 1f)
            val y = height - (normalizedSpeed * height * 0.85f) - (height * 0.05f) // Padding top and bottom
            points.add(Offset(x, y))
        }

        if (points.size > 1) {
            val strokePath = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 0 until points.size - 1) {
                    val p0 = points[i]
                    val p1 = points[i + 1]
                    val conX = (p0.x + p1.x) / 2f
                    cubicTo(conX, p0.y, conX, p1.y, p1.x, p1.y)
                }
            }

            // Fill gradient under the speed curve
            val fillPath = Path().apply {
                addPath(strokePath)
                lineTo(points.last().x, height)
                lineTo(points.first().x, height)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(gradientColor, Color.Transparent),
                    startY = 0f,
                    endY = height
                )
            )

            // Draw primary bezier stroke line
            drawPath(
                path = strokePath,
                color = lineColor,
                style = Stroke(width = 3.dp.toPx())
            )

            // Draw pulsing dynamic signal point on the latest data entry
            val latestPoint = points.last()
            drawCircle(
                color = lineColor,
                radius = 6.dp.toPx(),
                center = latestPoint
            )
            drawCircle(
                color = lineColor.copy(alpha = 0.3f),
                radius = 12.dp.toPx(),
                center = latestPoint,
                style = Stroke(width = 2.dp.toPx())
            )
        }
    }
}

/**
 * Looping orbital locator radar animation representing dynamic device discovery.
 */
@Composable
fun NetworkRadarRipple(
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "RadarRipple")
    
    val rippleProgress1 = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "Ripple1"
    )

    val rippleProgress2 = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, delayMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "Ripple2"
    )

    val breathProgress = infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "Breath"
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = size.width / 2f

            // Ripple Wave 1
            drawCircle(
                color = secondaryColor.copy(alpha = (1f - rippleProgress1.value) * 0.4f),
                radius = maxRadius * rippleProgress1.value,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Ripple Wave 2
            drawCircle(
                color = primaryColor.copy(alpha = (1f - rippleProgress2.value) * 0.33f),
                radius = maxRadius * rippleProgress2.value,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
            
            // Sub-orbital background waves
            drawCircle(
                color = secondaryColor.copy(alpha = 0.05f),
                radius = maxRadius * 0.45f * breathProgress.value,
                center = center
            )
        }
    }
}

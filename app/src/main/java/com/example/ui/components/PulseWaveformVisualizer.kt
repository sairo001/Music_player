package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun PulseWaveformVisualizer(
    modifier: Modifier = Modifier,
    isPlaying: Boolean = false,
    barCount: Int = 30
) {
    // Infinite progress state for waves when playing
    val infiniteTransition = rememberInfiniteTransition(label = "visualizer_waves")
    val waveAnimationProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 100f,
        animationSpec = infiniteRepeatable(
            animation = tween(10000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_progress"
    )

    // Dampen scale factor to transition between idle and active playing
    val activeScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.12f,
        animationSpec = tween(1000, easing = EaseInOutCubic),
        label = "active_scale"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(70.dp)
    ) {
        val width = size.width
        val height = size.height
        val spacing = 6.dp.toPx()
        val barWidth = (width - (spacing * (barCount - 1))) / barCount

        for (i in 0 until barCount) {
            // Determine dynamic height based on math calculations and time progress
            val phaseFactor = i.toDouble() * 0.45
            val timeOffset = if (isPlaying) waveAnimationProgress.toDouble() * 0.3 else 0.0
            
            // Layer various sine and cosine waves to simulate natural fluctuations
            val rawWaveValue1 = sin(timeOffset + phaseFactor) * 0.5 + 0.5
            val rawWaveValue2 = cos(timeOffset * 0.6 + phaseFactor * 1.5) * 0.3 + 0.3
            val rawWaveValue3 = sin(phaseFactor * 2.1) * 0.2 + 0.2
            
            val waveHeightRaw = (rawWaveValue1 + rawWaveValue2 + rawWaveValue3).coerceIn(0.1, 1.0)
            
            // Adjust height based on active/idle state scaling
            val finalBarHeight = (height * waveHeightRaw * activeScale).toFloat().coerceAtLeast(10f)

            // Dynamic purple-cyan gradient for each bar based on position
            val gradientBrush = Brush.verticalGradient(
                colors = listOf(
                    NeonCyan,
                    NeonPurple
                ),
                startY = (height - finalBarHeight) / 2,
                endY = (height + finalBarHeight) / 2
            )

            // Draw individual bar centered vertically
            drawRoundRect(
                brush = gradientBrush,
                topLeft = Offset(
                    x = i * (barWidth + spacing),
                    y = (height - finalBarHeight) / 2
                ),
                size = Size(
                    width = barWidth,
                    height = finalBarHeight
                ),
                cornerRadius = CornerRadius(barWidth / 2, barWidth / 2)
            )
        }
    }
}

package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import kotlinx.coroutines.isActive

@Composable
fun RotatingVinylDisc(
    modifier: Modifier = Modifier,
    isPlaying: Boolean = false
) {
    // Elegant frame-rate tick angle generator that maintains current position upon pause
    var angle by remember { mutableStateOf(0f) }

    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            while (isActive) {
                angle = (angle + 0.8f) % 360f
                kotlinx.coroutines.delay(16) // ~60fps tick
            }
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(240.dp)
            .clip(CircleShape)
            .background(Color(0xFF0D0E15))
            .border(
                width = 3.dp,
                brush = Brush.sweepGradient(
                    colors = listOf(NeonPurple, NeonCyan, NeonPurple)
                ),
                shape = CircleShape
            )
    ) {
        // Main vinyl canvas (renders outer grooves and center vinyl sticker label)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp)
                .rotate(angle)
        ) {
            val center = size.width / 2f
            val radius = size.width / 2f

            // Renders solid dark vinyl slate body
            drawCircle(
                color = Color(0xFF10111A),
                radius = radius
            )

            // Renders Concentric vinyl needle grooves
            val grooveCount = 8
            val grooveSpacing = radius * 0.65f / grooveCount
            for (i in 0..grooveCount) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.05f),
                    radius = radius - (i * grooveSpacing),
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // Glossy vinyl shine lines (simulated metallic/reflective look)
            drawArc(
                color = Color.White.copy(alpha = 0.03f),
                startAngle = -45f,
                sweepAngle = 30f,
                useCenter = true
            )
            drawArc(
                color = Color.White.copy(alpha = 0.03f),
                startAngle = 135f,
                sweepAngle = 30f,
                useCenter = true
            )

            // Center classic records catalog sticker base
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(NeonPurple, NeonCyan)
                ),
                radius = radius * 0.28f,
                center = centerOffset()
            )

            // Center spindle hole
            drawCircle(
                color = Color(0xFF07080C),
                radius = radius * 0.08f,
                center = centerOffset()
            )
        }

        // Center music icon overlay that stays balanced or participates in rotation
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.35f))
                .rotate(angle),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.MusicNote,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

// Helper to construct centered Offset
private fun androidx.compose.ui.graphics.drawscope.DrawScope.centerOffset(): Offset {
    return Offset(size.width / 2f, size.height / 2f)
}

package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Song
import com.example.player.RepeatMode
import com.example.ui.components.PulseWaveformVisualizer
import com.example.ui.components.RotatingVinylDisc
import com.example.ui.components.formatDuration
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    song: Song,
    isPlaying: Boolean,
    playbackPositionMs: Long,
    durationMs: Long,
    isFavorite: Boolean,
    repeatMode: RepeatMode,
    isShuffleEnabled: Boolean,
    onTogglePlay: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit,
    onMinimize: () -> Unit,
    sleepTimerRemaining: Long?,
    onSetSleepTimer: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    // Slider state helper to avoid continuous state-to-slider jitter during user scrubs
    var sliderScrubbingValue by remember { mutableStateOf<Float?>(null) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    
    val currentPosition = sliderScrubbingValue?.toLong() ?: playbackPositionMs
    val totalDuration = if (durationMs > 0) durationMs else 1L
    val progressFraction = currentPosition.toFloat() / totalDuration.toFloat()

    // Shuffle active indicators
    val shuffleColor by animateColorAsState(
        targetValue = if (isShuffleEnabled) NeonCyan else MutedSlate,
        label = "shuffle_glow"
    )

    // Repeat mode indicators
    val repeatColor by animateColorAsState(
        targetValue = if (repeatMode != RepeatMode.OFF) NeonPurple else MutedSlate,
        label = "repeat_glow"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0F0824), // deep cosmic violet peak
                        ObsidianDark,
                        Color(0xFF040B13)  // deep digital teal base
                    )
                )
            )
            .testTag("app_player_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onMinimize,
                    modifier = Modifier.testTag("player_minimize_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Minimize Player",
                        tint = IceWhite,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Text(
                    text = "NOW PLAYING",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    color = IceWhite.copy(alpha = 0.5f),
                    textAlign = TextAlign.Center
                )

                Box(modifier = Modifier.size(48.dp)) // Spacer to keep balanced visual center alignment
            }

            // Central spinning Vinyl element
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                RotatingVinylDisc(
                    modifier = Modifier.padding(vertical = 12.dp),
                    isPlaying = isPlaying
                )
            }

            // Info and equalizer spectrum panel
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Song details metadata
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = song.title,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = song.artist,
                            fontSize = 14.sp,
                            color = NeonCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    // Large quick heart button
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.testTag("player_favorite_toggle")
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Toggle Favorite",
                            tint = if (isFavorite) CrimsonFavorite else IceWhite,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Interactive Audio waves visualizer representation
                PulseWaveformVisualizer(
                    isPlaying = isPlaying,
                    barCount = 36
                )

                Spacer(modifier = Modifier.height(24.dp))

                // High fidelity scrubbing slider
                Slider(
                    value = currentPosition.toFloat(),
                    valueRange = 0f..totalDuration.toFloat(),
                    onValueChange = { value ->
                        sliderScrubbingValue = value
                    },
                    onValueChangeFinished = {
                        sliderScrubbingValue?.let {
                            onSeek(it.toLong())
                        }
                        sliderScrubbingValue = null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("playback_progress_slider"),
                    colors = SliderDefaults.colors(
                        activeTrackColor = NeonCyan,
                        inactiveTrackColor = Color.White.copy(alpha = 0.08f),
                        thumbColor = NeonCyan
                    )
                )

                // Slider duration labels (current elapsed / total rem)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatDuration(currentPosition),
                        fontSize = 11.sp,
                        color = MutedSlate,
                        fontWeight = FontWeight.Medium
                    )

                    Text(
                        text = formatDuration(totalDuration),
                        fontSize = 11.sp,
                        color = MutedSlate,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Player controllers grid
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Shuffle Button
                IconButton(
                    onClick = onToggleShuffle,
                    modifier = Modifier.testTag("player_shuffle_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = "Random Shuffle",
                        tint = shuffleColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                // Previous Button
                IconButton(
                    onClick = onSkipPrevious,
                    modifier = Modifier.testTag("player_prev_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Skip Previous",
                        tint = IceWhite,
                        modifier = Modifier.size(32.dp)
                    )
                }

                // Play / Pause glowing control button
                Surface(
                    onClick = onTogglePlay,
                    modifier = Modifier
                        .size(72.dp)
                        .border(
                            width = 2.dp,
                            brush = Brush.linearGradient(colors = listOf(NeonPurple, NeonCyan)),
                            shape = CircleShape
                        )
                        .testTag("player_play_pause_btn"),
                    color = Color(0xFF1E173C),
                    shape = CircleShape,
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                // Next Button
                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier.testTag("player_next_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Skip Next",
                        tint = IceWhite,
                        modifier = Modifier.size(32.dp)
                    )
                }

                // Repeat Mode Button
                IconButton(
                    onClick = onToggleRepeat,
                    modifier = Modifier.testTag("player_repeat_btn")
                ) {
                    Icon(
                        imageVector = when (repeatMode) {
                            RepeatMode.ONE -> Icons.Default.RepeatOne
                            else -> Icons.Default.Repeat
                        },
                        contentDescription = "Toggle Repeat Mode",
                        tint = repeatColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Sleep Timer (Hamburger menu icon) option
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { showSleepTimerDialog = true },
                    modifier = Modifier.testTag("player_sleep_timer_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "Sleep Timer Options Menu",
                            tint = if (sleepTimerRemaining != null) NeonCyan else IceWhite,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (sleepTimerRemaining != null) {
                                val mins = sleepTimerRemaining / 1000L / 60
                                val secs = (sleepTimerRemaining / 1000L) % 60
                                String.format("Ends in %02d:%02d", mins, secs)
                            } else {
                                "Sleep Timer"
                            },
                            color = if (sleepTimerRemaining != null) NeonCyan else IceWhite.copy(alpha = 0.8f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    if (showSleepTimerDialog) {
        AlertDialog(
            onDismissRequest = { showSleepTimerDialog = false },
            title = {
                Text(
                    text = "Configure Sleep Timer",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Choose a duration after which the music player should automatically stop playing.",
                        color = MutedSlate,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    val timerOptions = listOf(5, 15, 30, 45, 60)
                    timerOptions.forEach { minutes ->
                        Surface(
                            onClick = {
                                onSetSleepTimer(minutes)
                                showSleepTimerDialog = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (sleepTimerRemaining != null && (sleepTimerRemaining / 60000).toInt() == minutes) {
                                NeonPurple.copy(alpha = 0.25f)
                            } else {
                                CardSlate.copy(alpha = 0.5f)
                            },
                            border = androidx.compose.foundation.BorderStroke(
                                width = 1.dp,
                                color = if (sleepTimerRemaining != null && (sleepTimerRemaining / 60000).toInt() == minutes) NeonPurple else GlassBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$minutes Minutes",
                                    color = IceWhite,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 15.sp
                                )
                                if (sleepTimerRemaining != null && (sleepTimerRemaining / 60000).toInt() == minutes) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = NeonCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (sleepTimerRemaining != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            onClick = {
                                onSetSleepTimer(0) // Cancel
                                showSleepTimerDialog = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0x33FF3B30),
                            border = androidx.compose.foundation.BorderStroke(
                                width = 1.dp,
                                color = Color(0x66FF3B30)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Cancel Active Timer",
                                color = Color(0xFFFF453A),
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSleepTimerDialog = false }) {
                    Text("Close", color = NeonCyan, fontWeight = FontWeight.Bold)
                }
            },
            containerColor = LayerSurface,
            shape = RoundedCornerShape(28.dp)
        )
    }
}

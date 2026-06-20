package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Song
import com.example.ui.theme.*

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongTile(
    song: Song,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Glow border colors depending on active play status
    val borderColor by animateColorAsState(
        targetValue = if (isCurrent) NeonCyan.copy(alpha = 0.4f) else Color.Transparent,
        label = "tile_border"
    )

    val backgroundBrush = if (isCurrent) {
        Brush.linearGradient(
            colors = listOf(
                LayerSurface,
                Color(0xFF1B1630)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                CardSlate.copy(alpha = 0.45f),
                CardSlate.copy(alpha = 0.25f)
            )
        )
    }

    var showMenu by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onPlay,
                onLongClick = { showMenu = true }
            )
            .testTag("song_tile_${song.id}"),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .background(backgroundBrush)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Song visual indicator (glowing background or rotating notes)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isCurrent) {
                            Brush.linearGradient(colors = listOf(NeonPurple, NeonCyan))
                        } else {
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF1E2135), Color(0xFF121422))
                            )
                        }
                    )
            ) {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = if (isCurrent) ObsidianDark else NeonCyan,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            // Title and Artist
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = song.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isCurrent) NeonCyan else IceWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.artist,
                    fontSize = 12.sp,
                    color = if (isCurrent) IceWhite.copy(alpha = 0.8f) else MutedSlate,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            // Duration
            Text(
                text = formatDuration(song.durationMs),
                fontSize = 12.sp,
                color = MutedSlate,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            // Favorite heart toggle
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag("favorite_btn_${song.id}")
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = "Toggle Favorite",
                    tint = if (isFavorite) CrimsonFavorite else MutedSlate,
                    modifier = Modifier.size(20.dp)
                )
            }

            // More/Options anchor dropdown
            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.testTag("more_options_${song.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Song Options",
                        tint = MutedSlate,
                        modifier = Modifier.size(20.dp)
                    )
                }

                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    modifier = Modifier.background(LayerSurface)
                ) {
                    DropdownMenuItem(
                        text = { Text("Add to Playlist", color = IceWhite) },
                        leadingIcon = { Icon(Icons.Default.PlaylistAdd, contentDescription = null, tint = NeonCyan) },
                        onClick = {
                            showMenu = false
                            onAddToPlaylist()
                        }
                    )
                }
            }
        }
    }
}

// Helpers for elegant time conversions (mm:ss)
fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format("%02d:%02d", minutes, seconds)
}

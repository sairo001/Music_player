package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.MusicViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: MusicViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                var currentScreen by remember { mutableStateOf(Screen.SPLASH) }
                var isPlayerExpanded by remember { mutableStateOf(false) }

                Box(modifier = Modifier.fillMaxSize()) {
                    when (currentScreen) {
                        Screen.SPLASH -> {
                            SplashScreen(
                                onEnterApp = {
                                    currentScreen = Screen.LIBRARY
                                }
                            )
                        }
                        Screen.LIBRARY -> {
                            LibraryScreen(
                                viewModel = viewModel,
                                onExpandPlayer = {
                                    isPlayerExpanded = true
                                }
                            )
                        }
                    }

                    // Elegant slide-up sheet transition for the full immersive player overlay
                    AnimatedVisibility(
                        visible = isPlayerExpanded,
                        enter = slideInVertically(
                            initialOffsetY = { fullHeight -> fullHeight },
                            animationSpec = tween(400)
                        ) + fadeIn(),
                        exit = slideOutVertically(
                            targetOffsetY = { fullHeight -> fullHeight },
                            animationSpec = tween(400)
                        ) + fadeOut()
                    ) {
                        val currentSongState by viewModel.currentSong.collectAsState()
                        currentSongState?.let { activeSong ->
                            val isPlaying by viewModel.isPlaying.collectAsState()
                            val playbackPositionMs by viewModel.playbackPositionMs.collectAsState()
                            val durationMs by viewModel.durationMs.collectAsState()
                            val favoriteIds by viewModel.favoriteIds.collectAsState()
                            val repeatMode by viewModel.repeatMode.collectAsState()
                            val isShuffleEnabled by viewModel.isShuffleEnabled.collectAsState()
                            val sleepTimerRemaining by viewModel.sleepTimerRemaining.collectAsState()

                            PlayerScreen(
                                song = activeSong,
                                isPlaying = isPlaying,
                                playbackPositionMs = playbackPositionMs,
                                durationMs = durationMs,
                                isFavorite = favoriteIds.contains(activeSong.id),
                                repeatMode = repeatMode,
                                isShuffleEnabled = isShuffleEnabled,
                                onTogglePlay = { viewModel.togglePlayPause() },
                                onSkipPrevious = { viewModel.skipToPrevious() },
                                onSkipNext = { viewModel.skipToNext() },
                                onSeek = { pos -> viewModel.seekTo(pos) },
                                onToggleFavorite = { viewModel.toggleFavorite(activeSong) },
                                onToggleRepeat = { viewModel.toggleRepeat() },
                                onToggleShuffle = { viewModel.toggleShuffle() },
                                onMinimize = { isPlayerExpanded = false },
                                sleepTimerRemaining = sleepTimerRemaining,
                                onSetSleepTimer = { minutes -> viewModel.setSleepTimer(minutes) }
                            )
                        }
                    }
                }
            }
        }
    }
}

enum class Screen {
    SPLASH, LIBRARY
}

package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onEnterApp: () -> Unit
) {
    val context = LocalContext.current

    // States for animations
    var startFadeIn by remember { mutableStateOf(false) }
    var showPermissionPrompt by remember { mutableStateOf(false) }

    // Floating/Breathing animation for the logo
    val infiniteTransition = rememberInfiniteTransition(label = "logo_pulse")
    val logoScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logo_scale"
    )

    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )

    // Permission detection
    val storagePermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val isPermissionGranted = remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, storagePermission) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionsToRequest = remember {
        mutableListOf(storagePermission).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }

    val requestPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { resultMap ->
        isPermissionGranted.value = resultMap[storagePermission] == true
        // Move forward regardless of permission status so the app is NOT a dead end!
        // If not granted, the repository will automatically provide curated online streaming tracks!
        onEnterApp()
    }

    LaunchedEffect(key1 = true) {
        startFadeIn = true
        delay(1800) // Keep splash icon visible briefly
        if (isPermissionGranted.value) {
            onEnterApp()
        } else {
            requestPermissionLauncher.launch(permissionsToRequest)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        ObsidianDark,
                        Color(0xFF130926),
                        ObsidianDark
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visible = startFadeIn,
            enter = fadeIn(tween(1000)) + expandVertically(tween(800)),
            exit = fadeOut(tween(500))
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                // Glow Background underneath the logo icon
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(220.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(170.dp)
                            .graphicsLayer {
                                scaleX = logoScale * 1.15f
                                scaleY = logoScale * 1.15f
                                alpha = glowAlpha
                            }
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(NeonPurple, Color.Transparent)
                                ),
                                CircleShape
                            )
                    )

                    // Main App Icon Container
                    Card(
                        shape = RoundedCornerShape(40.dp),
                        modifier = Modifier
                            .size(140.dp)
                            .graphicsLayer {
                                scaleX = logoScale
                                scaleY = logoScale
                            }
                            .border(
                                width = 2.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(NeonPurple, NeonCyan)
                                ),
                                shape = RoundedCornerShape(40.dp)
                            )
                            .shadow(24.dp, RoundedCornerShape(40.dp)),
                        colors = CardDefaults.cardColors(containerColor = LayerSurface)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.music_player_icon),
                            contentDescription = "Music Player Logo",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))

                // Title header
                Text(
                    text = "NEON SOUNDS",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 4.sp,
                    color = Color.White,
                    modifier = Modifier.testTag("splash_title")
                )

                Text(
                    text = "HIGH-FIDELITY OFFLINE MUSIC",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 2.sp,
                    color = NeonCyan,
                    modifier = Modifier.padding(top = 8.dp)
                )

                Spacer(modifier = Modifier.height(48.dp))

                if (showPermissionPrompt && !isPermissionGranted.value) {
                    // Elevated Glassmorphism Panel for permission requests
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GlassBorder, RoundedCornerShape(24.dp)),
                        color = CardSlate.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Library Access Needed",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = IceWhite
                            )

                            Text(
                                text = "To scan and play your audio tracks stored on this device, we require local media storage access.",
                                fontSize = 13.sp,
                                color = MutedSlate,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 8.dp, bottom = 20.dp),
                                lineHeight = 18.sp
                            )

                            Button(
                                onClick = { requestPermissionLauncher.launch(permissionsToRequest) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("grant_permission_btn"),
                                colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.MusicNote, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Scan Device Music", fontWeight = FontWeight.Bold, color = Color.White)
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            TextButton(
                                onClick = { onEnterApp() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("skip_permission_btn")
                            ) {
                                Text(
                                    "Continue to Library",
                                    color = NeonCyan,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                } else {
                    CircularProgressIndicator(
                        color = NeonPurple,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
        }
    }
}

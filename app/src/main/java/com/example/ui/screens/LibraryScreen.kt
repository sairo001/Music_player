package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.model.Song
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.example.ui.components.MiniPlayer
import com.example.ui.components.SongTile
import com.example.ui.viewmodel.MusicViewModel
import com.example.ui.theme.*

enum class LibraryTab {
    ALL, PLAYLISTS, FAVORITES
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: MusicViewModel,
    onExpandPlayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Collecting states from the ViewModel
    val allSongs by viewModel.allSongsFlow.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val favoriteIds by viewModel.favoriteIds.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val isLocalOnlyFilter by viewModel.isLocalOnlyFilter.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()

    val currentSong by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val playbackPositionMs by viewModel.playbackPositionMs.collectAsState()
    val durationMs by viewModel.durationMs.collectAsState()

    val selectedPlaylistId by viewModel.selectedPlaylistId.collectAsState()
    val selectedPlaylistSongs by viewModel.selectedPlaylistSongs.collectAsState()

    // Screen-specific local flow controllers
    var currentTab by remember { mutableStateOf(LibraryTab.ALL) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var playlistNameInput by remember { mutableStateOf("") }
    
    // Song selected for insertion into playlist
    var songForPlaylistSelection by remember { mutableStateOf<Song?>(null) }

    val context = LocalContext.current
    val storagePermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionsToRequest = remember {
        mutableListOf(storagePermission).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }
    
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, storagePermission) == PackageManager.PERMISSION_GRANTED
        )
    }

    val requestPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { resultMap ->
        val isGranted = resultMap[storagePermission] == true
        hasPermission = isGranted
        if (isGranted) {
            viewModel.scanLocalMedia()
        }
    }

    // Automatically trigger scan once permission is verified or granted
    LaunchedEffect(key1 = hasPermission) {
        if (hasPermission) {
            viewModel.scanLocalMedia()
        }
    }

    // Dialog: Create Playlist
    if (showCreatePlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false; playlistNameInput = "" },
            title = { Text("Create New Playlist", color = IceWhite, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = playlistNameInput,
                    onValueChange = { playlistNameInput = it },
                    label = { Text("Playlist Name", color = MutedSlate) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("playlist_name_input"),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonPurple,
                        unfocusedBorderColor = GlassBorder,
                        focusedLabelColor = NeonPurple,
                        focusedTextColor = IceWhite,
                        unfocusedTextColor = IceWhite
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (playlistNameInput.isNotBlank()) {
                            viewModel.createPlaylist(playlistNameInput.trim())
                            showCreatePlaylistDialog = false
                            playlistNameInput = ""
                        }
                    },
                    modifier = Modifier.testTag("create_playlist_confirm"),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonPurple)
                ) {
                    Text("Create", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCreatePlaylistDialog = false; playlistNameInput = "" }
                ) {
                    Text("Cancel", color = NeonCyan)
                }
            },
            containerColor = LayerSurface,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.border(1.dp, GlassBorder, RoundedCornerShape(24.dp))
        )
    }

    // Dialog: Add Song to Playlist
    songForPlaylistSelection?.let { song ->
        Dialog(onDismissRequest = { songForPlaylistSelection = null }) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, GlassBorder, RoundedCornerShape(24.dp)),
                color = LayerSurface,
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(
                        text = "Add to Playlist",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = IceWhite
                    )
                    Text(
                        text = song.title,
                        fontSize = 13.sp,
                        color = NeonCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
                    )

                    if (playlists.isEmpty()) {
                        Text(
                            text = "No custom playlists created yet.",
                            fontSize = 13.sp,
                            color = MutedSlate,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                        ) {
                            items(playlists) { playlist ->
                                Surface(
                                    onClick = {
                                        viewModel.addSongToPlaylist(playlist.playlistId, song)
                                        songForPlaylistSelection = null
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .testTag("add_to_playlist_${playlist.playlistId}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = CardSlate.copy(alpha = 0.5f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.PlaylistPlay, contentDescription = null, tint = NeonPurple)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(playlist.name, color = IceWhite, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { songForPlaylistSelection = null }) {
                            Text("Cancel", color = NeonCyan)
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianDark),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianDark)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                // Header Bar Title & Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "NEON SPACE",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 2.sp,
                        color = Color.White
                    )

                    Row {
                        IconButton(
                            onClick = { viewModel.scanLocalMedia() },
                            modifier = Modifier.testTag("scan_music_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Scan Media",
                                tint = NeonCyan,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        if (currentTab == LibraryTab.PLAYLISTS) {
                            IconButton(
                                onClick = { showCreatePlaylistDialog = true },
                                modifier = Modifier.testTag("add_playlist_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "New Playlist",
                                    tint = NeonPurple,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }
                }

                // Dynamic Search Field
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.setSearchQuery(it) },
                    placeholder = { Text("Search songs, artists, albums...", color = MutedSlate, fontSize = 14.sp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .testTag("music_search_bar"),
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MutedSlate) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear", tint = MutedSlate)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = GlassBorder,
                        focusedLabelColor = NeonCyan,
                        focusedTextColor = IceWhite,
                        unfocusedTextColor = IceWhite,
                        focusedContainerColor = CardSlate.copy(alpha = 0.3f),
                        unfocusedContainerColor = CardSlate.copy(alpha = 0.3f)
                    )
                )

                // Tab Switchers row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    LibraryTab.values().forEach { tab ->
                        val isSelected = currentTab == tab
                        val tabTextColor by animateColorAsState(
                            targetValue = if (isSelected) NeonCyan else MutedSlate,
                            label = "tab_color"
                        )

                        Surface(
                            onClick = {
                                currentTab = tab
                                viewModel.selectPlaylist(null) // clear active playlist view when switching tabs
                            },
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp)
                                .testTag("tab_${tab.name}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) CardSlate.copy(alpha = 0.6f) else Color.Transparent
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 10.dp)
                            ) {
                                Text(
                                    text = when (tab) {
                                        LibraryTab.ALL -> "Library"
                                        LibraryTab.PLAYLISTS -> "Playlists"
                                        LibraryTab.FAVORITES -> "Favorites"
                                    },
                                    color = tabTextColor,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            currentSong?.let { song ->
                val progressFraction = if (durationMs > 0) playbackPositionMs.toFloat() / durationMs.toFloat() else 0f
                MiniPlayer(
                    song = song,
                    isPlaying = isPlaying,
                    onTogglePlay = { viewModel.togglePlayPause() },
                    onSkipNext = { viewModel.skipToNext() },
                    onClick = onExpandPlayer,
                    progressFraction = progressFraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianDark)
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                // local-only toggle bar for "Library" tab
                if (currentTab == LibraryTab.ALL && selectedPlaylistId == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isLocalOnlyFilter) "Displaying: Device Files" else "Displaying: All Tracks",
                            fontSize = 12.sp,
                            color = MutedSlate,
                            fontWeight = FontWeight.Medium
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { viewModel.toggleLocalOnlyFilter() }
                        ) {
                            Text(
                                "Local Only",
                                fontSize = 12.sp,
                                color = if (isLocalOnlyFilter) NeonCyan else MutedSlate,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            Switch(
                                checked = isLocalOnlyFilter,
                                onCheckedChange = { viewModel.toggleLocalOnlyFilter() },
                                modifier = Modifier
                                    .scale(0.8f)
                                    .testTag("local_filter_switch"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = NeonCyan,
                                    checkedTrackColor = NeonCyan.copy(alpha = 0.3f),
                                    uncheckedThumbColor = MutedSlate,
                                    uncheckedTrackColor = Color.White.copy(alpha = 0.08f)
                                )
                            )
                        }
                    }
                }

                // Dynamic body depending on Tab state
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (isScanning) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = NeonCyan)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("Scanning media files...", color = MutedSlate, fontSize = 13.sp)
                            }
                        }
                    } else {
                        when (currentTab) {
                            LibraryTab.ALL -> {
                                if (selectedPlaylistId != null) {
                                    // Viewing a Playlist tracklist
                                    val activePlaylist = playlists.firstOrNull { it.playlistId == selectedPlaylistId }
                                    PlaylistDetailView(
                                        playlistName = activePlaylist?.name ?: "Playlist",
                                        playlistSongs = selectedPlaylistSongs,
                                        favoriteIds = favoriteIds,
                                        onBack = { viewModel.selectPlaylist(null) },
                                        onPlaySong = { song -> viewModel.playSong(song, selectedPlaylistSongs) },
                                        onToggleFavorite = { song -> viewModel.toggleFavorite(song) },
                                        onRemoveFromPlaylist = { song ->
                                            selectedPlaylistId?.let { pid ->
                                                viewModel.removeSongFromPlaylist(pid, song.id)
                                            }
                                        }
                                    )
                                } else {
                                    // Regular Songs Library
                                    if (!hasPermission) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Card(
                                                shape = RoundedCornerShape(24.dp),
                                                modifier = Modifier
                                                    .size(160.dp)
                                                    .border(1.dp, GlassBorder, RoundedCornerShape(24.dp)),
                                                colors = CardDefaults.cardColors(containerColor = LayerSurface)
                                            ) {
                                                Image(
                                                    painter = painterResource(id = R.drawable.music_cover_banner),
                                                    contentDescription = null,
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(24.dp))
                                            Text(
                                                text = "Storage Permission Required",
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = IceWhite,
                                                textAlign = TextAlign.Center
                                            )
                                            Text(
                                                text = "To access and display all songs stored on your device, please grant local storage media access permission.",
                                                fontSize = 13.sp,
                                                color = MutedSlate,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(top = 8.dp, start = 12.dp, end = 12.dp),
                                                lineHeight = 18.sp
                                            )
                                            Spacer(modifier = Modifier.height(20.dp))
                                            Button(
                                                onClick = { requestPermissionLauncher.launch(permissionsToRequest) },
                                                colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.testTag("library_grant_permission_btn")
                                            ) {
                                                Icon(Icons.Default.MusicNote, contentDescription = null)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Grant Permission", color = Color.White, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    } else if (allSongs.isEmpty()) {
                                        EmptyStatePlaceholder(
                                            title = "No Tracks Available",
                                            description = "We couldn't locate any music tracks on this device. Click Scan to search again."
                                        )
                                    } else {
                                        LazyColumn(
                                            contentPadding = PaddingValues(bottom = 90.dp, start = 16.dp, end = 16.dp),
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            items(allSongs) { song ->
                                                SongTile(
                                                    song = song,
                                                    isCurrent = currentSong?.id == song.id,
                                                    isPlaying = isPlaying,
                                                    isFavorite = favoriteIds.contains(song.id),
                                                    onPlay = { viewModel.playSong(song, allSongs) },
                                                    onToggleFavorite = { viewModel.toggleFavorite(song) },
                                                    onAddToPlaylist = { songForPlaylistSelection = song }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            LibraryTab.PLAYLISTS -> {
                                if (playlists.isEmpty()) {
                                    EmptyStatePlaceholder(
                                        title = "No Playlists",
                                        description = "Your playlist collection is currently empty. Click the '+' icon at the top right to start crafting your first custom sound list."
                                    )
                                } else {
                                    LazyColumn(
                                        contentPadding = PaddingValues(bottom = 90.dp, start = 16.dp, end = 16.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        items(playlists) { playlist ->
                                            PlaylistCard(
                                                name = playlist.name,
                                                onSelect = { viewModel.selectPlaylist(playlist.playlistId); currentTab = LibraryTab.ALL },
                                                onDelete = { viewModel.deletePlaylist(playlist.playlistId) },
                                                modifier = Modifier.testTag("playlist_card_${playlist.playlistId}")
                                            )
                                        }
                                    }
                                }
                            }

                            LibraryTab.FAVORITES -> {
                                val favoriteSongs = allSongs.filter { favoriteIds.contains(it.id) }
                                if (favoriteSongs.isEmpty()) {
                                    EmptyStatePlaceholder(
                                        title = "No Favorites Yet",
                                        description = "Tracks you love will appear here. Click the heart icon beside any song to mark it as a favorite."
                                    )
                                } else {
                                    LazyColumn(
                                        contentPadding = PaddingValues(bottom = 90.dp, start = 16.dp, end = 16.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        items(favoriteSongs) { song ->
                                            SongTile(
                                                song = song,
                                                isCurrent = currentSong?.id == song.id,
                                                isPlaying = isPlaying,
                                                isFavorite = true,
                                                onPlay = { viewModel.playSong(song, favoriteSongs) },
                                                onToggleFavorite = { viewModel.toggleFavorite(song) },
                                                onAddToPlaylist = { songForPlaylistSelection = song }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

        }
    }
}

// Custom scale extension helper
private fun Modifier.scale(scale: Float): Modifier = this.graphicsLayer {
    scaleX = scale
    scaleY = scale
}

@Composable
fun PlaylistCard(
    name: String,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onSelect,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp)),
        color = CardSlate.copy(alpha = 0.45f)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.linearGradient(colors = listOf(NeonPurple, NeonCyan))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.PlaylistPlay, contentDescription = null, tint = ObsidianDark)
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column {
                    Text(name, color = IceWhite, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Text("Custom Playlist", color = MutedSlate, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                }
            }

            IconButton(onClick = onDelete) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Playlist", tint = CrimsonFavorite)
            }
        }
    }
}

@Composable
fun PlaylistDetailView(
    playlistName: String,
    playlistSongs: List<Song>,
    favoriteIds: List<String>,
    onBack: () -> Unit,
    onPlaySong: (Song) -> Unit,
    onToggleFavorite: (Song) -> Unit,
    onRemoveFromPlaylist: (Song) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPaddingWorkaround = false)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("playlist_back_btn")) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = IceWhite)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                playlistName,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = NeonCyan,
                modifier = Modifier.testTag("playlist_title")
            )
        }

        if (playlistSongs.isEmpty()) {
            EmptyStatePlaceholder(
                title = "No Tracks",
                description = "This playlist has no songs added yet. Return to the Library tab and click the options dots beside any song to add it here."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 90.dp, start = 16.dp, end = 16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(playlistSongs) { song ->
                    SongTile(
                        song = song,
                        isCurrent = false,
                        isPlaying = false,
                        isFavorite = favoriteIds.contains(song.id),
                        onPlay = { onPlaySong(song) },
                        onToggleFavorite = { onToggleFavorite(song) },
                        onAddToPlaylist = {},
                        modifier = Modifier.testTag("playlist_song_${song.id}")
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyStatePlaceholder(
    title: String,
    description: String
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // High fidelity illustration/artwork background
        Card(
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .size(160.dp)
                .border(1.dp, GlassBorder, RoundedCornerShape(24.dp)),
            colors = CardDefaults.cardColors(containerColor = LayerSurface)
        ) {
            Image(
                painter = painterResource(id = R.drawable.music_cover_banner),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = IceWhite,
            textAlign = TextAlign.Center
        )

        Text(
            text = description,
            fontSize = 13.sp,
            color = MutedSlate,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, start = 12.dp, end = 12.dp),
            lineHeight = 18.sp
        )
    }
}

// Workaround function for padding inside child screens
private fun Modifier.padding(innerPaddingWorkaround: Boolean): Modifier = this

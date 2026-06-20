package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MusicRepository
import com.example.model.Song
import com.example.player.MusicPlayerController
import com.example.player.RepeatMode
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MusicRepository(application)

    // Player forwarding flows
    val currentSong = MusicPlayerController.currentSong
    val isPlaying = MusicPlayerController.isPlaying
    val playbackPositionMs = MusicPlayerController.playbackPositionMs
    val durationMs = MusicPlayerController.durationMs
    val currentQueue = MusicPlayerController.currentQueue
    val repeatMode = MusicPlayerController.repeatMode
    val isShuffleEnabled = MusicPlayerController.isShuffleEnabled
    val sleepTimerRemaining = MusicPlayerController.sleepTimerRemaining

    // Search and filters
    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _isLocalOnlyFilter = MutableStateFlow(false)
    val isLocalOnlyFilter = _isLocalOnlyFilter.asStateFlow()

    // Scanned and loaded tracks state
    private val _isScanning = MutableStateFlow(false)
    val isScanning = _isScanning.asStateFlow()

    private val _localSongs = MutableStateFlow<List<Song>>(emptyList())
    val localSongs = _localSongs.asStateFlow()

    val allSongsFlow = combine(_localSongs, _searchQuery, _isLocalOnlyFilter) { local, query, _ ->
        var list = local
        if (query.isNotBlank()) {
            list = list.filter {
                it.title.contains(query, ignoreCase = true) ||
                        it.artist.contains(query, ignoreCase = true) ||
                        it.album.contains(query, ignoreCase = true)
            }
        }
        list
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Database persistent playlists & favorites
    val playlists = repository.getPlaylistsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteIds = repository.getFavoriteIdsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Currently viewed playlist tracks
    private val _selectedPlaylistId = MutableStateFlow<Long?>(null)
    val selectedPlaylistId = _selectedPlaylistId.asStateFlow()

    val selectedPlaylistSongs = _selectedPlaylistId.flatMapLatest { id ->
        if (id != null) repository.getPlaylistSongsFlow(id)
        else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        // Initialize player engine singleton with application context
        MusicPlayerController.init(application)
        scanLocalMedia()
    }

    fun scanLocalMedia() {
        viewModelScope.launch {
            _isScanning.value = true
            try {
                // Read MediaStore
                val localItems = repository.loadLocalSongs()
                _localSongs.value = localItems
            } catch (e: Exception) {
                _localSongs.value = emptyList()
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleLocalOnlyFilter() {
        _isLocalOnlyFilter.value = !_isLocalOnlyFilter.value
    }

    // --- FAVORITES ACTIONS ---
    fun toggleFavorite(song: Song) {
        val favIds = favoriteIds.value
        val isFav = favIds.contains(song.id)
        viewModelScope.launch {
            if (isFav) {
                repository.removeFavorite(song.id)
            } else {
                repository.addFavorite(song.id)
            }
        }
    }

    // --- PLAYLIST ACTIONS ---
    fun createPlaylist(name: String) {
        viewModelScope.launch {
            repository.createPlaylist(name)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            if (_selectedPlaylistId.value == playlistId) {
                _selectedPlaylistId.value = null
            }
        }
    }

    fun addSongToPlaylist(playlistId: Long, song: Song) {
        viewModelScope.launch {
            repository.addSongToPlaylist(playlistId, song)
        }
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: String) {
        viewModelScope.launch {
            repository.removeSongFromPlaylist(playlistId, songId)
        }
    }

    fun selectPlaylist(playlistId: Long?) {
        _selectedPlaylistId.value = playlistId
    }

    // --- PLAYER ACTION FORWARDERS ---
    fun playSong(song: Song, queue: List<Song>) {
        val index = queue.indexOfFirst { it.id == song.id }
        if (index != -1) {
            MusicPlayerController.playSongAt(index, queue)
        } else {
            // If the song is not in the provided queue, append or start standalone
            MusicPlayerController.playSongAt(0, listOf(song) + queue)
        }
    }

    fun togglePlayPause() {
        MusicPlayerController.togglePlayPause()
    }

    fun skipToNext() {
        MusicPlayerController.skipToNext()
    }

    fun skipToPrevious() {
        MusicPlayerController.skipToPrevious()
    }

    fun seekTo(positionMs: Long) {
        MusicPlayerController.seekTo(positionMs)
    }

    fun toggleShuffle() {
        MusicPlayerController.toggleShuffle()
    }

    fun toggleRepeat() {
        MusicPlayerController.toggleRepeat()
    }

    fun setSleepTimer(minutes: Int) {
        MusicPlayerController.setSleepTimer(minutes)
    }
}

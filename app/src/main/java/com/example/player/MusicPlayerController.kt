package com.example.player

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.PowerManager
import android.util.Log
import com.example.model.Song
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException

enum class RepeatMode {
    OFF, ONE, ALL
}

object MusicPlayerController : MediaPlayer.OnCompletionListener, MediaPlayer.OnErrorListener {
    private const val TAG = "MusicPlayerController"

    private var mediaPlayer: MediaPlayer? = null
    private var appContext: Context? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    // UI Observable States
    private val _currentSong = MutableStateFlow<Song?>(null)
    val currentSong = _currentSong.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying = _isPlaying.asStateFlow()

    private val _playbackPositionMs = MutableStateFlow(0L)
    val playbackPositionMs = _playbackPositionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs = _durationMs.asStateFlow()

    private val _currentQueue = MutableStateFlow<List<Song>>(emptyList())
    val currentQueue = _currentQueue.asStateFlow()

    private val _currentIndex = MutableStateFlow(-1)
    val currentIndex = _currentIndex.asStateFlow()

    private val _repeatMode = MutableStateFlow(RepeatMode.ALL)
    val repeatMode = _repeatMode.asStateFlow()

    private val _isShuffleEnabled = MutableStateFlow(false)
    val isShuffleEnabled = _isShuffleEnabled.asStateFlow()

    // Original unshuffled queue to support restoration of previous queue indices when toggle shuffle
    private var originalQueue: List<Song> = emptyList()

    private var progressJob: Job? = null
    private var isPreparing = false

    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        setupMediaPlayer()
    }

    private fun setupMediaPlayer() {
        if (mediaPlayer == null) {
            mediaPlayer = MediaPlayer().apply {
                setWakeMode(appContext, PowerManager.PARTIAL_WAKE_LOCK)
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setOnCompletionListener(this@MusicPlayerController)
                setOnErrorListener(this@MusicPlayerController)
            }
        }
    }

    fun playSongAt(index: Int, queue: List<Song>) {
        if (queue.isEmpty()) return
        
        _currentQueue.value = queue
        if (!_isShuffleEnabled.value) {
            originalQueue = queue
        }
        
        val clampedIndex = index.coerceIn(0, queue.size - 1)
        _currentIndex.value = clampedIndex
        val song = queue[clampedIndex]
        _currentSong.value = song
        
        playSong(song)
    }

    private fun playSong(song: Song) {
        _isPlaying.value = true
        isPreparing = true
        appContext?.let { startService(it) }
        setupMediaPlayer()
        
        try {
            mediaPlayer?.apply {
                reset()
                if (song.uri.startsWith("content://")) {
                    appContext?.let { ctx ->
                        setDataSource(ctx, android.net.Uri.parse(song.uri))
                    } ?: setDataSource(song.uri)
                } else {
                    setDataSource(song.uri)
                }
                prepareAsync()
                setOnPreparedListener { mp ->
                    isPreparing = false
                    try {
                        mp.isLooping = (_repeatMode.value == RepeatMode.ONE)
                        _durationMs.value = song.durationMs.takeIf { it > 0 } ?: mp.duration.toLong()
                        if (_isPlaying.value) {
                            mp.start()
                            _playbackPositionMs.value = 0L
                            startProgressTracker()
                            Log.d(TAG, "Started playing: ${song.title}")
                        } else {
                            Log.d(TAG, "Not starting player because playback was paused while preparing: ${song.title}")
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error starting mediaPlayer in prepared callback: ${e.message}")
                    }
                }
            }
        } catch (e: IOException) {
            isPreparing = false
            Log.e(TAG, "Error setting data source: ${e.message}", e)
            skipToNext()
        } catch (e: Exception) {
            isPreparing = false
            Log.e(TAG, "Unknown error playing song: ${e.message}", e)
            skipToNext()
        }
    }

    fun togglePlayPause() {
        if (mediaPlayer == null) {
            val queue = _currentQueue.value
            if (queue.isNotEmpty()) {
                val idx = if (_currentIndex.value != -1) _currentIndex.value else 0
                playSongAt(idx, queue)
            }
            return
        }
        val player = mediaPlayer!!
        if (isPlaying.value) {
            _isPlaying.value = false
            progressJob?.cancel()
            try {
                if (player.isPlaying) {
                    player.pause()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error pausing media player in togglePlayPause: ${e.message}")
            }
        } else {
            if (_currentIndex.value == -1 && _currentQueue.value.isNotEmpty()) {
                playSongAt(0, _currentQueue.value)
            } else {
                _isPlaying.value = true
                if (isPreparing) {
                    Log.d(TAG, "Preparing progress; onPrepared will play automatically")
                    return
                }
                try {
                    player.start()
                    startProgressTracker()
                    appContext?.let { startService(it) }
                } catch (e: Exception) {
                    Log.e(TAG, "Error resuming media player: ${e.message}")
                    // Fallback play active song if it got desynced
                    _currentSong.value?.let { active ->
                        playSong(active)
                    }
                }
            }
        }
    }

    fun skipToNext() {
        val queue = _currentQueue.value
        if (queue.isEmpty()) return

        val nextIndex = when (_repeatMode.value) {
            RepeatMode.ONE -> _currentIndex.value
            else -> {
                val index = _currentIndex.value + 1
                if (index >= queue.size) {
                    if (_repeatMode.value == RepeatMode.ALL) 0 else -1
                } else {
                    index
                }
            }
        }

        if (nextIndex != -1) {
            playSongAt(nextIndex, queue)
        } else {
            // End of queue reached, stop playback
            appContext?.let { stop(it) }
        }
    }

    fun skipToPrevious() {
        val player = mediaPlayer ?: return
        // If current song is played more than 3 seconds, restart it. Otherwise, go to previous song
        if (player.currentPosition > 3000) {
            seekTo(0L)
            return
        }

        val queue = _currentQueue.value
        if (queue.isEmpty()) return

        var prevIndex = _currentIndex.value - 1
        if (prevIndex < 0) {
            prevIndex = if (_repeatMode.value == RepeatMode.ALL) queue.size - 1 else 0
        }

        playSongAt(prevIndex, queue)
    }

    fun seekTo(positionMs: Long) {
        mediaPlayer?.let { player ->
            try {
                player.seekTo(positionMs.toInt())
                _playbackPositionMs.value = positionMs
            } catch (e: Exception) {
                Log.e(TAG, "Error seeking: ${e.message}")
            }
        }
    }

    fun toggleShuffle() {
        val queue = _currentQueue.value
        if (queue.isEmpty()) return

        val currentEnabled = !_isShuffleEnabled.value
        _isShuffleEnabled.value = currentEnabled

        val currentActiveSong = _currentSong.value

        if (currentEnabled) {
            // Save original queue
            originalQueue = ArrayList(queue)
            
            // Shuffle queue but keep current song at first index, or just shuffle and find new index
            val shuffled = originalQueue.shuffled()
            _currentQueue.value = shuffled
            currentActiveSong?.let { active ->
                val newIndex = shuffled.indexOf(active)
                if (newIndex != -1) {
                    _currentIndex.value = newIndex
                }
            }
        } else {
            // Restore original queue
            _currentQueue.value = originalQueue
            currentActiveSong?.let { active ->
                val origIndex = originalQueue.indexOf(active)
                if (origIndex != -1) {
                    _currentIndex.value = origIndex
                }
            }
        }
    }

    fun toggleRepeat() {
        val newMode = when (_repeatMode.value) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        _repeatMode.value = newMode
        mediaPlayer?.isLooping = (newMode == RepeatMode.ONE)
    }

    private fun startProgressTracker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                if (_isPlaying.value) {
                    try {
                        mediaPlayer?.let { mp ->
                            if (mp.isPlaying) {
                                _playbackPositionMs.value = mp.currentPosition.toLong()
                            }
                        }
                    } catch (e: Exception) {
                        // Media player released or not ready
                    }
                }
                delay(250)
            }
        }
    }

    override fun onCompletion(mp: MediaPlayer?) {
        scope.launch {
            if (_repeatMode.value == RepeatMode.ONE) {
                seekTo(0L)
                mediaPlayer?.start()
                _isPlaying.value = true
                startProgressTracker()
            } else {
                skipToNext()
            }
        }
    }

    override fun onError(mp: MediaPlayer?, what: Int, extra: Int): Boolean {
        Log.e(TAG, "MediaPlayer error: what=$what, extra=$extra")
        _isPlaying.value = false
        progressJob?.cancel()
        // Try skipping to the next song to recover gracefully
        scope.launch {
            skipToNext()
        }
        return true
    }

    private fun startService(context: Context) {
        val startIntent = Intent(context, MusicService::class.java)
        context.startForegroundService(startIntent)
    }

    fun stop(context: Context) {
        mediaPlayer?.let {
            try {
                if (it.isPlaying) {
                    it.stop()
                }
                it.reset()
            } catch (e: Exception) {
                Log.e(TAG, "Error stopping media player: ${e.message}")
            }
        }
        _isPlaying.value = false
        _playbackPositionMs.value = 0L
        progressJob?.cancel()

        val stopIntent = Intent(context, MusicService::class.java)
        context.stopService(stopIntent)
    }

    fun pauseOnly() {
        _isPlaying.value = false
        progressJob?.cancel()
        try {
            if (mediaPlayer?.isPlaying == true) {
                mediaPlayer?.pause()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error pausing in pauseOnly: ${e.message}")
        }
    }

    fun resumeOnly() {
        if (isPreparing) {
            Log.d(TAG, "resumeOnly ignored because player is preparing")
            return
        }
        mediaPlayer?.let {
            try {
                it.start()
                _isPlaying.value = true
                startProgressTracker()
                appContext?.let { ctx -> startService(ctx) }
            } catch (e: Exception) {
                Log.e(TAG, "Error starting in resumeOnly: ${e.message}")
                // Fallback play active song if desynced
                _currentSong.value?.let { active ->
                    playSong(active)
                }
            }
        }
    }

    private val _sleepTimerRemaining = MutableStateFlow<Long?>(null)
    val sleepTimerRemaining = _sleepTimerRemaining.asStateFlow()

    private var sleepTimerJob: Job? = null

    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _sleepTimerRemaining.value = null
            return
        }
        _sleepTimerRemaining.value = minutes * 60 * 1000L
        sleepTimerJob = scope.launch {
            while (isActive) {
                delay(1000)
                val current = _sleepTimerRemaining.value ?: break
                if (current <= 1000L) {
                    _sleepTimerRemaining.value = null
                    appContext?.let { stop(it) } ?: pauseOnly()
                    break
                } else {
                    _sleepTimerRemaining.value = current - 1000L
                }
            }
        }
    }
}

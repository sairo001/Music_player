package com.example.player

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import android.os.IBinder
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.model.Song
import kotlinx.coroutines.*
import com.example.R

class MusicService : Service() {

    companion object {
        const val CHANNEL_ID = "com.music.player.channel"
        const val NOTIFICATION_ID = 404
        
        const val ACTION_PLAY = "com.example.player.PLAY"
        const val ACTION_PAUSE = "com.example.player.PAUSE"
        const val ACTION_NEXT = "com.example.player.NEXT"
        const val ACTION_PREVIOUS = "com.example.player.PREVIOUS"
        const val ACTION_STOP = "com.example.player.STOP"
    }

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var isBound = false
    private lateinit var mediaSession: MediaSessionCompat

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()

        // Set up MediaSessionCompat to modernise status bar media control integration
        mediaSession = MediaSessionCompat(this, "MusicService").apply {
            isActive = true
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() {
                    MusicPlayerController.resumeOnly()
                }

                override fun onPause() {
                    MusicPlayerController.pauseOnly()
                }

                override fun onSkipToNext() {
                    MusicPlayerController.skipToNext()
                }

                override fun onSkipToPrevious() {
                    MusicPlayerController.skipToPrevious()
                }

                override fun onStop() {
                    MusicPlayerController.stop(this@MusicService)
                    stopSelf()
                }
            })
        }
        
        // Observe changes in player state to update notification reactively
        serviceScope.launch {
            launch {
                MusicPlayerController.currentSong.collect { song ->
                    if (song != null) {
                        updateNotification(song, MusicPlayerController.isPlaying.value)
                    }
                }
            }
            launch {
                MusicPlayerController.isPlaying.collect { isPlaying ->
                    val song = MusicPlayerController.currentSong.value
                    if (song != null) {
                        updateNotification(song, isPlaying)
                    } else if (!isPlaying) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                    }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> {
                MusicPlayerController.resumeOnly()
            }
            ACTION_PAUSE -> {
                MusicPlayerController.pauseOnly()
            }
            ACTION_NEXT -> {
                MusicPlayerController.skipToNext()
            }
            ACTION_PREVIOUS -> {
                MusicPlayerController.skipToPrevious()
            }
            ACTION_STOP -> {
                MusicPlayerController.stop(this)
                stopSelf()
                return START_NOT_STICKY
            }
        }

        // Guarantee startForeground is called immediately on start with current or placeholder song to satisfy OS constraints
        val activeSong = MusicPlayerController.currentSong.value
        if (activeSong != null) {
            updateNotification(activeSong, MusicPlayerController.isPlaying.value)
        } else {
            val placeholderSong = Song("temp_id", "Sounds Loading...", "Music Player", "", 0L, "", false)
            updateNotification(placeholderSong, false)
        }

        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? {
        isBound = true
        return null
    }

    override fun onUnbind(intent: Intent?): Boolean {
        isBound = false
        return super.onUnbind(intent)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Music Playback"
            val descriptionText = "Notification control for music playback"
            val importance = NotificationManager.IMPORTANCE_LOW // Low so it doesn't make sound
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
                setShowBadge(false)
            }
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(song: Song, isPlaying: Boolean) {
        val pendingIntentFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }

        // Open App on notification body tap
        val clickIntent = Intent(this, MainActivity::class.java)
        val clickPendingIntent = PendingIntent.getActivity(this, 0, clickIntent, pendingIntentFlag)

        // Notification Actions
        val prevIntent = Intent(this, MusicService::class.java).apply { action = ACTION_PREVIOUS }
        val prevPendingIntent = PendingIntent.getService(this, 1, prevIntent, pendingIntentFlag)

        val playPauseActionIntent = Intent(this, MusicService::class.java).apply {
            action = if (isPlaying) ACTION_PAUSE else ACTION_PLAY
        }
        val playPausePendingIntent = PendingIntent.getService(this, 2, playPauseActionIntent, pendingIntentFlag)

        val nextIntent = Intent(this, MusicService::class.java).apply { action = ACTION_NEXT }
        val nextPendingIntent = PendingIntent.getService(this, 3, nextIntent, pendingIntentFlag)

        val stopIntent = Intent(this, MusicService::class.java).apply { action = ACTION_STOP }
        val stopPendingIntent = PendingIntent.getService(this, 4, stopIntent, pendingIntentFlag)

        val playPauseIcon = if (isPlaying) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }

        val largeIconBitmap = try {
            BitmapFactory.decodeResource(resources, R.drawable.music_player_icon)
        } catch (e: Exception) {
            null
        }

        // Update MediaSession state so lockscreen/status bar player widget updates synchronized
        val pbState = PlaybackStateCompat.Builder()
            .setActions(
                PlaybackStateCompat.ACTION_PLAY or
                PlaybackStateCompat.ACTION_PAUSE or
                PlaybackStateCompat.ACTION_PLAY_PAUSE or
                PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                PlaybackStateCompat.ACTION_STOP
            )
            .setState(
                if (isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED,
                MusicPlayerController.playbackPositionMs.value,
                1.0f
            ).build()
        mediaSession.setPlaybackState(pbState)

        // Set metadata details on mediaSession so OS media controls can query track attributes
        val metadata = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, song.title)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, song.artist)
            .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, song.album)
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, if (song.durationMs > 0) song.durationMs else -1L)
            .apply {
                if (largeIconBitmap != null) {
                    putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, largeIconBitmap)
                }
            }
            .build()
        mediaSession.setMetadata(metadata)

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setLargeIcon(largeIconBitmap)
            .setContentTitle(song.title)
            .setContentText(song.artist)
            .setContentIntent(clickPendingIntent)
            .setOngoing(isPlaying)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setStyle(
                androidx.media.app.NotificationCompat.MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
                    .setShowCancelButton(true)
                    .setCancelButtonIntent(stopPendingIntent)
            )
            .addAction(android.R.drawable.ic_media_previous, "Previous", prevPendingIntent)
            .addAction(playPauseIcon, if (isPlaying) "Pause" else "Play", playPausePendingIntent)
            .addAction(android.R.drawable.ic_media_next, "Next", nextPendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPendingIntent)
            .build()

        if (isPlaying) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } else {
            // Decouple from foreground service when paused so modern Android doesn't get confused and loop/redeliver intents,
            // but keep the notification shown using notify() so the user can see and tap play.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_DETACH)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(false)
            }
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.notify(NOTIFICATION_ID, notification)
        }
    }

    override fun onDestroy() {
        if (::mediaSession.isInitialized) {
            mediaSession.release()
        }
        serviceScope.cancel()
        super.onDestroy()
    }
}

package com.audioplayer.tunecamusicdownloader

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import com.audioplayer.tunecamusicdownloader.data.model.Song
import androidx.media.app.NotificationCompat as MediaNotificationCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.combine
import java.net.URL

class MusicNotificationService : Service() {
    companion object {
        const val NOTIFICATION_ID = 1001
        const val CHANNEL_ID = "music_player_channel"
        const val ACTION_PLAY_PAUSE = "action_play_pause"
        const val ACTION_NEXT = "action_next"
        const val ACTION_PREVIOUS = "action_previous"
        const val ACTION_STOP = "action_stop"
    }

    private lateinit var notificationManager: NotificationManager
    private var mediaSession: MediaSession? = null
    private lateinit var musicPlayerViewModel: MusicPlayerViewModel
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannel()
        musicPlayerViewModel = ViewModelHolder.viewModel ?: run {
            MusicPlayerViewModel(applicationContext as Application, MusicRepository.getInstance(applicationContext))
        }
        mediaSession = MediaSession.Builder(
            this, musicPlayerViewModel.playerController!!.exoPlayer
        ).build()
        startForeground(NOTIFICATION_ID, createFallbackNotification())
        setupObservers()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> musicPlayerViewModel.togglePlayPause()
            ACTION_NEXT -> musicPlayerViewModel.playNext()
            ACTION_PREVIOUS -> musicPlayerViewModel.playPrevious()
            ACTION_STOP -> {
                musicPlayerViewModel.cancelCurrentPlayback()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        musicPlayerViewModel.cancelCurrentPlayback()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Music Player",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Music Player Controls"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun setupObservers() {
        serviceScope.launch {
            combine(
                musicPlayerViewModel.currentSong,
                musicPlayerViewModel.isPlaying
            ) { song, isPlaying ->
                song to isPlaying
            }.collect { (song, isPlaying) ->
                updateNotification(song, isPlaying)
            }
        }
    }

    private fun createFallbackNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Music Player")
            .setContentText("No song playing")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .build()
    }

    private fun updateNotification(song: Song?, isPlaying: Boolean) {
        if (song == null) {
            val fallback = createFallbackNotification()
            startForeground(NOTIFICATION_ID, fallback)
            notificationManager.notify(NOTIFICATION_ID, fallback)
            return
        }

        serviceScope.launch {
            val thumbnail = loadThumbnailBitmapAsync(song.thumbnailUrl)
            notificationManager.cancel(NOTIFICATION_ID)
            val notification = createNotification(song, isPlaying, thumbnail)
            startForeground(NOTIFICATION_ID, notification)
            notificationManager.notify(NOTIFICATION_ID, notification)
        }
    }

    @OptIn(UnstableApi::class)
    private fun createNotification(song: Song, isPlaying: Boolean, thumbnail: Bitmap? = null): Notification {
        val playPauseIcon = if (isPlaying)
            android.R.drawable.ic_media_pause
        else
            android.R.drawable.ic_media_play
        val playPauseText = if (isPlaying) "Pause" else "Play"

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_music_note)
            .setContentTitle(song.title)
            .setContentText(song.artist)
            .setLargeIcon(thumbnail)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(createContentIntent())
            .setDeleteIntent(createDeleteIntent())
            .addAction(R.drawable.ic_skip_previous, "Previous", createActionIntent(ACTION_PREVIOUS))
            .addAction(playPauseIcon, playPauseText, createActionIntent(ACTION_PLAY_PAUSE))
            .addAction(R.drawable.ic_skip_next, "Next", createActionIntent(ACTION_NEXT))

        return mediaSession?.let { session ->
            builder.setStyle(
                MediaNotificationCompat.MediaStyle()
                    .setMediaSession(session.sessionCompatToken)
                    .setShowActionsInCompactView(0, 1, 2,3,4) // Previous, Play/Pause, Next
                    .setShowCancelButton(true)
                    .setCancelButtonIntent(createDeleteIntent())
            ).build()
        } ?: builder.build()
    }

    private suspend fun loadThumbnailBitmapAsync(thumbnailUrl: String): Bitmap? {
        return withContext(Dispatchers.IO) {
            try {
                if (thumbnailUrl.isNotEmpty()) {
                    val url = URL(thumbnailUrl)
                    val connection = url.openConnection()
                    connection.doInput = true
                    connection.connect()
                    val inputStream = connection.getInputStream()
                    BitmapFactory.decodeStream(inputStream)
                } else {
                    null
                }
            } catch (e: Exception) {
                Log.e("MusicNotificationService", "Failed to load thumbnail: ${e.message}")
                null
            }
        }
    }

    private fun createContentIntent(): PendingIntent {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        } ?: Intent(this, MainActivity::class.java)
        return PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createDeleteIntent(): PendingIntent {
        val stopIntent = Intent(this, MusicNotificationService::class.java).apply {
            action = ACTION_STOP
        }
        return PendingIntent.getService(
            this,
            0,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createActionIntent(action: String): PendingIntent {
        val intent = Intent(this, MusicNotificationService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            action.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    override fun onDestroy() {
        mediaSession?.release()
        serviceScope.cancel()
        super.onDestroy()
    }
}
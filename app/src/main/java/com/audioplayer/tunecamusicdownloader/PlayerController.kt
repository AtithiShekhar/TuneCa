package com.audioplayer.tunecamusicdownloader

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch


class ExoPlayerController(context: Context) {
    val exoPlayer: ExoPlayer = ExoPlayer.Builder(context).build()
    private var positionUpdateJob: Job? = null
    private val coroutineScope = CoroutineScope(Dispatchers.Main)

    var onPrepared: ((Int) -> Unit)? = null
    var onCompletion: (() -> Unit)? = null
    var onError: ((String) -> Unit)? = null
    var onPositionUpdate: ((Int) -> Unit)? = null
    var onPlaybackStateChanged: ((Boolean) -> Unit)? = null
    var onBuffering: ((Boolean) -> Unit)? = null

    init {
        exoPlayer.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_READY -> {
                        onBuffering?.invoke(false)
                        onPrepared?.invoke(exoPlayer.duration.toInt())
                        startPositionUpdates()
                    }
                    Player.STATE_ENDED -> {
                        onBuffering?.invoke(false)
                        stopPositionUpdates()
                        onCompletion?.invoke()
                    }
                    Player.STATE_BUFFERING -> {
                        onBuffering?.invoke(true)
                        onPlaybackStateChanged?.invoke(false)
                    }
                    Player.STATE_IDLE -> {
                        onBuffering?.invoke(false)
                        stopPositionUpdates()
                        onPlaybackStateChanged?.invoke(false)
                    }
                }
            }
            override fun onPlayerError(error: PlaybackException) {
                onBuffering?.invoke(false)
                onError?.invoke(error.message ?: "Unknown playback error")
                stopPositionUpdates()
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                onPlaybackStateChanged?.invoke(isPlaying)
                if (isPlaying) {
                    startPositionUpdates()
                } else {
                    stopPositionUpdates()
                }
            }
        })
    }

    private fun startPositionUpdates() {
        positionUpdateJob?.cancel()
        positionUpdateJob = coroutineScope.launch {
            while (true) {
                if (exoPlayer.isPlaying) {
                    onPositionUpdate?.invoke(exoPlayer.currentPosition.toInt())
                }
                delay(1000L)
            }
        }
    }

    private fun stopPositionUpdates() {
        positionUpdateJob?.cancel()
    }

    fun prepareAsync(streamUrl: String) {
        val mediaItem = MediaItem.fromUri(streamUrl)
        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.prepare()
    }

    fun start() {
        exoPlayer.play()
    }

    fun pause() {
        exoPlayer.pause()
    }

    fun seekTo(position: Int) {
        exoPlayer.seekTo(position.toLong())
    }

    fun setVolume(volume: Float) {
        exoPlayer.volume = volume
    }

    fun setPlaybackSpeed(speed: Float) {
        exoPlayer.setPlaybackParameters(androidx.media3.common.PlaybackParameters(speed))
    }

    fun release() {
        stopPositionUpdates()
        exoPlayer.release()
        coroutineScope.cancel()
    }
}
package com.datawaves.musicapp

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.datawaves.musicapp.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

class MusicPlayerViewModel(
    application: Application,
    val musicRepository: MusicRepository
) : AndroidViewModel(application) {
    enum class RepeatMode { OFF, ALL, ONE }

    var playerController: ExoPlayerController? = null
    private var currentStreamUrl: String? = null
    private val _currentSong = MutableStateFlow<Song?>(null)
    val currentSong: StateFlow<Song?> = _currentSong.asStateFlow()
    private val _playlist = MutableStateFlow<List<Song>>(emptyList())
    val playlist: StateFlow<List<Song>> = _playlist.asStateFlow()
    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()
    private val _currentPosition = MutableStateFlow(0)
    val currentPosition: StateFlow<Int> = _currentPosition.asStateFlow()
    private val _duration = MutableStateFlow(0)
    val duration: StateFlow<Int> = _duration.asStateFlow()
    private val _downloadError = MutableStateFlow<String?>(null)
    val downloadError: StateFlow<String?> = _downloadError.asStateFlow()
    private val _isDownloading = MutableStateFlow(false)
    val isDownloading: StateFlow<Boolean> = _isDownloading.asStateFlow()
    private val _downloadProgress = MutableStateFlow(0f)
    val downloadProgress: StateFlow<Float> = _downloadProgress.asStateFlow()
    private val _isDownloaded = MutableStateFlow(false)
    val isDownloaded: StateFlow<Boolean> = _isDownloaded.asStateFlow()
    private val _isShuffleEnabled = MutableStateFlow(false)
    val isShuffleEnabled: StateFlow<Boolean> = _isShuffleEnabled.asStateFlow()
    private val _repeatMode = MutableStateFlow(RepeatMode.OFF)
    val repeatMode: StateFlow<RepeatMode> = _repeatMode.asStateFlow()
    private val _volume = MutableStateFlow(1.0f)
    val volume: StateFlow<Float> = _volume.asStateFlow()
    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()
    private var currentIndex = -1
    private var retryCount = 0
    private val maxRetries = 3

    init {
        playerController = ExoPlayerController(getApplication()).apply {
            onPrepared = { duration ->
                _duration.value = duration
                _isLoading.value = false
                start()
            }
            onCompletion = {
                when (_repeatMode.value) {
                    RepeatMode.ONE -> playSong(_currentSong.value!!, _playlist.value)
                    RepeatMode.ALL -> playNext()
                    RepeatMode.OFF -> {
                        if (currentIndex < _playlist.value.size - 1) {
                            playNext()
                        } else {
                            _isPlaying.value = false
                            playerController?.pause()
                        }
                    }
                }
            }
            onError = { error ->
                _isLoading.value = false
                _isPlaying.value = false
                viewModelScope.launch {
                    _currentSong.value?.let { song ->
                        if (retryCount < maxRetries) {
                            retryCount++
                            musicRepository.invalidateStreamUrlCache(song.videoUrl)
                            playSong(song, _playlist.value)
                        } else {
                            _downloadError.value = "Playback failed after $maxRetries attempts: $error"
                            retryCount = 0
                        }
                    }
                }
            }
            onPositionUpdate = { position ->
                _currentPosition.value = position
            }
            onPlaybackStateChanged = { isPlaying ->
                _isPlaying.value = isPlaying
            }
        }
        setupCollectors()
    }

    private fun setupCollectors() {
        viewModelScope.launch {
            musicRepository.downloadProgress.collect { progressMap ->
                _currentSong.value?.id?.let { songId ->
                    progressMap[songId]?.let { progress ->
                        _downloadProgress.value = progress
                        _isDownloading.value = progress < 1f
                        if (progress >= 1f) {
                            _isDownloading.value = false
                            val localPath = musicRepository.getLocalSongPath(songId)
                            _isDownloaded.value = localPath != null && File(localPath).exists()
                        }
                    }
                }
            }
        }
    }

    fun playSong(song: Song, playlist: List<Song>) {
        viewModelScope.launch {
            _isLoading.value = true
            _downloadError.value = null
            _currentSong.value = song
            _playlist.value = if (_isShuffleEnabled.value) playlist.shuffled() else playlist
            currentIndex = _playlist.value.indexOfFirst { it.id == song.id }
            val localPath = musicRepository.getLocalSongPath(song.id)
            _isDownloaded.value = localPath != null && File(localPath).exists()
            updateNotificationService()
            playAudioStream(song)
        }
    }

    private fun updateNotificationService() {
        val intent = Intent(getApplication(), MusicNotificationService::class.java)
        intent.action = "UPDATE_NOTIFICATION"
        getApplication<Application>().startService(intent)
    }

    private suspend fun playAudioStream(song: Song) {
        val localPath = musicRepository.getLocalSongPath(song.id)
        if (localPath != null && File(localPath).exists() && File(localPath).length() > 0) {
            playAudioStream(localPath)
            return
        }
        if (!isNetworkAvailable()) {
            _isLoading.value = false
            _isPlaying.value = false
            _downloadError.value = "No internet connection and no local file available"
            return
        }
        val streamResult = withTimeoutOrNull(10000L) {
            musicRepository.getStreamUrl(song.videoUrl)
        }
        when {
            streamResult == null -> {
                _isLoading.value = false
                _isPlaying.value = false
                _downloadError.value = "Stream URL request timed out"
            }
            streamResult.isSuccess -> {
                currentStreamUrl = streamResult.getOrNull()
                currentStreamUrl?.let { url ->
                    playerController?.prepareAsync(url)
                } ?: run {
                    _isLoading.value = false
                    _isPlaying.value = false
                    _downloadError.value = "Failed to retrieve stream URL"
                }
            }
            streamResult.isFailure -> {
                _isLoading.value = false
                _isPlaying.value = false
                _downloadError.value = "Failed to get stream URL: ${streamResult.exceptionOrNull()?.message}"
            }
        }
    }

    private fun playAudioStream(streamUrl: String) {
        playerController?.prepareAsync(streamUrl)
    }

    private fun isNetworkAvailable(): Boolean {
        val connectivityManager = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun cancelCurrentPlayback() {
        playerController?.pause()
        _isPlaying.value = false
        _currentPosition.value = 0
        _isLoading.value = false
    }

    fun downloadCurrentSong() {
        _currentSong.value?.let { song ->
            viewModelScope.launch(Dispatchers.IO) {
                _isDownloading.value = true
                _downloadError.value = null
                var attempt = 0
                while (attempt < maxRetries) {
                    val result = musicRepository.downloadSong(song)
                    if (result.isSuccess) {
                        _isDownloaded.value = true
                        _isDownloading.value = false
                        return@launch
                    }
                    attempt++
                    if (attempt == maxRetries) {
                        _isDownloading.value = false
                        _downloadError.value = "Download failed after $maxRetries attempts: ${result.exceptionOrNull()?.message}"
                    }
                    kotlinx.coroutines.delay(1000L)
                }
            }
        }
    }

    fun togglePlayPause() {
        if (_isPlaying.value) {
            playerController?.pause()
        } else {
            playerController?.start()
        }
    }

    fun seekTo(position: Int) {
        playerController?.seekTo(position)
    }

    fun setVolume(volume: Float) {
        _volume.value = volume.coerceIn(0f, 1f)
        playerController?.setVolume(_volume.value)
    }

    fun setPlaybackSpeed(speed: Float) {
        _playbackSpeed.value = speed.coerceIn(0.5f, 2.0f)
        playerController?.setPlaybackSpeed(_playbackSpeed.value)
    }

    fun toggleShuffle() {
        _isShuffleEnabled.value = !_isShuffleEnabled.value
        if (_isShuffleEnabled.value) {
            _playlist.value = _playlist.value.shuffled()
            currentIndex = _playlist.value.indexOfFirst { it.id == _currentSong.value?.id }
        } else {
            _playlist.value = _playlist.value.sortedBy { it.id }
            currentIndex = _playlist.value.indexOfFirst { it.id == _currentSong.value?.id }
        }
    }

    fun toggleRepeatMode() {
        _repeatMode.value = when (_repeatMode.value) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
    }

    fun playNext() {
        viewModelScope.launch {
            if (_isShuffleEnabled.value) {
                val nextIndex = (0 until _playlist.value.size).random()
                if (nextIndex != currentIndex && _playlist.value.isNotEmpty()) {
                    currentIndex = nextIndex
                    _currentSong.value = _playlist.value[currentIndex]
                    _isLoading.value = true
                    val localPath = musicRepository.getLocalSongPath(_currentSong.value!!.id)
                    _isDownloaded.value = localPath != null && File(localPath).exists()
                    playAudioStream(_currentSong.value!!)
                }
            } else if (currentIndex < _playlist.value.size - 1) {
                currentIndex++
                _currentSong.value = _playlist.value[currentIndex]
                _isLoading.value = true
                val localPath = musicRepository.getLocalSongPath(_currentSong.value!!.id)
                _isDownloaded.value = localPath != null && File(localPath).exists()
                playAudioStream(_currentSong.value!!)
            } else if (_repeatMode.value == RepeatMode.ALL) {
                currentIndex = 0
                _currentSong.value = _playlist.value[currentIndex]
                _isLoading.value = true
                val localPath = musicRepository.getLocalSongPath(_currentSong.value!!.id)
                _isDownloaded.value = localPath != null && File(localPath).exists()
                playAudioStream(_currentSong.value!!)
            } else {
                _isPlaying.value = false
                playerController?.pause()
            }
        }
    }

    fun playPrevious() {
        viewModelScope.launch {
            if (_isShuffleEnabled.value) {
                val prevIndex = (0 until _playlist.value.size).random()
                if (prevIndex != currentIndex && _playlist.value.isNotEmpty()) {
                    currentIndex = prevIndex
                    _currentSong.value = _playlist.value[currentIndex]
                    _isLoading.value = true
                    val localPath = musicRepository.getLocalSongPath(_currentSong.value!!.id)
                    _isDownloaded.value = localPath != null && File(localPath).exists()
                    playAudioStream(_currentSong.value!!)
                }
            } else if (currentIndex > 0) {
                currentIndex--
                _currentSong.value = _playlist.value[currentIndex]
                _isLoading.value = true
                val localPath = musicRepository.getLocalSongPath(_currentSong.value!!.id)
                _isDownloaded.value = localPath != null && File(localPath).exists()
                playAudioStream(_currentSong.value!!)
            } else if (_repeatMode.value == RepeatMode.ALL) {
                currentIndex = _playlist.value.size - 1
                _currentSong.value = _playlist.value[currentIndex]
                _isLoading.value = true
                val localPath = musicRepository.getLocalSongPath(_currentSong.value!!.id)
                _isDownloaded.value = localPath != null && File(localPath).exists()
                playAudioStream(_currentSong.value!!)
            } else {
                _isPlaying.value = false
                playerController?.pause()
            }
        }
    }

    override fun onCleared() {
        playerController?.release()
        super.onCleared()
    }
}

class MusicPlayerViewModelFactory(
    private val application: Application,
    private val musicRepository: MusicRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MusicPlayerViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MusicPlayerViewModel(application, musicRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class") } }
package com.audioplayer.tunecamusicdownloader

import android.app.Application
import android.content.Context
import android.content.Intent
import android.media.audiofx.Equalizer
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.util.Log
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.audioplayer.tunecamusicdownloader.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.coroutines.cancellation.CancellationException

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
    private val _isInitialLoading = MutableStateFlow(true)
    val isInitialLoading: StateFlow<Boolean> = _isInitialLoading.asStateFlow()
    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()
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
    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()
    private var equalizer: Equalizer? = null
    private val _equalizerBandLevels = MutableStateFlow<List<Int>>(emptyList())
    val equalizerBandLevels: StateFlow<List<Int>> = _equalizerBandLevels.asStateFlow()
    private val _equalizerBandFrequencies = MutableStateFlow<List<String>>(emptyList())
    val equalizerBandFrequencies: StateFlow<List<String>> = _equalizerBandFrequencies.asStateFlow()
    private val _equalizerLevelRange = MutableStateFlow<IntArray>(intArrayOf(-1500, 1500))
    val equalizerLevelRange: StateFlow<IntArray> = _equalizerLevelRange.asStateFlow()
    private val _searchResults = MutableStateFlow<List<Song>>(emptyList())
    val searchResults: StateFlow<List<Song>> = _searchResults.asStateFlow()
    private val _allSongs = MutableStateFlow<List<Song>>(emptyList())
    val allSongs: StateFlow<List<Song>> = _allSongs.asStateFlow()
    private val _trendingSongs = MutableStateFlow<List<Song>>(emptyList())
    val trendingSongs: StateFlow<List<Song>> = _trendingSongs.asStateFlow()
    private var currentIndex = -1
    private var retryCount = 0
    private val maxRetries = 3
    private var downloadJob: kotlinx.coroutines.Job? = null
    val recentSongs = mutableListOf<Song>().also { list ->
        _recentSongs = MutableStateFlow(list) }
    init {
        playerController = ExoPlayerController(getApplication()).apply {
            onPrepared = { duration ->
                _duration.value = duration
                _isLoading.value = false
                _isBuffering.value = false
                initializeEqualizer()
                start() }
            onCompletion = {
                when (_repeatMode.value) {
                    RepeatMode.ONE -> playSong(_currentSong.value!!, _playlist.value)
                    RepeatMode.ALL -> playNext()
                    RepeatMode.OFF -> {
                        if (currentIndex < _playlist.value.size - 1) {
                            playNext()
                        } else {
                            _isPlaying.value = false
                            playerController?.pause() } } } }
            onError = { error ->
                _isLoading.value = false
                _isBuffering.value = false
                _isPlaying.value = false
                viewModelScope.launch {
                    _currentSong.value?.let { song ->
                        if (retryCount < maxRetries) {
                            retryCount++
                            musicRepository.invalidateStreamUrlCache(song.videoUrl)
                            playSong(song, _playlist.value)
                        } else {
                            _downloadError.value = "Playback failed after $maxRetries attempts: $error"
                            retryCount = 0 } } } }
            onPositionUpdate = { position ->
                _currentPosition.value = position
            }
            onPlaybackStateChanged = { isPlaying ->
                _isPlaying.value = isPlaying
                _isBuffering.value = false }
            onBuffering = { isBuffering ->
                _isBuffering.value = isBuffering } }
        setupCollectors() }

    private fun setupCollectors() {
        viewModelScope.launch {
            musicRepository.downloadProgress.collect { progressMap ->
                _currentSong.value?.id?.let { songId ->
                    val progress = progressMap[songId] ?: 0f
                    _downloadProgress.value = progress
                    _isDownloading.value = progress > 0f && progress < 1f

                    if (progress >= 1f) {
                        _isDownloading.value = false
                        _downloadError.value = null
                        val localPath = musicRepository.getLocalSongPath(songId)
                        _isDownloaded.value = localPath != null && File(localPath).exists() && File(localPath).length() > 1024
                    } else if (progress == 0f) {
                        _isDownloading.value = false
                    }
                }
            }

            musicRepository.downloadedSongs.collect { songs ->
                _currentSong.value?.let { current ->
                    _isDownloaded.value = songs.any { it.id == current.id }
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun initializeEqualizer() {
        try {
            playerController?.exoPlayer?.audioSessionId?.let { audioSessionId ->
                equalizer?.release()
                equalizer = Equalizer(0, audioSessionId).apply {
                    enabled = true
                    val numBands = numberOfBands.toInt()
                    val bandLevels = mutableListOf<Int>()
                    val bandFrequencies = mutableListOf<String>()
                    for (i in 0 until numBands) {
                        bandLevels.add(getBandLevel(i.toShort()).toInt())
                        val freqRange = getBandFreqRange(i.toShort())
                        bandFrequencies.add("${freqRange[0] / 1000}Hz - ${freqRange[1] / 1000}Hz")
                    }
                    _equalizerBandLevels.value = bandLevels
                    _equalizerBandFrequencies.value = bandFrequencies
                    _equalizerLevelRange.value = bandLevelRange.map { it.toInt() }.toIntArray() } }
        } catch (e: Exception) {
            _downloadError.value = "Failed to initialize equalizer: ${e.message}" } }

    fun setEqualizerBandLevel(band: Int, level: Int) {
        try {
            equalizer?.setBandLevel(band.toShort(), level.toShort())
            val updatedLevels = _equalizerBandLevels.value.toMutableList()
            updatedLevels[band] = level
            _equalizerBandLevels.value = updatedLevels
        } catch (e: Exception) {
            _downloadError.value = "Failed to set equalizer band level: ${e.message}" } }


    private var _recentSongs = MutableStateFlow<List<Song>>(emptyList())
    val recentSongsState: StateFlow<List<Song>> = _recentSongs.asStateFlow()
    fun playSong(song: Song, playlist: List<Song>) {
        viewModelScope.launch {
            _isLoading.value = true
            _isBuffering.value = false
            _downloadError.value = null
            _currentSong.value = song
            _playlist.value = if (_isShuffleEnabled.value) playlist.shuffled() else playlist
            currentIndex = _playlist.value.indexOfFirst { it.id == song.id }
            val localPath = musicRepository.getLocalSongPath(song.id)
            _isDownloaded.value = localPath != null && File(localPath).exists()
            updateNotificationService()
            playAudioStream(song)
            val updatedRecentSongs = _recentSongs.value.toMutableList().apply {
                removeAll { it.id == song.id }
                add(0, song)
            }
            _recentSongs.value = updatedRecentSongs.take(10)
        } }

    private fun updateNotificationService() {
        val intent = Intent(getApplication(), MusicNotificationService::class.java)
        intent.action = "UPDATE_NOTIFICATION"
        getApplication<Application>().startService(intent) }
    private fun isNetworkAvailable(): Boolean {
        val connectivityManager = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val network = connectivityManager.activeNetwork ?: return false
            val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } else {
            @Suppress("DEPRECATION")
            val networkInfo = connectivityManager.activeNetworkInfo ?: return false
            networkInfo.isConnected } }
    private suspend fun playAudioStream(song: Song) {
        val localPath = musicRepository.getLocalSongPath(song.id)
        if (localPath != null && File(localPath).exists() && File(localPath).length() > 0) {
            if (currentStreamUrl != localPath) {
                playAudioStream(localPath)
            } else {
                playerController?.start()
            }
            return
        }
        if (!isNetworkAvailable()) {
            _isLoading.value = false
            _isPlaying.value = false
            _downloadError.value = "No internet connection and no local file available"
            return }
        val streamResult = withTimeoutOrNull(10000L) {
            musicRepository.getStreamUrl(song.videoUrl) }
        when {
            streamResult == null -> {
                _isLoading.value = false
                _isPlaying.value = false
                _downloadError.value = "Stream URL request timed out" }
            streamResult.isSuccess -> {
                val newStreamUrl = streamResult.getOrNull()
                if (newStreamUrl != null && newStreamUrl != currentStreamUrl) {
                    currentStreamUrl = newStreamUrl
                    playAudioStream(newStreamUrl)
                } else if (newStreamUrl == currentStreamUrl) {
                    playerController?.start()
                } else {
                    _isLoading.value = false
                    _isPlaying.value = false
                    _downloadError.value = "Failed to retrieve stream URL" } }
            streamResult.isFailure -> {
                _isLoading.value = false
                _isPlaying.value = false
                _downloadError.value = "Failed to get stream URL: ${streamResult.exceptionOrNull()?.message}" } } }
    private fun playAudioStream(streamUrl: String) {
        playerController?.prepareAsync(streamUrl) }
    fun resumePlayback() {
        playerController?.start() }
    fun cancelCurrentPlayback() {
        playerController?.pause()
        _isPlaying.value = false
        _isBuffering.value = false
        _currentPosition.value = 0
        _isLoading.value = false }
    fun downloadCurrentSong() {
        _currentSong.value?.let { song ->
            if (downloadJob?.isActive == true) {
                downloadJob?.cancel()
            }

            downloadJob = viewModelScope.launch(Dispatchers.IO) {
                try {
                    _isDownloading.value = true
                    _downloadError.value = null
                    _downloadProgress.value = 0f

                    val result = musicRepository.downloadSong(song)

                    if (result.isSuccess) {
                        _isDownloaded.value = true
                        _isDownloading.value = false
                        _downloadError.value = null
                        _downloadProgress.value = 0f
                        musicRepository.refreshDownloadedSongs()
                    } else {
                        _isDownloading.value = false
                        _downloadError.value = "Download failed: ${result.exceptionOrNull()?.message}"
                        _downloadProgress.value = 0f
                        musicRepository.clearDownloadProgress(song.id)
                    }
                } catch (e: CancellationException) {
                    _isDownloading.value = false
                    _downloadProgress.value = 0f
                    musicRepository.clearDownloadProgress(song.id)
                } catch (e: Exception) {
                    _isDownloading.value = false
                    _downloadError.value = "Download error: ${e.message}"
                    _downloadProgress.value = 0f
                    musicRepository.clearDownloadProgress(song.id) } } } }
    fun cancelDownload() {
        _currentSong.value?.let { song ->
            downloadJob?.cancel()
            downloadJob = null

            _isDownloading.value = false
            _downloadProgress.value = 0f
            _downloadError.value = null

            musicRepository.clearDownloadProgress(song.id)

            viewModelScope.launch(Dispatchers.IO) {
                try {
                    val file = File(getApplication<Application>().filesDir, "songs/${song.id}.m4a")
                    if (file.exists()) {
                        file.delete()
                    }
                    musicRepository.removeDownloadedSong(song.id)
                } catch (e: Exception) {
                    Log.e("MusicPlayerViewModel", "Error cancelling download: ${e.message}") } } } }
    fun resetDownloadStateForSong(songId: String) {
        viewModelScope.launch {
            val localPath = musicRepository.getLocalSongPath(songId)
            _isDownloaded.value = localPath != null && File(localPath).exists() && File(localPath).length() > 1024
            if (!_isDownloaded.value) {
                _isDownloading.value = false
                _downloadProgress.value = 0f
                _downloadError.value = null
                musicRepository.clearDownloadProgress(songId) }
            Log.d("MusicPlayerViewModel", "Reset download state for $songId: isDownloaded=${_isDownloaded.value}") } }

    fun getLocalSongPath(songId: String): String? {
        val file = File(getApplication<Application>().filesDir, "songs/$songId.m4a")
        return if (file.exists() && file.length() > 1024) file.absolutePath else null
    }


    fun togglePlayPause() {
        if (_isPlaying.value) {
            playerController?.pause()
        } else {
            playerController?.start() } }
    fun seekTo(position: Int) {
        _isBuffering.value = true
        _isLoading.value = true
        playerController?.seekTo(position)
        viewModelScope.launch {
            playerController?.exoPlayer?.addListener(object : androidx.media3.common.Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == androidx.media3.common.Player.STATE_READY || playbackState == androidx.media3.common.Player.STATE_ENDED) {
                        _isBuffering.value = false
                        _isLoading.value = false
                        playerController?.exoPlayer?.removeListener(this) } }
                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    _isBuffering.value = false
                    _isLoading.value = false
                    _downloadError.value = "Seek failed: ${error.message}"
                    playerController?.exoPlayer?.removeListener(this) } }) } }
    fun setVolume(volume: Float) {
        _volume.value = volume.coerceIn(0f, 1f)
        playerController?.setVolume(_volume.value) }
    fun setPlaybackSpeed(speed: Float) {
        _playbackSpeed.value = speed.coerceIn(0.5f, 2.0f)
        playerController?.setPlaybackSpeed(_playbackSpeed.value) }
    fun toggleShuffle() {
        _isShuffleEnabled.value = !_isShuffleEnabled.value
        if (_isShuffleEnabled.value) {
            _playlist.value = _playlist.value.shuffled()
            currentIndex = _playlist.value.indexOfFirst { it.id == _currentSong.value?.id }
        } else {
            _playlist.value = _playlist.value.sortedBy { it.id }
            currentIndex = _playlist.value.indexOfFirst { it.id == _currentSong.value?.id } } }
    fun toggleRepeatMode() {
        _repeatMode.value = when (_repeatMode.value) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF } }
    fun playNext() {
        viewModelScope.launch {
            if (_isShuffleEnabled.value) {
                val nextIndex = (0 until _playlist.value.size).random()
                if (nextIndex != currentIndex && _playlist.value.isNotEmpty()) {
                    currentIndex = nextIndex
                    _currentSong.value = _playlist.value[currentIndex]
                    _isLoading.value = true
                    _isBuffering.value = false
                    val localPath = musicRepository.getLocalSongPath(_currentSong.value!!.id)
                    _isDownloaded.value = localPath != null && File(localPath).exists()
                    playAudioStream(_currentSong.value!!) }
            } else if (currentIndex < _playlist.value.size - 1) {
                currentIndex++
                _currentSong.value = _playlist.value[currentIndex]
                _isLoading.value = true
                _isBuffering.value = false
                val localPath = musicRepository.getLocalSongPath(_currentSong.value!!.id)
                _isDownloaded.value = localPath != null && File(localPath).exists()
                playAudioStream(_currentSong.value!!)
            } else if (_repeatMode.value == RepeatMode.ALL) {
                currentIndex = 0
                _currentSong.value = _playlist.value[currentIndex]
                _isLoading.value = true
                _isBuffering.value = false
                val localPath = musicRepository.getLocalSongPath(_currentSong.value!!.id)
                _isDownloaded.value = localPath != null && File(localPath).exists()
                playAudioStream(_currentSong.value!!)
            } else {
                _isPlaying.value = false
                playerController?.pause() } } }
    fun playPrevious() {
        viewModelScope.launch {
            if (_isShuffleEnabled.value) {
                val prevIndex = (0 until _playlist.value.size).random()
                if (prevIndex != currentIndex && _playlist.value.isNotEmpty()) {
                    currentIndex = prevIndex
                    _currentSong.value = _playlist.value[currentIndex]
                    _isLoading.value = true
                    _isBuffering.value = false
                    val localPath = musicRepository.getLocalSongPath(_currentSong.value!!.id)
                    _isDownloaded.value = localPath != null && File(localPath).exists()
                    playAudioStream(_currentSong.value!!) }
            } else if (currentIndex > 0) {
                currentIndex--
                _currentSong.value = _playlist.value[currentIndex]
                _isLoading.value = true
                _isBuffering.value = false
                val localPath = musicRepository.getLocalSongPath(_currentSong.value!!.id)
                _isDownloaded.value = localPath != null && File(localPath).exists()
                playAudioStream(_currentSong.value!!)
            } else if (_repeatMode.value == RepeatMode.ALL) {
                currentIndex = _playlist.value.size - 1
                _currentSong.value = _playlist.value[currentIndex]
                _isLoading.value = true
                _isBuffering.value = false
                val localPath = musicRepository.getLocalSongPath(_currentSong.value!!.id)
                _isDownloaded.value = localPath != null && File(localPath).exists()
                playAudioStream(_currentSong.value!!)
            } else {
                _isPlaying.value = false
                playerController?.pause() } } }
    fun loadInitialSongs() {
        if (_allSongs.value.isEmpty() && _trendingSongs.value.isEmpty()) {
            viewModelScope.launch {
                _isInitialLoading.value = true
                _errorMessage.value = null
                try {
                    val result = musicRepository.getTrendingSongs()
                    result.onSuccess { songs ->
                        _trendingSongs.value = songs
                        _allSongs.value = songs
                    }.onFailure { error ->
                        _errorMessage.value = "Failed to load songs: ${error.message}" }
                } catch (e: Exception) {
                    _errorMessage.value = "Unexpected error: ${e.message}"
                } finally {
                    _isInitialLoading.value = false } } } }
    fun searchSongs(query: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            try {
                val result = musicRepository.searchSongs(query)
                result.onSuccess { songs ->
                    _searchResults.value = songs
                }.onFailure { error ->
                    _searchResults.value = emptyList()
                    _errorMessage.value = "Search error: ${error.message}" }
            } catch (e: Exception) {
                _searchResults.value = emptyList()
                _errorMessage.value = "Search error: ${e.message}"
            } finally {
                _isLoading.value = false } } }
    fun clearSearchResults() {
        _searchResults.value = emptyList()
        _errorMessage.value = null }
    fun clearError() {
        _errorMessage.value = null }
    override fun onCleared() {
        super.onCleared()
        playerController?.release()
        equalizer?.release() } }
class MusicPlayerViewModelFactory(
    private val application: Application,
    private val musicRepository: MusicRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MusicPlayerViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MusicPlayerViewModel(application, musicRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
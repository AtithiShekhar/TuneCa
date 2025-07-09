package com.datawaves.musicapp

import android.content.Context
import android.util.Log
import android.util.LruCache
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.datawaves.musicapp.data.model.Playlist
import com.datawaves.musicapp.data.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class MusicRepository private constructor(private val context: Context) {
    companion object {
        @Volatile
        private var INSTANCE: MusicRepository? = null
        fun getInstance(context: Context): MusicRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: MusicRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }

    private val musicExtractorService = MusicExtractorService()
    private val firebaseAuth = FirebaseAuth.getInstance()
    private val firebaseDatabase = FirebaseDatabase.getInstance().reference
    private val cacheTimeout = 5 * 60 * 1000L
    private val streamUrlCacheTimeout = 10 * 60 * 1000L
    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _playlists = Collections.synchronizedList(mutableListOf<Playlist>())
    private val _playlistSongs = ConcurrentHashMap<String, MutableList<Song>>()
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()
    private val _loadingMessage = MutableStateFlow<String?>(null)
    val loadingMessage: StateFlow<String?> = _loadingMessage.asStateFlow()
    private val _downloadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloadProgress: StateFlow<Map<String, Float>> = _downloadProgress.asStateFlow()
    private val songCache = LruCache<String, Song>(50)
    private val streamUrlCache = LruCache<String, Pair<String, Long>>(25)
    private val playlistCache = LruCache<String, List<Song>>(10)
    private val _downloadedSongs = MutableStateFlow<List<Song>>(emptyList())
    val downloadedSongs: StateFlow<List<Song>> = _downloadedSongs.asStateFlow()
    private var downloadedSongsLoaded = false

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    init {
        repositoryScope.launch {
            ensureDownloadedSongsLoaded()
        }
    }

    private suspend fun ensureDownloadedSongsLoaded() {
        if (!downloadedSongsLoaded) {
            loadDownloadedSongs()
            downloadedSongsLoaded = true
        }
    }

    private suspend fun loadDownloadedSongs() {
        try {
            val result = getDownloadedSongs()
            result.onSuccess { songs ->
                _downloadedSongs.value = songs
            }.onFailure { error ->
                Log.e("MusicRepository", "Failed to load downloaded songs: ${error.message}")
                _downloadedSongs.value = emptyList()
            }
        } catch (e: Exception) {
            Log.e("MusicRepository", "Exception loading downloaded songs: ${e.message}")
            _downloadedSongs.value = emptyList()
        }
    }

    suspend fun searchSongs(query: String): Result<List<Song>> {
        return try {
            _isLoading.value = true
            _loadingMessage.value = "Searching songs..."
            val result = withContext(Dispatchers.IO) {
                musicExtractorService.searchMusic(query)
            }
            result.onSuccess { songs ->
                songs.forEach { song ->
                    songCache.put(song.id, song)
                }
            }
            _isLoading.value = false
            _loadingMessage.value = null
            result
        } catch (e: Exception) {
            _isLoading.value = false
            _loadingMessage.value = null
            Result.failure(e)
        }
    }

    suspend fun getTrendingSongs(): Result<List<Song>> {
        return try {
            _isLoading.value = true
            _loadingMessage.value = "Loading trending songs..."
            val result = withContext(Dispatchers.IO) {
                val trendingResult = musicExtractorService.getTrendingMusic()
                val suggested = musicExtractorService.getMusicSuggestions()
                if (trendingResult.isSuccess) {
                    val trendingSongs = trendingResult.getOrNull() ?: emptyList()
                    if (trendingSongs.isNotEmpty()) {
                        suggested
                    } else {
                        trendingResult
                    }
                } else {
                    trendingResult
                }
            }
            result.onSuccess { songs ->
                songs.forEach { song ->
                    songCache.put(song.id, song)
                }
            }
            _isLoading.value = false
            _loadingMessage.value = null
            result
        } catch (e: Exception) {
            _isLoading.value = false
            _loadingMessage.value = null
            Result.failure(e)
        }
    }

    suspend fun getStreamUrl(videoUrl: String): Result<String> {
        return try {
            val cachedEntry = streamUrlCache.get(videoUrl)
            if (cachedEntry != null) {
                val (cachedUrl, timestamp) = cachedEntry
                if (System.currentTimeMillis() - timestamp < streamUrlCacheTimeout) {
                    return Result.success(cachedUrl)
                } else {
                    streamUrlCache.remove(videoUrl)
                }
            }
            val result = withContext(Dispatchers.IO) {
                musicExtractorService.getStreamUrl(videoUrl)
            }
            result.onSuccess { streamUrl ->
                streamUrlCache.put(videoUrl, Pair(streamUrl, System.currentTimeMillis()))
            }
            result
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun prefetchStreamUrls(songs: List<Song>): List<Song> {
        return try {
            withContext(Dispatchers.IO) {
                musicExtractorService.prefetchStreamUrls(songs)
            }
        } catch (e: Exception) {
            Log.e("MusicRepository", "Error prefetching stream URLs: ${e.message}")
            songs
        }
    }

    suspend fun isLocalSongAvailable(songId: String): Boolean {
        ensureDownloadedSongsLoaded()
        return try {
            val file = File(context.filesDir, "songs/$songId.m4a")
            file.exists() && file.length() > 0
        } catch (e: Exception) {
            false
        }
    }

    suspend fun getLocalSongPath(songId: String): String? {
        ensureDownloadedSongsLoaded()
        return try {
            val file = File(context.filesDir, "songs/$songId.m4a")
            if (file.exists() && file.length() > 0) file.absolutePath else null
        } catch (e: Exception) {
            null
        }
    }

    suspend fun downloadSong(song: Song): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                _downloadProgress.value = _downloadProgress.value.toMutableMap().apply {
                    put(song.id, 0.0f)
                }
                val streamUrlResult = getStreamUrl(song.videoUrl)
                if (streamUrlResult.isFailure) {
                    clearDownloadProgress(song.id)
                    return@withContext Result.failure(streamUrlResult.exceptionOrNull() ?: Exception("Failed to get stream URL"))
                }
                val streamUrl = streamUrlResult.getOrThrow()
                val file = File(context.filesDir, "songs/${song.id}.m4a")
                file.parentFile?.mkdirs()
                val request = Request.Builder().url(streamUrl).build()
                val response = okHttpClient.newCall(request).execute()
                if (!response.isSuccessful) {
                    clearDownloadProgress(song.id)
                    return@withContext Result.failure(Exception("Download failed with code ${response.code}"))
                }
                response.body?.let { body ->
                    val contentLength = body.contentLength()
                    val inputStream = body.byteStream()
                    file.outputStream().use { output ->
                        val buffer = ByteArray(8 * 1024)
                        var bytesRead: Int
                        var totalBytesRead = 0L
                        while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                            output.write(buffer, 0, bytesRead)
                            totalBytesRead += bytesRead
                            if (contentLength > 0) {
                                val progress = (totalBytesRead.toFloat() / contentLength).coerceIn(0f, 1f)
                                updateDownloadProgress(song.id, progress)
                            }
                        }
                        output.flush()
                    }
                    inputStream.close()
                } ?: run {
                    clearDownloadProgress(song.id)
                    return@withContext Result.failure(Exception("Response body is null"))
                }
                if (file.exists() && file.length() > 0) {
                    val currentDownloads = _downloadedSongs.value.toMutableList()
                    currentDownloads.removeAll { it.id == song.id }
                    currentDownloads.add(song.copy(streamUrl = file.absolutePath))
                    _downloadedSongs.value = currentDownloads
                    Result.success(Unit)
                } else {
                    clearDownloadProgress(song.id)
                    file.delete()
                    Result.failure(Exception("Downloaded file is invalid or empty"))
                }
            } catch (e: Exception) {
                clearDownloadProgress(song.id)
                File(context.filesDir, "songs/${song.id}.m4a").delete()
                Result.failure(e)
            }
        }
    }

    suspend fun removeDownloadedSong(songId: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val file = File(context.filesDir, "songs/$songId.m4a")
                if (file.exists()) {
                    file.delete()
                }
                val currentDownloads = _downloadedSongs.value.toMutableList()
                currentDownloads.removeAll { it.id == songId }
                _downloadedSongs.value = currentDownloads
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    suspend fun getDownloadedSongs(): Result<List<Song>> {
        return withContext(Dispatchers.IO) {
            try {
                val songsDir = File(context.filesDir, "songs")
                if (!songsDir.exists()) {
                    return@withContext Result.success(emptyList())
                }
                val songs = mutableListOf<Song>()
                songsDir.listFiles { file -> file.extension == "m4a" }?.forEach { file ->
                    val songId = file.nameWithoutExtension
                    val song = songCache.get(songId)?.copy(streamUrl = file.absolutePath)
                    if (song != null) {
                        songs.add(song)
                    } else {
                        file.delete()
                    }
                }
                Result.success(songs)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    fun updateDownloadProgress(songId: String, progress: Float) {
        val currentProgress = _downloadProgress.value[songId] ?: 0f
        if (kotlin.math.abs(progress - currentProgress) > 0.05f || progress == 1f) {
            val newProgress = _downloadProgress.value.toMutableMap()
            newProgress[songId] = progress
            _downloadProgress.value = newProgress
        }
    }

    fun clearDownloadProgress(songId: String) {
        val currentProgress = _downloadProgress.value.toMutableMap()
        currentProgress.remove(songId)
        _downloadProgress.value = currentProgress
    }

    suspend fun createPlaylist(name: String, description: String, isPublic: Boolean): Result<Playlist> {
        return try {
            _isLoading.value = true
            _loadingMessage.value = "Creating playlist..."
            val currentUser = firebaseAuth.currentUser
            if (currentUser != null) {
                val playlistId = "playlist_${System.currentTimeMillis()}"
                val playlist = Playlist(
                    id = playlistId,
                    name = name,
                    description = description,
                    isPublic = isPublic,
                    songCount = 0,
                    imageUrl = "",
                    userId = currentUser.uid
                )
                _playlists.add(playlist)
                _playlistSongs[playlistId] = mutableListOf()
                repositoryScope.launch {
                    try {
                        firebaseDatabase.child("playlists").child(playlistId).setValue(playlist).await()
                    } catch (e: Exception) {
                        Log.e("MusicRepository", "Failed to save playlist to Firebase: ${e.message}")
                    }
                }
                _isLoading.value = false
                _loadingMessage.value = null
                Result.success(playlist)
            } else {
                _isLoading.value = false
                _loadingMessage.value = null
                Result.failure(Exception("User not authenticated"))
            }
        } catch (e: Exception) {
            _isLoading.value = false
            _loadingMessage.value = null
            Result.failure(e)
        }
    }

    suspend fun getUserPlaylists(): Result<List<Playlist>> {
        return try {
            val currentUser = firebaseAuth.currentUser
            if (currentUser != null) {
                val userPlaylists = _playlists.filter { it.userId == currentUser.uid }
                Result.success(userPlaylists)
            } else {
                Result.failure(Exception("User not authenticated"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun everyPlaylist(): Result<List<Playlist>> {
        return try {
            val currentUser = firebaseAuth.currentUser
            if (currentUser != null) {
                val availablePlaylists = _playlists.filter { playlist ->
                    playlist.userId == currentUser.uid || playlist.isPublic
                }
                Result.success(availablePlaylists)
            } else {
                Result.failure(Exception("User not authenticated"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addSongToPlaylist(playlistId: String, song: Song): Result<Unit> {
        return try {
            val currentUser = firebaseAuth.currentUser ?: return Result.failure(Exception("User not authenticated"))
            val playlist = _playlists.find { it.id == playlistId }
                ?: return Result.failure(Exception("Playlist not found"))
            if (playlist.userId != currentUser.uid && !playlist.isPublic) {
                return Result.failure(Exception("No permission to add songs to this playlist"))
            }
            val playlistSongs = _playlistSongs.getOrPut(playlistId) { mutableListOf() }
            if (playlistSongs.any { it.id == song.id }) {
                return Result.failure(Exception("Song already exists in playlist"))
            }
            playlistSongs.add(song)
            playlistCache.remove(playlistId)
            synchronized(_playlists) {
                val playlistIndex = _playlists.indexOfFirst { it.id == playlistId }
                if (playlistIndex != -1) {
                    _playlists[playlistIndex] = _playlists[playlistIndex].copy(
                        songCount = playlistSongs.size
                    )
                }
            }
            repositoryScope.launch {
                try {
                    val updates = mapOf(
                        "playlistSongs/$playlistId/${song.id}" to song,
                        "playlists/$playlistId/songCount" to playlistSongs.size
                    )
                    firebaseDatabase.updateChildren(updates).await()
                } catch (e: Exception) {
                    Log.e("MusicRepository", "Failed to save song to Firebase playlist: ${e.message}")
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getSongsInPlaylist(playlistId: String): Result<List<Song>> {
        return try {
            val cachedSongs = playlistCache.get(playlistId)
            if (cachedSongs != null) {
                return Result.success(cachedSongs)
            }
            val songs = _playlistSongs[playlistId] ?: emptyList()
            val songList = songs.toList()
            playlistCache.put(playlistId, songList)
            Result.success(songList)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getPlaylistSongs(playlistId: String): Result<List<Song>> {
        return getSongsInPlaylist(playlistId)
    }

    suspend fun removeSongFromPlaylist(playlistId: String, songId: String): Result<Unit> {
        return try {
            val currentUser = firebaseAuth.currentUser
            if (currentUser != null) {
                val playlist = _playlists.find { it.id == playlistId }
                if (playlist != null && playlist.userId == currentUser.uid) {
                    val playlistSongs = _playlistSongs[playlistId]
                    if (playlistSongs != null) {
                        playlistSongs.removeAll { it.id == songId }
                        val playlistIndex = _playlists.indexOfFirst { it.id == playlistId }
                        if (playlistIndex != -1) {
                            _playlists[playlistIndex] = _playlists[playlistIndex].copy(
                                songCount = playlistSongs.size
                            )
                        }
                        playlistCache.remove(playlistId)
                        repositoryScope.launch {
                            try {
                                firebaseDatabase.child("playlistSongs").child(playlistId).child(songId).removeValue().await()
                                firebaseDatabase.child("playlists").child(playlistId).child("songCount").setValue(playlistSongs.size).await()
                            } catch (e: Exception) {
                                Log.e("MusicRepository", "Failed to remove song from Firebase playlist: ${e.message}")
                            }
                        }
                        Result.success(Unit)
                    } else {
                        Result.failure(Exception("Playlist songs not found"))
                    }
                } else {
                    Result.failure(Exception("Playlist not found or no permission"))
                }
            } else {
                Result.failure(Exception("User not authenticated"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getPlaylistName(playlistId: String): String {
        return _playlists.find { it.id == playlistId }?.name ?: ""
    }

    suspend fun deletePlaylist(playlistId: String): Result<Unit> {
        return try {
            val currentUser = firebaseAuth.currentUser
            if (currentUser != null) {
                val playlist = _playlists.find { it.id == playlistId }
                if (playlist != null && playlist.userId == currentUser.uid) {
                    _playlists.removeAll { it.id == playlistId }
                    _playlistSongs.remove(playlistId)
                    playlistCache.remove(playlistId)
                    repositoryScope.launch {
                        try {
                            firebaseDatabase.child("playlists").child(playlistId).removeValue().await()
                            firebaseDatabase.child("playlistSongs").child(playlistId).removeValue().await()
                        } catch (e: Exception) {
                            Log.e("MusicRepository", "Failed to delete playlist from Firebase: ${e.message}")
                        }
                    }
                    Result.success(Unit)
                } else {
                    Result.failure(Exception("Playlist not found or no permission"))
                }
            } else {
                Result.failure(Exception("User not authenticated"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private var userLanguagesCache: Pair<List<String>, Long>? = null

    suspend fun getSongsByPreferredLanguages(maxResults: Int = 20): Result<List<Song>> {
        return try {
            _isLoading.value = true
            _loadingMessage.value = "Loading songs by preferred languages..."
            val currentUser = firebaseAuth.currentUser
            val songs = mutableListOf<Song>()
            if (currentUser != null) {
                val preferredLanguages = userLanguagesCache?.takeIf {
                    (System.currentTimeMillis() - it.second) < cacheTimeout
                }?.first ?: run {
                    val snapshot = withContext(Dispatchers.IO) {
                        firebaseDatabase.child("users").child(currentUser.uid).get().await()
                    }
                    val languages = snapshot.child("preferredLanguages")
                        .children.mapNotNull { it.value as? String }
                        .ifEmpty { listOf("English") }
                    userLanguagesCache = Pair(languages, System.currentTimeMillis())
                    languages
                }
                Log.d("MusicRepository", "Preferred languages: $preferredLanguages")
                for (language in preferredLanguages) {
                    val query = "$language music"
                    Log.d("MusicRepository", "Fetching songs for query: $query")
                    val result = musicExtractorService.searchMusic(query, maxResults)
                    result.onSuccess { languageSongs ->
                        songs.addAll(languageSongs)
                        languageSongs.forEach { song ->
                            songCache.put(song.id, song)
                        }
                    }.onFailure { error ->
                        Log.e("MusicRepository", "Failed to fetch songs for $language: ${error.message}")
                    }
                }
                if (songs.size < maxResults) {
                    Log.d("MusicRepository", "Found ${songs.size} songs, supplementing with trending")
                    val trendingResult = musicExtractorService.getTrendingMusic(maxResults)
                    trendingResult.onSuccess { trendingSongs ->
                        songs.addAll(trendingSongs.filter { song ->
                            !songs.any { existing -> existing.id == song.id }
                        })
                        trendingSongs.forEach { song ->
                            songCache.put(song.id, song)
                        }
                    }.onFailure { error ->
                        Log.e("MusicRepository", "Failed to fetch trending songs: ${error.message}")
                    }
                }
            } else {
                Log.d("MusicRepository", "No user authenticated, fetching trending songs")
                val trendingResult = musicExtractorService.getTrendingMusic(maxResults)
                trendingResult.onSuccess { trendingSongs ->
                    songs.addAll(trendingSongs)
                    trendingSongs.forEach { song ->
                        songCache.put(song.id, song)
                    }
                }.onFailure { error ->
                    Log.e("MusicRepository", "Failed to fetch trending songs: ${error.message}")
                    _isLoading.value = false
                    _loadingMessage.value = null
                    return Result.failure(error)
                }
            }
            val uniqueSongs = songs.distinctBy { it.id }.take(maxResults)
            Log.d("MusicRepository", "Returning ${uniqueSongs.size} songs")
            _isLoading.value = false
            _loadingMessage.value = null
            Result.success(uniqueSongs)
        } catch (e: Exception) {
            Log.e("MusicRepository", "Error in getSongsByPreferredLanguages: ${e.message}")
            _isLoading.value = false
            _loadingMessage.value = null
            Result.failure(e)
        }
    }

    suspend fun getUserLanguage(): String {
        val currentUser = firebaseAuth.currentUser
        return try {
            if (currentUser != null) {
                userLanguagesCache?.first?.firstOrNull() ?: withContext(Dispatchers.IO) {
                    val snapshot = firebaseDatabase.child("users").child(currentUser.uid).get().await()
                    val languages = snapshot.child("preferredLanguages").children.mapNotNull { it.value as? String }
                    userLanguagesCache = Pair(languages, System.currentTimeMillis())
                    languages.firstOrNull() ?: "English"
                }
            } else {
                "English"
            }
        } catch (e: Exception) {
            "English"
        }
    }

    fun getSongById(songId: String): Song? {
        return songCache.get(songId)
    }

    fun invalidateStreamUrlCache(videoUrl: String) {
        streamUrlCache.remove(videoUrl)
    }

    fun clearAllCaches() {
        songCache.evictAll()
        streamUrlCache.evictAll()
        playlistCache.evictAll()
        userLanguagesCache = null
    }

    fun cleanup() {
        clearAllCaches()
        _playlistSongs.clear()
        _playlists.clear()
        repositoryScope.cancel()
    }
}
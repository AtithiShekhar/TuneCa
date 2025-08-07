package com.audioplayer.tunecamusicdownloader

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import android.util.LruCache
import com.audioplayer.tunecamusicdownloader.data.model.MusicPlatform
import com.audioplayer.tunecamusicdownloader.data.model.Playlist
import com.audioplayer.tunecamusicdownloader.data.model.Song
import com.audioplayer.tunecamusicdownloader.data.model.await
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.FileReader
import java.io.FileWriter
import kotlin.coroutines.cancellation.CancellationException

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


    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    init {
        repositoryScope.launch {
            ensureDownloadedSongsLoaded()
            ensurePlaylistsLoaded()
        }
    }

    private suspend fun ensureDownloadedSongsLoaded() {
        if (!downloadedSongsLoaded) {
            loadDownloadedSongs()
            downloadedSongsLoaded = true
        }
    }

    private suspend fun ensurePlaylistsLoaded() {
        if (!playlistsLoaded) {
            loadPlaylistsAndSongs()
            playlistsLoaded = true
        }
    }



    private suspend fun loadPlaylistsAndSongs() {
        try {
            val currentUser = firebaseAuth.currentUser ?: return
            _isLoading.value = true
            _loadingMessage.value = "Loading playlists from Firebase..."
            val playlistsSnapshot = firebaseDatabase.child("playlists")
                .orderByChild("userId")
                .equalTo(currentUser.uid)
                .await()
            val playlists = mutableListOf<Playlist>()
            playlistsSnapshot.children.forEach { snapshot ->
                snapshot.getValue(Playlist::class.java)?.let { playlist ->
                    playlists.add(playlist)
                }
            }
            synchronized(_playlists) {
                _playlists.clear()
                _playlists.addAll(playlists)
            }
            _playlistSongs.clear()
            playlists.forEach { playlist ->
                val songsSnapshot = firebaseDatabase.child("playlistSongs").child(playlist.id).await()
                val songs = mutableListOf<Song>()
                songsSnapshot.children.forEach { songSnapshot ->
                    songSnapshot.getValue(Song::class.java)?.let { song ->
                        songs.add(song)
                        songCache.put(song.id, song)
                    }
                }
                _playlistSongs[playlist.id] = songs
                playlistCache.put(playlist.id, songs.toList())
            }
            _isLoading.value = false
            _loadingMessage.value = null
        } catch (e: Exception) {
            Log.e("MusicRepository", "Failed to load playlists and songs: ${e.message}")
            _isLoading.value = false
            _loadingMessage.value = "Error loading playlists: ${e.message}"
        }
    }

    private fun saveSongMetadata(song: Song) {
        try {
            val metadataFile = File(context.filesDir, "songs/${song.id}.json")
            metadataFile.parentFile?.mkdirs()
            FileWriter(metadataFile).use { writer ->
                writer.write(Json.encodeToString(song))
            }
            Log.d("MusicRepository", "Saved metadata for song ${song.id}")
        } catch (e: Exception) {
            Log.e("MusicRepository", "Failed to save metadata for song ${song.id}: ${e.message}")
        }
    }

    private suspend fun loadSongMetadata(songId: String): Song? {
        return try {
            val metadataFile = File(context.filesDir, "songs/$songId.json")
            if (metadataFile.exists()) {
                FileReader(metadataFile).use { reader ->
                    val song = Json.decodeFromString<Song>(reader.readText())
                    Log.d("MusicRepository", "Loaded metadata for song $songId")
                    song
                }
            } else {
                Log.w("MusicRepository", "Metadata file for song $songId not found, attempting Firebase fetch")
                fetchSongFromFirebase(songId)
            }
        } catch (e: Exception) {
            Log.e("MusicRepository", "Failed to load metadata for song $songId: ${e.message}")
            fetchSongFromFirebase(songId) } }

    private suspend fun fetchSongFromFirebase(songId: String): Song? {
        return try {
            val snapshot = firebaseDatabase.child("songs").child(songId).await()
            val song = snapshot.getValue(Song::class.java)
            if (song != null) {
                songCache.put(songId, song)
                saveSongMetadata(song)
                Log.d("MusicRepository", "Fetched song $songId from Firebase")
                song
            } else {
                Log.w("MusicRepository", "Song $songId not found in Firebase")
                Song(
                    id = songId,
                    title = "Unknown Song ($songId)",
                    artist = "Unknown Artist",
                    duration = "",
                    thumbnailUrl = "",
                    videoUrl = "",
                    streamUrl = File(context.filesDir, "songs/$songId.m4a").absolutePath,
                    language = "English",
                    isTrending = false,
                    platform = MusicPlatform.YOUTUBE,
                    views = 0,
                    uploadDate = ""
                )
            }
        } catch (e: Exception) {
            Log.e("MusicRepository", "Failed to fetch song $songId from Firebase: ${e.message}")
            Song(
                id = songId,
                title = "Unknown Song ($songId)",
                artist = "Unknown Artist",
                duration = "",
                thumbnailUrl = "",
                videoUrl = "",
                streamUrl = File(context.filesDir, "songs/$songId.m4a").absolutePath,
                language = "English",
                isTrending = false,
                platform = MusicPlatform.YOUTUBE,
                views = 0,
                uploadDate = "") } }

    val downloadProgress: StateFlow<Map<String, Float>> = _downloadProgress.asStateFlow()
    private val songCache = LruCache<String, Song>(50)
    private val streamUrlCache = LruCache<String, Pair<String, Long>>(25)
    private val playlistCache = LruCache<String, List<Song>>(10)
    private val _downloadedSongs = MutableStateFlow<List<Song>>(emptyList())
    val downloadedSongs: StateFlow<List<Song>> = _downloadedSongs.asStateFlow()
    private val _allDownloadedSongs = MutableStateFlow<List<Song>>(emptyList())
    val allDownloadedSongs: StateFlow<List<Song>> = _allDownloadedSongs.asStateFlow()
    private var downloadedSongsLoaded = false

    init {
        repositoryScope.launch {
            loadDownloadedSongs()
        }
    }


    private var playlistsLoaded = false



    suspend fun refreshDownloadedSongs() {
        try {
            _isLoading.value = true
            _loadingMessage.value = "Refreshing downloads..."
            loadDownloadedSongs()
            _isLoading.value = false
            _loadingMessage.value = null
        } catch (e: Exception) {
            Log.e("MusicRepository", "Error refreshing downloads: ${e.message}")
            _isLoading.value = false
            _loadingMessage.value = "Error refreshing downloads: ${e.message}"
        }
    }

    private suspend fun loadDownloadedSongs() {
        try {
            if (!downloadedSongsLoaded) {
                _isLoading.value = true
                _loadingMessage.value = "Loading songs..."
            }

            val localSongsResult = getLocalDeviceSongs()
            val localSongs = localSongsResult.getOrNull() ?: emptyList()

            val appDownloadedResult = getDownloadedSongs()
            val appDownloaded = appDownloadedResult.getOrNull() ?: emptyList()

            val allSongs = (appDownloaded + localSongs).distinctBy { it.id }

            _downloadedSongs.value = appDownloaded
            _allDownloadedSongs.value = allSongs
            downloadedSongsLoaded = true

            Log.d("MusicRepository", "Loaded ${appDownloaded.size} app downloads + ${localSongs.size} local songs")
            _isLoading.value = false
            _loadingMessage.value = null
        } catch (e: Exception) {
            Log.e("MusicRepository", "Exception loading songs: ${e.message}")
            _downloadedSongs.value = emptyList()
            _allDownloadedSongs.value = emptyList()
            _isLoading.value = false
            _loadingMessage.value = "Error loading songs: ${e.message}"
        }
    }
    suspend fun downloadSong(song: Song): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                updateDownloadProgress(song.id, 0.01f) // Small initial progress to show started

                val streamUrlResult = getStreamUrl(song.videoUrl)
                if (streamUrlResult.isFailure) {
                    clearDownloadProgress(song.id)
                    return@withContext Result.failure(streamUrlResult.exceptionOrNull() ?: Exception("Failed to get stream URL"))
                }

                val streamUrl = streamUrlResult.getOrThrow()
                val file = File(context.filesDir, "songs/${song.id}.m4a")
                file.parentFile?.mkdirs()

                if (file.exists()) {
                    file.delete()
                }

                val request = Request.Builder().url(streamUrl).build()
                val response = okHttpClient.newCall(request).execute()

                if (!response.isSuccessful) {
                    clearDownloadProgress(song.id)
                    return@withContext Result.failure(Exception("Download failed with code ${response.code}"))
                }

                response.body?.let { body ->
                    val contentLength = body.contentLength()
                    Log.d("MusicRepository", "Downloading song ${song.id}, contentLength: $contentLength")

                    if (contentLength <= 0) {
                        clearDownloadProgress(song.id)
                        return@withContext Result.failure(Exception("Invalid content length"))
                    }

                    val inputStream = body.byteStream()
                    file.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024) // Larger buffer for better performance
                        var bytesRead: Int
                        var totalBytesRead = 0L
                        var lastProgressUpdate = 0f

                        while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                            // Check for cancellation
                            if (!coroutineContext.isActive) {
                                throw CancellationException("Download cancelled")
                            }

                            output.write(buffer, 0, bytesRead)
                            totalBytesRead += bytesRead

                            val progress = (totalBytesRead.toFloat() / contentLength).coerceIn(0f, 0.99f)

                            if (progress - lastProgressUpdate >= 0.02f || progress >= 0.99f) {
                                updateDownloadProgress(song.id, progress)
                                lastProgressUpdate = progress
                            }
                        }
                        output.flush()
                    }
                    inputStream.close()
                } ?: run {
                    clearDownloadProgress(song.id)
                    return@withContext Result.failure(Exception("Response body is null"))
                }

                if (file.exists() && file.length() > 1024) { // At least 1KB
                    updateDownloadProgress(song.id, 1f)

                    saveSongMetadata(song)
                    val updatedSong = song.copy(streamUrl = file.absolutePath)
                    songCache.put(song.id, updatedSong)
                    val currentDownloads = _downloadedSongs.value.toMutableList()
                    currentDownloads.removeAll { it.id == song.id }
                    currentDownloads.add(updatedSong)
                    _downloadedSongs.value = currentDownloads

                    val localSongs = getLocalDeviceSongs().getOrNull() ?: emptyList()
                    _allDownloadedSongs.value = (currentDownloads + localSongs).distinctBy { it.id }

                    kotlinx.coroutines.delay(500) // Brief delay to show 100%
                    clearDownloadProgress(song.id)

                    // Save to Firebase in background
                    repositoryScope.launch {
                        try {
                            firebaseDatabase.child("songs").child(song.id).setValue(updatedSong).await()
                        } catch (e: Exception) {
                            Log.e("MusicRepository", "Failed to save song ${song.id} to Firebase: ${e.message}")
                        }
                    }

                    Result.success(Unit)
                } else {
                    clearDownloadProgress(song.id)
                    file.delete()
                    Result.failure(Exception("Downloaded file is invalid or empty"))
                }
            } catch (e: CancellationException) {
                val file = File(context.filesDir, "songs/${song.id}.m4a")
                if (file.exists()) {
                    file.delete()
                }
                clearDownloadProgress(song.id)
                throw e
            } catch (e: Exception) {
                clearDownloadProgress(song.id)
                val file = File(context.filesDir, "songs/${song.id}.m4a")
                if (file.exists()) {
                    file.delete()
                }
                Result.failure(e)
            }
        }
    }

    suspend fun removeDownloadedSong(songId: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val file = File(context.filesDir, "songs/$songId.m4a")
                val metadataFile = File(context.filesDir, "songs/$songId.json")
                if (file.exists()) {
                    file.delete()
                }
                if (metadataFile.exists()) {
                    metadataFile.delete()
                }
                songCache.remove(songId)
                val currentDownloads = _downloadedSongs.value.toMutableList()
                currentDownloads.removeAll { it.id == songId }
                _downloadedSongs.value = currentDownloads
                val localSongs = getLocalDeviceSongs().getOrNull() ?: emptyList()
                _allDownloadedSongs.value = (currentDownloads + localSongs).distinctBy { it.id }
                Result.success(Unit)
            } catch (e: Exception) {
                Log.e("MusicRepository", "Error removing downloaded song $songId: ${e.message}")
                Result.failure(e) } } }
    suspend fun getDownloadedSongs(): Result<List<Song>> {
        return withContext(Dispatchers.IO) {
            try {
                val songsDir = File(context.filesDir, "songs")
                if (!songsDir.exists()) {
                    Log.d("MusicRepository", "Songs directory does not exist")
                    return@withContext Result.success(emptyList())
                }
                val songs = mutableListOf<Song>()
                songsDir.listFiles { file -> file.extension == "m4a" }?.forEach { file ->
                    val songId = file.nameWithoutExtension
                    var song = songCache.get(songId)?.copy(streamUrl = file.absolutePath)
                    if (song == null) {
                        song = loadSongMetadata(songId)?.copy(streamUrl = file.absolutePath)
                        if (song != null) {
                            songCache.put(songId, song)
                            songs.add(song)
                        } else {
                            Log.w("MusicRepository", "No metadata for song $songId, using fallback")
                            songs.add(
                                Song(
                                    id = songId,
                                    title = "Unknown Song ($songId)",
                                    artist = "Unknown Artist",
                                    duration = "",
                                    thumbnailUrl = "",
                                    videoUrl = "",
                                    streamUrl = file.absolutePath,
                                    language = "English",
                                    isTrending = false,
                                    platform = MusicPlatform.YOUTUBE,
                                    views = 0,
                                    uploadDate = "")) }
                    } else {
                        songs.add(song) } }
                Log.d("MusicRepository", "Found ${songs.size} downloaded songs")
                Result.success(songs)
            } catch (e: Exception) {
                Log.e("MusicRepository", "Error loading downloaded songs: ${e.message}")
                Result.failure(e) } } }
    fun updateDownloadProgress(songId: String, progress: Float) {
        val currentProgress = _downloadProgress.value[songId] ?: 0f
        if (kotlin.math.abs(progress - currentProgress) > 0.05f || progress == 1f) {
            val newProgress = _downloadProgress.value.toMutableMap()
            newProgress[songId] = progress
            _downloadProgress.value = newProgress
            Log.d("MusicRepository", "Updated download progress for $songId: $progress") } }
    fun clearDownloadProgress(songId: String) {
        val currentProgress = _downloadProgress.value.toMutableMap()
        currentProgress.remove(songId)
        _downloadProgress.value = currentProgress
        Log.d("MusicRepository", "Cleared download progress for $songId")
    }

    suspend fun getLocalDeviceSongs(): Result<List<Song>> {
        return withContext(Dispatchers.IO) {
            try {
                val songs = mutableListOf<Song>()
                val projection = arrayOf(
                    MediaStore.Audio.Media._ID,
                    MediaStore.Audio.Media.TITLE,
                    MediaStore.Audio.Media.ARTIST,
                    MediaStore.Audio.Media.DURATION,
                    MediaStore.Audio.Media.DATA,
                    MediaStore.Audio.Media.ALBUM,
                    MediaStore.Audio.Media.SIZE
                )

                val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
                val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

                context.contentResolver.query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    selection,
                    null,
                    sortOrder
                )?.use { cursor ->
                    val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    val dataColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                    val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                    val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idColumn)
                        val title = cursor.getString(titleColumn) ?: "Unknown"
                        val artist = cursor.getString(artistColumn) ?: "Unknown Artist"
                        val duration = cursor.getLong(durationColumn)
                        val data = cursor.getString(dataColumn)
                        val album = cursor.getString(albumColumn) ?: ""
                        val size = cursor.getLong(sizeColumn)
                        if (size < 1024 * 1024) continue

                        val albumArtUri = ContentUris.withAppendedId(
                            Uri.parse("content://media/external/audio/albumart"),
                            id
                        )
                        songs.add(
                            Song(
                                id = "local_$id",
                                title = title,
                                artist = artist,
                                duration = formatDuration(duration),
                                thumbnailUrl = albumArtUri.toString(),
                                videoUrl = "",
                                streamUrl = data,
                                language = "Unknown",
                                isTrending = false,
                                platform = MusicPlatform.LOCAL,
                                views = 0,
                                uploadDate = "",
                                album = album,
                                isLocal = true)) } }
                Log.d("MusicRepository", "Found ${songs.size} local songs")
                Result.success(songs)
            } catch (e: Exception) {
                Log.e("MusicRepository", "Error scanning local songs: ${e.message}")
                Result.failure(e) } } }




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
                    repositoryScope.launch {
                        try {
                            firebaseDatabase.child("songs").child(song.id).setValue(song).await()
                        } catch (e: Exception) {
                            Log.e("MusicRepository", "Failed to save song ${song.id} to Firebase: ${e.message}") } } } }
            _isLoading.value = false
            _loadingMessage.value = null
            result
        } catch (e: Exception) {
            Log.e("MusicRepository", "Error searching songs: ${e.message}")
            _isLoading.value = false
            _loadingMessage.value = null
            Result.failure(e) } }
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
                    trendingResult } }
            result.onSuccess { songs ->
                songs.forEach { song ->
                    songCache.put(song.id, song)
                    repositoryScope.launch {
                        try {
                            firebaseDatabase.child("songs").child(song.id).setValue(song).await()
                        } catch (e: Exception) {
                            Log.e("MusicRepository", "Failed to save song ${song.id} to Firebase: ${e.message}") } } } }
            _isLoading.value = false
            _loadingMessage.value = null
            result
        } catch (e: Exception) {
            Log.e("MusicRepository", "Error getting trending songs: ${e.message}")
            _isLoading.value = false
            _loadingMessage.value = null
            Result.failure(e) } }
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
            Log.e("MusicRepository", "Error getting stream URL: ${e.message}")
            Result.failure(e) } }
    suspend fun prefetchStreamUrls(songs: List<Song>): List<Song> {
        return try {
            withContext(Dispatchers.IO) {
                musicExtractorService.prefetchStreamUrls(songs)
            }
        } catch (e: Exception) {
            Log.e("MusicRepository", "Error prefetching stream URLs: ${e.message}")
            songs } }
    suspend fun isLocalSongAvailable(songId: String): Boolean {
        ensureDownloadedSongsLoaded()
        return try {
            val file = File(context.filesDir, "songs/$songId.m4a")
            file.exists() && file.length() > 0
        } catch (e: Exception) {
            Log.e("MusicRepository", "Error checking local song $songId: ${e.message}")
            false } }
    suspend fun getLocalSongPath(songId: String): String? {
        ensureDownloadedSongsLoaded()
        return try {
            val file = File(context.filesDir, "songs/$songId.m4a")
            if (file.exists() && file.length() > 0) file.absolutePath else null
        } catch (e: Exception) {
            Log.e("MusicRepository", "Error getting local song path $songId: ${e.message}")
            null } }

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
                    songCount = 0,
                    imageUrl = "",
                    userId = currentUser.uid
                )
                synchronized(_playlists) {
                    _playlists.add(playlist)
                }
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
            Log.e("MusicRepository", "Error creating playlist: ${e.message}")
            _isLoading.value = false
            _loadingMessage.value = null
            Result.failure(e) } }

    suspend fun getUserPlaylists(): Result<List<Playlist>> {
        return try {
            val currentUser = firebaseAuth.currentUser
            if (currentUser != null) {
                if (_playlists.isEmpty()) {
                    ensurePlaylistsLoaded()
                }
                val userPlaylists = _playlists.filter { it.userId == currentUser.uid }
                Log.d("MusicRepository", "Returning ${userPlaylists.size} user playlists")
                Result.success(userPlaylists)
            } else {
                Result.failure(Exception("User not authenticated"))
            }
        } catch (e: Exception) {
            Log.e("MusicRepository", "Error getting user playlists: ${e.message}")
            Result.failure(e) } }

    suspend fun everyPlaylist(): Result<List<Playlist>> {
        return try {
            val currentUser = firebaseAuth.currentUser
            if (currentUser != null) {
                if (_playlists.isEmpty()) {
                    ensurePlaylistsLoaded()
                }
                val availablePlaylists = _playlists.filter { playlist ->
                    playlist.userId == currentUser.uid
                }
                Log.d("MusicRepository", "Returning ${availablePlaylists.size} available playlists")
                Result.success(availablePlaylists)
            } else {
                Result.failure(Exception("User not authenticated"))
            }
        } catch (e: Exception) {
            Log.e("MusicRepository", "Error getting all playlists: ${e.message}")
            Result.failure(e) } }

    suspend fun addSongToPlaylist(playlistId: String, song: Song): Result<Unit> {
        return try {
            val currentUser = firebaseAuth.currentUser ?: return Result.failure(Exception("User not authenticated"))
            val playlist = _playlists.find { it.id == playlistId }
                ?: return Result.failure(Exception("Playlist not found"))
            if (playlist.userId != currentUser.uid) {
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
                        songCount = playlistSongs.size) } }
            repositoryScope.launch {
                try {
                    val updates = mapOf(
                        "playlistSongs/$playlistId/${song.id}" to song,
                        "playlists/$playlistId/songCount" to playlistSongs.size
                    )
                    firebaseDatabase.updateChildren(updates).await()
                } catch (e: Exception) {
                    Log.e("MusicRepository", "Failed to save song to Firebase playlist: ${e.message}") } }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("MusicRepository", "Error adding song to playlist: ${e.message}")
            Result.failure(e) } }
    suspend fun getSongsInPlaylist(playlistId: String): Result<List<Song>> {
        return try {
            val cachedSongs = playlistCache.get(playlistId)
            if (cachedSongs != null) {
                Log.d("MusicRepository", "Returning cached songs for playlist $playlistId")
                return Result.success(cachedSongs)
            }
            if (_playlistSongs[playlistId] == null || _playlistSongs[playlistId]!!.isEmpty()) {
                val songsSnapshot = firebaseDatabase.child("playlistSongs").child(playlistId).await()
                val songs = mutableListOf<Song>()
                songsSnapshot.children.forEach { snapshot ->
                    snapshot.getValue(Song::class.java)?.let { song ->
                        songs.add(song)
                        songCache.put(song.id, song) } }
                _playlistSongs[playlistId] = songs
                playlistCache.put(playlistId, songs.toList())
            }
            val songs = _playlistSongs[playlistId]?.toList() ?: emptyList()
            Log.d("MusicRepository", "Returning ${songs.size} songs for playlist $playlistId")
            Result.success(songs)
        } catch (e: Exception) {
            Log.e("MusicRepository", "Error getting songs in playlist $playlistId: ${e.message}")
            Result.failure(e) } }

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
                                songCount = playlistSongs.size) }
                        playlistCache.remove(playlistId)
                        repositoryScope.launch {
                            try {
                                firebaseDatabase.child("playlistSongs").child(playlistId).child(songId).removeValue().await()
                                firebaseDatabase.child("playlists").child(playlistId).child("songCount").setValue(playlistSongs.size).await()
                            } catch (e: Exception) {
                                Log.e("MusicRepository", "Failed to remove song from Firebase playlist: ${e.message}") } }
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
            Log.e("MusicRepository", "Error removing song from playlist: ${e.message}")
            Result.failure(e) } }
    suspend fun getPlaylistName(playlistId: String): String {
        return _playlists.find { it.id == playlistId }?.name ?: ""
    }
    suspend fun deletePlaylist(playlistId: String): Result<Unit> {
        return try {
            val currentUser = firebaseAuth.currentUser
            if (currentUser != null) {
                val playlist = _playlists.find { it.id == playlistId }
                if (playlist != null && playlist.userId == currentUser.uid) {
                    synchronized(_playlists) {
                        _playlists.removeAll { it.id == playlistId }
                    }
                    _playlistSongs.remove(playlistId)
                    playlistCache.remove(playlistId)
                    repositoryScope.launch {
                        try {
                            firebaseDatabase.child("playlists").child(playlistId).removeValue().await()
                            firebaseDatabase.child("playlistSongs").child(playlistId).removeValue().await()
                        } catch (e: Exception) {
                            Log.e("MusicRepository", "Failed to delete playlist from Firebase: ${e.message}") } }
                    Result.success(Unit)
                } else {
                    Result.failure(Exception("Playlist not found or no permission"))
                }
            } else {
                Result.failure(Exception("User not authenticated"))
            }
        } catch (e: Exception) {
            Log.e("MusicRepository", "Error deleting playlist: ${e.message}")
            Result.failure(e) } }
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
                        firebaseDatabase.child("users").child(currentUser.uid).await()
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
                            repositoryScope.launch {
                                try {
                                    firebaseDatabase.child("songs").child(song.id).setValue(song).await()
                                } catch (e: Exception) {
                                    Log.e("MusicRepository", "Failed to save song ${song.id} to Firebase: ${e.message}") } } }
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
                            repositoryScope.launch {
                                try {
                                    firebaseDatabase.child("songs").child(song.id).setValue(song).await()
                                } catch (e: Exception) {
                                    Log.e("MusicRepository", "Failed to save song ${song.id} to Firebase: ${e.message}") } } }
                    }.onFailure { error ->
                        Log.e("MusicRepository", "Failed to fetch trending songs: ${error.message}") } }
            } else {
                Log.d("MusicRepository", "No user authenticated, fetching trending songs")
                val trendingResult = musicExtractorService.getTrendingMusic(maxResults)
                trendingResult.onSuccess { trendingSongs ->
                    songs.addAll(trendingSongs)
                    trendingSongs.forEach { song ->
                        songCache.put(song.id, song)
                        repositoryScope.launch {
                            try {
                                firebaseDatabase.child("songs").child(song.id).setValue(song).await()
                            } catch (e: Exception) {
                                Log.e("MusicRepository", "Failed to save song ${song.id} to Firebase: ${e.message}") } } }
                }.onFailure { error ->
                    Log.e("MusicRepository", "Failed to fetch trending songs: ${error.message}")
                    _isLoading.value = false
                    _loadingMessage.value = null
                    return Result.failure(error) } }
            val uniqueSongs = songs.distinctBy { it.id }.take(maxResults)
            Log.d("MusicRepository", "Returning ${uniqueSongs.size} songs")
            _isLoading.value = false
            _loadingMessage.value = null
            Result.success(uniqueSongs)
        } catch (e: Exception) {
            Log.e("MusicRepository", "Error in getSongsByPreferredLanguages: ${e.message}")
            _isLoading.value = false
            _loadingMessage.value = null
            Result.failure(e) } }

    suspend fun getUserLanguage(): String {
        val currentUser = firebaseAuth.currentUser
        return try {
            if (currentUser != null) {
                userLanguagesCache?.first?.firstOrNull() ?: withContext(Dispatchers.IO) {
                    val snapshot = firebaseDatabase.child("users").child(currentUser.uid).await()
                    val languages = snapshot.child("preferredLanguages").children.mapNotNull { it.value as? String }
                    userLanguagesCache = Pair(languages, System.currentTimeMillis())
                    languages.firstOrNull() ?: "English"
                }
            } else {
                "English"
            }
        } catch (e: Exception) {
            Log.e("MusicRepository", "Error getting user language: ${e.message}")
            "English" } }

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

    private fun formatDuration(durationMs: Long): String {
        val seconds = (durationMs / 1000) % 60
        val minutes = (durationMs / (1000 * 60)) % 60
        val hours = (durationMs / (1000 * 60 * 60))
        return if (hours > 0) {
            String.format("%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format("%d:%02d", minutes, seconds)
        }
    }
}
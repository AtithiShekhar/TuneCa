package com.datawaves.musicapp

import android.util.Log
import android.util.LruCache
import com.datawaves.musicapp.data.model.MusicPlatform
import com.datawaves.musicapp.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.StreamInfoItem

class MusicExtractorService {
    init {
        try {
            NewPipe.init(DownloaderImpl.getInstance())
        } catch (e: Exception) {
            Log.e("MusicExtractor", "Failed to initialize NewPipe: ${e.message}") } }
    private var totalSearchTime = 0L
    private var searchCount = 0
    suspend fun searchMusic(query: String, maxResults: Int = 20): Result<List<Song>> {
        return withContext(Dispatchers.IO) {
            val startTime = System.currentTimeMillis()
            try {
                val youtube = ServiceList.YouTube
                val searchExtractor = youtube.getSearchExtractor(query)
                searchExtractor.fetchPage()
                val songs = mutableListOf<Song>()
                val items = searchExtractor.initialPage.items
                items.take(maxResults).forEach { item ->
                    if (item is StreamInfoItem && item.streamType.toString() != "LIVE_STREAM") {
                        try {
                            val song = Song(
                                id = extractVideoId(item.url),
                                title = item.name ?: "Unknown Title",
                                artist = item.uploaderName ?: "Unknown Artist",
                                duration = formatDuration(item.duration),
                                thumbnailUrl = item.thumbnails?.firstOrNull()?.url ?: "",
                                videoUrl = item.url,
                                streamUrl = "",
                                language = "en",
                                isTrending = false,
                                platform = MusicPlatform.YOUTUBE,
                                views = item.viewCount,
                                uploadDate = item.uploadDate?.offsetDateTime()?.toString() ?: "")
                            songs.add(song)
                        } catch (e: Exception) {
                            Log.e("MusicExtractor", "Error processing item: ${e.message}") } } }
                val duration = System.currentTimeMillis() - startTime
                totalSearchTime += duration
                searchCount++
                Result.success(songs)
            } catch (e: Exception) {
                Log.e("MusicExtractor", "Search error: ${e.message}")
                Result.failure(e) } } }
    private fun detectLanguage(title: String, query: String): String {
        val lowercaseTitle = title.lowercase()
        val lowercaseQuery = query.lowercase()
        return when {
            lowercaseTitle.contains("punjabi") || lowercaseQuery.contains("punjabi") -> "Punjabi"
            lowercaseTitle.contains("hindi") || lowercaseQuery.contains("hindi") || lowercaseQuery.contains("bollywood") -> "Hindi"
            lowercaseTitle.contains("tamil") || lowercaseQuery.contains("tamil") -> "Tamil"
            lowercaseTitle.contains("telugu") || lowercaseQuery.contains("telugu") -> "Telugu"
            lowercaseTitle.contains("marathi") || lowercaseQuery.contains("marathi") -> "Marathi"
            lowercaseTitle.contains("malayalam") || lowercaseQuery.contains("malayalam") -> "Malayalam"
            lowercaseTitle.contains("kannada") || lowercaseQuery.contains("kannada") -> "Kannada"
            lowercaseTitle.contains("gujarati") || lowercaseQuery.contains("gujarati") -> "Gujarati"
            lowercaseTitle.contains("urdu") || lowercaseQuery.contains("urdu") -> "Urdu"
            lowercaseTitle.contains("bhojpuri") || lowercaseQuery.contains("bhojpuri") -> "Bhojpuri"
            else -> "English" } }
    suspend fun getTrendingMusic(maxResults: Int = 20): Result<List<Song>> {
        return withContext(Dispatchers.IO) {
            try {
                val youtube = ServiceList.YouTube
                val kiosk = youtube.getKioskList().getExtractorById("Trending", null)
                kiosk.fetchPage()
                val songs = mutableListOf<Song>()
                val items = kiosk.initialPage.items
                items
                    .filterIsInstance<StreamInfoItem>()
                    .filter { item ->
                        item.streamType.toString() != "LIVE_STREAM" &&
                                !item.name.isNullOrBlank() &&
                                !item.uploaderName.isNullOrBlank() &&
                                item.duration > 0
                    }
                    .take(maxResults)
                    .forEach { item ->
                        try {
                            val song = Song(
                                id = extractVideoId(item.url),
                                title = item.name ?: "Unknown Title",
                                artist = item.uploaderName ?: "Unknown Artist",
                                duration = formatDuration(item.duration),
                                thumbnailUrl = item.thumbnails?.firstOrNull()?.url ?: "",
                                videoUrl = item.url,
                                streamUrl = "",
                                language = detectLanguage(item.name ?: ""),
                                isTrending = true,
                                platform = MusicPlatform.YOUTUBE,
                                views = item.viewCount,
                                uploadDate = item.uploadDate?.offsetDateTime()?.toString() ?: "")
                            songs.add(song)
                        } catch (e: Exception) {
                            Log.e("MusicExtractor", "Error processing trending item: ${e.message}") } }
                Result.success(songs)
            } catch (e: Exception) {
                Log.e("MusicExtractor", "Trending error: ${e.message}")
                Result.failure(e) } } }
    suspend fun getMusicSuggestions(maxResults: Int = 20): Result<List<Song>> {
        return withContext(Dispatchers.IO) {
            try {
                val musicQueries = listOf(
                    "popular songs 2025",
                    "trending music",
                    "hit songs",
                    "latest songs",
                    "music hits"
                )

                val allSongs = mutableListOf<Song>()

                for (query in musicQueries) {
                    val result = searchMusic(query, maxResults / musicQueries.size + 2)
                    result.onSuccess { songs ->
                        allSongs.addAll(songs)
                    }
                    if (allSongs.size >= maxResults) break
                }

                val uniqueSongs = allSongs.distinctBy { it.id }.take(maxResults)
                Result.success(uniqueSongs)
            } catch (e: Exception) {
                Log.e("MusicExtractor", "Music suggestions error: ${e.message}")
                Result.failure(e)
            }
        }
    }
    private var totalStreamTime = 0L
    private var streamCount = 0
    private val streamUrlCache = LruCache<String, Pair<String, Long>>(50)
    private val cacheTimeout = 5 * 60 * 1000L
    suspend fun getStreamUrl(videoUrl: String): Result<String> {
        return withContext(Dispatchers.IO) {
            try {
                val cached = streamUrlCache.get(videoUrl)
                if (cached != null && (System.currentTimeMillis() - cached.second) < cacheTimeout) {
                    return@withContext Result.success(cached.first) }
                val youtube = ServiceList.YouTube
                val streamExtractor = youtube.getStreamExtractor(videoUrl)
                withTimeout(6000) {
                    streamExtractor.fetchPage() }
                val audioStreams = streamExtractor.audioStreams
                val bestStream = audioStreams
                    .filter { it.format?.suffix == "m4a" || it.format?.suffix == "mp4" }
                    .filter { it.averageBitrate in 96..192 }
                    .minByOrNull { it.averageBitrate }
                    ?: audioStreams
                        .filter { it.averageBitrate in 96..192 }
                        .minByOrNull { it.averageBitrate }
                    ?: audioStreams.minByOrNull { it.averageBitrate }
                if (bestStream != null) {
                    streamUrlCache.put(videoUrl,
                        Pair(bestStream.url, System.currentTimeMillis()) as Pair<String, Long>?)
                    Result.success(bestStream.url)
                } else {
                    Result.failure(Exception("No suitable audio stream found")) }
            } catch (e: TimeoutCancellationException) {
                Result.failure(Exception("Stream extraction timeout"))
            } catch (e: Exception) {
                Result.failure(Exception("Stream extraction error: ${e.message}"))
            } as Result<String> } }
    suspend fun prefetchStreamUrls(songs: List<Song>): List<Song> {
        return withContext(Dispatchers.IO) {
            songs.map { song ->
                async {
                    val result = getStreamUrl(song.videoUrl)
                    if (result.isSuccess) {
                        song.copy(streamUrl = result.getOrNull() ?: "")
                    } else {
                        song } }
            }.awaitAll() } }
    private fun detectLanguage(title: String): String {
        val lowercase = title.lowercase()
        return when {
            lowercase.contains("punjabi") || lowercase.contains("sidhu") -> "Punjabi"
            lowercase.contains("hindi") || lowercase.contains("bollywood") -> "Hindi"
            lowercase.contains("tamil") -> "Tamil"
            lowercase.contains("telugu") -> "Telugu"
            lowercase.contains("marathi") -> "Marathi"
            lowercase.contains("malayalam") -> "Malayalam"
            lowercase.contains("kannada") -> "Kannada"
            lowercase.contains("gujarati") -> "Gujarati"
            lowercase.contains("urdu") -> "Urdu"
            lowercase.contains("bhojpuri") -> "Bhojpuri"
            else -> "English" } }
    suspend fun getSongDetails(videoUrl: String): Result<Song> {
        return withContext(Dispatchers.IO) {
            try {
                val youtube = ServiceList.YouTube
                val streamExtractor = youtube.getStreamExtractor(videoUrl)
                streamExtractor.fetchPage()
                val song = Song(
                    id = extractVideoId(videoUrl),
                    title = streamExtractor.name ?: "Unknown Title",
                    artist = streamExtractor.uploaderName ?: "Unknown Artist",
                    duration = formatDuration(streamExtractor.length),
                    thumbnailUrl = streamExtractor.thumbnails?.firstOrNull()?.url ?: "",
                    videoUrl = videoUrl,
                    streamUrl = "",
                    language = "en",
                    isTrending = false,
                    platform = MusicPlatform.YOUTUBE,
                    views = streamExtractor.viewCount,
                    uploadDate = streamExtractor.uploadDate?.offsetDateTime()?.toString() ?: "")
                Result.success(song)
            } catch (e: Exception) {
                Log.e("MusicExtractor", "Song details error: ${e.message}")
                Result.failure(e) } } }
    private fun extractVideoId(url: String): String {
        return try {
            when {
                url.contains("youtube.com/watch?v=") -> {
                    url.substringAfter("watch?v=").substringBefore("&") }
                url.contains("youtu.be/") -> {
                    url.substringAfter("youtu.be/").substringBefore("?") }
                else -> url.hashCode().toString() }
        } catch (e: Exception) {
            url.hashCode().toString() }}
    private fun formatDuration(seconds: Long): String {
        return if (seconds > 0) {
            val minutes = seconds / 60
            val remainingSeconds = seconds % 60
            String.format("%d:%02d", minutes, remainingSeconds)
        } else {
            "0:00" } } }
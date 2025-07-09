package com.datawaves.musicapp

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.datawaves.musicapp.data.model.Song
import com.datawaves.musicapp.ui.theme.DarkGray
import com.datawaves.musicapp.ui.theme.MediumGray
import com.datawaves.musicapp.ui.theme.Purple
import kotlinx.coroutines.launch

@Composable
fun DownloadScreen(
    navController: NavController,
    musicPlayerViewModel: MusicPlayerViewModel
) {
    val context = LocalContext.current
    val musicRepository = remember { MusicRepository.getInstance(context) }
    val coroutineScope = rememberCoroutineScope()
    val currentSong by musicPlayerViewModel.currentSong.collectAsState()
    val isPlaying by musicPlayerViewModel.isPlaying.collectAsState()
    var downloadedSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            val result = musicRepository.getDownloadedSongs()
            result.onSuccess { songs ->
                downloadedSongs = songs
            }.onFailure { exception ->
                errorMessage = "Failed to load downloads: ${exception.message}"
                Log.e("DownloadScreen", "Error loading downloaded songs: ${exception.message}")
            }
        } catch (e: Exception) {
            errorMessage = "Unexpected error: ${e.message}"
            Log.e("DownloadScreen", "Error loading downloaded songs: ${e.message}")
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        musicRepository.downloadedSongs.collect { songs ->
            downloadedSongs = songs
            isLoading = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
                .padding(16.dp)
                .padding(bottom = if (currentSong != null) 72.dp else 0.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = DarkGray
                    )
                }
                Text(
                    text = "Downloads",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = DarkGray
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            when {
                isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Purple)
                    }
                }
                errorMessage != null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Error: $errorMessage",
                                color = Color.Red,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = {
                                    errorMessage = null
                                    isLoading = true
                                    coroutineScope.launch {
                                        try {
                                            val result = musicRepository.getDownloadedSongs()
                                            result.onSuccess { songs ->
                                                downloadedSongs = songs
                                            }.onFailure { exception ->
                                                errorMessage = "Failed to load downloads: ${exception.message}"
                                            }
                                        } catch (e: Exception) {
                                            errorMessage = "Unexpected error: ${e.message}"
                                        } finally {
                                            isLoading = false
                                        }
                                    }
                                }
                            ) {
                                Text("Retry")
                            }
                        }
                    }
                }
                downloadedSongs.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = "No downloads",
                                modifier = Modifier.size(64.dp),
                                tint = MediumGray
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "No downloaded songs",
                                fontSize = 16.sp,
                                color = MediumGray,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Songs you download will appear here",
                                fontSize = 14.sp,
                                color = MediumGray,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                else -> {
                    LazyColumn {
                        items(downloadedSongs) { song ->
                            DownloadedSongItem(
                                song = song,
                                onPlayClick = {
                                    musicPlayerViewModel.playSong(song, downloadedSongs)
                                },
                                onDeleteClick = {
                                    coroutineScope.launch {
                                        musicRepository.removeDownloadedSong(song.id)
                                            .onSuccess {
                                                downloadedSongs = downloadedSongs.filter { it.id != song.id }
                                            }
                                            .onFailure { exception ->
                                                Log.e("DownloadScreen", "Error removing song: ${exception.message}")
                                            }
                                    }
                                }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                }
            }
        }
        if (currentSong != null) {
            MiniPlayer(
                currentSong = currentSong,
                isPlaying = isPlaying,
                onPlayPauseClick = { musicPlayerViewModel.togglePlayPause() },
                onPreviousClick = { musicPlayerViewModel.playPrevious() },
                onNextClick = { musicPlayerViewModel.playNext() },
                onPlayerClick = {
                    if (navController.currentDestination?.route != "music_player") {
                        navController.navigate("music_player")
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
fun DownloadedSongItem(
    song: Song,
    onPlayClick: () -> Unit = {},
    onDeleteClick: () -> Unit = {}
) {
    var showDeleteDialog by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onPlayClick() }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = song.thumbnailUrl.takeIf { it.isNotEmpty() },
            contentDescription = "Song thumbnail",
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(8.dp)),
            contentScale = ContentScale.Crop,
            placeholder = painterResource(R.drawable.music),
            error = painterResource(R.drawable.music)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = DarkGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (song.artist.isNotEmpty()) {
                Text(
                    text = song.artist,
                    fontSize = 12.sp,
                    color = MediumGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row {
                if (song.duration.isNotEmpty()) {
                    Text(
                        text = song.duration,
                        fontSize = 10.sp,
                        color = MediumGray
                    )
                }
                if (song.views > 0) {
                    Text(
                        text = " • ${formatViews(song.views)} views",
                        fontSize = 10.sp,
                        color = MediumGray
                    )
                }
            }
        }
        Icon(
            imageVector = Icons.Default.Download,
            contentDescription = "Downloaded",
            tint = Purple,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        IconButton(onClick = { showDeleteDialog = true }) {
            Icon(
                imageVector = Icons.Default.Delete,
                contentDescription = "Delete",
                tint = MediumGray,
                modifier = Modifier.size(20.dp)
            )
        }
    }
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Download") },
            text = { Text("Are you sure you want to delete this downloaded song?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteClick()
                        showDeleteDialog = false
                    }
                ) {
                    Text("Delete", color = Color.Red)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

private fun formatViews(views: Long): String {
    return when {
        views >= 1_000_000 -> "${views / 1_000_000}M"
        views >= 1_000 -> "${views / 1_000}K"
        else -> views.toString()
    }
}
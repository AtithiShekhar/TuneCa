package com.audioplayer.tunecamusicdownloader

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
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.audioplayer.tunecamusicdownloader.data.model.Song
import com.audioplayer.tunecamusicdownloader.ui.theme.DarkGray
import com.audioplayer.tunecamusicdownloader.ui.theme.MediumGray
import com.audioplayer.tunecamusicdownloader.ui.theme.Purple
import kotlinx.coroutines.launch

@Composable
fun DownloadScreen(
    navController: NavController,
    musicPlayerViewModel: MusicPlayerViewModel,
) {
    val context = LocalContext.current
    val musicRepository = remember { MusicRepository.getInstance(context) }
    val coroutineScope = rememberCoroutineScope()
    val currentSong by musicPlayerViewModel.currentSong.collectAsStateWithLifecycle()
    val isPlaying by musicPlayerViewModel.isPlaying.collectAsStateWithLifecycle()
    val downloadedSongs by musicRepository.downloadedSongs.collectAsStateWithLifecycle()
    val isLoading by musicRepository.isLoading.collectAsStateWithLifecycle()
    val loadingMessage by musicRepository.loadingMessage.collectAsStateWithLifecycle()
    val allSongs by musicRepository.allDownloadedSongs.collectAsStateWithLifecycle()
    val view = LocalView.current

    var showAddToPlaylistDialog by remember { mutableStateOf(false) }
    var selectedSong by remember { mutableStateOf<Song?>(null) }

    LaunchedEffect(Unit) {
        if (allSongs.isEmpty()) {
            musicRepository.refreshDownloadedSongs() } }
    Box(modifier = Modifier.fillMaxSize()) {WhiteTheme {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = "Download",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.Black)
                        },
                        navigationIcon = {
                            IconButton(onClick = {
                                navController.navigate("main") {
                                    popUpTo(navController.graph.startDestinationId) { inclusive = true }
                                    launchSingleTop = true
                                }
                            }) {
                                Icon(
                                    imageVector = Icons.Default.ArrowBack,
                                    contentDescription = "Back to Home",
                                    tint = Color.Black
                                )
                            }
                        },
                        actions = {
                            IconButton(onClick = {
                                coroutineScope.launch {
                                    musicRepository.refreshDownloadedSongs()
                                }
                            }) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Refresh Downloads",
                                    tint = Color.Black)
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.White,
                            titleContentColor = Color.Black,
                            actionIconContentColor = Color.Black
                        ),
                        windowInsets = WindowInsets(0, 0, 0, 0))
                }
            ) { padding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White)
                        .padding(padding)
                ) {
                    when {
                        isLoading -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(color = Purple)
                                    loadingMessage?.let {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(it, color = DarkGray, fontSize = 14.sp) } } } }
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
                                    Spacer(modifier = Modifier.height(16.dp))
                                    TextButton(onClick = {
                                        coroutineScope.launch {
                                            musicRepository.refreshDownloadedSongs() } }) {
                                        Text("Refresh", color = Purple, fontWeight = FontWeight.Bold) } } } }
                        else -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(bottom = if (currentSong != null && !showAddToPlaylistDialog) 72.dp else 0.dp)
                            ) {
                                items(allSongs) { song ->
                                    DownloadedSongItemNew(
                                        song = song,
                                        onPlayClick = {
                                            musicPlayerViewModel.playSong(song, allSongs)
                                        },
                                        onDeleteClick = {
                                            if (!song.isLocal) {
                                                coroutineScope.launch {
                                                    musicRepository.removeDownloadedSong(song.id).onFailure { exception ->
                                                        Log.e("DownloadScreen", "Error removing song: ${exception.message}")
                                                        android.widget.Toast.makeText(
                                                            context,
                                                            "Failed to delete song: ${exception.message}",
                                                            android.widget.Toast.LENGTH_SHORT
                                                        ).show() } } } },
                                        onAddToPlaylistClick = {
                                            selectedSong = song
                                            showAddToPlaylistDialog = true
                                        },
                                        musicRepository = musicRepository) } } } } } } }
        if (currentSong != null && !showAddToPlaylistDialog) {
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
                    .padding(horizontal = 16.dp, vertical = 8.dp))
        }
        if (showAddToPlaylistDialog && selectedSong != null) {
            AddToPlaylistDialog(
                song = selectedSong!!,
                onDismiss = {
                    showAddToPlaylistDialog = false
                    selectedSong = null
                },
                onAdded = {
                    showAddToPlaylistDialog = false
                    selectedSong = null
                },
                musicRepository = musicRepository) } } }
@Composable
fun DownloadedSongItemNew(
    song: Song,
    onPlayClick: () -> Unit = {},
    onDeleteClick: () -> Unit = {},
    onAddToPlaylistClick: () -> Unit = {},
    musicRepository: MusicRepository
) {
    val context = LocalContext.current
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showDropdownMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onPlayClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = song.thumbnailUrl.takeIf { it.isNotEmpty() },
            contentDescription = "Song thumbnail",
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(8.dp)),
            contentScale = ContentScale.Crop,
            placeholder = painterResource(R.drawable.music),
            error = painterResource(R.drawable.music)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = Color.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (song.artist.isNotEmpty()) {
                Text(
                    text = song.artist,
                    fontSize = 14.sp,
                    color = Color.Gray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis) } }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = { onAddToPlaylistClick() },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PlaylistAdd,
                    contentDescription = "Add to Playlist",
                    tint = Color(0xFF4CAF50),
                    modifier = Modifier.size(20.dp)
                ) }
            Icon(
                imageVector = if (song.isLocal) Icons.Default.MusicNote else Icons.Default.Download,
                contentDescription = if (song.isLocal) "Local Song" else "Downloaded",
                tint = Color(0xFF4CAF50),
                modifier = Modifier.size(18.dp)
            )
            Box {
                IconButton(
                    onClick = { showDropdownMenu = true },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "More options",
                        tint = Color.Gray,
                        modifier = Modifier.size(20.dp)) }
                DropdownMenu(
                    expanded = showDropdownMenu,
                    onDismissRequest = { showDropdownMenu = false },
                    modifier = Modifier.background(Color.White)
                ) {
                    if (!song.isLocal) {
                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete",
                                        tint = Color.Red,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text("Delete", color = Color.Red) } },
                            onClick = {
                                showDropdownMenu = false
                                showDeleteDialog = true }) } } } } }
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Download") },
            text = { Text("Are you sure you want to delete this downloaded song?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteClick()
                        showDeleteDialog = false }) {
                    Text("Delete", color = Color.Red) } },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                } }) } }
private fun formatViews(views: Long): String {
    return when {
        views >= 1_000_000 -> "${views / 1_000_000}M"
        views >= 1_000 -> "${views / 1_000}K"
        else -> views.toString() } }
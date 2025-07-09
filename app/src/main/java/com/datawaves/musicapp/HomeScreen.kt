package com.datawaves.musicapp

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Person2
import androidx.compose.material.icons.filled.PersonPin
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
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
import com.datawaves.musicapp.ui.theme.LightGray
import com.datawaves.musicapp.ui.theme.MediumGray
import com.datawaves.musicapp.ui.theme.Purple
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    navController: NavController,
    musicPlayerViewModel: MusicPlayerViewModel,
    onSongClick: (Song, List<Song>) -> Unit,
    onMiniPlayerClick: () -> Unit
) {
    val context = LocalContext.current
    val musicRepository = remember { MusicRepository.getInstance(context) }
    val coroutineScope = rememberCoroutineScope()
    val currentSong by musicPlayerViewModel.currentSong.collectAsState()
    val isPlaying by musicPlayerViewModel.isPlaying.collectAsState()
    var songsByLanguage by remember { mutableStateOf(HomeScreenState.songsByLanguage) }
    var isLoading by remember { mutableStateOf(HomeScreenState.isLoading) }
    var errorMessage by remember { mutableStateOf(HomeScreenState.errorMessage) }
    var hasInitialized by remember { mutableStateOf(HomeScreenState.hasInitialized) }

    val refreshSongs: () -> Unit = {
        isLoading = true
        errorMessage = null
        HomeScreenState.isLoading = true
        HomeScreenState.errorMessage = null
        coroutineScope.launch {
            try {
                Log.d("HomeScreen", "Fetching songs by preferred languages")
                val result = musicRepository.getSongsByPreferredLanguages()
                result.onSuccess { songs ->
                    songsByLanguage = songs
                    HomeScreenState.songsByLanguage = songs
                    Log.d("HomeScreen", "Loaded ${songs.size} songs")
                }.onFailure { error ->
                    errorMessage = "Error loading songs: ${error.message}"
                    HomeScreenState.errorMessage = errorMessage
                    Log.e("HomeScreen", errorMessage!!) }
            } catch (e: Exception) {
                errorMessage = "Unexpected error: ${e.message}"
                HomeScreenState.errorMessage = errorMessage
                Log.e("HomeScreen", errorMessage!!)
            } finally {
                isLoading = false
                HomeScreenState.isLoading = false
            } } }

    LaunchedEffect(Unit) {
        if (!hasInitialized) {
            hasInitialized = true
            HomeScreenState.hasInitialized = true
            if (songsByLanguage.isEmpty()) {
                refreshSongs()
            }
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White,
                        Color(0xFFF8F9FA))))) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
                .padding(bottom = if (currentSong != null) 80.dp else 0.dp)) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(8.dp, RoundedCornerShape(20.dp)),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(20.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(
                                    brush = Brush.radialGradient(
                                        colors = listOf(Purple, Purple.copy(alpha = 0.7f))),
                                    shape = CircleShape),
                            contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.MusicNote,
                                contentDescription = "Music App Icon",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)) }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Music App",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = DarkGray)
                            Text(
                                text = "Discover & Enjoy",
                                fontSize = 12.sp,
                                color = MediumGray
                            ) } }
                    IconButton(
                        onClick = { navController.navigate("profile") }) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(
                                    color = DarkGray.copy(alpha = 0.3f),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = "Profile",
                                tint = DarkGray,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    } } }
            Spacer(modifier = Modifier.height(24.dp))
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .shadow(12.dp, RoundedCornerShape(24.dp)),
                colors = CardDefaults.cardColors(
                    containerColor = Color.Transparent
                ),
                shape = RoundedCornerShape(24.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Purple,
                                    Purple.copy(alpha = 0.8f),
                                    Color(0xFF9C27B0))))) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "DISCOVER MUSIC",
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.9f),
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 1.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Unlimited Music\nStreaming Experience!",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                lineHeight = 24.sp)
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { /* TODO: Explore */ },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White
                                ),
                                shape = RoundedCornerShape(25.dp),
                                modifier = Modifier.height(36.dp),
                                elevation = ButtonDefaults.buttonElevation(4.dp)) {
                                Text(
                                    text = "Explore Now",
                                    color = Purple,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold) } }
                        Box(
                            modifier = Modifier
                                .size(90.dp)
                                .background(
                                    Color.White.copy(alpha = 0.15f),
                                    RoundedCornerShape(20.dp)
                                ),
                            contentAlignment = Alignment.Center) {
                            Text(
                                "♪",
                                fontSize = 40.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            ) } } } }
            Spacer(modifier = Modifier.height(32.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(
                        text = "Songs in Your Language",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkGray
                    )
                    Text(
                        text = "Curated just for you",
                        fontSize = 14.sp,
                        color = MediumGray
                    ) }
                TextButton(onClick = { refreshSongs() }) {
                    Text(
                        text = "Refresh",
                        color = Purple,
                        fontWeight = FontWeight.SemiBold) } }
            Spacer(modifier = Modifier.height(16.dp))
            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            color = Purple,
                            strokeWidth = 3.dp) } }
                errorMessage != null -> {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFFFFEBEE)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = errorMessage ?: "Unknown error",
                                color = Color(0xFFD32F2F),
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center
                            )
                            TextButton(onClick = refreshSongs) {
                                Text(
                                    text = "Retry",
                                    color = Purple,
                                    fontWeight = FontWeight.SemiBold) } } } }
                songsByLanguage.isNotEmpty() -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(songsByLanguage) { song ->
                            EnhancedSongCard(song = song) {
                                onSongClick(song, songsByLanguage) } } } }
                else -> {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = LightGray.copy(alpha = 0.3f)
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.MusicNote,
                                contentDescription = "No songs",
                                tint = MediumGray,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "No songs found",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = DarkGray
                            )
                            Text(
                                text = "Check your language preferences or try again",
                                fontSize = 14.sp,
                                color = MediumGray,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            TextButton(onClick = refreshSongs) {
                                Text(
                                    text = "Retry",
                                    color = Purple,
                                    fontWeight = FontWeight.SemiBold
                                ) } } } } } }
        if (currentSong != null) {
            MiniPlayer(
                currentSong = currentSong,
                isPlaying = isPlaying,
                onPlayPauseClick = { musicPlayerViewModel.togglePlayPause() },
                onPreviousClick = { musicPlayerViewModel.playPrevious() },
                onNextClick = { musicPlayerViewModel.playNext() },
                onPlayerClick = onMiniPlayerClick,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) } } }
@Composable
fun EnhancedSongCard(song: Song, onClick: () -> Unit = {}) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(85.dp)
            .clickable { onClick() }
            .shadow(6.dp, RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                AsyncImage(
                    model = song.thumbnailUrl.ifEmpty { null },
                    contentDescription = "${song.title} thumbnail",
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Purple.copy(alpha = 0.3f),
                                    Purple.copy(alpha = 0.1f)
                                )
                            )
                        ),
                    placeholder = painterResource(R.drawable.music),
                    error = painterResource(R.drawable.music),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .background(
                            Color.Black.copy(alpha = 0.6f),
                            CircleShape
                        )
                        .align(Alignment.Center),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Play ${song.title}",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = song.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = DarkGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = song.artist,
                    fontSize = 13.sp,
                    color = MediumGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .background(
                        LightGray.copy(alpha = 0.4f),
                        RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = song.duration,
                    fontSize = 11.sp,
                    color = DarkGray,
                    fontWeight = FontWeight.Medium
                ) } } } }
package com.audioplayer.tunecamusicdownloader

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.audioplayer.tunecamusicdownloader.data.model.Song
import com.audioplayer.tunecamusicdownloader.ui.theme.DarkGray
import com.audioplayer.tunecamusicdownloader.ui.theme.MediumGray
import com.audioplayer.tunecamusicdownloader.ui.theme.Purple
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.delay

@Composable
fun DiscoverScreen(
    onSongClick: (Song, List<Song>) -> Unit,
    musicPlayerViewModel: MusicPlayerViewModel,
    onMiniPlayerClick: () -> Unit
) {
    val context = LocalContext.current
    val musicRepository = remember { MusicRepository.getInstance(context) }
    val coroutineScope = rememberCoroutineScope()
    var searchText by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) }
    val searchResults by musicPlayerViewModel.searchResults.collectAsState()
    val allSongs by musicPlayerViewModel.allSongs.collectAsState()
    val trendingSongs by musicPlayerViewModel.trendingSongs.collectAsState()
    val isLoading by musicPlayerViewModel.isLoading.collectAsState()
    val isInitialLoading by musicPlayerViewModel.isInitialLoading.collectAsState()
    val errorMessage by musicPlayerViewModel.errorMessage.collectAsState()
    val currentSong by musicPlayerViewModel.currentSong.collectAsState()
    val isPlaying by musicPlayerViewModel.isPlaying.collectAsState()
    val recentSongs by musicPlayerViewModel.recentSongsState.collectAsState()
    val tabs = listOf("Suggested", "Songs")
    val adHelper = remember { AdHelper.getInstance(context) }
    var adView by remember { mutableStateOf<com.google.android.gms.ads.AdView?>(null) }
    val sharedPreferences = context.getSharedPreferences("MusicAppPrefs", Context.MODE_PRIVATE)
    var recentSearches by remember { mutableStateOf(loadRecentSearches(sharedPreferences)) }

    LaunchedEffect(Unit) {
        musicPlayerViewModel.loadInitialSongs()
    }

    LaunchedEffect(searchText) {
        if (searchText.length >= 2) {
            delay(500)
            musicPlayerViewModel.searchSongs(searchText)
            saveRecentSearch(sharedPreferences, searchText, recentSearches)
            recentSearches = loadRecentSearches(sharedPreferences)
        } else {
            musicPlayerViewModel.clearSearchResults()
        }
    }

    DisposableEffect(Unit) {
        adView = adHelper.loadBannerAd()
        onDispose {
            adView?.destroy()
            adView = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White,
                        Color(0xFFF8F9FA)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .padding(bottom = if (currentSong != null) 80.dp else 0.dp)
        ) {
            // Static Header
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Discover",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = Purple
                )
                Text(
                    text = "Find your rhythm",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = DarkGray.copy(alpha = 0.8f),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Static Search Bar
            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White, RoundedCornerShape(12.dp)),
                placeholder = {
                    Text(
                        "Search songs, artists...",
                        color = DarkGray.copy(alpha = 0.6f),
                        fontSize = 16.sp
                    )
                },
                leadingIcon = {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Purple
                        )
                    } else {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = "Search icon",
                            tint = Purple
                        )
                    }
                },
                trailingIcon = {
                    if (searchText.isNotEmpty()) {
                        IconButton(
                            onClick = { searchText = "" }
                        ) {
                            Icon(
                                Icons.Default.Clear,
                                contentDescription = "Clear search",
                                tint = DarkGray
                            )
                        }
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.Black,
                    unfocusedTextColor = Color.Black,
                    focusedBorderColor = Purple,
                    unfocusedBorderColor = DarkGray.copy(alpha = 0.3f),
                    cursorColor = Purple
                ),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Scrollable Content Area
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Recent Searches
                if (searchText.isEmpty() && recentSearches.isNotEmpty()) {
                    item {
                        Column {
                            Text(
                                text = "Recent Searches",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = DarkGray
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                items(recentSearches) { search ->
                                    Chip(
                                        text = search,
                                        onClick = { searchText = search },
                                        onDelete = {
                                            recentSearches = recentSearches - search
                                            saveRecentSearches(sharedPreferences, recentSearches)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Recently Played
                if (searchText.isEmpty() && recentSongs.isNotEmpty()) {
                    item {
                        Column {
                            Text(
                                text = "Recently Played",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = DarkGray
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                items(recentSongs) { song ->
                                    Column(
                                        modifier = Modifier.width(120.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Card(
                                            modifier = Modifier
                                                .size(90.dp)
                                                .clickable { onSongClick(song, recentSongs) },
                                            colors = CardDefaults.cardColors(containerColor = Color.White),
                                            shape = CircleShape
                                        ) {
                                            Box {
                                                AsyncImage(
                                                    model = song.thumbnailUrl.ifEmpty { null },
                                                    contentDescription = "${song.title} thumbnail",
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .clip(CircleShape),
                                                    contentScale = ContentScale.Crop,
                                                    placeholder = painterResource(R.drawable.music),
                                                    error = painterResource(R.drawable.music)
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .size(25.dp)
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
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = song.title,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = DarkGray,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = song.artist,
                                            fontSize = 12.sp,
                                            color = MediumGray,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Error Message
                errorMessage?.let { message ->
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = message,
                                    color = Color(0xFFD32F2F),
                                    fontSize = 14.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = {
                                    musicPlayerViewModel.clearError()
                                    if (searchText.isNotEmpty()) {
                                        musicPlayerViewModel.searchSongs(searchText)
                                    } else {
                                        musicPlayerViewModel.loadInitialSongs()
                                    }
                                }) {
                                    Text(
                                        text = "Retry",
                                        color = Purple,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                // Search Results or Tab Content
                if (searchText.isNotEmpty()) {
                    // Search Results
                    if (searchResults.isNotEmpty()) {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.QueueMusic,
                                    contentDescription = "Search results",
                                    tint = Purple
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Search Results (${searchResults.size})",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DarkGray
                                )
                            }
                        }

                        items(searchResults) { song ->
                            SongItem(
                                song = song,
                                onClick = { onSongClick(song, searchResults) }
                            )
                        }

                        if (searchResults.size >= 3) {
                            item {
                                AndroidView(
                                    factory = { adHelper.loadBannerAd() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp)
                                        .height(50.dp)
                                )
                            }
                        }
                    } else if (!isLoading) {
                        item {
                            EmptyStateContent(
                                icon = Icons.Default.SearchOff,
                                title = "No results found",
                                subtitle = "Try different keywords"
                            )
                        }
                    }
                } else {
                    // Tab Row
                    item {
                        TabRow(
                            selectedTabIndex = selectedTab,
                            containerColor = Color.White,
                            contentColor = DarkGray
                        ) {
                            tabs.forEachIndexed { index, tab ->
                                Tab(
                                    selected = selectedTab == index,
                                    onClick = { selectedTab = index },
                                    text = {
                                        Text(
                                            text = tab,
                                            fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                                            color = if (selectedTab == index) Purple else DarkGray
                                        )
                                    }
                                )
                            }
                        }
                    }

                    // Tab Content
                    when (selectedTab) {
                        0 -> {
                            // Suggested Tab Content
                            if (trendingSongs.isNotEmpty()) {
                                item {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.TrendingUp,
                                            contentDescription = "Trending songs",
                                            tint = Purple
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Trending Now",
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = DarkGray
                                        )
                                    }
                                }
                                items(trendingSongs) { song ->
                                    SongItem(
                                        song = song,
                                        onClick = { onSongClick(song, trendingSongs) }
                                    )
                                }
                            } else if (isInitialLoading) {
                                item {
                                    LoadingContent()
                                }
                            } else {
                                item {
                                    EmptyStateContent(
                                        icon = Icons.AutoMirrored.Filled.TrendingUp,
                                        title = "No trending songs",
                                        subtitle = "Check back later") } } }
                        1 -> {
                            if (allSongs.isNotEmpty()) {
                                items(allSongs) { song ->
                                    SongItem(
                                        song = song,
                                        onClick = { onSongClick(song, allSongs) }
                                    )
                                }
                            } else if (isInitialLoading) {
                                item {
                                    LoadingContent()
                                }
                            } else {
                                item {
                                    EmptyStateContent(
                                        icon = Icons.Default.MusicNote,
                                        title = "No songs found",
                                        subtitle = "Try refreshing"
                                    ) } } } } } } }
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
                    .padding(horizontal = 16.dp, vertical = 8.dp)) } } }
@Composable
private fun Chip(
    text: String,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier
            .padding(end = 8.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFF5F5F5)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Text(
                text = text,
                fontSize = 14.sp,
                color = DarkGray,
                modifier = Modifier.padding(end = 8.dp)
            )
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Clear,
                    contentDescription = "Delete chip",
                    tint = DarkGray.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@Composable
private fun SongItem(
    song: Song,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = song.thumbnailUrl.ifEmpty { null },
            contentDescription = "${song.title} thumbnail",
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFFF0F0F0)),
            placeholder = painterResource(R.drawable.music),
            error = painterResource(R.drawable.music),
            contentScale = ContentScale.Crop
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = DarkGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = song.artist,
                fontSize = 11.sp,
                color = DarkGray.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(id = R.drawable.playicon),
                    contentDescription = "Play",
                    tint = Purple,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.size(5.dp))
                if (song.views > 0) {
                    Text(
                        text = "${formatViews(song.views)} views",
                        fontSize = 11.5.sp,
                        color = DarkGray.copy(alpha = 0.5f)
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = song.duration,
                fontSize = 12.sp,
                color = Purple,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

@Composable
private fun EmptyStateContent(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            icon,
            contentDescription = "$title icon",
            tint = DarkGray.copy(alpha = 0.4f),
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = DarkGray
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            fontSize = 14.sp,
            color = DarkGray.copy(alpha = 0.7f)
        )
    }
}

@Composable
private fun LoadingContent() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(
            color = Purple,
            strokeWidth = 3.dp
        )
    }
}

private fun formatViews(views: Long): String {
    return when {
        views >= 1_000_000_000 -> String.format("%.1fB", views / 1_000_000_000.0)
        views >= 1_000_000 -> String.format("%.1fM", views / 1_000_000.0)
        views >= 1_000 -> String.format("%.1fK", views / 1_000.0)
        else -> views.toString()
    }
}

private fun saveRecentSearch(sharedPreferences: SharedPreferences, searchText: String, recentSearches: List<String>) {
    if (searchText.isNotEmpty()) {
        val updatedSearches = (listOf(searchText) + recentSearches).distinct().take(5)
        sharedPreferences.edit().putString("recent_searches", Gson().toJson(updatedSearches)).apply()
    }
}

private fun saveRecentSearches(sharedPreferences: SharedPreferences, searches: List<String>) {
    sharedPreferences.edit().putString("recent_searches", Gson().toJson(searches)).apply()
}

private fun loadRecentSearches(sharedPreferences: SharedPreferences): List<String> {
    val json = sharedPreferences.getString("recent_searches", null) ?: return emptyList()
    return Gson().fromJson(json, object : TypeToken<List<String>>() {}.type) ?: emptyList()
}
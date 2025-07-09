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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.datawaves.musicapp.data.model.Song
import com.datawaves.musicapp.ui.theme.DarkGray
import com.datawaves.musicapp.ui.theme.Purple
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
    var selectedTab by remember { mutableStateOf(0) }
    var searchResults by remember { mutableStateOf<List<Song>>(emptyList()) }
    var allSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var trendingSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var isInitialLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val currentSong by musicPlayerViewModel.currentSong.collectAsState()
    val isPlaying by musicPlayerViewModel.isPlaying.collectAsState()
    val tabs = listOf("Suggested", "Songs")
    LaunchedEffect(musicRepository) {
        coroutineScope.launch {
            try {
                val result = musicRepository.getTrendingSongs()
                result.onSuccess { songs ->
                    trendingSongs = songs
                    allSongs = songs
                }.onFailure { error ->
                    errorMessage = "Error loading trending songs: ${error.message}"
                    Log.e("DiscoverScreen", errorMessage!!) }
            } catch (e: Exception) {
                errorMessage = "Unexpected error: ${e.message}"
                Log.e("DiscoverScreen", errorMessage!!)
            } finally {
                isInitialLoading = false } } }
    LaunchedEffect(searchText) {
        if (searchText.length >= 2) {
            delay(300)
            isLoading = true
            try {
                val result = musicRepository.searchSongs(searchText)
                result.onSuccess { songs ->
                    searchResults = songs
                }.onFailure { error ->
                    searchResults = emptyList()
                    errorMessage = "Search failed: ${error.message}" }
            } catch (e: Exception) {
                searchResults = emptyList()
                errorMessage = "Search error: ${e.message}"
            } finally {
                isLoading = false }
        } else {
            searchResults = emptyList()
            errorMessage = null } }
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
                .padding(8.dp)
                .padding(bottom = if (currentSong != null) 80.dp else 0.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 1.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {

                Text(
                    text = "Discover",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = Purple)

                Text(
                    text = "Find your rhythm",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = DarkGray.copy(alpha = 0.8f),
                    modifier = Modifier.padding(top = 4.dp))
            }
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(
                        "Search songs, artists...",
                        color = DarkGray.copy(alpha = 0.6f),
                        fontSize = 16.sp) },
                leadingIcon = {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Purple)
                    } else {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = "Search icon",
                            tint = Purple) } },
                trailingIcon = {
                    if (searchText.isNotEmpty()) {
                        IconButton(
                            onClick = { searchText = "" },
                            modifier = Modifier.size(24.dp)) {
                            Icon(
                                Icons.Default.Clear,
                                contentDescription = "Clear search",
                                tint = DarkGray) } } },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.Black,
                    unfocusedTextColor = Color.Black,
                    focusedBorderColor = Purple,
                    unfocusedBorderColor = DarkGray.copy(alpha = 0.3f),
                    cursorColor = Purple),
                shape = RoundedCornerShape(12.dp),
                singleLine = true)
            Spacer(modifier = Modifier.height(16.dp))
            errorMessage?.let { message ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFFFFEBEE)),
                    shape = RoundedCornerShape(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = message,
                            color = Color(0xFFD32F2F),
                            fontSize = 14.sp,
                            modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            errorMessage = null
                            if (searchText.isNotEmpty()) {
                                coroutineScope.launch {
                                    isLoading = true
                                    try {
                                        val result = musicRepository.searchSongs(searchText)
                                        result.onSuccess { songs ->
                                            searchResults = songs
                                        }.onFailure { error ->
                                            searchResults = emptyList()
                                            errorMessage = "Search failed: ${error.message}" }
                                    } catch (e: Exception) {
                                        searchResults = emptyList()
                                        errorMessage = "Search error: ${e.message}"
                                    } finally {
                                        isLoading = false } }
                            } else {
                                coroutineScope.launch {
                                    isInitialLoading = true
                                    try {
                                        val result = musicRepository.getTrendingSongs()
                                        result.onSuccess { songs ->
                                            trendingSongs = songs
                                            allSongs = songs
                                        }.onFailure { error ->
                                            errorMessage = "Error loading trending: ${error.message}"
                                        }
                                    } catch (e: Exception) {
                                        errorMessage = "Unexpected error: ${e.message}"
                                    } finally {
                                        isInitialLoading = false } } } }) {
                            Text(
                                text = "Retry",
                                color = Purple,
                                fontWeight = FontWeight.SemiBold)} } } }
            if (searchText.isNotEmpty()) {
                SearchResultsContent(
                    searchResults = searchResults,
                    isLoading = isLoading,
                    onSongClick = onSongClick)
            } else {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color.White,
                    contentColor = DarkGray) {
                    tabs.forEachIndexed { index, tab ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            text = {
                                Text(
                                    text = tab,
                                    fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selectedTab == index) Purple else DarkGray) }) } }
                Spacer(modifier = Modifier.height(16.dp))
                when (selectedTab) {
                    0 -> SuggestedTab(
                        trendingSongs = trendingSongs,
                        isLoading = isInitialLoading,
                        onSongClick = onSongClick)
                    1 -> SongsTab(
                        allSongs = allSongs,
                        isLoading = isInitialLoading,
                        onSongClick = onSongClick) } } }
        if (currentSong != null) {
            Card(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)) {
                MiniPlayer(
                    currentSong = currentSong,
                    isPlaying = isPlaying,
                    onPlayPauseClick = { musicPlayerViewModel.togglePlayPause() },
                    onPreviousClick = { musicPlayerViewModel.playPrevious() },
                    onNextClick = { musicPlayerViewModel.playNext() },
                    onPlayerClick = onMiniPlayerClick,
                    modifier = Modifier.padding(8.dp)) } } } }
@Composable
private fun SearchResultsContent(
    searchResults: List<Song>,
    isLoading: Boolean,
    onSongClick: (Song, List<Song>) -> Unit) {
    if (searchResults.isNotEmpty()) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 8.dp)) {
                    Icon(
                        Icons.Default.QueueMusic,
                        contentDescription = "Search results",
                        tint = Purple)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Search Results (${searchResults.size})",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkGray) } }
            items(searchResults) { song ->
                SongItem(
                    song = song,
                    onClick = { onSongClick(song, searchResults) }) } }
    } else if (!isLoading) {
        EmptyStateContent(
            icon = Icons.Default.SearchOff,
            title = "No results found",
            subtitle = "Try different keywords") } }
@Composable
private fun SuggestedTab(
    trendingSongs: List<Song>,
    isLoading: Boolean,
    onSongClick: (Song, List<Song>) -> Unit
) {
    if (trendingSongs.isNotEmpty()) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 8.dp)) {
                    Icon(
                        Icons.Default.TrendingUp,
                        contentDescription = "Trending songs",
                        tint = Purple)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Trending Now",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkGray) } }
            items(trendingSongs) { song ->
                SongItem(
                    song = song,
                    onClick = { onSongClick(song, trendingSongs) }) } }
    } else if (isLoading) {
        LoadingContent()
    } else {
        EmptyStateContent(
            icon = Icons.Default.TrendingUp,
            title = "No trending songs",
            subtitle = "Check back later") } }
@Composable
private fun SongsTab(
    allSongs: List<Song>,
    isLoading: Boolean,
    onSongClick: (Song, List<Song>) -> Unit) {
    if (allSongs.isNotEmpty()) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(allSongs) { song ->
                SongItem(
                    song = song,
                    onClick = { onSongClick(song, allSongs) }) } }
    } else if (isLoading) {
        LoadingContent()
    } else {
        EmptyStateContent(
            icon = Icons.Default.MusicNote,
            title = "No songs found",
            subtitle = "Try refreshing") } }
@Composable
private fun SongItem(
    song: Song,
    onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        AsyncImage(
            model = song.thumbnailUrl.ifEmpty { null },
            contentDescription = "${song.title} thumbnail",
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFFF0F0F0)),
            placeholder = painterResource(R.drawable.music),
            error = painterResource(R.drawable.music),
            contentScale = ContentScale.Crop)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = DarkGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            Text(
                text = song.artist,
                fontSize = 14.sp,
                color = DarkGray.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            if (song.views > 0) {
                Text(
                    text = "${formatViews(song.views)} views",
                    fontSize = 12.sp,
                    color = DarkGray.copy(alpha = 0.5f)) } }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = song.duration,
                fontSize = 12.sp,
                color = Purple,
                fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.height(4.dp))
             } } }
@Composable
private fun EmptyStateContent(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(
            icon,
            contentDescription = "$title icon",
            tint = DarkGray.copy(alpha = 0.4f),
            modifier = Modifier.size(64.dp))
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
            color = DarkGray.copy(alpha = 0.7f)) } }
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
            strokeWidth = 3.dp) } }
private fun formatViews(views: Long): String {
    return when {
        views >= 1_000_000_000 -> String.format("%.1fB", views / 1_000_000_000.0)
        views >= 1_000_000 -> String.format("%.1fM", views / 1_000_000.0)
        views >= 1_000 -> String.format("%.1fK", views / 1_000.0)
        else -> views.toString() } }
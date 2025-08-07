package com.audioplayer.tunecamusicdownloader

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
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
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.audioplayer.tunecamusicdownloader.data.model.Song
import com.audioplayer.tunecamusicdownloader.ui.theme.DarkGray
import com.audioplayer.tunecamusicdownloader.ui.theme.LightGray
import com.audioplayer.tunecamusicdownloader.ui.theme.MediumGray
import com.audioplayer.tunecamusicdownloader.ui.theme.Purple
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Composable
fun HomeScreen(
    navController: NavController,
    musicPlayerViewModel: MusicPlayerViewModel,
    onSongClick: (Song, List<Song>) -> Unit,
    onMiniPlayerClick: () -> Unit,
    onDiscoverClick: () -> Unit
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
    var userPhotoUrl by remember { mutableStateOf<String?>(HomeScreenState.userPhotoUrl) }
    var userName by remember { mutableStateOf<String?>(HomeScreenState.userName) }
    var isRefreshing by remember { mutableStateOf(false) }
    val auth = FirebaseAuth.getInstance()
    val database = FirebaseDatabase.getInstance().reference
    val recentSongs by musicPlayerViewModel.recentSongsState.collectAsState()


    LaunchedEffect(auth.currentUser?.uid) {
        if (HomeScreenState.userPhotoUrl == null && HomeScreenState.userName == null) {
            auth.currentUser?.uid?.let { userId ->
                try {
                    val snapshot = database.child("users").child(userId).get().await()
                    userPhotoUrl = snapshot.child("photoUrl").value?.toString()
                        ?: auth.currentUser?.photoUrl?.toString()
                    userName = snapshot.child("name").value?.toString()
                        ?: auth.currentUser?.displayName
                    HomeScreenState.userPhotoUrl = userPhotoUrl
                    HomeScreenState.userName = userName
                } catch (e: Exception) {
                    Log.e("HomeScreen", "Error loading user data: ${e.message}") } } } }
    val refreshSongs: () -> Unit = {
        isRefreshing = true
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
                    errorMessage = "Something went wrong, refresh again"
                    HomeScreenState.errorMessage = errorMessage
                    Log.e("HomeScreen", errorMessage!!)
                }
            } catch (e: Exception) {
                errorMessage = "Unexpected error: ${e.message}"
                HomeScreenState.errorMessage = errorMessage
                Log.e("HomeScreen", errorMessage!!)
            } finally {
                isLoading = false
                isRefreshing = false
                HomeScreenState.isLoading = false
            }
        }
    }
    LaunchedEffect(Unit) {
        if (!hasInitialized) {
            hasInitialized = true
            HomeScreenState.hasInitialized = true
            if (songsByLanguage.isEmpty()) {
                refreshSongs() } } }
    DisposableEffect(Unit) {
        val activity = context as ComponentActivity
        val lifecycleObserver = object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                musicPlayerViewModel.recentSongs.clear()
            }
        }
        activity.lifecycle.addObserver(lifecycleObserver)
        onDispose {
            activity.lifecycle.removeObserver(lifecycleObserver) } }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White,
                        Color(0xFFF8F9FA))))){
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .padding(bottom = if (currentSong != null) 80.dp else 0.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            )  {
                    Row(verticalAlignment = Alignment.CenterVertically) {

                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Hello  ${(userName ?: "User").let { if (it.length > 13) "${it.take(14)}.." else it }}!😀",                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = DarkGray
                            )
                            Text(
                                text = "Welcome to TuneCa",
                                fontSize = 14.sp,
                                color = MediumGray) } }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = { onDiscoverClick() },
                        modifier = Modifier.size(54.dp)

                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.search),
                            contentDescription = "Search",
                            tint = DarkGray,
                            modifier = Modifier.size(54.dp)) }
                    IconButton(
                        onClick = { navController.navigate("profile") }
                    ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        color = DarkGray.copy(alpha = 0.3f),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (userPhotoUrl != null) {
                                    AsyncImage(
                                        model = userPhotoUrl,
                                        contentDescription = "Profile Picture",
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape),
                                        contentScale = ContentScale.Crop,
                                        error = painterResource(id = R.drawable.ic_person_placeholder),
                                        placeholder = painterResource(id = R.drawable.ic_person_placeholder)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = "Profile",
                                        tint = DarkGray,
                                        modifier = Modifier.size(20.dp)) } } } } }
            Spacer(modifier = Modifier.height(24.dp))

            if (recentSongs.isNotEmpty()) {
                RecentSongsCard(
                    recentSongs = recentSongs,
                    onSongClick = { song ->
                        onSongClick(song, recentSongs)
                    })
            } else {
                DiscoverMusicCard(navController = navController, onDiscoverClick = onDiscoverClick)
            }

            Spacer(modifier = Modifier.height(32.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource( id=R.drawable.playicon),
                        contentDescription = "Play",
                        tint = Purple,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Column {
                        Text(
                            text = " Songs in Your Language",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                            color = DarkGray) } }
                val infiniteTransition = rememberInfiniteTransition(label = "refresh")
                val rotationAngle by infiniteTransition.animateFloat(
                    initialValue = 0f,
                    targetValue = if (isRefreshing) 360f else 0f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1000, easing = LinearEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "rotation"
                )

                IconButton(onClick = { refreshSongs() }) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh",
                        tint = Purple,
                        modifier = Modifier
                            .size(24.dp)
                            .rotate(rotationAngle)
                    )
                } }
            Spacer(modifier = Modifier.height(16.dp))
            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = Purple,
                            strokeWidth = 3.dp) } }
                errorMessage != null -> {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFFF8F9FA)
                        ),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(80.dp)
                                    .background(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                Color(0xFFFFFFFF),
                                                Color(0xFFFFFFFF)
                                            )
                                        ),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.img_2),
                                    contentDescription = "Error loading music",
                                    tint = Color(0xFF000000),
                                    modifier = Modifier.size(70.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Oops! Something went wrong",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = DarkGray,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "We couldn't load your music right now",
                                fontSize = 14.sp,
                                color = MediumGray,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            TextButton(
                                onClick = refreshSongs,
                                modifier = Modifier
                                    .background(
                                        Purple.copy(alpha = 0.1f),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .padding(horizontal = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Retry",
                                    tint = Purple,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Try Again",
                                    color = Purple,
                                    fontWeight = FontWeight.SemiBold) } } } }
                songsByLanguage.isNotEmpty() -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(songsByLanguage) { song ->
                            EnhancedSongCard(song = song) {
                                onSongClick(song, songsByLanguage)
                                musicPlayerViewModel.recentSongs.add(0, song) // Add to recent songs
                            } } } }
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
                                    fontWeight = FontWeight.SemiBold) } } } } } }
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
fun RecentSongsCard(
    recentSongs: List<Song>,
    onSongClick: (Song) -> Unit
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 0.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Recently Played",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = DarkGray
            )
        }
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 8.dp)
        ) {
            items(recentSongs) { song ->
                Column(
                    modifier = Modifier
                        .width(120.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Card(
                        modifier = Modifier
                            .size(120.dp)
                            .clickable { onSongClick(song) },
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Box {
                            AsyncImage(
                                model = song.thumbnailUrl.ifEmpty { null },
                                contentDescription = "${song.title} thumbnail",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop,
                                placeholder = painterResource(R.drawable.music),
                                error = painterResource(R.drawable.music)
                            )
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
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
                                    modifier = Modifier.size(20.dp)) } } }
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
                        textAlign = TextAlign.Center) } } } } }
@Composable
fun EnhancedSongCard(song: Song, onClick: () -> Unit = {} ,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(75.dp)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                AsyncImage(
                    model = song.thumbnailUrl.ifEmpty { null },
                    contentDescription = "${song.title} thumbnail",
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Purple.copy(alpha = 0.3f),
                                    Purple.copy(alpha = 0.1f)))),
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
                        modifier = Modifier.size(14.dp)) } }
            Spacer(modifier = Modifier.width(16.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = song.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = DarkGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = song.artist,
                    fontSize = 11.sp,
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
                    fontWeight = FontWeight.Medium) } } } }

@Composable
fun DiscoverMusicCard(navController: NavController ,
                      onDiscoverClick: () -> Unit) {
    data class BannerItem(
        val title: String,
        val subtitle: String,
        val emoji: String,
        val route: String
    )
    val bannerItems = listOf(
        BannerItem(
            title = "Vibe",
            subtitle = "Fresh tracks just for you!",
            emoji = "🎵",
            route = "new_releases"
        ),
        BannerItem(
            title = "Trending",
            subtitle = "What's trending now!",
            emoji = "🔥",
            route = "top_hits"
        ),
        BannerItem(
            title = "Gym Energy",
            subtitle = "Ready for Workout?!",
            emoji = "💪",
            route = "mood_boosters"
        ),
        BannerItem(
            title = "Chill Vibes",
            subtitle = "Relax and unwind",
            emoji = "🌳",
            route = "chill_vibes"
        ))
    var currentBannerIndex by remember { mutableIntStateOf(0) }
    val scale by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "scale"
    )
    val gradientColors by animateColorAsState(
        targetValue = when (currentBannerIndex) {
            0 -> Color(0xFF9C27B0)
            1 -> Color(0xFFE91E63)
            2 -> Color(0xFF2196F3)
            else -> Color(0xFF5AE35D)
        },
        animationSpec = tween(durationMillis = 1000, easing = LinearEasing),
        label = "gradient"
    )

    LaunchedEffect(Unit) {
        while (true) {
            delay(5000)
            currentBannerIndex = (currentBannerIndex + 1) % bannerItems.size } }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(2.5f)
            .shadow(12.dp, RoundedCornerShape(24.dp))
            .clickable {
                onDiscoverClick()
            }
            .scale(scale),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = RoundedCornerShape(24.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            gradientColors,
                            gradientColors.copy(alpha = 0.8f),
                            gradientColors.copy(alpha = 0.6f))))) {
            AnimatedContent(
                targetState = currentBannerIndex,
                transitionSpec = {
                    fadeIn(animationSpec = tween(500)) togetherWith fadeOut(animationSpec = tween(500))
                },
                modifier = Modifier.fillMaxSize(),
                label = "banner_transition"
            ) { index ->
                val banner = bannerItems[index]
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = banner.title.uppercase(),
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.9f),
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = banner.subtitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                lineHeight = 24.sp
                            ),
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                    }
                    Box(
                        modifier = Modifier
                            .size(90.dp)
                            .background(
                                Color.White.copy(alpha = 0.15f),
                                RoundedCornerShape(20.dp)
                            )
                            .wrapContentSize(Alignment.Center),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = banner.emoji,
                            fontSize = 40.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Bold) } } } } } }
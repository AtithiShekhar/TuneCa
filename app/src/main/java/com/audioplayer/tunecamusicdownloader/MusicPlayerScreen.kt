package com.audioplayer.tunecamusicdownloader

import android.content.Context
import android.os.Build
import android.os.CountDownTimer
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Queue
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.audioplayer.tunecamusicdownloader.data.model.Song
import com.google.android.gms.ads.nativead.NativeAdView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun MusicPlayerScreen(
    song: Song,
    playlist: List<Song>,
    viewModel: MusicPlayerViewModel,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val currentSong by viewModel.currentSong.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val isBuffering by viewModel.isBuffering.collectAsStateWithLifecycle()
    val currentPosition by viewModel.currentPosition.collectAsStateWithLifecycle()
    val duration by viewModel.duration.collectAsStateWithLifecycle()
    val isDownloading by viewModel.isDownloading.collectAsStateWithLifecycle()
    val downloadProgress by viewModel.downloadProgress.collectAsStateWithLifecycle()
    val isDownloaded by viewModel.isDownloaded.collectAsStateWithLifecycle()
    val isShuffleEnabled by viewModel.isShuffleEnabled.collectAsStateWithLifecycle()
    val repeatMode by viewModel.repeatMode.collectAsStateWithLifecycle()
    val volume by viewModel.volume.collectAsStateWithLifecycle()
    val playbackSpeed by viewModel.playbackSpeed.collectAsStateWithLifecycle()
    val downloadError by viewModel.downloadError.collectAsStateWithLifecycle()
    val adHelper = remember { AdHelper.getInstance(context) }
    val songPlayCount by adHelper.songPlayCount.collectAsStateWithLifecycle()
    val nativeAd by adHelper.nativeAd.collectAsStateWithLifecycle()
    var showAddToPlaylistDialog by remember { mutableStateOf(false) }
    var showVolumeControl by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var lastSkipTime by remember { mutableLongStateOf(0L) }
    val skipDebounceDelay = 500L
    var timerRemaining by remember { mutableStateOf<Long?>(null) }
    var timer by remember { mutableStateOf<CountDownTimer?>(null) }
    val coroutineScope = rememberCoroutineScope()
    var showPlaybackSettings by remember { mutableStateOf(false) }
    val bottomSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    SideEffect {
        val window = (context as ComponentActivity).window
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
    }

    val performHapticFeedback = remember {
        {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    vibratorManager?.defaultVibrator?.vibrate(
                        VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
                } else {
                    @Suppress("DEPRECATION")
                    val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        vibrator?.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
                    } else {
                        @Suppress("DEPRECATION")
                        vibrator?.vibrate(50)
                    }
                }
            } catch (e: Exception) { } } }
    LaunchedEffect(song.id) {
        Log.d("MusicPlayer", "Song changed to: ${song.title}, ID: ${song.id}")
        adHelper.destroyNativeAd()
        adHelper.incrementSongCount()

        if (adHelper.shouldShowInterstitialAd()) {
            Log.d("MusicPlayer", "Showing interstitial ad...")
            if (viewModel.isPlaying.value) {
                viewModel.togglePlayPause()
            }
            adHelper.showInterstitialAd(
                activity = context as ComponentActivity,
                onAdClosed = {
                    Log.d("MusicPlayer", "Interstitial ad closed, resuming music")
                    coroutineScope.launch {
                        delay(500)
                        if (!viewModel.isPlaying.value) {
                            viewModel.togglePlayPause() } } })
        } else {
            Log.d("MusicPlayer", "Interstitial ad conditions not met")
        }

        delay(4000)
        if (songPlayCount >= 3) {
            adHelper.loadNativeAd(
                onAdLoaded = { },
                onAdFailed = { error -> }) }
        viewModel.resetDownloadStateForSong(song.id) }
    DisposableEffect(timerRemaining) {
        timer?.cancel()
        timer = null
        timerRemaining?.let { remaining ->
            timer = object : CountDownTimer(remaining, 100) {
                override fun onTick(millisUntilFinished: Long) {
                    if (millisUntilFinished % 1000 <= 100) {
                        timerRemaining = millisUntilFinished
                    }
                }
                override fun onFinish() {
                    viewModel.cancelCurrentPlayback()
                    timerRemaining = null
                    timer = null
                }
            }.start()
        }
        onDispose {
            timer?.cancel()
            timer = null } }
    LaunchedEffect(song.id, isDownloaded) {
        if (song.id != currentSong?.id) {
            viewModel.cancelCurrentPlayback()
            viewModel.playSong(song, playlist)
            viewModel.resetDownloadStateForSong(song.id)
        } else if (!viewModel.isPlaying.value) {
            viewModel.togglePlayPause() } }
    DisposableEffect(Unit) {
        onDispose {
            timer?.cancel()
            timer = null
            adHelper.destroyNativeAd()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFF8F9FA),
                        Color(0xFFE9ECEF),
                        Color(0xFFDEE2E6),
                        Color(0xFFCED4DA)
                    ),
                    radius = 1200f
                )
            )
            .statusBarsPadding()
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                    }
                ) { change, dragAmount ->
                    val totalDragX = dragAmount.x
                    val totalDragY = dragAmount.y

                    if (abs(totalDragX) > abs(totalDragY) && abs(totalDragX) > 100f) {
                        val currentTime = System.currentTimeMillis()
                        if (currentTime - lastSkipTime > skipDebounceDelay) {
                            lastSkipTime = currentTime
                            performHapticFeedback()

                            if (totalDragX > 0) {
                                viewModel.playPrevious()
                            } else {
                                viewModel.playNext() } } } } }) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 16.dp)
        ) {
            downloadError?.let { error ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0)),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = error,
                            color = Color(0xFFE65100),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center
                        )
                        TextButton(
                            onClick = {
                                performHapticFeedback()
                                coroutineScope.launch {
                                    viewModel.downloadCurrentSong()
                                }
                            },
                            enabled = !isDownloading
                        ) {
                            Text("Retry", color = Color(0xFF6200EE), fontWeight = FontWeight.Bold)
                        } } } }
            TopBar(
                onBackClick = {
                    performHapticFeedback()
                    onBackClick()
                },
                onVolumeClick = {
                    performHapticFeedback()
                    showVolumeControl = !showVolumeControl
                    if (showVolumeControl) showPlaybackSettings = false
                    if (showVolumeControl) showSleepTimer = false
                },
                onSettingsClick = {
                    performHapticFeedback()
                    showPlaybackSettings = !showPlaybackSettings
                    if (showPlaybackSettings) showVolumeControl = false
                    if (showPlaybackSettings) showSleepTimer = false
                },
                onDownloadClick = {
                    if (!isDownloading) {
                        performHapticFeedback()
                        if (!isDownloaded) {
                            viewModel.downloadCurrentSong() } } },
                onCancelDownloadClick = {
                    performHapticFeedback()
                    viewModel.cancelDownload()
                },
                onPlaylistClick = {
                    performHapticFeedback()
                    showAddToPlaylistDialog = true
                },
                isDownloaded = isDownloaded && currentSong?.id == song.id,
                isDownloading = isDownloading && currentSong?.id == song.id,
                downloadProgress = if (currentSong?.id == song.id) downloadProgress else 0f
            )
            Spacer(modifier = Modifier.height(22.dp))
            if (songPlayCount >= 3 && nativeAd != null) {
                NativeAdSection(nativeAd = nativeAd)
            } else {
                AlbumArtSection(
                    currentSong = currentSong
                )
            }
            Spacer(modifier = Modifier.height(32.dp))
            SongInfoSection(
                currentSong = currentSong,
                isDownloaded = isDownloaded && currentSong?.id == song.id
            )
            Spacer(modifier = Modifier.height(24.dp))
            ProgressSection(
                currentPosition = currentPosition,
                duration = duration,
                onSeek = { position ->
                    performHapticFeedback()
                    viewModel.seekTo(position)
                }
            )
            Spacer(modifier = Modifier.height(14.dp))
            ControlButtonsSection(
                isPlaying = isPlaying,
                isLoading = isLoading,
                isBuffering = isBuffering,
                onPreviousClick = {
                    val currentTime = System.currentTimeMillis()
                    if (currentTime - lastSkipTime > skipDebounceDelay) {
                        lastSkipTime = currentTime
                        performHapticFeedback()
                        viewModel.playPrevious()
                    }
                },
                onPlayPauseClick = {
                    performHapticFeedback()
                    viewModel.togglePlayPause()
                },
                onNextClick = {
                    val currentTime = System.currentTimeMillis()
                    if (currentTime - lastSkipTime > skipDebounceDelay) {
                        lastSkipTime = currentTime
                        performHapticFeedback()
                        viewModel.playNext()
                    }
                }
            )
            Spacer(modifier = Modifier.height(12.dp))
            AdditionalControlsSection(
                isShuffleEnabled = isShuffleEnabled,
                repeatMode = repeatMode,
                timerRemaining = timerRemaining,
                onShuffleClick = {
                    performHapticFeedback()
                    viewModel.toggleShuffle()
                },
                onRepeatClick = {
                    performHapticFeedback()
                    viewModel.toggleRepeatMode()
                },
                onTimerClick = {
                    performHapticFeedback()
                    showSleepTimer = !showSleepTimer
                    if (showSleepTimer) showVolumeControl = false
                    if (showSleepTimer) showPlaybackSettings = false }) }
        AnimatedVisibility(
            visible = showVolumeControl,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier.zIndex(1f)
        ) {
            VolumeControlCard(
                volume = volume,
                onVolumeChange = { newVolume ->
                    performHapticFeedback()
                    viewModel.setVolume(newVolume) }) }
        if (showPlaybackSettings) {
            ModalBottomSheet(
                onDismissRequest = { showPlaybackSettings = false },
                sheetState = bottomSheetState,
                windowInsets = WindowInsets(0),
                dragHandle = {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(4.dp)
                            .background(Color(0xFFCED4DA), RoundedCornerShape(2.dp))) }) {
                PlaybackSettingsBottomSheet(
                    playbackSpeed = playbackSpeed,
                    onPlaybackSpeedChange = { newSpeed ->
                        performHapticFeedback()
                        viewModel.setPlaybackSpeed(newSpeed)
                    },
                    viewModel = viewModel) } }
        AnimatedVisibility(
            visible = showSleepTimer,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier
                .zIndex(1f)
                .align(Alignment.BottomCenter)
        ) {
            SleepTimerCard(
                onTimerSelected = { minutes ->
                    performHapticFeedback()
                    timerRemaining = minutes * 60 * 1000L
                    showSleepTimer = false
                },
                onCancelTimer = {
                    performHapticFeedback()
                    timer?.cancel()
                    timer = null
                    timerRemaining = null
                    showSleepTimer = false }) } }
    if (showAddToPlaylistDialog) {
        AddToPlaylistDialog(
            song = song,
            onDismiss = { showAddToPlaylistDialog = false },
            onAdded = { showAddToPlaylistDialog = false },
            musicRepository = viewModel.musicRepository) } }
@Composable
private fun NativeAdSection(
    nativeAd: com.google.android.gms.ads.nativead.NativeAd?
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .shadow(
                    elevation = 20.dp,
                    shape = RoundedCornerShape(24.dp),
                    ambientColor = Color(0xFF6200EE).copy(alpha = 0.1f),
                    spotColor = Color(0xFF6200EE).copy(alpha = 0.2f)
                ),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
        ) {
            nativeAd?.let {
                AndroidView(
                    factory = { context ->
                        NativeAdView(context).apply {
                            val mainLayout = android.widget.LinearLayout(context).apply {
                                orientation = android.widget.LinearLayout.VERTICAL
                                setPadding(16, 16, 16, 16)
                                layoutParams = android.widget.LinearLayout.LayoutParams(
                                    android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                                    android.widget.LinearLayout.LayoutParams.MATCH_PARENT
                                )
                            }
                            val topSection = android.widget.LinearLayout(context).apply {
                                orientation = android.widget.LinearLayout.HORIZONTAL
                                layoutParams = android.widget.LinearLayout.LayoutParams(
                                    android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                                    0,
                                    1f
                                )
                            }
                            it.icon?.let { icon ->
                                val iconView = android.widget.ImageView(context).apply {
                                    setImageDrawable(icon.drawable)
                                    scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
                                    adjustViewBounds = true
                                    val drawable = android.graphics.drawable.GradientDrawable().apply {
                                        shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                                        cornerRadius = 12f
                                        setColor(android.graphics.Color.parseColor("#F8F8F8"))
                                        setStroke(1, android.graphics.Color.parseColor("#E0E0E0"))
                                    }
                                    background = drawable
                                    setPadding(8, 8, 8, 8)
                                }
                                val iconParams = android.widget.LinearLayout.LayoutParams(
                                    0,
                                    android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                                    1f
                                ).apply {
                                    marginEnd = 12
                                }
                                topSection.addView(iconView, iconParams)
                                this.iconView = iconView
                            }
                            val textSection = android.widget.LinearLayout(context).apply {
                                orientation = android.widget.LinearLayout.VERTICAL
                                layoutParams = android.widget.LinearLayout.LayoutParams(
                                    0,
                                    android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                                    1f
                                )
                                setPadding(12, 8, 0, 0)
                            }
                            it.headline?.let { headline ->
                                val headlineView = android.widget.TextView(context).apply {
                                    text = headline
                                    textSize = 16f
                                    setTypeface(android.graphics.Typeface.DEFAULT_BOLD)
                                    setTextColor(android.graphics.Color.parseColor("#000000"))
                                    maxLines = 2
                                    ellipsize = android.text.TextUtils.TruncateAt.END
                                }
                                textSection.addView(headlineView)
                                this.headlineView = headlineView
                            }
                            it.starRating?.let { rating ->
                                val ratingView = android.widget.TextView(context).apply {
                                    text = "★".repeat(rating.toInt()) + " ${String.format("%.1f", rating)}"
                                    textSize = 12f
                                    setTextColor(android.graphics.Color.parseColor("#FF9800"))
                                    setPadding(0, 8, 0, 0)
                                }
                                textSection.addView(ratingView)
                                this.starRatingView = ratingView
                            }
                            it.store?.let { store ->
                                val storeView = android.widget.TextView(context).apply {
                                    text = store
                                    textSize = 11f
                                    setTextColor(android.graphics.Color.parseColor("#666666"))
                                    setPadding(0, 4, 0, 0)
                                }
                                textSection.addView(storeView)
                                this.storeView = storeView
                            }
                            it.body?.let { body ->
                                val bodyView = android.widget.TextView(context).apply {
                                    text = body
                                    textSize = 12f
                                    setTextColor(android.graphics.Color.parseColor("#666666"))
                                    maxLines = 3
                                    ellipsize = android.text.TextUtils.TruncateAt.END
                                    setPadding(0, 8, 0, 0)
                                }
                                textSection.addView(bodyView)
                                this.bodyView = bodyView
                            }
                            topSection.addView(textSection)
                            mainLayout.addView(topSection)
                            it.callToAction?.let { cta ->
                                val ctaView = android.widget.Button(context).apply {
                                    text = cta
                                    textSize = 14f
                                    setTextColor(android.graphics.Color.WHITE)
                                    val drawable = android.graphics.drawable.GradientDrawable().apply {
                                        shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                                        cornerRadius = 8f
                                        setColor(android.graphics.Color.parseColor("#1976D2"))
                                    }
                                    background = drawable
                                    setPadding(16, 12, 16, 12)
                                    layoutParams = android.widget.LinearLayout.LayoutParams(
                                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                                        android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
                                    ).apply {
                                        topMargin = 12
                                    }
                                }
                                mainLayout.addView(ctaView)
                                this.callToActionView = ctaView
                            }
                            addView(mainLayout)
                            setNativeAd(it) } },
                    modifier = Modifier.fillMaxSize()
                )
            } ?: Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFF0F0F0)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = Color(0xFF6200EE),
                    strokeWidth = 3.dp) } } } }
@Composable
@Stable
private fun TopBar(
    onBackClick: () -> Unit,
    onVolumeClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onCancelDownloadClick: () -> Unit,
    onPlaylistClick: () -> Unit,
    isDownloaded: Boolean,
    isDownloading: Boolean,
    downloadProgress: Float
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBackClick) {
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = "Minimize",
                tint = Color(0xFF495057),
                modifier = Modifier.size(28.dp)
            )
        }
        Text(
            text = "Now Playing",
            color = Color(0xFF212529),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        Row {
            IconButton(onClick = onVolumeClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = "Volume",
                    tint = Color(0xFF495057),
                    modifier = Modifier.size(24.dp)
                )
            }
            IconButton(onClick = onSettingsClick) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Playback Settings",
                    tint = Color(0xFF495057),
                    modifier = Modifier.size(24.dp)
                )
            }
            IconButton(onClick = onPlaylistClick) {
                Icon(
                    imageVector = Icons.Default.Queue,
                    contentDescription = "Add to Playlist",
                    tint = Color(0xFF495057),
                    modifier = Modifier.size(24.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isDownloading -> Color(0xFFE3F2FD)
                            isDownloaded -> Color(0xFFE8F5E8)
                            else -> Color.Transparent
                        }
                    )
                    .clickable(
                        enabled = !isDownloaded && !isDownloading
                    ) {
                        if (!isDownloading && !isDownloaded) {
                            onDownloadClick()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                when {
                    isDownloaded -> {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Downloaded",
                            tint = Color(0xFF4CAF50),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    isDownloading -> {
                        Box(contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                progress = { downloadProgress },
                                color = Color(0xFF57E05C),
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(28.dp)
                            )
                            IconButton(
                                onClick = onCancelDownloadClick,
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cancel Download",
                                    tint = Color(0xFFFF5722),
                                    modifier = Modifier.size(16.dp)) } }
                        if (downloadProgress > 0f) {
                            Text(
                                text = "${(downloadProgress * 100).toInt()}%",
                                color = Color(0xFF272E32),
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .offset(y = 20.dp)
                                    .background(Color.White, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 3.dp, vertical = 1.dp)) } }
                    else -> {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Download",
                            tint = Color(0xFF495057),
                            modifier = Modifier.size(24.dp)) } } } } } }
@Composable
private fun VolumeControlCard(
    volume: Float,
    onVolumeChange: (Float) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 80.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.75f)),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Text(
                text = "Volume: ${(volume * 100).toInt()}%",
                color = Color(0xFF212529),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))
            Slider(
                value = volume,
                onValueChange = onVolumeChange,
                colors = SliderDefaults.colors(
                    thumbColor = Color(0xFF6200EE),
                    activeTrackColor = Color(0xFF6200EE),
                    inactiveTrackColor = Color(0xFFE9ECEF)
                ),
                modifier = Modifier.fillMaxWidth()) } } }
@Composable
fun PlaybackSettingsBottomSheet(
    playbackSpeed: Float,
    onPlaybackSpeedChange: (Float) -> Unit,
    viewModel: MusicPlayerViewModel
) {
    val bandLevels by viewModel.equalizerBandLevels.collectAsStateWithLifecycle()
    val bandFrequencies by viewModel.equalizerBandFrequencies.collectAsStateWithLifecycle()
    val levelRange by viewModel.equalizerLevelRange.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val performHapticFeedback = {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vibratorManager?.defaultVibrator?.vibrate(
                    VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
                )
            } else {
                @Suppress("DEPRECATION")
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(50) } }
        } catch (_: Exception) { } }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.White,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .padding(bottom = 16.dp)
        ) {
            Text(
                text = "Playback Settings",
                color = Color(0xFF1A1A1A),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF8F9FA)),
                shape = RoundedCornerShape(12.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "Playback Speed",
                        color = Color(0xFF495057),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "${String.format("%.1f", playbackSpeed)}x",
                        color = Color(0xFF1A1A1A),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Slider(
                        value = playbackSpeed,
                        onValueChange = {
                            performHapticFeedback()
                            onPlaybackSpeedChange(it)
                        },
                        valueRange = 0.5f..2.0f,
                        steps = 6,
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFF6200EE),
                            activeTrackColor = Color(0xFF6200EE),
                            inactiveTrackColor = Color(0xFFDEE2E6)
                        ),
                        modifier = Modifier.fillMaxWidth()) } }
            Spacer(modifier = Modifier.height(12.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF8F9FA)),
                shape = RoundedCornerShape(12.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "Equalizer",
                        color = Color(0xFF495057),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    if (bandLevels.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Equalizer not available",
                                color = Color(0xFF6C757D),
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(bandLevels.size) { index ->
                                Column(
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = bandFrequencies.getOrNull(index) ?: "Band ${index + 1}",
                                            color = Color(0xFF1A1A1A),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = "${bandLevels[index] / 100}dB",
                                            color = Color(0xFF6200EE),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Slider(
                                        value = bandLevels[index].toFloat(),
                                        onValueChange = { newLevel ->
                                            performHapticFeedback()
                                            viewModel.setEqualizerBandLevel(index, newLevel.toInt())
                                        },
                                        valueRange = levelRange[0].toFloat()..levelRange[1].toFloat(),
                                        steps = (levelRange[1] - levelRange[0]) / 100 - 1,
                                        colors = SliderDefaults.colors(
                                            thumbColor = Color(0xFF6200EE),
                                            activeTrackColor = Color(0xFF6200EE),
                                            inactiveTrackColor = Color(0xFFDEE2E6)
                                        ),
                                        modifier = Modifier.fillMaxWidth()) } } } } } } } } }
@Composable
private fun AlbumArtSection(
    currentSong: Song?
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .size(300.dp)
                .shadow(
                    elevation = 20.dp,
                    shape = RoundedCornerShape(24.dp),
                    ambientColor = Color(0xFF6200EE).copy(alpha = 0.1f),
                    spotColor = Color(0xFF6200EE).copy(alpha = 0.2f)
                ),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
        ) {
            AsyncImage(
                model = currentSong?.thumbnailUrl,
                contentDescription = "Album art",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                placeholder = painterResource(R.drawable.music),
                error = painterResource(R.drawable.music)) } } }
@Composable
private fun SongInfoSection(
    currentSong: Song?,
    isDownloaded: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = currentSong?.title ?: "",
            color = Color(0xFF212529),
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = currentSong?.artist ?: "",
            color = Color(0xFF6C757D),
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (isDownloaded) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CloudOff,
                    contentDescription = "Offline",
                    tint = Color(0xFF28A745),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Playing Offline",
                    color = Color(0xFF28A745),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold) } } } }
@Composable
private fun ProgressSection(
    currentPosition: Int,
    duration: Int,
    onSeek: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatTime(currentPosition),
                color = Color(0xFF495057),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = formatTime(duration),
                color = Color(0xFF495057),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        val progress = if (duration > 0) {
            (currentPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
        } else 0f
        Box(
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(
                        Color(0xFFE9ECEF),
                        RoundedCornerShape(2.dp)
                    )
                    .align(Alignment.Center)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(4.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF6200EE),
                                Color(0xFF9C27B0),
                                Color(0xFFEA73F1),
                                Color(0xFFFF6C9F)
                            )
                        ),
                        RoundedCornerShape(2.dp)
                    )
                    .align(Alignment.CenterStart)
            )
            Slider(
                value = progress,
                onValueChange = { newProgress ->
                    if (duration > 0) {
                        val newPosition = (newProgress * duration).toInt()
                        onSeek(newPosition)
                    }
                },
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.Transparent,
                    inactiveTrackColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)) } } }
@Composable
private fun ControlButtonsSection(
    isPlaying: Boolean,
    isLoading: Boolean,
    isBuffering: Boolean,
    onPreviousClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onNextClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onPreviousClick,
            modifier = Modifier
                .size(60.dp)
                .background(
                    Color(0xFFF8F9FA),
                    CircleShape
                )
                .border(
                    1.dp,
                    Color(0xFFDEE2E6),
                    CircleShape
                )
        ) {
            Icon(
                imageVector = Icons.Default.SkipPrevious,
                contentDescription = "Previous",
                tint = Color(0xFF495057),
                modifier = Modifier.size(32.dp)
            )
        }
        Card(
            modifier = Modifier.size(80.dp),
            shape = CircleShape,
            colors = CardDefaults.cardColors(
                containerColor = Color.White
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF6200EE)),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading || isBuffering) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 3.dp
                    )
                } else {
                    IconButton(
                        onClick = onPlayPauseClick,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)) } } } }
        IconButton(
            onClick = onNextClick,
            modifier = Modifier
                .size(60.dp)
                .background(
                    Color(0xFFF8F9FA),
                    CircleShape
                )
                .border(
                    1.dp,
                    Color(0xFFDEE2E6),
                    CircleShape
                )
        ) {
            Icon(
                imageVector = Icons.Default.SkipNext,
                contentDescription = "Next",
                tint = Color(0xFF495057),
                modifier = Modifier.size(32.dp))} } }
@Composable
private fun AdditionalControlsSection(
    isShuffleEnabled: Boolean,
    repeatMode: MusicPlayerViewModel.RepeatMode,
    timerRemaining: Long?,
    onShuffleClick: () -> Unit,
    onRepeatClick: () -> Unit,
    onTimerClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 48.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onShuffleClick,
            modifier = Modifier
                .size(48.dp)
                .background(
                    if (isShuffleEnabled) Color(0xFF6200EE).copy(alpha = 0.1f) else Color.Transparent,
                    CircleShape
                )
        ) {
            Icon(
                imageVector = Icons.Default.Shuffle,
                contentDescription = "Shuffle",
                tint = if (isShuffleEnabled) Color(0xFF6200EE) else Color(0xFF6C757D),
                modifier = Modifier.size(32.dp)
            )
        }
        IconButton(
            onClick = onRepeatClick,
            modifier = Modifier
                .size(48.dp)
                .background(
                    if (repeatMode != MusicPlayerViewModel.RepeatMode.OFF) Color(0xFF6200EE).copy(alpha = 0.1f) else Color.Transparent,
                    CircleShape
                )
        ) {
            val (icon, tint) = when (repeatMode) {
                MusicPlayerViewModel.RepeatMode.OFF -> Icons.Default.Repeat to Color(0xFF6C757D)
                MusicPlayerViewModel.RepeatMode.ALL -> Icons.Default.Repeat to Color(0xFF6200EE)
                MusicPlayerViewModel.RepeatMode.ONE -> Icons.Default.RepeatOne to Color(0xFF6200EE)
            }
            Icon(
                imageVector = icon,
                contentDescription = "Repeat",
                tint = tint,
                modifier = Modifier.size(32.dp)
            )
        }
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(
                    if (timerRemaining != null) Color(0xFF6200EE).copy(alpha = 0.1f) else Color.Transparent,
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            IconButton(onClick = onTimerClick) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = "Timer",
                    tint = if (timerRemaining != null) Color(0xFF6200EE) else Color(0xFF6C757D),
                    modifier = Modifier.size(32.dp)
                )
            }
            if (timerRemaining != null) {
                Text(
                    text = formatTimerRemaining(timerRemaining),
                    color = Color(0xFF6200EE),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = (-8).dp)
                        .background(
                            Color.White,
                            RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                        .shadow(2.dp, RoundedCornerShape(6.dp))) } } } }
@Composable
private fun SleepTimerCard(
    onTimerSelected: (Int) -> Unit,
    onCancelTimer: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.95f)),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Sleep Timer (mins)",
                color = Color(0xFF212529),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally)            ) {
                TimerOptionButton(minutes = 10, onClick = { onTimerSelected(10) })
                TimerOptionButton(minutes = 15, onClick = { onTimerSelected(15) })
                TimerOptionButton(minutes = 20, onClick = { onTimerSelected(20) })
                TimerOptionButton(minutes = 30, onClick = { onTimerSelected(30) })
            }

            TextButton(
                onClick = onCancelTimer,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Text(
                    text = "Cancel Timer",
                    color = Color(0xFF424242),
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center) } } } }
@Composable
private fun TimerOptionButton(
    minutes: Int,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFF6200EE),
            contentColor = Color.White
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .width(80.dp)
            .height(40.dp)
    ) {
        Text(
            text = "$minutes min",
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium) } }



private fun formatTime(timeMs: Int): String {
    if (timeMs <= 0) return "0:00"
    val totalSeconds = timeMs / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format("%d:%02d", minutes, seconds)
}

private fun formatTimerRemaining(timeMs: Long): String {
    if (timeMs <= 0) return "0:00"
    val totalSeconds = timeMs / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format("%d:%02d", minutes, seconds)
}

@Composable
fun MiniPlayer(
    currentSong: Song?,
    isPlaying: Boolean,
    onPlayPauseClick: () -> Unit,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
    onPlayerClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val performHapticFeedback = remember {
        {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    vibratorManager?.defaultVibrator?.vibrate(
                        VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
                } else {
                    @Suppress("DEPRECATION")
                    val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        vibrator?.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
                    } else {
                        @Suppress("DEPRECATION")
                        vibrator?.vibrate(50)
                    }
                }
            } catch (_: Exception) { } } }
    currentSong ?: return
    Card(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .clickable {
                performHapticFeedback()
                onPlayerClick()
            },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = currentSong.thumbnailUrl,
                contentDescription = "Thumbnail of ${currentSong.title} by ${currentSong.artist}",
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Crop,
                placeholder = painterResource(R.drawable.music),
                error = painterResource(R.drawable.music)
            )
            Spacer(modifier = Modifier.width(8.dp))
            SongInfoColumn(
                song = currentSong,
                modifier = Modifier.weight(1f)
            )
            ControlButtonsRow(
                isPlaying = isPlaying,
                onPreviousClick = {
                    performHapticFeedback()
                    onPreviousClick()
                },
                onPlayPauseClick = {
                    performHapticFeedback()
                    onPlayPauseClick()
                },
                onNextClick = {
                    performHapticFeedback()
                    onNextClick() }) } } }
@Composable
private fun SongInfoColumn(
    song: Song,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = song.title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = song.artist,
            style = MaterialTheme.typography.bodySmall.copy(
                color = MaterialTheme.colorScheme.secondary
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis) } }
@Composable
private fun ControlButtonsRow(
    isPlaying: Boolean,
    onPreviousClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onNextClick: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPreviousClick) {
            Icon(
                imageVector = Icons.Default.SkipPrevious,
                contentDescription = "Previous",
                tint = MaterialTheme.colorScheme.primary) }
        IconButton(onClick = onPlayPauseClick) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = MaterialTheme.colorScheme.primary) }
        IconButton(onClick = onNextClick) {
            Icon(
                imageVector = Icons.Default.SkipNext,
                contentDescription = "Next",
                tint = MaterialTheme.colorScheme.primary) } } }
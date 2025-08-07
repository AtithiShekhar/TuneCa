package com.audioplayer.tunecamusicdownloader
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.audioplayer.tunecamusicdownloader.data.model.Playlist
import com.audioplayer.tunecamusicdownloader.ui.theme.Purple
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
@Composable
fun PlaylistThumbnail(
    playlistId: String,
    fallbackColor: Color,
    modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val musicRepository = remember { MusicRepository.getInstance(context) }
    var lastSongThumbnail by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var imageLoadFailed by remember { mutableStateOf(false) }
    LaunchedEffect(playlistId) {
        try {
            val result = musicRepository.getSongsInPlaylist(playlistId)
            result.onSuccess { songs ->
                lastSongThumbnail = songs.lastOrNull()?.thumbnailUrl?.takeIf { it.isNotBlank() }
                isLoading = false
            }.onFailure {
                isLoading = false }
        } catch (e: Exception) {
            isLoading = false } }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(fallbackColor),
        contentAlignment = Alignment.Center) {
        when {
            isLoading -> {
                Text("♪", fontSize = 24.sp, color = Purple)
            }
            !lastSongThumbnail.isNullOrBlank() && !imageLoadFailed -> {
                AsyncImage(
                    model = lastSongThumbnail,
                    contentDescription = "Playlist thumbnail",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    onError = { imageLoadFailed = true }) }
            else -> {
                Text("♪", fontSize = 24.sp, color = Purple) } } } }
@Composable
fun PlaylistItem(
    playlist: Playlist,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onRename: () -> Unit
) {
    var showDropdownMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlaylistThumbnail(
            playlistId = playlist.id,
            fallbackColor = when (playlist.id.hashCode() % 6) {
                0 -> Purple.copy(alpha = 0.3f)
                1 -> Color.Red.copy(alpha = 0.3f)
                2 -> Color.Blue.copy(alpha = 0.3f)
                3 -> Color.Green.copy(alpha = 0.3f)
                4 -> Color.Yellow.copy(alpha = 0.3f)
                else -> Color.Cyan.copy(alpha = 0.3f)
            },
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = Color.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${playlist.songCount} songs",
                fontSize = 14.sp,
                color = Color.Gray,
                modifier = Modifier.padding(top = 2.dp)) }
        Box {
            IconButton(
                onClick = { showDropdownMenu = true },
                modifier = Modifier.size(24.dp)) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "More options",
                    tint = Color.Gray) }
            DropdownMenu(
                expanded = showDropdownMenu,
                onDismissRequest = { showDropdownMenu = false },
                modifier = Modifier.background(Color.White)) {
                DropdownMenuItem(
                    text = { Text("Rename", color = Color.Black) },
                    onClick = {
                        showDropdownMenu = false
                        onRename() })
                DropdownMenuItem(
                    text = { Text("Delete playlist", color = Color.Red) },
                    onClick = {
                        showDropdownMenu = false
                        onDelete() }) } } } }
@Composable
fun LibraryScreen(
    navController: NavController,
    musicPlayerViewModel: MusicPlayerViewModel
) {
    val context = LocalContext.current
    val musicRepository = remember { MusicRepository.getInstance(context) }
    val coroutineScope = rememberCoroutineScope()
    val currentSong by musicPlayerViewModel.currentSong.collectAsState()
    val isPlaying by musicPlayerViewModel.isPlaying.collectAsState()
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var playlists by remember { mutableStateOf<List<Playlist>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var playlistToDelete by remember { mutableStateOf<Playlist?>(null) }
    var playlistToRename by remember { mutableStateOf<Playlist?>(null) }

    LaunchedEffect(Unit) {
        coroutineScope.launch(Dispatchers.IO) {
            try {
                withContext(Dispatchers.Main) {
                    isLoading = true
                    errorMessage = null }
                val result = musicRepository.getUserPlaylists()
                withContext(Dispatchers.Main) {
                    result.onSuccess { userPlaylists ->
                        playlists = userPlaylists
                        Log.d("LibraryScreen", "Successfully loaded ${userPlaylists.size} playlists")
                    }.onFailure { error ->
                        Log.e("LibraryScreen", "Error loading playlists: ${error.message}")
                        errorMessage = "Failed to load playlists: ${error.message}" } }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Log.e("LibraryScreen", "Exception loading playlists: ${e.message}")
                    errorMessage = "Error: ${e.message}" }
            } finally {
                withContext(Dispatchers.Main) {
                    isLoading = false } } } }
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
                .padding(bottom = if (currentSong != null) 72.dp else 0.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.Center) {
                Text(
                    text = "Playlists",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.Black) }
            when {
                isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Purple) } }
                errorMessage != null -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center) {
                        Text(
                            text = errorMessage!!,
                            color = Color.Red,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(16.dp))
                        Button(
                            onClick = {
                                coroutineScope.launch {
                                    isLoading = true
                                    errorMessage = null
                                    val result = musicRepository.getUserPlaylists()
                                    result.onSuccess { userPlaylists ->
                                        playlists = userPlaylists
                                    }.onFailure { error ->
                                        errorMessage = "Failed to load playlists: ${error.message}"
                                    }
                                    isLoading = false } },
                            colors = ButtonDefaults.buttonColors(containerColor = Purple),
                            shape = RoundedCornerShape(12.dp)) {
                            Text("Retry", color = Color.White) } } }
                else -> {
                    LazyColumn {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showCreatePlaylistDialog = true }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(Purple),
                                    contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Create Playlist",
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)) }
                                Spacer(modifier = Modifier.width(16.dp))
                                Text(
                                    text = "Create Playlist",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.Black) } }
                        if (playlists.isNotEmpty()) {
                            items(playlists) { playlist ->
                                PlaylistItem(
                                    playlist = playlist,
                                    onClick = {
                                        navController.navigate("playlist_details/${playlist.id}") },
                                    onDelete = {
                                        playlistToDelete = playlist
                                        showDeleteDialog = true },
                                    onRename = {
                                        playlistToRename = playlist
                                        showRenameDialog = true }) }
                        } else {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(32.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally) {


                                    val composition by rememberLottieComposition(
                                        LottieCompositionSpec.RawRes(R.raw.playlist))
                                    LottieAnimation(
                                        composition = composition,
                                        iterations = LottieConstants.IterateForever,
                                        modifier = Modifier.size(300.dp)
                                    )


                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        text = "No playlists yet",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.Black)
                                    Text(
                                        text = "Create your first playlist to organize your favorite songs",
                                        color = Color.Gray,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(top = 8.dp)) } } } } } } }





        if (currentSong != null) {
            MiniPlayer(
                currentSong = currentSong,
                isPlaying = isPlaying,
                onPlayPauseClick = { musicPlayerViewModel.togglePlayPause() },
                onPreviousClick = { musicPlayerViewModel.playPrevious() },
                onNextClick = { musicPlayerViewModel.playNext() },
                onPlayerClick = {
                    navController.navigate("music_player") },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 8.dp)) } }
    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylistDialog = false },
            onCreate = { name, description ->
                coroutineScope.launch {
                    try {
                        val result = musicRepository.createPlaylist(name, description, true)
                        result.onSuccess { newPlaylist ->
                            playlists = playlists + newPlaylist
                            showCreatePlaylistDialog = false
                            Toast.makeText(context, "Playlist created successfully!", Toast.LENGTH_SHORT).show()
                        }.onFailure { error ->
                            Log.e("LibraryScreen", "Error creating playlist: ${error.message}")
                            Toast.makeText(context, "Failed to create playlist: ${error.message}", Toast.LENGTH_SHORT).show() }
                    } catch (e: Exception) {
                        Log.e("LibraryScreen", "Exception creating playlist: ${e.message}")
                        Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show() } } }) }
    if (showRenameDialog && playlistToRename != null) {
        RenamePlaylistDialog(
            playlist = playlistToRename!!,
            onDismiss = {
                showRenameDialog = false
                playlistToRename = null
            },
            onRename = { newName ->
                coroutineScope.launch {
                    try {
                        playlists = playlists.map { playlist ->
                            if (playlist.id == playlistToRename!!.id) {
                                playlist.copy(name = newName)
                            } else {
                                playlist } }
                        Toast.makeText(context, "Playlist renamed successfully!", Toast.LENGTH_SHORT).show()
                        showRenameDialog = false
                        playlistToRename = null
                    } catch (e: Exception) {
                        Toast.makeText(context, "Error renaming playlist: ${e.message}", Toast.LENGTH_SHORT).show() } } }) }
    if (showDeleteDialog && playlistToDelete != null) {
        AlertDialog(
            onDismissRequest = {
                showDeleteDialog = false
                playlistToDelete = null },
            title = {
                Text(
                    text = "Delete Playlist",
                    fontWeight = FontWeight.Bold,
                    color = Color.Black) },
            text = {
                Text(
                    text = "Are you sure you want to delete \"${playlistToDelete!!.name}\"? This action cannot be undone.",
                    color = Color.Black) },
            confirmButton = {
                TextButton(
                    onClick = {
                        coroutineScope.launch {
                            try {
                                val result = musicRepository.deletePlaylist(playlistToDelete!!.id)
                                result.onSuccess {
                                    playlists = playlists.filter { it.id != playlistToDelete!!.id }
                                    Toast.makeText(context, "Playlist deleted successfully!", Toast.LENGTH_SHORT).show()
                                }.onFailure { error ->
                                    Toast.makeText(context, "Failed to delete playlist: ${error.message}", Toast.LENGTH_SHORT).show() }
                            } catch (e: Exception) {
                                Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show() }
                            showDeleteDialog = false
                            playlistToDelete = null } }) {
                    Text("Delete", color = Color.Red, fontWeight = FontWeight.Bold) } },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        playlistToDelete = null }) {
                    Text("Cancel", color = Purple) } },
            containerColor = Color.White,
            shape = RoundedCornerShape(16.dp)) } }
@Composable
fun CreatePlaylistDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String) -> Unit
) {
    var playlistName by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var isCreating by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = { onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { onDismiss() } // Added clickable for background dismissal
        ) {
            Spacer(modifier = Modifier.weight(1f)) // Pushes content to bottom
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Color.White,
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                    )
                    .padding(24.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .background(Color.LightGray, RoundedCornerShape(2.dp))
                        .align(Alignment.CenterHorizontally)
                )
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "Name Your Playlist",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.Black,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                Spacer(modifier = Modifier.height(32.dp))
                Text(
                    text = "Title",
                    fontSize = 14.sp,
                    color = Color.Black,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                OutlinedTextField(
                    value = playlistName,
                    onValueChange = { playlistName = it },
                    placeholder = { Text("Enter Title", color = Color.Gray) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isCreating,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Purple,
                        unfocusedBorderColor = Color(0xFFE0E0E0),
                        cursorColor = Purple,
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black
                    ),
                    shape = RoundedCornerShape(8.dp),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "Description",
                    fontSize = 14.sp,
                    color = Color.Black,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    placeholder = { Text("Enter Short Description", color = Color.Gray) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isCreating,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Purple,
                        unfocusedBorderColor = Color(0xFFE0E0E0),
                        cursorColor = Purple,
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black
                    ),
                    shape = RoundedCornerShape(8.dp),
                    maxLines = 3,
                    minLines = 2
                )
                Spacer(modifier = Modifier.height(40.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    TextButton(
                        onClick = { onDismiss() },
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = 16.dp),
                        enabled = !isCreating
                    ) {
                        Text(
                            "Cancel",
                            color = Purple,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Button(
                        onClick = {
                            if (playlistName.isNotBlank() && !isCreating) {
                                isCreating = true
                                onCreate(playlistName.trim(), description.trim())
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = 16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (playlistName.isNotBlank()) Purple else Purple.copy(alpha = 0.6f),
                            disabledContainerColor = Purple.copy(alpha = 0.3f)
                        ),
                        shape = RoundedCornerShape(25.dp),
                        enabled = !isCreating,
                        contentPadding = PaddingValues(vertical = 12.dp)
                    ) {
                        if (isCreating) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Creating...", color = Color.White, fontSize = 16.sp)
                            }
                        } else {
                            Text(
                                "Create",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium) } } }
                Spacer(modifier = Modifier.height(16.dp)) } } } }
@Composable
fun RenamePlaylistDialog(
    playlist: Playlist,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit
) {
    var newName by remember { mutableStateOf(playlist.name) }
    var isRenaming by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = { onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { onDismiss() }
        ) {
            Spacer(modifier = Modifier.weight(1f))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Color.White,
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                    )
                    .padding(24.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .background(Color.LightGray, RoundedCornerShape(2.dp))
                        .align(Alignment.CenterHorizontally)
                )
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "Rename Playlist",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.Black,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                Spacer(modifier = Modifier.height(32.dp))
                Text(
                    text = "Playlist Name",
                    fontSize = 14.sp,
                    color = Color.Black,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isRenaming,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Purple,
                        unfocusedBorderColor = Color(0xFFE0E0E0),
                        cursorColor = Purple,
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black
                    ),
                    shape = RoundedCornerShape(8.dp),
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(40.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    TextButton(
                        onClick = { onDismiss() },
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = 16.dp),
                        enabled = !isRenaming
                    ) {
                        Text(
                            "Cancel",
                            color = Purple,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Button(
                        onClick = {
                            if (newName.isNotBlank() && !isRenaming) {
                                isRenaming = true
                                onRename(newName.trim())
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = 16.dp),
                        colors = ButtonDefaults.buttonColors(Purple),
                        shape = RoundedCornerShape(25.dp),
                        enabled = newName.isNotBlank() && !isRenaming,
                        contentPadding = PaddingValues(vertical = 12.dp)
                    ) {
                        if (isRenaming) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Renaming...", color = Color.White, fontSize = 16.sp)
                            }
                        } else {
                            Text(
                                "Rename",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
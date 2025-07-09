package com.datawaves.musicapp
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.navigation.NavController
import com.datawaves.musicapp.data.model.Playlist
import com.datawaves.musicapp.ui.theme.DarkGray
import com.datawaves.musicapp.ui.theme.MediumGray
import com.datawaves.musicapp.ui.theme.Purple
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


@Composable
fun PlaylistItem(playlist: Playlist, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    when (playlist.id.hashCode() % 6) {
                        0 -> Purple.copy(alpha = 0.3f)
                        1 -> Color.Red.copy(alpha = 0.3f)
                        2 -> Color.Blue.copy(alpha = 0.3f)
                        3 -> Color.Green.copy(alpha = 0.3f)
                        4 -> Color.Yellow.copy(alpha = 0.3f)
                        else -> Color.Cyan.copy(alpha = 0.3f)
                    }),
            contentAlignment = Alignment.Center
        ) {
            Text("♪", fontSize = 18.sp, color = Purple) }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = DarkGray,
                maxLines = 1
            )
            Text(
                text = "${playlist.songCount} songs",
                fontSize = 12.sp,
                color = MediumGray
            ) }
        IconButton(onClick = { }) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "More",
                tint = MediumGray,
                modifier = Modifier.size(20.dp)
            ) } } }
@Composable
fun LibraryScreen(
    navController: NavController,
    musicPlayerViewModel: MusicPlayerViewModel
) {
    val context = LocalContext.current
    val musicRepository = remember { MusicRepository.getInstance(context) } // Changed this line
    val coroutineScope = rememberCoroutineScope()
    val currentSong by musicPlayerViewModel.currentSong.collectAsState()
    val isPlaying by musicPlayerViewModel.isPlaying.collectAsState()
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var playlists by remember { mutableStateOf<List<Playlist>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        coroutineScope.launch(Dispatchers.IO) {
            try {
                withContext(Dispatchers.Main) {
                    isLoading = true
                    errorMessage = null
                }
                val result = musicRepository.getUserPlaylists()
                withContext(Dispatchers.Main) {
                    result.onSuccess { userPlaylists ->
                        playlists = userPlaylists
                        Log.d("LibraryScreen", "Successfully loaded ${userPlaylists.size} playlists")
                    }.onFailure { error ->
                        Log.e("LibraryScreen", "Error loading playlists: ${error.message}")
                        errorMessage = "Failed to load playlists: ${error.message}"
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Log.e("LibraryScreen", "Exception loading playlists: ${e.message}")
                    errorMessage = "Error: ${e.message}"
                }
            } finally {
                withContext(Dispatchers.Main) {
                    isLoading = false
                }
    }
}}
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
                .padding(16.dp)
                .padding(bottom = if (currentSong != null) 72.dp else 0.dp) // For MiniPlayer
        ) {
            Text(
            text = "Playlists",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = DarkGray,
            modifier = Modifier.fillMaxWidth().padding(4.dp) ,
        )
            Spacer(modifier = Modifier.height(16.dp))
            when {
                isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Purple)
                    } }
                        errorMessage != null -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = errorMessage!!,
                            color = Color.Red,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(16.dp)
                        )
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
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Retry", color = Color.White) } } }
                else -> {
                    LazyColumn {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .background(Purple),
                                    contentAlignment = Alignment.Center
                                ) {
                                    IconButton(
                                        onClick = { showCreatePlaylistDialog = true }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Create Playlist",
                                            tint = Color.White
                                        ) } }
                                Spacer(modifier = Modifier.width(12.dp))
                                TextButton(onClick = { showCreatePlaylistDialog = true }) {
                                    Text(
                                        text = "Create Playlist",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = DarkGray
                                    ) } }
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                        if (playlists.isNotEmpty()) {items(playlists) { playlist ->
                            PlaylistItem(
                                playlist = playlist,
                                onClick = {
                                    navController.navigate("playlist_details/${playlist.id}")
                                }
                            )
                            Spacer(modifier = Modifier.height(12.dp)) }
                        } else {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(32.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MusicNote,
                                        contentDescription = null,
                                        modifier = Modifier.size(48.dp),
                                        tint = MediumGray
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        text = "No playlists yet",
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = DarkGray
                                    )
                                    Text(
                                        text = "Create your first playlist to organize your favorite songs",
                                        color = MediumGray,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(top = 8.dp)
                                    ) } } } } } } }
        if (currentSong != null) {
            MiniPlayer(
                currentSong = currentSong,
                isPlaying = isPlaying,
                onPlayPauseClick = { musicPlayerViewModel.togglePlayPause() },
                onPreviousClick = { musicPlayerViewModel.playPrevious() },
                onNextClick = { musicPlayerViewModel.playNext() },
                onPlayerClick ={
                    navController.navigate("music_player")
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )



        } }
    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylistDialog = false },
            onCreate = { name, description, isPublic ->
                coroutineScope.launch {
                    try {
                        val result = musicRepository.createPlaylist(name, description, isPublic)
                        result.onSuccess { newPlaylist ->
                            playlists = playlists + newPlaylist
                            showCreatePlaylistDialog = false
                            Toast.makeText(context, "Playlist created successfully!", Toast.LENGTH_SHORT).show()
                        }.onFailure { error ->
                            Log.e("LibraryScreen", "Error creating playlist: ${error.message}")
                            Toast.makeText(context, "Failed to create playlist: ${error.message}", Toast.LENGTH_SHORT).show()
                        }
                    } catch (e: Exception) {
                        Log.e("LibraryScreen", "Exception creating playlist: ${e.message}")
                        Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                    } } }) } }
@Composable
fun CreatePlaylistDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, Boolean) -> Unit
) {
    var playlistName by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var isPublic by remember { mutableStateOf(true) }
    var isCreating by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = { if (!isCreating) onDismiss() }) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = "Create Playlist",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = DarkGray
                )
                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = playlistName,
                    onValueChange = { playlistName = it },
                    label = { Text("Playlist Name") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isCreating,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Purple,
                        focusedLabelColor = Purple
                    ),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (Optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isCreating,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Purple,
                        focusedLabelColor = Purple
                    ),
                    shape = RoundedCornerShape(12.dp),
                    maxLines = 3
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Visibility",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = DarkGray
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = isPublic,
                        onClick = { if (!isCreating) isPublic = true },
                        colors = RadioButtonDefaults.colors(selectedColor = Purple),
                        enabled = !isCreating
                    )
                    Text("Public", color = if (isCreating) MediumGray else DarkGray)
                    Spacer(modifier = Modifier.width(16.dp))
                    RadioButton(
                        selected = !isPublic,
                        onClick = { if (!isCreating) isPublic = false },
                        colors = RadioButtonDefaults.colors(selectedColor = Purple),
                        enabled = !isCreating
                    )
                    Text("Private", color = if (isCreating) MediumGray else DarkGray)
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        enabled = !isCreating,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Purple),
                        border = BorderStroke(1.dp, Purple),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            if (playlistName.isNotBlank() && !isCreating) {
                                isCreating = true
                                onCreate(playlistName.trim(), description.trim(), isPublic)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Purple),
                        shape = RoundedCornerShape(12.dp),
                        enabled = playlistName.isNotBlank() && !isCreating
                    ) {
                        if (isCreating) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Creating...", color = Color.White)
                            }
                        } else {
                            Text("Create", color = Color.White)
                        } } } } } } }
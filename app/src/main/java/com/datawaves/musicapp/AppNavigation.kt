package com.datawaves.musicapp

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.tasks.await

private val auth = FirebaseAuth.getInstance()
private val database = FirebaseDatabase.getInstance().reference

@Composable
fun AppNavigation(musicPlayerViewModel: MusicPlayerViewModel) {
    val navController = rememberNavController()
    var startDestination by remember { mutableStateOf("splash") }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        startDestination = try {
            determineStartDestination()
        } catch (e: Exception) {
            "language_selection"
        }
        isLoading = false
    }

    if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    NavHost(navController = navController, startDestination = startDestination) {
        composable("splash") {
            SplashScreen()
        }
        composable("complete_profile") {
            CompleteProfileScreen(navController)
        }
        composable("language_selection") {
            LanguageSelectionScreen { selectedLanguages ->
                handleLanguageSelection(selectedLanguages, navController)
            }
        }
        composable("main") {
            MainScreen(
                navController = navController,
                viewModel = musicPlayerViewModel,
                onSongClick = { song, playlist ->
                    musicPlayerViewModel.playSong(song, playlist)
                    navController.navigate("music_player")
                }
            )
        }
        composable("profile") {
            ProfileScreen(
                navController = navController,
                musicPlayerViewModel = musicPlayerViewModel
            )
        }
        composable("music_player") {
            val currentSong by musicPlayerViewModel.currentSong.collectAsState()
            val playlist by musicPlayerViewModel.playlist.collectAsState()

            currentSong?.let {
                MusicPlayerScreen(
                    song = it,
                    playlist = playlist,
                    viewModel = musicPlayerViewModel,
                    onBackClick = {
                        navController.popBackStack()
                    }
                )
            } ?: Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("No song selected", color = Color.Gray)
            }
        }
        composable("download") {
            DownloadScreen(navController, musicPlayerViewModel)
        }
        composable("playlist_details/{playlistId}") { backStackEntry ->
            val playlistId = backStackEntry.arguments?.getString("playlistId") ?: ""
            PlaylistDetailScreen(
                playlistId = playlistId,
                musicPlayerViewModel = musicPlayerViewModel,
                navController = navController
            )
        }
    }
}

private suspend fun determineStartDestination(): String {
    val user = auth.currentUser ?: return "complete_profile"
    return try {
        val snapshot = database.child("users").child(user.uid).get().await()
        val configured = snapshot.child("languagesConfigured").getValue(Boolean::class.java) ?: false
        if (configured) "main" else "language_selection"
    } catch (e: Exception) {
        "language_selection"
    }
}

private fun handleLanguageSelection(
    selectedLanguages: List<String>,
    navController: NavController
) {
    val user = auth.currentUser ?: return
    val updates = mapOf(
        "preferredLanguages" to selectedLanguages,
        "languagesConfigured" to true
    )
    database.child("users").child(user.uid).updateChildren(updates).addOnCompleteListener { task ->
        if (task.isSuccessful) {
            navController.navigate("main") {
                popUpTo("language_selection") { inclusive = true }
            }
        }
    }
}
package com.datawaves.musicapp

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavController
import com.datawaves.musicapp.data.model.Song
import com.datawaves.musicapp.ui.theme.DarkGray
import com.datawaves.musicapp.ui.theme.MediumGray
import com.datawaves.musicapp.ui.theme.Purple

@Composable
fun MainScreen(
    navController: NavController,
    onSongClick: (Song, List<Song>) -> Unit,
    viewModel: MusicPlayerViewModel
) {
    var selectedTab by remember { mutableStateOf(0) }

    val tabs = listOf(
        TabItem("Home", Icons.Default.Home),
        TabItem("Discover", Icons.Default.Search),
        TabItem("Download", Icons.Default.FileDownload),
        TabItem("Library", Icons.Default.ThumbUp)
    )

    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = Color.White, contentColor = DarkGray) {
                tabs.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        icon = { Icon(imageVector = tab.icon, contentDescription = tab.title) },
                        label = { Text(tab.title) },
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Purple,
                            selectedTextColor = Purple,
                            unselectedIconColor = MediumGray,
                            unselectedTextColor = MediumGray,
                            indicatorColor = Purple.copy(alpha = 0.1f)
                        )
                    )
                }
            }
        }
    ) { paddingValues ->
        Box(modifier = Modifier.padding(paddingValues)) {
            when (selectedTab) {
                0 -> HomeScreen(
                    navController = navController,
                    musicPlayerViewModel = viewModel,
                    onSongClick = onSongClick,
                    onMiniPlayerClick = { navController.navigate("music_player") }
                )
                1 -> DiscoverScreen(
                    musicPlayerViewModel = viewModel,
                    onSongClick = onSongClick,
                    onMiniPlayerClick = { navController.navigate("music_player") }
                )
                2 -> DownloadScreen(
                    navController = navController,
                    musicPlayerViewModel = viewModel
                )
                3 -> LibraryScreen(
                    navController = navController,
                    musicPlayerViewModel = viewModel
                )

            }
        }
    }
}


data class TabItem(
    val title: String,
    val icon: ImageVector
)
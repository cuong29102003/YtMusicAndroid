package com.ytmusic.ui.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ytmusic.core.model.MusicItem
import com.ytmusic.data.repository.YtMusicRepository
import com.ytmusic.player.MediaControllerImpl
import com.ytmusic.ui.account.AccountScreen
import com.ytmusic.ui.album.AlbumDetailScreen
import com.ytmusic.ui.artist.ArtistDetailScreen
import com.ytmusic.ui.downloads.DownloadsScreen
import com.ytmusic.ui.explore.ExploreScreen
import com.ytmusic.ui.home.HomeScreen
import com.ytmusic.ui.library.LibraryScreen
import com.ytmusic.ui.playlist.PlaylistDetailScreen
import com.ytmusic.ui.player.PlayerScreen
import com.ytmusic.ui.search.SearchScreen
import com.ytmusic.ui.settings.SettingsScreen

@Composable
fun MainNavHost(mediaController: MediaControllerImpl, repository: YtMusicRepository) {
    val navController = rememberNavController()
    NavHost(navController, startDestination = "home") {
        composable("home") {
            HomeScreen(
                repository = repository,
                mediaController = mediaController,
                onNavigateToPlayer = { song, queue, index ->
                    mediaController.playQueue(queue, index)
                    navController.navigate("player")
                }
            )
        }
        composable("search") {
            SearchScreen(
                repository = repository,
                mediaController = mediaController
            )
        }
        composable("library") {
            LibraryScreen(
                repository = repository,
                mediaController = mediaController
            )
        }
        composable("explore") {
            ExploreScreen(
                repository = repository,
                mediaController = mediaController
            )
        }
        composable("downloads") {
            DownloadsScreen(mediaController = mediaController)
        }
        composable("settings") {
            SettingsScreen(
                mediaController = mediaController,
                equalizerManager = hiltViewModel(),
                sponsorBlockManager = hiltViewModel(),
                castManager = hiltViewModel(),
                airPlayManager = hiltViewModel(),
                karaokeManager = hiltViewModel(),
                recognizeManager = hiltViewModel()
            )
        }
        composable("account") {
            AccountScreen(
                repository = repository,
                mediaController = mediaController
            )
        }
        composable(
            route = "artist/{artistId}",
            arguments = listOf(androidx.navigation.navArgument("artistId") { type = androidx.navigation.NavType.StringType })
        ) { backStackEntry ->
            val artistId = backStackEntry.getString() ?: ""
            ArtistDetailScreen(
                repository = repository,
                mediaController = mediaController,
                artistId = artistId
            )
        }
        composable(
            route = "album/{browseId}",
            arguments = listOf(androidx.navigation.navArgument("browseId") { type = androidx.navigation.NavType.StringType })
        ) { backStackEntry ->
            val browseId = backStackEntry.getString() ?: ""
            AlbumDetailScreen(
                repository = repository,
                mediaController = mediaController,
                browseId = browseId
            )
        }
        composable(
            route = "playlist/{playlistId}",
            arguments = listOf(androidx.navigation.navArgument("playlistId") { type = androidx.navigation.NavType.StringType })
        ) { backStackEntry ->
            val playlistId = backStackEntry.getString() ?: ""
            PlaylistDetailScreen(
                repository = repository,
                mediaController = mediaController,
                playlistId = playlistId
            )
        }
        composable("player") {
            PlayerScreen(
                mediaController = mediaController,
                onDismiss = { navController.popBackStack() }
            )
        }
    }
}
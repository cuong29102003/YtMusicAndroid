package com.ytmusic.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ytmusic.core.model.HomeSection
import com.ytmusic.core.model.MusicItem
import com.ytmusic.data.repository.HomeResult
import com.ytmusic.data.repository.YtMusicRepository
import com.ytmusic.player.MediaControllerImpl
import com.ytmusic.ui.player.PlayerScreen
import com.ytmusic.ui.settings.SettingsScreen
import com.ytmusic.ui.theme.Theme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@AndroidEntryPoint
class HomeScreen(
    private val repository: YtMusicRepository,
    private val mediaController: MediaControllerImpl,
    onNavigateToPlayer: (MusicItem.Song, List<MusicItem.Song>, Int) -> Unit
) {
    @Composable
    fun HomeContent() {
        val homeSections by remember { mutableStateOf<List<HomeSection>>(emptyList()) }
        val isLoading by remember { mutableStateOf(true) }
        val error by remember { mutableStateOf<String?>(null) }

        // Load home data
        androidx.compose.runtime.LaunchedEffect(Unit) {
            isLoading = true
            val result = repository.getHome()
            when (result) {
                is HomeResult.Success -> {
                    homeSections = result.sections
                    isLoading = false
                }
                is HomeResult.Failure -> {
                    error = result.error
                    isLoading = false
                }
            }
        }

        Column(
            modifier = androidx.compose.ui.Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Top
        ) {
            TopAppBar(
                title = { Text("YouTube Music", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface) },
                modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                actions = {
                    IconButton(onClick = { /* navigate to search */ }) {
                        Icon(androidx.compose.material.icons.Icons.Default.Search, contentDescription = "Search", tint = MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton(onClick = { /* navigate to library */ }) {
                        Icon(androidx.compose.material.icons.Icons.Default.LibraryMusic, contentDescription = "Library", tint = MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton(onClick = {
                        val navController = androidx.navigation.compose.rememberNavController()
                        navController.navigate("settings")
                    }) {
                        Icon(androidx.compose.material.icons.Icons.Default.Settings, contentDescription = "Settings", tint = MaterialTheme.colorScheme.onSurface)
                    }
                }
            )

            if (isLoading) {
                Box(
                    modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    androidx.compose.material3.CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else if (error != null) {
                Box(
                    modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    Text("Error: $error", color = MaterialTheme.colorScheme.error)
                }
            } else {
                LazyColumn(
                    modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    items(homeSections) { section ->
                        HomeSectionItem(section = section, onItemClick = onNavigateToPlayer)
                    }
                }
            }
        }
    }
}

@Composable
fun HomeSectionItem(
    section: HomeSection,
    onItemClick: (MusicItem.Song, List<MusicItem.Song>, Int) -> Unit
) {
    if (section.items.isEmpty()) return

    Column(
        modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Section header
        androidx.compose.foundation.layout.Row(
            modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            Text(section.title, fontSize = 20.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Text("View all", fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
        }

        // Horizontal scroll for items
        androidx.compose.foundation.lazy.LazyRow(
            modifier = androidx.compose.ui.Modifier
                .fillMaxWidth()
                .height(220.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(section.items) { item ->
                HomeItemCard(item = item, onClick = {
                    if (item is MusicItem.Song) {
                        onItemClick(item, section.items.filterIsInstance<MusicItem.Song>(), section.items.indexOf(item))
                    }
                })
            }
        }
    }
}

@Composable
fun HomeItemCard(
    item: MusicItem,
    onClick: () -> Unit
) {
    val (title, subtitle, thumbnails) = when (item) {
        is MusicItem.Song -> item.title to item.artists.joinToString(", ") { it.name } to item.thumbnails
        is MusicItem.Video -> item.title to item.author to item.thumbnails
        is MusicItem.Album -> item.title to item.artists.joinToString(", ") { it.name } to item.thumbnails
        is MusicItem.Playlist -> item.title to item.author to item.thumbnails
        is MusicItem.Artist -> item.title to "Artist" to item.thumbnails
    }

    androidx.compose.material3.Card(
        modifier = androidx.compose.ui.Modifier
            .size(160.dp, 220.dp)
            .fillMaxHeight(),
        onClick = onClick
    ) {
        Column(
            modifier = androidx.compose.ui.Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Artwork
            Box(
                modifier = androidx.compose.ui.Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            ) {
                thumbnails.firstOrNull()?.let { thumb ->
                    coil.compose.AsyncImage(
                        model = thumb.url,
                        contentDescription = "",
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = androidx.compose.ui.Modifier.fillMaxSize()
                    )
                }
            }

            // Info
            Column(
                modifier = androidx.compose.ui.Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, bottom = 8.dp)
            ) {
                Text(
                    text = title,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.TextOverflow.Ellipsis,
                    fontSize = 14.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.TextOverflow.Ellipsis,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
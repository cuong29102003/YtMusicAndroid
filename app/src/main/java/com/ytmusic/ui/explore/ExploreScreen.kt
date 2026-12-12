package com.ytmusic.ui.explore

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
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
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
import coil.compose.AsyncImage
import com.ytmusic.core.model.MusicItem
import com.ytmusic.data.repository.ExploreResult
import com.ytmusic.data.repository.MoodsGenresResult
import com.ytmusic.data.repository.YtMusicRepository
import com.ytmusic.player.MediaControllerImpl
import com.ytmusic.ui.theme.Theme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ExploreScreen(
    private val repository: YtMusicRepository,
    private val mediaController: MediaControllerImpl
) {
    @Composable
    fun ExploreContent() {
        val selectedTab by remember { mutableStateOf(ExploreTab.MOODS) }
        val exploreItems by remember { mutableStateOf<List<MusicItem>>(emptyList()) }
        val moodsGenres by remember { mutableStateOf<List<MusicItem>>(emptyList()) }
        val isLoading by remember { mutableStateOf(true) }

        androidx.compose.runtime.LaunchedEffect(selectedTab) {
            isLoading = true
            if (selectedTab == ExploreTab.MOODS) {
                val result = repository.getMoodsGenres()
                when (result) {
                    is MoodsGenresResult.Success -> {
                        moodsGenres = result.items
                        isLoading = false
                    }
                    is MoodsGenresResult.Failure -> isLoading = false
                }
            } else {
                val result = repository.getExplore(selectedTab.params)
                when (result) {
                    is ExploreResult.Success -> {
                        exploreItems = result.items
                        isLoading = false
                    }
                    is ExploreResult.Failure -> isLoading = false
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Top
        ) {
            TopAppBar(
                title = { Text("Explore", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface) },
                modifier = Modifier.fillMaxWidth(),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                actions = {
                    IconButton(onClick = {
                        val navController = androidx.navigation.compose.rememberNavController()
                        navController.navigate("settings")
                    }) {
                        Icon(androidx.compose.material.icons.Icons.Default.Settings, contentDescription = "Settings", tint = MaterialTheme.colorScheme.onSurface)
                    }
                }
            )

            androidx.compose.foundation.layout.Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .height(48.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExploreTab.values().forEach { tab ->
                    androidx.compose.material3.FilterChip(
                        selected = (selectedTab == tab),
                        onClick = { selectedTab = tab },
                        label = { Text(tab.label) },
                        colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    )
                }
            }

            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    androidx.compose.material3.CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else {
                val items = if (selectedTab == ExploreTab.MOODS) moodsGenres else exploreItems
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(items) { item ->
                        ExploreItemCard(item = item, onClick = {
                            if (item is MusicItem.Song) {
                                mediaController.playSong(item)
                            }
                        })
                    }
                }
            }
        }
    }
}

enum class ExploreTab(val label: String, val params: String?) {
    MOODS("Moods & Genres", null),
    NEW_RELEASES("New Releases", "EgWKAQIIAWoKEAMQBBAHEAUQBQ%3D%3D"),
    CHARTS("Charts", "EgWKAQIIAWoKEAMQBBAHEAUQCA%3D%3D"),
    TRENDING("Trending", "EgWKAQIIAWoKEAMQBBAHEAUQBg%3D%3D")
}

@Composable
fun ExploreItemCard(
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

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        onClick = onClick
    ) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(56.dp)
            ) {
                thumbnails.firstOrNull()?.let { thumb ->
                    AsyncImage(
                        model = thumb.url,
                        contentDescription = "",
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(title, maxLines = 1, overflow = androidx.compose.ui.text.TextOverflow.Ellipsis, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.TextOverflow.Ellipsis)
            }

            Icon(androidx.compose.material.icons.Icons.Default.ChevronRight, contentDescription = "", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
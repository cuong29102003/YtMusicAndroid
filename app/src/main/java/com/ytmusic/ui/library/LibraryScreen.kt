package com.ytmusic.ui.library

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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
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
import com.ytmusic.core.model.LibraryType
import com.ytmusic.core.model.MusicItem
import com.ytmusic.data.repository.LibraryResult
import com.ytmusic.data.repository.YtMusicRepository
import com.ytmusic.player.MediaControllerImpl
import com.ytmusic.ui.theme.Theme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@AndroidEntryPoint
class LibraryScreen(
    private val repository: YtMusicRepository,
    private val mediaController: MediaControllerImpl
) {
    @Composable
    fun LibraryContent() {
        val selectedTab by remember { mutableStateOf(LibraryType.SONGS) }
        val libraryItems by remember { mutableStateOf<List<MusicItem>>(emptyList()) }
        val isLoading by remember { mutableStateOf(true) }
        val error by remember { mutableStateOf<String?>(null) }

        // Load library data
        androidx.compose.runtime.LaunchedEffect(selectedTab) {
            isLoading = true
            error = null
            val result = repository.getLibrary(selectedTab)
            when (result) {
                is LibraryResult.Success -> {
                    libraryItems = result.items
                    isLoading = false
                }
                is LibraryResult.Failure -> {
                    error = result.error
                    isLoading = false
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Top
        ) {
            TopAppBar(
                title = { Text("Library", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface) },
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

            // Tab row
            androidx.compose.foundation.layout.Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .height(48.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LibraryType.values().forEach { type ->
                    FilterChip(
                        selected = (selectedTab == type),
                        onClick = { selectedTab = type },
                        label = { Text(type.name.capitalize()) },
                        colors = FilterChipDefaults.filterChipColors(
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
            } else if (error != null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    Text("Error: $error", color = MaterialTheme.colorScheme.error)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(libraryItems) { item ->
                        LibraryItemCard(item = item, onClick = {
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

@Composable
fun LibraryItemCard(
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

    ListItem(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        headContent = {
            thumbnails.firstOrNull()?.let { thumb ->
                AsyncImage(
                    model = thumb.url,
                    contentDescription = "",
                    modifier = Modifier.size(56.dp),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                )
            }
        },
        supportingContent = {
            Column {
                Text(title, maxLines = 1, overflow = androidx.compose.ui.text.TextOverflow.Ellipsis, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.TextOverflow.Ellipsis)
            }
        },
        trailingContent = {
            IconButton(onClick = { /* show menu */ }) {
                Icon(androidx.compose.material.icons.Icons.Default.MoreVert, contentDescription = "More")
            }
        },
        onClick = onClick
    )
}
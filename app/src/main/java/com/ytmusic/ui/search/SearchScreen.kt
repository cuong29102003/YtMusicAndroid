package com.ytmusic.ui.search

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
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import com.ytmusic.data.repository.SearchResult
import com.ytmusic.data.repository.YtMusicRepository
import com.ytmusic.player.MediaControllerImpl
import com.ytmusic.ui.theme.Theme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SearchScreen(
    private val repository: YtMusicRepository,
    private val mediaController: MediaControllerImpl
) {
    @Composable
    fun SearchContent() {
        val query by remember { mutableStateOf("") }
        val searchResults by remember { mutableStateOf<List<MusicItem>>(emptyList()) }
        val isLoading by remember { mutableStateOf(false) }
        val showResults by remember { mutableStateOf(false) }
        val recentSearches by remember { mutableStateOf<List<String>>(emptyList()) }

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Top
        ) {
            TopAppBar(
                title = {
                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("Search") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = androidx.compose.ui.text.input.KeyboardOptions(
                            imeAction = androidx.compose.ui.text.input.ImeAction.Search
                        ),
                        keyboardActions = androidx.compose.ui.text.input.KeyboardActions(
                            onSearch = { performSearch() }
                        ),
                        colors = TextFieldDefaults.textFieldColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            focusedContainerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                },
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

            if (showResults) {
                if (isLoading) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = androidx.compose.ui.Alignment.Center
                    ) {
                        androidx.compose.material3.CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                } else if (searchResults.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = androidx.compose.ui.Alignment.Center
                    ) {
                        Text("No results found", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(searchResults) { item ->
                            SearchResultItem(item = item, onClick = {
                                if (item is MusicItem.Song) {
                                    mediaController.playSong(item)
                                }
                            })
                        }
                    }
                }
            } else if (recentSearches.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Text("Recent searches", fontSize = 18.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    }
                    items(recentSearches) { recent ->
                        ListItem(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            headContent = {
                                Icon(androidx.compose.material.icons.Icons.Default.History, contentDescription = "", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            },
                            supportingContent = {
                                Text(recent, maxLines = 1, overflow = androidx.compose.ui.text.TextOverflow.Ellipsis)
                            },
                            onClick = {
                                query = recent
                                performSearch()
                            }
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Icon(androidx.compose.material.icons.Icons.Default.Search, contentDescription = "", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(64.dp))
                        Text("Search for songs, artists, albums", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp)
                    }
                }
            }
        }

        fun performSearch() {
            if (query.isNotBlank()) {
                isLoading = true
                showResults = true
                recentSearches = (query + recentSearches.filter { it != query }.take(9)).toList()

                androidx.compose.runtime.LaunchedEffect(query) {
                    val result = repository.search(query)
                    when (result) {
                        is SearchResult.Success -> {
                            searchResults = result.items
                            isLoading = false
                        }
                        is SearchResult.Failure -> {
                            searchResults = emptyList()
                            isLoading = false
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SearchResultItem(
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
        onClick = onClick
    )
}
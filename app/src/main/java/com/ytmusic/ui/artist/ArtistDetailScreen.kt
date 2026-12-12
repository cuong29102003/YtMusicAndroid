package com.ytmusic.ui.artist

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
import coil.compose.AsyncImage
import com.ytmusic.core.model.ArtistSection
import com.ytmusic.core.model.MusicItem
import com.ytmusic.data.repository.ArtistResult
import com.ytmusic.data.repository.YtMusicRepository
import com.ytmusic.player.MediaControllerImpl
import com.ytmusic.ui.theme.Theme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ArtistDetailScreen(
    private val repository: YtMusicRepository,
    private val mediaController: MediaControllerImpl,
    private val artistId: String
) {
    @Composable
    fun ArtistDetailContent() {
        val artistResult by remember { mutableStateOf<ArtistResult?>(null) }
        val isLoading by remember { mutableStateOf(true) }

        androidx.compose.runtime.LaunchedEffect(artistId) {
            isLoading = true
            val result = repository.getArtist(artistId)
            artistResult = result
            isLoading = false
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Top
        ) {
            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    androidx.compose.material3.CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else {
                artistResult?.let { result ->
                    when (result) {
                        is ArtistResult.Success -> {
                            val header = result.header
                            val sections = result.sections

                            // Header with artist image
                            header?.let { h ->
                                ArtistHeader(header = h)
                            }

                            // Sections
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(24.dp)
                            ) {
                                items(sections) { section ->
                                    if (section.items.isNotEmpty()) {
                                        ArtistSectionItem(
                                            section = section,
                                            onItemClick = { song, queue, index ->
                                                mediaController.playQueue(queue, index)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        is ArtistResult.Failure -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = androidx.compose.ui.Alignment.Center
                            ) {
                                Text("Error: ${result.error}", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ArtistHeader(header: com.ytmusic.core.model.Header) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp)
    ) {
        // Background image
        header.thumbnails.firstOrNull()?.let { thumb ->
            AsyncImage(
                model = thumb.url,
                contentDescription = "",
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Gradient overlay
        androidx.compose.ui.graphics.drawscope.drawRect(
            androidx.compose.ui.graphics.Brush.verticalGradient(
                listOf(
                    androidx.compose.ui.graphics.Color.Transparent,
                    MaterialTheme.colorScheme.background.copy(alpha = 0.9f)
                )
            )
        )

        // Artist info
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = androidx.compose.ui.Alignment.Start
        ) {
            header.title?.let { title ->
                Text(
                    text = title,
                    fontSize = 32.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            header.subtitle?.let { subtitle ->
                Text(
                    text = subtitle,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
fun ArtistSectionItem(
    section: ArtistSection,
    onItemClick: (MusicItem.Song, List<MusicItem.Song>, Int) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(section.title, fontSize = 20.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)

        val songs = section.items.filterIsInstance<MusicItem.Song>()
        if (songs.isNotEmpty()) {
            androidx.compose.foundation.lazy.LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(songs) { song ->
                    HomeItemCard(item = song, onClick = {
                        onItemClick(song, songs, songs.indexOf(song))
                    })
                }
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

    Card(
        modifier = androidx.compose.ui.Modifier
            .size(160.dp, 220.dp)
            .fillMaxHeight(),
        onClick = onClick
    ) {
        Column(
            modifier = androidx.compose.ui.Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = androidx.compose.ui.Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            ) {
                thumbnails.firstOrNull()?.let { thumb ->
                    AsyncImage(
                        model = thumb.url,
                        contentDescription = "",
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = androidx.compose.ui.Modifier.fillMaxSize()
                    )
                }
            }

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
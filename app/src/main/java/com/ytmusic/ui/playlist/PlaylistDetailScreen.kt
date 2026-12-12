package com.ytmusic.ui.playlist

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
import com.ytmusic.core.model.MusicItem
import com.ytmusic.data.repository.PlaylistResult
import com.ytmusic.data.repository.YtMusicRepository
import com.ytmusic.player.MediaControllerImpl
import com.ytmusic.ui.theme.Theme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@AndroidEntryPoint
class PlaylistDetailScreen(
    private val repository: YtMusicRepository,
    private val mediaController: MediaControllerImpl,
    private val playlistId: String
) {
    @Composable
    fun PlaylistDetailContent() {
        val playlistResult by remember { mutableStateOf<PlaylistResult?>(null) }
        val isLoading by remember { mutableStateOf(true) }

        androidx.compose.runtime.LaunchedEffect(playlistId) {
            isLoading = true
            val result = repository.getPlaylist(playlistId)
            playlistResult = result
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
                playlistResult?.let { result ->
                    when (result) {
                        is PlaylistResult.Success -> {
                            val header = result.header
                            val tracks = result.tracks

                            header?.let { h ->
                                PlaylistHeader(header = h, onPlayAll = {
                                    mediaController.playQueue(tracks, 0)
                                }, onShufflePlay = {
                                    mediaController.shuffleEnabled.value = true
                                    mediaController.playQueue(tracks.shuffled(), 0)
                                })
                            }

                            // Track list
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                items(tracks) { track ->
                                    PlaylistTrackItem(
                                        track = track,
                                        trackNumber = tracks.indexOf(track) + 1,
                                        onClick = {
                                            mediaController.playQueue(tracks, tracks.indexOf(track))
                                        },
                                        onMoreClick = { /* show menu */ }
                                    )
                                }
                            }
                        }
                        is PlaylistResult.Failure -> {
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
fun PlaylistHeader(
    header: com.ytmusic.core.model.Header,
    onPlayAll: () -> Unit,
    onShufflePlay: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(280.dp)
    ) {
        // Background image (playlist artwork)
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

        // Playlist info and actions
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
                    fontSize = 28.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            header.subtitle?.let { subtitle ->
                Text(
                    text = subtitle,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
                )
            }

            androidx.compose.foundation.layout.Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                androidx.compose.material3.FilledButton(
                    onClick = onPlayAll,
                    colors = androidx.compose.material3.ButtonDefaults.filledButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(androidx.compose.material.icons.Icons.Default.PlayArrow, contentDescription = "")
                    androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.width(8.dp))
                    Text("Play", fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                }

                androidx.compose.material3.OutlinedButton(
                    onClick = onShufflePlay,
                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onBackground,
                        outlineColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                    )
                ) {
                    Icon(androidx.compose.material.icons.Icons.Default.Shuffle, contentDescription = "")
                    androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.width(8.dp))
                    Text("Shuffle", fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
fun PlaylistTrackItem(
    track: MusicItem.Song,
    trackNumber: Int,
    onClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    val duration = track.duration.text

    androidx.compose.material3.ListItem(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .background(MaterialTheme.colorScheme.surface),
        leadingContent = {
            Column(
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
            ) {
                Text("$trackNumber", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        headContent = {
            track.thumbnails.firstOrNull()?.let { thumb ->
                AsyncImage(
                    model = thumb.url,
                    contentDescription = "",
                    modifier = Modifier.size(48.dp),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                )
            }
        },
        supportingContent = {
            Column {
                Text(track.title, maxLines = 1, overflow = androidx.compose.ui.text.TextOverflow.Ellipsis, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                Text(track.artists.joinToString(", ") { it.name }, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.TextOverflow.Ellipsis)
                if (track.album != null) {
                    Text(track.album!!.name, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f), maxLines = 1, overflow = androidx.compose.ui.text.TextOverflow.Ellipsis)
                }
            }
        },
        trailingContent = {
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Text(duration, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                IconButton(onClick = onMoreClick) {
                    Icon(androidx.compose.material.icons.Icons.Default.MoreVert, contentDescription = "More")
                }
            }
        },
        onClick = onClick
    )
}
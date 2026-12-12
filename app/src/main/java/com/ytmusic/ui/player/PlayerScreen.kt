package com.ytmusic.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.ytmusic.core.lyrics.LyricsParser
import com.ytmusic.core.model.MusicItem
import com.ytmusic.player.MediaControllerImpl
import com.ytmusic.player.PlaybackState
import com.ytmusic.player.RepeatMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun PlayerScreen(
    mediaController: MediaControllerImpl,
    onDismiss: () -> Unit
) {
    val currentSong by mediaController.currentSong.collectAsStateWithLifecycle()
    val playbackState by mediaController.playbackState.collectAsStateWithLifecycle()
    val position by mediaController.position.collectAsStateWithLifecycle()
    val duration by mediaController.duration.collectAsStateWithLifecycle()
    val queue by mediaController.queue.collectAsStateWithLifecycle()
    val queueIndex by mediaController.queueIndex.collectAsStateWithLifecycle()
    val lyrics by mediaController.lyrics.collectAsStateWithLifecycle()
    val showLyrics by remember { mutableStateOf(false) }
    val showQueue by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Drag handle
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
                .background(MaterialTheme.colorScheme.surface)
        ) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .size(40.dp, 4.dp)
                    .align(Alignment.Center)
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            )
        }

        // Album art
        currentSong?.let { song ->
            AsyncImage(
                model = song.thumbnails.firstOrNull()?.url ?: "https://via.placeholder.com/300",
                contentDescription = "Album art",
                modifier = Modifier.size(300.dp),
                contentScale = ContentScale.Fit
            )
        }

        // Track info
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            currentSong?.let { song ->
                Text(
                    text = song.title,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = androidx.compose.ui.text.TextAlign.Center,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.TextOverflow.Ellipsis
                )
                Text(
                    text = song.artists.joinToString(", ") { it.name },
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.TextOverflow.Ellipsis
                )
            }
        }

        // Progress bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Slider(
                value = if (duration > 0) position.toFloat() / duration else 0f,
                onValueChange = { mediaController.seekTo((it * duration).toLong()) },
                enabled = duration > 0,
                modifier = Modifier.fillMaxWidth()
            )
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween
            ) {
                Text(formatTime(position), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatTime(duration), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // Main controls
        androidx.compose.foundation.layout.Row(
            horizontalArrangement = Arrangement.spacedBy(32.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { mediaController.previous() }) {
                Icon(androidx.compose.material.icons.Icons.Default.SkipPrevious, contentDescription = "Previous", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(48.dp))
            }
            IconButton(onClick = { mediaController.playPause() }) {
                Icon(
                    if (playbackState is PlaybackState.PLAYING)
                        androidx.compose.material.icons.Icons.Default.Pause
                    else
                        androidx.compose.material.icons.Icons.Default.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(64.dp)
                )
            }
            IconButton(onClick = { mediaController.next() }) {
                Icon(androidx.compose.material.icons.Icons.Default.SkipNext, contentDescription = "Next", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(48.dp))
            }
        }

        // Secondary controls
        androidx.compose.foundation.layout.Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { mediaController.toggleShuffle() }) {
                Icon(
                    androidx.compose.material.icons.Icons.Default.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (mediaController.shuffleEnabled.value) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { showLyrics = true }) {
                Icon(
                    androidx.compose.material.icons.Icons.Default.Lyrics,
                    contentDescription = "Lyrics",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { showQueue = true }) {
                Icon(
                    androidx.compose.material.icons.Icons.Default.QueueMusic,
                    contentDescription = "Queue",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { mediaController.setRepeatMode(when (mediaController.repeatMode.value) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                else -> RepeatMode.OFF
            }) }) {
                Icon(
                    androidx.compose.material.icons.Icons.Default.Repeat,
                    contentDescription = "Repeat",
                    tint = when (mediaController.repeatMode.value) {
                        RepeatMode.ONE -> MaterialTheme.colorScheme.primary
                        RepeatMode.ALL -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }

        // Lyrics bottom sheet
        if (showLyrics) {
            LyricsBottomSheet(
                lyrics = lyrics,
                currentPosition = position,
                onDismiss = { showLyrics = false }
            )
        }

        // Queue bottom sheet
        if (showQueue) {
            QueueBottomSheet(
                queue = queue,
                currentIndex = queueIndex,
                onItemClick = { index ->
                    mediaController.playQueue(queue, index)
                    showQueue = false
                },
                onDismiss = { showQueue = false }
            )
        }
    }
}

@Composable
fun LyricsBottomSheet(
    lyrics: com.ytmusic.core.lyrics.LyricsParser.LyricsResult?,
    currentPosition: Long,
    onDismiss: () -> Unit
) {
    androidx.compose.material3.ModalBottomSheet(
        sheetState = remember { androidx.compose.material3.ModalBottomSheetState(androidx.compose.material3.ModalBottomSheetValue.Hidden) },
        onDismissRequest = onDismiss,
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(400.dp)
                    .padding(16.dp)
            ) {
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Lyrics", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) {
                        Icon(androidx.compose.material.icons.Icons.Default.Close, contentDescription = "Close")
                    }
                }

                lyrics?.let { l ->
                    if (l.lines.isNotEmpty()) {
                        androidx.compose.foundation.lazy.LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(l.lines) { line ->
                                val isActive = line.startTimeMs >= 0 && currentPosition >= line.startTimeMs &&
                                    (line.endTimeMs < 0 || currentPosition < line.endTimeMs)
                                Text(
                                    text = line.text,
                                    fontSize = 16.sp,
                                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                    textAlign = androidx.compose.ui.text.TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .animateItemPlacement()
                                )
                            }
                        }
                    } else {
                        Text("No lyrics available", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxSize().align(Alignment.Center))
                    }
                } ?: Text("Loading lyrics...", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxSize().align(Alignment.Center))
            }
        }
    )
}

@Composable
fun QueueBottomSheet(
    queue: List<MusicItem.Song>,
    currentIndex: Int,
    onItemClick: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    androidx.compose.material3.ModalBottomSheet(
        sheetState = remember { androidx.compose.material3.ModalBottomSheetState(androidx.compose.material3.ModalBottomSheetValue.Hidden) },
        onDismissRequest = onDismiss,
        sheetContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(500.dp)
                    .padding(16.dp)
            ) {
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Queue (${queue.size})", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) {
                        Icon(androidx.compose.material.icons.Icons.Default.Close, contentDescription = "Close")
                    }
                }

                if (queue.isEmpty()) {
                    Text("Queue is empty", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxSize().align(Alignment.Center))
                } else {
                    androidx.compose.foundation.lazy.LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(queue) { song ->
                            val index = queue.indexOf(song)
                            val isPlaying = index == currentIndex
                            androidx.compose.material3.ListItem(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isPlaying) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                                    .padding(12.dp),
                                headContent = {
                                    song.thumbnails.firstOrNull()?.let { thumb ->
                                        AsyncImage(
                                            model = thumb.url,
                                            contentDescription = "",
                                            modifier = Modifier.size(56.dp),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                },
                                supportingContent = {
                                    Column {
                                        Text(song.title, maxLines = 1, overflow = androidx.compose.ui.text.TextOverflow.Ellipsis, color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                                        Text(song.artists.joinToString(", ") { it.name }, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                },
                                onClick = { onItemClick(index) }
                            )
                        }
                    }
                }
            }
        }
    )
}

fun formatTime(ms: Long): String {
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format("%d:%02d", minutes, seconds)
}
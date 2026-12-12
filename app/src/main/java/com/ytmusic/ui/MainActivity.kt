package com.ytmusic.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.dragVerticallyWithNestedScroll
import androidx.compose.foundation.gestures.nestedScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomNavigation
import androidx.compose.material3.BottomNavigationItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DerivedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ytmusic.data.repository.YtMusicRepository
import com.ytmusic.player.MediaControllerImpl
import com.ytmusic.ui.navigation.MainNavHost
import com.ytmusic.ui.theme.Theme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val mediaController: MediaControllerImpl by viewModel { hiltViewModel() }
    private val repository: YtMusicRepository by viewModel { hiltViewModel() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Theme {
                Surface(
                    modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScaffold()
                }
            }
        }
        CoroutineScope(Dispatchers.IO).launch {
            mediaController.connect()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        mediaController.disconnect()
    }
}

@Composable
fun MainScaffold() {
    val mediaController: MediaControllerImpl = hiltViewModel()
    val repository: YtMusicRepository = hiltViewModel()

    val navController = remember { androidx.navigation.compose.rememberNavController() }
    val currentRoute by remember { mutableStateOf("home") }

    val items = listOf(
        NavigationItem("home", "Home", androidx.compose.material.icons.Icons.Default.Home),
        NavigationItem("explore", "Explore", androidx.compose.material.icons.Icons.Default.Explore),
        NavigationItem("library", "Library", androidx.compose.material.icons.Icons.Default.LibraryMusic),
        NavigationItem("downloads", "Downloads", androidx.compose.material.icons.Icons.Default.Download),
    )

    val miniPlayerVisible by remember { mutableStateOf(false) }
    val miniPlayerExpanded by remember { mutableStateOf(false) }

    androidx.compose.material3.Scaffold(
        bottomBar = {
            BottomNavigation(
                backgroundColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                items.forEach { item ->
                    BottomNavigationItem(
                        icon = { Icon(item.icon, contentDescription = item.label) },
                        label = { Text(item.label) },
                        selected = (currentRoute == item.route),
                        onClick = {
                            navController.navigate(item.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding() + (if (miniPlayerVisible) 80.dp else 0.dp))
        ) {
            MainNavHost(mediaController, repository)

            if (miniPlayerVisible) {
                MiniPlayer(
                    mediaController = mediaController,
                    isExpanded = miniPlayerExpanded,
                    onExpand = { miniPlayerExpanded = true },
                    onDismiss = { miniPlayerVisible = false },
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(androidx.compose.ui.Alignment.BottomCenter)
                        .offset(y = (if (miniPlayerExpanded) -70.dp else 0.dp))
                )
            }
        }
    }
}

@Composable
fun MiniPlayer(
    mediaController: MediaControllerImpl,
    isExpanded: Boolean,
    onExpand: () -> Unit,
    onDismiss: () -> Unit,
    modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier
) {
    val currentSong = mediaController.currentSong
    val playbackState = mediaController.playbackState

    val isPlaying = playbackState?.isPlaying == true
    val progress by remember { mutableStateOf(0f) }

    Box(
        modifier = modifier
            .height(80.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(16.dp),
        contentAlignment = androidx.compose.ui.Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                currentSong?.thumbnailUrl?.let { url ->
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(androidx.compose.ui.graphics.CornerRadius(8.dp))
                    ) {
                        androidx.compose.ui.layout.AsyncImage(
                            model = url,
                            contentDescription = currentSong.title,
                            contentScale = androidx.compose.foundation.layout.ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } ?: androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(androidx.compose.ui.graphics.CornerRadius(8.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Icon(
                        androidx.compose.material.icons.Icons.Default.MusicNote,
                        contentDescription = "Music",
                        modifier = Modifier
                            .size(24.dp)
                            .align(androidx.compose.ui.Alignment.Center)
                    )
                }

                Column {
                    Text(
                        currentSong?.title ?? "No song playing",
                        fontSize = 14.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        currentSong?.artistName ?? "Unknown Artist",
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                IconButton(onClick = { mediaController.playPrevious() }) {
                    Icon(androidx.compose.material.icons.Icons.Default.SkipPrevious, contentDescription = "Previous", tint = MaterialTheme.colorScheme.onSurface)
                }
                IconButton(onClick = { mediaController.togglePlayPause() }) {
                    Icon(
                        if (isPlaying) androidx.compose.material.icons.Icons.Default.Pause else androidx.compose.material.icons.Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(32.dp)
                    )
                }
                IconButton(onClick = { mediaController.playNext() }) {
                    Icon(androidx.compose.material.icons.Icons.Default.SkipNext, contentDescription = "Next", tint = MaterialTheme.colorScheme.onSurface)
                }
            }
        }

        if (isExpanded) {
            androidx.compose.foundation.layout.Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                Slider(
                    value = progress,
                    onValueChange = { progress = it },
                    valueRange = 0f..1f,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
                    .padding(top = 4.dp)
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        androidx.compose.foundation.gestures.detectDragGestures(
                            onDragEnd = { onExpand() }
                        )
                    }
            )
        }
    }
}

@Composable
fun IconButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    androidx.compose.material3.IconButton(onClick = onClick) {
        content()
    }
}

data class NavigationItem(
    val route: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)
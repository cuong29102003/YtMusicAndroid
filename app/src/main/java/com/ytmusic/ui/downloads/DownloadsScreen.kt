package com.ytmusic.ui.downloads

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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicator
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
import com.ytmusic.player.MediaControllerImpl
import com.ytmusic.ui.theme.Theme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@AndroidEntryPoint
class DownloadsScreen(
    private val mediaController: MediaControllerImpl
) {
    @Composable
    fun DownloadsContent() {
        // In production, this would come from Room database via repository
        val downloads by remember { mutableStateOf<List<DownloadItem>>(emptyList()) }
        val isLoading by remember { mutableStateOf(false) }

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Top
        ) {
            TopAppBar(
                title = { Text("Downloads", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface) },
                modifier = Modifier.fillMaxWidth(),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                actions = {
                    IconButton(onClick = { /* show quality selector */ }) {
                        Icon(androidx.compose.material.icons.Icons.Default.Settings, contentDescription = "Download settings", tint = MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton(onClick = {
                        val navController = androidx.navigation.compose.rememberNavController()
                        navController.navigate("settings")
                    }) {
                        Icon(androidx.compose.material.icons.Icons.Default.Tune, contentDescription = "App settings", tint = MaterialTheme.colorScheme.onSurface)
                    }
                }
            )

            if (downloads.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Icon(androidx.compose.material.icons.Icons.Default.Download, contentDescription = "", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(64.dp))
                        Text("No downloads yet", fontSize = 18.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                        Text("Songs you download will appear here", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(downloads) { download ->
                        DownloadItemCard(download = download)
                    }
                }
            }
        }
    }
}

@Composable
fun DownloadItemCard(download: DownloadItem) {
    val progress = download.progress
    val isDownloading = download.status == DownloadStatus.DOWNLOADING

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        elevation = androidx.compose.ui.unit.dp(2)
    ) {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                // Artwork
                download.artUrl?.let { url ->
                    AsyncImage(
                        model = url,
                        contentDescription = "",
                        modifier = Modifier.size(56.dp),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                }

                // Info
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(download.title, maxLines = 1, overflow = androidx.compose.ui.text.TextOverflow.Ellipsis, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                    Text(download.artist, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.TextOverflow.Ellipsis)
                }

                // Status/Progress
                androidx.compose.foundation.layout.Column(
                    horizontalAlignment = androidx.compose.ui.Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    when (download.status) {
                        DownloadStatus.DOWNLOADING -> {
                            ProgressIndicator(progress = progress, modifier = Modifier.size(24.dp))
                            Text("${(progress * 100).toInt()}%", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                        }
                        DownloadStatus.COMPLETED -> {
                            Icon(androidx.compose.material.icons.Icons.Default.CheckCircle, contentDescription = "Downloaded", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                        }
                        DownloadStatus.PENDING -> {
                            Text("Pending", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        DownloadStatus.FAILED -> {
                            Icon(androidx.compose.material.icons.Icons.Default.Error, contentDescription = "Failed", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(24.dp))
                        }
                    }
                }
            }

            // Progress bar for downloading
            if (isDownloading) {
                LinearProgressIndicator(
                    progress = progress,
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

// Data classes
data class DownloadItem(
    val id: String,
    val videoId: String,
    val title: String,
    val artist: String,
    val artUrl: String?,
    val progress: Float = 0f,
    val status: DownloadStatus = DownloadStatus.PENDING,
    val filePath: String? = null,
    val quality: String = "high"
)

enum class DownloadStatus { PENDING, DOWNLOADING, COMPLETED, FAILED }
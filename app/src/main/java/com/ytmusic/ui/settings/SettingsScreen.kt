package com.ytmusic.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
import com.ytmusic.core.airplay.AirPlayManager
import com.ytmusic.core.cast.CastManager
import com.ytmusic.core.equalizer.EqualizerManager
import com.ytmusic.core.karaoke.KaraokeManager
import com.ytmusic.core.recognize.RecognizeManager
import com.ytmusic.core.sponsorblock.SponsorBlockManager
import com.ytmusic.player.MediaControllerImpl
import com.ytmusic.player.RepeatMode
import com.ytmusic.ui.theme.Theme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SettingsScreen(
    private val mediaController: MediaControllerImpl,
    private val equalizerManager: EqualizerManager,
    private val sponsorBlockManager: SponsorBlockManager,
    private val castManager: CastManager,
    private val airPlayManager: AirPlayManager,
    private val karaokeManager: KaraokeManager,
    private val recognizeManager: RecognizeManager
) {
    @Composable
    fun SettingsContent() {
        val darkMode by remember { mutableStateOf(false) }
        val backgroundPlay by remember { mutableStateOf(true) }
        val downloadQuality by remember { mutableStateOf("High (256kbps)") }
        val equalizerEnabled by remember { mutableStateOf(equalizerManager.isEnabled()) }
        val currentPreset by remember { mutableStateOf(equalizerManager.getCurrentPreset()) }
        val customBands by remember { mutableStateOf(equalizerManager.customBands) }
        val sponsorBlockEnabled by remember { mutableStateOf(true) }
        val karaokeEnabled by remember { mutableStateOf(false) }
        val recognizeEnabled by remember { mutableStateOf(false) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            TopAppBar(
                title = { Text("Settings", fontSize = 20.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface) },
                modifier = Modifier.fillMaxWidth(),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )

            // Playback section
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = androidx.compose.ui.unit.dp(2)
            ) {
                Column {
                    SettingRow(
                        title = "Background Playback",
                        subtitle = "Continue playing when app is closed",
                        icon = androidx.compose.material.icons.Icons.Default.PlayCircle,
                        trailing = { Switch(checked = backgroundPlay, onCheckedChange = { backgroundPlay = it }) }
                    )
                    SettingRow(
                        title = "Gapless Playback",
                        subtitle = "Seamless transitions between tracks",
                        icon = androidx.compose.material.icons.Icons.Default.SkipNext,
                        trailing = { Switch(checked = false, onCheckedChange = { }) }
                    )
                    SettingRow(
                        title = "Crossfade",
                        subtitle = "Fade between songs (experimental)",
                        icon = androidx.compose.material.icons.Icons.Default.Tune,
                        trailing = { Switch(checked = false, onCheckedChange = { }) }
                    )
                    SettingRow(
                        title = "SponsorBlock",
                        subtitle = "Auto-skip intros, sponsors, outros",
                        icon = androidx.compose.material.icons.Icons.Default.FastForward,
                        trailing = { Switch(checked = sponsorBlockEnabled, onCheckedChange = {
                            sponsorBlockEnabled = it
                            mediaController.setSponsorBlockEnabled(it)
                        }) }
                    )
                }
            }

            // Equalizer section
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = androidx.compose.ui.unit.dp(2)
            ) {
                Column {
                    SettingRow(
                        title = "Equalizer",
                        subtitle = "Adjust audio frequencies",
                        icon = androidx.compose.material.icons.Icons.Default.Equalizer,
                        trailing = { Switch(checked = equalizerEnabled, onCheckedChange = {
                            equalizerEnabled = it
                            equalizerManager.setEnabled(it)
                        }) }
                    )

                    if (equalizerEnabled) {
                        androidx.compose.foundation.layout.Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // Preset selector
                            androidx.compose.foundation.layout.Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Preset:", fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                                androidx.compose.foundation.layout.Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(40.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    EqualizerManager.EqualizerPreset.values().forEach { preset ->
                                        val isSelected = currentPreset == preset
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                currentPreset = preset
                                                equalizerManager.applyPreset(preset)
                                            },
                                            label = { Text(preset.name, maxLines = 1, overflow = androidx.compose.ui.text.TextOverflow.Ellipsis) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                                            )
                                        )
                                    }
                                }
                            }

                            // Custom bands
                            Text("Custom EQ", fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                            androidx.compose.foundation.layout.Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                EqualizerManager.BAND_FREQUENCIES.forEachIndexed { index, freq ->
                                    val level = customBands[index]
                                    androidx.compose.foundation.layout.Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                    ) {
                                        Text("${freq}Hz", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(48.dp))
                                        Slider(
                                            value = level.toFloat(),
                                            onValueChange = { newLevel ->
                                                val intLevel = newLevel.roundToInt()
                                                customBands[index] = intLevel
                                                equalizerManager.setBandLevel(index, intLevel)
                                            },
                                            valueRange = -12f..12f,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Text("${level}dB", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(40.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Downloads section
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = androidx.compose.ui.unit.dp(2)
            ) {
                Column {
                    SettingRow(
                        title = "Download Quality",
                        subtitle = "Choose audio quality for downloads",
                        icon = androidx.compose.material.icons.Icons.Default.Download,
                        trailing = {
                            Text(downloadQuality, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                        }
                    )
                    SettingRow(
                        title = "Download over WiFi only",
                        subtitle = "Save mobile data",
                        icon = androidx.compose.material.icons.Icons.Default.Wifi,
                        trailing = { Switch(checked = true, onCheckedChange = { }) }
                    )
                    SettingRow(
                        title = "Auto-download liked songs",
                        subtitle = "Download songs you like automatically",
                        icon = androidx.compose.material.icons.Icons.Default.Favorite,
                        trailing = { Switch(checked = false, onCheckedChange = { }) }
                    )
                }
            }

            // Casting section
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = androidx.compose.ui.unit.dp(2)
            ) {
                Column {
                    SettingRow(
                        title = "Chromecast",
                        subtitle = "Cast to Chromecast devices",
                        icon = androidx.compose.material.icons.Icons.Default.Cast,
                        trailing = {
                            androidx.compose.foundation.layout.Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                            ) {
                                Switch(checked = true, onCheckedChange = { })
                                IconButton(onClick = { /* refresh devices */ }) {
                                    Icon(androidx.compose.material.icons.Icons.Default.Refresh, contentDescription = "Refresh")
                                }
                            }
                        }
                    )
                    SettingRow(
                        title = "AirPlay",
                        subtitle = "Stream to AirPlay devices",
                        icon = androidx.compose.material.icons.Icons.Default.Airplay,
                        trailing = {
                            Switch(checked = true, onCheckedChange = { })
                        }
                    )
                }
            }

            // Advanced features section
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = androidx.compose.ui.unit.dp(2)
            ) {
                Column {
                    SettingRow(
                        title = "Karaoke Mode",
                        subtitle = "Vocal separation for karaoke (requires model download)",
                        icon = androidx.compose.material.icons.Icons.Default.Mic,
                        trailing = { Switch(checked = karaokeEnabled, onCheckedChange = {
                            karaokeEnabled = it
                            mediaController.toggleKaraokeMode()
                        }) }
                    )
                    SettingRow(
                        title = "Song Recognition",
                        subtitle = "Identify songs playing around you",
                        icon = androidx.compose.material.icons.Icons.Default.MusicNote,
                        trailing = { Switch(checked = recognizeEnabled, onCheckedChange = { recognizeEnabled = it }) }
                    )
                }
            }

            // Appearance section
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = androidx.compose.ui.unit.dp(2)
            ) {
                Column {
                    SettingRow(
                        title = "Dark Mode",
                        subtitle = "Use dark theme",
                        icon = androidx.compose.material.icons.Icons.Default.DarkMode,
                        trailing = { Switch(checked = darkMode, onCheckedChange = { darkMode = it }) }
                    )
                    SettingRow(
                        title = "Theme Color",
                        subtitle = "Accent color (requires restart)",
                        icon = androidx.compose.material.icons.Icons.Default.Palette,
                        trailing = { Text("Green", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    )
                }
            }

            // About section
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = androidx.compose.ui.unit.dp(2)
            ) {
                Column {
                    SettingRow(
                        title = "About",
                        subtitle = "Version 1.0.0",
                        icon = androidx.compose.material.icons.Icons.Default.Info,
                        trailing = {}
                    )
                    SettingRow(
                        title = "Open Source Licenses",
                        subtitle = "View third-party licenses",
                        icon = androidx.compose.material.icons.Icons.Default.Description,
                        trailing = {}
                    )
                    SettingRow(
                        title = "Report Issue",
                        subtitle = "GitHub Issues",
                        icon = androidx.compose.material.icons.Icons.Default.BugReport,
                        trailing = {}
                    )
                    SettingRow(
                        title = "Clear Cache",
                        subtitle = "Free up storage space",
                        icon = androidx.compose.material.icons.Icons.Default.DeleteSweep,
                        trailing = {}
                    )
                }
            }
        }
    }
}

@Composable
fun SettingRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    trailing: @Composable () -> Unit
) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .height(56.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        androidx.compose.foundation.layout.Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = "", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Column {
                Text(title, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing()
    }
}

@Composable
fun IconButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    androidx.compose.material3.IconButton(onClick = onClick) {
        content()
    }
}
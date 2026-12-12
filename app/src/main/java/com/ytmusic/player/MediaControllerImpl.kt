package com.ytmusic.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ytmusic.core.airplay.AirPlayManager
import com.ytmusic.core.cast.CastManager
import com.ytmusic.core.karaoke.KaraokeManager
import com.ytmusic.core.model.MusicItem
import com.ytmusic.core.recognize.RecognizeManager
import com.ytmusic.core.sponsorblock.SponsorBlockManager
import com.ytmusic.data.repository.YtMusicRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Main MediaController - bridges UI and core engine
 * Handles: playback, queue, downloads, lyrics, equalizer, sponsorblock, cast, airplay, karaoke, recognize
 */
class MediaControllerImpl(
    private val repository: YtMusicRepository,
    private val exoPlayerProvider: ExoPlayerProviderImpl,
    private val sponsorBlockManager: SponsorBlockManager,
    private val castManager: CastManager,
    private val airPlayManager: AirPlayManager,
    private val karaokeManager: KaraokeManager,
    private val recognizeManager: RecognizeManager
) : ViewModel() {

    // ========== STATE ==========

    private val _currentSong = MutableStateFlow<MusicItem.Song?>(null)
    val currentSong = _currentSong.asStateFlow()

    private val _queue = MutableStateFlow<List<MusicItem.Song>>(emptyList())
    val queue = _queue.asStateFlow()

    private val _queueIndex = MutableStateFlow(0)
    val queueIndex = _queueIndex.asStateFlow()

    private val _repeatMode = MutableStateFlow(RepeatMode.OFF)
    val repeatMode = _repeatMode.asStateFlow()

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled = _shuffleEnabled.asStateFlow()

    private val _lyrics = MutableStateFlow<com.ytmusic.core.lyrics.LyricsParser.LyricsResult?>(null)
    val lyrics = _lyrics.asStateFlow()

    private val _sponsorSegments = MutableStateFlow<List<com.ytmusic.core.sponsorblock.SponsorSegment>>(emptyList())
    val sponsorSegments = _sponsorSegments.asStateFlow()

    private val _downloadProgress = MutableStateFlow<Map<String, Double>>(emptyMap())
    val downloadProgress = _downloadProgress.asStateFlow()

    private val _castDevices = MutableStateFlow<List<com.ytmusic.core.cast.CastDevice>>(emptyList())
    val castDevices = _castDevices.asStateFlow()

    private val _airPlayDevices = MutableStateFlow<List<com.ytmusic.core.airplay.AirPlayDevice>>(emptyList())
    val airPlayDevices = _airPlayDevices.asStateFlow()

    private val _isCasting = MutableStateFlow(false)
    val isCasting = _isCasting.asStateFlow()

    private val _isAirPlaying = MutableStateFlow(false)
    val isAirPlaying = _isAirPlaying.asStateFlow()

    private val _karaokeMode = MutableStateFlow(false)
    val karaokeMode = _karaokeMode.asStateFlow()

    private val _recognizeResult = MutableStateFlow<com.ytmusic.core.recognize.RecognizeManager.RecognitionResult?>(null)
    val recognizeResult = _recognizeResult.asStateFlow()

    private val _recognizeProgress = MutableStateFlow(0f)
    val recognizeProgress = _recognizeProgress.asStateFlow()

    // ExoPlayer state
    val playbackState = exoPlayerProvider.playbackState
    val position = exoPlayerProvider.position
    val duration = exoPlayerProvider.duration
    val currentMediaItem = exoPlayerProvider.currentMediaItem

    init {
        // Observe cast devices
        castManager.onDeviceListChanged { devices ->
            _castDevices.value = devices
        }
        castManager.onConnectionChanged { connected ->
            _isCasting.value = connected
        }

        // Observe AirPlay devices
        airPlayManager.onDeviceListChanged { devices ->
            _airPlayDevices.value = devices
        }
        airPlayManager.onConnectionChanged { _, connected ->
            _isAirPlaying.value = connected
        }

        // Observe recognition
        recognizeManager.onRecognitionComplete { result ->
            _recognizeResult.value = result
        }
        recognizeManager.onProgress { progress ->
            _recognizeProgress.value = progress
        }
    }

    // ========== PLAYBACK ==========

    fun playSong(song: MusicItem.Song, queue: List<MusicItem.Song> = emptyList(), startIndex: Int = 0) {
        _currentSong.value = song
        _queue.value = if (queue.isNotEmpty()) queue else listOf(song)
        _queueIndex.value = startIndex

        exoPlayerProvider.playMediaItem(
            videoId = song.videoId,
            title = song.title,
            artist = song.artists.firstOrNull()?.name,
            artUrl = song.thumbnails.firstOrNull()?.url,
            audioOnly = true
        )

        // Load lyrics
        loadLyrics(song.videoId)

        // Load sponsor segments
        loadSponsorSegments(song.videoId)
    }

    fun playQueue(queue: List<MusicItem.Song>, startIndex: Int = 0) {
        if (queue.isEmpty()) return
        playSong(queue[startIndex], queue, startIndex)
    }

    fun playPause() = exoPlayerProvider.playPause()
    fun play() = exoPlayerProvider.play()
    fun pause() = exoPlayerProvider.pause()
    fun next() = playNext()
    fun previous() = playPrevious()
    fun seekTo(pos: Long) = exoPlayerProvider.seekTo(pos)

    private fun playNext() {
        val queue = _queue.value
        val index = _queueIndex.value
        if (queue.isNotEmpty()) {
            val nextIndex = when (_repeatMode.value) {
                RepeatMode.ONE -> index
                RepeatMode.ALL -> (index + 1) % queue.size
                else -> if (index + 1 < queue.size) index + 1 else -1
            }
            if (nextIndex >= 0) {
                _queueIndex.value = nextIndex
                playSong(queue[nextIndex], queue, nextIndex)
            }
        }
    }

    private fun playPrevious() {
        val queue = _queue.value
        val index = _queueIndex.value
        if (queue.isNotEmpty() && index > 0) {
            _queueIndex.value = index - 1
            playSong(queue[index - 1], queue, index - 1)
        }
    }

    fun setRepeatMode(mode: RepeatMode) {
        _repeatMode.value = mode
        exoPlayerProvider.setRepeatMode(when (mode) {
            RepeatMode.OFF -> com.google.android.exoplayer2.Player.REPEAT_MODE_OFF
            RepeatMode.ONE -> com.google.android.exoplayer2.Player.REPEAT_MODE_ONE
            RepeatMode.ALL -> com.google.android.exoplayer2.Player.REPEAT_MODE_ALL
        })
    }

    fun toggleShuffle() {
        val enabled = !_shuffleEnabled.value
        _shuffleEnabled.value = enabled
        exoPlayerProvider.setShuffleMode(enabled)
    }

    // ========== LYRICS ==========

    private fun loadLyrics(videoId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = repository.getLyrics(videoId)
            if (result is LyricsResult.Success) {
                _lyrics.value = result.lyrics
            }
        }
    }

    // ========== SPONSORBLOCK ==========

    private fun loadSponsorSegments(videoId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = repository.getSponsorSegments(videoId)
            if (result is SponsorBlockResult.Success) {
                _sponsorSegments.value = result.segments
                // Apply to player if enabled
                applySponsorBlock(result.segments)
            }
        }
    }

    private fun applySponsorBlock(segments: List<com.ytmusic.core.sponsorblock.SponsorSegment>) {
        // Would create a ClippingMediaSource that skips segments
        // Implementation in ExoPlayerProviderImpl
    }

    // ========== DOWNLOADS ==========

    fun downloadSong(song: MusicItem.Song, quality: com.ytmusic.core.download.DownloadManager.DownloadQuality) {
        viewModelScope.launch(Dispatchers.IO) {
            _downloadProgress[song.id] = 0.0
            val result = repository.downloadSong(song, quality) { progress ->
                _downloadProgress.value = _downloadProgress.value + (song.id to progress)
            }
            _downloadProgress.value = _downloadProgress.value - song.id
        }
    }

    // ========== QUEUE MANAGEMENT ==========

    fun addToQueue(song: MusicItem.Song) {
        _queue.value = _queue.value + song
    }

    fun addToQueueNext(song: MusicItem.Song) {
        val index = _queueIndex.value
        val newQueue = _queue.value.toMutableList()
        newQueue.add(index + 1, song)
        _queue.value = newQueue
    }

    fun removeFromQueue(index: Int) {
        val newQueue = _queue.value.toMutableList()
        if (index < newQueue.size) {
            newQueue.removeAt(index)
            _queue.value = newQueue
            if (index <= _queueIndex.value && _queueIndex.value > 0) {
                _queueIndex.value--
            }
        }
    }

    fun clearQueue() {
        _queue.value = emptyList()
        _queueIndex.value = 0
    }

    fun moveQueueItem(from: Int, to: Int) {
        val newQueue = _queue.value.toMutableList()
        val item = newQueue.removeAt(from)
        newQueue.add(to, item)
        _queue.value = newQueue
        if (from == _queueIndex.value) {
            _queueIndex.value = to
        } else if (from < _queueIndex.value && to >= _queueIndex.value) {
            _queueIndex.value--
        } else if (from > _queueIndex.value && to <= _queueIndex.value) {
            _queueIndex.value++
        }
    }

    // ========== CAST ==========

    fun refreshCastDevices() {
        _castDevices.value = repository.getCastDevices()
    }

    fun connectToCastDevice(deviceId: String, onResult: (Boolean) -> Unit) {
        repository.connectToCastDevice(deviceId) { success ->
            if (success) _isCasting.value = true
            onResult(success)
        }
    }

    fun disconnectCast() {
        repository.disconnectCast()
        _isCasting.value = false
    }

    fun castCurrentSong() {
        _currentSong.value?.let { song ->
            val queue = _queue.value
            val index = _queueIndex.value
            repository.castMedia(song, queue, index) { success ->
                if (success) _isCasting.value = true
            }
        }
    }

    fun castPlayPause() = repository.castPlayPause()
    fun castSeekTo(pos: Long) = repository.castSeekTo(pos)
    fun castSetVolume(vol: Float) = repository.castSetVolume(vol)

    // ========== AIRPLAY ==========

    fun refreshAirPlayDevices() {
        _airPlayDevices.value = repository.getAirPlayDevices()
    }

    fun airPlayCurrentSong(device: com.ytmusic.core.airplay.AirPlayDevice) {
        _currentSong.value?.let { song ->
            repository.airPlayConnectAndPlay(device, song) { success ->
                if (success) _isAirPlaying.value = true
            }
        }
    }

    // ========== KARAOKE ==========

    fun toggleKaraokeMode() {
        val enabled = !_karaokeMode.value
        _karaokeMode.value = enabled
        if (enabled) {
            // Load karaoke model and create karaoke media source
            viewModelScope.launch(Dispatchers.IO) {
                repository.loadKaraokeModel()
            }
        }
    }

    suspend fun separateVocals(inputFile: String, outputDir: String) {
        val result = repository.separateAudio(inputFile, outputDir)
        // Handle result
    }

    // ========== RECOGNIZE ==========

    fun startRecognition() {
        _recognizeResult.value = null
        _recognizeProgress.value = 0f
        repository.startRecognition()
    }

    fun stopRecognition() {
        repository.stopRecognition()
    }

    // ========== GETTERS ==========

    fun getCurrentSong(): MusicItem.Song? = _currentSong.value
    fun getQueue(): List<MusicItem.Song> = _queue.value
    fun getQueueIndex(): Int = _queueIndex.value
}

// ========== REPEAT MODE ==========
enum class RepeatMode { OFF, ONE, ALL }

// ========== LYRICS RESULT ==========
sealed class LyricsResult {
    data class Success(val lyrics: com.ytmusic.core.lyrics.LyricsParser.LyricsResult?) : LyricsResult()
    data class Failure(val error: String) : LyricsResult()
}

// ========== SPONSORBLOCK RESULT ==========
sealed class SponsorBlockResult {
    data class Success(val segments: List<com.ytmusic.core.sponsorblock.SponsorSegment>) : SponsorBlockResult()
    data class Failure(val error: String) : SponsorBlockResult()
}
package com.ytmusic.player

import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleObserver
import androidx.lifecycle.OnLifecycleEvent
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ClippingMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import com.google.android.exoplayer2.C
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.ytmusic.core.sponsorblock.SponsorBlockManager
import com.ytmusic.core.sponsorblock.SponsorSegment
import com.ytmusic.core.stream.StreamExtractor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@UnstableApi
class ExoPlayerProviderImpl(
    private val context: Context,
    private val streamExtractor: StreamExtractor,
    private val sponsorBlockManager: SponsorBlockManager
) : ExoPlayerProvider, LifecycleObserver {

    private var exoPlayer: ExoPlayer? = null
    private var mediaSession: androidx.media3.session.MediaSession? = null
    private var mediaController: androidx.media3.session.MediaController? = null

    // State flows
    private val _playbackState = MutableStateFlow<PlaybackState>(PlaybackState.IDLE)
    val playbackState = _playbackState.asStateFlow()

    private val _position = MutableStateFlow(0L)
    val position = _position.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    val duration = _duration.asStateFlow()

    private val _currentMediaItem = MutableStateFlow<MediaItem?>(null)
    val currentMediaItem = _currentMediaItem.asStateFlow()

    private val _audioSessionId = MutableStateFlow(0)
    val audioSessionId = _audioSessionId.asStateFlow()

    private val audioSessionCallbacks = mutableListOf<(Int) -> Unit>()

    // SponsorBlock
    private var currentSponsorSegments = emptyList<SponsorSegment>()
    private var sponsorBlockEnabled = true

    init {
        initializePlayer()
    }

    private fun initializePlayer() {
        exoPlayer = ExoPlayer.Builder(context)
            .setHandleAudioBecomingNoisy(true)
            .build()

        exoPlayer?.addListener(object : ExoPlayer.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                _playbackState.value = when (state) {
                    ExoPlayer.STATE_IDLE -> PlaybackState.IDLE
                    ExoPlayer.STATE_BUFFERING -> PlaybackState.BUFFERING
                    ExoPlayer.STATE_READY -> PlaybackState.PLAYING
                    ExoPlayer.STATE_ENDED -> PlaybackState.COMPLETED
                    else -> PlaybackState.IDLE
                }
            }

            override fun onPositionChanged(position: Long, reason: Int) {
                _position.value = position
            }

            override fun onDurationChanged(duration: Long) {
                _duration.value = duration
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                _currentMediaItem.value = mediaItem
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                _audioSessionId.value = audioSessionId
                audioSessionCallbacks.forEach { it(audioSessionId) }
                audioSessionCallbacks.clear()
            }

            override fun onPlayerError(error: com.google.android.exoplayer2.PlaybackException) {
                _playbackState.value = PlaybackState.ERROR(error.message ?: "Playback error")
            }
        })
    }

    @OnLifecycleEvent(Lifecycle.Event.ON_START)
    fun onStart() {
        initializeMediaSession()
    }

    @OnLifecycleEvent(Lifecycle.Event.ON_STOP)
    fun onStop() {
        // Keep player alive for background playback
    }

    @OnLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    fun onDestroy() {
        mediaController?.release()
        mediaSession?.release()
        exoPlayer?.release()
    }

    private fun initializeMediaSession() {
        // MediaSession for system integration
    }

    // ========== EXOPLAYER PROVIDER ==========

    override fun getAudioSessionId(): Int {
        return exoPlayer?.audioSessionId ?: 0
    }

    override fun observeAudioSessionId(callback: (Int) -> Unit) {
        val currentId = getAudioSessionId()
        if (currentId != 0) {
            callback(currentId)
        } else {
            audioSessionCallbacks.add(callback)
        }
    }

    // ========== PLAYBACK CONTROL ==========

    fun playMediaItem(
        videoId: String,
        title: String,
        artist: String?,
        artUrl: String?,
        audioOnly: Boolean = true
    ) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                var mediaSource = streamExtractor.getMediaItem(videoId, audioOnly)

                // Apply SponsorBlock if enabled and segments available
                if (sponsorBlockEnabled && currentSponsorSegments.isNotEmpty()) {
                    mediaSource = sponsorBlockManager.createSkippingMediaSource(
                        mediaSource,
                        currentSponsorSegments,
                        exoPlayer!!
                    )
                }

                val mediaItem = MediaItem.fromMediaSource(mediaSource)
                    .buildUpon()
                    .setMediaId(videoId)
                    .setTag(androidx.media3.common.MediaId.BundleBuilder()
                        .putString("title", title)
                        .putString("artist", artist ?: "")
                        .putString("artUrl", artUrl ?: "")
                        .build())
                    .build()

                exoPlayer?.setMediaItem(mediaItem)
                exoPlayer?.prepare()
                exoPlayer?.playWhenReady = true
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun setSponsorSegments(segments: List<SponsorSegment>) {
        currentSponsorSegments = segments
        // Re-create media source with sponsor block if currently playing
        if (exoPlayer?.playWhenReady == true && sponsorBlockEnabled) {
            val currentVideoId = exoPlayer?.currentMediaItem?.mediaId
            currentVideoId?.let { videoId ->
                CoroutineScope(Dispatchers.IO).launch {
                    var mediaSource = streamExtractor.getMediaItem(videoId, true)
                    mediaSource = sponsorBlockManager.createSkippingMediaSource(
                        mediaSource,
                        segments,
                        exoPlayer!!
                    )
                    exoPlayer?.setMediaSource(mediaSource)
                    exoPlayer?.prepare()
                }
            }
        }
    }

    fun setSponsorBlockEnabled(enabled: Boolean) {
        sponsorBlockEnabled = enabled
    }

    fun playPause() {
        exoPlayer?.let { player ->
            player.playWhenReady = !player.playWhenReady
        }
    }

    fun play() = exoPlayer?.playWhenReady = true
    fun pause() = exoPlayer?.pause()
    fun seekTo(pos: Long) = exoPlayer?.seekTo(pos)
    fun next() = exoPlayer?.seekToNext()
    fun previous() = exoPlayer?.seekToPrevious()

    fun setRepeatMode(mode: Int) = exoPlayer?.repeatMode = mode
    fun setShuffleMode(enabled: Boolean) = exoPlayer?.shuffleModeEnabled = enabled

    // ========== GETTERS ==========

    fun getExoPlayer(): ExoPlayer? = exoPlayer
    fun getMediaSession(): androidx.media3.session.MediaSession? = mediaSession
    fun getMediaController(): androidx.media3.session.MediaController? = mediaController
}

// ========== PLAYBACK STATE ==========
sealed class PlaybackState {
    object IDLE : PlaybackState()
    object BUFFERING : PlaybackState()
    object PLAYING : PlaybackState()
    object PAUSED : PlaybackState()
    object COMPLETED : PlaybackState()
    data class ERROR(val message: String) : PlaybackState()
}

// ========== EXOPLAYER PROVIDER INTERFACE ==========
interface ExoPlayerProvider {
    fun getAudioSessionId(): Int
    fun observeAudioSessionId(callback: (Int) -> Unit)
}
package com.ytmusic.core.cast

import android.content.Context
import androidx.media3.session.MediaController
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.MediaQueueItem
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import com.google.android.gms.common.images.WebImage
import com.ytmusic.core.model.MusicItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.channels.Channel

/**
 * Chromecast integration using Google Cast SDK
 * Ported from ytm-rs chromecast.rs
 */
class CastManager(
    private val context: Context
) {

    private var castContext: CastContext? = null
    private var castSession: CastSession? = null
    private var remoteMediaClient: RemoteMediaClient? = null
    private var sessionListener: SessionManagerListener<CastSession>? = null
    private var connectionCallbacks = mutableListOf<(Boolean) -> Unit>()
    private var deviceListCallbacks = mutableListOf<(List<CastDevice>) -> Unit>()

    // Available cast devices
    private val _availableDevices = mutableListOf<CastDevice>()
    var availableDevices: List<CastDevice> = emptyList()

    init {
        initializeCast()
    }

    private fun initializeCast() {
        try {
            castContext = CastContext.getSharedInstance(context)
            sessionListener = object : SessionManagerListener<CastSession> {
                override fun onSessionStarting(session: CastSession?) {}
                override fun onSessionStarted(session: CastSession?, sessionId: String?) {
                    castSession = session
                    remoteMediaClient = session?.remoteMediaClient
                    notifyConnectionChanged(true)
                }
                override fun onSessionStartFailed(session: CastSession?, error: Int) {
                    notifyConnectionChanged(false)
                }
                override fun onSessionEnding(session: CastSession?) {}
                override fun onSessionEnded(session: CastSession?, error: Int) {
                    castSession = null
                    remoteMediaClient = null
                    notifyConnectionChanged(false)
                }
                override fun onSessionResuming(session: CastSession?, sessionId: String?) {}
                override fun onSessionResumed(session: CastSession?, wasSuspended: Boolean) {}
                override fun onSessionResumeFailed(session: CastSession?, error: Int) {}
                override fun onSessionSuspended(session: CastSession?, reason: Int) {}
            }
            castContext?.sessionManager?.addSessionManagerListener(sessionListener!!, CastSession::class.java)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /** Get list of available Cast devices */
    fun getAvailableDevices(): List<CastDevice> {
        val devices = mutableListOf<CastDevice>()
        castContext?.sessionManager?.getCastSessions()?.forEach { session ->
            val device = session.getCastDevice()
            if (device != null) {
                devices.add(CastDevice(
                    id = device.deviceId,
                    name = device.friendlyName,
                    model = device.modelName,
                    iconUrl = device.iconUrl?.toString(),
                    isConnected = session.isConnected()
                ))
            }
        }
        _availableDevices.clear()
        _availableDevices.addAll(devices)
        availableDevices = _availableDevices.toList()
        return availableDevices
    }

    /** Connect to a Cast device */
    fun connectToDevice(deviceId: String, onResult: (Boolean) -> Unit) {
        // Implementation would use CastContext to start session with specific device
        // This requires CastOptions with receiverApplicationId
        // For now, notify callbacks
        CoroutineScope(Dispatchers.IO).launch {
            // Actual implementation would use CastContext.getSharedInstance(context).sessionManager
            // .startSession(CastSession(...))
            onResult(false)
        }
    }

    /** Disconnect from current device */
    fun disconnect() {
        castSession?.let { session ->
            castContext?.sessionManager?.endCurrentSession(true)
        }
    }

    /** Load media on Cast device */
    fun loadMedia(
        item: MusicItem.Song,
        queue: List<MusicItem.Song> = emptyList(),
        startIndex: Int = 0,
        onResult: (Boolean) -> Unit
    ) {
        remoteMediaClient?.let { client ->
            val mediaInfo = buildMediaInfo(item)
            val queueItems = queue.map { buildQueueItem(it) }.toTypedArray()

            val loadOptions = com.google.android.gms.cast.framework.media.MediaLoadOptions.Builder()
                .setAutoplay(true)
                .setPlayPosition(0)
                .build()

            val queueLoadOptions = com.google.android.gms.cast.framework.media.MediaQueueLoadOptions.Builder()
                .setItems(queueItems)
                .setStartIndex(startIndex)
                .setRepeatMode(com.google.android.gms.cast.MediaQueue.REPEAT_MODE_OFF)
                .build()

            client.queueLoad(
                queueItems,
                startIndex,
                0,
                com.google.android.gms.cast.MediaQueue.REPEAT_MODE_OFF,
                null
            ).setResultCallback { status ->
                onResult(status.isSuccess)
            }
        } ?: onResult(false)
    }

    /** Play/Pause on Cast device */
    fun playPause() {
        remoteMediaClient?.let { client ->
            if (client.getMediaStatus()?.playerState == RemoteMediaClient.PLAYER_STATE_PLAYING) {
                client.pause()
            } else {
                client.play()
            }
        }
    }

    /** Seek on Cast device */
    fun seekTo(positionMs: Long) {
        remoteMediaClient?.seek(positionMs)
    }

    /** Set volume on Cast device */
    fun setVolume(volume: Float) {
        remoteMediaClient?.setStreamVolume(volume)
    }

    /** Get current playback state */
    fun getPlaybackState(): CastPlaybackState? {
        return remoteMediaClient?.let { client ->
            val status = client.getMediaStatus()
            status?.let {
                CastPlaybackState(
                    isPlaying = it.playerState == RemoteMediaClient.PLAYER_STATE_PLAYING,
                    position = it.streamPosition,
                    duration = it.mediaInfo?.streamDuration ?: 0,
                    volume = it.streamVolume
                )
            }
        }
    }

    private fun buildMediaInfo(item: MusicItem.Song): MediaInfo {
        val metadata = MediaMetadata(MediaMetadata.MEDIA_TYPE_MUSIC_TRACK)
        metadata.putString(MediaMetadata.KEY_TITLE, item.title)
        metadata.putString(MediaMetadata.KEY_ARTIST, item.artists.joinToString(", ") { it.name })
        item.album?.let { metadata.putString(MediaMetadata.KEY_ALBUM, it.name) }
        item.thumbnails.firstOrNull()?.let { thumb ->
            metadata.addImage(WebImage(android.net.Uri.parse(thumb.url)))
        }

        return MediaInfo.Builder(item.videoId.toString())
            .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
            .setContentType("audio/mp4")
            .setMetadata(metadata)
            .build()
    }

    private fun buildQueueItem(item: MusicItem.Song): MediaQueueItem {
        return MediaQueueItem.Builder(buildMediaInfo(item))
            .setAutoplay(true)
            .setPreloadTime(20.0)
            .build()
    }

    private fun notifyConnectionChanged(connected: Boolean) {
        connectionCallbacks.forEach { it(connected) }
    }

    fun onConnectionChanged(callback: (Boolean) -> Unit) {
        connectionCallbacks.add(callback)
    }

    fun onDeviceListChanged(callback: (List<CastDevice>) -> Unit) {
        deviceListCallbacks.add(callback)
    }

    fun release() {
        sessionListener?.let { castContext?.sessionManager?.removeSessionManagerListener(it) }
        castContext = null
    }
}

data class CastDevice(
    val id: String,
    val name: String,
    val model: String,
    val iconUrl: String?,
    val isConnected: Boolean
)

data class CastPlaybackState(
    val isPlaying: Boolean,
    val position: Long,
    val duration: Long,
    val volume: Float
)
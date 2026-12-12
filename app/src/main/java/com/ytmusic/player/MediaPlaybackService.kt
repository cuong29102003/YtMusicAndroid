package com.ytmusic.player

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleObserver
import androidx.lifecycle.OnLifecycleEvent
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.upstream.DefaultDataSource
import androidx.media3.exoplayer.upstream.DefaultHttpDataSource
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.MediaSessionServiceImpl
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

@UnstableApi
class MediaPlaybackService : MediaSessionService(), LifecycleObserver {

    private var exoPlayer: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var notificationId = 1001
    private var foreground = false

    override fun onCreate() {
        super.onCreate()
        initializePlayer()
        initializeMediaSession()
    }

    private fun initializePlayer() {
        exoPlayer = ExoPlayer.Builder(this)
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    private fun initializeMediaSession() {
        val token = SessionToken(this, ComponentName(this, MediaPlaybackService::class.java))
        mediaSession = MediaSession.Builder(this, exoPlayer!!)
            .setId(token)
            .setCallback(object : MediaSession.Callback() {
                override fun onAddMediaItems(controller: MediaSession.ControllerInfo, mediaItems: List<MediaItem>): ListenableFuture<MutableList<MediaItem>> {
                    return com.google.common.util.concurrent.Futures.immediateFuture(mediaItems.toMutableList())
                }
            })
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession {
        return mediaSession!!
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_PLAY) {
            play()
        } else if (intent?.action == ACTION_PAUSE) {
            pause()
        } else if (intent?.action == ACTION_NEXT) {
            next()
        } else if (intent?.action == ACTION_PREVIOUS) {
            previous()
        }
        return START_STICKY
    }

    @OnLifecycleEvent(Lifecycle.Event.ON_START)
    fun onStart() {
        updateNotification()
    }

    @OnLifecycleEvent(Lifecycle.Event.ON_STOP)
    fun onStop() {
        if (!foreground) {
            stopForeground(true)
        }
    }

    private fun play() {
        exoPlayer?.playWhenReady = true
        startForegroundIfNeeded()
    }

    private fun pause() {
        exoPlayer?.pause()
        updateNotification()
    }

    private fun next() {
        exoPlayer?.seekToNext()
    }

    private fun previous() {
        exoPlayer?.seekToPrevious()
    }

    fun setMediaItem(mediaItem: MediaItem) {
        val mediaSource = createMediaSource(mediaItem)
        exoPlayer?.setMediaSource(mediaSource)
        exoPlayer?.prepare()
    }

    private fun createMediaSource(mediaItem: MediaItem): MediaSource {
        val dataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("YtMusicAndroid/1.0")
            .setAllowCrossProtocolRedirects(true)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
        return mediaSourceFactory.createMediaSource(mediaItem)
    }

    private fun startForegroundIfNeeded() {
        if (!foreground) {
            val notification = createNotification()
            startForeground(notificationId, notification, FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            foreground = true
        }
    }

    private fun updateNotification() {
        val notification = createNotification()
        NotificationManagerCompat.from(this).notify(notificationId, notification)
    }

    private fun createNotification(): Notification {
        val metadata = exoPlayer?.currentMediaItem?.mediaMetadata
        val title = metadata?.title ?: "YouTube Music"
        val artist = metadata?.artist ?: ""
        val artUri = metadata?.artworkUri

        val playPauseAction = if (exoPlayer?.playWhenReady == true) {
            createAction(R.drawable.ic_pause, "Pause", ACTION_PAUSE)
        } else {
            createAction(R.drawable.ic_play, "Play", ACTION_PLAY)
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(artist)
            .setSmallIcon(R.drawable.ic_notification)
            .setLargeIcon(loadArtwork(artUri))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(exoPlayer?.playWhenReady == true)
            .addAction(createAction(R.drawable.ic_previous, "Previous", ACTION_PREVIOUS))
            .addAction(playPauseAction)
            .addAction(createAction(R.drawable.ic_next, "Next", ACTION_NEXT))
            .setStyle(androidx.media3.session.MediaStyleNotificationHelper.MediaStyle(exoPlayer!!)
                .setShowActionsInCompactView(0, 1, 2)
                .setMediaSession(mediaSession?.sessionToken))

        return builder.build()
    }

    private fun loadArtwork(uri: Uri?): Bitmap? {
        return try {
            if (uri != null) {
                BitmapFactory.decodeStream(contentResolver.openInputStream(uri))
            } else {
                BitmapFactory.decodeResource(resources, R.drawable.ic_launcher_foreground)
            }
        } catch (e: Exception) {
            BitmapFactory.decodeResource(resources, R.drawable.ic_launcher_foreground)
        }
    }

    private fun createAction(iconRes: Int, title: String, action: String): NotificationCompat.Action {
        val intent = Intent(this, MediaPlaybackService::class.java).setAction(action)
        val pendingIntent = PendingIntent.getService(
            this, action.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Action.Builder(
            androidx.core.graphics.drawable.IconCompat.createWithResource(this, iconRes),
            title,
            pendingIntent
        ).build()
    }

    override fun onDestroy() {
        mediaSession?.release()
        exoPlayer?.release()
        stopForeground(true)
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "YtMusicPlayback"
        const val ACTION_PLAY = "com.ytmusic.ACTION_PLAY"
        const val ACTION_PAUSE = "com.ytmusic.ACTION_PAUSE"
        const val ACTION_NEXT = "com.ytmusic.ACTION_NEXT"
        const val ACTION_PREVIOUS = "com.ytmusic.ACTION_PREVIOUS"
        const val FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK = 1
    }
}
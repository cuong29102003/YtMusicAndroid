package com.ytmusic.core.stream

import com.google.android.exoplayer2.C
import com.google.android.exoplayer2.Format
import com.google.android.exoplayer2.MediaItem
import com.google.android.exoplayer2.drm.DrmSessionManager
import com.google.android.exoplayer2.drm.FrameworkMediaDrm
import com.google.android.exoplayer2.drm.HttpMediaDrmCallback
import com.google.android.exoplayer2.mediacodec.MediaCodecSelector
import com.google.android.exoplayer2.source.MediaSource
import com.google.android.exoplayer2.source.ProgressiveMediaSource
import com.google.android.exoplayer2.source.dash.DashMediaSource
import com.google.android.exoplayer2.source.hls.HlsMediaSource
import com.google.android.exoplayer2.upstream.DataSource
import com.google.android.exoplayer2.upstream.DefaultDataSource
import com.google.android.exoplayer2.upstream.DefaultHttpDataSource
import com.google.android.exoplayer2.upstream.HttpDataSource
import com.google.android.exoplayer2.util.MimeTypes
import com.ytmusic.core.api.InnertubeApi
import com.ytmusic.core.api.PlayerResponse
import com.ytmusic.core.crypto.SignatureDecryptor
import com.ytmusic.core.model.Format
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Stream URL extraction and ExoPlayer MediaSource creation
 * Handles: HLS, DASH, progressive, adaptive formats, DRM
 */
class StreamExtractor(
    private val innertubeApi: InnertubeApi,
    private val context: android.content.Context
) {

    companion object {
        // ITAG quality mapping (from ytm-rs)
        private val AUDIO_ITAGS = mapOf(
            139 to "low",      // 48kbps opus
            140 to "medium",   // 128kbps aac
            141 to "high",     // 256kbps aac
            251 to "high",     // 160kbps opus
            250 to "medium",   // 70kbps opus
            249 to "low",      // 50kbps opus
            328 to "high",     // 256kbps aac (premium)
            327 to "medium",   // 128kbps aac
            326 to "low",      // 48kbps aac
        )

        private val VIDEO_ITAGS = mapOf(
            133 to "240p",
            134 to "360p",
            135 to "480p",
            136 to "720p",
            137 to "1080p",
            264 to "1440p",
            266 to "2160p",
            271 to "1440p60",
            272 to "2160p60",
            313 to "2160p",
            315 to "2160p60",
            330 to "144p",
            331 to "240p",
            332 to "360p",
            333 to "480p",
            334 to "720p",
            335 to "1080p",
            336 to "1440p",
            337 to "2160p",
            394 to "144p",
            395 to "240p",
            396 to "360p",
            397 to "480p",
            398 to "720p",
            399 to "1080p",
            400 to "1440p",
            401 to "2160p",
            402 to "4320p",
        )

        // Format preference order (best first)
        private val AUDIO_PREFERENCE = listOf(328, 141, 251, 140, 250, 139, 249, 327, 326)
        private val VIDEO_PREFERENCE = listOf(337, 315, 313, 271, 272, 266, 264, 137, 136, 135, 134, 133)
    }

    // ========== MAIN EXTRACTION ==========

    /** Get playable MediaItem for a video */
    suspend fun getMediaItem(videoId: String, preferAudioOnly: Boolean = true): MediaSource {
        val playerResponse = innertubeApi.getPlayer(videoId)
        val streamingData = playerResponse.streamingData
            ?: throw StreamExtractionException("No streaming data for $videoId")

        // Decrypt all signatures
        val formats = decryptFormats(streamingData.formats)
        val adaptiveFormats = decryptFormats(streamingData.adaptiveFormats)

        // Select best format
        val selectedFormat = if (preferAudioOnly) {
            selectBestAudio(adaptiveFormats) ?: selectBestAudio(formats)
                ?: throw StreamExtractionException("No audio format found")
        } else {
            selectBestVideoWithAudio(adaptiveFormats, formats)
                ?: selectBestAudio(adaptiveFormats) ?: selectBestAudio(formats)
                ?: throw StreamExtractionException("No playable format found")
        }

        return createMediaSource(selectedFormat, playerResponse)
    }

    /** Get all available formats with quality info */
    suspend fun getAllFormats(videoId: String): FormatList {
        val playerResponse = innertubeApi.getPlayer(videoId)
        val streamingData = playerResponse.streamingData
            ?: throw StreamExtractionException("No streaming data")

        val formats = decryptFormats(streamingData.formats)
        val adaptiveFormats = decryptFormats(streamingData.adaptiveFormats)

        return FormatList(
            audioOnly = formats.filter { it.mimeType.startsWith("audio/") } +
                       adaptiveFormats.filter { it.mimeType.startsWith("audio/") },
            videoOnly = adaptiveFormats.filter { it.mimeType.startsWith("video/") && it.audioChannels == null },
            combined = formats.filter { it.mimeType.startsWith("video/") && it.audioChannels != null },
            dashManifest = streamingData.dashManifestUrl,
            hlsManifest = streamingData.hlsManifestUrl
        )
    }

    // ========== FORMAT SELECTION ==========

    private fun selectBestAudio(formats: List<Format>): Format? {
        return AUDIO_PREFERENCE
            .mapNotNull { itag -> formats.firstOrNull { it.itag == itag } }
            .firstOrNull()
            ?: formats.filter { it.mimeType.startsWith("audio/") }
                .maxByOrNull { it.bitrate ?: 0 }
    }

    private fun selectBestVideoWithAudio(adaptive: List<Format>, progressive: List<Format>): Format? {
        // Try progressive first (has both audio+video)
        return progressive
            .filter { it.mimeType.startsWith("video/") && it.audioChannels != null }
            .maxByOrNull { VIDEO_PREFERENCE.indexOfFirst { it == it.itag }.let { if (it >= 0) -it else Int.MAX_VALUE } }
            ?: adaptive.filter { it.mimeType.startsWith("video/") && it.audioChannels != null }
                .maxByOrNull { VIDEO_PREFERENCE.indexOfFirst { it == it.itag }.let { if (it >= 0) -it else Int.MAX_VALUE } }
    }

    // ========== SIGNATURE DECRYPTION ==========

    private fun decryptFormats(formats: List<Format>): List<Format> {
        return formats.map { format ->
            if (format.signatureCipher != null) {
                val decryptedUrl = SignatureDecryptor.decryptSignatureCipher(
                    format.signatureCipher!!,
                    null // playerJsUrl - would fetch dynamically
                )
                format.copy(url = decryptedUrl)
            } else if (format.signature != null && format.url != null) {
                val decryptedSig = SignatureDecryptor.decryptSignature(format.signature!!, null)
                val url = format.url!! + "&signature=$decryptedSig"
                format.copy(url = url)
            } else {
                format
            }
        }.filter { it.url != null && it.url!!.isNotEmpty() }
    }

    // ========== MEDIA SOURCE CREATION ==========

    private fun createMediaSource(format: Format, playerResponse: PlayerResponse): MediaSource {
        val url = format.url!!
        val dataSourceFactory = buildDataSourceFactory()

        return when {
            url.contains(".m3u8") || format.container == "mpegts" -> {
                // HLS
                HlsMediaSource.Factory(dataSourceFactory).createMediaSource(MediaItem.fromUri(url))
            }
            url.contains(".mpd") || format.container == "dash" -> {
                // DASH
                DashMediaSource.Factory(dataSourceFactory).createMediaSource(MediaItem.fromUri(url))
            }
            format.mimeType.startsWith("audio/") || format.mimeType.startsWith("video/") -> {
                // Progressive
                ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(MediaItem.fromUri(url))
            }
            else -> {
                // Default to progressive
                ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(MediaItem.fromUri(url))
            }
        }
    }

    private fun buildDataSourceFactory(): DataSource.Factory {
        return DefaultHttpDataSource.Factory()
            .setUserAgent("YtMusicAndroid/1.0")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(20000)
            .setReadTimeoutMs(20000)
    }

    // ========== DRM (Widevine) ==========
    // For premium content - would need license server

    private fun createDrmSessionManager(): DrmSessionManager? {
        // Widevine for premium tracks
        return null // Implement if needed
    }

    // ========== DATA CLASSES ==========

    data class FormatList(
        val audioOnly: List<Format>,
        val videoOnly: List<Format>,
        val combined: List<Format>,
        val dashManifest: String?,
        val hlsManifest: String?
    ) {
        fun getBestAudio(): Format? = audioOnly.maxByOrNull { it.bitrate ?: 0 }
        fun getBestVideo(): Format? = combined.maxByOrNull { (it.width ?: 0) * (it.height ?: 0) }
    }

    data class StreamInfo(
        val videoId: String,
        val title: String,
        val author: String,
        val duration: Long,
        val thumbnails: List<String>,
        val formats: FormatList,
        val captions: List<CaptionTrack>,
        val lyrics: String?
    )

    data class CaptionTrack(
        val url: String,
        val language: String,
        val name: String,
        val kind: String
    )
}

class StreamExtractionException(message: String) : Exception(message)
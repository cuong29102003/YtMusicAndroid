package com.ytmusic.core.sponsorblock

import com.google.android.exoplayer2.C
import com.google.android.exoplayer2.ExoPlayer
import com.google.android.exoplayer2.MediaItem
import com.google.android.exoplayer2.source.ClippingMediaSource
import com.google.android.exoplayer2.source.MediaSource
import com.google.android.exoplayer2.source.MergingMediaSource
import com.google.android.exoplayer2.source.SingleSampleMediaSource
import com.google.android.exoplayer2.upstream.DataSource
import com.google.android.exoplayer2.upstream.DefaultHttpDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * SponsorBlock integration for skipping segments
 * Ported from ytm-rs sponsorblock.rs
 */
class SponsorBlockManager(
    private val client: OkHttpClient
) {

    companion object {
        private const val API_URL = "https://sponsor.ajay.app/api/skipSegments"
        private const val USER_AGENT = "YtMusicAndroid/1.0"
        // Categories to skip
        private val SKIP_CATEGORIES = setOf(
            "sponsor",
            "intro",
            "outro",
            "selfpromo",
            "preview",
            "filler",
            "interaction",
            "music_offtopic",
            "poi_highlight"
        )
    }

    /** Get skip segments for a video */
    suspend fun getSkipSegments(videoId: String): List<SponsorSegment> = withContext(Dispatchers.IO) {
        try {
            val url = "$API_URL?videoID=$videoId&categories=${SKIP_CATEGORIES.joinToString(",")}"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: return@withContext emptyList()
                if (!response.isSuccessful) return@withContext emptyList()

                val jsonArray = JSONArray(body)
                val segments = mutableListOf<SponsorSegment>()
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    val segment = SponsorSegment(
                        segment = obj.getInt("segment"),
                        startTime = obj.getDouble("startTime"),
                        endTime = obj.getDouble("endTime"),
                        category = obj.getString("category"),
                        votes = obj.getInt("votes"),
                        locked = obj.getInt("locked") == 1,
                        uuid = obj.getString("UUID")
                    )
                    if (segment.votes > 0 && segment.locked) {
                        segments.add(segment)
                    }
                }
                segments
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    /** Create a MediaSource that skips sponsor segments */
    fun createSkippingMediaSource(
        originalSource: MediaSource,
        segments: List<SponsorSegment>,
        exoPlayer: ExoPlayer
    ): MediaSource {
        if (segments.isEmpty()) return originalSource

        // Sort segments by start time
        val sortedSegments = segments.sortedBy { it.startTime }

        // Create clipping media sources for non-sponsor parts
        val clippingSources = mutableListOf<MediaSource>()
        var lastEnd = 0.0

        for (segment in sortedSegments) {
            if (segment.startTime > lastEnd) {
                // Add non-sponsored segment
                val startMs = (lastEnd * 1000).toLong()
                val endMs = (segment.startTime * 1000).toLong()
                clippingSources.add(
                    ClippingMediaSource(
                        originalSource,
                        startMs,
                        endMs
                    )
                )
            }
            lastEnd = segment.endTime
        }

        // Add final segment after last sponsor
        val duration = exoPlayer.duration
        if (duration != C.TIME_UNSET && lastEnd * 1000 < duration) {
            clippingSources.add(
                ClippingMediaSource(
                    originalSource,
                    (lastEnd * 1000).toLong(),
                    duration
                )
            )
        }

        return if (clippingSources.size == 1) {
            clippingSources[0]
        } else {
            MergingMediaSource(*clippingSources.toTypedArray())
        }
    }

    /** Submit a segment (for community contributions) */
    suspend fun submitSegment(
        videoId: String,
        startTime: Double,
        endTime: Double,
        category: String,
        userId: String
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val json = JSONObject().apply {
                put("videoID", videoId)
                put("startTime", startTime)
                put("endTime", endTime)
                put("category", category)
                put("userID", userId)
                put("userAgent", USER_AGENT)
            }

            val request = Request.Builder()
                .url("https://sponsor.ajay.app/api/skipSegments")
                .header("User-Agent", USER_AGENT)
                .header("Content-Type", "application/json")
                .post(json.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                response.isSuccessful
            }
        } catch (e: Exception) {
            false
        }
    }
}

data class SponsorSegment(
    val segment: Int,           // 0-based index
    val startTime: Double,      // seconds
    val endTime: Double,        // seconds
    val category: String,
    val votes: Int,
    val locked: Boolean,
    val uuid: String
) {
    val duration: Double = endTime - startTime
}

// Extension for RequestBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
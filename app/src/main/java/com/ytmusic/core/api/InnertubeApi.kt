package com.ytmusic.core.api

import com.google.gson.annotations.SerializedName
import com.ytmusic.core.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class InnertubeApi(
    private val client: OkHttpClient,
    private val context: InnertubeContext,
    private val config: InnertubeConfig
) {

    companion object {
        private const val BASE_URL = "https://music.youtube.com/youtubei/v1/"
        private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
    }

    // ========== BROWSE ==========
    suspend fun browse(browseId: String, params: String? = null): BrowseResponse {
        val body = JSONObject().apply {
            put("context", context.toJson())
            put("browseId", browseId)
            params?.let { put("params", it) }
        }
        return postJson("browse", body, BrowseResponse.serializer())
    }

    suspend fun browseContinuation(continuation: String): BrowseResponse {
        val body = JSONObject().apply {
            put("context", context.toJson())
            put("continuation", continuation)
        }
        return postJson("browse", body, BrowseResponse.serializer())
    }

    // ========== SEARCH ==========
    suspend fun search(query: String, params: String? = null, continuation: String? = null): SearchResponse {
        val body = JSONObject().apply {
            put("context", context.toJson())
            put("query", query)
            params?.let { put("params", it) }
            continuation?.let { put("continuation", it) }
        }
        return postJson("search", body, SearchResponse.serializer())
    }

    // ========== NEXT (Watch next / Radio) ==========
    suspend fun next(videoId: String, playlistId: String? = null, params: String? = null): NextResponse {
        val body = JSONObject().apply {
            put("context", context.toJson())
            put("videoId", videoId)
            playlistId?.let { put("playlistId", it) }
            params?.let { put("params", it) }
        }
        return postJson("next", body, NextResponse.serializer())
    }

    // ========== PLAYER (Get stream URLs) ==========
    suspend fun getPlayer(videoId: String, signatureTimestamp: Long? = null): PlayerResponse {
        val body = JSONObject().apply {
            put("context", context.toJson())
            put("videoId", videoId)
            put("playbackContext", JSONObject().apply {
                put("contentPlaybackContext", JSONObject().apply {
                    put("html5Preference", "HTML5_PREF_WANTS")
                    put("signatureTimestamp", signatureTimestamp ?: System.currentTimeMillis())
                })
            })
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }
        return postJson("player", body, PlayerResponse.serializer())
    }

    // ========== LOGIN / AUTH ==========
    suspend fun getAccountMenu(): AccountMenuResponse {
        val body = JSONObject().apply {
            put("context", context.toJson())
            put("browseId", "account")
        }
        return postJson("browse", body, AccountMenuResponse.serializer())
    }

    // ========== PLAYLIST ==========
    suspend fun getPlaylist(playlistId: String, continuation: String? = null): PlaylistResponse {
        val body = JSONObject().apply {
            put("context", context.toJson())
            put("browseId", "VL$playlistId")
            continuation?.let { put("continuation", it) }
        }
        return postJson("browse", body, PlaylistResponse.serializer())
    }

    // ========== LIBRARY ==========
    suspend fun getLibrary(libraryType: LibraryType, continuation: String? = null): LibraryResponse {
        val browseId = when (libraryType) {
            LibraryType.SONGS -> "LM"
            LibraryType.ALBUMS -> "AL"
            LibraryType.ARTISTS -> "AR"
            LibraryType.PLAYLISTS -> "PL"
            LibraryType.SUBSCRIPTIONS -> "SU"
        }
        val body = JSONObject().apply {
            put("context", context.toJson())
            put("browseId", browseId)
            continuation?.let { put("continuation", it) }
        }
        return postJson("browse", body, LibraryResponse.serializer())
    }

    // ========== HOME ==========
    suspend fun getHome(): HomeResponse {
        val body = JSONObject().apply {
            put("context", context.toJson())
            put("browseId", "FEmusic_home")
        }
        return postJson("browse", body, HomeResponse.serializer())
    }

    // ========== EXPLORE ==========
    suspend fun getExplore(params: String? = null): ExploreResponse {
        val body = JSONObject().apply {
            put("context", context.toJson())
            put("browseId", "FEmusic_explore")
            params?.let { put("params", it) }
        }
        return postJson("browse", body, ExploreResponse.serializer())
    }

    // ========== MOODS/GENRES ==========
    suspend fun getMoodsGenres(): MoodsGenresResponse {
        val body = JSONObject().apply {
            put("context", context.toJson())
            put("browseId", "FEmusic_moods_and_genres")
        }
        return postJson("browse", body, MoodsGenresResponse.serializer())
    }

    // ========== ARTIST ==========
    suspend fun getArtist(channelId: String, continuation: String? = null): ArtistResponse {
        val body = JSONObject().apply {
            put("context", context.toJson())
            put("browseId", channelId)
            continuation?.let { put("continuation", it) }
        }
        return postJson("browse", body, ArtistResponse.serializer())
    }

    // ========== ALBUM ==========
    suspend fun getAlbum(browseId: String, continuation: String? = null): AlbumResponse {
        val body = JSONObject().apply {
            put("context", context.toJson())
            put("browseId", browseId)
            continuation?.let { put("continuation", it) }
        }
        return postJson("browse", body, AlbumResponse.serializer())
    }

    // ========== LYRICS ==========
    suspend fun getLyrics(browseId: String): LyricsResponse {
        val body = JSONObject().apply {
            put("context", context.toJson())
            put("browseId", browseId)
        }
        return postJson("browse", body, LyricsResponse.serializer())
    }

    // ========== HTTP POST ==========
    private suspend fun <T> postJson(endpoint: String, body: JSONObject, parser: (JSONObject) -> T): T = withContext(Dispatchers.IO) {
        val url = "$BASE_URL$endpoint?key=${config.apiKey}&prettyPrint=false"
        val requestBody = body.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Content-Type", "application/json")
            .header("X-Goog-AuthUser", "0")
            .header("X-Goog-Visitor-Id", config.visitorId)
            .post(requestBody)
            .build()

        client.newCall(request).execute().use { response ->
            val responseBody = response.body?.string()
                ?: throw InnertubeException("Empty response from $endpoint")
            if (!response.isSuccessful) {
                throw InnertubeException("HTTP ${response.code}: $responseBody")
            }
            parser(JSONObject(responseBody))
        }
    }
}

// ========== CONTEXT ==========
data class InnertubeContext(
    val client: ClientContext = ClientContext(),
    val user: UserContext = UserContext(),
    val request: RequestContext = RequestContext(),
    val clickTracking: ClickTrackingContext = ClickTrackingContext()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("client", client.toJson())
        put("user", user.toJson())
        put("request", request.toJson())
        put("clickTracking", clickTracking.toJson())
    }
}

data class ClientContext(
    val clientName: String = "WEB_REMIX",
    val clientVersion: String = "1.20240101.01.00",
    val platform: String = "MOBILE",
    val osName: String = "Android",
    val osVersion: String = "14",
    val deviceMake: String = "Google",
    val deviceModel: String = "Pixel 8",
    val userAgent: String = USER_AGENT,
    val clientFormFactor: String = "PHONE",
    val configInfo: ConfigInfo = ConfigInfo(),
    val screenWidthPoints: Int = 393,
    val screenHeightPoints: Int = 851,
    val screenPixelDensity: Float = 2.75,
    val screenDensityFloat: Float = 2.75,
    val utcOffsetMinutes: Int = 420,
    val timeZone: String = "America/Los_Angeles",
    val browserName: String = "Chrome",
    val browserVersion: String = "120.0.0.0",
    val acceptHeader: String = "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
    val deviceExperimentId: String = "ChxOekUxTkRJMk5URXhOVEUyTURFNU1UQXhNVFkzTkRVMk1qSTJOdz09",
    val rolloutToken: String = "CJLr0oXc5JqDyAQ=",
    val enablePersistentPlayback: Boolean = true,
    val musicAppInfo: MusicAppInfo = MusicAppInfo(),
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("clientName", clientName)
        put("clientVersion", clientVersion)
        put("platform", platform)
        put("osName", osName)
        put("osVersion", osVersion)
        put("deviceMake", deviceMake)
        put("deviceModel", deviceModel)
        put("userAgent", userAgent)
        put("clientFormFactor", clientFormFactor)
        put("configInfo", configInfo.toJson())
        put("screenWidthPoints", screenWidthPoints)
        put("screenHeightPoints", screenHeightPoints)
        put("screenPixelDensity", screenPixelDensity)
        put("screenDensityFloat", screenDensityFloat)
        put("utcOffsetMinutes", utcOffsetMinutes)
        put("timeZone", timeZone)
        put("browserName", browserName)
        put("browserVersion", browserVersion)
        put("acceptHeader", acceptHeader)
        put("deviceExperimentId", deviceExperimentId)
        put("rolloutToken", rolloutToken)
        put("enablePersistentPlayback", enablePersistentPlayback)
        put("musicAppInfo", musicAppInfo.toJson())
    }
}

data class ConfigInfo(
    val appInstallData: String = "CJLr0oXc5JqDyAQ="
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("appInstallData", appInstallData)
    }
}

data class MusicAppInfo(
    val musicActivityMasterSwitch: String = "MUSIC_ACTIVITY_MASTER_SWITCH_ON",
    val pwaInstallabilityStatus: String = "PWA_INSTALLABILITY_STATUS_UNKNOWN",
    val musicAppType: String = "MUSIC_APP_TYPE_REMIX"
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("musicActivityMasterSwitch", musicActivityMasterSwitch)
        put("pwaInstallabilityStatus", pwaInstallabilityStatus)
        put("musicAppType", musicAppType)
    }
}

data class UserContext(
    val lockedSafetyMode: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("lockedSafetyMode", lockedSafetyMode)
    }
}

data class RequestContext(
    val useSsl: Boolean = true,
    val internalExperimentFlags: List<String> = emptyList(),
    val consistencyTokenJars: List<ConsistencyTokenJar> = emptyList()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("useSsl", useSsl)
        put("internalExperimentFlags", internalExperimentFlags)
        put("consistencyTokenJars", JSONArray(consistencyTokenJars.map { it.toJson() }))
    }
}

data class ConsistencyTokenJar(
    val token: String,
    val context: String
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("token", token)
        put("context", context)
    }
}

data class ClickTrackingContext(
    val clickTrackingParams: String = "CJLr0oXc5JqDyAQ="
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("clickTrackingParams", clickTrackingParams)
    }
}

// ========== CONFIG ==========
data class InnertubeConfig(
    val apiKey: String = "AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8",
    val visitorId: String = "CgtDbUwtSGhXc3RDSiITCgJSVBICGgJSVBICGgJSVBICGgJSVBI="
)

// ========== EXCEPTIONS ==========
class InnertubeException(message: String) : Exception(message)
class SignatureDecryptionException(message: String) : Exception(message)
class StreamExtractionException(message: String) : Exception(message)

// ========== RESPONSE PARSERS ==========
// These will be implemented in separate parser files
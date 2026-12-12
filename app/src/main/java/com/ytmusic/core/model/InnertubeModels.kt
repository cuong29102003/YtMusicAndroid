package com.ytmusic.core.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.*

// ========== BASE RESPONSE ==========
sealed class InnertubeResponse {
    data class Error(
        val code: Int,
        val message: String,
        val errors: List<ErrorDetail>
    ) : InnertubeResponse()

    data class ErrorDetail(
        val message: String,
        val domain: String,
        val reason: String,
        val location: String,
        val locationType: String
    )
}

fun JSONObject.getErrorOrNull(): InnertubeResponse.Error? {
    return if (has("error")) {
        val error = getJSONObject("error")
        InnertubeResponse.Error(
            code = error.getInt("code"),
            message = error.getString("message"),
            errors = error.optJSONArray("errors")?.let { arr ->
                (0 until arr.length()).map { arr.getJSONObject(it) }.map {
                    InnertubeResponse.ErrorDetail(
                        message = it.getString("message"),
                        domain = it.getString("domain"),
                        reason = it.getString("reason"),
                        location = it.optString("location", ""),
                        locationType = it.optString("locationType", "")
                    )
                }
            } ?: emptyList()
        )
    } else null
}

// ========== BROWSE RESPONSE ==========
data class BrowseResponse(
    val header: Header?,
    val contents: JSONObject?,
    val onResponseReceivedCommands: List<JSONObject>,
    val trackingParams: String?,
    val error: InnertubeResponse.Error?
) {
    companion object {
        fun serializer(json: JSONObject): BrowseResponse {
            return BrowseResponse(
                header = json.optJSONObject("header")?.let { Header.serializer(it) },
                contents = json.optJSONObject("contents"),
                onResponseReceivedCommands = json.optJSONArray("onResponseReceivedCommands")?.let {
                    (0 until it.length()).map { it.getJSONObject(it) }
                } ?: emptyList(),
                trackingParams = json.optString("trackingParams", null),
                error = json.getErrorOrNull()
            )
        }
    }
}

// ========== HEADER ==========
data class Header(
    val pageTitle: String?,
    val browseId: String?,
    val menu: JSONObject?,
    val title: String?,
    val subtitle: String?,
    val thumbnails: List<Thumbnail>
) {
    companion object {
        fun serializer(json: JSONObject): Header = Header(
            pageTitle = json.optString("pageTitle", null),
            browseId = json.optString("browseId", null),
            menu = json.optJSONObject("menu"),
            title = json.optString("title", null),
            subtitle = json.optString("subtitle", null),
            thumbnails = json.optJSONArray("thumbnails")?.let {
                (0 until it.length()).map { Thumbnail.serializer(it.getJSONObject(it)) }
            } ?: emptyList()
        )
    }
}

// ========== THUMBNAIL ==========
data class Thumbnail(
    val url: String,
    val width: Int,
    val height: Int
) {
    companion object {
        fun serializer(json: JSONObject): Thumbnail = Thumbnail(
            url = json.getString("url"),
            width = json.getInt("width"),
            height = json.getInt("height")
        )
    }
}

// ========== MUSIC ITEM (Song/Video/Album/Playlist/Artist) ==========
sealed class MusicItem {
    abstract val id: String
    abstract val title: String
    abstract val thumbnails: List<Thumbnail>

    data class Song(
        override val id: String,
        override val title: String,
        val videoId: String,
        val artists: List<Artist>,
        val album: Album?,
        val duration: Duration,
        val thumbnails: List<Thumbnail>,
        val isExplicit: Boolean,
        val playCount: String?,
        val year: Int?,
        val likeStatus: String,
        val feedbackTokens: FeedbackTokens,
        val playlistId: String?,
        val setVideoId: String?
    ) : MusicItem()

    data class Video(
        override val id: String,
        override val title: String,
        val videoId: String,
        val author: String,
        val authorId: String,
        val duration: Duration,
        val thumbnails: List<Thumbnail>,
        val viewCount: String,
        val publishedTime: String,
        val isLive: Boolean
    ) : MusicItem()

    data class Album(
        override val id: String,
        override val title: String,
        val browseId: String,
        val artists: List<Artist>,
        val year: Int?,
        val type: String,
        val thumbnails: List<Thumbnail>,
        val trackCount: Int?
    ) : MusicItem()

    data class Playlist(
        override val id: String,
        override val title: String,
        val browseId: String,
        val author: String,
        val authorId: String,
        val thumbnails: List<Thumbnail>,
        val trackCount: Int?,
        val duration: String?
    ) : MusicItem()

    data class Artist(
        override val id: String,
        override val title: String,
        val browseId: String,
        val thumbnails: List<Thumbnail>,
        val subscriberCount: String?
    ) : MusicItem()
}

// ========== ARTIST ==========
data class Artist(
    val id: String,
    val name: String,
    val browseId: String,
    val thumbnails: List<Thumbnail>,
    val subscriberCount: String?
)

// ========== ALBUM ==========
data class Album(
    val id: String,
    val name: String,
    val browseId: String,
    val thumbnails: List<Thumbnail>,
    val year: Int?,
    val type: String
)

// ========== DURATION ==========
data class Duration(
    val totalSeconds: Int,
    val text: String
) {
    companion object {
        fun fromSeconds(seconds: Int): Duration = Duration(seconds, format(seconds))
        fun fromText(text: String): Duration = Duration(parse(text), text)

        private fun parse(text: String): Int {
            val parts = text.split(":").map { it.toInt() }
            return when (parts.size) {
                2 -> parts[0] * 60 + parts[1]
                3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
                else -> 0
            }
        }

        private fun format(seconds: Int): String {
            val h = seconds / 3600
            val m = (seconds % 3600) / 60
            val s = seconds % 60
            return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%d:%02d", m, s)
        }
    }
}

// ========== FEEDBACK TOKENS ==========
data class FeedbackTokens(
    val add: String?,
    val remove: String?
)

// ========== SEARCH RESPONSE ==========
data class SearchResponse(
    val contents: JSONObject?,
    val refinements: List<SearchRefinement>,
    val error: InnertubeResponse.Error?
) {
    companion object {
        fun serializer(json: JSONObject): SearchResponse = SearchResponse(
            contents = json.optJSONObject("contents"),
            refinements = json.optJSONArray("refinements")?.let {
                (0 until it.length()).map { SearchRefinement.serializer(it.getJSONObject(it)) }
            } ?: emptyList(),
            error = json.getErrorOrNull()
        )
    }
}

data class SearchRefinement(
    val title: String,
    val params: String
) {
    companion object {
        fun serializer(json: JSONObject): SearchRefinement = SearchRefinement(
            title = json.getString("title"),
            params = json.getString("params")
        )
    }
}

// ========== NEXT RESPONSE ==========
data class NextResponse(
    val contents: JSONObject?,
    val error: InnertubeResponse.Error?
) {
    companion object {
        fun serializer(json: JSONObject): NextResponse = NextResponse(
            contents = json.optJSONObject("contents"),
            error = json.getErrorOrNull()
        )
    }
}

// ========== PLAYER RESPONSE ==========
data class PlayerResponse(
    val videoDetails: VideoDetails,
    val streamingData: StreamingData?,
    val playabilityStatus: PlayabilityStatus,
    val captions: Captions?,
    val storyline: Storyline?,
    val microformat: Microformat?,
    val error: InnertubeResponse.Error?
) {
    companion object {
        fun serializer(json: JSONObject): PlayerResponse = PlayerResponse(
            videoDetails = VideoDetails.serializer(json.getJSONObject("videoDetails")),
            streamingData = json.optJSONObject("streamingData")?.let { StreamingData.serializer(it) },
            playabilityStatus = PlayabilityStatus.serializer(json.getJSONObject("playabilityStatus")),
            captions = json.optJSONObject("captions")?.let { Captions.serializer(it) },
            storyline = json.optJSONObject("storyline")?.let { Storyline.serializer(it) },
            microformat = json.optJSONObject("microformat")?.let { Microformat.serializer(it) },
            error = json.getErrorOrNull()
        )
    }
}

data class VideoDetails(
    val videoId: String,
    val title: String,
    val author: String,
    val channelId: String,
    val shortDescription: String,
    val lengthSeconds: String,
    val keywords: List<String>,
    val thumbnails: List<Thumbnail>,
    val isLiveContent: Boolean,
    val isOwnerViewing: Boolean,
    val isCrawlable: Boolean,
    val viewCount: String,
    val category: String,
    val publishDate: String,
    val allowRatings: Boolean,
    val averageRating: Double
) {
    companion object {
        fun serializer(json: JSONObject): VideoDetails = VideoDetails(
            videoId = json.getString("videoId"),
            title = json.getString("title"),
            author = json.getString("author"),
            channelId = json.getString("channelId"),
            shortDescription = json.getString("shortDescription"),
            lengthSeconds = json.getString("lengthSeconds"),
            keywords = json.optJSONArray("keywords")?.let { (0 until it.length()).map { it.getString(it) } } ?: emptyList(),
            thumbnails = json.getJSONArray("thumbnails").let { (0 until it.length()).map { Thumbnail.serializer(it.getJSONObject(it)) } },
            isLiveContent = json.getBoolean("isLiveContent"),
            isOwnerViewing = json.getBoolean("isOwnerViewing"),
            isCrawlable = json.getBoolean("isCrawlable"),
            viewCount = json.getString("viewCount"),
            category = json.getString("category"),
            publishDate = json.getString("publishDate"),
            allowRatings = json.getBoolean("allowRatings"),
            averageRating = json.getDouble("averageRating")
        )
    }
}

data class StreamingData(
    val expiresInSeconds: String,
    val formats: List<Format>,
    val adaptiveFormats: List<Format>,
    val dashManifestUrl: String?,
    val hlsManifestUrl: String?
) {
    companion object {
        fun serializer(json: JSONObject): StreamingData = StreamingData(
            expiresInSeconds = json.getString("expiresInSeconds"),
            formats = json.optJSONArray("formats")?.let { (0 until it.length()).map { Format.serializer(it.getJSONObject(it)) } } ?: emptyList(),
            adaptiveFormats = json.optJSONArray("adaptiveFormats")?.let { (0 until it.length()).map { Format.serializer(it.getJSONObject(it)) } } ?: emptyList(),
            dashManifestUrl = json.optString("dashManifestUrl", null),
            hlsManifestUrl = json.optString("hlsManifestUrl", null)
        )
    }
}

data class Format(
    val itag: Int,
    val url: String?,
    val mimeType: String,
    val bitrate: Int?,
    val width: Int?,
    val height: Int?,
    val initRange: Range?,
    val indexRange: Range?,
    val lastModified: String?,
    val contentLength: String?,
    val quality: String,
    val projectionType: String,
    val container: String,
    val codec: String,
    val audioQuality: String?,
    val audioSampleRate: String?,
    val audioChannels: Int?,
    val loudnessDb: Double?,
    val signatureCipher: String?,
    val signature: String?,
    val isDrc: Boolean?
) {
    companion object {
        fun serializer(json: JSONObject): Format = Format(
            itag = json.getInt("itag"),
            url = json.optString("url", null),
            mimeType = json.getString("mimeType"),
            bitrate = json.optInt("bitrate", 0).takeIf { it > 0 },
            width = json.optInt("width", 0).takeIf { it > 0 },
            height = json.optInt("height", 0).takeIf { it > 0 },
            initRange = json.optJSONObject("initRange")?.let { Range.serializer(it) },
            indexRange = json.optJSONObject("indexRange")?.let { Range.serializer(it) },
            lastModified = json.optString("lastModified", null),
            contentLength = json.optString("contentLength", null),
            quality = json.getString("quality"),
            projectionType = json.getString("projectionType"),
            container = extractContainer(json.getString("mimeType")),
            codec = extractCodec(json.getString("mimeType")),
            audioQuality = json.optString("audioQuality", null),
            audioSampleRate = json.optString("audioSampleRate", null),
            audioChannels = json.optInt("audioChannels", 0).takeIf { it > 0 },
            loudnessDb = json.optDouble("loudnessDb", 0.0).takeIf { it != 0.0 },
            signatureCipher = json.optString("signatureCipher", null),
            signature = json.optString("signature", null),
            isDrc = json.optBoolean("isDrc", false)
        )
    }

    private fun extractContainer(mimeType: String): String = mimeType.split("/").getOrElse(1) { "" }.split(";")[0]
    private fun extractCodec(mimeType: String): String = mimeType.split("codecs=").getOrElse(1) { "" }.split(";")[0].replace("\"", "")
}

data class Range(
    val start: String,
    val end: String
) {
    companion object {
        fun serializer(json: JSONObject): Range = Range(
            start = json.getString("start"),
            end = json.getString("end")
        )
    }
}

data class PlayabilityStatus(
    val status: String,
    val reason: String?,
    val playableInEmbed: Boolean,
    val miniplayer: Miniplayer?,
    val contextParams: String?
) {
    companion object {
        fun serializer(json: JSONObject): PlayabilityStatus = PlayabilityStatus(
            status = json.getString("status"),
            reason = json.optString("reason", null),
            playableInEmbed = json.getBoolean("playableInEmbed"),
            miniplayer = json.optJSONObject("miniplayer")?.let { Miniplayer.serializer(it) },
            contextParams = json.optString("contextParams", null)
        )
    }
}

data class Miniplayer(
    val miniplayerRenderer: JSONObject?
) {
    companion object {
        fun serializer(json: JSONObject): Miniplayer = Miniplayer(
            miniplayerRenderer = json.optJSONObject("miniplayerRenderer")
        )
    }
}

data class Captions(
    val playerCaptionsTracklistRenderer: PlayerCaptionsTracklistRenderer?
) {
    companion object {
        fun serializer(json: JSONObject): Captions = Captions(
            playerCaptionsTracklistRenderer = json.optJSONObject("playerCaptionsTracklistRenderer")?.let { PlayerCaptionsTracklistRenderer.serializer(it) }
        )
    }
}

data class PlayerCaptionsTracklistRenderer(
    val captionTracks: List<CaptionTrack>,
    val defaultAudioTrackIndex: Int?,
    val translationLanguages: List<TranslationLanguage>?
) {
    companion object {
        fun serializer(json: JSONObject): PlayerCaptionsTracklistRenderer = PlayerCaptionsTracklistRenderer(
            captionTracks = json.optJSONArray("captionTracks")?.let { (0 until it.length()).map { CaptionTrack.serializer(it.getJSONObject(it)) } } ?: emptyList(),
            defaultAudioTrackIndex = json.optInt("defaultAudioTrackIndex", -1).takeIf { it >= 0 },
            translationLanguages = json.optJSONArray("translationLanguages")?.let { (0 until it.length()).map { TranslationLanguage.serializer(it.getJSONObject(it)) } }
        )
    }
}

data class CaptionTrack(
    val baseUrl: String,
    val name: CaptionName,
    val vssId: String,
    val languageCode: String,
    val kind: String,
    val isTranslatable: Boolean
) {
    companion object {
        fun serializer(json: JSONObject): CaptionTrack = CaptionTrack(
            baseUrl = json.getString("baseUrl"),
            name = CaptionName.serializer(json.getJSONObject("name")),
            vssId = json.getString("vssId"),
            languageCode = json.getString("languageCode"),
            kind = json.getString("kind"),
            isTranslatable = json.getBoolean("isTranslatable")
        )
    }
}

data class CaptionName(
    val simpleText: String,
    val runs: List<JSONObject>?
) {
    companion object {
        fun serializer(json: JSONObject): CaptionName = CaptionName(
            simpleText = json.getString("simpleText"),
            runs = json.optJSONArray("runs")?.let { (0 until it.length()).map { it.getJSONObject(it) } }
        )
    }
}

data class TranslationLanguage(
    val languageCode: String,
    val languageName: CaptionName
) {
    companion object {
        fun serializer(json: JSONObject): TranslationLanguage = TranslationLanguage(
            languageCode = json.getString("languageCode"),
            languageName = CaptionName.serializer(json.getJSONObject("languageName"))
        )
    }
}

data class Storyline(
    val playerStorylineRenderer: JSONObject?
) {
    companion object {
        fun serializer(json: JSONObject): Storyline = Storyline(
            playerStorylineRenderer = json.optJSONObject("playerStorylineRenderer")
        )
    }
}

data class Microformat(
    val playerMicroformatRenderer: PlayerMicroformatRenderer?
) {
    companion object {
        fun serializer(json: JSONObject): Microformat = Microformat(
            playerMicroformatRenderer = json.optJSONObject("playerMicroformatRenderer")?.let { PlayerMicroformatRenderer.serializer(it) }
        )
    }
}

data class PlayerMicroformatRenderer(
    val videoId: String,
    val title: String,
    val description: String,
    val lengthSeconds: String,
    val ownerChannelName: String,
    val ownerProfileUrl: String,
    val externalChannelId: String,
    val publishDate: String,
    val uploadDate: String,
    val category: String,
    val isFamilySafe: Boolean,
    val availableCountries: List<String>?,
    val isUnlisted: Boolean,
    val hasYpcMetadata: Boolean,
    val viewCount: String,
    val likeCount: String?,
    val categoryId: String
) {
    companion object {
        fun serializer(json: JSONObject): PlayerMicroformatRenderer = PlayerMicroformatRenderer(
            videoId = json.getString("videoId"),
            title = json.getString("title"),
            description = json.getString("description"),
            lengthSeconds = json.getString("lengthSeconds"),
            ownerChannelName = json.getString("ownerChannelName"),
            ownerProfileUrl = json.getString("ownerProfileUrl"),
            externalChannelId = json.getString("externalChannelId"),
            publishDate = json.getString("publishDate"),
            uploadDate = json.getString("uploadDate"),
            category = json.getString("category"),
            isFamilySafe = json.getBoolean("isFamilySafe"),
            availableCountries = json.optJSONArray("availableCountries")?.let { (0 until it.length()).map { it.getString(it) } },
            isUnlisted = json.getBoolean("isUnlisted"),
            hasYpcMetadata = json.getBoolean("hasYpcMetadata"),
            viewCount = json.getString("viewCount"),
            likeCount = json.optString("likeCount", null),
            categoryId = json.getString("categoryId")
        )
    }
}

// ========== PLAYLIST RESPONSE ==========
data class PlaylistResponse(
    val header: Header?,
    val contents: JSONObject?,
    val error: InnertubeResponse.Error?
) {
    companion object {
        fun serializer(json: JSONObject): PlaylistResponse = PlaylistResponse(
            header = json.optJSONObject("header")?.let { Header.serializer(it) },
            contents = json.optJSONObject("contents"),
            error = json.getErrorOrNull()
        )
    }
}

// ========== LIBRARY RESPONSE ==========
data class LibraryResponse(
    val header: Header?,
    val contents: JSONObject?,
    val error: InnertubeResponse.Error?
) {
    companion object {
        fun serializer(json: JSONObject): LibraryResponse = LibraryResponse(
            header = json.optJSONObject("header")?.let { Header.serializer(it) },
            contents = json.optJSONObject("contents"),
            error = json.getErrorOrNull()
        )
    }
}

enum class LibraryType { SONGS, ALBUMS, ARTISTS, PLAYLISTS, SUBSCRIPTIONS }

// ========== HOME RESPONSE ==========
data class HomeResponse(
    val contents: JSONObject?,
    val error: InnertubeResponse.Error?
) {
    companion object {
        fun serializer(json: JSONObject): HomeResponse = HomeResponse(
            contents = json.optJSONObject("contents"),
            error = json.getErrorOrNull()
        )
    }
}

// ========== EXPLORE RESPONSE ==========
data class ExploreResponse(
    val contents: JSONObject?,
    val error: InnertubeResponse.Error?
) {
    companion object {
        fun serializer(json: JSONObject): ExploreResponse = ExploreResponse(
            contents = json.optJSONObject("contents"),
            error = json.getErrorOrNull()
        )
    }
}

// ========== MOODS/GENRES ==========
data class MoodsGenresResponse(
    val contents: JSONObject?,
    val error: InnertubeResponse.Error?
) {
    companion object {
        fun serializer(json: JSONObject): MoodsGenresResponse = MoodsGenresResponse(
            contents = json.optJSONObject("contents"),
            error = json.getErrorOrNull()
        )
    }
}

// ========== ARTIST RESPONSE ==========
data class ArtistResponse(
    val header: Header?,
    val contents: JSONObject?,
    val error: InnertubeResponse.Error?
) {
    companion object {
        fun serializer(json: JSONObject): ArtistResponse = ArtistResponse(
            header = json.optJSONObject("header")?.let { Header.serializer(it) },
            contents = json.optJSONObject("contents"),
            error = json.getErrorOrNull()
        )
    }
}

// ========== ALBUM RESPONSE ==========
data class AlbumResponse(
    val header: Header?,
    val contents: JSONObject?,
    val error: InnertubeResponse.Error?
) {
    companion object {
        fun serializer(json: JSONObject): AlbumResponse = AlbumResponse(
            header = json.optJSONObject("header")?.let { Header.serializer(it) },
            contents = json.optJSONObject("contents"),
            error = json.getErrorOrNull()
        )
    }
}

// ========== LYRICS RESPONSE ==========
data class LyricsResponse(
    val header: Header?,
    val contents: JSONObject?,
    val error: InnertubeResponse.Error?
) {
    companion object {
        fun serializer(json: JSONObject): LyricsResponse = LyricsResponse(
            header = json.optJSONObject("header")?.let { Header.serializer(it) },
            contents = json.optJSONObject("contents"),
            error = json.getErrorOrNull()
        )
    }
}

// ========== ACCOUNT MENU ==========
data class AccountMenuResponse(
    val header: Header?,
    val contents: JSONObject?,
    val error: InnertubeResponse.Error?
) {
    companion object {
        fun serializer(json: JSONObject): AccountMenuResponse = AccountMenuResponse(
            header = json.optJSONObject("header")?.let { Header.serializer(it) },
            contents = json.optJSONObject("contents"),
            error = json.getErrorOrNull()
        )
    }
}
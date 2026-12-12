package com.ytmusic.core.parser

import com.ytmusic.core.model.*
import org.json.JSONArray
import org.json.JSONObject

/**
 * Parse Innertube browse/search responses into typed MusicItem models
 * Ported from ytm-rs parser logic
 */
object BrowseParser {

    // ========== MAIN ENTRY POINTS ==========

    fun parseBrowseResponse(json: JSONObject): ParseResult {
        val contents = json.optJSONObject("contents")
        val header = json.optJSONObject("header")?.let { HeaderParser.parse(it) }
        val error = json.getErrorOrNull()

        val items = contents?.let { parseContents(it) } ?: emptyList()

        return ParseResult(items = items, header = header, error = error)
    }

    fun parseSearchResponse(json: JSONObject): ParseResult {
        val contents = json.optJSONObject("contents")
        val items = contents?.let { parseContents(it) } ?: emptyList()
        val error = json.getErrorOrNull()
        return ParseResult(items = items, error = error)
    }

    fun parseNextResponse(json: JSONObject): ParseResult {
        val contents = json.optJSONObject("contents")
        val items = contents?.let { parseContents(it) } ?: emptyList()
        val error = json.getErrorOrNull()
        return ParseResult(items = items, error = error)
    }

    fun parseHomeResponse(json: JSONObject): HomeParseResult {
        val contents = json.optJSONObject("contents")
        val sections = contents?.let { parseHomeSections(it) } ?: emptyList()
        val error = json.getErrorOrNull()
        return HomeParseResult(sections = sections, error = error)
    }

    fun parseExploreResponse(json: JSONObject): ParseResult {
        val contents = json.optJSONObject("contents")
        val items = contents?.let { parseContents(it) } ?: emptyList()
        val error = json.getErrorOrNull()
        return ParseResult(items = items, error = error)
    }

    fun parsePlaylistResponse(json: JSONObject): PlaylistParseResult {
        val header = json.optJSONObject("header")?.let { HeaderParser.parse(it) }
        val contents = json.optJSONObject("contents")
        val tracks = contents?.let { parsePlaylistTracks(it) } ?: emptyList()
        val error = json.getErrorOrNull()
        return PlaylistParseResult(tracks = tracks, header = header, error = error)
    }

    fun parseLibraryResponse(json: JSONObject): ParseResult {
        val contents = json.optJSONObject("contents")
        val items = contents?.let { parseContents(it) } ?: emptyList()
        val error = json.getErrorOrNull()
        return ParseResult(items = items, error = error)
    }

    fun parseArtistResponse(json: JSONObject): ArtistParseResult {
        val header = json.optJSONObject("header")?.let { HeaderParser.parse(it) }
        val contents = json.optJSONObject("contents")
        val sections = contents?.let { parseArtistSections(it) } ?: emptyList()
        val error = json.getErrorOrNull()
        return ArtistParseResult(sections = sections, header = header, error = error)
    }

    fun parseAlbumResponse(json: JSONObject): AlbumParseResult {
        val header = json.optJSONObject("header")?.let { HeaderParser.parse(it) }
        val contents = json.optJSONObject("contents")
        val tracks = contents?.let { parseAlbumTracks(it) } ?: emptyList()
        val error = json.getErrorOrNull()
        return AlbumParseResult(tracks = tracks, header = header, error = error)
    }

    // ========== CONTENTS PARSING ==========

    private fun parseContents(json: JSONObject): List<MusicItem> {
        val items = mutableListOf<MusicItem>()

        // Single column tab (most common)
        json.optJSONArray("tabs")?.let { tabs ->
            for (i in 0 until tabs.length()) {
                val tab = tabs.getJSONObject(i)
                val tabContent = tab.optJSONObject("tabRenderer")?.optJSONObject("content")
                tabContent?.let { items.addAll(parseSectionListRenderer(it)) }
            }
        }

        // Direct section list
        json.optJSONObject("sectionListRenderer")?.let {
            items.addAll(parseSectionListRenderer(it))
        }

        // Grid
        json.optJSONObject("gridRenderer")?.let {
            items.addAll(parseGridRenderer(it))
        }

        // Carousel
        json.optJSONObject("carouselRenderer")?.let {
            items.addAll(parseCarouselRenderer(it))
        }

        // Music shelf
        json.optJSONObject("musicShelfRenderer")?.let {
            items.addAll(parseMusicShelfRenderer(it))
        }

        // Two column browse results
        json.optJSONObject("twoColumnBrowseResultsRenderer")?.let {
            val tabs = it.optJSONArray("tabs")
            tabs?.let { t ->
                for (j in 0 until t.length()) {
                    val tab = t.getJSONObject(j)
                    val tabContent = tab.optJSONObject("tabRenderer")?.optJSONObject("content")
                    tabContent?.let { items.addAll(parseContents(it)) }
                }
            }
        }

        return items
    }

    private fun parseSectionListRenderer(json: JSONObject): List<MusicItem> {
        val items = mutableListOf<MusicItem>()
        val contents = json.optJSONArray("contents")
        contents?.let { arr ->
            for (i in 0 until arr.length()) {
                val section = arr.getJSONObject(i)
                val itemSection = section.optJSONObject("itemSectionRenderer")
                val content = itemSection?.optJSONArray("contents")
                content?.let { c ->
                    for (j in 0 until c.length()) {
                        val renderer = c.getJSONObject(j)
                        parseRenderer(renderer)?.let { items.add(it) }
                    }
                }
            }
        }
        return items
    }

    private fun parseGridRenderer(json: JSONObject): List<MusicItem> {
        val items = mutableListOf<MusicItem>()
        val itemsArr = json.optJSONArray("items")
        itemsArr?.let { arr ->
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                parseRenderer(item)?.let { items.add(it) }
            }
        }
        return items
    }

    private fun parseCarouselRenderer(json: JSONObject): List<MusicItem> {
        val items = mutableListOf<MusicItem>()
        val contents = json.optJSONArray("contents")
        contents?.let { arr ->
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                parseRenderer(item)?.let { items.add(it) }
            }
        }
        return items
    }

    private fun parseMusicShelfRenderer(json: JSONObject): List<MusicItem> {
        val items = mutableListOf<MusicItem>()
        val contents = json.optJSONArray("contents")
        contents?.let { arr ->
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                parseRenderer(item)?.let { items.add(it) }
            }
        }
        return items
    }

    // ========== RENDERER PARSING ==========

    private fun parseRenderer(json: JSONObject): MusicItem? {
        return when {
            json.has("musicResponsiveListItemRenderer") ->
                parseMusicResponsiveListItem(json.getJSONObject("musicResponsiveListItemRenderer"))
            json.has("musicTwoRowItemRenderer") ->
                parseMusicTwoRowItem(json.getJSONObject("musicTwoRowItemRenderer"))
            json.has("musicPlaylistRenderer") ->
                parseMusicPlaylist(json.getJSONObject("musicPlaylistRenderer"))
            json.has("musicAlbumRenderer") ->
                parseMusicAlbum(json.getJSONObject("musicAlbumRenderer"))
            json.has("musicArtistRenderer") ->
                parseMusicArtist(json.getJSONObject("musicArtistRenderer"))
            json.has("musicVideoRenderer") ->
                parseMusicVideo(json.getJSONObject("musicVideoRenderer"))
            json.has("radioRenderer") ->
                parseRadio(json.getJSONObject("radioRenderer"))
            json.has("playlistRenderer") ->
                parsePlaylistRenderer(json.getJSONObject("playlistRenderer"))
            json.has("albumRenderer") ->
                parseAlbumRenderer(json.getJSONObject("albumRenderer"))
            json.has("artistRenderer") ->
                parseArtistRenderer(json.getJSONObject("artistRenderer"))
            json.has("videoRenderer") ->
                parseVideoRenderer(json.getJSONObject("videoRenderer"))
            else -> null
        }
    }

    // ========== SPECIFIC RENDERERS ==========

    private fun parseMusicResponsiveListItem(json: JSONObject): MusicItem? {
        val flexibleColumns = json.optJSONArray("flexibleColumns")
        val title = getText(flexibleColumns?.getJSONObject(0))
        val videoId = json.optString("videoId", "") ?: json.optString("playNavigationEndpoint.watchEndpoint.videoId", "")
        val browseId = json.optString("browseId", "")
        val playlistId = json.optString("playlistId", "")

        if (videoId.isNotBlank()) {
            return parseSongFromFlexibleColumns(flexibleColumns, videoId, playlistId)
        } else if (browseId.startsWith("MPREb_") || playlistId.isNotBlank()) {
            return parsePlaylistFromItem(json, title, playlistId, browseId)
        } else if (browseId.startsWith("UC")) {
            return parseArtistFromItem(json, title, browseId)
        }
        return null
    }

    private fun parseSongFromFlexibleColumns(columns: JSONArray?, videoId: String, playlistId: String?): MusicItem.Song {
        var title = ""
        var artists = mutableListOf<MusicItem.Artist>()
        var album: MusicItem.Album? = null
        var duration: Duration = Duration.fromSeconds(0)
        var thumbnails = emptyList<Thumbnail>()
        var isExplicit = false
        var year: Int? = null
        var playCount: String? = null
        var likeStatus = "INDIFFERENT"
        var feedbackTokens = FeedbackTokens(null, null)

        columns?.let { cols ->
            for (i in 0 until cols.length()) {
                val col = cols.getJSONObject(i)
                val text = getText(col)
                val runs = col.optJSONArray("text")?.optJSONObject(0)?.optJSONArray("runs")

                when (i) {
                    0 -> title = text // Title
                    1 -> { // Artists + album
                        runs?.let { r ->
                            for (j in 0 until r.length()) {
                                val run = r.getJSONObject(j)
                                if (run.has("navigationEndpoint")) {
                                    val endpoint = run.getJSONObject("navigationEndpoint")
                                    if (endpoint.has("browseEndpoint")) {
                                        val browseId = endpoint.getJSONObject("browseEndpoint").getString("browseId")
                                        if (browseId.startsWith("UC")) {
                                            artists.add(MusicItem.Artist(browseId, run.getString("text"), browseId, emptyList(), null))
                                        } else if (browseId.startsWith("MPREb_")) {
                                            album = MusicItem.Album(browseId, run.getString("text"), browseId, artists, null, "album", emptyList(), 0)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    2 -> { // Duration + year
                        duration = Duration.fromText(text)
                        year = extractYear(text)
                    }
                }
            }
        }

        // Thumbnails
        thumbnails = json.optJSONArray("thumbnail")?.optJSONObject(0)?.optJSONArray("thumbnails")?.let {
            (0 until it.length()).map { Thumbnail.serializer(it.getJSONObject(it)) }
        } ?: emptyList()

        // Explicit
        isExplicit = json.optBoolean("isExplicit", false)

        // Play count
        playCount = json.optString("playCount", null)

        // Like status
        likeStatus = json.optString("likeStatus", "INDIFFERENT")

        // Feedback tokens
        feedbackTokens = parseFeedbackTokens(json)

        return MusicItem.Song(
            id = videoId,
            title = title,
            videoId = videoId,
            artists = artists,
            album = album,
            duration = duration,
            thumbnails = thumbnails,
            isExplicit = isExplicit,
            playCount = playCount,
            year = year,
            likeStatus = likeStatus,
            feedbackTokens = feedbackTokens,
            playlistId = playlistId.takeIf { it.isNotBlank() },
            setVideoId = json.optString("setVideoId", null).takeIf { it.isNotBlank() }
        )
    }

    private fun parseMusicTwoRowItem(json: JSONObject): MusicItem? {
        val title = getText(json.optJSONObject("title"))
        val subtitle = getText(json.optJSONObject("subtitle"))
        val videoId = json.optString("navigationEndpoint.watchEndpoint.videoId", "")
        val playlistId = json.optString("navigationEndpoint.watchEndpoint.playlistId", "")

        return if (videoId.isNotBlank()) {
            MusicItem.Song(
                id = videoId,
                title = title,
                videoId = videoId,
                artists = parseArtistsFromRuns(json.optJSONObject("subtitle")?.optJSONArray("runs")),
                album = null,
                duration = Duration.fromSeconds(0),
                thumbnails = parseThumbnails(json.optJSONObject("thumbnail")),
                isExplicit = false,
                playCount = null,
                year = null,
                likeStatus = "INDIFFERENT",
                feedbackTokens = FeedbackTokens(null, null),
                playlistId = playlistId.takeIf { it.isNotBlank() },
                setVideoId = null
            )
        } else null
    }

    private fun parseMusicVideo(json: JSONObject): MusicItem? {
        val title = getText(json.optJSONObject("title"))
        val videoId = json.optString("videoId", "")
        val playlistId = json.optString("playlistId", "")

        return if (videoId.isNotBlank()) {
            MusicItem.Video(
                id = videoId,
                title = title,
                videoId = videoId,
                author = getText(json.optJSONObject("shortBylineText")),
                authorId = json.optString("shortBylineText.runs[0].navigationEndpoint.browseEndpoint.browseId", ""),
                duration = Duration.fromText(getText(json.optJSONObject("lengthText"))),
                thumbnails = parseThumbnails(json.optJSONObject("thumbnail")),
                viewCount = getText(json.optJSONObject("viewCount")),
                publishedTime = getText(json.optJSONObject("publishedTimeText")),
                isLive = json.optBoolean("badges[0].metadataBadgeRenderer.style", false) == "BADGE_STYLE_TYPE_LIVE_NOW"
            )
        } else null
    }

    private fun parseRadio(json: JSONObject): MusicItem? {
        val title = getText(json.optJSONObject("title"))
        val videoId = json.optString("videoId", "")
        val playlistId = json.optString("playlistId", "")

        return if (videoId.isNotBlank()) {
            MusicItem.Song(
                id = videoId,
                title = title,
                videoId = videoId,
                artists = emptyList(),
                album = null,
                duration = Duration.fromSeconds(0),
                thumbnails = parseThumbnails(json.optJSONObject("thumbnail")),
                isExplicit = false,
                playCount = null,
                year = null,
                likeStatus = "INDIFFERENT",
                feedbackTokens = FeedbackTokens(null, null),
                playlistId = playlistId.takeIf { it.isNotBlank() },
                setVideoId = null
            )
        } else null
    }

    private fun parsePlaylistRenderer(json: JSONObject): MusicItem? {
        val title = getText(json.optJSONObject("title"))
        val playlistId = json.optString("playlistId", "")
        val browseId = json.optString("navigationEndpoint.browseEndpoint.browseId", "")

        return if (playlistId.isNotBlank() || browseId.isNotBlank()) {
            MusicItem.Playlist(
                id = playlistId.takeIf { it.isNotBlank() } ?: browseId,
                title = title,
                browseId = browseId.takeIf { it.isNotBlank() } ?: "VL$playlistId",
                author = getText(json.optJSONObject("shortBylineText")),
                authorId = json.optString("shortBylineText.runs[0].navigationEndpoint.browseEndpoint.browseId", ""),
                thumbnails = parseThumbnails(json.optJSONObject("thumbnail")),
                trackCount = extractNumber(getText(json.optJSONObject("videoCount"))),
                duration = getText(json.optJSONObject("lengthText")).takeIf { it.isNotBlank() }
            )
        } else null
    }

    private fun parseMusicPlaylist(json: JSONObject): MusicItem? {
        return parsePlaylistRenderer(json)
    }

    private fun parseAlbumRenderer(json: JSONObject): MusicItem? {
        val title = getText(json.optJSONObject("title"))
        val browseId = json.optString("navigationEndpoint.browseEndpoint.browseId", "")

        return if (browseId.isNotBlank()) {
            MusicItem.Album(
                id = browseId,
                title = title,
                browseId = browseId,
                artists = parseArtistsFromRuns(json.optJSONObject("subtitle")?.optJSONArray("runs")),
                year = extractYear(getText(json.optJSONObject("subtitle"))),
                type = "album",
                thumbnails = parseThumbnails(json.optJSONObject("thumbnail")),
                trackCount = extractNumber(getText(json.optJSONObject("videoCount")))
            )
        } else null
    }

    private fun parseMusicAlbum(json: JSONObject): MusicItem? {
        return parseAlbumRenderer(json)
    }

    private fun parseArtistRenderer(json: JSONObject): MusicItem? {
        val title = getText(json.optJSONObject("title"))
        val browseId = json.optString("navigationEndpoint.browseEndpoint.browseId", "")

        return if (browseId.isNotBlank()) {
            MusicItem.Artist(
                id = browseId,
                title = title,
                browseId = browseId,
                thumbnails = parseThumbnails(json.optJSONObject("thumbnail")),
                subscriberCount = getText(json.optJSONObject("subscriberCount"))
            )
        } else null
    }

    private fun parseMusicArtist(json: JSONObject): MusicItem? {
        return parseArtistRenderer(json)
    }

    private fun parseVideoRenderer(json: JSONObject): MusicItem? {
        val title = getText(json.optJSONObject("title"))
        val videoId = json.optString("videoId", "")

        return if (videoId.isNotBlank()) {
            MusicItem.Video(
                id = videoId,
                title = title,
                videoId = videoId,
                author = getText(json.optJSONObject("shortBylineText")),
                authorId = json.optString("shortBylineText.runs[0].navigationEndpoint.browseEndpoint.browseId", ""),
                duration = Duration.fromText(getText(json.optJSONObject("lengthText"))),
                thumbnails = parseThumbnails(json.optJSONObject("thumbnail")),
                viewCount = getText(json.optJSONObject("viewCount")),
                publishedTime = getText(json.optJSONObject("publishedTimeText")),
                isLive = false
            )
        } else null
    }

    private fun parsePlaylistFromItem(json: JSONObject, title: String, playlistId: String?, browseId: String): MusicItem {
        return MusicItem.Playlist(
            id = playlistId ?: browseId,
            title = title,
            browseId = browseId,
            author = "",
            authorId = "",
            thumbnails = parseThumbnails(json.optJSONObject("thumbnail")),
            trackCount = null,
            duration = null
        )
    }

    private fun parseArtistFromItem(json: JSONObject, title: String, browseId: String): MusicItem {
        return MusicItem.Artist(
            id = browseId,
            title = title,
            browseId = browseId,
            thumbnails = parseThumbnails(json.optJSONObject("thumbnail")),
            subscriberCount = null
        )
    }

    // ========== PLAYLIST TRACKS ==========

    private fun parsePlaylistTracks(json: JSONObject): List<MusicItem.Song> {
        val tracks = mutableListOf<MusicItem.Song>()
        val contents = json.optJSONArray("contents")
        contents?.let { arr ->
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                val renderer = item.optJSONObject("musicResponsiveListItemRenderer") ?: item.optJSONObject("playlistPanelVideoRenderer")
                renderer?.let {
                    val song = parsePlaylistTrack(it)
                    song?.let { tracks.add(it) }
                }
            }
        }
        return tracks
    }

    private fun parsePlaylistTrack(json: JSONObject): MusicItem.Song? {
        val videoId = json.optString("videoId", "") ?: json.optString("playNavigationEndpoint.watchEndpoint.videoId", "")
        val playlistId = json.optString("playlistId", "")

        if (videoId.isBlank()) return null

        val flexibleColumns = json.optJSONArray("flexibleColumns")
        var title = ""
        var artists = mutableListOf<MusicItem.Artist>()
        var duration = Duration.fromSeconds(0)

        flexibleColumns?.let { cols ->
            title = getText(cols.optJSONObject(0))
            cols.getOrNull(1)?.let { col ->
                val runs = col.optJSONArray("text")?.optJSONObject(0)?.optJSONArray("runs")
                runs?.let { r ->
                    for (j in 0 until r.length()) {
                        val run = r.getJSONObject(j)
                        if (run.has("navigationEndpoint")) {
                            val endpoint = run.getJSONObject("navigationEndpoint")
                            if (endpoint.has("browseEndpoint")) {
                                val browseId = endpoint.getJSONObject("browseEndpoint").getString("browseId")
                                if (browseId.startsWith("UC")) {
                                    artists.add(MusicItem.Artist(browseId, run.getString("text"), browseId, emptyList(), null))
                                }
                            }
                        } else {
                            artists.add(MusicItem.Artist("", run.getString("text"), "", emptyList(), null))
                        }
                    }
                }
            }
            duration = Duration.fromText(getText(cols.getOrNull(2)))
        }

        return MusicItem.Song(
            id = videoId,
            title = title,
            videoId = videoId,
            artists = artists,
            album = null,
            duration = duration,
            thumbnails = parseThumbnails(json.optJSONObject("thumbnail")),
            isExplicit = json.optBoolean("isExplicit", false),
            playCount = null,
            year = null,
            likeStatus = "INDIFFERENT",
            feedbackTokens = FeedbackTokens(null, null),
            playlistId = playlistId.takeIf { it.isNotBlank() },
            setVideoId = json.optString("setVideoId", null).takeIf { it.isNotBlank() }
        )
    }

    // ========== ALBUM TRACKS ==========

    private fun parseAlbumTracks(json: JSONObject): List<MusicItem.Song> {
        val tracks = mutableListOf<MusicItem.Song>()
        val contents = json.optJSONArray("contents")
        contents?.let { arr ->
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                val renderer = item.optJSONObject("musicResponsiveListItemRenderer")
                renderer?.let {
                    val song = parseAlbumTrack(it)
                    song?.let { tracks.add(it) }
                }
            }
        }
        return tracks
    }

    private fun parseAlbumTrack(json: JSONObject): MusicItem.Song? {
        return parsePlaylistTrack(json)
    }

    // ========== ARTIST SECTIONS ==========

    private fun parseArtistSections(json: JSONObject): List<ArtistSection> {
        val sections = mutableListOf<ArtistSection>()
        val tabs = json.optJSONArray("tabs")
        tabs?.let { t ->
            for (i in 0 until t.length()) {
                val tab = t.getJSONObject(i)
                val tabRenderer = tab.optJSONObject("tabRenderer")
                val title = tabRenderer?.getString("title") ?: ""
                val content = tabRenderer?.optJSONObject("content")
                content?.let {
                    val items = parseContents(it)
                    sections.add(ArtistSection(title, items))
                }
            }
        }
        return sections
    }

    // ========== HOME SECTIONS ==========

    private fun parseHomeSections(json: JSONObject): List<HomeSection> {
        val sections = mutableListOf<HomeSection>()
        val tabs = json.optJSONArray("tabs")
        tabs?.let { t ->
            for (i in 0 until t.length()) {
                val tab = t.getJSONObject(i)
                val tabRenderer = tab.optJSONObject("tabRenderer")
                val content = tabRenderer?.optJSONObject("content")
                content?.optJSONObject("sectionListRenderer")?.let { sectionList ->
                    sectionList.optJSONArray("contents")?.let { contents ->
                        for (j in 0 until contents.length()) {
                            val section = contents.getJSONObject(j)
                            val itemSection = section.optJSONObject("itemSectionRenderer")
                            itemSection?.optJSONArray("contents")?.let { items ->
                                val renderer = items.getOrNull(0)
                                renderer?.let {
                                    val title = getSectionTitle(it)
                                    val sectionItems = parseSectionItems(items)
                                    if (sectionItems.isNotEmpty()) {
                                        sections.add(HomeSection(title, sectionItems))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return sections
    }

    private fun getSectionTitle(json: JSONObject): String {
        return json.optJSONObject("musicCarouselShelfRenderer")?.getString("title") ??
               json.optJSONObject("musicShelfRenderer")?.getString("title") ??
               json.optJSONObject("gridRenderer")?.getString("title") ??
               ""
    }

    private fun parseSectionItems(items: JSONArray): List<MusicItem> {
        val result = mutableListOf<MusicItem>()
        for (i in 0 until items.length()) {
            val item = items.getJSONObject(i)
            parseRenderer(item)?.let { result.add(it) }
        }
        return result
    }

    // ========== HELPERS ==========

    private fun getText(json: JSONObject?): String {
        return json?.getString("simpleText") ?: json?.getString("text") ?: ""
    }

    private fun parseThumbnails(json: JSONObject?): List<Thumbnail> {
        return json?.optJSONArray("thumbnails")?.let {
            (0 until it.length()).map { Thumbnail.serializer(it.getJSONObject(it)) }
        } ?: emptyList()
    }

    private fun parseArtistsFromRuns(runs: JSONArray?): List<MusicItem.Artist> {
        val artists = mutableListOf<MusicItem.Artist>()
        runs?.let { r ->
            for (i in 0 until r.length()) {
                val run = r.getJSONObject(i)
                if (run.has("navigationEndpoint")) {
                    val endpoint = run.getJSONObject("navigationEndpoint")
                    if (endpoint.has("browseEndpoint")) {
                        val browseId = endpoint.getJSONObject("browseEndpoint").getString("browseId")
                        if (browseId.startsWith("UC")) {
                            artists.add(MusicItem.Artist(browseId, run.getString("text"), browseId, emptyList(), null))
                        }
                    }
                } else {
                    artists.add(MusicItem.Artist("", run.getString("text"), "", emptyList(), null))
                }
            }
        }
        return artists
    }

    private fun parseFeedbackTokens(json: JSONObject): FeedbackTokens {
        val menu = json.optJSONObject("menu")?.optJSONObject("menuRenderer")
        val items = menu?.optJSONArray("items")
        var add: String? = null
        var remove: String? = null
        items?.let { arr ->
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                val text = getText(item.optJSONObject("menuItemRenderer")?.optJSONObject("text"))
                val service = item.optJSONObject("menuItemRenderer")?.optJSONObject("serviceEndpoint")
                if (text.contains("Add") || text.contains("Like")) {
                    add = service?.getString("feedbackEndpoint.feedbackToken")
                } else if (text.contains("Remove") || text.contains("Unlike")) {
                    remove = service?.getString("feedbackEndpoint.feedbackToken")
                }
            }
        }
        return FeedbackTokens(add, remove)
    }

    private fun extractYear(text: String): Int? {
        val regex = "\\b(19|20)\\d{2}\\b".toRegex()
        return regex.find(text)?.value?.toInt()
    }

    private fun extractNumber(text: String): Int? {
        val cleaned = text.replace("[^0-9]".toRegex(), "")
        return cleaned.toIntOrNull()
    }
}

// ========== RESULT CLASSES ==========

data class ParseResult(
    val items: List<MusicItem>,
    val header: Header? = null,
    val error: InnertubeResponse.Error? = null
)

data class HomeParseResult(
    val sections: List<HomeSection>,
    val error: InnertubeResponse.Error? = null
)

data class HomeSection(
    val title: String,
    val items: List<MusicItem>
)

data class PlaylistParseResult(
    val tracks: List<MusicItem.Song>,
    val header: Header? = null,
    val error: InnertubeResponse.Error? = null
)

data class ArtistParseResult(
    val sections: List<ArtistSection>,
    val header: Header? = null,
    val error: InnertubeResponse.Error? = null
)

data class ArtistSection(
    val title: String,
    val items: List<MusicItem>
)

data class AlbumParseResult(
    val tracks: List<MusicItem.Song>,
    val header: Header? = null,
    val error: InnertubeResponse.Error? = null
)
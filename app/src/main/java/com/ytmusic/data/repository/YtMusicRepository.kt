package com.ytmusic.data.repository

import com.ytmusic.core.airplay.AirPlayManager
import com.ytmusic.core.api.InnertubeApi
import com.ytmusic.core.api.InnertubeConfig
import com.ytmusic.core.api.InnertubeContext
import com.ytmusic.core.cast.CastManager
import com.ytmusic.core.download.DownloadManager
import com.ytmusic.core.karaoke.KaraokeManager
import com.ytmusic.core.lyrics.LyricsParser
import com.ytmusic.core.model.*
import com.ytmusic.core.parser.BrowseParser
import com.ytmusic.core.recognize.RecognizeManager
import com.ytmusic.core.sponsorblock.SponsorBlockManager
import com.ytmusic.core.stream.StreamExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Main repository - single source of truth for all data
 * Coordinates: Innertube API, Parser, StreamExtractor, DownloadManager, Lyrics, SponsorBlock, Cast, AirPlay, Karaoke, Recognize
 */
class YtMusicRepository(
    private val innertubeApi: InnertubeApi,
    private val streamExtractor: StreamExtractor,
    private val downloadManager: DownloadManager,
    private val lyricsParser: LyricsParser,
    private val browseParser: BrowseParser,
    private val sponsorBlockManager: SponsorBlockManager,
    private val castManager: CastManager,
    private val airPlayManager: AirPlayManager,
    private val karaokeManager: KaraokeManager,
    private val recognizeManager: RecognizeManager
) {

    // ========== HOME ==========

    suspend fun getHome(): HomeResult {
        return withContext(Dispatchers.IO) {
            try {
                val response = innertubeApi.getHome()
                val parseResult = browseParser.parseHomeResponse(response.toJson())
                HomeResult.Success(parseResult.sections)
            } catch (e: Exception) {
                HomeResult.Failure(e.message ?: "Failed to load home")
            }
        }
    }

    // ========== EXPLORE ==========

    suspend fun getExplore(params: String? = null): ExploreResult {
        return withContext(Dispatchers.IO) {
            try {
                val response = innertubeApi.getExplore(params)
                val parseResult = browseParser.parseExploreResponse(response.toJson())
                ExploreResult.Success(parseResult.items)
            } catch (e: Exception) {
                ExploreResult.Failure(e.message ?: "Failed to load explore")
            }
        }
    }

    // ========== MOODS/GENRES ==========

    suspend fun getMoodsGenres(): MoodsGenresResult {
        return withContext(Dispatchers.IO) {
            try {
                val response = innertubeApi.getMoodsGenres()
                val parseResult = browseParser.parseExploreResponse(response.toJson())
                MoodsGenresResult.Success(parseResult.items)
            } catch (e: Exception) {
                MoodsGenresResult.Failure(e.message ?: "Failed to load moods/genres")
            }
        }
    }

    // ========== SEARCH ==========

    suspend fun search(query: String, params: String? = null): SearchResult {
        return withContext(Dispatchers.IO) {
            try {
                val response = innertubeApi.search(query, params)
                val parseResult = browseParser.parseSearchResponse(response.toJson())
                SearchResult.Success(parseResult.items)
            } catch (e: Exception) {
                SearchResult.Failure(e.message ?: "Search failed")
            }
        }
    }

    // ========== LIBRARY ==========

    suspend fun getLibrary(type: LibraryType): LibraryResult {
        return withContext(Dispatchers.IO) {
            try {
                val response = innertubeApi.getLibrary(type)
                val parseResult = browseParser.parseLibraryResponse(response.toJson())
                LibraryResult.Success(parseResult.items)
            } catch (e: Exception) {
                LibraryResult.Failure(e.message ?: "Failed to load library")
            }
        }
    }

    // ========== PLAYLIST ==========

    suspend fun getPlaylist(playlistId: String): PlaylistResult {
        return withContext(Dispatchers.IO) {
            try {
                val response = innertubeApi.getPlaylist(playlistId)
                val parseResult = browseParser.parsePlaylistResponse(response.toJson())
                PlaylistResult.Success(parseResult.tracks, parseResult.header)
            } catch (e: Exception) {
                PlaylistResult.Failure(e.message ?: "Failed to load playlist")
            }
        }
    }

    // ========== ARTIST ==========

    suspend fun getArtist(channelId: String): ArtistResult {
        return withContext(Dispatchers.IO) {
            try {
                val response = innertubeApi.getArtist(channelId)
                val parseResult = browseParser.parseArtistResponse(response.toJson())
                ArtistResult.Success(parseResult.sections, parseResult.header)
            } catch (e: Exception) {
                ArtistResult.Failure(e.message ?: "Failed to load artist")
            }
        }
    }

    // ========== ALBUM ==========

    suspend fun getAlbum(browseId: String): AlbumResult {
        return withContext(Dispatchers.IO) {
            try {
                val response = innertubeApi.getAlbum(browseId)
                val parseResult = browseParser.parseAlbumResponse(response.toJson())
                AlbumResult.Success(parseResult.tracks, parseResult.header)
            } catch (e: Exception) {
                AlbumResult.Failure(e.message ?: "Failed to load album")
            }
        }
    }

    // ========== NEXT / RADIO ==========

    suspend fun getNext(videoId: String, playlistId: String? = null): NextResult {
        return withContext(Dispatchers.IO) {
            try {
                val response = innertubeApi.next(videoId, playlistId)
                val parseResult = browseParser.parseNextResponse(response.toJson())
                NextResult.Success(parseResult.items)
            } catch (e: Exception) {
                NextResult.Failure(e.message ?: "Failed to get next")
            }
        }
    }

    // ========== STREAMING ==========

    suspend fun getStreamUrl(videoId: String, audioOnly: Boolean = true): StreamResult {
        return withContext(Dispatchers.IO) {
            try {
                val mediaSource = streamExtractor.getMediaItem(videoId, audioOnly)
                StreamResult.Success(mediaSource)
            } catch (e: Exception) {
                StreamResult.Failure(e.message ?: "Failed to get stream")
            }
        }
    }

    suspend fun getAllFormats(videoId: String): FormatResult {
        return withContext(Dispatchers.IO) {
            try {
                val formats = streamExtractor.getAllFormats(videoId)
                FormatResult.Success(formats)
            } catch (e: Exception) {
                FormatResult.Failure(e.message ?: "Failed to get formats")
            }
        }
    }

    // ========== SPONSORBLOCK ==========

    suspend fun getSponsorSegments(videoId: String): SponsorBlockResult {
        return withContext(Dispatchers.IO) {
            try {
                val segments = sponsorBlockManager.getSkipSegments(videoId)
                SponsorBlockResult.Success(segments)
            } catch (e: Exception) {
                SponsorBlockResult.Failure(e.message ?: "Failed to get sponsor segments")
            }
        }
    }

    // ========== CAST ==========

    fun getCastDevices(): List<com.ytmusic.core.cast.CastDevice> {
        return castManager.getAvailableDevices()
    }

    fun connectToCastDevice(deviceId: String, onResult: (Boolean) -> Unit) {
        castManager.connectToDevice(deviceId, onResult)
    }

    fun disconnectCast() {
        castManager.disconnect()
    }

    fun castMedia(
        item: MusicItem.Song,
        queue: List<MusicItem.Song> = emptyList(),
        startIndex: Int = 0,
        onResult: (Boolean) -> Unit
    ) {
        castManager.loadMedia(item, queue, startIndex, onResult)
    }

    fun castPlayPause() {
        castManager.playPause()
    }

    fun castSeekTo(positionMs: Long) {
        castManager.seekTo(positionMs)
    }

    fun castSetVolume(volume: Float) {
        castManager.setVolume(volume)
    }

    fun getCastPlaybackState(): com.ytmusic.core.cast.CastPlaybackState? {
        return castManager.getPlaybackState()
    }

    // ========== AIRPLAY ==========

    fun getAirPlayDevices(): List<com.ytmusic.core.airplay.AirPlayDevice> {
        return airPlayManager.getAvailableDevices()
    }

    fun airPlayConnectAndPlay(
        device: com.ytmusic.core.airplay.AirPlayDevice,
        item: MusicItem.Song,
        onResult: (Boolean) -> Unit
    ) {
        airPlayManager.connectAndPlay(device, item, onResult)
    }

    // ========== KARAOKE ==========

    suspend fun loadKaraokeModel(modelType: KaraokeManager.ModelType = KaraokeManager.ModelType.HTDEMUCS): Boolean {
        return withContext(Dispatchers.IO) {
            karaokeManager.loadModel(modelType)
        }
    }

    suspend fun separateAudio(
        inputFile: String,
        outputDir: String,
        stems: Set<KaraokeManager.Stem> = setOf(KaraokeManager.Stem.VOCALS, KaraokeManager.Stem.ACCOMPANIMENT)
    ): KaraokeManager.SeparationResult {
        return withContext(Dispatchers.IO) {
            karaokeManager.separateAudio(inputFile, outputDir, stems)
        }
    }

    suspend fun getKaraokeLyrics(videoId: String): KaraokeManager.KaraokeLyrics? {
        return withContext(Dispatchers.IO) {
            karaokeManager.getKaraokeLyrics(videoId)
        }
    }

    // ========== RECOGNIZE ==========

    fun startRecognition() {
        recognizeManager.startRecognition()
    }

    fun stopRecognition() {
        recognizeManager.stopRecognition()
    }

    // ========== LYRICS ==========

    suspend fun getLyrics(videoId: String): LyricsResult {
        return withContext(Dispatchers.IO) {
            try {
                val lyricsBrowseId = "LYRICS_$videoId"
                val response = innertubeApi.getLyrics(lyricsBrowseId)
                val lyrics = lyricsParser.parseLyricsResponse(response.toJson())
                LyricsResult.Success(lyrics)
            } catch (e: Exception) {
                LyricsResult.Failure(e.message ?: "Failed to load lyrics")
            }
        }
    }

    // ========== DOWNLOADS ==========

    suspend fun downloadSong(
        song: MusicItem.Song,
        quality: DownloadManager.DownloadQuality,
        onProgress: (Double) -> Unit
    ): DownloadResult {
        return withContext(Dispatchers.IO) {
            downloadManager.downloadSong(song, quality, onProgress)
        }
    }

    // ========== ACCOUNT ==========

    suspend fun getAccountMenu(): AccountResult {
        return withContext(Dispatchers.IO) {
            try {
                val response = innertubeApi.getAccountMenu()
                AccountResult.Success(emptyList())
            } catch (e: Exception) {
                AccountResult.Failure(e.message ?: "Failed to load account")
            }
        }
    }
}

// ========== RESULT CLASSES ==========

sealed class HomeResult {
    data class Success(val sections: List<HomeSection>) : HomeResult()
    data class Failure(val error: String) : HomeResult()
}

sealed class ExploreResult {
    data class Success(val items: List<MusicItem>) : ExploreResult()
    data class Failure(val error: String) : ExploreResult()
}

sealed class MoodsGenresResult {
    data class Success(val items: List<MusicItem>) : MoodsGenresResult()
    data class Failure(val error: String) : MoodsGenresResult()
}

sealed class SearchResult {
    data class Success(val items: List<MusicItem>) : SearchResult()
    data class Failure(val error: String) : SearchResult()
}

sealed class LibraryResult {
    data class Success(val items: List<MusicItem>) : LibraryResult()
    data class Failure(val error: String) : LibraryResult()
}

sealed class PlaylistResult {
    data class Success(val tracks: List<MusicItem.Song>, val header: Header?) : PlaylistResult()
    data class Failure(val error: String) : PlaylistResult()
}

sealed class ArtistResult {
    data class Success(val sections: List<ArtistSection>, val header: Header?) : ArtistResult()
    data class Failure(val error: String) : ArtistResult()
}

sealed class AlbumResult {
    data class Success(val tracks: List<MusicItem.Song>, val header: Header?) : AlbumResult()
    data class Failure(val error: String) : AlbumResult()
}

sealed class NextResult {
    data class Success(val items: List<MusicItem>) : NextResult()
    data class Failure(val error: String) : NextResult()
}

sealed class StreamResult {
    data class Success(val mediaSource: com.google.android.exoplayer2.source.MediaSource) : StreamResult()
    data class Failure(val error: String) : StreamResult()
}

sealed class FormatResult {
    data class Success(val formats: StreamExtractor.FormatList) : FormatResult()
    data class Failure(val error: String) : FormatResult()
}

sealed class SponsorBlockResult {
    data class Success(val segments: List<com.ytmusic.core.sponsorblock.SponsorSegment>) : SponsorBlockResult()
    data class Failure(val error: String) : SponsorBlockResult()
}

sealed class LyricsResult {
    data class Success(val lyrics: com.ytmusic.core.lyrics.LyricsParser.LyricsResult?) : LyricsResult()
    data class Failure(val error: String) : LyricsResult()
}

sealed class DownloadResult {
    data class Success(val filePath: String) : DownloadResult()
    data class Failure(val error: String) : DownloadResult()
}

sealed class AccountResult {
    data class Success(val items: List<Any>) : AccountResult()
    data class Failure(val error: String) : AccountResult()
}
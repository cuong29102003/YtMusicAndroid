package com.ytmusic.core.download

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ytmusic.core.stream.StreamExtractor
import com.ytmusic.core.stream.StreamExtractor.FormatList
import com.ytmusic.core.api.InnertubeApi
import com.ytmusic.core.model.MusicItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Download manager for offline playback
 * Handles: audio download, metadata embedding, artwork, lyrics
 */
class DownloadManager(
    private val context: Context,
    private val innertubeApi: InnertubeApi,
    private val streamExtractor: StreamExtractor,
    private val okHttpClient: OkHttpClient
) {

    private val downloadDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "YtMusic")
    private val tempDir = File(context.cacheDir, "ytmusic_downloads")

    init {
        downloadDir.mkdirs()
        tempDir.mkdirs()
    }

    // ========== MAIN DOWNLOAD ==========

    /** Download a song with full metadata */
    suspend fun downloadSong(
        song: MusicItem.Song,
        quality: DownloadQuality = DownloadQuality.HIGH,
        onProgress: (Double) -> Unit = {}
    ): DownloadResult {
        return withContext(Dispatchers.IO) {
            try {
                // 1. Get stream formats
                val formats = streamExtractor.getAllFormats(song.videoId)
                val audioFormat = selectBestAudioFormat(formats.audioOnly, quality)
                    ?: throw DownloadException("No suitable audio format")

                // 2. Download audio file
                val audioFile = downloadAudio(song.videoId, audioFormat, onProgress)

                // 3. Download artwork
                val artworkFile = downloadArtwork(song.thumbnails.firstOrNull()?.url)

                // 4. Get lyrics
                val lyrics = downloadLyrics(song.videoId)

                // 5. Embed metadata
                val finalFile = embedMetadata(
                    audioFile,
                    song,
                    artworkFile,
                    lyrics
                )

                // 6. Move to final location
                val destFile = File(downloadDir, sanitizeFilename("${song.title} - ${song.artists.joinToString(", ") { it.name }}.mp3"))
                if (destFile.exists()) destFile.delete()
                finalFile.renameTo(destFile)

                DownloadResult.Success(destFile.absolutePath)
            } catch (e: Exception) {
                DownloadResult.Failure(e.message ?: "Unknown error")
            }
        }
    }

    /** Download audio stream to file */
    private suspend fun downloadAudio(
        videoId: String,
        format: StreamExtractor.Format,
        onProgress: (Double) -> Unit
    ): File {
        val url = format.url!!
        val tempFile = File(tempDir, "${videoId}_${format.itag}.tmp")
        val request = Request.Builder().url(url).build()

        okHttpClient.newCall(request).execute().use { response ->
            val sink = tempFile.outputStream()
            val source = response.body?.source()
            val totalBytes = response.body?.contentLength() ?: 0L
            var downloaded = 0L

            val buffer = okio.Buffer()
            while (true) {
                val read = source?.read(buffer, 8192) ?: -1
                if (read == -1L) break
                sink.write(buffer, read)
                downloaded += read
                if (totalBytes > 0) {
                    onProgress(downloaded.toDouble() / totalBytes)
                }
            }
            sink.close()
        }

        return tempFile
    }

    /** Download artwork */
    private suspend fun downloadArtwork(url: String?): File? = withContext(Dispatchers.IO) {
        url?.let { artworkUrl ->
            val request = Request.Builder().url(artworkUrl).build()
            okHttpClient.newCall(request).execute().use { response ->
                val file = File(tempDir, "artwork_${System.currentTimeMillis()}.jpg")
                file.outputStream().use { sink ->
                    response.body?.source()?.readAll(sink)
                }
                file
            }
        }
    }

    /** Download lyrics */
    private suspend fun downloadLyrics(videoId: String): String? = withContext(Dispatchers.IO) {
        // Would call lyrics API
        // For now, return null
        null
    }

    /** Embed ID3 metadata */
    private fun embedMetadata(
        audioFile: File,
        song: MusicItem.Song,
        artworkFile: File?,
        lyrics: String?
    ): File {
        // In production: use mp4ameta or jaudiotagger
        // For now, just return the file
        // TODO: Implement ID3v2.4 tag writing with:
        // - TIT2 (title), TPE1 (artist), TALB (album), TDRC (year)
        // - APIC (artwork), USLT (lyrics), TCON (genre)
        return audioFile
    }

    /** Select best audio format for quality */
    private fun selectBestAudioFormat(formats: List<StreamExtractor.Format>, quality: DownloadQuality): StreamExtractor.Format? {
        val preferredItags = when (quality) {
            DownloadQuality.LOW -> listOf(139, 249, 326)
            DownloadQuality.MEDIUM -> listOf(140, 250, 327, 251)
            DownloadQuality.HIGH -> listOf(141, 328, 251, 250)
            DownloadQuality.LOSSLESS -> listOf(328, 141) // Best available
        }
        return preferredItags.mapNotNull { itag -> formats.firstOrNull { it.itag == itag } }.firstOrNull()
            ?: formats.maxByOrNull { it.bitrate ?: 0 }
    }

    // ========== FILENAME SANITIZATION ==========

    private fun sanitizeFilename(name: String): String {
        return name
            .replace("[/\\\\:*?\"<>|]".toRegex(), "_")
            .replace("\\s+".toRegex(), " ")
            .trim()
            .take(200)
    }

    // ========== DATA CLASSES ==========

    enum class DownloadQuality { LOW, MEDIUM, HIGH, LOSSLESS }

    sealed class DownloadResult {
        data class Success(val filePath: String) : DownloadResult()
        data class Failure(val error: String) : DownloadResult()
    }

    class DownloadException(message: String) : Exception(message)
}

// ========== WORKER FOR BACKGROUND DOWNLOADS ==========
class DownloadWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val videoId = inputData.getString("videoId") ?: return@withContext Result.failure()
        val quality = DownloadQuality.valueOf(inputData.getString("quality") ?: "HIGH")
        val title = inputData.getString("title") ?: ""
        val artist = inputData.getString("artist") ?: ""

        // In production: get DownloadManager instance from Hilt
        // val downloadManager = EntryPointAccessors.fromApplication(...)
        // val result = downloadManager.downloadSong(...)

        Result.success()
    }
}

// ========== DOWNLOAD QUEUE (for multiple downloads) ==========
class DownloadQueue(
    private val context: Context,
    private val downloadManager: DownloadManager
) {
    private val queue = mutableListOf<DownloadTask>()
    private var isProcessing = false

    data class DownloadTask(
        val song: MusicItem.Song,
        val quality: DownloadManager.DownloadQuality,
        val callback: (DownloadManager.DownloadResult) -> Unit
    )

    fun enqueue(song: MusicItem.Song, quality: DownloadManager.DownloadQuality, callback: (DownloadManager.DownloadResult) -> Unit) {
        queue.add(DownloadTask(song, quality, callback))
        processQueue()
    }

    private fun processQueue() {
        if (isProcessing || queue.isEmpty()) return
        isProcessing = true

        val task = queue.removeAt(0)
        // Run in background
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            val result = downloadManager.downloadSong(task.song, task.quality)
            task.callback(result)
            isProcessing = false
            processQueue()
        }
    }
}
package com.ytmusic.core.lyrics

import com.ytmusic.core.parser.BrowseParser
import org.json.JSONObject

/**
 * Lyrics parsing from Innertube browse response
 * Supports: synced lyrics (LRC), static lyrics, translations
 */
object LyricsParser {

    data class LyricsResult(
        val lyricsId: String,
        val source: String,           // "synced", "static", "translation"
        val lines: List<LyricsLine>,
        val translationLanguages: List<String>
    )

    data class LyricsLine(
        val startTimeMs: Long,        // -1 for static lyrics
        val endTimeMs: Long,          // -1 for static lyrics
        val text: String,
        val translation: String? = null
    )

    /** Parse lyrics from browse response (lyrics tab) */
    fun parseLyricsResponse(json: JSONObject): LyricsResult? {
        val contents = json.optJSONObject("contents")
        val tabs = contents?.optJSONArray("tabs")
        tabs?.let { t ->
            for (i in 0 until t.length()) {
                val tab = t.getJSONObject(i)
                val tabRenderer = tab.optJSONObject("tabRenderer")
                val title = tabRenderer?.getString("title") ?: ""
                if (title.lowercase().contains("lyric")) {
                    val content = tabRenderer?.optJSONObject("content")
                    content?.let { return parseLyricsContent(it) }
                }
            }
        }

        // Direct lyrics content
        val lyricsRenderer = contents?.optJSONObject("lyricsRenderer")
        lyricsRenderer?.let { return parseLyricsRenderer(it) }

        return null
    }

    private fun parseLyricsContent(json: JSONObject): LyricsResult? {
        val sectionList = json.optJSONObject("sectionListRenderer")
        sectionList?.let { return parseSectionList(it) }

        val lyricsRenderer = json.optJSONObject("lyricsRenderer")
        lyricsRenderer?.let { return parseLyricsRenderer(it) }

        return null
    }

    private fun parseSectionList(json: JSONObject): LyricsResult? {
        val contents = json.optJSONArray("contents")
        contents?.let { arr ->
            for (i in 0 until arr.length()) {
                val section = arr.getJSONObject(i)
                val itemSection = section.optJSONObject("itemSectionRenderer")
                val sectionContents = itemSection?.optJSONArray("contents")
                sectionContents?.let { sc ->
                    for (j in 0 until sc.length()) {
                        val item = sc.getJSONObject(j)
                        val lyricsRenderer = item.optJSONObject("lyricsRenderer")
                        lyricsRenderer?.let { return parseLyricsRenderer(it) }
                    }
                }
            }
        }
        return null
    }

    private fun parseLyricsRenderer(json: JSONObject): LyricsResult {
        val lyricsId = json.getString("lyricsId")
        val lines = mutableListOf<LyricsLine>()

        // Synced lyrics
        json.optJSONArray("lines")?.let { arr ->
            for (i in 0 until arr.length()) {
                val line = arr.getJSONObject(i)
                val startTime = line.getLong("startTimeMs")
                val text = line.getString("text")
                val endTime = if (i + 1 < arr.length()) {
                    arr.getJSONObject(i + 1).getLong("startTimeMs")
                } else -1
                lines.add(LyricsLine(startTime, endTime, text))
            }
        }

        // Static lyrics (fallback)
        if (lines.isEmpty()) {
            json.optJSONArray("staticLines")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val line = arr.getJSONObject(i)
                    val text = line.getString("text")
                    lines.add(LyricsLine(-1, -1, text))
                }
            }
        }

        // Translations
        val translationLanguages = mutableListOf<String>()
        json.optJSONArray("translationLanguages")?.let { arr ->
            for (i in 0 until arr.length()) {
                translationLanguages.add(arr.getString(i))
            }
        }

        return LyricsResult(
            lyricsId = lyricsId,
            source = if (lines.any { it.startTimeMs >= 0 }) "synced" else "static",
            lines = lines,
            translationLanguages = translationLanguages
        )
    }

    /** Get translation for a specific language */
    fun getTranslation(lyricsId: String, languageCode: String): List<LyricsLine> {
        // Would call Innertube API with lyricsId + languageCode
        // Returns translated lines
        return emptyList()
    }

    /** Convert to LRC format */
    fun toLrc(lyrics: LyricsResult): String {
        val sb = StringBuilder()
        sb.append("[ti:${lyrics.lyricsId}]\n")
        sb.append("[by:YouTube Music]\n")

        for (line in lyrics.lines) {
            if (line.startTimeMs >= 0) {
                val time = formatTime(line.startTimeMs)
                sb.append("[$time]${line.text}\n")
            } else {
                sb.append("${line.text}\n")
            }
        }
        return sb.toString()
    }

    private fun formatTime(ms: Long): String {
        val totalSeconds = ms / 1000
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        val millis = (ms % 1000) / 10
        return String.format("%02d:%02d.%02d", minutes, seconds, millis)
    }

    /** Parse LRC string to lines */
    fun parseLrc(lrc: String): List<LyricsLine> {
        val lines = mutableListOf<LyricsLine>()
        val pattern = "\\[(\\d{2}):(\\d{2})[.:](\\d{2,3})\\](.*)".toRegex()

        for (line in lrc.lines()) {
            val match = pattern.matchEntire(line.trim())
            if (match != null) {
                val minutes = match.groupValues[1].toLong()
                val seconds = match.groupValues[2].toLong()
                val millis = match.groupValues[3].toLong()
                val text = match.groupValues[4]
                val startMs = (minutes * 60 + seconds) * 1000 + millis * 10
                lines.add(LyricsLine(startMs, -1, text))
            } else if (line.isNotBlank() && !line.startsWith("[")) {
                lines.add(LyricsLine(-1, -1, line))
            }
        }
        return lines
    }
}
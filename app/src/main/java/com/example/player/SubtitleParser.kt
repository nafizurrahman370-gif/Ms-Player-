package com.example.player

import android.content.Context
import android.net.Uri
import com.example.data.model.OnlineSubtitleResult
import com.example.data.model.SubtitleCue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object SubtitleParser {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun parseFromUri(context: Context, uri: Uri): List<SubtitleCue> = withContext(Dispatchers.IO) {
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
        } ?: return@withContext emptyList()
        parseRawText(raw)
    }

    fun parseRawText(raw: String): List<SubtitleCue> {
        val normalized = raw.replace("\r\n", "\n").replace("\r", "\n").trim()
        if (normalized.isEmpty()) return emptyList()
        return when {
            normalized.contains("[Events]", ignoreCase = true) && normalized.contains("Dialogue:", ignoreCase = true) ->
                parseAss(normalized)
            normalized.startsWith("WEBVTT", ignoreCase = true) ->
                parseSrtOrVtt(normalized.substringAfter("\n"))
            else ->
                parseSrtOrVtt(normalized)
        }
    }

    private fun parseSrtOrVtt(content: String): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()
        val timeRegex = Regex("""(\d{1,2}:)?(\d{2}):(\d{2})[.,](\d{3})\s*-->\s*(\d{1,2}:)?(\d{2}):(\d{2})[.,](\d{3})""")
        val blocks = content.split(Regex("""\n{2,}"""))
        for (block in blocks) {
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) continue
            val timeLineIndex = lines.indexOfFirst { it.contains("-->") }
            if (timeLineIndex < 0) continue
            val match = timeRegex.find(lines[timeLineIndex]) ?: continue
            val startMs = parseTimestamp(
                match.groupValues[1].trimEnd(':').toLongOrNull() ?: 0L,
                match.groupValues[2].toLong(),
                match.groupValues[3].toLong(),
                match.groupValues[4].toLong()
            )
            val endMs = parseTimestamp(
                match.groupValues[5].trimEnd(':').toLongOrNull() ?: 0L,
                match.groupValues[6].toLong(),
                match.groupValues[7].toLong(),
                match.groupValues[8].toLong()
            )
            val text = lines.drop(timeLineIndex + 1)
                .joinToString("\n")
                .replace(Regex("<[^>]+>"), "")
                .trim()
            if (text.isNotEmpty() && endMs > startMs) {
                cues.add(SubtitleCue(startMs, endMs, text))
            }
        }
        return cues.sortedBy { it.startMs }
    }

    private fun parseAss(content: String): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()
        val assTime = Regex("""(\d+):(\d{2}):(\d{2})\.(\d{2})""")
        for (line in content.lines()) {
            if (!line.startsWith("Dialogue:", ignoreCase = true)) continue
            val parts = line.substringAfter(":").split(",", limit = 10)
            if (parts.size < 10) continue
            val mStart = assTime.find(parts[1].trim()) ?: continue
            val mEnd = assTime.find(parts[2].trim()) ?: continue
            val startMs = parseTimestamp(
                mStart.groupValues[1].toLong(),
                mStart.groupValues[2].toLong(),
                mStart.groupValues[3].toLong(),
                mStart.groupValues[4].toLong() * 10L
            )
            val endMs = parseTimestamp(
                mEnd.groupValues[1].toLong(),
                mEnd.groupValues[2].toLong(),
                mEnd.groupValues[3].toLong(),
                mEnd.groupValues[4].toLong() * 10L
            )
            val cleanText = parts[9]
                .replace(Regex("""\{[^}]*\}"""), "")
                .replace("\\N", "\n")
                .replace("\\n", "\n")
                .trim()
            if (cleanText.isNotEmpty() && endMs > startMs) {
                cues.add(SubtitleCue(startMs, endMs, cleanText))
            }
        }
        return cues.sortedBy { it.startMs }
    }

    private fun parseTimestamp(hours: Long, mins: Long, secs: Long, millis: Long): Long {
        return ((hours * 3600L) + (mins * 60L) + secs) * 1000L + millis
    }

    fun findCueAt(cues: List<SubtitleCue>, positionMs: Long, syncDelayMs: Long): String? {
        if (cues.isEmpty()) return null
        val adjusted = positionMs - syncDelayMs
        var low = 0
        var high = cues.lastIndex
        while (low <= high) {
            val mid = (low + high) ushr 1
            val cue = cues[mid]
            when {
                adjusted < cue.startMs -> high = mid - 1
                adjusted > cue.endMs -> low = mid + 1
                else -> return cue.text
            }
        }
        return null
    }

    /**
     * Queries OpenSubtitles REST search endpoint by movie/video title.
     */
    suspend fun searchOnlineSubtitles(query: String, language: String = "eng"): Result<List<OnlineSubtitleResult>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val encoded = URLEncoder.encode(query.trim(), "UTF-8")
                val url = "https://rest.opensubtitles.org/search/query-$encoded/sublanguageid-$language"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "MSPlayerAndroid v1.0")
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("OpenSubtitles returned HTTP ${response.code}")
                    }
                    val body = response.body?.string().orEmpty()
                    val jsonArray = JSONArray(body)
                    val results = mutableListOf<OnlineSubtitleResult>()
                    for (i in 0 until minOf(jsonArray.length(), 20)) {
                        val obj = jsonArray.getJSONObject(i)
                        val dlLink = obj.optString("SubDownloadLink", "")
                            .replace(".gz", "")
                        if (dlLink.isBlank()) continue
                        results.add(
                            OnlineSubtitleResult(
                                id = obj.optString("IDSubtitleFile", i.toString()),
                                title = obj.optString("SubFileName", obj.optString("MovieName", query)),
                                language = obj.optString("LanguageName", language.uppercase()),
                                format = obj.optString("SubFormat", "srt").uppercase(),
                                downloadUrl = dlLink,
                                downloads = obj.optString("SubDownloadsCnt", "0").toIntOrNull() ?: 0
                            )
                        )
                    }
                    results
                }
            }
        }

    suspend fun downloadSubtitleCues(url: String): Result<List<SubtitleCue>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "MSPlayerAndroid v1.0")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Download failed (${resp.code})")
                val text = resp.body?.string().orEmpty()
                parseRawText(text)
            }
        }
    }
}

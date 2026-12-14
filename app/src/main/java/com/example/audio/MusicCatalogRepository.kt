package com.example.audio

import android.content.Context
import com.example.model.AudioFormatOption
import com.example.model.AudioTrackItem
import com.example.model.TrackSourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * API-key-free open music explorer fetching real Uzbek and World tracks
 * from public open catalogs (iTunes Open Search API + Internet Archive CC/Public Domain audio).
 */
class MusicCatalogRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    /** Words that must never appear in the Uzbek estrada list (religious recitations, classical maqom). */
    private val uzbekBlockedWords = listOf(
        "quran", "qur'an", "qur’on", "qur'on", "quron", "коран", "куръон", "құран", "tilovat", "tilovati",
        "surah", "sura ", "sure ", "ayat", "oyat", "oyatlar", "сура", "аят",
        "shashmaqom", "shashmaqam", "shash maqom", "shosh maqom", "maqom", "maqam", "шашмаком", "макомы",
        "nasheed", "nasheeds", "azan", "adhan", "namoz", "hadis", "hadith", "duo", "zikr", "dhikr"
    )

    /** Most popular Uzbek estrada artists; each is searched separately and the results are interleaved. */
    private val uzbekEstradaArtists = listOf(
        "Ozodbek Nazarbekov",
        "Shahzoda",
        "Rayhon",
        "Ulug'bek Rahmatullayev",
        "Jasur Umirov",
        "Sevara Nazarkhan",
        "Yalla",
        "Konsta",
        "Xamdam Sobirov",
        "Munisa Rizayeva",
        "Lola Yuldasheva",
        "Yulduz Usmonova",
        "Sherali Jo'rayev",
        "Benom"
    )

    private fun isBlockedUzbek(item: AudioTrackItem): Boolean {
        val hay = "${item.title} ${item.artist}".lowercase()
        return uzbekBlockedWords.any { hay.contains(it) }
    }

    suspend fun fetchUzbekTracks(query: String = ""): List<AudioTrackItem> = withContext(Dispatchers.IO) {
        val q = query.trim()
        val lists: List<List<AudioTrackItem>> = if (q.isBlank()) {
            // Default: the most popular estrada artists, a few songs each
            coroutineScope {
                uzbekEstradaArtists.map { artist ->
                    async {
                        fetchFromItunesOpenSearch(
                            term = artist,
                            sourceType = TrackSourceType.ONLINE_UZBEK,
                            limit = 6
                        )
                    }
                }.awaitAll()
            }
        } else {
            listOf(
                fetchFromItunesOpenSearch(q, TrackSourceType.ONLINE_UZBEK, 30)
            )
        }
        interleave(lists).filterNot(::isBlockedUzbek).distinctBy { it.mediaUri }
    }

    /** Trending tracks from TikTok / Instagram Reels (open iTunes search, API-key free). */
    suspend fun fetchTrendingTracks(query: String = ""): List<AudioTrackItem> = withContext(Dispatchers.IO) {
        val q = query.trim()
        val terms = if (q.isBlank()) {
            listOf("tiktok viral", "instagram reels trending", "tiktok trending 2026", "viral hits")
        } else {
            listOf(q)
        }
        val lists = coroutineScope {
            terms.map { term ->
                async {
                    fetchFromItunesOpenSearch(
                        term = term,
                        sourceType = TrackSourceType.ONLINE_TRENDING,
                        limit = if (q.isBlank()) 12 else 30
                    )
                }
            }.awaitAll()
        }
        interleave(lists).distinctBy { it.mediaUri }
    }

    private fun interleave(lists: List<List<AudioTrackItem>>): List<AudioTrackItem> {
        val out = mutableListOf<AudioTrackItem>()
        val maxLen = lists.maxOfOrNull { it.size } ?: 0
        for (i in 0 until maxLen) {
            lists.forEach { l -> if (i < l.size) out.add(l[i]) }
        }
        return out
    }

    suspend fun fetchWorldTracks(query: String = ""): List<AudioTrackItem> = withContext(Dispatchers.IO) {
        val searchTerm = query.trim().ifBlank { "electronic lofi instrumental" }
        val results = mutableListOf<AudioTrackItem>()

        // 1. Full-length CC / Public Domain tracks from Internet Archive
        results.addAll(fetchFromInternetArchive(
            query = if (query.isBlank()) "(instrumental OR electronic OR classical OR jazz) AND mediatype:audio AND licenseurl:*creativecommons*"
            else "($searchTerm) AND mediatype:audio",
            sourceType = TrackSourceType.ONLINE_WORLD,
            maxItems = 8
        ))

        // 2. Open World catalog via iTunes Open Search API
        results.addAll(fetchFromItunesOpenSearch(
            term = searchTerm,
            sourceType = TrackSourceType.ONLINE_WORLD,
            limit = 18
        ))

        results.distinctBy { it.mediaUri }
    }

    private fun fetchFromItunesOpenSearch(
        term: String,
        sourceType: TrackSourceType,
        limit: Int
    ): List<AudioTrackItem> {
        return runCatching {
            val encoded = URLEncoder.encode(term, "UTF-8")
            val url = "https://itunes.apple.com/search?term=$encoded&media=music&entity=song&limit=$limit"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "MusicEditsObsidianStudio/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string() ?: return emptyList()
                val json = JSONObject(body)
                val items = json.optJSONArray("results") ?: return emptyList()
                val out = mutableListOf<AudioTrackItem>()
                for (i in 0 until items.length()) {
                    val obj = items.optJSONObject(i) ?: continue
                    val previewUrl = obj.optString("previewUrl").takeIf { it.startsWith("http") } ?: continue
                    val trackId = obj.optLong("trackId", i.toLong()).toString()
                    val title = obj.optString("trackName").ifBlank { "Unknown Track" }
                    val artist = obj.optString("artistName").ifBlank { "Artist" }
                    val art = obj.optString("artworkUrl100").replace("100x100", "300x300").takeIf { it.isNotBlank() }
                    out.add(
                        AudioTrackItem(
                            id = "open_$trackId",
                            title = title,
                            artist = artist,
                            durationMs = 30_000L,
                            mediaUri = previewUrl,
                            artworkUrl = art,
                            sourceType = sourceType,
                            formatTag = "M4A",
                            isFullLength = false
                        )
                    )
                }
                out
            }
        }.getOrDefault(emptyList())
    }

    private fun fetchFromInternetArchive(
        query: String,
        sourceType: TrackSourceType,
        maxItems: Int
    ): List<AudioTrackItem> {
        return runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val searchUrl = "https://archive.org/advancedsearch.php?q=$encoded&fl[]=identifier&fl[]=title&fl[]=creator&sort[]=downloads+desc&rows=$maxItems&output=json"
            val req = Request.Builder()
                .url(searchUrl)
                .header("User-Agent", "MusicEditsObsidianStudio/1.0")
                .build()
            val identifiers = mutableListOf<Triple<String, String, String>>()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string() ?: return emptyList()
                val docs = JSONObject(body).optJSONObject("response")?.optJSONArray("docs") ?: return emptyList()
                for (i in 0 until docs.length()) {
                    val d = docs.optJSONObject(i) ?: continue
                    val id = d.optString("identifier").takeIf { it.isNotBlank() } ?: continue
                    val title = d.optString("title").ifBlank { id }
                    val creator = d.optString("creator").ifBlank { "Open Archive" }
                    identifiers.add(Triple(id, title, creator))
                }
            }

            val tracks = mutableListOf<AudioTrackItem>()
            for ((identifier, fallbackTitle, creator) in identifiers.take(5)) {
                runCatching {
                    val metaReq = Request.Builder()
                        .url("https://archive.org/metadata/$identifier/files")
                        .header("User-Agent", "MusicEditsObsidianStudio/1.0")
                        .build()
                    client.newCall(metaReq).execute().use { resp ->
                        if (!resp.isSuccessful) return@runCatching
                        val filesArr = JSONObject(resp.body?.string() ?: "{}").optJSONArray("result") ?: return@runCatching
                        for (j in 0 until filesArr.length()) {
                            val f = filesArr.optJSONObject(j) ?: continue
                            val name = f.optString("name")
                            if (name.endsWith(".mp3", ignoreCase = true) && !name.contains("_64kb")) {
                                val lengthSec = f.optString("length").toDoubleOrNull() ?: 180.0
                                val encodedName = URLEncoder.encode(name, "UTF-8").replace("+", "%20")
                                val directUrl = "https://archive.org/download/$identifier/$encodedName"
                                val cleanTitle = f.optString("title").ifBlank { fallbackTitle }
                                tracks.add(
                                    AudioTrackItem(
                                        id = "ia_${identifier}_$j",
                                        title = cleanTitle,
                                        artist = creator,
                                        durationMs = (lengthSec * 1000.0).toLong().coerceAtLeast(15_000L),
                                        mediaUri = directUrl,
                                        artworkUrl = "https://archive.org/services/img/$identifier",
                                        sourceType = sourceType,
                                        formatTag = "MP3",
                                        isFullLength = true
                                    )
                                )
                                break
                            }
                        }
                    }
                }
            }
            tracks
        }.getOrDefault(emptyList())
    }

    /**
     * Downloads an online track to a temporary local file for studio editing or saving to Music/KarnodAudio.
     */
    suspend fun downloadToTempFile(
        context: Context,
        track: AudioTrackItem,
        onProgress: (Float) -> Unit = {}
    ): File = withContext(Dispatchers.IO) {
        val ext = when {
            track.mediaUri.contains(".mp3", ignoreCase = true) -> "mp3"
            track.mediaUri.contains(".m4a", ignoreCase = true) -> "m4a"
            track.mediaUri.contains(".ogg", ignoreCase = true) -> "ogg"
            else -> track.formatTag.lowercase().ifBlank { "m4a" }
        }
        val cacheDir = File(context.cacheDir, "studio_downloads").apply { if (!exists()) mkdirs() }
        val safeName = track.id.replace(Regex("[^a-zA-Z0-9_]"), "_")
        val outFile = File(cacheDir, "${safeName}.$ext")

        val req = Request.Builder()
            .url(track.mediaUri)
            .header("User-Agent", "MusicEditsObsidianStudio/1.0")
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Download failed (HTTP ${resp.code})")
            }
            val body = resp.body ?: throw IllegalStateException("Empty audio response")
            val total = body.contentLength()
            body.byteStream().use { input ->
                FileOutputStream(outFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    var read: Int
                    var downloaded = 0L
                    while (input.read(buf).also { read = it } != -1) {
                        output.write(buf, 0, read)
                        downloaded += read
                        if (total > 0) {
                            onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                }
            }
        }
        onProgress(1f)
        outFile
    }

    fun inferFormatOption(file: File): AudioFormatOption {
        return when (file.extension.lowercase()) {
            "mp3" -> AudioFormatOption.MP3
            "wav" -> AudioFormatOption.WAV
            "flac" -> AudioFormatOption.FLAC
            "aac" -> AudioFormatOption.AAC
            "ogg" -> AudioFormatOption.OGG
            "opus" -> AudioFormatOption.OPUS
            else -> AudioFormatOption.M4A
        }
    }
}

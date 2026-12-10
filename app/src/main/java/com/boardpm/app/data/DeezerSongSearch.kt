package com.boardpm.app.data

import com.boardpm.app.model.Song
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt

data class SongSearchResult(
    val trackId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val coverUrl: String?
)

data class SongSearchDetails(
    val title: String,
    val artist: String,
    val album: String,
    val bpm: Int?,
    val coverFile: File?
)

interface SongSearchService {
    fun search(query: String, limit: Int = 8): List<SongSearchResult>
    fun fetchDetails(result: SongSearchResult, cacheDir: File): SongSearchDetails
}

class DeezerSongSearch(
    private val gson: Gson = Gson()
) : SongSearchService {

    override fun search(query: String, limit: Int): List<SongSearchResult> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()

        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val url = "$BASE_URL/search?q=$encoded&limit=$limit"
        val json = httpGetText(url)
        return parseSearchResponse(json, gson)
    }

    override fun fetchDetails(result: SongSearchResult, cacheDir: File): SongSearchDetails {
        val trackJson = runCatching { httpGetText("$BASE_URL/track/${result.trackId}") }.getOrNull()
        val parsed = trackJson?.let { parseTrackDetails(it, gson) }

        val coverUrl = parsed?.coverUrl ?: result.coverUrl
        val coverFile = coverUrl?.let { url ->
            runCatching { downloadCoverToCache(url, cacheDir) }.getOrNull()
        }

        return SongSearchDetails(
            title = parsed?.title?.takeIf { it.isNotBlank() } ?: result.title,
            artist = parsed?.artist?.takeIf { it.isNotBlank() } ?: result.artist,
            album = parsed?.album?.takeIf { it.isNotBlank() } ?: result.album,
            bpm = parsed?.bpm,
            coverFile = coverFile
        )
    }

    private fun httpGetText(urlString: String): String {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IOException("Deezer respondió HTTP $code")
            }
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun downloadCoverToCache(urlString: String, cacheDir: File): File? {
        if (!urlString.startsWith("https://") && !urlString.startsWith("http://")) return null
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
        }
        try {
            if (connection.responseCode !in 200..299) return null
            if (!cacheDir.exists()) cacheDir.mkdirs()
            val dest = File(cacheDir, PENDING_COVER_FILENAME)
            connection.inputStream.use { input ->
                dest.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            return dest.takeIf { it.length() > 0L }
        } finally {
            connection.disconnect()
        }
    }

    internal data class DeezerSearchResponse(
        val data: List<DeezerTrackDto>? = null
    )

    internal data class DeezerTrackDto(
        val id: Long = 0L,
        val title: String? = null,
        val bpm: Double? = null,
        val artist: DeezerArtistDto? = null,
        val album: DeezerAlbumDto? = null
    )

    internal data class DeezerArtistDto(
        val name: String? = null
    )

    internal data class DeezerAlbumDto(
        val title: String? = null,
        @SerializedName("cover_big") val coverBig: String? = null,
        @SerializedName("cover_medium") val coverMedium: String? = null
    )

    internal data class ParsedTrackDetails(
        val title: String,
        val artist: String,
        val album: String,
        val bpm: Int?,
        val coverUrl: String?
    )

    companion object {
        private const val BASE_URL = "https://api.deezer.com"
        private const val TIMEOUT_MS = 8_000
        private const val PENDING_COVER_FILENAME = "boardpm_pending_cover.jpg"

        internal fun parseSearchResponse(json: String, gson: Gson = Gson()): List<SongSearchResult> {
            val response = gson.fromJson(json, DeezerSearchResponse::class.java) ?: return emptyList()
            return response.data.orEmpty().mapNotNull { item ->
                val title = item.title?.trim().orEmpty()
                if (item.id <= 0L || title.isEmpty()) return@mapNotNull null
                SongSearchResult(
                    trackId = item.id,
                    title = title,
                    artist = item.artist?.name?.trim().orEmpty(),
                    album = item.album?.title?.trim().orEmpty(),
                    coverUrl = item.album?.coverBig?.takeIf { it.isNotBlank() }
                        ?: item.album?.coverMedium?.takeIf { it.isNotBlank() }
                )
            }
        }

        internal fun parseTrackDetails(json: String, gson: Gson = Gson()): ParsedTrackDetails? {
            val dto = gson.fromJson(json, DeezerTrackDto::class.java) ?: return null
            val validBpm = dto.bpm
                ?.takeIf { it > 0.0 }
                ?.roundToInt()
                ?.takeIf { it in Song.MIN_BPM..Song.MAX_BPM }

            return ParsedTrackDetails(
                title = dto.title?.trim().orEmpty(),
                artist = dto.artist?.name?.trim().orEmpty(),
                album = dto.album?.title?.trim().orEmpty(),
                bpm = validBpm,
                coverUrl = dto.album?.coverBig?.takeIf { it.isNotBlank() }
                    ?: dto.album?.coverMedium?.takeIf { it.isNotBlank() }
            )
        }
    }
}

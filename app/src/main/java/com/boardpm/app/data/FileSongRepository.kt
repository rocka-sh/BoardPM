package com.boardpm.app.data

import com.boardpm.app.model.Song
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import java.io.File

class FileSongRepository(
    private val songsDir: File,
    private val seedSamplesIfEmpty: Boolean = true
) : SongRepository {

    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()

    override val songsRootPath: String
        get() = songsDir.absolutePath

    override fun loadSongs(): List<Song> {
        if (!songsDir.exists()) {
            songsDir.mkdirs()
        }

        val existingDirs = songsDir.listFiles { file -> file.isDirectory }.orEmpty()
        if (existingDirs.isEmpty() && seedSamplesIfEmpty) {
            seedSampleSongs()
        }

        return songsDir.listFiles { file -> file.isDirectory }
            .orEmpty()
            .sortedBy { it.name.lowercase() }
            .mapNotNull { dir -> parseSongDirectory(dir) }
    }

    private fun parseSongDirectory(dir: File): Song? {
        val jsonFile = File(dir, SONG_JSON_NAME).takeIf { it.isFile }
            ?: dir.listFiles { file -> file.isFile && file.extension.equals("json", ignoreCase = true) }
                ?.firstOrNull()
            ?: return null

        val dto = try {
            gson.fromJson(jsonFile.readText(Charsets.UTF_8), SongJsonDto::class.java)
        } catch (_: Exception) {
            return null
        } ?: return null

        val coverFile = findCoverImage(dir)

        return Song(
            id = dir.name,
            name = dto.name?.takeIf { it.isNotBlank() } ?: dir.name,
            artist = dto.artist.orEmpty().trim(),
            chords = dto.chords.orEmpty().trim(),
            rhythm = dto.rhythm?.takeIf { it.isNotBlank() }?.trim() ?: "4/4",
            bpm = (dto.bpm ?: 120).coerceIn(Song.MIN_BPM, Song.MAX_BPM),
            directory = dir,
            coverFile = coverFile
        )
    }

    private fun findCoverImage(dir: File): File? {
        val images = dir.listFiles { file ->
            file.isFile && file.extension.lowercase() in IMAGE_EXTENSIONS
        }.orEmpty()
        if (images.isEmpty()) return null
        return images.firstOrNull { it.nameWithoutExtension.equals("cover", ignoreCase = true) }
            ?: images.sortedBy { it.name.lowercase() }.first()
    }

    private fun seedSampleSongs() {
        val samples = listOf(
            "01_ejemplo_rock" to SongJsonDto(
                name = "Ejemplo Rock",
                artist = "Mi Banda",
                chords = "Am - F - C - G",
                rhythm = "4/4",
                bpm = 120
            ),
            "02_ejemplo_vals" to SongJsonDto(
                name = "Ejemplo Vals",
                artist = "Mi Banda",
                chords = "Em - C - G - D",
                rhythm = "3/4",
                bpm = 96
            )
        )

        samples.forEach { (folderName, dto) ->
            val dir = File(songsDir, folderName)
            if (dir.mkdirs() || dir.isDirectory) {
                File(dir, SONG_JSON_NAME).writeText(gson.toJson(dto), Charsets.UTF_8)
            }
        }
    }

    internal data class SongJsonDto(
        val name: String? = null,
        val artist: String? = null,
        val chords: String? = null,
        val rhythm: String? = null,
        val bpm: Int? = null
    )

    companion object {
        const val SONG_JSON_NAME = "song.json"
        private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp")
    }
}

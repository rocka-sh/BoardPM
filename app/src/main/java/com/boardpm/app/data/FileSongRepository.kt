package com.boardpm.app.data

import com.boardpm.app.model.Setlist
import com.boardpm.app.model.Song
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import java.io.File
import java.io.IOException
import java.text.Normalizer

class FileSongRepository(
    private val songsDir: File,
    private val seedSamplesIfEmpty: Boolean = true,
    private val setlistsDir: File = File(songsDir.parentFile ?: songsDir, "setlists")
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

    override fun createSong(input: NewSongInput): Song {
        if (!songsDir.exists()) {
            songsDir.mkdirs()
        }

        val cleanName = input.name.trim().ifBlank { "Nueva Canción" }
        val cleanArtist = input.artist.trim()
        val cleanAlbum = input.album.trim()
        val cleanChords = input.chords.trim()
        val cleanTonalidad = input.tonalidad.trim()
        val cleanInstrumento = input.instrumento.trim()
        val cleanRhythm = input.rhythm.trim().ifBlank { "4/4" }
        val cleanBpm = input.bpm.coerceIn(Song.MIN_BPM, Song.MAX_BPM)

        val dir = nextAvailableSongDir(slugify(cleanName))
        if (!dir.mkdirs() && !dir.isDirectory) {
            throw IOException("No se pudo crear la carpeta de la canción: ${dir.absolutePath}")
        }

        val dto = SongJsonDto(
            name = cleanName,
            artist = cleanArtist,
            album = cleanAlbum,
            chords = cleanChords,
            tonalidad = cleanTonalidad,
            instrumento = cleanInstrumento,
            rhythm = cleanRhythm,
            bpm = cleanBpm
        )
        File(dir, SONG_JSON_NAME).writeText(gson.toJson(dto), Charsets.UTF_8)

        val coverFile = copyCoverIfProvided(dir, input)

        return Song(
            id = dir.name,
            name = cleanName,
            artist = cleanArtist,
            album = cleanAlbum,
            chords = cleanChords,
            tonalidad = cleanTonalidad,
            instrumento = cleanInstrumento,
            rhythm = cleanRhythm,
            bpm = cleanBpm,
            directory = dir,
            coverFile = coverFile
        )
    }

    override fun updateSong(song: Song, input: NewSongInput): Song {
        val dir = song.directory
        if (!dir.exists() && !dir.mkdirs()) {
            throw IOException("No se pudo acceder a la carpeta: ${dir.absolutePath}")
        }

        val cleanName = input.name.trim().ifBlank { song.name }
        val cleanArtist = input.artist.trim()
        val cleanAlbum = input.album.trim()
        val cleanChords = input.chords.trim()
        val cleanTonalidad = input.tonalidad.trim()
        val cleanInstrumento = input.instrumento.trim()
        val cleanRhythm = input.rhythm.trim().ifBlank { "4/4" }
        val cleanBpm = input.bpm.coerceIn(Song.MIN_BPM, Song.MAX_BPM)

        val dto = SongJsonDto(
            name = cleanName,
            artist = cleanArtist,
            album = cleanAlbum,
            chords = cleanChords,
            tonalidad = cleanTonalidad,
            instrumento = cleanInstrumento,
            rhythm = cleanRhythm,
            bpm = cleanBpm
        )
        val jsonFile = File(dir, SONG_JSON_NAME).takeIf { it.isFile }
            ?: dir.listFiles { file -> file.isFile && file.extension.equals("json", ignoreCase = true) }
                ?.firstOrNull()
            ?: File(dir, SONG_JSON_NAME)
        jsonFile.writeText(gson.toJson(dto), Charsets.UTF_8)

        val updatedCover = if (input.openCoverStream != null) {
            val copied = copyCoverIfProvided(dir, input)
            if (copied != null) {
                // Remove old cover file if its filename/extension differs so findCoverImage stays deterministic.
                val previous = song.coverFile
                if (previous != null && previous.absolutePath != copied.absolutePath) {
                    previous.delete()
                }
                copied
            } else {
                song.coverFile
            }
        } else {
            song.coverFile
        }

        return song.copy(
            name = cleanName,
            artist = cleanArtist,
            album = cleanAlbum,
            chords = cleanChords,
            tonalidad = cleanTonalidad,
            instrumento = cleanInstrumento,
            rhythm = cleanRhythm,
            bpm = cleanBpm,
            coverFile = updatedCover
        )
    }

    override fun deleteSong(song: Song) {
        if (song.directory.exists() && !song.directory.deleteRecursively()) {
            throw IOException("No se pudo eliminar la carpeta: ${song.directory.absolutePath}")
        }
    }

    override fun saveSongNotes(song: Song, content: String): File {
        if (!song.directory.exists()) {
            song.directory.mkdirs()
        }
        val targetFile = song.notesFile?.takeIf { it.isFile }
            ?: findNotesFile(song.directory)
            ?: File(song.directory, LINEA_TNB_NAME)
        targetFile.writeText(content, Charsets.UTF_8)
        return targetFile
    }

    override fun loadSetlists(): List<Setlist> {
        if (!setlistsDir.exists()) {
            setlistsDir.mkdirs()
        }
        return setlistsDir.listFiles { file ->
            file.isFile && file.extension.equals("json", ignoreCase = true)
        }.orEmpty()
            .sortedBy { it.name.lowercase() }
            .mapNotNull { parseSetlistFile(it) }
    }

    override fun createSetlist(name: String, songIds: List<String>): Setlist {
        if (!setlistsDir.exists()) {
            setlistsDir.mkdirs()
        }
        val cleanName = name.trim().ifBlank { "Mi Setlist" }
        val file = nextAvailableFile(setlistsDir, slugify(cleanName), "json")
        val dto = SetlistJsonDto(name = cleanName, songIds = songIds)
        file.writeText(gson.toJson(dto), Charsets.UTF_8)
        return Setlist(
            id = file.nameWithoutExtension,
            name = cleanName,
            songIds = songIds
        )
    }

    override fun updateSetlist(setlist: Setlist, name: String, songIds: List<String>): Setlist {
        if (!setlistsDir.exists()) {
            setlistsDir.mkdirs()
        }
        val cleanName = name.trim().ifBlank { setlist.name }
        val file = File(setlistsDir, "${setlist.id}.json")
        val dto = SetlistJsonDto(name = cleanName, songIds = songIds)
        file.writeText(gson.toJson(dto), Charsets.UTF_8)
        return setlist.copy(name = cleanName, songIds = songIds)
    }

    override fun deleteSetlist(setlist: Setlist) {
        val file = File(setlistsDir, "${setlist.id}.json")
        if (file.exists() && !file.delete()) {
            throw IOException("No se pudo eliminar el setlist: ${file.absolutePath}")
        }
    }

    private fun parseSetlistFile(file: File): Setlist? {
        val dto = try {
            gson.fromJson(file.readText(Charsets.UTF_8), SetlistJsonDto::class.java)
        } catch (_: Exception) {
            return null
        } ?: return null

        return Setlist(
            id = file.nameWithoutExtension,
            name = dto.name?.takeIf { it.isNotBlank() } ?: file.nameWithoutExtension,
            songIds = dto.songIds.orEmpty().filter { it.isNotBlank() }
        )
    }

    private fun copyCoverIfProvided(dir: File, input: NewSongInput): File? {
        val streamProvider = input.openCoverStream ?: return null
        val ext = input.coverExtension
            ?.lowercase()
            ?.takeIf { it in IMAGE_EXTENSIONS }
            ?: "jpg"
        val dest = File(dir, "cover.$ext")
        return try {
            val stream = streamProvider() ?: return null
            stream.use { inputStream ->
                dest.outputStream().use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
            }
            if (dest.length() > 0L) dest else {
                dest.delete()
                null
            }
        } catch (_: IOException) {
            dest.delete()
            null
        }
    }

    private fun nextAvailableSongDir(baseSlug: String): File {
        var candidate = File(songsDir, baseSlug)
        var suffix = 2
        while (candidate.exists()) {
            candidate = File(songsDir, "${baseSlug}_$suffix")
            suffix++
        }
        return candidate
    }

    private fun nextAvailableFile(parentDir: File, baseSlug: String, extension: String): File {
        var candidate = File(parentDir, "$baseSlug.$extension")
        var suffix = 2
        while (candidate.exists()) {
            candidate = File(parentDir, "${baseSlug}_$suffix.$extension")
            suffix++
        }
        return candidate
    }

    private fun slugify(raw: String): String {
        val normalized = Normalizer.normalize(raw, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        val slug = normalized.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(40)
        return slug.ifBlank { "cancion" }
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
        val notesFile = findNotesFile(dir)

        return Song(
            id = dir.name,
            name = dto.name?.takeIf { it.isNotBlank() } ?: dir.name,
            artist = dto.artist.orEmpty().trim(),
            album = dto.album.orEmpty().trim(),
            chords = dto.chords.orEmpty().trim(),
            tonalidad = dto.tonalidad.orEmpty().trim(),
            instrumento = (dto.instrumento ?: dto.instrument).orEmpty().trim(),
            rhythm = dto.rhythm?.takeIf { it.isNotBlank() }?.trim() ?: "4/4",
            bpm = (dto.bpm ?: 120).coerceIn(Song.MIN_BPM, Song.MAX_BPM),
            directory = dir,
            coverFile = coverFile,
            notesFile = notesFile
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

    private fun findNotesFile(dir: File): File? {
        val tnbFiles = dir.listFiles { file ->
            file.isFile && file.extension.equals("tnb", ignoreCase = true)
        }.orEmpty()
        if (tnbFiles.isEmpty()) return null
        return tnbFiles.firstOrNull { it.nameWithoutExtension.equals("linea", ignoreCase = true) }
            ?: tnbFiles.sortedBy { it.name.lowercase() }.first()
    }

    private fun seedSampleSongs() {
        val samples = listOf(
            Triple(
                "01_ejemplo_rock",
                SongJsonDto(
                    name = "Ejemplo Rock",
                    artist = "Mi Banda",
                    album = "Ensayos Vol. 1",
                    chords = "Am - F - C - G",
                    tonalidad = "Am",
                    instrumento = "guitar",
                    rhythm = "4/4",
                    bpm = 120
                ),
                """
                |// Notebook .tnb de ejemplo (guitarra 4/4 heredado del JSON)
                |# Intro y Acordes
                |Progresión principal: **Am - F - C - G**
                |
                |${'$'}intro@tabs{
                |  [E0, A0, D2, (E0, A2, D2)],
                |  [A3~, Ax, D2, -]
                |}
                |
                |# Partitura (Clave de Sol)
                |${'$'}melodia@part(4/4){ [E4, G4, A4, C5] }
                |
                |Repetimos la intro:
                |${'$'}intro
                """.trimMargin()
            ),
            Triple(
                "02_ejemplo_vals",
                SongJsonDto(
                    name = "Ejemplo Vals",
                    artist = "Mi Banda",
                    album = "",
                    chords = "Em - C - G - D",
                    tonalidad = "Em",
                    instrumento = "bass",
                    rhythm = "3/4",
                    bpm = 96
                ),
                """
                |#!bass(3/4)
                |// Bajo en 3/4 con clave de Fa por defecto
                |# Base de bajo
                |${'$'}base@tabs{ [E0, A3, G0], [D0, -, A2~] }
                |
                |${'$'}notas@part{ [E2, C3, G2] }
                |
                |Vuelta 2:
                |${'$'}base
                """.trimMargin()
            )
        )

        samples.forEach { (folderName, dto, sampleNotes) ->
            val dir = File(songsDir, folderName)
            if (dir.mkdirs() || dir.isDirectory) {
                File(dir, SONG_JSON_NAME).writeText(gson.toJson(dto), Charsets.UTF_8)
                File(dir, LINEA_TNB_NAME).writeText(sampleNotes, Charsets.UTF_8)
            }
        }
    }

    internal data class SongJsonDto(
        val name: String? = null,
        val artist: String? = null,
        val album: String? = null,
        val chords: String? = null,
        val tonalidad: String? = null,
        val instrumento: String? = null,
        val instrument: String? = null,
        val rhythm: String? = null,
        val bpm: Int? = null
    )

    internal data class SetlistJsonDto(
        val name: String? = null,
        val songIds: List<String>? = null
    )

    companion object {
        const val SONG_JSON_NAME = "song.json"
        const val LINEA_TNB_NAME = "linea.tnb"
        private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp")
    }
}

package com.boardpm.app.data

import com.boardpm.app.model.Setlist
import com.boardpm.app.model.Song
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import java.io.File
import java.io.IOException

internal data class SongJsonDto(
    val name: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val chords: String? = null,
    val tonalidad: String? = null,
    val key: String? = null,
    val instrumento: String? = null,
    val instrument: String? = null,
    val cuerdas: Int? = null,
    val strings: Int? = null,
    val rhythm: String? = null,
    val bpm: Int? = null
)

class FileSongRepository(
    private val songsDir: File,
    private val seedSamplesIfEmpty: Boolean = true,
    setlistsDir: File = File(songsDir.parentFile ?: songsDir, "setlists")
) : SongRepository {

    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private val setlistStore = SetlistFileStore(setlistsDir, gson)

    override val songsRootPath: String
        get() = songsDir.absolutePath

    override fun loadSongs(): List<Song> {
        if (!songsDir.exists()) {
            songsDir.mkdirs()
        }

        val existingDirs = songsDir.listFiles { file -> file.isDirectory }.orEmpty()
        if (seedSamplesIfEmpty) {
            if (existingDirs.isEmpty()) {
                SampleSongSeeder(songsDir, gson)
            } else {
                ensureSampleShowcaseTnb(songsDir, gson)
            }
        }

        return songsDir.listFiles { file -> file.isDirectory }
            .orEmpty()
            .sortedBy { it.name.lowercase() }
            .mapNotNull { parseSongDirectory(it) }
    }

    override fun createSong(input: NewSongInput): Song {
        if (!songsDir.exists()) {
            songsDir.mkdirs()
        }

        val dto = normalizeSongDto(input, fallbackName = "Nueva Canción")
        val dir = nextAvailableFile(songsDir, slugifyFileName(dto.name.orEmpty(), "cancion"))
        if (!dir.mkdirs() && !dir.isDirectory) {
            throw IOException("No se pudo crear la carpeta de la canción: ${dir.absolutePath}")
        }

        File(dir, SONG_JSON_NAME).writeText(gson.toJson(dto), Charsets.UTF_8)
        val coverFile = copyCoverIfProvided(dir, input)
        return buildSong(dir = dir, dto = dto, coverFile = coverFile, notesFile = null)
    }

    override fun updateSong(song: Song, input: NewSongInput): Song {
        val dir = song.directory
        if (!dir.exists() && !dir.mkdirs()) {
            throw IOException("No se pudo acceder a la carpeta: ${dir.absolutePath}")
        }

        val dto = normalizeSongDto(input, fallbackName = song.name)
        val jsonFile = findSongJsonFile(dir) ?: File(dir, SONG_JSON_NAME)
        jsonFile.writeText(gson.toJson(dto), Charsets.UTF_8)

        val updatedCover = if (input.openCoverStream != null) {
            val copied = copyCoverIfProvided(dir, input)
            if (copied != null) {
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

        return buildSong(dir = dir, dto = dto, coverFile = updatedCover, notesFile = song.notesFile)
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

    override fun loadSetlists(): List<Setlist> = setlistStore.loadAll()

    override fun createSetlist(name: String, songIds: List<String>): Setlist = setlistStore.create(name, songIds)

    override fun updateSetlist(setlist: Setlist, name: String, songIds: List<String>): Setlist =
        setlistStore.update(setlist, name, songIds)

    override fun deleteSetlist(setlist: Setlist) = setlistStore.delete(setlist)

    private fun normalizeSongDto(input: NewSongInput, fallbackName: String): SongJsonDto {
        return SongJsonDto(
            name = input.name.trim().ifBlank { fallbackName },
            artist = input.artist.trim(),
            album = input.album.trim(),
            chords = input.chords.trim(),
            tonalidad = input.key.trim(),
            instrumento = input.instrument.trim(),
            cuerdas = input.stringCount?.takeIf { it in 1..12 },
            rhythm = input.rhythm.trim().ifBlank { "4/4" },
            bpm = input.bpm.coerceIn(Song.MIN_BPM, Song.MAX_BPM)
        )
    }

    private fun parseSongDirectory(dir: File): Song? {
        val jsonFile = findSongJsonFile(dir) ?: return null
        val dto = try {
            gson.fromJson(jsonFile.readText(Charsets.UTF_8), SongJsonDto::class.java)
        } catch (_: Exception) {
            return null
        } ?: return null

        return buildSong(
            dir = dir,
            dto = dto,
            coverFile = findCoverImage(dir),
            notesFile = findNotesFile(dir)
        )
    }

    private fun buildSong(dir: File, dto: SongJsonDto, coverFile: File?, notesFile: File?): Song {
        return Song(
            id = dir.name,
            name = dto.name?.takeIf { it.isNotBlank() } ?: dir.name,
            artist = dto.artist.orEmpty().trim(),
            album = dto.album.orEmpty().trim(),
            chords = dto.chords.orEmpty().trim(),
            key = (dto.tonalidad ?: dto.key).orEmpty().trim(),
            instrument = (dto.instrumento ?: dto.instrument).orEmpty().trim(),
            stringCount = (dto.cuerdas ?: dto.strings)?.takeIf { it in 1..12 },
            rhythm = dto.rhythm?.takeIf { it.isNotBlank() }?.trim() ?: "4/4",
            bpm = (dto.bpm ?: 120).coerceIn(Song.MIN_BPM, Song.MAX_BPM),
            directory = dir,
            coverFile = coverFile,
            notesFile = notesFile
        )
    }

    private fun findSongJsonFile(dir: File): File? {
        return File(dir, SONG_JSON_NAME).takeIf { it.isFile }
            ?: dir.listFiles { file -> file.isFile && file.extension.equals("json", ignoreCase = true) }
                ?.firstOrNull()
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
                dest.outputStream().use { outputStream -> inputStream.copyTo(outputStream) }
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

    companion object {
        const val SONG_JSON_NAME = "song.json"
        const val LINEA_TNB_NAME = "linea.tnb"
        private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp")
    }
}

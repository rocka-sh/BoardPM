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
        if (seedSamplesIfEmpty) {
            if (existingDirs.isEmpty()) {
                seedSampleSongs()
            } else {
                ensureShowcaseTnbInSampleDir()
            }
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
        val cleanKey = input.key.trim()
        val cleanInstrument = input.instrument.trim()
        val cleanStrings = input.stringCount?.takeIf { it in 1..12 }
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
            tonalidad = cleanKey,
            instrumento = cleanInstrument,
            cuerdas = cleanStrings,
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
            key = cleanKey,
            instrument = cleanInstrument,
            stringCount = cleanStrings,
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
        val cleanKey = input.key.trim()
        val cleanInstrument = input.instrument.trim()
        val cleanStrings = input.stringCount?.takeIf { it in 1..12 }
        val cleanRhythm = input.rhythm.trim().ifBlank { "4/4" }
        val cleanBpm = input.bpm.coerceIn(Song.MIN_BPM, Song.MAX_BPM)

        val dto = SongJsonDto(
            name = cleanName,
            artist = cleanArtist,
            album = cleanAlbum,
            chords = cleanChords,
            tonalidad = cleanKey,
            instrumento = cleanInstrument,
            cuerdas = cleanStrings,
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
            key = cleanKey,
            instrument = cleanInstrument,
            stringCount = cleanStrings,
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
        val dto = SongJsonDto(
            name = "Ejemplo Rock",
            artist = "Mi Banda",
            album = "Ensayos Vol. 1",
            chords = "Am - F - C - G",
            tonalidad = "Am",
            instrumento = "guitar",
            cuerdas = 6,
            rhythm = "4/4",
            bpm = 120
        )

        val showcaseTnb = """
            |// Archivo demo completo .tnb (sin audio ni imagen externos)
            |# Ejemplo Rock — Guía completa .tnb
            |Progresión: **Am - F - C - G** (*todos los elementos soportados*)
            |
            |## 1. Tab de Bajo (5 cuerdas, técnicas, duraciones y sostén ~)
            |${'$'}bajo@tabs:bass(4/4, 5){
            |  [hB0, A5h7, A7p5, E3/5],
            |  [D7\5:1, G5b7r5:1, G5v:0.5, Bx:0.25, G<12>:0.25, -:1],
            |  [(A2, D2):2, /E3:1, pA5:1],
            |  [E0, ~, ~, ~],
            |  [~, A2:1, A3:0.5, A5:0.5, -:1]
            |}
            |
            |## 2. Tab de Guitarra (7 cuerdas, E vs e, acordes y técnicas)
            |${'$'}guitarra@tabs:guitar(4/4, 7){
            |  [E0:1, e5:1, (E0, A2, D2):1.5, Ex:0.5],
            |  [G7b9r7v:1, A5h7p5:0.5, e<12>:0.5, /b2:1, -:1],
            |  [e0:3, ~],
            |  [~, B3:1, G2:1, -:1]
            |}
            |
            |## 3. Partitura Clave de Sol (ligadura entre compases y figuras)
            |${'$'}sol@part:G(4/4){
            |  [E4, ~, ~, ~],
            |  [~, C5:1, F#4:0.5, Bb4:0.5, (C4, E4, G4):1],
            |  [D5:3, -]
            |}
            |
            |## 4. Partitura Clave de Fa
            |${'$'}fa@part:F(4/4){
            |  [E2, ~, ~, ~],
            |  [~, G2:1, (E2, B2):1, -:1]
            |}
            |
            |## 5. Partitura de Fa a Sol (Doble Clave automática)
            |${'$'}faASol@part:F(4/4){
            |  [E2:2, B2:2],
            |  [C4:1, E4:1, G5:1, B6:1]
            |}
            |
            |## 6. Reuso de variable (${'$'}bajo)
            |${'$'}bajo
        """.trimMargin()

        val dir = File(songsDir, "01_ejemplo_rock")
        if (dir.mkdirs() || dir.isDirectory) {
            File(dir, SONG_JSON_NAME).writeText(gson.toJson(dto), Charsets.UTF_8)
            File(dir, LINEA_TNB_NAME).writeText(showcaseTnb, Charsets.UTF_8)
        }
    }

    private fun ensureShowcaseTnbInSampleDir() {
        val sampleDir = File(songsDir, "01_ejemplo_rock")
        if (!sampleDir.isDirectory) return
        val hasNonEmptyTnb = sampleDir.listFiles { f ->
            f.isFile && f.extension.equals("tnb", ignoreCase = true) && f.readText(Charsets.UTF_8).isNotBlank()
        }.orEmpty().isNotEmpty()
        if (!hasNonEmptyTnb) {
            seedSampleSongs()
        }
    }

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

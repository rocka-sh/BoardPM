package com.boardpm.app

import com.boardpm.app.audio.ClickSynth
import com.boardpm.app.audio.MetronomeClock
import com.boardpm.app.data.DeezerSongSearch
import com.boardpm.app.data.FileSongRepository
import com.boardpm.app.data.NewSongInput
import com.boardpm.app.model.Song
import com.boardpm.app.model.SongCatalogSorter
import com.boardpm.app.model.TrackListRow
import com.boardpm.app.model.TrackSortMode
import com.boardpm.app.viewmodel.MetronomeViewModel
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File

class BoardPmUnitTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun songRhythmParsesBeatsPerBar() {
        assertEquals(4, Song.parseBeatsPerBar("4/4"))
        assertEquals(3, Song.parseBeatsPerBar("3/4"))
        assertEquals(6, Song.parseBeatsPerBar("6/8"))
        assertEquals(4, Song.parseBeatsPerBar("invalid"))
        assertEquals(16, Song.parseBeatsPerBar("32/8"))
    }

    @Test
    fun clickSynthProducesExactBeatLengthAndAudioSamples() {
        assertEquals(22_050, ClickSynth.samplesPerBeat(bpm = 120, sampleRate = 44_100))
        assertEquals(44_100, ClickSynth.samplesPerBeat(bpm = 60, sampleRate = 44_100))

        val click = ClickSynth.generateClick(frequencyHz = 1200.0, amplitude = 0.85, durationMs = 25)
        assertEquals(1102, click.size)
        assertTrue(click.any { it != 0.toShort() })
    }

    @Test
    fun repositorySeedsWhenEmptyAndLoadsSongDirectoriesWithImages() {
        val root = tempFolder.newFolder("songs_seed")
        val repo = FileSongRepository(root)
        val seeded = repo.loadSongs()
        assertEquals(2, seeded.size)
        assertEquals("Ejemplo Rock", seeded[0].name)
        assertEquals(4, seeded[0].beatsPerBar)
        assertEquals("linea.txt", seeded[0].notesFile?.name)
        assertEquals(3, seeded[1].beatsPerBar)
        assertEquals("linea.txt", seeded[1].notesFile?.name)

        val customRoot = tempFolder.newFolder("songs_custom")
        val validDir = File(customRoot, "a_song").apply { mkdirs() }
        File(validDir, "song.json").writeText(
            """{"name":"Mi Rolita","artist":"Banda X","chords":"G - D - Em - C","rhythm":"6/8","bpm":145}"""
        )
        val cover = File(validDir, "cover.png").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val tabs = File(validDir, "tabs.txt").apply { writeText("e|--0--3--|") }

        val brokenDir = File(customRoot, "b_corrupt").apply { mkdirs() }
        File(brokenDir, "song.json").writeText("{bad json")

        val loaded = FileSongRepository(customRoot, seedSamplesIfEmpty = false).loadSongs()
        assertEquals(1, loaded.size)
        assertEquals("Mi Rolita", loaded[0].name)
        assertEquals("Banda X", loaded[0].artist)
        assertEquals("G - D - Em - C", loaded[0].chords)
        assertEquals("6/8", loaded[0].rhythm)
        assertEquals(145, loaded[0].bpm)
        assertEquals(cover.absolutePath, loaded[0].coverFile?.absolutePath)
        assertEquals(tabs.absolutePath, loaded[0].notesFile?.absolutePath)
    }

    @Test
    fun viewModelAdjustsBpmInRamOnlyAndControlsClock() {
        val root = tempFolder.newFolder("songs_vm")
        val songDir = File(root, "01_track").apply { mkdirs() }
        val jsonFile = File(songDir, "song.json")
        val originalJson = """{"name":"Tema 1","artist":"Artista","chords":"C - G","rhythm":"4/4","bpm":100}"""
        jsonFile.writeText(originalJson)

        val songDir2 = File(root, "02_track").apply { mkdirs() }
        File(songDir2, "song.json").writeText(
            """{"name":"Tema 2","artist":"Artista","chords":"Am - F","rhythm":"3/4","bpm":90}"""
        )

        val fakeClock = FakeClock()
        val vm = MetronomeViewModel(FileSongRepository(root, seedSamplesIfEmpty = false), fakeClock)

        // Start playback and receive beat ticks
        vm.togglePlay()
        assertTrue(vm.uiState.value.isPlaying)
        assertEquals(100, fakeClock.lastBpm)
        assertEquals(4, fakeClock.lastBeatsPerBar)

        fakeClock.emitBeat(2)
        assertEquals(2, vm.uiState.value.currentBeat)

        // Adjust BPM in RAM only; live clock updates, disk JSON untouched
        vm.adjustBpm(5)
        assertEquals(105, vm.uiState.value.currentSong?.bpm)
        assertEquals(105, fakeClock.lastBpm)
        assertEquals(originalJson, jsonFile.readText())

        // Switching song stops playback and wraps cleanly
        vm.nextSong()
        assertFalse(vm.uiState.value.isPlaying)
        assertEquals(-1, vm.uiState.value.currentBeat)
        assertEquals("Tema 2", vm.uiState.value.currentSong?.name)

        // Switching back preserves RAM BPM edit
        vm.previousSong()
        assertEquals("Tema 1", vm.uiState.value.currentSong?.name)
        assertEquals(105, vm.uiState.value.currentSong?.bpm)
    }

    @Test
    fun createSongCreatesDirectoryJsonCopiesImageAndAvoidsCollisions() {
        val root = tempFolder.newFolder("songs_create")
        val repo = FileSongRepository(root, seedSamplesIfEmpty = false)
        val fakeClock = FakeClock()
        val vm = MetronomeViewModel(repo, fakeClock)

        val imageBytes = byteArrayOf(10, 20, 30, 40)
        val firstResult = vm.addSong(
            NewSongInput(
                name = "Canción Nueva",
                artist = "Banda Norte",
                album = "Disco Uno",
                chords = "Dm - Bb - F - C",
                tonalidad = "Dm",
                rhythm = "4/4",
                bpm = 132,
                coverExtension = "png",
                openCoverStream = { ByteArrayInputStream(imageBytes) }
            )
        )
        assertTrue(firstResult.isSuccess)
        val created = firstResult.getOrThrow()
        assertEquals("cancion_nueva", created.id)
        assertEquals("Disco Uno", created.album)
        assertEquals("Dm", created.tonalidad)
        assertTrue(File(created.directory, "song.json").isFile)
        assertNotNull(created.coverFile)
        assertEquals("cover.png", created.coverFile?.name)
        assertArrayEquals(imageBytes, created.coverFile?.readBytes())
        assertEquals("Canción Nueva", vm.uiState.value.currentSong?.name)

        // Adding a song with the same name creates a distinct directory without overwriting
        val duplicateResult = vm.addSong(
            NewSongInput(
                name = "Canción Nueva",
                artist = "Otra Versión",
                chords = "Am - G",
                rhythm = "3/4",
                bpm = 90
            )
        )
        assertTrue(duplicateResult.isSuccess)
        assertEquals("cancion_nueva_2", duplicateResult.getOrThrow().id)

        // Reloading from disk returns both persisted songs including album
        val reloaded = repo.loadSongs()
        assertEquals(2, reloaded.size)
        assertEquals("Disco Uno", reloaded[0].album)
        assertEquals("Dm", reloaded[0].tonalidad)
        assertEquals("cover.png", reloaded[0].coverFile?.name)
        assertEquals(132, reloaded[0].bpm)
        assertEquals("3/4", reloaded[1].rhythm)
    }

    @Test
    fun saveSongNotesCreatesOrUpdatesTxtWithoutPausingMetronome() {
        val root = tempFolder.newFolder("songs_notes")
        val noTxtDir = File(root, "01_sin_txt").apply { mkdirs() }
        File(noTxtDir, "song.json").writeText(
            """{"name":"Sin Txt","artist":"Banda","chords":"C - G","rhythm":"4/4","bpm":110}"""
        )

        val withTxtDir = File(root, "02_con_txt").apply { mkdirs() }
        File(withTxtDir, "song.json").writeText(
            """{"name":"Con Txt","artist":"Banda","chords":"Am - F","rhythm":"4/4","bpm":120}"""
        )
        val existingTabs = File(withTxtDir, "tabs.txt").apply { writeText("old tab") }

        val repo = FileSongRepository(root, seedSamplesIfEmpty = false)
        val fakeClock = FakeClock()
        val vm = MetronomeViewModel(repo, fakeClock)

        // Start playing, then create a brand-new linea.txt without stopping playback
        vm.togglePlay()
        assertTrue(vm.uiState.value.isPlaying)
        val createResult = vm.saveSongNotes("01_sin_txt", "e|--0--3--5--|")
        assertTrue(createResult.isSuccess)
        assertTrue(vm.uiState.value.isPlaying)
        assertEquals(0, fakeClock.stoppedCount)
        val createdFile = File(noTxtDir, "linea.txt")
        assertTrue(createdFile.isFile)
        assertEquals("e|--0--3--5--|", createdFile.readText())
        assertEquals(createdFile.absolutePath, vm.uiState.value.currentSong?.notesFile?.absolutePath)

        // Switch to song with existing tabs.txt and edit it in place
        vm.selectSong("02_con_txt")
        val updateResult = vm.saveSongNotes("02_con_txt", "updated tab")
        assertTrue(updateResult.isSuccess)
        assertEquals("updated tab", existingTabs.readText())
    }

    @Test
    fun catalogSorterGroupsCaseInsensitivelyAndOrdersMissingAlbumAndArtistLast() {
        val dummyDir = tempFolder.newFolder("dummy_sort")
        fun song(id: String, name: String, artist: String, album: String) = Song(
            id = id,
            name = name,
            artist = artist,
            album = album,
            chords = "",
            rhythm = "4/4",
            bpm = 120,
            directory = dummyDir
        )

        val songs = listOf(
            song("1", "zeta", "", ""),
            song("2", "Nothing Else Matters", "METALLICA", "black album"),
            song("3", "Enter Sandman", "Metallica", "Black Album"),
            song("4", "Demo Riff", "metallica ", ""),
            song("5", "Creep", "Radiohead", "Pablo Honey"),
            song("6", "alfa", "", "Sueltas")
        )

        // Carousel cycle check
        assertEquals(TrackSortMode.ARTIST_ALPHA, TrackSortMode.ARTIST_ALBUM_ALPHA.next())
        assertEquals(TrackSortMode.ALPHABETICAL, TrackSortMode.ARTIST_ALPHA.next())
        assertEquals(TrackSortMode.ARTIST_ALBUM_ALPHA, TrackSortMode.ALPHABETICAL.next())

        // 1. Default: Artist -> Album -> Alphabetical (case-insensitive grouping, missing album at end of artist, missing artist at very end)
        val byArtistAlbum = SongCatalogSorter.buildRows(songs, TrackSortMode.ARTIST_ALBUM_ALPHA)
        val labelsArtistAlbum = byArtistAlbum.map { row ->
            when (row) {
                is TrackListRow.ArtistHeader -> "A:${row.title}"
                is TrackListRow.AlbumHeader -> "L:${row.title}"
                is TrackListRow.SongItem -> "S:${row.song.name}"
            }
        }
        assertEquals(
            listOf(
                "A:METALLICA",
                "L:black album",
                "S:Enter Sandman",
                "S:Nothing Else Matters",
                "L:Sin álbum",
                "S:Demo Riff",
                "A:Radiohead",
                "L:Pablo Honey",
                "S:Creep",
                "A:Sin artista",
                "L:Sueltas",
                "S:alfa",
                "L:Sin álbum",
                "S:zeta"
            ),
            labelsArtistAlbum
        )

        // 2. Artist -> Alphabetical (no album headers, missing artist at very end)
        val byArtist = SongCatalogSorter.buildRows(songs, TrackSortMode.ARTIST_ALPHA)
        val labelsArtist = byArtist.map { row ->
            when (row) {
                is TrackListRow.ArtistHeader -> "A:${row.title}"
                is TrackListRow.AlbumHeader -> "L:${row.title}"
                is TrackListRow.SongItem -> "S:${row.song.name}"
            }
        }
        assertEquals(
            listOf(
                "A:METALLICA",
                "S:Demo Riff",
                "S:Enter Sandman",
                "S:Nothing Else Matters",
                "A:Radiohead",
                "S:Creep",
                "A:Sin artista",
                "S:alfa",
                "S:zeta"
            ),
            labelsArtist
        )

        // 3. Flat Alphabetical (case-insensitive)
        val flatAlpha = SongCatalogSorter.buildRows(songs, TrackSortMode.ALPHABETICAL)
            .map { (it as TrackListRow.SongItem).song.name }
        assertEquals(
            listOf("alfa", "Creep", "Demo Riff", "Enter Sandman", "Nothing Else Matters", "zeta"),
            flatAlpha
        )
    }

    @Test
    fun updateAndDeleteSongPersistChangesAndKeepPlaybackStateSafe() {
        val root = tempFolder.newFolder("songs_edit_delete")
        val dir1 = File(root, "01_primera").apply { mkdirs() }
        File(dir1, "song.json").writeText(
            """{"name":"Primera","artist":"Banda A","album":"Alb 1","chords":"C - G","rhythm":"4/4","bpm":100}"""
        )
        val notes1 = File(dir1, "linea.txt").apply { writeText("tab original") }
        File(dir1, "cover.jpg").writeBytes(byteArrayOf(1, 2))

        val dir2 = File(root, "02_segunda").apply { mkdirs() }
        File(dir2, "song.json").writeText(
            """{"name":"Segunda","artist":"Banda B","album":"Alb 2","chords":"Am - F","rhythm":"3/4","bpm":90}"""
        )

        val repo = FileSongRepository(root, seedSamplesIfEmpty = false)
        val fakeClock = FakeClock()
        val vm = MetronomeViewModel(repo, fakeClock)

        // Play song 1, then edit its metadata and replace cover.jpg -> cover.png
        vm.togglePlay()
        val editRes = vm.updateSong(
            "01_primera",
            NewSongInput(
                name = "Primera Editada",
                artist = "Banda A+",
                album = "Alb Nuevo",
                chords = "D - A",
                rhythm = "6/8",
                bpm = 135,
                coverExtension = "png",
                openCoverStream = { ByteArrayInputStream(byteArrayOf(9, 8, 7)) }
            )
        )
        assertTrue(editRes.isSuccess)
        assertEquals("Primera Editada", vm.uiState.value.currentSong?.name)
        assertEquals(135, fakeClock.lastBpm)
        assertEquals(6, fakeClock.lastBeatsPerBar)
        assertTrue(notes1.isFile)
        assertEquals("tab original", notes1.readText())
        assertFalse(File(dir1, "cover.jpg").exists())
        assertTrue(File(dir1, "cover.png").isFile)

        // Delete non-active song 2 -> song 1 keeps playing and stays selected
        val del2 = vm.deleteSong("02_segunda")
        assertTrue(del2.isSuccess)
        assertFalse(dir2.exists())
        assertEquals(1, vm.uiState.value.songs.size)
        assertTrue(vm.uiState.value.isPlaying)
        assertEquals("01_primera", vm.uiState.value.currentSong?.id)

        // Delete active song 1 -> stops playback and removes directory
        val del1 = vm.deleteSong("01_primera")
        assertTrue(del1.isSuccess)
        assertFalse(dir1.exists())
        assertFalse(vm.uiState.value.isPlaying)
        assertTrue(vm.uiState.value.songs.isEmpty())
    }

    @Test
    fun deezerParsingExtractsMetadataCoverAndValidBpm() {
        val searchJson = """
            {
              "data": [
                {
                  "id": 3135556,
                  "title": "Enter Sandman",
                  "artist": { "name": "Metallica" },
                  "album": {
                    "title": "Metallica",
                    "cover_big": "https://cdn.deezer.com/big.jpg",
                    "cover_medium": "https://cdn.deezer.com/med.jpg"
                  }
                },
                {
                  "id": 999,
                  "title": "Fallback Cover",
                  "artist": { "name": "Band" },
                  "album": {
                    "title": "EP",
                    "cover_medium": "https://cdn.deezer.com/med2.jpg"
                  }
                }
              ]
            }
        """.trimIndent()

        val results = DeezerSongSearch.parseSearchResponse(searchJson)
        assertEquals(2, results.size)
        assertEquals("Enter Sandman", results[0].title)
        assertEquals("Metallica", results[0].artist)
        assertEquals("Metallica", results[0].album)
        assertEquals("https://cdn.deezer.com/big.jpg", results[0].coverUrl)
        assertEquals("https://cdn.deezer.com/med2.jpg", results[1].coverUrl)

        val detailWithBpm = DeezerSongSearch.parseTrackDetails(
            """{"id":3135556,"title":"Enter Sandman","bpm":123.4,"artist":{"name":"Metallica"},"album":{"title":"Metallica"}}"""
        )
        assertNotNull(detailWithBpm)
        assertEquals(123, detailWithBpm?.bpm)

        val detailZeroBpm = DeezerSongSearch.parseTrackDetails(
            """{"id":999,"title":"No BPM","bpm":0,"artist":{"name":"Band"},"album":{"title":"EP"}}"""
        )
        assertNotNull(detailZeroBpm)
        assertEquals(null, detailZeroBpm?.bpm)
    }

    private class FakeClock : MetronomeClock {
        var lastBpm: Int = 0
        var lastBeatsPerBar: Int = 0
        var stoppedCount: Int = 0
        private var beatCallback: ((Int) -> Unit)? = null

        override fun start(bpm: Int, beatsPerBar: Int, onBeat: (beatIndex: Int) -> Unit) {
            lastBpm = bpm
            lastBeatsPerBar = beatsPerBar
            beatCallback = onBeat
        }

        override fun updateTempo(bpm: Int, beatsPerBar: Int) {
            lastBpm = bpm
            lastBeatsPerBar = beatsPerBar
        }

        override fun stop() {
            stoppedCount++
            beatCallback = null
        }

        override fun release() {
            stop()
        }

        fun emitBeat(beat: Int) {
            beatCallback?.invoke(beat)
        }
    }
}

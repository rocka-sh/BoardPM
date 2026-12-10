package com.boardpm.app

import com.boardpm.app.audio.ClickSynth
import com.boardpm.app.audio.MetronomeClock
import com.boardpm.app.data.FileSongRepository
import com.boardpm.app.model.Song
import com.boardpm.app.viewmodel.MetronomeViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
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
        assertEquals(3, seeded[1].beatsPerBar)

        val customRoot = tempFolder.newFolder("songs_custom")
        val validDir = File(customRoot, "a_song").apply { mkdirs() }
        File(validDir, "song.json").writeText(
            """{"name":"Mi Rolita","artist":"Banda X","chords":"G - D - Em - C","rhythm":"6/8","bpm":145}"""
        )
        val cover = File(validDir, "cover.png").apply { writeBytes(byteArrayOf(1, 2, 3)) }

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

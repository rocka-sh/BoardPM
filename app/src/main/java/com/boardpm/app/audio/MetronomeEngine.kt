package com.boardpm.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Process
import com.boardpm.app.model.Song
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

object ClickSynth {
    const val DEFAULT_SAMPLE_RATE = 48_000

    fun samplesPerBeat(bpm: Int, sampleRate: Int = DEFAULT_SAMPLE_RATE): Int {
        val clampedBpm = bpm.coerceIn(Song.MIN_BPM, Song.MAX_BPM)
        return ((sampleRate.toLong() * 60L) / clampedBpm).toInt().coerceAtLeast(1)
    }

    /** Synthesizes a short percussive click (fast attack + exponential decay) in 16-bit PCM. */
    fun generateClick(
        frequencyHz: Double,
        amplitude: Double,
        durationMs: Int = 25,
        sampleRate: Int = DEFAULT_SAMPLE_RATE
    ): ShortArray {
        val totalSamples = ((sampleRate.toLong() * durationMs) / 1000L).toInt().coerceAtLeast(1)
        val attackSamples = (sampleRate / 1000).coerceAtLeast(1) // 1 ms fade-in avoids speaker pop
        val samples = ShortArray(totalSamples)

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val attack = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
            val decay = exp(-t * 140.0)
            val wave = sin(2.0 * PI * frequencyHz * t) + 0.25 * sin(4.0 * PI * frequencyHz * t)
            val value = (wave * amplitude * attack * decay * Short.MAX_VALUE)
                .coerceIn(Short.MIN_VALUE.toDouble(), Short.MAX_VALUE.toDouble())
            samples[i] = value.toInt().toShort()
        }
        return samples
    }
}

/**
 * Generates PCM chunks and delays beat callbacks until AudioTrack's playback head
 * actually reaches each beat's starting frame, keeping LEDs synced with audio.
 */
internal class BeatTimeline(
    private val sampleRate: Int = ClickSynth.DEFAULT_SAMPLE_RATE
) {
    private data class ScheduledBeat(val frame: Long, val beatIndex: Int)

    private val scheduled = ArrayDeque<ScheduledBeat>()
    private var currentFrame: Long = 0L
    private var beatIndex: Int = 0
    private var sampleInBeat: Int = 0

    fun reset(startFrame: Long = 0L) {
        scheduled.clear()
        currentFrame = startFrame
        beatIndex = 0
        sampleInBeat = 0
    }

    fun fillChunk(
        chunk: ShortArray,
        bpm: Int,
        beatsPerBar: Int,
        accentClick: ShortArray,
        regularClick: ShortArray
    ) {
        val totalBeatSamples = ClickSynth.samplesPerBeat(bpm, sampleRate)
        val beats = beatsPerBar.coerceIn(1, 16)
        if (beatIndex >= beats) {
            beatIndex = 0
        }

        for (i in chunk.indices) {
            if (sampleInBeat == 0) {
                scheduled.addLast(ScheduledBeat(frame = currentFrame + i, beatIndex = beatIndex))
            }
            val click = if (beatIndex == 0) accentClick else regularClick
            chunk[i] = if (sampleInBeat < click.size) click[sampleInBeat] else 0

            sampleInBeat++
            if (sampleInBeat >= totalBeatSamples) {
                sampleInBeat = 0
                beatIndex = (beatIndex + 1) % beats
            }
        }
        currentFrame += chunk.size
    }

    fun drainDueBeats(playbackHeadFrames: Long, onBeat: (Int) -> Unit) {
        while (scheduled.isNotEmpty() && playbackHeadFrames > scheduled.first().frame) {
            val due = scheduled.removeFirst()
            onBeat(due.beatIndex)
        }
    }
}

class MetronomeEngine : MetronomeClock {

    private val keepThreadAlive = AtomicBoolean(false)
    private val standbyRequested = AtomicBoolean(false)
    private val playing = AtomicBoolean(false)
    private val restartPending = AtomicBoolean(false)
    private val beatCallbackRef = AtomicReference<((Int) -> Unit)?>(null)

    @Volatile
    private var currentBpm: Int = 120

    @Volatile
    private var currentBeatsPerBar: Int = 4

    private var workerThread: Thread? = null

    @Synchronized
    override fun start(bpm: Int, beatsPerBar: Int, onBeat: (beatIndex: Int) -> Unit) {
        currentBpm = bpm.coerceIn(Song.MIN_BPM, Song.MAX_BPM)
        currentBeatsPerBar = beatsPerBar.coerceIn(1, 16)
        beatCallbackRef.set(onBeat)
        restartPending.set(true)
        playing.set(true)
        ensureWorkerRunning()
    }

    override fun updateTempo(bpm: Int, beatsPerBar: Int) {
        currentBpm = bpm.coerceIn(Song.MIN_BPM, Song.MAX_BPM)
        currentBeatsPerBar = beatsPerBar.coerceIn(1, 16)
    }

    @Synchronized
    override fun stop() {
        playing.set(false)
        restartPending.set(false)
        beatCallbackRef.set(null)
        if (!standbyRequested.get()) {
            stopWorker()
        }
    }

    @Synchronized
    override fun setStandbyActive(active: Boolean) {
        standbyRequested.set(active)
        if (active) {
            ensureWorkerRunning()
        } else if (!playing.get()) {
            stopWorker()
        }
    }

    @Synchronized
    override fun release() {
        standbyRequested.set(false)
        playing.set(false)
        beatCallbackRef.set(null)
        stopWorker()
    }

    private fun ensureWorkerRunning() {
        val existing = workerThread
        if (existing != null && existing.isAlive && keepThreadAlive.get()) {
            return
        }
        keepThreadAlive.set(true)
        val thread = Thread({ runAudioLoop() }, "BoardPM-Audio")
        workerThread = thread
        thread.start()
    }

    private fun stopWorker() {
        keepThreadAlive.set(false)
        val thread = workerThread
        workerThread = null
        if (thread != null && thread !== Thread.currentThread()) {
            thread.interrupt()
            try {
                thread.join(300)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
    }

    private fun runAudioLoop() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)

        // Match device native mixer rate so AudioFlinger grants the fast low-latency path.
        val sampleRate = AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC)
            .takeIf { it in 8_000..192_000 } ?: ClickSynth.DEFAULT_SAMPLE_RATE
        val accentClick = ClickSynth.generateClick(
            frequencyHz = 1200.0,
            amplitude = 0.85,
            sampleRate = sampleRate
        )
        val regularClick = ClickSynth.generateClick(
            frequencyHz = 800.0,
            amplitude = 0.60,
            sampleRate = sampleRate
        )
        val chunkSamples = (sampleRate / 200).coerceAtLeast(128) // ~5 ms chunks
        val chunk = ShortArray(chunkSamples)

        while (keepThreadAlive.get() && (playing.get() || standbyRequested.get())) {
            val audioTrack = createLowLatencyTrack(sampleRate) ?: run {
                keepThreadAlive.set(false)
                playing.set(false)
                return
            }

            val timeline = BeatTimeline(sampleRate)
            var writtenFrames = 0L

            try {
                audioTrack.play()
                while (keepThreadAlive.get() && (playing.get() || standbyRequested.get())) {
                    if (playing.get()) {
                        if (restartPending.getAndSet(false)) {
                            // Drop queued standby silence so beat 0 hits the Bluetooth/audio pipeline first.
                            audioTrack.pause()
                            audioTrack.flush()
                            val baseHead = audioTrack.playbackHeadPosition.toLong() and 0xFFFFFFFFL
                            timeline.reset(baseHead)
                            writtenFrames = baseHead

                            timeline.fillChunk(
                                chunk = chunk,
                                bpm = currentBpm,
                                beatsPerBar = currentBeatsPerBar,
                                accentClick = accentClick,
                                regularClick = regularClick
                            )
                            writtenFrames += chunk.size
                            if (audioTrack.write(chunk, 0, chunk.size) < 0) break
                            audioTrack.play()

                            val headAfterStart = audioTrack.playbackHeadPosition.toLong() and 0xFFFFFFFFL
                            emitDueIfPlaying(timeline, headAfterStart)
                            continue
                        }

                        timeline.fillChunk(
                            chunk = chunk,
                            bpm = currentBpm,
                            beatsPerBar = currentBeatsPerBar,
                            accentClick = accentClick,
                            regularClick = regularClick
                        )
                        writtenFrames += chunk.size

                        val headBefore = audioTrack.playbackHeadPosition.toLong() and 0xFFFFFFFFL
                        emitDueIfPlaying(timeline, headBefore)

                        val written = audioTrack.write(chunk, 0, chunk.size)
                        if (written < 0) {
                            break // Output route may have changed; outer loop recreates the track.
                        }

                        val headAfter = audioTrack.playbackHeadPosition.toLong() and 0xFFFFFFFFL
                        emitDueIfPlaying(timeline, headAfter)
                    } else {
                        timeline.reset(writtenFrames)
                        chunk.fill(0)
                        val written = audioTrack.write(
                            chunk,
                            0,
                            chunk.size,
                            AudioTrack.WRITE_NON_BLOCKING
                        )
                        if (written < 0) break
                        if (written > 0) {
                            writtenFrames += written
                            continue
                        }
                        // Buffer is full enough to keep A2DP awake; sleep 2 ms so PLAY reacts at once.
                        try {
                            Thread.sleep(2)
                        } catch (_: InterruptedException) {
                            if (!keepThreadAlive.get()) break
                        }
                    }
                }
            } finally {
                try {
                    audioTrack.pause()
                    audioTrack.flush()
                    audioTrack.stop()
                } catch (_: IllegalStateException) {
                    // Track may already be stopped.
                }
                audioTrack.release()
            }
        }
    }

    private fun emitDueIfPlaying(timeline: BeatTimeline, headFrames: Long) {
        val callback = beatCallbackRef.get() ?: return
        if (!playing.get()) return
        timeline.drainDueBeats(headFrames) { beat ->
            if (playing.get()) {
                callback(beat)
            }
        }
    }

    private fun createLowLatencyTrack(sampleRate: Int): AudioTrack? {
        val minBufferBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBufferBytes <= 0) return null

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBufferBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .build()

        if (track.state != AudioTrack.STATE_INITIALIZED) {
            track.release()
            return null
        }
        return track
    }
}

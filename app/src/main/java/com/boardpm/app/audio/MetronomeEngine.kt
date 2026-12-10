package com.boardpm.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import com.boardpm.app.model.Song
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

object ClickSynth {
    const val SAMPLE_RATE = 44_100

    fun samplesPerBeat(bpm: Int, sampleRate: Int = SAMPLE_RATE): Int {
        val clampedBpm = bpm.coerceIn(Song.MIN_BPM, Song.MAX_BPM)
        return ((sampleRate.toLong() * 60L) / clampedBpm).toInt().coerceAtLeast(1)
    }

    /** Synthesizes a short percussive click (fast attack + exponential decay) in 16-bit PCM. */
    fun generateClick(
        frequencyHz: Double,
        amplitude: Double,
        durationMs: Int = 25,
        sampleRate: Int = SAMPLE_RATE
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

class MetronomeEngine : MetronomeClock {

    private val accentClick: ShortArray = ClickSynth.generateClick(
        frequencyHz = 1200.0,
        amplitude = 0.85
    )
    private val regularClick: ShortArray = ClickSynth.generateClick(
        frequencyHz = 800.0,
        amplitude = 0.60
    )

    private val running = AtomicBoolean(false)

    @Volatile
    private var currentBpm: Int = 120

    @Volatile
    private var currentBeatsPerBar: Int = 4

    private var workerThread: Thread? = null

    @Synchronized
    override fun start(bpm: Int, beatsPerBar: Int, onBeat: (beatIndex: Int) -> Unit) {
        stop()
        currentBpm = bpm.coerceIn(Song.MIN_BPM, Song.MAX_BPM)
        currentBeatsPerBar = beatsPerBar.coerceIn(1, 16)
        running.set(true)

        val thread = Thread({ runAudioLoop(onBeat) }, "BoardPM-Audio")
        workerThread = thread
        thread.start()
    }

    override fun updateTempo(bpm: Int, beatsPerBar: Int) {
        currentBpm = bpm.coerceIn(Song.MIN_BPM, Song.MAX_BPM)
        currentBeatsPerBar = beatsPerBar.coerceIn(1, 16)
    }

    @Synchronized
    override fun stop() {
        running.set(false)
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

    override fun release() {
        stop()
    }

    private fun runAudioLoop(onBeat: (beatIndex: Int) -> Unit) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)

        val minBufferBytes = AudioTrack.getMinBufferSize(
            ClickSynth.SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBufferBytes <= 0) {
            running.set(false)
            return
        }

        val audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(ClickSynth.SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBufferBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .build()

        if (audioTrack.state != AudioTrack.STATE_INITIALIZED) {
            audioTrack.release()
            running.set(false)
            return
        }

        // Write in 10 ms chunks so stop() and live BPM changes respond immediately.
        val chunk = ShortArray(CHUNK_SAMPLES)
        var beatIndex = 0
        var sampleInBeat = 0

        try {
            audioTrack.play()
            while (running.get()) {
                val totalBeatSamples = ClickSynth.samplesPerBeat(currentBpm)
                val beats = currentBeatsPerBar.coerceAtLeast(1)
                if (beatIndex >= beats) {
                    beatIndex = 0
                }

                for (i in chunk.indices) {
                    if (sampleInBeat == 0) {
                        onBeat(beatIndex)
                    }
                    val click = if (beatIndex == 0) accentClick else regularClick
                    chunk[i] = if (sampleInBeat < click.size) click[sampleInBeat] else 0

                    sampleInBeat++
                    if (sampleInBeat >= totalBeatSamples) {
                        sampleInBeat = 0
                        beatIndex = (beatIndex + 1) % beats
                    }
                }

                val written = audioTrack.write(chunk, 0, chunk.size)
                if (written < 0) break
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

    companion object {
        private const val CHUNK_SAMPLES = 441 // 10 ms at 44.1 kHz
    }
}

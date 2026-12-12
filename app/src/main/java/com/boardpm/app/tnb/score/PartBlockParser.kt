package com.boardpm.app.tnb.score

import com.boardpm.app.tnb.model.TnbClef
import com.boardpm.app.tnb.parser.BeatTimingResolver
import com.boardpm.app.tnb.parser.TnbSourceScanner

internal object PartBlockParser {

    private val PART_NOTE_REGEX = Regex("^([A-G])(#|b)?([0-9]+)(~)?$")
    private const val MIN_SCORE_STEP = 0 * 7 + 6 // B0
    private const val MAX_SCORE_STEP = 8 * 7 + 6 // B8
    private const val TREBLE_LOW_THRESHOLD = 3 * 7 + 0 // C3
    private const val BASS_HIGH_THRESHOLD = 5 * 7 + 0  // C5

    data class ParseResult(
        val measures: List<ScoreMeasure> = emptyList(),
        val useGrandStaff: Boolean = false,
        val error: String? = null
    )

    private sealed interface RawSlot {
        val beatUnits: Double

        data class Rest(override val beatUnits: Double) : RawSlot
        data class Sustain(override val beatUnits: Double) : RawSlot
        data class Notes(val chord: ScoreChord, override val beatUnits: Double) : RawSlot
    }

    private sealed interface PendingSlot {
        data object Rest : PendingSlot
        data object Sustain : PendingSlot
        data class Notes(val chord: ScoreChord) : PendingSlot
    }

    fun parse(body: String, clef: TnbClef, rhythm: String): ParseResult {
        val rawMeasures = TnbSourceScanner.splitTopLevelCommas(body)
        if (rawMeasures.isEmpty()) {
            return ParseResult(error = "El bloque @part no tiene compases.")
        }

        val slotMeasures = mutableListOf<List<RawSlot>>()
        var hasSoundingNote = false

        for (raw in rawMeasures) {
            val trimmed = raw.trim()
            if (!trimmed.startsWith("[") || !trimmed.endsWith("]")) {
                return ParseResult(error = "Cada compás debe ir entre corchetes '[...]': '$trimmed'.")
            }
            val inner = trimmed.substring(1, trimmed.length - 1)
            val beatTokens = TnbSourceScanner.splitTopLevelCommas(inner)
            if (beatTokens.isEmpty()) {
                return ParseResult(error = "Compás vacío '[]' en @part.")
            }

            val pending = mutableListOf<PendingSlot>()
            val explicitUnits = mutableListOf<Double?>()

            for (token in beatTokens) {
                val beatStr = token.replace(Regex("\\s+"), "")
                val split = BeatTimingResolver.extractBeatDuration(beatStr)
                if (split.error != null) {
                    return ParseResult(error = split.error)
                }

                val core = split.coreToken
                explicitUnits.add(split.explicitUnits)

                when (core) {
                    "-" -> {
                        hasSoundingNote = false
                        pending.add(PendingSlot.Rest)
                    }
                    "~" -> {
                        if (!hasSoundingNote) {
                            return ParseResult(
                                error = "No hay nota previa que sostener con '~' (o sigue a un silencio '-')."
                            )
                        }
                        pending.add(PendingSlot.Sustain)
                    }
                    else -> {
                        val noteTokens = if (core.startsWith("(") && core.endsWith(")")) {
                            val inside = core.substring(1, core.length - 1)
                            val parts = TnbSourceScanner.splitTopLevelCommas(inside)
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }
                            if (parts.isEmpty()) {
                                return ParseResult(error = "Acorde vacío '()' en @part.")
                            }
                            parts
                        } else {
                            listOf(core)
                        }

                        val pitches = mutableListOf<ScorePitch>()
                        for (noteToken in noteTokens) {
                            val match = PART_NOTE_REGEX.matchEntire(noteToken)
                                ?: return ParseResult(
                                    error = "Nota inválida '$noteToken' en @part (usa A-G + opcional #/b + octava, ej. E4, F#3, Bb4)."
                                )
                            val step = match.groupValues[1][0]
                            val accidental = match.groupValues[2].firstOrNull()
                            val octave = match.groupValues[3].toIntOrNull()
                                ?: return ParseResult(error = "Octava inválida en '$noteToken'.")
                            val letRing = match.groupValues[4] == "~"

                            val stepIndex = when (step) {
                                'C' -> 0
                                'D' -> 1
                                'E' -> 2
                                'F' -> 3
                                'G' -> 4
                                'A' -> 5
                                'B' -> 6
                                else -> 0
                            }
                            val diatonicStep = octave * 7 + stepIndex
                            if (diatonicStep !in MIN_SCORE_STEP..MAX_SCORE_STEP) {
                                return ParseResult(
                                    error = "Nota '$noteToken' fuera de rango para partitura (B0 a B8)."
                                )
                            }

                            pitches.add(
                                ScorePitch(
                                    step = step,
                                    accidental = accidental,
                                    octave = octave,
                                    diatonicStep = diatonicStep,
                                    letRing = letRing
                                )
                            )
                        }
                        hasSoundingNote = true
                        pending.add(PendingSlot.Notes(ScoreChord(pitches)))
                    }
                }
            }

            val resolvedUnits = BeatTimingResolver.resolveMeasureUnits(explicitUnits, rhythm)
            if (resolvedUnits.error != null) {
                return ParseResult(error = resolvedUnits.error)
            }

            val slots = pending.mapIndexed { idx, slot ->
                val units = resolvedUnits.units[idx]
                when (slot) {
                    PendingSlot.Rest -> RawSlot.Rest(units)
                    PendingSlot.Sustain -> RawSlot.Sustain(units)
                    is PendingSlot.Notes -> RawSlot.Notes(slot.chord, units)
                }
            }
            slotMeasures.add(slots)
        }

        val measures = mutableListOf<ScoreMeasure>()
        var lastChord = ScoreChord(emptyList())
        val totalMeasureUnits = BeatTimingResolver.parseNumerator(rhythm)

        for (mIdx in slotMeasures.indices) {
            val slots = slotMeasures[mIdx]
            val nextMeasureStartsWithSustain = slotMeasures.getOrNull(mIdx + 1)?.firstOrNull() is RawSlot.Sustain
            val events = mutableListOf<ScoreEvent>()

            var i = 0
            while (i < slots.size) {
                when (val slot = slots[i]) {
                    is RawSlot.Rest -> {
                        events.add(
                            ScoreEvent.Rest(
                                beatUnits = slot.beatUnits,
                                duration = BeatTimingResolver.durationFromBeats(slot.beatUnits, rhythm)
                            )
                        )
                        i++
                    }

                    is RawSlot.Notes -> {
                        lastChord = slot.chord
                        var span = 1
                        var combinedUnits = slot.beatUnits
                        while (i + span < slots.size && slots[i + span] is RawSlot.Sustain) {
                            combinedUnits += slots[i + span].beatUnits
                            span++
                        }
                        val tiedToNext = (i + span == slots.size) && nextMeasureStartsWithSustain
                        events.add(
                            ScoreEvent.Notes(
                                chord = slot.chord,
                                duration = BeatTimingResolver.durationFromBeats(combinedUnits, rhythm),
                                beatUnits = combinedUnits,
                                tiedFromPrev = false,
                                tiedToNext = tiedToNext
                            )
                        )
                        i += span
                    }

                    is RawSlot.Sustain -> {
                        var span = 1
                        var combinedUnits = slot.beatUnits
                        while (i + span < slots.size && slots[i + span] is RawSlot.Sustain) {
                            combinedUnits += slots[i + span].beatUnits
                            span++
                        }
                        val tiedToNext = (i + span == slots.size) && nextMeasureStartsWithSustain
                        events.add(
                            ScoreEvent.Notes(
                                chord = lastChord,
                                duration = BeatTimingResolver.durationFromBeats(combinedUnits, rhythm),
                                beatUnits = combinedUnits,
                                tiedFromPrev = true,
                                tiedToNext = tiedToNext
                            )
                        )
                        i += span
                    }
                }
            }
            measures.add(ScoreMeasure(events = events, totalUnits = totalMeasureUnits))
        }

        val allSteps = measures
            .flatMap { it.events }
            .filterIsInstance<ScoreEvent.Notes>()
            .flatMap { it.chord.pitches }
            .map { it.diatonicStep }

        val useGrandStaff = when (clef) {
            TnbClef.TREBLE -> allSteps.any { it < TREBLE_LOW_THRESHOLD }
            TnbClef.BASS -> allSteps.any { it > BASS_HIGH_THRESHOLD }
        }

        return ParseResult(measures = measures, useGrandStaff = useGrandStaff)
    }
}

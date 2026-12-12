package com.boardpm.app.tnb.tab

import com.boardpm.app.tnb.model.TnbInstrument
import com.boardpm.app.tnb.parser.BeatTimingResolver
import com.boardpm.app.tnb.parser.TnbSourceScanner

internal object TabBlockParser {

    private val KNOWN_STRING_LABELS = setOf('e', 'B', 'G', 'D', 'A', 'E', 'b', 'f', 'C')

    data class ParseResult(
        val measures: List<TabMeasure> = emptyList(),
        val error: String? = null
    )

    private sealed interface RawTabBeat {
        data object Rest : RawTabBeat
        data object Sustain : RawTabBeat
        data class Notes(val chord: TabChord) : RawTabBeat
    }

    private data class PluckParseResult(
        val pluck: TabPluck? = null,
        val error: String? = null
    )

    private data class FretStepResult(
        val step: TabFretStep? = null,
        val nextIndex: Int = 0,
        val error: String? = null
    )

    fun parse(
        body: String,
        instrument: TnbInstrument,
        activeStrings: List<String>,
        rhythm: String
    ): ParseResult {
        val rawMeasures = TnbSourceScanner.splitTopLevelCommas(body)
        if (rawMeasures.isEmpty()) {
            return ParseResult(error = "El bloque @tabs no tiene compases.")
        }

        val measures = mutableListOf<TabMeasure>()
        var hasSoundingNote = false

        for (raw in rawMeasures) {
            val trimmed = raw.trim()
            if (!trimmed.startsWith("[") || !trimmed.endsWith("]")) {
                return ParseResult(error = "Cada compás debe ir entre corchetes '[...]': '$trimmed'.")
            }
            val inner = trimmed.substring(1, trimmed.length - 1)
            val beatTokens = TnbSourceScanner.splitTopLevelCommas(inner)
            if (beatTokens.isEmpty()) {
                return ParseResult(error = "Compás vacío '[]' en @tabs.")
            }

            val rawBeats = mutableListOf<RawTabBeat>()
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
                        rawBeats.add(RawTabBeat.Rest)
                    }
                    "~" -> {
                        if (!hasSoundingNote) {
                            return ParseResult(
                                error = "No hay nota previa que sostener con '~' (o sigue a un silencio '-')."
                            )
                        }
                        rawBeats.add(RawTabBeat.Sustain)
                    }
                    else -> {
                        val noteTokens = if (core.startsWith("(") && core.endsWith(")")) {
                            val inside = core.substring(1, core.length - 1)
                            val parts = TnbSourceScanner.splitTopLevelCommas(inside)
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }
                            if (parts.isEmpty()) {
                                return ParseResult(error = "Acorde vacío '()' en @tabs.")
                            }
                            parts
                        } else {
                            listOf(core)
                        }

                        val plucks = mutableListOf<TabPluck>()
                        val usedStrings = mutableSetOf<String>()
                        for (noteToken in noteTokens) {
                            val parsed = parsePluck(noteToken, instrument, activeStrings)
                            if (parsed.error != null) {
                                return ParseResult(error = parsed.error)
                            }
                            val pluck = parsed.pluck!!
                            if (!usedStrings.add(pluck.stringLabel)) {
                                return ParseResult(
                                    error = "No puede haber dos notas en la misma cuerda '${pluck.stringLabel}' dentro de '$beatStr'."
                                )
                            }
                            plucks.add(pluck)
                        }
                        hasSoundingNote = true
                        rawBeats.add(RawTabBeat.Notes(TabChord(plucks)))
                    }
                }
            }

            val resolvedUnits = BeatTimingResolver.resolveMeasureUnits(explicitUnits, rhythm)
            if (resolvedUnits.error != null) {
                return ParseResult(error = resolvedUnits.error)
            }

            val finalBeats = rawBeats.mapIndexed { idx, rawBeat ->
                val units = resolvedUnits.units[idx]
                when (rawBeat) {
                    RawTabBeat.Rest -> TabBeat.Rest(units)
                    RawTabBeat.Sustain -> TabBeat.Sustain(units)
                    is RawTabBeat.Notes -> TabBeat.Notes(rawBeat.chord, units)
                }
            }
            measures.add(TabMeasure(finalBeats))
        }
        return ParseResult(measures = measures)
    }

    private fun parsePluck(
        rawToken: String,
        instrument: TnbInstrument,
        activeStrings: List<String>
    ): PluckParseResult {
        if (rawToken.startsWith("<")) {
            return PluckParseResult(
                error = "Indica la cuerda antes del armónico '$rawToken' (ej. G<7> o E<12>)."
            )
        }

        var core = rawToken
        var letRing = false
        var vibrato = false

        while (core.endsWith("~") || core.endsWith("v")) {
            if (core.endsWith("~")) {
                letRing = true
                core = core.dropLast(1)
            } else if (core.endsWith("v")) {
                vibrato = true
                core = core.dropLast(1)
            }
        }

        if (core.isEmpty()) {
            return PluckParseResult(error = "Nota de tab inválida '$rawToken'.")
        }

        val leadingTech = when (core[0]) {
            'h' -> TabTransition.HAMMER
            'p' -> TabTransition.PULL
            '/' -> TabTransition.SLIDE_UP
            '\\' -> TabTransition.SLIDE_DOWN
            else -> null
        }
        if (leadingTech != null) {
            core = core.substring(1)
        }

        if (core.isEmpty()) {
            return PluckParseResult(error = "Falta cuerda y traste en '$rawToken'.")
        }

        val stringChar = core[0]
        if (stringChar !in KNOWN_STRING_LABELS) {
            val expected = activeStrings.joinToString(", ")
            return PluckParseResult(
                error = "Cuerda '$stringChar' no válida para ${instrument.displayName} (usa $expected)."
            )
        }
        val stringLabel = stringChar.toString()
        if (stringLabel !in activeStrings) {
            val expected = activeStrings.joinToString(", ")
            return PluckParseResult(
                error = "Cuerda '$stringLabel' no válida para ${instrument.displayName} ${activeStrings.size}c (usa $expected)."
            )
        }

        val rest = core.substring(1)
        if (rest.isEmpty()) {
            return PluckParseResult(error = "Falta el traste después de la cuerda '$stringLabel' en '$rawToken'.")
        }

        val steps = mutableListOf<TabFretStep>()
        var pos = 0
        var incoming: TabTransition? = null

        while (pos < rest.length) {
            val stepRes = readFretStep(rest, pos, incoming, rawToken)
            if (stepRes.error != null) {
                return PluckParseResult(error = stepRes.error)
            }
            steps.add(stepRes.step!!)
            pos = stepRes.nextIndex

            if (pos < rest.length) {
                val trans = when (rest[pos]) {
                    'h' -> TabTransition.HAMMER
                    'p' -> TabTransition.PULL
                    '/' -> TabTransition.SLIDE_UP
                    '\\' -> TabTransition.SLIDE_DOWN
                    'b' -> TabTransition.BEND
                    'r' -> TabTransition.RELEASE
                    else -> return PluckParseResult(
                        error = "Símbolo inválido '${rest[pos]}' en '$rawToken' (usa h, p, /, \\, b, r, v, ~)."
                    )
                }
                if (stepRes.step.isDead) {
                    return PluckParseResult(
                        error = "No se puede ligar una técnica desde nota muerta 'x' en '$rawToken'."
                    )
                }
                incoming = trans
                pos++
                if (pos >= rest.length) {
                    return PluckParseResult(
                        error = "Falta el traste destino después de '${trans.symbol}' en '$rawToken'."
                    )
                }
            }
        }

        return PluckParseResult(
            pluck = TabPluck(
                stringLabel = stringLabel,
                steps = steps,
                leadingTech = leadingTech,
                vibrato = vibrato,
                letRing = letRing
            )
        )
    }

    private fun readFretStep(
        text: String,
        start: Int,
        incoming: TabTransition?,
        fullToken: String
    ): FretStepResult {
        if (start >= text.length) {
            return FretStepResult(error = "Falta traste en '$fullToken'.")
        }
        val ch = text[start]
        if (ch == 'x' || ch == 'X') {
            return FretStepResult(
                step = TabFretStep(fretDisplay = "x", isDead = true, incomingTransition = incoming),
                nextIndex = start + 1
            )
        }
        if (ch == '<') {
            val close = text.indexOf('>', start + 1)
            if (close < 0) {
                return FretStepResult(error = "Falta '>' cerrando armónico en '$fullToken'.")
            }
            val fretStr = text.substring(start + 1, close)
            val fretNum = fretStr.toIntOrNull()
            if (fretNum == null || fretNum !in 0..30) {
                return FretStepResult(error = "Traste armónico inválido '<$fretStr>' en '$fullToken' (0..30).")
            }
            return FretStepResult(
                step = TabFretStep(
                    fretDisplay = "<$fretNum>",
                    isHarmonic = true,
                    incomingTransition = incoming
                ),
                nextIndex = close + 1
            )
        }
        if (ch.isDigit()) {
            var end = start
            while (end < text.length && text[end].isDigit()) {
                end++
            }
            val num = text.substring(start, end).toIntOrNull()
            if (num == null || num !in 0..30) {
                return FretStepResult(error = "Traste fuera de rango en '$fullToken' (0..30).")
            }
            return FretStepResult(
                step = TabFretStep(fretDisplay = num.toString(), incomingTransition = incoming),
                nextIndex = end
            )
        }
        return FretStepResult(error = "Traste inválido en '$fullToken' (usa 0..30, x o <traste>).")
    }
}

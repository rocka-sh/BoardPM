package com.boardpm.app.tnb

import kotlin.math.abs

object TnbInterpreter {

    private val TAB_NOTE_REGEX = Regex("^([A-Za-z]+)(x|X|[0-9]{1,2})(~)?$")
    private val PART_NOTE_REGEX = Regex("^([A-G])(#|b)?([0-9]+)(~)?$")
    private val RHYTHM_REGEX = Regex("^([1-9][0-9]?)/([1-9][0-9]?)$")

    fun parse(
        source: String,
        songInstrument: String = "",
        songRhythm: String = "4/4"
    ): TnbDocument {
        val defaultInstrument = TnbInstrument.fromRaw(songInstrument) ?: TnbInstrument.GUITAR
        val defaultRhythm = songRhythm.trim().takeIf { RHYTHM_REGEX.matches(it) } ?: "4/4"

        val normalized = source.replace("\r\n", "\n").replace('\r', '\n')
        val lines = normalized.split('\n')
        val strippedLines = lines.map { stripLineComments(it) }

        val blocks = mutableListOf<TnbBlock>()
        val variables = mutableMapOf<String, TnbBlock>()

        var shebangInstrument: TnbInstrument? = null
        var shebangRhythm: String? = null
        var startLineIndex = 0

        // Detect optional shebang on the first non-empty, non-comment line.
        for (i in strippedLines.indices) {
            val trimmed = strippedLines[i].trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.startsWith("#!")) {
                val shebangResult = parseShebang(trimmed, lineNumber = i + 1)
                shebangInstrument = shebangResult.instrument
                shebangRhythm = shebangResult.rhythm
                if (shebangResult.error != null) {
                    blocks.add(shebangResult.error)
                }
                startLineIndex = i + 1
            }
            break
        }

        val activeInstrument = shebangInstrument ?: defaultInstrument
        val activeRhythm = shebangRhythm ?: defaultRhythm

        val remainingSource = strippedLines.drop(startLineIndex).joinToString("\n")
        val lineOffsets = computeLineOffsets(startLineIndex + 1, remainingSource)
        val textBuffer = StringBuilder()

        fun flushText() {
            val rawText = textBuffer.toString()
            textBuffer.clear()
            rawText.split(Regex("\\n\\s*\\n"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .forEach { paragraph ->
                    blocks.add(TnbBlock.TextBlock(paragraph))
                }
        }

        var idx = 0
        val len = remainingSource.length
        while (idx < len) {
            val ch = remainingSource[idx]
            if (ch == '$' && idx + 1 < len && isVarStart(remainingSource[idx + 1])) {
                val startIdx = idx
                val lineNumber = lineAtOffset(lineOffsets, startIdx)

                val nameEnd = scanIdentifier(remainingSource, idx + 1)
                val varName = remainingSource.substring(idx + 1, nameEnd)

                if (nameEnd < len && remainingSource[nameEnd] == '@') {
                    flushText()
                    val parsed = parseDeclaration(
                        source = remainingSource,
                        varStart = startIdx,
                        atIndex = nameEnd,
                        varName = varName,
                        lineNumber = lineNumber,
                        defaultInstrument = activeInstrument,
                        defaultRhythm = activeRhythm
                    )
                    if (parsed.block !is TnbBlock.ErrorBlock) {
                        variables[varName] = parsed.block
                    }
                    blocks.add(parsed.block)
                    idx = parsed.nextIndex
                } else {
                    flushText()
                    val target = variables[varName]
                    if (target != null) {
                        blocks.add(target)
                    } else {
                        blocks.add(
                            TnbBlock.ErrorBlock(
                                line = lineNumber,
                                message = "Variable no definida: \$$varName",
                                rawSource = "\$$varName"
                            )
                        )
                    }
                    idx = nameEnd
                }
            } else {
                textBuffer.append(ch)
                idx++
            }
        }
        flushText()

        return TnbDocument(
            shebangInstrument = shebangInstrument,
            shebangRhythm = shebangRhythm,
            blocks = blocks
        )
    }

    private data class ShebangParseResult(
        val instrument: TnbInstrument? = null,
        val rhythm: String? = null,
        val error: TnbBlock.ErrorBlock? = null
    )

    private fun parseShebang(line: String, lineNumber: Int): ShebangParseResult {
        val body = line.removePrefix("#!").trim()
        if (body.isEmpty()) {
            return ShebangParseResult(
                error = TnbBlock.ErrorBlock(lineNumber, "Shebang vacío (#!).", line)
            )
        }
        val openParen = body.indexOf('(')
        val closeParen = body.lastIndexOf(')')
        var rawInstrument = body
        var rawRhythm: String? = null

        if (openParen >= 0 || closeParen >= 0) {
            if (openParen < 0 || closeParen <= openParen || closeParen != body.lastIndex) {
                return ShebangParseResult(
                    error = TnbBlock.ErrorBlock(lineNumber, "Ritmo mal formado en shebang: $line", line)
                )
            }
            rawInstrument = body.substring(0, openParen).trim()
            rawRhythm = body.substring(openParen + 1, closeParen).replace(" ", "")
        }

        val instrument = if (rawInstrument.isNotEmpty()) {
            TnbInstrument.fromRaw(rawInstrument) ?: return ShebangParseResult(
                error = TnbBlock.ErrorBlock(
                    lineNumber,
                    "Instrumento desconocido en shebang: '$rawInstrument' (usa guitar, bass, bass5).",
                    line
                )
            )
        } else {
            null
        }

        val rhythm = if (rawRhythm != null) {
            if (!RHYTHM_REGEX.matches(rawRhythm)) {
                return ShebangParseResult(
                    error = TnbBlock.ErrorBlock(
                        lineNumber,
                        "Compás inválido en shebang: '$rawRhythm' (usa ej. 4/4, 7/4).",
                        line
                    )
                )
            }
            rawRhythm
        } else {
            null
        }

        return ShebangParseResult(instrument = instrument, rhythm = rhythm)
    }

    private data class DeclarationParseResult(
        val block: TnbBlock,
        val nextIndex: Int
    )

    private fun parseDeclaration(
        source: String,
        varStart: Int,
        atIndex: Int,
        varName: String,
        lineNumber: Int,
        defaultInstrument: TnbInstrument,
        defaultRhythm: String
    ): DeclarationParseResult {
        val len = source.length
        val kindStart = atIndex + 1
        var kindEnd = kindStart
        while (kindEnd < len && source[kindEnd].isLetter()) {
            kindEnd++
        }
        val kind = source.substring(kindStart, kindEnd).lowercase()
        if (kind.isEmpty()) {
            val endOfLine = findEndOfLine(source, atIndex)
            return DeclarationParseResult(
                block = TnbBlock.ErrorBlock(
                    line = lineNumber,
                    message = "Falta el tipo después de '@' (usa tabs, part, audio o img).",
                    rawSource = source.substring(varStart, endOfLine).trim()
                ),
                nextIndex = endOfLine
            )
        }

        return when (kind) {
            "audio", "img" -> parseMediaDeclaration(
                source = source,
                varStart = varStart,
                afterKind = kindEnd,
                varName = varName,
                kind = kind,
                lineNumber = lineNumber
            )
            "tabs", "part" -> parseMusicDeclaration(
                source = source,
                varStart = varStart,
                afterKind = kindEnd,
                varName = varName,
                kind = kind,
                lineNumber = lineNumber,
                defaultInstrument = defaultInstrument,
                defaultRhythm = defaultRhythm
            )
            else -> {
                val endOfLine = findEndOfLine(source, kindEnd)
                DeclarationParseResult(
                    block = TnbBlock.ErrorBlock(
                        line = lineNumber,
                        message = "Tipo desconocido '@$kind' (usa tabs, part, audio o img).",
                        rawSource = source.substring(varStart, endOfLine).trim()
                    ),
                    nextIndex = endOfLine
                )
            }
        }
    }

    private fun parseMediaDeclaration(
        source: String,
        varStart: Int,
        afterKind: Int,
        varName: String,
        kind: String,
        lineNumber: Int
    ): DeclarationParseResult {
        var pos = skipHorizontalSpaces(source, afterKind)
        val len = source.length
        if (pos >= len || source[pos] == '\n') {
            return DeclarationParseResult(
                block = TnbBlock.ErrorBlock(
                    lineNumber,
                    "Falta la ruta para @$kind (ejemplo: \$$varName@$kind(\"archivo\")).",
                    source.substring(varStart, pos).trim()
                ),
                nextIndex = pos
            )
        }

        val path: String
        val nextIndex: Int

        if (source[pos] == '(') {
            val closeIdx = findMatchingDelimiter(source, pos, '(', ')')
            if (closeIdx < 0) {
                val eol = findEndOfLine(source, pos)
                return DeclarationParseResult(
                    block = TnbBlock.ErrorBlock(
                        lineNumber,
                        "Falta ')' cerrando la ruta de @$kind.",
                        source.substring(varStart, eol).trim()
                    ),
                    nextIndex = eol
                )
            }
            path = unquote(source.substring(pos + 1, closeIdx).trim())
            nextIndex = closeIdx + 1
        } else if (source[pos] == ':') {
            pos = skipHorizontalSpaces(source, pos + 1)
            if (pos < len && source[pos] == '"') {
                val endQuote = source.indexOf('"', pos + 1)
                if (endQuote < 0 || source.substring(pos + 1, endQuote).contains('\n')) {
                    val eol = findEndOfLine(source, pos)
                    return DeclarationParseResult(
                        block = TnbBlock.ErrorBlock(
                            lineNumber,
                            "Comillas sin cerrar en ruta de @$kind.",
                            source.substring(varStart, eol).trim()
                        ),
                        nextIndex = eol
                    )
                }
                path = source.substring(pos + 1, endQuote).trim()
                nextIndex = endQuote + 1
            } else {
                val eol = findEndOfLine(source, pos)
                path = source.substring(pos, eol).trim()
                nextIndex = eol
            }
        } else {
            val eol = findEndOfLine(source, pos)
            return DeclarationParseResult(
                block = TnbBlock.ErrorBlock(
                    lineNumber,
                    "Usa '(\"ruta\")' o ':ruta' después de @$kind.",
                    source.substring(varStart, eol).trim()
                ),
                nextIndex = eol
            )
        }

        if (path.isEmpty()) {
            return DeclarationParseResult(
                block = TnbBlock.ErrorBlock(
                    lineNumber,
                    "La ruta de @$kind está vacía.",
                    source.substring(varStart, nextIndex).trim()
                ),
                nextIndex = nextIndex
            )
        }

        val block = if (kind == "audio") {
            TnbBlock.AudioBlock(variableName = varName, relativePath = path)
        } else {
            TnbBlock.ImageBlock(variableName = varName, relativePath = path)
        }
        return DeclarationParseResult(block = block, nextIndex = nextIndex)
    }

    private fun parseMusicDeclaration(
        source: String,
        varStart: Int,
        afterKind: Int,
        varName: String,
        kind: String,
        lineNumber: Int,
        defaultInstrument: TnbInstrument,
        defaultRhythm: String
    ): DeclarationParseResult {
        var pos = skipWhitespace(source, afterKind)
        val len = source.length
        var typeRaw: String? = null
        var rhythmRaw: String? = null

        // Optional :type
        if (pos < len && source[pos] == ':') {
            pos = skipWhitespace(source, pos + 1)
            val startType = pos
            while (pos < len && (source[pos].isLetterOrDigit() || source[pos] == '_')) {
                pos++
            }
            typeRaw = source.substring(startType, pos).trim()
            if (typeRaw.isEmpty()) {
                val eol = findEndOfLine(source, startType)
                return DeclarationParseResult(
                    block = TnbBlock.ErrorBlock(
                        lineNumber,
                        "Falta el tipo después de ':' en @$kind.",
                        source.substring(varStart, eol).trim()
                    ),
                    nextIndex = eol
                )
            }
            pos = skipWhitespace(source, pos)
        }

        // Optional (rhythm)
        if (pos < len && source[pos] == '(') {
            val closeParen = findMatchingDelimiter(source, pos, '(', ')')
            if (closeParen < 0) {
                val eol = findEndOfLine(source, pos)
                return DeclarationParseResult(
                    block = TnbBlock.ErrorBlock(
                        lineNumber,
                        "Falta ')' en el ritmo de @$kind.",
                        source.substring(varStart, eol).trim()
                    ),
                    nextIndex = eol
                )
            }
            rhythmRaw = source.substring(pos + 1, closeParen).replace(Regex("\\s+"), "")
            pos = skipWhitespace(source, closeParen + 1)
        }

        if (pos >= len || source[pos] != '{') {
            val eol = findEndOfLine(source, pos.coerceAtMost(len))
            return DeclarationParseResult(
                block = TnbBlock.ErrorBlock(
                    lineNumber,
                    "Falta '{...}' con los compases en @$kind.",
                    source.substring(varStart, eol).trim()
                ),
                nextIndex = eol
            )
        }

        val closeBrace = findMatchingDelimiter(source, pos, '{', '}')
        if (closeBrace < 0) {
            val eol = findEndOfLine(source, pos)
            return DeclarationParseResult(
                block = TnbBlock.ErrorBlock(
                    lineNumber,
                    "Falta '}' cerrando el bloque @$kind.",
                    source.substring(varStart, eol).trim()
                ),
                nextIndex = eol
            )
        }

        val rawSnippet = source.substring(varStart, closeBrace + 1).trim()
        val body = source.substring(pos + 1, closeBrace)

        val rhythm = if (rhythmRaw != null) {
            if (!RHYTHM_REGEX.matches(rhythmRaw)) {
                return DeclarationParseResult(
                    block = TnbBlock.ErrorBlock(lineNumber, "Ritmo inválido '$rhythmRaw'.", rawSnippet),
                    nextIndex = closeBrace + 1
                )
            }
            rhythmRaw
        } else {
            defaultRhythm
        }

        if (kind == "tabs") {
            val instrument = if (typeRaw != null) {
                TnbInstrument.fromRaw(typeRaw) ?: return DeclarationParseResult(
                    block = TnbBlock.ErrorBlock(
                        lineNumber,
                        "Instrumento inválido '$typeRaw' (usa guitar, bass, bass5).",
                        rawSnippet
                    ),
                    nextIndex = closeBrace + 1
                )
            } else {
                defaultInstrument
            }

            val measuresResult = parseTabMeasures(body, instrument)
            if (measuresResult.error != null) {
                return DeclarationParseResult(
                    block = TnbBlock.ErrorBlock(lineNumber, measuresResult.error, rawSnippet),
                    nextIndex = closeBrace + 1
                )
            }

            return DeclarationParseResult(
                block = TnbBlock.TabsBlock(
                    variableName = varName,
                    instrument = instrument,
                    rhythm = rhythm,
                    measures = measuresResult.measures
                ),
                nextIndex = closeBrace + 1
            )
        } else {
            val clef = if (typeRaw != null) {
                TnbClef.fromRaw(typeRaw) ?: return DeclarationParseResult(
                    block = TnbBlock.ErrorBlock(
                        lineNumber,
                        "Clave inválida '$typeRaw' (usa G/Sol o F/Fa).",
                        rawSnippet
                    ),
                    nextIndex = closeBrace + 1
                )
            } else {
                defaultInstrument.defaultClef
            }

            val measuresResult = parsePartMeasures(body, clef, rhythm)
            if (measuresResult.error != null) {
                return DeclarationParseResult(
                    block = TnbBlock.ErrorBlock(lineNumber, measuresResult.error, rawSnippet),
                    nextIndex = closeBrace + 1
                )
            }

            return DeclarationParseResult(
                block = TnbBlock.PartBlock(
                    variableName = varName,
                    clef = clef,
                    rhythm = rhythm,
                    measures = measuresResult.measures
                ),
                nextIndex = closeBrace + 1
            )
        }
    }

    private data class TabMeasuresParseResult(
        val measures: List<TabMeasure> = emptyList(),
        val error: String? = null
    )

    private fun parseTabMeasures(body: String, instrument: TnbInstrument): TabMeasuresParseResult {
        val rawMeasures = splitTopLevelCommas(body)
        if (rawMeasures.isEmpty()) {
            return TabMeasuresParseResult(error = "El bloque @tabs no tiene compases.")
        }

        val measures = mutableListOf<TabMeasure>()
        for (raw in rawMeasures) {
            val trimmed = raw.trim()
            if (!trimmed.startsWith("[") || !trimmed.endsWith("]")) {
                return TabMeasuresParseResult(
                    error = "Cada compás debe ir entre corchetes '[...]': '$trimmed'."
                )
            }
            val inner = trimmed.substring(1, trimmed.length - 1)
            val beatTokens = splitTopLevelCommas(inner)
            if (beatTokens.isEmpty()) {
                return TabMeasuresParseResult(error = "Compás vacío '[]' en @tabs.")
            }

            val beats = mutableListOf<TabBeat>()
            for (token in beatTokens) {
                val beatStr = token.replace(Regex("\\s+"), "")
                if (beatStr == "-") {
                    beats.add(TabBeat.Rest)
                    continue
                }
                val noteTokens = if (beatStr.startsWith("(") && beatStr.endsWith(")")) {
                    val inside = beatStr.substring(1, beatStr.length - 1)
                    val parts = splitTopLevelCommas(inside).map { it.trim() }.filter { it.isNotEmpty() }
                    if (parts.isEmpty()) {
                        return TabMeasuresParseResult(error = "Acorde vacío '()' en @tabs.")
                    }
                    parts
                } else {
                    listOf(beatStr)
                }

                val plucks = mutableListOf<TabPluck>()
                val usedStrings = mutableSetOf<String>()
                for (noteToken in noteTokens) {
                    val match = TAB_NOTE_REGEX.matchEntire(noteToken)
                        ?: return TabMeasuresParseResult(
                            error = "Nota de tab inválida '$noteToken' (usa ej. E0, A2, Ex, E7~)."
                        )
                    val stringName = match.groupValues[1]
                    val fretRaw = match.groupValues[2]
                    val letRing = match.groupValues[3] == "~"

                    if (stringName !in instrument.stringsTopToBottom) {
                        val expected = instrument.stringsTopToBottom.joinToString(", ")
                        return TabMeasuresParseResult(
                            error = "Cuerda '$stringName' no válida para ${instrument.displayName} (usa $expected)."
                        )
                    }
                    if (!usedStrings.add(stringName)) {
                        return TabMeasuresParseResult(
                            error = "No puede haber dos notas en la misma cuerda '$stringName' dentro de '$beatStr'."
                        )
                    }

                    val isDead = fretRaw.equals("x", ignoreCase = true)
                    if (!isDead) {
                        val fretNum = fretRaw.toIntOrNull()
                        if (fretNum == null || fretNum !in 0..30) {
                            return TabMeasuresParseResult(
                                error = "Traste fuera de rango en '$noteToken' (0..30)."
                            )
                        }
                    }

                    plucks.add(
                        TabPluck(
                            stringLabel = stringName,
                            fretDisplay = if (isDead) "x" else fretRaw.toInt().toString(),
                            isDead = isDead,
                            letRing = letRing
                        )
                    )
                }
                beats.add(TabBeat.Notes(plucks))
            }
            measures.add(TabMeasure(beats))
        }
        return TabMeasuresParseResult(measures = measures)
    }

    private data class PartMeasuresParseResult(
        val measures: List<ScoreMeasure> = emptyList(),
        val error: String? = null
    )

    private fun parsePartMeasures(
        body: String,
        clef: TnbClef,
        rhythm: String
    ): PartMeasuresParseResult {
        val rawMeasures = splitTopLevelCommas(body)
        if (rawMeasures.isEmpty()) {
            return PartMeasuresParseResult(error = "El bloque @part no tiene compases.")
        }

        val measures = mutableListOf<ScoreMeasure>()
        for (raw in rawMeasures) {
            val trimmed = raw.trim()
            if (!trimmed.startsWith("[") || !trimmed.endsWith("]")) {
                return PartMeasuresParseResult(
                    error = "Cada compás debe ir entre corchetes '[...]': '$trimmed'."
                )
            }
            val inner = trimmed.substring(1, trimmed.length - 1)
            val beatTokens = splitTopLevelCommas(inner)
            if (beatTokens.isEmpty()) {
                return PartMeasuresParseResult(error = "Compás vacío '[]' en @part.")
            }

            val beats = mutableListOf<ScoreBeat>()
            for (token in beatTokens) {
                val beatStr = token.replace(Regex("\\s+"), "")
                if (beatStr == "-") {
                    beats.add(ScoreBeat.Rest)
                    continue
                }
                val noteTokens = if (beatStr.startsWith("(") && beatStr.endsWith(")")) {
                    val inside = beatStr.substring(1, beatStr.length - 1)
                    val parts = splitTopLevelCommas(inside).map { it.trim() }.filter { it.isNotEmpty() }
                    if (parts.isEmpty()) {
                        return PartMeasuresParseResult(error = "Acorde vacío '()' en @part.")
                    }
                    parts
                } else {
                    listOf(beatStr)
                }

                val pitches = mutableListOf<ScorePitch>()
                for (noteToken in noteTokens) {
                    val match = PART_NOTE_REGEX.matchEntire(noteToken)
                        ?: return PartMeasuresParseResult(
                            error = "Nota inválida '$noteToken' en @part (usa A-G + opcional #/b + octava, ej. E4, F#3, Bb4)."
                        )
                    val step = match.groupValues[1][0]
                    val accidental = match.groupValues[2].firstOrNull()
                    val octave = match.groupValues[3].toIntOrNull()
                        ?: return PartMeasuresParseResult(
                            error = "Octava inválida en '$noteToken'."
                        )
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

                    val (minStep, maxStep, rangeLabel) = when (clef) {
                        TnbClef.TREBLE -> Triple(3 * 7 + 0, 6 * 7 + 4, "C3 a G6") // C3..G6
                        TnbClef.BASS -> Triple(0 * 7 + 6, 5 * 7 + 0, "B0 a C5")   // B0..C5
                    }
                    if (diatonicStep !in minStep..maxStep) {
                        return PartMeasuresParseResult(
                            error = "Nota '$noteToken' fuera de rango para ${clef.label} ($rangeLabel)."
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
                beats.add(ScoreBeat.Notes(pitches))
            }

            val deduced = deduceDuration(rhythm, beats.size)
            measures.add(ScoreMeasure(beats = beats, deducedDuration = deduced))
        }
        return PartMeasuresParseResult(measures = measures)
    }

    internal fun deduceDuration(rhythm: String, beatCount: Int): NoteDuration {
        if (beatCount <= 0) return NoteDuration.EVEN
        val match = RHYTHM_REGEX.matchEntire(rhythm) ?: return NoteDuration.EVEN
        val num = match.groupValues[1].toInt()
        val den = match.groupValues[2].toInt()
        val quartersInMeasure = (num * 4.0) / den
        val quartersPerItem = quartersInMeasure / beatCount

        return when {
            abs(quartersPerItem - 4.0) < 0.001 -> NoteDuration.WHOLE
            abs(quartersPerItem - 3.0) < 0.001 -> NoteDuration.DOTTED_HALF
            abs(quartersPerItem - 2.0) < 0.001 -> NoteDuration.HALF
            abs(quartersPerItem - 1.0) < 0.001 -> NoteDuration.QUARTER
            abs(quartersPerItem - 0.5) < 0.001 -> NoteDuration.EIGHTH
            abs(quartersPerItem - 0.25) < 0.001 -> NoteDuration.SIXTEENTH
            else -> NoteDuration.EVEN
        }
    }

    /** Splits by ',' only at nesting depth 0, ignoring empty trailing entries. */
    private fun splitTopLevelCommas(input: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var parenDepth = 0
        var bracketDepth = 0

        for (ch in input) {
            when (ch) {
                '(' -> {
                    parenDepth++
                    current.append(ch)
                }
                ')' -> {
                    if (parenDepth > 0) parenDepth--
                    current.append(ch)
                }
                '[' -> {
                    bracketDepth++
                    current.append(ch)
                }
                ']' -> {
                    if (bracketDepth > 0) bracketDepth--
                    current.append(ch)
                }
                ',' -> {
                    if (parenDepth == 0 && bracketDepth == 0) {
                        val item = current.toString().trim()
                        if (item.isNotEmpty()) result.add(item)
                        current.clear()
                    } else {
                        current.append(ch)
                    }
                }
                else -> current.append(ch)
            }
        }
        val tail = current.toString().trim()
        if (tail.isNotEmpty()) result.add(tail)
        return result
    }

    private fun stripLineComments(line: String): String {
        var inQuotes = false
        var i = 0
        while (i < line.length - 1) {
            val ch = line[i]
            if (ch == '"') {
                inQuotes = !inQuotes
            } else if (!inQuotes && ch == '/' && line[i + 1] == '/') {
                return line.substring(0, i)
            }
            i++
        }
        return line
    }

    private fun findMatchingDelimiter(source: String, openIndex: Int, open: Char, close: Char): Int {
        var depth = 0
        var inQuotes = false
        for (i in openIndex until source.length) {
            val ch = source[i]
            if (ch == '"') {
                inQuotes = !inQuotes
            } else if (!inQuotes) {
                if (ch == open) depth++
                else if (ch == close) {
                    depth--
                    if (depth == 0) return i
                }
            }
        }
        return -1
    }

    private fun scanIdentifier(source: String, start: Int): Int {
        var idx = start
        while (idx < source.length && (source[idx].isLetterOrDigit() || source[idx] == '_')) {
            idx++
        }
        return idx
    }

    private fun isVarStart(ch: Char): Boolean = ch.isLetter() || ch == '_'

    private fun skipHorizontalSpaces(source: String, start: Int): Int {
        var idx = start
        while (idx < source.length && (source[idx] == ' ' || source[idx] == '\t')) {
            idx++
        }
        return idx
    }

    private fun skipWhitespace(source: String, start: Int): Int {
        var idx = start
        while (idx < source.length && source[idx].isWhitespace()) {
            idx++
        }
        return idx
    }

    private fun findEndOfLine(source: String, start: Int): Int {
        val nl = source.indexOf('\n', start)
        return if (nl < 0) source.length else nl
    }

    private fun unquote(value: String): String {
        return if (value.length >= 2 && value.startsWith('"') && value.endsWith('"')) {
            value.substring(1, value.length - 1).trim()
        } else {
            value
        }
    }

    private fun computeLineOffsets(firstLineNumber: Int, text: String): List<Pair<Int, Int>> {
        val offsets = mutableListOf(0 to firstLineNumber)
        var line = firstLineNumber
        for (i in text.indices) {
            if (text[i] == '\n') {
                line++
                offsets.add((i + 1) to line)
            }
        }
        return offsets
    }

    private fun lineAtOffset(offsets: List<Pair<Int, Int>>, offset: Int): Int {
        var lo = 0
        var hi = offsets.lastIndex
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (offsets[mid].first <= offset) {
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return offsets[hi.coerceAtLeast(0)].second
    }
}

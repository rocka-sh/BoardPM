package com.boardpm.app.tnb.parser

import com.boardpm.app.tnb.model.TnbBlock
import com.boardpm.app.tnb.model.TnbClef
import com.boardpm.app.tnb.model.TnbDocument
import com.boardpm.app.tnb.model.TnbInstrument
import com.boardpm.app.tnb.score.PartBlockParser
import com.boardpm.app.tnb.tab.TabBlockParser

object TnbInterpreter {

    fun parse(
        source: String,
        songInstrument: String = "",
        songRhythm: String = "4/4",
        songStringCount: Int? = null
    ): TnbDocument {
        val defaultInstrument = TnbInstrument.fromRaw(songInstrument) ?: TnbInstrument.GUITAR
        val defaultRhythm = songRhythm.trim().takeIf { BeatTimingResolver.RHYTHM_REGEX.matches(it) } ?: "4/4"
        val defaultStrings = songStringCount?.takeIf { it > 0 }

        val normalized = source.replace("\r\n", "\n").replace('\r', '\n')
        val strippedLines = normalized.split('\n').map { TnbSourceScanner.stripLineComments(it) }

        val blocks = mutableListOf<TnbBlock>()
        val variables = mutableMapOf<String, TnbBlock>()

        var shebangInstrument: TnbInstrument? = null
        var shebangRhythm: String? = null
        var shebangStrings: Int? = null
        var startLineIndex = 0

        for (i in strippedLines.indices) {
            val trimmed = strippedLines[i].trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.startsWith("#!")) {
                val shebangResult = parseShebang(trimmed, lineNumber = i + 1)
                shebangInstrument = shebangResult.instrument
                shebangRhythm = shebangResult.rhythm
                shebangStrings = shebangResult.stringCount
                if (shebangResult.error != null) {
                    blocks.add(shebangResult.error)
                }
                startLineIndex = i + 1
            }
            break
        }

        val activeInstrument = shebangInstrument ?: defaultInstrument
        val activeRhythm = shebangRhythm ?: defaultRhythm
        val activeStringCount = shebangStrings ?: defaultStrings

        val remainingSource = strippedLines.drop(startLineIndex).joinToString("\n")
        val lineOffsets = TnbSourceScanner.computeLineOffsets(startLineIndex + 1, remainingSource)
        val textBuffer = StringBuilder()

        fun flushText() {
            val rawText = textBuffer.toString()
            textBuffer.clear()
            rawText.split(Regex("\\n\\s*\\n"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .forEach { paragraph -> blocks.add(TnbBlock.TextBlock(paragraph)) }
        }

        var idx = 0
        val len = remainingSource.length
        while (idx < len) {
            val ch = remainingSource[idx]
            if (ch == '$' && idx + 1 < len && TnbSourceScanner.isVarStart(remainingSource[idx + 1])) {
                val startIdx = idx
                val lineNumber = TnbSourceScanner.lineAtOffset(lineOffsets, startIdx)
                val nameEnd = TnbSourceScanner.scanIdentifier(remainingSource, idx + 1)
                val varName = remainingSource.substring(idx + 1, nameEnd)

                flushText()
                if (nameEnd < len && remainingSource[nameEnd] == '@') {
                    val parsed = parseDeclaration(
                        source = remainingSource,
                        varStart = startIdx,
                        atIndex = nameEnd,
                        varName = varName,
                        lineNumber = lineNumber,
                        defaultInstrument = activeInstrument,
                        defaultRhythm = activeRhythm,
                        defaultStringCount = activeStringCount
                    )
                    if (parsed.block !is TnbBlock.ErrorBlock) {
                        variables[varName] = parsed.block
                    }
                    blocks.add(parsed.block)
                    idx = parsed.nextIndex
                } else {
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
            shebangStringCount = shebangStrings,
            blocks = blocks
        )
    }

    private data class ShebangParseResult(
        val instrument: TnbInstrument? = null,
        val rhythm: String? = null,
        val stringCount: Int? = null,
        val error: TnbBlock.ErrorBlock? = null
    )

    private data class HeaderArgsResult(
        val rhythm: String? = null,
        val stringCount: Int? = null,
        val error: String? = null
    )

    private data class DeclarationParseResult(
        val block: TnbBlock,
        val nextIndex: Int
    )

    private fun parseShebang(line: String, lineNumber: Int): ShebangParseResult {
        val body = line.removePrefix("#!").trim()
        if (body.isEmpty()) {
            return ShebangParseResult(error = TnbBlock.ErrorBlock(lineNumber, "Shebang vacío (#!).", line))
        }
        val openParen = body.indexOf('(')
        val closeParen = body.lastIndexOf(')')
        var rawInstrument = body
        var headerArgs: HeaderArgsResult? = null

        if (openParen >= 0 || closeParen >= 0) {
            if (openParen < 0 || closeParen <= openParen || closeParen != body.lastIndex) {
                return ShebangParseResult(
                    error = TnbBlock.ErrorBlock(lineNumber, "Paréntesis mal formados en shebang: $line", line)
                )
            }
            rawInstrument = body.substring(0, openParen).trim()
            headerArgs = parseHeaderArgs(body.substring(openParen + 1, closeParen))
            if (headerArgs.error != null) {
                return ShebangParseResult(error = TnbBlock.ErrorBlock(lineNumber, headerArgs.error, line))
            }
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

        val stringCount = headerArgs?.stringCount
        if (instrument != null && stringCount != null && instrument.stringsForCount(stringCount) == null) {
            return ShebangParseResult(
                error = TnbBlock.ErrorBlock(
                    lineNumber,
                    "${instrument.displayName} soporta ${instrument.supportedCountsLabel()} cuerdas (recibido $stringCount).",
                    line
                )
            )
        }

        return ShebangParseResult(
            instrument = instrument,
            rhythm = headerArgs?.rhythm,
            stringCount = stringCount
        )
    }

    private fun parseHeaderArgs(rawInside: String): HeaderArgsResult {
        val parts = rawInside.split(',').map { it.replace(Regex("\\s+"), "") }.filter { it.isNotEmpty() }
        if (parts.isEmpty() || parts.size > 2) {
            return HeaderArgsResult(error = "Usa (ritmo) o (ritmo, cuerdas), ej. (4/4, 5).")
        }
        if (parts.size == 1) {
            val single = parts[0]
            val asInt = single.toIntOrNull()
            return when {
                asInt != null -> HeaderArgsResult(stringCount = asInt)
                BeatTimingResolver.RHYTHM_REGEX.matches(single) -> HeaderArgsResult(rhythm = single)
                else -> HeaderArgsResult(error = "Ritmo o cuerdas inválido '$single' (usa ej. 4/4 o 4/4, 5).")
            }
        }
        val rhythmPart = parts[0]
        val stringsPart = parts[1].toIntOrNull()
        if (!BeatTimingResolver.RHYTHM_REGEX.matches(rhythmPart)) {
            return HeaderArgsResult(error = "Compás inválido '$rhythmPart' (usa ej. 4/4, 7/4).")
        }
        if (stringsPart == null || stringsPart <= 0) {
            return HeaderArgsResult(error = "Número de cuerdas inválido '${parts[1]}'.")
        }
        return HeaderArgsResult(rhythm = rhythmPart, stringCount = stringsPart)
    }

    private fun parseDeclaration(
        source: String,
        varStart: Int,
        atIndex: Int,
        varName: String,
        lineNumber: Int,
        defaultInstrument: TnbInstrument,
        defaultRhythm: String,
        defaultStringCount: Int?
    ): DeclarationParseResult {
        val len = source.length
        val kindStart = atIndex + 1
        var kindEnd = kindStart
        while (kindEnd < len && source[kindEnd].isLetter()) {
            kindEnd++
        }
        val kind = source.substring(kindStart, kindEnd).lowercase()
        if (kind.isEmpty()) {
            val endOfLine = TnbSourceScanner.findEndOfLine(source, atIndex)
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
            "audio", "img" -> parseMediaDeclaration(source, varStart, kindEnd, varName, kind, lineNumber)
            "tabs", "part" -> parseMusicDeclaration(
                source, varStart, kindEnd, varName, kind, lineNumber,
                defaultInstrument, defaultRhythm, defaultStringCount
            )
            else -> {
                val endOfLine = TnbSourceScanner.findEndOfLine(source, kindEnd)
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
        var pos = TnbSourceScanner.skipHorizontalSpaces(source, afterKind)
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
            val closeIdx = TnbSourceScanner.findMatchingDelimiter(source, pos, '(', ')')
            if (closeIdx < 0) {
                val eol = TnbSourceScanner.findEndOfLine(source, pos)
                return DeclarationParseResult(
                    block = TnbBlock.ErrorBlock(lineNumber, "Falta ')' cerrando ruta de @$kind.", source.substring(varStart, eol).trim()),
                    nextIndex = eol
                )
            }
            path = TnbSourceScanner.unquote(source.substring(pos + 1, closeIdx).trim())
            nextIndex = closeIdx + 1
        } else if (source[pos] == ':') {
            pos = TnbSourceScanner.skipHorizontalSpaces(source, pos + 1)
            if (pos < len && source[pos] == '"') {
                val endQuote = source.indexOf('"', pos + 1)
                if (endQuote < 0 || source.substring(pos + 1, endQuote).contains('\n')) {
                    val eol = TnbSourceScanner.findEndOfLine(source, pos)
                    return DeclarationParseResult(
                        block = TnbBlock.ErrorBlock(lineNumber, "Comillas sin cerrar en ruta de @$kind.", source.substring(varStart, eol).trim()),
                        nextIndex = eol
                    )
                }
                path = source.substring(pos + 1, endQuote).trim()
                nextIndex = endQuote + 1
            } else {
                val eol = TnbSourceScanner.findEndOfLine(source, pos)
                path = source.substring(pos, eol).trim()
                nextIndex = eol
            }
        } else {
            val eol = TnbSourceScanner.findEndOfLine(source, pos)
            return DeclarationParseResult(
                block = TnbBlock.ErrorBlock(lineNumber, "Usa '(\"ruta\")' o ':ruta' después de @$kind.", source.substring(varStart, eol).trim()),
                nextIndex = eol
            )
        }

        if (path.isEmpty()) {
            return DeclarationParseResult(
                block = TnbBlock.ErrorBlock(lineNumber, "La ruta de @$kind está vacía.", source.substring(varStart, nextIndex).trim()),
                nextIndex = nextIndex
            )
        }

        val block = if (kind == "audio") TnbBlock.AudioBlock(varName, path) else TnbBlock.ImageBlock(varName, path)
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
        defaultRhythm: String,
        defaultStringCount: Int?
    ): DeclarationParseResult {
        var pos = TnbSourceScanner.skipWhitespace(source, afterKind)
        val len = source.length
        var typeRaw: String? = null
        var headerArgs: HeaderArgsResult? = null

        if (pos < len && source[pos] == ':') {
            pos = TnbSourceScanner.skipWhitespace(source, pos + 1)
            val startType = pos
            while (pos < len && (source[pos].isLetterOrDigit() || source[pos] == '_')) pos++
            typeRaw = source.substring(startType, pos).trim()
            if (typeRaw.isEmpty()) {
                val eol = TnbSourceScanner.findEndOfLine(source, startType)
                return DeclarationParseResult(
                    block = TnbBlock.ErrorBlock(lineNumber, "Falta el tipo después de ':' en @$kind.", source.substring(varStart, eol).trim()),
                    nextIndex = eol
                )
            }
            pos = TnbSourceScanner.skipWhitespace(source, pos)
        }

        if (pos < len && source[pos] == '(') {
            val closeParen = TnbSourceScanner.findMatchingDelimiter(source, pos, '(', ')')
            if (closeParen < 0) {
                val eol = TnbSourceScanner.findEndOfLine(source, pos)
                return DeclarationParseResult(
                    block = TnbBlock.ErrorBlock(lineNumber, "Falta ')' en el encabezado de @$kind.", source.substring(varStart, eol).trim()),
                    nextIndex = eol
                )
            }
            headerArgs = parseHeaderArgs(source.substring(pos + 1, closeParen))
            pos = TnbSourceScanner.skipWhitespace(source, closeParen + 1)
        }

        if (pos >= len || source[pos] != '{') {
            val eol = TnbSourceScanner.findEndOfLine(source, pos.coerceAtMost(len))
            return DeclarationParseResult(
                block = TnbBlock.ErrorBlock(lineNumber, "Falta '{...}' con los compases en @$kind.", source.substring(varStart, eol).trim()),
                nextIndex = eol
            )
        }

        val closeBrace = TnbSourceScanner.findMatchingDelimiter(source, pos, '{', '}')
        if (closeBrace < 0) {
            val eol = TnbSourceScanner.findEndOfLine(source, pos)
            return DeclarationParseResult(
                block = TnbBlock.ErrorBlock(lineNumber, "Falta '}' cerrando el bloque @$kind.", source.substring(varStart, eol).trim()),
                nextIndex = eol
            )
        }

        val rawSnippet = source.substring(varStart, closeBrace + 1).trim()
        if (headerArgs?.error != null) {
            return DeclarationParseResult(
                block = TnbBlock.ErrorBlock(lineNumber, headerArgs.error, rawSnippet),
                nextIndex = closeBrace + 1
            )
        }

        val body = source.substring(pos + 1, closeBrace)
        val rhythm = headerArgs?.rhythm ?: defaultRhythm

        if (kind == "tabs") {
            val instrument = if (typeRaw != null) {
                TnbInstrument.fromRaw(typeRaw) ?: return DeclarationParseResult(
                    block = TnbBlock.ErrorBlock(lineNumber, "Instrumento inválido '$typeRaw' (usa guitar, bass, bass5).", rawSnippet),
                    nextIndex = closeBrace + 1
                )
            } else {
                defaultInstrument
            }

            val effectiveCount = headerArgs?.stringCount
                ?: if (typeRaw == null || instrument == defaultInstrument) defaultStringCount else null

            val stringLabels = instrument.stringsForCount(effectiveCount)
                ?: return DeclarationParseResult(
                    block = TnbBlock.ErrorBlock(
                        lineNumber,
                        "${instrument.displayName} soporta ${instrument.supportedCountsLabel()} cuerdas (recibido $effectiveCount).",
                        rawSnippet
                    ),
                    nextIndex = closeBrace + 1
                )

            val parsed = TabBlockParser.parse(body, instrument, stringLabels, rhythm)
            val block = if (parsed.error != null) {
                TnbBlock.ErrorBlock(lineNumber, parsed.error, rawSnippet)
            } else {
                TnbBlock.TabsBlock(varName, instrument, stringLabels, rhythm, parsed.measures)
            }
            return DeclarationParseResult(block = block, nextIndex = closeBrace + 1)
        } else {
            val clef = if (typeRaw != null) {
                TnbClef.fromRaw(typeRaw) ?: return DeclarationParseResult(
                    block = TnbBlock.ErrorBlock(lineNumber, "Clave inválida '$typeRaw' (usa G/Sol o F/Fa).", rawSnippet),
                    nextIndex = closeBrace + 1
                )
            } else {
                defaultInstrument.defaultClef
            }

            val parsed = PartBlockParser.parse(body, clef, rhythm)
            val block = if (parsed.error != null) {
                TnbBlock.ErrorBlock(lineNumber, parsed.error, rawSnippet)
            } else {
                TnbBlock.PartBlock(varName, clef, parsed.useGrandStaff, rhythm, parsed.measures)
            }
            return DeclarationParseResult(block = block, nextIndex = closeBrace + 1)
        }
    }
}

package com.boardpm.app.tnb.parser

internal object TnbSourceScanner {

    fun stripLineComments(line: String): String {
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

    /** Splits by ',' only at nesting depth 0, ignoring empty entries. */
    fun splitTopLevelCommas(input: String): List<String> {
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

    fun findMatchingDelimiter(source: String, openIndex: Int, open: Char, close: Char): Int {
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

    fun scanIdentifier(source: String, start: Int): Int {
        var idx = start
        while (idx < source.length && (source[idx].isLetterOrDigit() || source[idx] == '_')) {
            idx++
        }
        return idx
    }

    fun isVarStart(ch: Char): Boolean = ch.isLetter() || ch == '_'

    fun skipHorizontalSpaces(source: String, start: Int): Int {
        var idx = start
        while (idx < source.length && (source[idx] == ' ' || source[idx] == '\t')) {
            idx++
        }
        return idx
    }

    fun skipWhitespace(source: String, start: Int): Int {
        var idx = start
        while (idx < source.length && source[idx].isWhitespace()) {
            idx++
        }
        return idx
    }

    fun findEndOfLine(source: String, start: Int): Int {
        val nl = source.indexOf('\n', start)
        return if (nl < 0) source.length else nl
    }

    fun unquote(value: String): String {
        return if (value.length >= 2 && value.startsWith('"') && value.endsWith('"')) {
            value.substring(1, value.length - 1).trim()
        } else {
            value
        }
    }

    fun computeLineOffsets(firstLineNumber: Int, text: String): List<Pair<Int, Int>> {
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

    fun lineAtOffset(offsets: List<Pair<Int, Int>>, offset: Int): Int {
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

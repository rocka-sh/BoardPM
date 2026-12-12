package com.boardpm.app.tnb.parser

import com.boardpm.app.tnb.model.NoteDuration
import kotlin.math.abs

internal object BeatTimingResolver {

    val RHYTHM_REGEX = Regex("^([1-9][0-9]?)/([1-9][0-9]?)$")
    private val DURATION_LITERAL_REGEX = Regex("^[0-9]+(\\.[0-9]+)?$")
    private const val EPS = 0.0005

    data class SplitBeatDuration(
        val coreToken: String = "",
        val explicitUnits: Double? = null,
        val error: String? = null
    )

    data class MeasureUnitsResult(
        val units: List<Double> = emptyList(),
        val error: String? = null
    )

    fun extractBeatDuration(beatStr: String): SplitBeatDuration {
        var parenDepth = 0
        var colonIndex = -1

        for (i in beatStr.indices) {
            when (beatStr[i]) {
                '(' -> parenDepth++
                ')' -> if (parenDepth > 0) parenDepth--
                ':' -> {
                    if (parenDepth > 0) {
                        return SplitBeatDuration(
                            error = "El tiempo ':N' debe ir después del paréntesis ')', no dentro del acorde '$beatStr'."
                        )
                    }
                    if (colonIndex >= 0) {
                        return SplitBeatDuration(error = "Múltiples ':' en '$beatStr'.")
                    }
                    colonIndex = i
                }
            }
        }

        if (colonIndex < 0) {
            return SplitBeatDuration(coreToken = beatStr, explicitUnits = null)
        }

        val core = beatStr.substring(0, colonIndex)
        val rawNum = beatStr.substring(colonIndex + 1)
        if (core.isEmpty()) {
            return SplitBeatDuration(error = "Falta la nota o silencio antes de ':$rawNum'.")
        }
        if (!DURATION_LITERAL_REGEX.matches(rawNum)) {
            return SplitBeatDuration(
                error = "Duración inválida ':$rawNum' en '$beatStr' (debe iniciar con dígito, ej. :1, :0.5, :0.25)."
            )
        }
        val parsed = rawNum.toDoubleOrNull()
        if (parsed == null || parsed <= 0.0) {
            return SplitBeatDuration(error = "La duración ':$rawNum' en '$beatStr' debe ser mayor a 0.")
        }
        return SplitBeatDuration(coreToken = core, explicitUnits = parsed)
    }

    fun resolveMeasureUnits(
        explicitUnitsPerBeat: List<Double?>,
        rhythm: String
    ): MeasureUnitsResult {
        val match = RHYTHM_REGEX.matchEntire(rhythm)
            ?: return MeasureUnitsResult(error = "Compás inválido '$rhythm'.")
        val numerator = match.groupValues[1].toDouble()

        val explicitSum = explicitUnitsPerBeat.filterNotNull().sum()
        val unspecifiedCount = explicitUnitsPerBeat.count { it == null }

        if (explicitSum > numerator + EPS) {
            return MeasureUnitsResult(
                error = "La suma de tiempos (${formatUnits(explicitSum)}) excede el numerador ${numerator.toInt()} de $rhythm."
            )
        }

        if (unspecifiedCount > 0) {
            val remaining = numerator - explicitSum
            if (remaining <= EPS) {
                return MeasureUnitsResult(
                    error = "No quedan tiempos disponibles en $rhythm para las notas sin ':tiempo'."
                )
            }
            val autoUnits = remaining / unspecifiedCount
            return MeasureUnitsResult(units = explicitUnitsPerBeat.map { it ?: autoUnits })
        }

        if (abs(explicitSum - numerator) > EPS) {
            return MeasureUnitsResult(
                error = "Los tiempos del compás suman ${formatUnits(explicitSum)} y deben sumar ${numerator.toInt()} para $rhythm."
            )
        }
        return MeasureUnitsResult(units = explicitUnitsPerBeat.map { it!! })
    }

    fun durationFromBeats(beatUnits: Double, rhythm: String): NoteDuration {
        val match = RHYTHM_REGEX.matchEntire(rhythm) ?: return NoteDuration.EVEN
        val denominator = match.groupValues[2].toInt()
        val quartersForEvent = beatUnits * (4.0 / denominator)

        return when {
            abs(quartersForEvent - 4.0) < 0.001 -> NoteDuration.WHOLE
            abs(quartersForEvent - 3.0) < 0.001 -> NoteDuration.DOTTED_HALF
            abs(quartersForEvent - 2.0) < 0.001 -> NoteDuration.HALF
            abs(quartersForEvent - 1.5) < 0.001 -> NoteDuration.DOTTED_QUARTER
            abs(quartersForEvent - 1.0) < 0.001 -> NoteDuration.QUARTER
            abs(quartersForEvent - 0.75) < 0.001 -> NoteDuration.DOTTED_EIGHTH
            abs(quartersForEvent - 0.5) < 0.001 -> NoteDuration.EIGHTH
            abs(quartersForEvent - 0.25) < 0.001 -> NoteDuration.SIXTEENTH
            else -> NoteDuration.EVEN
        }
    }

    fun parseNumerator(rhythm: String): Double {
        val match = RHYTHM_REGEX.matchEntire(rhythm) ?: return 4.0
        return match.groupValues[1].toDouble()
    }

    private fun formatUnits(value: Double): String {
        val rounded = value.toInt()
        return if (abs(value - rounded) < 0.0001) rounded.toString() else "%.2f".format(value)
    }
}

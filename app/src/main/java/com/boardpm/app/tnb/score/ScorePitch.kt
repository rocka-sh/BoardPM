package com.boardpm.app.tnb.score

data class ScorePitch(
    val step: Char,
    val accidental: Char? = null,
    val octave: Int,
    val diatonicStep: Int,
    val letRing: Boolean = false
)

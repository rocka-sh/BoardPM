package com.boardpm.app.tnb.model

data class TnbDocument(
    val shebangInstrument: TnbInstrument?,
    val shebangRhythm: String?,
    val shebangStringCount: Int? = null,
    val blocks: List<TnbBlock>
)

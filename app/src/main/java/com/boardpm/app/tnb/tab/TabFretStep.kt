package com.boardpm.app.tnb.tab

data class TabFretStep(
    val fretDisplay: String,
    val isDead: Boolean = false,
    val isHarmonic: Boolean = false,
    val incomingTransition: TabTransition? = null
)

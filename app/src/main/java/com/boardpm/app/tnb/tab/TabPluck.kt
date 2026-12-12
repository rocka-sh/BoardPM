package com.boardpm.app.tnb.tab

data class TabPluck(
    val stringLabel: String,
    val steps: List<TabFretStep>,
    val leadingTech: TabTransition? = null,
    val vibrato: Boolean = false,
    val letRing: Boolean = false
) {
    val firstFretDisplay: String
        get() = steps.first().fretDisplay
    val isDead: Boolean
        get() = steps.first().isDead
}

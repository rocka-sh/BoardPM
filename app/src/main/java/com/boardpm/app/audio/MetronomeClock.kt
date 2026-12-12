package com.boardpm.app.audio

interface MetronomeClock {
    fun start(bpm: Int, beatsPerBar: Int, onBeat: (beatIndex: Int) -> Unit)
    fun updateTempo(bpm: Int, beatsPerBar: Int)
    fun stop()
    fun setStandbyActive(active: Boolean) {}
    fun release()
}

package com.asim.strum

val NOTES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
val TUNING = intArrayOf(40, 45, 50, 55, 59, 64) // MIDI, low E to high E
const val X = -1 // muted string

/** Movable shapes, relative to the root fret on the low E or A string. */
enum class Quality(val suffix: String, val intervals: Set<Int>, val eShape: IntArray?, val aShape: IntArray) {
    MAJOR("", setOf(0, 4, 7), intArrayOf(0, 2, 2, 1, 0, 0), intArrayOf(X, 0, 2, 2, 2, 0)),
    MINOR("m", setOf(0, 3, 7), intArrayOf(0, 2, 2, 0, 0, 0), intArrayOf(X, 0, 2, 2, 1, 0)),
    DOM7("7", setOf(0, 4, 7, 10), intArrayOf(0, 2, 0, 1, 0, 0), intArrayOf(X, 0, 2, 0, 2, 0)),
    MAJ7("maj7", setOf(0, 4, 7, 11), intArrayOf(0, X, 1, 1, 0, X), intArrayOf(X, 0, 2, 1, 2, 0)),
    MIN7("m7", setOf(0, 3, 7, 10), intArrayOf(0, 2, 0, 0, 0, 0), intArrayOf(X, 0, 2, 0, 1, 0)),
    SUS2("sus2", setOf(0, 2, 7), null, intArrayOf(X, 0, 2, 2, 0, 0)),
    SUS4("sus4", setOf(0, 5, 7), intArrayOf(0, 2, 2, 2, 0, 0), intArrayOf(X, 0, 2, 2, 3, 0)),
}

data class Chord(val root: Int, val quality: Quality) {
    val name get() = NOTES[root] + quality.suffix

    /** Open-position shape where one is customary, otherwise the lowest barre shape. */
    val frets: IntArray get() {
        OPEN[name]?.let { s -> return IntArray(6) { if (s[it] == 'x') X else s[it].digitToInt() } }
        val a = (root - 9 + 12) % 12
        val e = (root - 4 + 12) % 12
        val useE = quality.eShape != null && e <= a
        val shape = if (useE) quality.eShape!! else quality.aShape
        val base = if (useE) e else a
        return IntArray(6) { if (shape[it] == X) X else shape[it] + base }
    }

    /** Name of what actually sounds with a capo. */
    fun concert(capo: Int) = copy(root = (root + capo) % 12).name

    private companion object {
        val OPEN = mapOf("C" to "x32010", "G" to "320003", "D" to "xx0232", "Dm" to "xx0231",
            "D7" to "xx0212", "C7" to "x32310", "G7" to "320001", "Cmaj7" to "x32000", "B7" to "x21202")
    }
}

/** Pitch of each string: tuning + capo + fret. Muted strings stay muted. */
fun pitches(frets: IntArray, capo: Int) = IntArray(6) { if (frets[it] == X) X else TUNING[it] + capo + frets[it] }

/** 4/4 in eighth notes. D down, U up, A accent, M muted, . let ring */
val PATTERNS = linkedMapOf(
    "Downs" to "D.D.D.D.", "Folk" to "D.DU.UDU", "Pop" to "A.D..UDU",
    "Rock" to "A.DUD.DU", "Chunk" to "D.M.D.MU", "Eighths" to "ADUDADUD",
)

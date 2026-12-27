package com.example.data.model

/** Reads the Tập numbers out of labels such as "Tập 115", "115", "Tập 1 - 3" or "Full". */
object EpisodeLabels {

    private const val NUMBERS = """(\d+)(?:\s*[-–]\s*(\d+))?(?![\dA-Za-z])"""
    private val NAMED = Regex("""(?:tập|tap|ep)\s*$NUMBERS""", RegexOption.IGNORE_CASE)
    private val BARE = Regex("""^\s*$NUMBERS""")

    /** The last Tập the label covers, or 0 when it names none. */
    fun lastNumber(label: String): Int {
        val match = NAMED.find(label) ?: BARE.find(label) ?: return 0
        return match.groupValues.drop(1).mapNotNull { it.toIntOrNull() }.maxOrNull() ?: 0
    }

    /** The source labels some Tập with only a number; on its own that reads as nothing. */
    fun display(label: String): String = if (label.trim().firstOrNull()?.isDigit() == true) "Tập ${label.trim()}" else label
}

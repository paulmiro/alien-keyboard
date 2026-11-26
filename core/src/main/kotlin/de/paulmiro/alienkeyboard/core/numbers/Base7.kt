package de.paulmiro.alienkeyboard.core.numbers

/**
 * Converts decimal integers to the game's base-7 number words.
 *
 * Following the game's number drawing rules (documented in the ContentPacks mod): an integer is
 * drawn as its base-7 digits, each nonzero digit `d` at place `k` as the word `<d>e<k>` (plain `<d>`
 * at place 0); zero digits draw nothing, and `0` itself is the word `0`. From 343 (7³) up the game
 * switches to scientific form, which is not supported yet.
 */
object Base7 {
    const val MAX_SUPPORTED = 342L

    fun digits(n: Long): List<Int> {
        require(n >= 0)
        if (n == 0L) return listOf(0)
        val out = mutableListOf<Int>()
        var v = n
        while (v > 0) { out += (v % 7).toInt(); v /= 7 }
        return out.reversed()
    }

    /** The word IDs for [n], or null if [n] is outside 0..[MAX_SUPPORTED]. */
    fun words(n: Long): List<String>? {
        if (n < 0 || n > MAX_SUPPORTED) return null
        if (n == 0L) return listOf("0")
        val d = digits(n)
        return d.mapIndexedNotNull { i, digit ->
            val place = d.size - 1 - i
            when {
                digit == 0 -> null
                place == 0 -> "$digit"
                else -> "${digit}e$place"
            }
        }
    }
}

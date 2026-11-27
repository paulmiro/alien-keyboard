package de.paulmiro.alienkeyboard.data

import android.content.Context
import de.paulmiro.alienkeyboard.core.data.Lexicon
import de.paulmiro.alienkeyboard.core.data.LexiconCodec

/** Loads the bundled lexicon asset once per process. Throws if the asset is missing or broken. */
object LexiconStore {
    private const val ASSET = "lexicon.bin"

    @Volatile private var full: Lexicon? = null
    @Volatile private var gameOnly: Lexicon? = null

    fun get(context: Context, includeFanMade: Boolean): Lexicon {
        val all = full ?: synchronized(this) {
            full ?: context.applicationContext.assets.open(ASSET).use { LexiconCodec.read(it) }.also { full = it }
        }
        if (includeFanMade) return all
        return gameOnly ?: synchronized(this) { gameOnly ?: all.withoutFanMade().also { gameOnly = it } }
    }
}

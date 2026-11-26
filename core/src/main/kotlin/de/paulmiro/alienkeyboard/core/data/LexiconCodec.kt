package de.paulmiro.alienkeyboard.core.data

import de.paulmiro.alienkeyboard.core.glyph.Glyph
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream

/**
 * Compact binary form of a [Lexicon], generated at build time and bundled as an app asset, so the
 * keyboard doesn't parse CSV and 600 KB of JSON on every start.
 */
object LexiconCodec {
    private const val MAGIC = 0x414B4C58 // "AKLX"
    private const val VERSION = 1

    fun write(lexicon: Lexicon, out: OutputStream) {
        val d = DataOutputStream(out.buffered())
        d.writeInt(MAGIC)
        d.writeInt(VERSION)
        d.writeUTF(lexicon.sourceVersion)
        val cats = lexicon.categories.map { it.id }
        val catIndex = cats.withIndex().associate { (i, c) -> c to i }
        d.writeInt(cats.size)
        cats.forEach { d.writeUTF(it) }
        d.writeInt(lexicon.words.size)
        for (w in lexicon.words) {
            d.writeUTF(w.id)
            d.writeInt(w.codepoint ?: -1)
            d.writeByte(w.categories.size)
            w.categories.forEach { d.writeShort(catIndex.getValue(it)) }
            d.writeUTF(w.wordType)
            d.writeUTF(w.meaning)
            d.writeBoolean(w.fanMade)
            d.writeShort(w.glyph.strokes.size)
            for (s in w.glyph.strokes) {
                d.writeShort(s.size)
                s.forEach { d.writeFloat(it) }
            }
        }
        d.flush()
    }

    fun read(input: InputStream): Lexicon {
        val d = DataInputStream(input.buffered())
        require(d.readInt() == MAGIC) { "not a lexicon asset" }
        val version = d.readInt()
        require(version == VERSION) { "unsupported lexicon version $version" }
        val source = d.readUTF()
        val cats = List(d.readInt()) { d.readUTF() }
        val words = List(d.readInt()) {
            val id = d.readUTF()
            val cp = d.readInt().takeIf { it >= 0 }
            val wc = List(d.readUnsignedByte()) { cats[d.readUnsignedShort()] }
            val type = d.readUTF()
            val meaning = d.readUTF()
            val fan = d.readBoolean()
            val strokes = List(d.readUnsignedShort()) { FloatArray(d.readUnsignedShort()) { d.readFloat() } }
            Word(id, cp, wc, type, meaning, fan, Glyph(strokes))
        }
        return Lexicon(words, cats, source)
    }
}

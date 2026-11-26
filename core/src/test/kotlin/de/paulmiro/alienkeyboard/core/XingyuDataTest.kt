package de.paulmiro.alienkeyboard.core

import de.paulmiro.alienkeyboard.core.data.Lexicon
import de.paulmiro.alienkeyboard.core.data.LexiconCodec
import de.paulmiro.alienkeyboard.core.data.XingyuSource
import de.paulmiro.alienkeyboard.core.data.XingyuVerifier
import de.paulmiro.alienkeyboard.core.layout.CategoryLayout
import de.paulmiro.alienkeyboard.core.layout.KeyAction
import de.paulmiro.alienkeyboard.core.layout.KeyboardLayout
import de.paulmiro.alienkeyboard.core.numbers.Base7
import de.paulmiro.alienkeyboard.core.render.Svg
import de.paulmiro.alienkeyboard.core.search.SearchIndex
import de.paulmiro.alienkeyboard.core.spoiler.SpoilerPolicy
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Tests against the real data in the Xingyu submodule. */
class XingyuDataTest {
    private val dir = File(System.getProperty("xingyu.dir") ?: "../third_party/xingyu")
    private val lexicon: Lexicon by lazy { XingyuSource.read(dir).toLexicon() }

    @Test fun verifies() {
        val report = XingyuVerifier.verify { File(dir, it).takeIf(File::isFile)?.readText() }
        assertTrue(report.ok, report.format())
    }

    @Test fun verifierRejectsBrokenData() {
        val report = XingyuVerifier.verify { path ->
            val text = File(dir, path).takeIf(File::isFile)?.readText()
            if (path == XingyuSource.WORDS) text?.replaceFirst("category", "kategorie") else text
        }
        assertTrue(!report.ok)
        val missing = XingyuVerifier.verify { path -> if (path == XingyuSource.GLYPHS) null else File(dir, path).readText() }
        assertTrue(!missing.ok)
    }

    @Test fun codecRoundTrip() {
        val out = ByteArrayOutputStream()
        LexiconCodec.write(lexicon, out)
        val back = LexiconCodec.read(ByteArrayInputStream(out.toByteArray()))
        assertEquals(lexicon.words.size, back.words.size)
        assertEquals(lexicon.categories.map { it.id }, back.categories.map { it.id })
        val a = lexicon.words[100]
        val b = back[a.id]!!
        assertEquals(a.codepoint, b.codepoint)
        assertTrue(a.glyph.strokes.zip(b.glyph.strokes).all { (x, y) -> x.contentEquals(y) })
    }

    @Test fun categoriesStartWithTheirOwnGlyph() {
        val place = lexicon.category("place")!!
        assertEquals("place", place.words.first().id)
        assertTrue(place.words.size > 50)
        // stable codepoint order after the category's own glyph
        val cps = place.words.drop(1).mapNotNull { it.codepoint }
        assertEquals(cps.sorted(), cps)
    }

    @Test fun numberWordsExist() {
        for (n in 0L..Base7.MAX_SUPPORTED) {
            Base7.words(n)!!.forEach { assertNotNull(lexicon[it], "missing number word $it for $n") }
        }
    }

    @Test fun categoryLayoutHasGlyphsForEveryKey() {
        val layout = CategoryLayout.build(lexicon)
        val main = layout.page(KeyboardLayout.MAIN)!!
        assertTrue(main.keys.size in 60..90, "main page has ${main.keys.size} keys")
        main.keys.forEach { k ->
            assertNotNull(lexicon[k.glyph!!])
            val tap = k.tap as KeyAction.OpenCategory
            assertNotNull(lexicon.category(tap.category))
        }
        val numbers = layout.page(KeyboardLayout.NUMBERS)!!
        assertEquals(7 + 3 * 7, numbers.keys.size)
        assertTrue(numbers.keys.filter { !it.isSpacer }.all { lexicon[it.glyph!!] != null })
    }

    @Test fun searchFindsByIdAndMeaning() {
        val idx = SearchIndex(lexicon.words)
        assertEquals("water", idx.query("water").first().id)
        assertTrue(idx.query("wat").isNotEmpty())
        assertTrue(idx.query("").isEmpty())
    }

    @Test fun spoilerPolicyHidesEverythingByDefault() {
        val w = lexicon["water"]!!
        assertNull(SpoilerPolicy.SAFE.label(w))
        assertNull(SpoilerPolicy.SAFE.meaning(w))
        assertNull(SpoilerPolicy.SAFE.categoryLabel(lexicon.category("water")!!))
        assertTrue("water" !in SpoilerPolicy.SAFE.describe(w, 3, 10))
        assertEquals("water", SpoilerPolicy(true).label(w))
    }

    @Test fun fanMadeWordsCanBeHidden() {
        val fan = lexicon.words.filter { it.fanMade }
        assertTrue(fan.isNotEmpty())
        val game = lexicon.withoutFanMade()
        assertTrue(game.words.none { it.fanMade })
    }

    /** Writes an SVG contact sheet of every glyph to build/test-out for visual checks. */
    @Test fun contactSheet() {
        val out = File(System.getProperty("test.out") ?: "build/test-out").apply { mkdirs() }
        File(out, "all-glyphs.svg").writeText(Svg.grid(lexicon.words.map { it.id to it.glyph }, 24))
        val layout = CategoryLayout.build(lexicon)
        File(out, "main-page.svg").writeText(Svg.grid(layout.page(KeyboardLayout.MAIN)!!.keys.map { null to lexicon[it.glyph!!]!!.glyph }, CategoryLayout.COLUMNS))
    }
}

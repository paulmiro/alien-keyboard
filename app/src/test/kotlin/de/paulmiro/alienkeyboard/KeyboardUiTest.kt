package de.paulmiro.alienkeyboard

import android.graphics.Bitmap
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import android.graphics.Canvas
import android.view.ViewGroup
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import de.paulmiro.alienkeyboard.core.data.Lexicon
import de.paulmiro.alienkeyboard.core.layout.KeyAction
import de.paulmiro.alienkeyboard.core.message.Cell
import de.paulmiro.alienkeyboard.core.message.DisplayCell
import de.paulmiro.alienkeyboard.core.spoiler.SpoilerPolicy
import de.paulmiro.alienkeyboard.data.LexiconStore
import de.paulmiro.alienkeyboard.ime.KeyboardConfig
import de.paulmiro.alienkeyboard.ime.KeyboardController
import de.paulmiro.alienkeyboard.ime.Screen
import de.paulmiro.alienkeyboard.ime.ui.KeyboardView
import de.paulmiro.alienkeyboard.output.MessageSender
import de.paulmiro.alienkeyboard.render.MessageBitmap
import de.paulmiro.alienkeyboard.settings.Prefs
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class KeyboardUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val context get() = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val lexicon: Lexicon by lazy { LexiconStore.get(context, false) }
    private val out = File(System.getProperty("test.out") ?: "build/test-out").apply { mkdirs() }

    private class FakeHost : KeyboardController.Host {
        val sent = mutableListOf<List<Cell>>()
        var deletes = 0
        override fun deleteInField() { deletes++ }
        override fun enterInField() {}
        override fun send(cells: List<Cell>, lines: List<List<DisplayCell>>, lexicon: Lexicon) { sent += cells }
        override fun sendAsText(cells: List<Cell>, lexicon: Lexicon) { sent += cells }
        override fun showKeyboardPicker() {}
    }

    private fun controller(spoilers: Boolean, host: FakeHost = FakeHost()) =
        KeyboardController(Prefs(context), host).apply { load(this@KeyboardUiTest.lexicon, KeyboardConfig(spoiler = SpoilerPolicy(spoilers))) }

    private fun save(name: String) {
        compose.waitForIdle()
        val content = compose.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
        val bmp = Bitmap.createBitmap(content.width, content.height, Bitmap.Config.ARGB_8888)
        content.draw(Canvas(bmp))
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Every text and accessibility description on screen. */
    private fun visibleStrings(): List<String> {
        val result = mutableListOf<String>()
        fun walk(n: SemanticsNode) {
            n.config.getOrNull(SemanticsProperties.Text)?.forEach { result += it.text }
            n.config.getOrNull(SemanticsProperties.ContentDescription)?.let { result += it }
            n.children.forEach(::walk)
        }
        walk(compose.onRoot(useUnmergedTree = true).fetchSemanticsNode())
        return result
    }

    private fun assertNoSpoilers(where: String) {
        val ids = lexicon.words.map { it.id.lowercase() }.filter { it.length > 1 && it.any(Char::isLetter) }.toSet()
        val meanings = lexicon.words.map { it.meaning }.filter { it.length > 3 }.toSet()
        for (s in visibleStrings()) {
            val words = s.lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }
            val leaked = words.filter { it in ids && it !in UI_WORDS }
            assertTrue(leaked.isEmpty(), "$where shows word IDs $leaked in \"$s\"")
            assertTrue(meanings.none { it in s }, "$where shows a definition in \"$s\"")
        }
    }

    @Test fun screensWithoutSpoilers() {
        val c = controller(spoilers = false)
        compose.setContent { KeyboardView(c) }
        listOf("water", "place", "hand", "eye").forEach { c.insert(it) }
        c.space()
        listOf("fire", "air", "tree", "fish", "bird", "do").forEach { c.insert(it) }
        compose.waitForIdle()
        save("main")
        assertNoSpoilers("main page")

        c.openCategory("place")
        compose.waitForIdle()
        save("category-place")
        assertNoSpoilers("category panel")

        c.show(Screen.Numbers)
        compose.waitForIdle()
        save("numbers")
        assertNoSpoilers("number page")

        // spoiler-only screens are refused
        c.show(Screen.Search)
        c.show(Screen.Decimal)
        assertEquals(Screen.Numbers, c.screen)
    }

    @Test fun screensWithSpoilers() {
        val c = controller(spoilers = true)
        compose.setContent { KeyboardView(c) }
        c.show(Screen.Search)
        "wat".forEach { c.searchType(it) }
        compose.waitForIdle()
        save("search")
        assertTrue(visibleStrings().any { it == "water" })

        c.show(Screen.Numbers)
        c.show(Screen.Decimal)
        "48".forEach { c.decimalType(it) }
        compose.waitForIdle()
        save("decimal")
        c.decimalConfirm()
        assertEquals(listOf(Cell.Glyph("6e1"), Cell.Glyph("6")), c.cells.toList())

        c.openCategory("water")
        compose.waitForIdle()
        save("category-water-spoilers")
    }

    @Test fun editingAndSending() {
        val host = FakeHost()
        val c = controller(false, host)
        c.backspace()
        assertEquals(1, host.deletes, "backspace on an empty message deletes in the field")
        c.onKey(KeyAction.Insert("water"))
        c.onKey(KeyAction.OpenCategory("hand"))
        assertEquals(Screen.Category("hand"), c.screen)
        c.insert("hand")
        c.backspace()
        assertEquals(listOf<Cell>(Cell.Glyph("water")), c.cells.toList())
        c.send()
        assertEquals(1, host.sent.size)
        c.onSent()
        assertTrue(c.cells.isEmpty())
        assertEquals(Screen.Main, c.screen)
        c.send()
        assertEquals(1, host.sent.size, "empty messages are not sent")
    }

    @Test fun recentsArePinnedPerCategory() {
        val c = controller(false)
        c.openCategory("water")
        val word = lexicon.category("water")!!.words[5].id
        c.insert(word)
        c.openCategory("water")
        assertEquals(word, c.categoryRecents.first())
    }

    @Test fun messageImage() {
        val c = controller(false)
        (listOf("water", "place", "hand", "eye", "fire", "air", "tree", "fish", "bird") ).forEach { c.insert(it) }
        c.space()
        c.insert("do")
        val bmp = MessageBitmap.render(c.wrappedLines, lexicon)
        File(out, "message.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertEquals(2, c.wrappedLines.size)
        assertTrue(bmp.width > bmp.height)
    }

    @Test fun xingyuText() {
        val water = lexicon["water"]!!
        val text = MessageSender.toXingyuText(listOf(Cell.Glyph("water"), Cell.Blank, Cell.LineBreak), lexicon)
        assertEquals(String(Character.toChars(water.codepoint!!)) + "　\n", text)
    }

    companion object {
        /** UI words that happen to also be word IDs. */
        private val UI_WORDS = setOf("glyph", "of", "back", "message", "cells", "switch", "keyboard", "numbers", "blank", "cell",
            "new", "line", "backspace", "send", "as", "image", "long", "press", "insert", "xingyu", "text")
    }

    @Test fun errorsAreRecordedNotThrown() {
        de.paulmiro.alienkeyboard.util.ErrorLog.init(context)
        de.paulmiro.alienkeyboard.util.ErrorLog.clear(context)
        val r = de.paulmiro.alienkeyboard.util.guard("test", 7) { error("boom") }
        assertEquals(7, r)
        assertTrue("boom" in de.paulmiro.alienkeyboard.util.ErrorLog.read(context))

        // Robust against odd input.
        MessageBitmap.render(emptyList(), lexicon).recycle()
        val c = controller(spoilers = false)
        c.openCategory("no-such-category")
        assertEquals(Screen.Main, c.screen)
        c.insert("no-such-word")
        assertTrue(c.cells.isEmpty())
        c.decimalType('x')
        assertEquals("", c.decimalInput)
    }
}

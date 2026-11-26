package de.paulmiro.alienkeyboard.core

import de.paulmiro.alienkeyboard.core.data.Csv
import de.paulmiro.alienkeyboard.core.message.Cell
import de.paulmiro.alienkeyboard.core.message.DisplayCell
import de.paulmiro.alienkeyboard.core.message.Wrapper
import de.paulmiro.alienkeyboard.core.numbers.Base7
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CsvTest {
    @Test fun quotesAndEmptyCells() {
        val rows = Csv.parse("a,b,c\n1,\"x,\"\"y\"\"\",\n\n2,,3\r\n")
        assertEquals(listOf(listOf("a", "b", "c"), listOf("1", "x,\"y\"", ""), listOf("2", "", "3")), rows)
    }

    @Test fun headerMapsMissingCellsToEmpty() {
        val t = Csv.parseWithHeader("word,meaning\nair\n")
        assertEquals("", t.rows.single()["meaning"])
    }
}

class WrapperTest {
    private fun g(n: Int) = List(n) { Cell.Glyph("w$it") }

    @Test fun shortMessageIsOneLine() {
        assertEquals(1, Wrapper.wrap(g(6), 6).size)
    }

    @Test fun continuationLinesStartWithBlank() {
        val lines = Wrapper.wrap(g(13), 6)
        assertEquals(listOf(6, 6, 3), lines.map { it.size })
        assertEquals(DisplayCell.Continuation, lines[1][0])
        assertEquals(DisplayCell.Continuation, lines[2][0])
        assertEquals(DisplayCell.Glyph("w6"), lines[1][1])
    }

    @Test fun lineBreakStartsFreshLineWithoutBlank() {
        val lines = Wrapper.wrap(g(2) + Cell.LineBreak + g(1), 6)
        assertEquals(2, lines.size)
        assertEquals(DisplayCell.Glyph("w0"), lines[1][0])
    }

    @Test fun emptyMessage() {
        assertEquals(listOf(emptyList()), Wrapper.wrap(emptyList(), 6))
    }
}

class Base7Test {
    @Test fun digits() {
        assertEquals(listOf("0"), Base7.words(0))
        assertEquals(listOf("6"), Base7.words(6))
        assertEquals(listOf("1e1"), Base7.words(7))
        assertEquals(listOf("6e1", "6"), Base7.words(48))
        assertEquals(listOf("1e2", "1"), Base7.words(50))
        assertEquals(listOf("6e2", "6e1", "6"), Base7.words(342))
    }

    @Test fun outOfRange() {
        assertNull(Base7.words(343))
        assertNull(Base7.words(-1))
    }
}

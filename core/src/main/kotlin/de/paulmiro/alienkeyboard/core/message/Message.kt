package de.paulmiro.alienkeyboard.core.message

/** One element of a message being composed. */
sealed interface Cell {
    /** A glyph, referenced by word ID. */
    data class Glyph(val wordId: String) : Cell

    /** An empty glyph-sized cell (the space key). */
    data object Blank : Cell

    /** Forces the rest of the message onto a new line. */
    data object LineBreak : Cell
}

/** What a wrapped line shows in each position. */
sealed interface DisplayCell {
    data class Glyph(val wordId: String) : DisplayCell
    data object Blank : DisplayCell

    /** The blank cell that starts a wrapped (continued) line. */
    data object Continuation : DisplayCell
}

object Wrapper {
    /**
     * Splits [cells] into lines of at most [width] cells. When a line is full and the sentence
     * continues, the next line starts with a [DisplayCell.Continuation] blank (so it holds at most
     * `width - 1` cells of content). A [Cell.LineBreak] starts a fresh line without that blank.
     */
    fun wrap(cells: List<Cell>, width: Int): List<List<DisplayCell>> {
        require(width >= 1)
        val lines = mutableListOf<MutableList<DisplayCell>>(mutableListOf())
        for (cell in cells) {
            if (cell is Cell.LineBreak) {
                lines += mutableListOf<DisplayCell>()
                continue
            }
            if (lines.last().size >= width) {
                lines += if (width >= 2) mutableListOf<DisplayCell>(DisplayCell.Continuation) else mutableListOf()
            }
            lines.last() += when (cell) {
                is Cell.Glyph -> DisplayCell.Glyph(cell.wordId)
                Cell.Blank -> DisplayCell.Blank
                Cell.LineBreak -> error("unreachable")
            }
        }
        return lines
    }
}

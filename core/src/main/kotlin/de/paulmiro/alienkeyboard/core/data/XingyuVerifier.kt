package de.paulmiro.alienkeyboard.core.data

import kotlin.math.abs

/**
 * Checks that the Xingyu data still has the paths and formats this project reads. Runs on every
 * build (before the glyph asset is generated) and when the submodule is updated.
 */
object XingyuVerifier {
    /** The data had ~1,486 words when this was written; far fewer means a format change dropped rows. */
    const val MIN_WORDS = 1000
    const val MIN_CATEGORIES = 40
    private const val MAX_ABS_COORDINATE = 50.0

    class Report(val errors: List<String>, val warnings: List<String>, val stats: Map<String, Int>) {
        val ok get() = errors.isEmpty()
        fun format(): String = buildString {
            stats.forEach { (k, v) -> appendLine("  $k: $v") }
            warnings.forEach { appendLine("  warning: $it") }
            errors.forEach { appendLine("  ERROR: $it") }
        }
    }

    fun verify(load: (String) -> String?): Report {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        val stats = linkedMapOf<String, Int>()
        val source = try {
            XingyuSource.read(load)
        } catch (e: XingyuFormatException) {
            return Report(listOf(e.message ?: "unreadable"), emptyList(), emptyMap())
        }
        if (source.glyphsJson == null) errors += "${XingyuSource.GLYPHS} is not a JSON object"
        if (source.extra == null) warnings += "${XingyuSource.EXTRA} is missing; fan-made words can't be told apart"

        fun checkColumns(file: String, table: Csv.Table, required: List<String>) {
            val missing = required.filter { it !in table.header }
            if (missing.isNotEmpty()) errors += "$file lacks columns $missing (has ${table.header})"
        }
        checkColumns(XingyuSource.WORDS, source.words, XingyuSource.REQUIRED_WORD_COLUMNS)
        checkColumns(XingyuSource.REGISTRY, source.registry, XingyuSource.REQUIRED_REGISTRY_COLUMNS)
        checkColumns(XingyuSource.BLOCKS, source.blocks, XingyuSource.REQUIRED_BLOCK_COLUMNS)
        source.extra?.let { checkColumns(XingyuSource.EXTRA, it, listOf("word")) }
        if (errors.isNotEmpty()) return Report(errors, warnings, stats)

        // Words and glyphs
        val ids = source.words.rows.map { XingyuSource.normalizeId(it["word"].orEmpty()) }.filter { it.isNotEmpty() }
        stats["words"] = ids.size
        if (ids.size < MIN_WORDS) errors += "only ${ids.size} words (expected at least $MIN_WORDS)"
        ids.groupingBy { it }.eachCount().filter { it.value > 1 }.keys.takeIf { it.isNotEmpty() }
            ?.let { warnings += "duplicate words (last row wins): ${it.take(10)}" }
        var badGlyphs = 0
        val missingGlyphs = mutableListOf<String>()
        for (id in ids) {
            val raw = source.rawGlyph(id)
            if (raw == null) {
                if (source.glyphsJson?.containsKey(id) == true || source.glyphsJson?.containsKey(":$id") == true) badGlyphs++
                else missingGlyphs += id
                continue
            }
            if (raw.any { s -> s.any { (x, y) -> !x.isFinite() || !y.isFinite() || abs(x) > MAX_ABS_COORDINATE || abs(y) > MAX_ABS_COORDINATE } }) badGlyphs++
        }
        if (badGlyphs > 0) errors += "$badGlyphs glyphs in ${XingyuSource.GLYPHS} have an unexpected shape or coordinates"
        if (missingGlyphs.isNotEmpty()) errors += "${missingGlyphs.size} words have no glyph, e.g. ${missingGlyphs.take(5)}"
        stats["glyphs"] = source.glyphsJson?.size ?: 0

        // Blocks and codepoints
        val blocks = source.blocks.rows.mapNotNull { r ->
            val s = XingyuSource.parseCodepoint(r["start"].orEmpty())
            val e = XingyuSource.parseCodepoint(r["end"].orEmpty())
            if (s == null || e == null || e < s) { errors += "bad block row $r"; null } else Triple(r["block"].orEmpty(), s, e)
        }
        val seen = HashMap<Int, String>()
        var outside = 0
        for (r in source.registry.rows) {
            val word = XingyuSource.normalizeId(r["word"].orEmpty())
            val cp = XingyuSource.parseCodepoint(r["codepoint"].orEmpty())
            if (cp == null) { errors += "registry row with bad codepoint: $r"; continue }
            seen.put(cp, word)?.let { errors += "codepoint U+%X used twice ($it, $word)".format(cp) }
            if (blocks.none { (_, s, e) -> cp in s..e }) outside++
        }
        if (outside > 0) errors += "$outside registry codepoints fall outside every block"
        stats["codepoints"] = seen.size
        val withoutCodepoint = ids.toSet() - seen.values.toSet()
        if (withoutCodepoint.isNotEmpty()) warnings += "${withoutCodepoint.size} words have no codepoint (text output skips them): ${withoutCodepoint.take(5)}"

        // Categories
        val categories = source.categoryOrder()
        stats["categories"] = categories.size
        if (categories.size < MIN_CATEGORIES) errors += "only ${categories.size} categories (expected at least $MIN_CATEGORIES)"
        val idSet = ids.toSet()
        val noGlyph = categories.filter { it !in idSet && it != XingyuSource.TOKEN_CATEGORY }
        if (noGlyph.isNotEmpty()) errors += "categories without a word of their own (no key glyph): $noGlyph"
        val wordsWithoutCategory = source.words.rows.count { it["category"].isNullOrBlank() }
        if (wordsWithoutCategory > 0) warnings += "$wordsWithoutCategory words are in no category (only reachable through search)"

        if (errors.isEmpty()) {
            val lex = source.toLexicon()
            stats["loaded words"] = lex.words.size
            if (lex.words.size != ids.distinct().size) errors += "only ${lex.words.size} of ${ids.distinct().size} words could be loaded"
        }
        return Report(errors, warnings, stats)
    }
}

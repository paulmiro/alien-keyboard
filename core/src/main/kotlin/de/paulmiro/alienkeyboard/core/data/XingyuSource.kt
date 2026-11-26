package de.paulmiro.alienkeyboard.core.data

import de.paulmiro.alienkeyboard.core.glyph.Glyph
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import java.io.File

/**
 * Reads the extracted game data from the Xingyu fan-font repository (`third_party/xingyu`).
 *
 * Files used (all under `source/`):
 *  - `words.csv`    word table: word, category (space separated), struct, …, wordtype, meaning
 *  - `glyphs.json`  word -> fully composed polylines
 *  - `registry.csv` frozen Private Use Area codepoints: codepoint, word, block
 *  - `blocks.csv`   codepoint blocks; their order is the game's category order
 *  - `extra.csv`    fan-made words (marked as such; can be hidden)
 */
class XingyuSource private constructor(
    val words: Csv.Table,
    val glyphsJson: JsonObject?,
    val registry: Csv.Table,
    val blocks: Csv.Table,
    val extra: Csv.Table?,
    val version: String,
) {
    companion object {
        const val WORDS = "source/words.csv"
        const val GLYPHS = "source/glyphs.json"
        const val REGISTRY = "source/registry.csv"
        const val BLOCKS = "source/blocks.csv"
        const val EXTRA = "source/extra.csv"

        val REQUIRED_WORD_COLUMNS = listOf("word", "category", "struct", "wordtype", "meaning")
        val REQUIRED_REGISTRY_COLUMNS = listOf("codepoint", "word", "block")
        val REQUIRED_BLOCK_COLUMNS = listOf("block", "start", "end")

        /** Blocks that are not dictionary categories. */
        val NON_CATEGORY_BLOCKS = setOf("numeral", "number", "overflow")

        /** Category that Xingyu uses for the game's internal helper words; it has no glyph of its own. */
        const val TOKEN_CATEGORY = "token"

        /** The game prefixes some IDs (e.g. `:1e3`) with ':' to protect them from spreadsheets. */
        fun normalizeId(raw: String): String = raw.trim().removePrefix(":")

        fun parseCodepoint(raw: String): Int? =
            raw.trim().removePrefix("U+").removePrefix("u+").toIntOrNull(16)

        /** Reads from a directory; throws [XingyuFormatException] if a required file is missing. */
        fun read(dir: File, version: String = ""): XingyuSource =
            read({ path -> File(dir, path).takeIf { it.isFile }?.readText() }, version)

        fun read(load: (String) -> String?, version: String = ""): XingyuSource {
            fun required(path: String) = load(path) ?: throw XingyuFormatException("missing file $path")
            val glyphs = try {
                Json.parseToJsonElement(required(GLYPHS)) as? JsonObject
            } catch (e: Exception) {
                throw XingyuFormatException("$GLYPHS is not valid JSON: ${e.message}")
            }
            return XingyuSource(
                words = Csv.parseWithHeader(required(WORDS)),
                glyphsJson = glyphs,
                registry = Csv.parseWithHeader(required(REGISTRY)),
                blocks = Csv.parseWithHeader(required(BLOCKS)),
                extra = load(EXTRA)?.let { Csv.parseWithHeader(it) },
                version = version,
            )
        }
    }

    /** Parses one glyph's strokes, or returns null if its JSON shape is wrong. */
    fun rawGlyph(id: String): List<List<Pair<Double, Double>>>? {
        val obj = glyphsJson ?: return null
        val el = obj[id] ?: obj[":$id"] ?: return null
        val strokes = el as? JsonArray ?: return null
        return strokes.map { stroke ->
            (stroke as? JsonArray ?: return null).map { point ->
                val p = point as? JsonArray ?: return null
                if (p.size != 2) return null
                val x = (p[0] as? JsonPrimitive)?.doubleOrNull ?: return null
                val y = (p[1] as? JsonPrimitive)?.doubleOrNull ?: return null
                x to y
            }
        }
    }

    /** Category IDs in game order: the blocks' order first, then any others in first-seen order. */
    fun categoryOrder(): List<String> {
        val used = LinkedHashSet<String>()
        words.rows.forEach { r -> r["category"].orEmpty().split(' ').filter { it.isNotBlank() }.forEach { used.add(it) } }
        val ordered = blocks.rows.map { it["block"].orEmpty().trim() }
            .filter { it !in NON_CATEGORY_BLOCKS && it in used }
        return ordered + used.filter { it !in ordered }
    }

    fun toLexicon(): Lexicon {
        val codepoints = registry.rows.associate { normalizeId(it["word"].orEmpty()) to parseCodepoint(it["codepoint"].orEmpty()) }
        val fanMade = extra?.rows?.map { normalizeId(it["word"].orEmpty()) }?.toSet().orEmpty()
        val list = words.rows.mapNotNull { r ->
            val id = normalizeId(r["word"].orEmpty())
            if (id.isEmpty()) return@mapNotNull null
            val raw = rawGlyph(id) ?: return@mapNotNull null
            Word(
                id = id,
                codepoint = codepoints[id],
                categories = r["category"].orEmpty().split(' ').filter { it.isNotBlank() },
                wordType = r["wordtype"].orEmpty(),
                meaning = r["meaning"].orEmpty(),
                fanMade = id in fanMade,
                glyph = Glyph.normalize(raw),
            )
        }
        return Lexicon(list, categoryOrder(), version)
    }
}

class XingyuFormatException(message: String) : Exception(message)

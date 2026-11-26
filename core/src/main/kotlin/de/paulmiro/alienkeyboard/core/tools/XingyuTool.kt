package de.paulmiro.alienkeyboard.core.tools

import de.paulmiro.alienkeyboard.core.data.LexiconCodec
import de.paulmiro.alienkeyboard.core.data.XingyuSource
import de.paulmiro.alienkeyboard.core.data.XingyuVerifier
import java.io.File
import kotlin.system.exitProcess

/**
 * Build-time tool, run by Gradle:
 *  - `verify <xingyuDir>`                  check the data
 *  - `generate <xingyuDir> <outFile>`      check, then write the binary lexicon asset
 *  - `diff <xingyuDir> <oldCommit>`        check, then summarize changes since an older commit
 */
fun main(args: Array<String>) {
    if (args.size < 2) usage()
    val dir = File(args[1])
    val report = XingyuVerifier.verify { path -> File(dir, path).takeIf { it.isFile }?.readText() }
    println("Xingyu data (${dir.path}, ${gitHead(dir) ?: "unknown commit"}):")
    print(report.format())
    if (!report.ok) {
        System.err.println("Xingyu data failed verification. The file paths or formats in third_party/xingyu changed.")
        exitProcess(1)
    }
    when (args[0]) {
        "verify" -> {}
        "generate" -> {
            if (args.size < 3) usage()
            val lexicon = XingyuSource.read(dir, gitHead(dir) ?: "unknown").toLexicon()
            val out = File(args[2])
            out.parentFile.mkdirs()
            out.outputStream().use { LexiconCodec.write(lexicon, it) }
            println("Wrote ${lexicon.words.size} words to $out (${out.length() / 1024} KiB)")
        }
        "diff" -> {
            if (args.size < 3) usage()
            printDiff(dir, args[2])
        }
        else -> usage()
    }
}

private fun usage(): Nothing {
    System.err.println("usage: verify <dir> | generate <dir> <out> | diff <dir> <oldCommit>")
    exitProcess(2)
}

private fun git(dir: File, vararg args: String): String? = try {
    val p = ProcessBuilder("git", *args).directory(dir).redirectErrorStream(false).start()
    val out = p.inputStream.bufferedReader().readText()
    if (p.waitFor() == 0) out else null
} catch (e: Exception) {
    null
}

private fun gitHead(dir: File) = git(dir, "rev-parse", "--short", "HEAD")?.trim()

private fun printDiff(dir: File, old: String) {
    val oldLex = try {
        XingyuSource.read({ path -> git(dir, "show", "$old:$path") }).toLexicon()
    } catch (e: Exception) {
        println("(could not read the old data for a summary: ${e.message})")
        return
    }
    val newLex = XingyuSource.read(dir).toLexicon()
    val oldIds = oldLex.words.map { it.id }.toSet()
    val newIds = newLex.words.map { it.id }.toSet()
    val changed = newLex.words.filter { w ->
        val o = oldLex[w.id] ?: return@filter false
        o.glyph.strokes.size != w.glyph.strokes.size ||
            o.glyph.strokes.zip(w.glyph.strokes).any { (a, b) -> !a.contentEquals(b) } ||
            o.categories != w.categories || o.codepoint != w.codepoint
    }
    val newCats = newLex.categories.map { it.id } - oldLex.categories.map { it.id }.toSet()
    println("Changes since $old: ${(newIds - oldIds).size} words added, ${(oldIds - newIds).size} removed, ${changed.size} changed; new categories: $newCats")
}

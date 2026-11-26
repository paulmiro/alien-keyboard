package de.paulmiro.alienkeyboard.output

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.core.content.FileProvider
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import de.paulmiro.alienkeyboard.core.data.Lexicon
import de.paulmiro.alienkeyboard.core.message.Cell
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

/** Puts a rendered message into the focused app. */
class MessageSender(private val context: Context) {
    enum class Result { INSERTED, COPIED_TO_CLIPBOARD, FAILED }

    private val outDir get() = File(context.cacheDir, "out")

    /**
     * Inserts [bitmap] as a PNG through the Commit Content API if the field accepts images,
     * otherwise copies it to the clipboard.
     */
    fun sendImage(bitmap: Bitmap, ic: InputConnection?, editorInfo: EditorInfo?): Result {
        cleanUp()
        val uri = try {
            writePng(bitmap)
        } catch (e: Exception) {
            return Result.FAILED
        }
        if (ic != null && editorInfo != null && acceptsPng(editorInfo)) {
            val info = InputContentInfoCompat(uri, ClipDescription(DESCRIPTION, arrayOf(PNG)), null)
            val flags = if (Build.VERSION.SDK_INT >= 25) InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION else 0
            if (InputConnectionCompat.commitContent(ic, editorInfo, info, flags, null)) return Result.INSERTED
        }
        return copyToClipboard(uri)
    }

    private fun acceptsPng(editorInfo: EditorInfo): Boolean =
        EditorInfoCompat.getContentMimeTypes(editorInfo).any { ClipDescription.compareMimeTypes(PNG, it) }

    private fun copyToClipboard(uri: Uri): Result {
        val cm = context.getSystemService(ClipboardManager::class.java) ?: return Result.FAILED
        cm.setPrimaryClip(ClipData.newUri(context.contentResolver, DESCRIPTION, uri))
        return Result.COPIED_TO_CLIPBOARD
    }

    private fun writePng(bitmap: Bitmap): Uri {
        outDir.mkdirs()
        // Random file names: the name must not reveal what the message says.
        val file = File(outDir, "${UUID.randomUUID()}.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    /** Old images are kept for a while, as the receiving app may read them lazily. */
    private fun cleanUp() {
        val cutoff = System.currentTimeMillis() - TimeUnit.HOURS.toMillis(6)
        outDir.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
    }

    companion object {
        private const val PNG = "image/png"
        private const val DESCRIPTION = "Alien message"

        /** Xingyu-compatible Private Use Area text; words without a codepoint are skipped. */
        fun toXingyuText(cells: List<Cell>, lexicon: Lexicon): String = buildString {
            for (c in cells) when (c) {
                is Cell.Glyph -> lexicon[c.wordId]?.codepoint?.let { appendCodePoint(it) }
                Cell.Blank -> append('　')
                Cell.LineBreak -> append('\n')
            }
        }
    }
}

package de.paulmiro.alienkeyboard.util

import android.content.Context
import android.os.Build
import android.util.Log
import de.paulmiro.alienkeyboard.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

/**
 * Records errors (caught ones and crashes) to a small file in app storage, so they can be read and
 * copied from the settings screen. Nothing leaves the device.
 */
object ErrorLog {
    private const val TAG = "AlienKeyboard"
    private const val FILE = "errors.log"
    private const val MAX_CHARS = 48_000

    @Volatile private var file: File? = null
    @Volatile private var installed = false

    /** Call once per process, as early as possible. Also records uncaught exceptions before the crash. */
    fun init(context: Context) {
        file = File(context.applicationContext.filesDir, FILE)
        if (installed) return
        installed = true
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            record("crash on thread ${thread.name}", e)
            previous?.uncaughtException(thread, e)
        }
    }

    fun record(where: String, e: Throwable) {
        try {
            Log.e(TAG, where, e)
            val f = file ?: return
            synchronized(this) {
                val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(Date())
                val entry = "=== $time · $where · v${BuildConfig.VERSION_NAME} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n" +
                    Log.getStackTraceString(e).take(6_000) + "\n"
                val old = if (f.exists()) f.readText() else ""
                f.writeText((old + entry).takeLast(MAX_CHARS))
            }
        } catch (_: Throwable) {
            // Logging must never cause another error.
        }
    }

    fun read(context: Context): String = try {
        File(context.applicationContext.filesDir, FILE).takeIf { it.exists() }?.readText().orEmpty()
    } catch (e: Throwable) {
        ""
    }

    fun clear(context: Context) {
        try {
            synchronized(this) { File(context.applicationContext.filesDir, FILE).delete() }
        } catch (_: Throwable) {
        }
    }
}

/**
 * Runs [block]; on any error, records it in the [ErrorLog] and returns [fallback] instead of
 * crashing. Coroutine cancellation is passed on.
 */
inline fun <T> guard(where: String, fallback: T, block: () -> T): T = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: Throwable) {
    ErrorLog.record(where, e)
    fallback
}

/** [guard] for actions without a result. */
inline fun guard(where: String, block: () -> Unit) = guard(where, Unit, block)

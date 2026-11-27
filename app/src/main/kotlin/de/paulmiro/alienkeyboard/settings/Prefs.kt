package de.paulmiro.alienkeyboard.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import de.paulmiro.alienkeyboard.util.guard

/** User settings and usage history. */
class Prefs(context: Context) {
    private val sp: SharedPreferences = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var spoilerMode: Boolean
        get() = bool(SPOILER_MODE, false)
        set(v) = sp.edit { putBoolean(SPOILER_MODE, v) }

    /** Cells per line in the sent image (and the compose strip). */
    var lineWidth: Int
        get() = int(LINE_WIDTH, DEFAULT_LINE_WIDTH).coerceIn(MIN_LINE_WIDTH, MAX_LINE_WIDTH)
        set(v) = sp.edit { putInt(LINE_WIDTH, v.coerceIn(MIN_LINE_WIDTH, MAX_LINE_WIDTH)) }

    var keysPerRow: Int
        get() = int(KEYS_PER_ROW, DEFAULT_KEYS_PER_ROW).coerceIn(MIN_KEYS_PER_ROW, MAX_KEYS_PER_ROW)
        set(v) = sp.edit { putInt(KEYS_PER_ROW, v.coerceIn(MIN_KEYS_PER_ROW, MAX_KEYS_PER_ROW)) }

    var includeFanMade: Boolean
        get() = bool(FAN_MADE, false)
        set(v) = sp.edit { putBoolean(FAN_MADE, v) }

    var layoutId: String
        get() = string(LAYOUT) ?: "categories"
        set(v) = sp.edit { putString(LAYOUT, v) }

    var haptics: Boolean
        get() = bool(HAPTICS, true)
        set(v) = sp.edit { putBoolean(HAPTICS, v) }

    /** Most recently used words of a category, newest first. */
    fun recents(category: String): List<String> = list("$RECENT_PREFIX$category")

    /** Most recently used words overall, newest first. */
    fun recentAll(): List<String> = list(RECENT_ALL)

    fun recordUse(wordId: String, category: String?) {
        sp.edit {
            if (category != null) putList(this, "$RECENT_PREFIX$category", wordId, MAX_RECENTS_PER_CATEGORY)
            putList(this, RECENT_ALL, wordId, MAX_RECENTS_ALL)
        }
    }

    fun clearHistory() = sp.edit {
        sp.all.keys.filter { it.startsWith(RECENT_PREFIX) || it == RECENT_ALL }.forEach { remove(it) }
    }

    private fun list(key: String): List<String> =
        string(key)?.split(SEP)?.filter { it.isNotEmpty() }.orEmpty()

    // Reads never throw: a value of the wrong type (or any storage error) gives the default.
    private fun bool(key: String, default: Boolean) = guard("pref $key", default) { sp.getBoolean(key, default) }
    private fun int(key: String, default: Int) = guard("pref $key", default) { sp.getInt(key, default) }
    private fun string(key: String): String? = guard("pref $key", null) { sp.getString(key, null) }

    private fun putList(editor: SharedPreferences.Editor, key: String, newest: String, max: Int) {
        val updated = (listOf(newest) + list(key).filter { it != newest }).take(max)
        editor.putString(key, updated.joinToString(SEP))
    }

    fun registerListener(l: SharedPreferences.OnSharedPreferenceChangeListener) = sp.registerOnSharedPreferenceChangeListener(l)
    fun unregisterListener(l: SharedPreferences.OnSharedPreferenceChangeListener) = sp.unregisterOnSharedPreferenceChangeListener(l)

    companion object {
        const val SPOILER_MODE = "spoiler_mode"
        const val LINE_WIDTH = "line_width"
        const val KEYS_PER_ROW = "keys_per_row"
        const val FAN_MADE = "fan_made"
        const val LAYOUT = "layout"
        const val HAPTICS = "haptics"
        private const val RECENT_PREFIX = "recent_cat_"
        private const val RECENT_ALL = "recent_all"
        private const val SEP = "\u001F"

        const val DEFAULT_LINE_WIDTH = 6
        const val MIN_LINE_WIDTH = 2
        const val MAX_LINE_WIDTH = 12
        const val DEFAULT_KEYS_PER_ROW = 12
        const val MIN_KEYS_PER_ROW = 8
        const val MAX_KEYS_PER_ROW = 14
        const val MAX_RECENTS_PER_CATEGORY = 14
        const val MAX_RECENTS_ALL = 40
    }
}

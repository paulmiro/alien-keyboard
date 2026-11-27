package de.paulmiro.alienkeyboard.settings

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import de.paulmiro.alienkeyboard.util.ErrorLog
import de.paulmiro.alienkeyboard.util.guard
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.runtime.DisposableEffect
import de.paulmiro.alienkeyboard.BuildConfig
import de.paulmiro.alienkeyboard.core.layout.Layouts
import de.paulmiro.alienkeyboard.data.LexiconStore
import de.paulmiro.alienkeyboard.ime.AlienImeService
import de.paulmiro.alienkeyboard.render.Palette

/**
 * Setup and settings. Never shows what glyphs mean: this screen is visible with spoiler mode off.
 */
class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = Prefs(this)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Palette.accent,
                    background = Palette.background,
                    surface = Palette.background,
                    onBackground = Palette.stroke,
                    onSurface = Palette.stroke,
                ),
            ) {
                Surface(Modifier.fillMaxSize()) {
                    SettingsScreen(prefs)
                }
            }
        }
    }

    private fun imeId() = "$packageName/${AlienImeService::class.java.name}"

    fun isEnabled(): Boolean = guard("check enabled", false) {
        getSystemService(InputMethodManager::class.java)?.enabledInputMethodList?.any { it.id == imeId() } == true
    }

    fun isSelected(): Boolean = guard("check selected", false) {
        Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) == imeId()
    }

    fun openImeSettings() = guard("open input settings") {
        try {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    fun showPicker() = guard("show picker") { getSystemService(InputMethodManager::class.java)?.showInputMethodPicker() }

    private fun copyToClipboard(text: String) = guard("copy error log") {
        getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Alien Keyboard error log", text))
        Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
    }

    @Composable
    private fun SettingsScreen(prefs: Prefs) {
        // Re-check the setup state whenever the activity resumes or regains focus.
        var tick by remember { mutableIntStateOf(0) }
        val owner = LocalLifecycleOwner.current
        DisposableEffect(owner) {
            val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
            owner.lifecycle.addObserver(obs)
            onDispose { owner.lifecycle.removeObserver(obs) }
        }
        val enabled = remember(tick) { isEnabled() }
        val selected = remember(tick) { isSelected() }

        var spoiler by remember { mutableStateOf(prefs.spoilerMode) }
        var confirmSpoiler by remember { mutableStateOf(false) }
        var lineWidth by remember { mutableIntStateOf(prefs.lineWidth) }
        var keysPerRow by remember { mutableIntStateOf(prefs.keysPerRow) }
        var fanMade by remember { mutableStateOf(prefs.includeFanMade) }
        var haptics by remember { mutableStateOf(prefs.haptics) }
        var layoutId by remember { mutableStateOf(prefs.layoutId) }
        var testText by remember { mutableStateOf("") }

        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Alien Keyboard", style = MaterialTheme.typography.headlineSmall)

            Section("Setup")
            Step(1, "Enable the keyboard", enabled) { Button(onClick = { openImeSettings() }) { Text(if (enabled) "Open settings" else "Enable") } }
            Step(2, "Switch to it", selected) { Button(onClick = { showPicker() }, enabled = enabled) { Text("Choose keyboard") } }
            OutlinedTextField(
                value = testText, onValueChange = { testText = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text("Try it here") }, minLines = 2,
            )
            Text(
                "Tap a key to open its group, long-press to type the key's own glyph. The send button sends the " +
                    "message as one image; long-press it to insert the message as Xingyu font text instead. " +
                    "Long-press the space bar to switch keyboards.",
                style = MaterialTheme.typography.bodySmall,
            )

            Section("Spoilers")
            SwitchRow(
                "Spoiler mode",
                "Shows translations: English search, word names and definitions, digit values and decimal number input. " +
                    "Figuring out the language is the point of the game, so this is off by default.",
                spoiler,
            ) { on ->
                if (on) confirmSpoiler = true else { spoiler = false; prefs.spoilerMode = false }
            }

            Section("Message image")
            Text("Glyphs per line: $lineWidth", style = MaterialTheme.typography.bodyLarge)
            Text("Longer messages wrap; a wrapped line starts with a blank cell.", style = MaterialTheme.typography.bodySmall)
            Slider(
                value = lineWidth.toFloat(),
                onValueChange = { lineWidth = it.toInt(); prefs.lineWidth = lineWidth },
                valueRange = Prefs.MIN_LINE_WIDTH.toFloat()..Prefs.MAX_LINE_WIDTH.toFloat(),
                steps = Prefs.MAX_LINE_WIDTH - Prefs.MIN_LINE_WIDTH - 1,
            )

            Section("Keyboard")
            Text("Keys per row: $keysPerRow", style = MaterialTheme.typography.bodyLarge)
            Slider(
                value = keysPerRow.toFloat(),
                onValueChange = { keysPerRow = it.toInt(); prefs.keysPerRow = keysPerRow },
                valueRange = Prefs.MIN_KEYS_PER_ROW.toFloat()..Prefs.MAX_KEYS_PER_ROW.toFloat(),
                steps = Prefs.MAX_KEYS_PER_ROW - Prefs.MIN_KEYS_PER_ROW - 1,
            )
            Text("Layout", style = MaterialTheme.typography.bodyLarge)
            Layouts.all.forEach { p ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = layoutId == p.id, onClick = { layoutId = p.id; prefs.layoutId = p.id })
                    Text(layoutName(p.id))
                }
            }
            SwitchRow("Vibrate on key press", null, haptics) { haptics = it; prefs.haptics = it }
            SwitchRow(
                "Fan-made glyphs",
                "Also offer the glyphs that the Xingyu fan font added (they are not in the game).",
                fanMade,
            ) { fanMade = it; prefs.includeFanMade = it }
            OutlinedButton(onClick = { guard("clear history") { prefs.clearHistory() } }) { Text("Clear recently used") }

            Section("Error log")
            var errors by remember(tick) { mutableStateOf(ErrorLog.read(this@SettingsActivity)) }
            if (errors.isEmpty()) {
                Text("No errors recorded.", style = MaterialTheme.typography.bodySmall)
            } else {
                Text(
                    "The keyboard recorded errors (including crashes). Copy the log to report them. It stays on this device.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    errors.takeLast(4_000),
                    Modifier.fillMaxWidth().heightIn(max = 240.dp).verticalScroll(rememberScrollState()),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { copyToClipboard(errors) }) { Text("Copy") }
                    OutlinedButton(onClick = { ErrorLog.clear(this@SettingsActivity); errors = "" }) { Text("Clear") }
                }
            }

            Section("About")
            val lex = remember { guard("load glyph data", null) { LexiconStore.get(this@SettingsActivity, true) } }
            val data = if (lex == null) "couldn't be loaded (see error log)" else
                "${lex.words.size} glyphs from the Xingyu fan font (github.com/windlandneko/xingyu, commit ${lex.sourceVersion})"
            Text(
                "Version ${BuildConfig.VERSION_NAME}. Glyph data: $data, extracted from Message From Aliens " +
                    "by Artless Games. Glyph designs © Artless Games. Unofficial fan project, personal use only.",
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(24.dp))
        }

        if (confirmSpoiler) {
            AlertDialog(
                onDismissRequest = { confirmSpoiler = false },
                title = { Text("Turn on spoiler mode?") },
                text = { Text("The keyboard will show what glyphs mean. This gives away the answers to the game's puzzles.") },
                confirmButton = {
                    TextButton(onClick = { spoiler = true; prefs.spoilerMode = true; confirmSpoiler = false }) { Text("Show spoilers") }
                },
                dismissButton = { TextButton(onClick = { confirmSpoiler = false }) { Text("Cancel") } },
            )
        }
    }

    private fun layoutName(id: String) = when (id) {
        "categories" -> "Groups (the game's dictionary order)"
        else -> id
    }
}

@Composable
private fun Section(title: String) {
    HorizontalDivider(Modifier.padding(top = 8.dp))
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun Step(n: Int, title: String, done: Boolean, action: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("$n. $title" + if (done) "  ✓" else "", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        action()
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

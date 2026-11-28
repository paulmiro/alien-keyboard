# Alien Keyboard

[<img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="54">](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/paulmiro/alien-keyboard)

An Android keyboard for the alien script of **Message From Aliens** (Artless Games).
Compose a message from the game's glyphs and send it, for example to Signal or WhatsApp,
as a single image in the game's look.

Unofficial fan project for personal use. Glyph designs © Artless Games. Key icons:
[Material Symbols](https://fonts.google.com/icons) (Apache License 2.0).

## Using it

1. Install the app with the Obtainium button above (or download the APK from
   [Releases](https://github.com/paulmiro/alien-keyboard/releases)) and open **Alien Keyboard**.
2. Tap **Enable** and turn on "Alien glyphs", then tap **Choose keyboard**.
3. In any app:
   - **Tap** a key to open its group (the game's dictionary category). The group's own
     glyph comes first; recently used glyphs are pinned at the top.
   - **Long-press** a key to type that key's glyph directly.
   - `123`: digits 0–6 and digits at places 1–3 (base 7).
   - The space bar adds a blank cell; **long-press the space bar** to switch keyboards.
     Return starts a new line, backspace deletes. When the message is empty, they act on
     the text field.
   - The **send** button sends the message as one PNG image. If the app doesn't accept images from
     keyboards, the image is copied to the clipboard instead, so you can paste it.
     **Long-press send** to insert the message as text for the
     [Xingyu font](https://github.com/windlandneko/xingyu) (Private Use Area codepoints).
   - Long messages wrap after 6 glyphs (configurable). A wrapped line starts with a
     blank cell.

### Spoiler mode

The game is about deciphering the language, so the keyboard shows **no translations** by
default. Turning on **Spoiler mode** in the app adds:

- English search (🔍)
- word names and definitions (long-press a glyph in a group)
- number row hints, and decimal → base-7 input (up to 342 so far)

### Errors

If something goes wrong, the keyboard records the error instead of crashing, where it can.
Errors and crashes appear under **Error log** in the app, where you can copy them for a bug
report. The log stays on the device.

## Development

Building, glyph data, releases and the project layout are described in [docs/](docs/README.md).

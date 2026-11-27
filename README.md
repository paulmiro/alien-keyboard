# Alien Keyboard

An Android keyboard for the alien script of **Message From Aliens** (Artless Games).
Compose a message from the game's glyphs and send it, for example to Signal or WhatsApp,
as a single image in the game's look.

Unofficial fan project for personal use. Glyph designs © Artless Games. Key icons:
[Material Symbols](https://fonts.google.com/icons) (Apache License 2.0).

## Using it

1. Install the APK and open **Alien Keyboard**.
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

## Building

Needs JDK 17+ and the Android SDK (platform 36).

```bash
git clone --recurse-submodules https://github.com/paulmiro/alien-keyboard.git
```

```bash
./gradlew :app:assembleDebug
```

Tests (the app tests also render screenshots to `app/build/test-out/`):

```bash
./gradlew :core:test :app:testDebugUnitTest
```

### Glyph data

The glyphs come from the [Xingyu](https://github.com/windlandneko/xingyu) fan font, which
extracts the game's word table (strokes, categories, definitions) and assigns frozen
codepoints. It is a git submodule in `third_party/xingyu`. On every build,
`generateGlyphAsset` checks that the data can still be read (file paths, CSV columns,
glyph format, codepoints and categories) and converts it into `lexicon.bin`.

To move to the newest Xingyu data:

```bash
./gradlew updateXingyu
```

This updates the submodule, verifies it, prints what changed and resets the submodule to
the previous commit if verification fails. Commit the bump afterwards:

```bash
git add third_party/xingyu
```

## Releases (Obtainium)

The version lives in `gradle.properties` (`appVersionName`, `appVersionCode`). When a push
to `main` carries a version that has no release yet, the Release workflow builds a signed
APK and publishes it as release `v<appVersionName>`. Pushing a matching `v*` tag works too.
Point Obtainium at this repository. Signing needs four repository secrets:

| Secret | Value |
|---|---|
| `SIGNING_KEYSTORE_BASE64` | the keystore file, base64 encoded |
| `SIGNING_KEYSTORE_PASSWORD` | keystore password |
| `SIGNING_KEY_ALIAS` | key alias |
| `SIGNING_KEY_PASSWORD` | key password |

Create a keystore once and keep it safe: updates must be signed with the same key.

```bash
keytool -genkeypair -v -keystore release.jks -keyalg RSA -keysize 4096 -validity 10000 -alias alien-keyboard
```

```bash
base64 -w0 release.jks
```

## Project layout

- `core/`: plain Kotlin. Reads and verifies the Xingyu data, lexicon model and binary
  asset, message wrapping, base-7 numbers, search, keyboard layouts (plain data, so more
  can be added) and the spoiler policy.
- `app/`: the Android app. The input method service and its Compose UI, image rendering
  and sending, and the settings/setup screen.

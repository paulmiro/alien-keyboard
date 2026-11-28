# Project layout

- `core/`: plain Kotlin. Reads and verifies the Xingyu data, lexicon model and binary
  asset, message wrapping, base-7 numbers, search, keyboard layouts (plain data, so more
  can be added) and the spoiler policy.
- `app/`: the Android app. The input method service and its Compose UI, image rendering
  and sending, and the settings/setup screen.

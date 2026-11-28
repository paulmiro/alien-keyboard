# Building and testing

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

See also [glyph data](glyph-data.md) for how the glyph asset is generated.

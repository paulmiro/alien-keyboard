# Notes for Claude

## Releases: do this for (almost) every change

The owner installs this app through Obtainium, which only sees GitHub releases. So after
almost every change that reaches `main` (anything a user could notice: features, fixes, data
updates; not pure CI/docs/test tweaks), publish a new version:

1. Bump `appVersionName` (semver: patch for fixes, minor for features) **and** increase
   `appVersionCode` by 1 in `gradle.properties`.
2. Commit the bump (it can be part of the change's commit) and push `main`.
3. The Release workflow then publishes `v<appVersionName>`; it creates the tag itself
   (cloud sessions can't push tags). Check that its run succeeded.

Pushes to `main` without a version bump publish nothing (that release already exists). Signing uses the
repository secrets `SIGNING_KEYSTORE_BASE64`, `SIGNING_KEYSTORE_PASSWORD`,
`SIGNING_KEY_ALIAS` and `SIGNING_KEY_PASSWORD`; never change the signing key.

## Project rules

- Work directly on `main`; commit and push in small steps.
- Spoilers: the game is about deciphering the language. Word IDs, meanings, category
  names, digit values and English search must only appear in the UI through
  `SpoilerPolicy` (spoiler mode, off by default). The UI tests enforce this.
- Never bundle images of the game's glyphs; only the abstract stroke data from the Xingyu
  submodule (`third_party/xingyu`). Update it with `./gradlew updateXingyu`.
- Developer docs live in `docs/`; the README is for users only.
- Build needs the Android SDK (`local.properties` → `sdk.dir`). Tests:
  `./gradlew :core:test :app:testDebugUnitTest`.

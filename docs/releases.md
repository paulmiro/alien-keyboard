# Releases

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

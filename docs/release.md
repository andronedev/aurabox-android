# Release

`./gradlew :app:assembleRelease` makes `app/build/outputs/apk/release/`: `app-release-unsigned.apk` without a key, `app-release.apk`, signed, with one.

## Your key, once

Keep it out of this repository, and save a copy: without it, no update can be installed over the application.

```bash
keytool -genkeypair -keystore ~/aurabox.jks -alias aurabox -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Aurabox"
```

Then in `~/.gradle/gradle.properties`, which is not in the repository either, with the full path:

```properties
aurabox.keystore=/full/path/to/aurabox.jks
aurabox.keystore.password=…
```

## Each version

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`.
2. `./gradlew verify :app:assembleRelease`
3. Make a GitHub release whose tag is the version, with the signed APK: the application looks there for updates.

A debug APK has another key: uninstall it before the first signed one. The code is not shrunk (`isMinifyEnabled`): try such a build on a phone before switching it on.

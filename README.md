# LiteTunes

A tiny YouTube Music player for Android 5.0+ (API 21). Pure Java, no AndroidX, no Kotlin runtime, no native code,
so one APK runs on 32-bit and 64-bit devices alike. The UI is drawn in code, with no image assets.

## Features

- Song search (YouTube Music songs, YouTube Music videos, or all of YouTube)
- Saved songs (tap the heart)
- Mini player and full Now Playing screen with seek bar
- Shuffle, repeat (off / all / one), sleep timer
- Background playback with media notification, lock-screen controls, audio focus, pause on headphone unplug
- Settings: light / dark / follow system, six accent colours, audio quality (best / balanced / data saver),
  search source, headphone behaviour, clear saved songs

## Build

Push this folder to a GitHub repo. The `Build APK` workflow runs on every push (or start it from the Actions tab).
Download `LiteTunes-apk` from the finished run, unzip it and install `app-release.apk`.

Locally: `gradle :app:assembleRelease` with JDK 17, Gradle 8.11+ and the Android SDK (platform 34).

## If search or playback stops working

YouTube changes its internals often. Streams are resolved by
[NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor). Bump `newpipeVersion` in `gradle.properties`
to the newest release tag and rebuild.

The release build is signed with the debug key so it installs directly. Use your own keystore before sharing it.

## Licence

NewPipeExtractor is GPL-3.0, so distributing builds of this app means distributing it under GPL-3.0 too.

# LiteTunes

A tiny YouTube Music player for Android 5.0+ (API 21). Pure Java, no AndroidX, no Kotlin runtime, no native code,
so one APK runs on 32-bit and 64-bit devices alike.

Features: song search, queue with next/previous, seek bar, background playback, media notification and lock-screen
controls, headphone-unplug pause, audio focus handling, and a saved-songs list (long-press a song).

## Build

The `Build Android APK` workflow builds a release APK on pushes and pull requests to `main`, or when started
manually from the Actions tab. Download the `LiteTunes-apk` artifact from the completed run, unzip it, and install
`app-release.apk`.

Locally: `gradle :app:assembleRelease` with JDK 17, Gradle 8.11+ and the Android SDK (platform 34).

## If search or playback stops working

YouTube changes its internals often. Streams are resolved by
[NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor). Bump `newpipeVersion` in `gradle.properties`
to the newest release tag and rebuild.

The release build is signed with the debug key so it installs directly. Use your own keystore before sharing it.

## Licence

NewPipeExtractor is GPL-3.0, so distributing builds of this app means distributing it under GPL-3.0 too.

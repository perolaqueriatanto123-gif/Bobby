# BOBBY

BOBBY is a native Android streaming-studio project focused exclusively on Twitch.

## Current delivery

The app now includes a native Compose scene editor backed by Room, text and image layers, in-editor camera preview, Twitch Device Code OAuth/chat, encrypted storage for the Twitch stream key, and a MediaProjection foreground service that sends a scene containing text/images/chat and one camera source to Twitch over RTMPS. The stream engine and UI integration are implemented in source but still require a successful CI build and physical-device/Twitch testing before they can be considered verified.

## Build

- Android Studio, JDK 17, Gradle 8.9, and Android SDK 35.
- Run `gradle :app:assembleDebug` or `gradle :app:testDebugUnitTest` from the repository root.
- In Android Studio, configure a local Gradle 8.9 installation if the IDE asks for a Gradle distribution.
- CI installs Gradle and the Android SDK, runs unit tests and builds a debug APK.
- This initial environment did not contain Gradle or an Android SDK, so no local APK is claimed.

To connect Twitch, register a public native app and enter its Client ID in Ajustes. Enter the stream key from Twitch Creator Dashboard separately; it is encrypted with Android Keystore and is never part of the repository or APK. Never share either credential. See [`docs/twitch-integration.md`](docs/twitch-integration.md).

## Permissions

Camera and microphone permissions are requested when their respective sources are used. Screen-capture consent is requested by Android for each broadcast. BOBBY does not claim that MediaProjection hides its own UI or other overlays; see [`docs/permissions.md`](docs/permissions.md).

## Documentation

- [Technical investigation and known platform limits](docs/technical-investigation.md)
- [Installation and development](docs/installation.md)
- [Twitch integration status and requirements](docs/twitch-integration.md)
- [Implemented and pending features](docs/status.md)
- [Test and validation status](docs/testing.md)

## CI artifacts and releases

Pushes and pull requests run unit tests and generate a downloadable debug APK. Tags matching `v*` also build an **unsigned** release APK; it is not suitable for distribution until signed through a separately configured release process. The workflow never embeds personal Twitch credentials.

## Project status

The implementation and validation boundary is recorded in [`docs/technical-investigation.md`](docs/technical-investigation.md) and [`docs/testing.md`](docs/testing.md). No physical device or Twitch account was available here, so no successful broadcast or privacy test is claimed.

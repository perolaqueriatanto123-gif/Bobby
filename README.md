# BOBBY

BOBBY is a native Android streaming-studio project focused exclusively on Twitch.

## Current delivery

The repository now contains the Android app foundation: a dark Compose interface, local Room-backed scenes and layers, text/image layer creation, image picking, and basic layer ordering/visibility/locking/duplication/deletion. It does **not** yet connect Twitch, capture the screen or camera, or transmit video. Those features need the platform/API work and physical-device validation described in [`docs/technical-investigation.md`](docs/technical-investigation.md).

## Build

- Android Studio, JDK 17, Gradle 8.9, and Android SDK 35.
- Run `gradle :app:assembleDebug` or `gradle :app:testDebugUnitTest` from the repository root.
- In Android Studio, configure a local Gradle 8.9 installation if the IDE asks for a Gradle distribution.
- CI installs Gradle and the Android SDK, runs unit tests and builds a debug APK.
- This initial environment did not contain Gradle or an Android SDK, so no local APK is claimed.

No Twitch credentials are needed for this increment. Do not commit Twitch client secrets, OAuth tokens, or stream keys. A Twitch developer application and a verified native OAuth flow will be needed before Twitch integration is implemented.

## Permissions

The current app declares no camera, microphone, overlay, notification, or screen-capture permissions because it does not use those capabilities. See [`docs/permissions.md`](docs/permissions.md) before adding them.

## Documentation

- [Technical investigation and known platform limits](docs/technical-investigation.md)
- [Installation and development](docs/installation.md)
- [Twitch integration status and requirements](docs/twitch-integration.md)
- [Implemented and pending features](docs/status.md)
- [Test and validation status](docs/testing.md)

## CI artifacts and releases

Pushes and pull requests run unit tests and generate a downloadable debug APK. Tags matching `v*` also build an **unsigned** release APK; it is not suitable for distribution until signed through a separately configured release process. The workflow never embeds personal Twitch credentials.

## Project status

The implementation and validation boundary is recorded in [`docs/technical-investigation.md`](docs/technical-investigation.md) and [`docs/testing.md`](docs/testing.md). CI is configured, but no real phone, Twitch account, or live broadcast was available for this delivery.

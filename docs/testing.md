# Test and validation status

## Automated

- `SceneOrderingTest` checks layer movement, ordering, and boundary behavior.
- `BobbyDatabaseTest` writes a scene/layer, closes and reopens Room, and verifies the saved data can be recovered.
- `BobbyDatabaseTest` checks the version 1-to-2 text-style migration.
- `TwitchIrcParserTest` checks parsing of Twitch IRC chat messages.
- GitHub Actions runs `testDebugUnitTest`, emulator-backed `connectedDebugAndroidTest`, and `assembleDebug` on pushes and pull requests.
- Dependency review runs for pull requests when GitHub dependency review is available.

## Manual/device tests not performed

No Android SDK, emulator, or physical device was available in the implementation environment. The latest source changes have not yet passed a build and no current APK is available from them. The MediaProjection service, camera composition, audio, Twitch OAuth/chat, RTMPS ingest, background behavior, reconnect behavior, scene changes during a broadcast, image URI grants, thermal behavior, and prolonged streaming have not been tested on-device.

Do not treat CI compilation or unit tests as evidence of a successful Twitch stream. Device validation must include Android API 29, 33, 34, 35 and the current supported release, plus a real Twitch test channel. A capture-privacy test is required before describing any UI as private.

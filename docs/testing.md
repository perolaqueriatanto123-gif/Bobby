# Test and validation status

## Automated

- `SceneOrderingTest` checks layer movement, ordering, and boundary behavior.
- `BobbyDatabaseTest` writes a scene/layer, closes and reopens Room, and verifies the saved data can be recovered.
- GitHub Actions runs `testDebugUnitTest`, emulator-backed `connectedDebugAndroidTest`, and `assembleDebug` on pushes and pull requests.
- Dependency review runs for pull requests when GitHub dependency review is available.

## Manual/device tests not performed

No Android SDK, emulator, or physical device was available in the implementation environment. No APK was built here. The following are not implemented or have not been tested: Room lifecycle on-device, image URI persistence/revocation, screen/app capture, camera, audio, Twitch OAuth/API/chat, scene switching during transmission, background streaming, reconnection, overlay exclusion, thermal behavior, or a prolonged broadcast.

Do not treat CI compilation or unit tests as evidence of a successful Twitch stream. Device validation must include Android API 29, 33, 34, 35 and the current supported release, plus a real Twitch test channel before claiming streaming support.

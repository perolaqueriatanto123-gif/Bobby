# Permission plan

The current application requests no runtime or special permissions. This is intentional: scene editing and local persistence do not need access to the camera, microphone, other apps, or notifications.

| Capability (not implemented yet) | Permission/API to evaluate when implementing it | User-facing reason |
|---|---|---|
| Select a local image | System document picker (`ACTION_OPEN_DOCUMENT`); no broad media-library permission | Choose an image to add to a scene |
| Capture screen/app | User-consented `MediaProjection`; foreground service of type `mediaProjection` | Stream the selected screen or app |
| Camera | `CAMERA`; foreground service type `camera` when applicable | Add a camera source to the scene |
| Microphone | `RECORD_AUDIO`; foreground service type `microphone` when applicable | Include the streamer's voice |
| External controls | `SYSTEM_ALERT_WINDOW` special access, only after the user enables the optional overlay | Show private stream controls above other apps |
| Notifications | `POST_NOTIFICATIONS` on Android 13+ where the app needs notification permission | Show optional chat alerts; foreground-service notification rules are separate |
| Network/Twitch | `INTERNET` normal permission; OAuth scopes only for selected Twitch features | Connect to Twitch and exchange chat/stream data |

The exact foreground-service declarations and runtime flow must be checked against the target Android API level at implementation time. The overlay is not assumed to be excluded from a full-screen MediaProjection capture; no private floating control should be enabled until that behavior is verified on supported devices.

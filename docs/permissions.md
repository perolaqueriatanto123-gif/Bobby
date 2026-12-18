# Permission plan

Permissions are requested only when the corresponding source or stream is used.

| Capability | Permission/API | User-facing reason |
|---|---|---|
| Select a local image | System document picker (`ACTION_OPEN_DOCUMENT`); no broad media-library permission | Choose an image to add to a scene |
| Capture screen | User-consented `MediaProjection`; foreground service type `mediaProjection` | Stream the display the user selects in Android's capture dialog |
| Camera | Runtime `CAMERA`; foreground service type `camera` when a camera layer is active | Add a camera source to the live composition |
| Microphone/audio | Runtime `RECORD_AUDIO`; foreground service type `microphone` | Include voice and, where Android and the source app permit, internal audio |
| Notifications | Persistent foreground-service notification with a stop action; no notification runtime request currently | Show that a broadcast is running and allow it to be stopped |
| Network/Twitch | `INTERNET` normal permission; OAuth scopes `chat:read` and `chat:edit` | Connect chat and send/receive messages |

No `SYSTEM_ALERT_WINDOW` permission or floating controller is implemented. MediaProjection may capture app windows and overlays; the user must inspect and approve Android's capture prompt, and BOBBY does not claim that its UI is excluded from capture. The user must grant capture again for every broadcast. Camera/microphone foreground-service restrictions vary by Android release and require testing on API 29, 33, 34, 35, and current supported versions.

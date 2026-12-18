# BOBBY: investigación técnica inicial

**Alcance:** evaluación previa a la implementación del primer incremento del producto.
**Fecha:** 2026-12-18.

## Alcance y verificación

El repositorio inicial solo contenía un README. Intenté consultar las páginas oficiales prioritarias de Android y Twitch, pero la resolución DNS no está disponible en este entorno. Por eso, este documento distingue las restricciones técnicas conocidas de los puntos que aún necesitan comprobación directa contra la documentación y pruebas en dispositivos. No se afirma que se haya realizado una transmisión real ni una prueba de captura.

Fuentes oficiales que deben contrastarse antes de integrar cada API:

- [Media projection](https://developer.android.com/media/grow/media-projection)
- [Foreground services](https://developer.android.com/develop/background-work/services/foreground-services)
- [Permisos de aplicaciones](https://developer.android.com/guide/topics/permissions/overview)
- [Ventanas superpuestas](https://developer.android.com/reference/android/Manifest.permission#SYSTEM_ALERT_WINDOW)
- [Audio playback capture](https://developer.android.com/media/platform/av-capture)
- [CameraX](https://developer.android.com/media/camera/camerax)
- [Android vitals](https://developer.android.com/topic/performance/vitals)
- [Twitch API](https://dev.twitch.tv/docs/api/)
- [Twitch OAuth](https://dev.twitch.tv/docs/authentication/)
- [Twitch Chat y EventSub](https://dev.twitch.tv/docs/chat/)
- [Send Chat Message](https://dev.twitch.tv/docs/api/reference/#send-chat-message)
- [Ingests de Twitch](https://stream.twitch.tv/ingests/)
- [Android y Google Play: permisos y servicios](https://support.google.com/googleplay/android-developer/)

## Hallazgos y decisiones

### Android, permisos y captura

- `MediaProjection` requiere consentimiento explícito del usuario. La captura se termina cuando se revoca el consentimiento o se detiene la sesión; la aplicación debe atender `MediaProjection.Callback` y liberar su `VirtualDisplay`, superficies y codificadores.
- Android 14 (API 34) incorpora compartir una sola aplicación además de la pantalla completa. El token de proyección y la creación de la sesión están sujetos a restricciones de reutilización más estrictas que en versiones anteriores. El flujo debe obtener consentimiento para cada sesión y no asumir que el token se puede reutilizar.
- Para mantener captura en segundo plano, se necesita un servicio en primer plano declarado con el tipo correspondiente a proyección multimedia y notificación persistente. El micrófono y la cámara tienen tipos y permisos de ejecución independientes; las restricciones de inicio de servicios cambian por nivel de API y estado de la aplicación.
- Android 13+ controla la visibilidad de notificaciones con `POST_NOTIFICATIONS`; el permiso de notificaciones no elimina la obligación de notificar correctamente un servicio en primer plano.
- El audio de reproducción no equivale a captura de micrófono: `AudioPlaybackCapture` está sujeto a versión, consentimiento, configuración de la aplicación fuente y restricciones del sistema. Algunas aplicaciones pueden impedir captura. No se debe prometer capturar cualquier juego o llamada.
- `SYSTEM_ALERT_WINDOW` requiere autorización especial otorgada desde Ajustes y debe solicitarse solo cuando el usuario habilite el control flotante. Una superposición no se puede tratar como privada por defecto: una captura de pantalla completa puede incluir contenido superpuesto. Compartir una sola aplicación puede evitar fuentes ajenas a esa aplicación, pero no sustituye una prueba del flujo concreto. El diseño seguro inicial será no mostrar controles sobre el lienzo transmitido; el modo flotante queda pendiente de una prueba de exclusión en dispositivos/versiones compatibles y debe desactivarse si no se puede garantizar.
- Las ventanas protegidas con `FLAG_SECURE`, contenido DRM y aplicaciones que bloquean captura pueden aparecer en negro o impedir la captura. No hay un mecanismo legítimo para eludir estas restricciones.
- Cámara y micrófono requieren permisos de ejecución y, al usarse en segundo plano, sus tipos de servicio aplicables. CameraX es la opción de alto nivel para vista previa/captura convencional; la integración de frames con un compositor en tiempo real debe medirse y podría requerir Camera2/SurfaceTexture.
- Los servicios en primer plano no garantizan ejecución perpetua ni evitan límites térmicos, ahorro de batería o terminación por el sistema. La app deberá recuperarse de errores y explicar que el fabricante puede aplicar restricciones adicionales.
- Google Play limita permisos especiales, servicios en primer plano y uso de captura al caso de uso central y claramente visible. El permiso de superposición no debe ser requisito para transmitir.

### Twitch: cuenta, API y chat

- El código implementa OAuth Device Code con Client ID público, validación/renovación de token, y scopes `chat:read` y `chat:edit`; el usuario no introduce contraseña ni Client Secret. Falta validar el flujo con una aplicación y cuenta reales.
- El chat usa IRC de Twitch sobre WebSocket seguro, PING/PONG y reintento de conexión. EventSub no está implementado; tampoco están implementadas funciones de moderación, fijado ni seguidores.
- Enviar mensajes mediante Helix `Send Chat Message` es distinto de leer el chat: requiere autenticación del usuario/bot y scopes compatibles. Los scopes exactos dependen del método y del rol de la cuenta y se deben verificar al integrar cada endpoint.
- El estado público de una transmisión puede consultarse con Helix; leer datos privados, administrar moderación, fijar mensajes o acceder a seguidores depende de endpoint, rol y scopes. No se asumirá que una acción de moderación está disponible para cualquier streamer.
- La ingestión audiovisual es independiente de Helix. El servicio usa RTMPS y guarda la clave mediante AES-GCM con Android Keystore; la URL no se registra. La conexión aún requiere probarse con Twitch.

### Motor audiovisual y bibliotecas

- Se añadió RootEncoder 2.8.2 (Apache-2.0, distribución JitPack) para la composición GL y codificación H.264/AAC; usa `ScreenSource`, `MixAudioSource`, filtros de imagen/texto/superficie y un `GenericStream`. Deben medirse sincronización, orientación, pérdida de superficie, presión de memoria y temperatura en hardware real.
- `MediaCodec` permite priorizar codificadores de hardware, pero la disponibilidad, perfiles y límites de resolución varían por dispositivo. La selección de bitrate/FPS necesita degradación controlada y no puede bloquear el hilo de UI.
- Un compositor único comparte el render loop y los recursos entre capas; no se crearán procesos o codificadores por objeto. Las imágenes deben decodificarse a tamaños de salida razonables y liberarse al cambiar de escena.
- Camera2 proporciona la entrada de cámara dentro del editor y del compositor. Room persiste escenas/capas; OkHttp implementa OAuth, Helix y WebSocket. El contenido interno de otras apps solo se captura si Android y la app origen permiten playback capture.
- El código no implementa una ventana flotante: SYSTEM_ALERT_WINDOW queda fuera de alcance hasta que una prueba pueda demostrar privacidad frente a MediaProjection.

## Arquitectura incremental

La aplicación se organiza en módulos de una sola app Android, con límites internos:

- `data`: Room, DAO y repositorio de escenas.
- `domain`: operaciones y modelos de escenas/capas.
- `ui`: Compose, navegación ligera y editor de escenas.
- `streaming`: servicio en primer plano, MediaProjection, filtros GL, captura/codificación y conexión RTMPS.
- `twitch`: Device Code OAuth, Helix, IRC sobre WebSocket, chat y clave cifrada.

El primer incremento implementa navegación, persistencia local, creación/selección de escenas y capas de texto. Imágenes se pueden adjuntar como URI local mediante el selector del sistema. Las fuentes que requieren hardware o APIs externas se mostrarán como no disponibles hasta que exista una implementación real; no habrá controles que aparenten iniciar una transmisión.

## Riesgos y pruebas pendientes

1. Verificar los requisitos vigentes de MediaProjection y servicios en primer plano en API 29, 33, 34, 35 y la versión estable actual.
2. Probar captura de pantalla completa y de aplicación, con notificación, ventanas del sistema y controles privados en dispositivos físicos. No declarar el overlay privado sin esa prueba.
3. Medir composición/codificación continua, cambios de escena y recuperación tras pérdida de red en varios niveles de hardware.
4. Confirmar scopes, OAuth nativo, límites y chat contra la documentación oficial y una cuenta de prueba.
5. Compilar y ejecutar lint/pruebas en CI; el entorno local no contiene Gradle ni Android SDK.

## Estado de entrega

Este informe no es una certificación ni un informe de pruebas final. El código de captura, Twitch y streaming se ha añadido, pero esta revisión aún no ha compilado ni probado el APK. No se afirma que la emisión real, la privacidad de la captura o la estabilidad prolongada estén verificadas.

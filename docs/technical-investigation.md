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

- Helix usa OAuth y requiere validar tokens; los permisos se conceden mediante scopes y deben limitarse a lo necesario. No se deben incorporar secretos de cliente privados en un APK. El flujo OAuth de cliente nativo y el almacenamiento/renovación segura de tokens deben confirmarse contra la guía vigente antes de escribir la integración.
- El chat admite más de una vía: EventSub sobre WebSocket y la interfaz de chat/IRC de Twitch. Para BOBBY se debe preferir EventSub cuando cubra los eventos necesarios y conservar IRC solo si una función requerida no tiene sustituto adecuado. Ambas requieren reconexión y gestión de expiración/autorización.
- Enviar mensajes mediante Helix `Send Chat Message` es distinto de leer el chat: requiere autenticación del usuario/bot y scopes compatibles. Los scopes exactos dependen del método y del rol de la cuenta y se deben verificar al integrar cada endpoint.
- El estado público de una transmisión puede consultarse con Helix; leer datos privados, administrar moderación, fijar mensajes o acceder a seguidores depende de endpoint, rol y scopes. No se asumirá que una acción de moderación está disponible para cualquier streamer.
- La ingestión de vídeo es independiente de Helix: RTMP transporta la transmisión a un ingest de Twitch y requiere credenciales de transmisión. Las claves de transmisión son secretos; no se deben escribir en logs ni en el repositorio. La disponibilidad de RTMPS y los parámetros de ingest deben verificarse antes de habilitarlos.

### Motor audiovisual y bibliotecas

- Una salida nativa plausible es capturar superficies, componerlas en un contexto EGL/OpenGL ES y alimentar `MediaCodec` para H.264 y AAC, con un transporte RTMP/FLV. Deben medirse sincronización, timestamps, cambios de orientación, pérdida de superficie, presión de memoria y calor en hardware real.
- `MediaCodec` permite priorizar codificadores de hardware, pero la disponibilidad, perfiles y límites de resolución varían por dispositivo. La selección de bitrate/FPS necesita degradación controlada y no puede bloquear el hilo de UI.
- Un compositor único comparte el render loop y los recursos entre capas; no se crearán procesos o codificadores por objeto. Las imágenes deben decodificarse a tamaños de salida razonables y liberarse al cambiar de escena.
- CameraX encaja con la captura de cámara convencional; Room para escenas/capas estructuradas; DataStore para preferencias; Retrofit/OkHttp para Helix y WebSocket para EventSub. Ninguna biblioteca RTMP se incorporó aún: hace falta revisar actividad, compatibilidad Android, licencia, mantenimiento, soporte de MediaProjection y comportamiento ante reconexiones antes de elegir una.
- Room se usará primero para persistir escenas y capas. El primer incremento no incluye captura ni emisión; no se añadirá permiso de cámara, micrófono, overlay ni proyección hasta que la funcionalidad correspondiente exista.

## Arquitectura incremental

La aplicación se organiza en módulos de una sola app Android, con límites internos:

- `data`: Room, DAO y repositorio de escenas.
- `domain`: operaciones y modelos de escenas/capas.
- `ui`: Compose, navegación ligera y editor de escenas.
- Futuro `capture`: ciclo de vida de MediaProjection y servicio en primer plano.
- Futuro `composition`: EGL/GL y superficies de entrada.
- Futuro `twitch`: OAuth, Helix, EventSub/chat.
- Futuro `streaming`: codificación y transporte RTMP, aislados de la UI.

El primer incremento implementa navegación, persistencia local, creación/selección de escenas y capas de texto. Imágenes se pueden adjuntar como URI local mediante el selector del sistema. Las fuentes que requieren hardware o APIs externas se mostrarán como no disponibles hasta que exista una implementación real; no habrá controles que aparenten iniciar una transmisión.

## Riesgos y pruebas pendientes

1. Verificar los requisitos vigentes de MediaProjection y servicios en primer plano en API 29, 33, 34, 35 y la versión estable actual.
2. Probar captura de pantalla completa y de aplicación, con notificación, ventanas del sistema y controles privados en dispositivos físicos. No declarar el overlay privado sin esa prueba.
3. Medir composición/codificación continua, cambios de escena y recuperación tras pérdida de red en varios niveles de hardware.
4. Confirmar scopes, OAuth nativo, límites y reconexión de EventSub/Helix en documentación oficial accesible.
5. Revisar licencia, mantenimiento y compatibilidad de una implementación RTMP antes de elegir dependencia.
6. Ejecutar compilación y pruebas en CI; este entorno no contiene Gradle, Android SDK ni dispositivo conectado.

## Estado de entrega

Este informe es una evaluación inicial, no una certificación ni el informe de pruebas final. En el repositorio de partida no existían código, workflows, APK, credenciales ni integración Twitch. El trabajo siguiente establece una base instalable y persistente; la emisión real y las integraciones externas quedan explícitamente pendientes de implementación y validación.

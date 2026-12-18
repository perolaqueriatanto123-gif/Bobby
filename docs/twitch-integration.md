# Integración con Twitch: estado y requisitos

El código implementa Twitch Device Code OAuth, validación de tokens, lectura/envío de chat mediante IRC WebSocket, consulta del estado del canal con Helix, y RTMPS para emitir con una clave guardada cifrada en Android Keystore. Esta ruta no se ha compilado ni validado en un teléfono o cuenta real en esta entrega.

## Configuración

- Registrar una aplicación en el [portal de desarrolladores de Twitch](https://dev.twitch.tv/console/apps).
- En Ajustes de BOBBY, guardar el Client ID público, iniciar la autorización y completar el código de Twitch en el navegador. El flujo no requiere dominio, URI de retorno ni Client Secret.
- Guardar aparte la clave de emisión desde el panel de Twitch. BOBBY no solicita contraseña ni registra la clave.
- Para transmitir, guardar una escena, conceder permiso de micrófono/cámara si la escena lo requiere, y aceptar la captura que solicita Android. Comprueba el contenido visible en el diálogo del sistema antes de permitirla.
- Enviar mensajes y leer el chat requiere scopes `chat:read` y `chat:edit`; Helix usa el token validado y Client ID. No se incluyen scopes de moderación ni seguidores.
- Las capas chat son una opción explícita del editor. El chat privado de BOBBY no se añade automáticamente a la escena.

## Limitaciones y pruebas pendientes

- No afirmar compatibilidad hasta completar build de CI y una prueba real de autorización/chat/RTMPS con un canal de prueba.
- El servicio solo transmite la escena activa al iniciarse. Los cambios de escena y la reconexión automática RTMP no están integrados.
- Captura de audio interno depende de Android 10+ y de que la app origen permita playback capture; en versiones anteriores se captura solo micrófono.
- La clave no se puede recuperar si Android Keystore se invalida; vuelve a guardarla desde Twitch Creator Dashboard.
- Las limitaciones de capturar otras apps, ventanas superpuestas y contenido protegido dependen del sistema y la aplicación origen. No se promete que una ventana privada quede excluida de MediaProjection.

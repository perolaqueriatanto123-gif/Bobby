# Estado de BOBBY

## Implementado en el código; pendiente de verificación en dispositivo

- Aplicación Android nativa Kotlin/Compose con tema oscuro.
- Persistencia local Room de escenas y capas; crear, renombrar y eliminar escenas.
- Añadir capas de texto y seleccionar PNG/JPEG/WebP mediante el selector del sistema.
- Persistir acceso URI seleccionado y mostrar vista previa local de imagen reducida.
- Seleccionar capa, cambiar posición mediante controles, tamaño proporcional, opacidad y orden; ocultar, bloquear, duplicar y eliminar.
- Preview de cámara frontal/trasera y fuentes de cámara, chat, texto e imagen en la composición del encoder.
- OAuth Twitch Device Code, chat IRC sobre WebSocket, estado Helix del canal y envío de mensajes.
- Clave de emisión cifrada mediante Android Keystore; captura MediaProjection en servicio de primer plano y conexión RTMPS al ingest de Twitch.
- Pruebas unitarias de orden de capas, parser IRC y persistencia/migración Room.
- CI configurado para lint, pruebas unitarias, prueba instrumentada en emulador, APK debug, candidatos release sin firma y revisión de dependencias en pull requests.

## Pendiente de implementar o demostrar

- Reproducción del chat en el overlay con personalización de colores por usuario y edición de escena sin detener la emisión.
- Reconexión RTMP automática; el servicio informa y detiene la sesión cuando el encoder pierde conexión.
- Selección de una app como fuente en lugar de la pantalla completa (depende del selector de Android y de la API del dispositivo).
- Captura excluida de UI privada y botón flotante: no implementados; MediaProjection puede incluir ventanas y BOBBY no expone controles superpuestos.
- Moderación, fijar mensajes, seguidores y EventSub, que requieren scopes/endpoints adicionales.
- Verificar autorización OAuth, audio interno (la app origen puede impedir su captura), estabilidad térmica/batería, orientación, recursos, y stream prolongado en teléfonos.
- Pruebas prolongadas, rendimiento térmico/batería y pruebas en dispositivos físicos.
- Firmado de APK para distribución.

## Validación de esta sesión

La edición actual todavía no ha pasado compilación/lint/pruebas. Este entorno no tiene Gradle ni Android SDK; la validación debe completarse en GitHub Actions. No se afirma que la emisión funcione hasta probar un APK en un teléfono y una cuenta/canal de prueba de Twitch.

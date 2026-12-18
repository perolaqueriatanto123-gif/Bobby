# Estado de BOBBY

## Implementado en esta entrega

- Aplicación Android nativa Kotlin/Compose con tema oscuro.
- Persistencia local Room de escenas y capas; crear, renombrar y eliminar escenas.
- Añadir capas de texto y seleccionar PNG/JPEG/WebP mediante el selector del sistema.
- Persistir acceso URI seleccionado y mostrar vista previa local de imagen reducida.
- Seleccionar capa, cambiar posición mediante controles, tamaño proporcional, opacidad y orden; ocultar, bloquear, duplicar y eliminar.
- Pruebas unitarias de orden de capas y prueba instrumentada de persistencia Room tras reabrir la base de datos.
- CI configurado para lint, pruebas unitarias, prueba instrumentada en emulador, APK debug, candidatos release sin firma y revisión de dependencias en pull requests.

## Pendiente; no simulado

- OAuth de Twitch, Helix, EventSub/chat, envío de mensajes, moderación y datos de seguidores.
- Captura de pantalla/aplicación con MediaProjection y servicio en primer plano.
- Fuentes de cámara, micrófono y audio interno.
- Compositor final en tiempo real, codificación H.264/AAC y transporte RTMP a Twitch.
- Cambios de escena durante emisión, reconexión y recuperación.
- Control flotante privado y pruebas que demuestren que no aparece en la captura.
- Pruebas prolongadas, rendimiento térmico/batería y pruebas en dispositivos físicos.
- Firmado de APK para distribución.

## Validación de esta sesión

Se validó el XML del manifiesto, el parseo YAML de los workflows y los espacios en blanco. La compilación, lint y pruebas no se ejecutaron localmente porque no hay Gradle ni Android SDK en este entorno. No se generó ni se probó ningún APK.

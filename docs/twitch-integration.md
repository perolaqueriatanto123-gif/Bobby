# Integración con Twitch: estado y requisitos

La integración no está implementada en esta entrega: no se solicita autenticación, no hay conexión a Helix/EventSub/IRC y no se lee ni transmite una clave de emisión. La pantalla Ajustes lo indica explícitamente.

## Diseño previsto

- Registrar una aplicación en el [portal de desarrolladores de Twitch](https://dev.twitch.tv/console/apps).
- Implementar un flujo OAuth público apropiado para Android, validar y renovar tokens; no incluir un `client_secret` en el APK ni pedir la contraseña del usuario.
- Pedir scopes solo al activar la capacidad correspondiente. Evaluar Helix para datos del canal y estado del directo; EventSub sobre WebSocket para eventos/chat y `Send Chat Message` para responder.
- Determinar mediante documentación oficial los scopes y roles exactos requeridos para leer chat, escribir, moderar y consultar datos de seguidores antes de exponer esas acciones.
- Mantener OAuth/chat separados del transporte audiovisual. La emisión RTMP requiere credenciales de transmisión protegidas; nunca registrarlas, subirlas al repositorio ni presentarlas como una API Helix.
- Implementar estados visibles de autenticación, expiración, reconexión y error. El chat privado no se agregará al lienzo salvo que el usuario cree explícitamente una capa de chat.

## Antes de habilitar una función

La red de este entorno no permitió consultar la documentación oficial. Por tanto, los scopes, la variante OAuth para cliente nativo, límites y parámetros RTMP no están fijados aquí. Hay que verificarlos en la documentación vigente enlazada en [`technical-investigation.md`](technical-investigation.md) y probar contra una cuenta/canal de prueba. No se debe declarar compatibilidad con Twitch hasta completar esas comprobaciones.

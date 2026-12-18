# Instalación y desarrollo

## Requisitos

- Android Studio con JDK 17.
- Android SDK Platform 35 y Build Tools 35.0.0.
- Gradle 8.9 instalado localmente.
- Android 8.0 (API 26) o posterior para instalar la app.

## Compilar e instalar

Desde la raíz del repositorio:

```sh
gradle :app:testDebugUnitTest :app:assembleDebug
```

El APK de depuración se genera en `app/build/outputs/apk/debug/app-debug.apk`. Con un teléfono conectado y depuración USB autorizada:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

También se puede descargar el artefacto `bobby-debug-*` desde una ejecución exitosa de **Actions → Android CI**. Un APK debug está firmado para pruebas, pero no es una versión de distribución.

## Primer inicio

1. En Twitch Developer Console, registra una aplicación pública y copia su Client ID. No se necesita un dominio ni un Client Secret para el flujo Device Code que usa BOBBY.
2. En la app, abre Ajustes, guarda el Client ID y completa la autorización en Twitch.
3. En Twitch Creator Dashboard, copia la clave de emisión y guárdala en Ajustes de BOBBY. Se guarda cifrada en el dispositivo.
4. Crea o elige una escena y pulsa **Iniciar transmisión**. Concede el micrófono, la cámara si la escena incluye una, y revisa el diálogo de captura de Android.
5. Para finalizar, pulsa **Finalizar transmisión** en BOBBY o en la notificación persistente.

La autorización, el chat y la emisión necesitan conexión de red. La UI privada flotante no existe; no se garantiza que BOBBY u otras ventanas queden excluidas de MediaProjection. No pruebes con información personal ni transmitas hasta verificar la fuente elegida en el diálogo de Android.

La compilación local no está disponible en este entorno porque no hay Gradle ni Android SDK instalados. La ejecución actual de GitHub Actions debe confirmar la compilación; una compilación correcta no sustituye la prueba con teléfono y canal Twitch de prueba.

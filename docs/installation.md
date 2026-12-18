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

También se puede descargar el artefacto `bobby-debug-*` desde una ejecución exitosa de **Actions → Android CI**. El artefacto release generado para tags `v*` no está firmado y no es apto para distribuir.

Esta primera entrega no se pudo compilar en el entorno de desarrollo porque no había Android SDK, Gradle ni dispositivo disponibles. La compilación queda delegada al workflow y debe confirmarse al ejecutarlo.

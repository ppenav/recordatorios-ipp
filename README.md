# Recordatorios

Aplicación Android de recordatorios hecha con Kotlin, Jetpack Compose y Material 3.

La versión 4 agrega cuentas de usuario con Firebase Authentication y sincroniza los recordatorios de cada cuenta con Cloud Firestore. Room sigue siendo la fuente local: todo cambio se guarda primero en el teléfono y se envía a Firestore cuando hay red.

## Requisitos

- Android Studio con el SDK 36 instalado.
- JDK 17 o superior (el que trae Android Studio sirve).
- Un emulador o un teléfono con Android 7.0 (API 24) o superior.
- Un proyecto de Firebase con Authentication (correo y contraseña) y Cloud Firestore.

## Configuración de Firebase

1. Registrar en el proyecto de Firebase las dos apps Android: `cl.ipp.recordatorios` y `cl.ipp.recordatorios.dev`.
2. Descargar `google-services.json` y dejarlo en `app/`.
3. Publicar en Firestore las reglas de `firebase/firestore.rules`.

`google-services.json` está en `.gitignore`.

## Variantes

| Variante | Paquete | Uso |
|---|---|---|
| `devDebug` | `cl.ipp.recordatorios.dev` | Desarrollo. Muestra en Ajustes la prueba de acceso a otra cuenta. |
| `prodRelease` | `cl.ipp.recordatorios` | Versión candidata para testers. Firmada, con R8 y recursos reducidos. |

Las dos variantes se pueden instalar juntas en el mismo teléfono.

## Firma de la versión release

La llave no está en el repositorio. Para firmar:

1. Copiar `keystore.properties.example` a `keystore.properties`.
2. Completar la ruta del archivo `.jks`, el alias y las contraseñas.

`keystore.properties` y los archivos `.jks` están en `.gitignore`. Sin ese archivo, la release se firma con la llave de debug.

## Compilar

```
./gradlew testDevDebugUnitTest
./gradlew connectedDevDebugAndroidTest
./gradlew assembleProdRelease
./gradlew bundleProdRelease
```

Los artefactos quedan en:

- `app/build/outputs/apk/prod/release/app-prod-release.apk`
- `app/build/outputs/bundle/prodRelease/app-prod-release.aab`

## Datos en Firestore

```
users/{uid}/reminders/{reminderId}
```

El id del recordatorio es el mismo en Room y en Firestore. Un reintento escribe el mismo documento y no crea copias.

## Probar sin conexión

1. Con la app abierta, activar el modo avión.
2. Crear o editar un recordatorio: queda "Pendiente de sincronizar".
3. Desactivar el modo avión: la app sincroniza sola y el recordatorio pasa a "Sincronizado".

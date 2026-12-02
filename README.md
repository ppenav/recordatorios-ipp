# Recordatorios

App de recordatorios para Android hecha en Kotlin con Jetpack Compose. Ramo Programación Móvil, IPP.

Versión 4: cuentas con Firebase Authentication y recordatorios guardados en Firestore por usuario. Room sigue guardando todo en el teléfono, así que funciona sin internet y sincroniza cuando vuelve la red.

## Para compilar

1. Abrir el proyecto en Android Studio (SDK 36).
2. Poner el `google-services.json` del proyecto de Firebase en `app/`.
3. Publicar en Firestore las reglas de `firebase/firestore.rules`.

```
./gradlew testDevDebugUnitTest
./gradlew assembleProdRelease
./gradlew bundleProdRelease
```

## Versiones

- `devDebug`: para desarrollo. Se instala como "Recordatorios Dev".
- `prodRelease`: versión final, firmada.

## Firma

La llave no está en el repo. Para firmar hay que copiar `keystore.properties.example` a `keystore.properties` y completar la ruta del `.jks` y las claves.

## Datos en Firestore

Cada recordatorio queda en `users/{uid}/reminders/{id}`, con el mismo id que en Room.

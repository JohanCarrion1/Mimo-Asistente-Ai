# Estabilidad de Mimo

La app conserva React/TypeScript para la web y Kotlin/Compose para Android.

## Validación

Con Node.js 24:

```sh
npm ci
npm test
npm run typecheck
npm run build
```

Con JDK 17, Gradle 8.9 y Android SDK 35:

```sh
cd android
gradle assembleDebug testDebugUnitTest -PallowEphemeralDebugSigning=true
```

GitHub Actions ejecuta estas comprobaciones en pull requests a `main`. Los APK instalables se publican únicamente con una clave permanente configurada, como artefactos `Mimo-VERSION`. Ver `UPDATES.md`; una compilación de validación sin esa clave no publica un APK.

## Firebase en los APK de GitHub Actions

Configurar el secreto de Actions `FIREBASE_API_KEY` y las variables de Actions
`FIREBASE_APP_ID`, `FIREBASE_PROJECT_ID`, `FIREBASE_STORAGE_BUCKET`,
`FIREBASE_MESSAGING_SENDER_ID` y `GOOGLE_WEB_CLIENT_ID` con los valores del
proyecto Firebase. Se escriben en `android/local.properties` al compilar.
Sin estos valores sigue disponible el modo invitado; Google/correo requieren
Firebase. Registrar también la firma SHA del APK y habilitar los proveedores
correspondientes en Firebase (ver `FIREBASE_SETUP.md`).

Las claves personales de IA se introducen en la app y se guardan por proveedor.
La clave compartida de versiones anteriores se migra al proveedor seleccionado.
No se incorpora una clave personal de IA a los artefactos de Actions.

## Comprobaciones manuales

- Enviar una consulta Android y abrir otra conversación antes de recibir la respuesta: la respuesta pertenece al chat original.
- Pulsar enviar varias veces: solo se inicia una consulta mientras existe otra pendiente.
- Crear dos conversaciones web, alternarlas y recargar: los mensajes y títulos se conservan.
- Cerrar sesión web durante una consulta: se cancela la petición y desaparecen los mensajes de la sesión.
- Entrar con otra cuenta: su historial web se guarda por UID de Firebase. El invitado tiene su propio historial local.
- Alternar Gemini, Mistral y OpenRouter: cada proveedor recupera su propia clave.

El historial web se guarda únicamente en este navegador. El historial Android
continúa siendo local al dispositivo y compartido por la instalación; esta
revisión no implementa sincronización ni separación de cuentas en Room.

# Actualizar Mimo sin desinstalar

La actualización mantiene el paquete `com.kai.app` y la identidad de firma
del [APK original de Mimo](https://github.com/JohanCarrion1/mimo/actions/runs/42410928172/artifacts/13589860966).
Ese APK tiene `versionCode` 1 y este certificado público SHA-256:

```text
6AC1D20FFC3DFF31D58C409165060D740F621098DC4407ADFA8AB514F45FC5EE
```

La compilación actual publica únicamente APK con ese paquete, ese certificado
y un código de versión mayor. Si la aplicación se instaló desde otro APK,
hay que comparar primero su certificado con esta huella. El certificado
público sirve para comparar firmas. Firmar el APK nuevo requiere el keystore
original con su clave privada.

## Recuperar y configurar la firma

La compilación original de GitHub Actions informó que la ruta configurada
para guardar el keystore no existía y que no guardó ninguna caché. El artefacto
conservado contiene el APK. Si se conserva el keystore original en una copia
privada, el propietario debe configurarlo en **Settings → Secrets and
variables → Actions → Secrets**:

- `ANDROID_KEYSTORE_BASE64` con el contenido del keystore codificado en Base64.
- `ANDROID_KEYSTORE_PASSWORD` con la contraseña del almacén.
- `ANDROID_KEY_ALIAS` con el alias de la clave privada original.
- `ANDROID_KEY_PASSWORD` con la contraseña de esa clave.

Para comprobar un candidato, `keytool -list -v -keystore /ruta/al/keystore -alias ALIAS`
solicita la contraseña de forma interactiva y muestra la huella del certificado.
Mantén el keystore y las contraseñas en una copia privada fuera de Actions.

Cuando los secretos estén configurados, el workflow **Build APK** comprueba
la huella, firma y publica `Mimo-VERSION.apk` junto con `version.json` en el
artefacto ZIP `Mimo-VERSION`. En Android, abre el APK extraído para actualizar
la instalación conservando sus datos. Si la configuración falta o la
huella no coincide, el workflow no publica un APK.

## Versionado y validación local

El workflow incrementa el código de versión a partir de
`android/version.properties` y `GITHUB_RUN_NUMBER`. Las compilaciones de
validación también consumen números. Reintentar una misma ejecución conserva
el número asignado.

Para una verificación local, `gradle assembleDebug -PallowEphemeralDebugSigning=true`
genera un APK con firma temporal. Para firmar una actualización real, usa
`MIMO_SIGNING_STORE_FILE`, `MIMO_SIGNING_STORE_PASSWORD`,
`MIMO_SIGNING_KEY_ALIAS` y `MIMO_SIGNING_KEY_PASSWORD` con la clave original,
y comprueba la firma y la versión antes de distribuir.

# Instalar y actualizar Mimo 1.2

Mimo 1.2.0 inicia una serie con una nueva firma. El paquete es `com.kai.app` y
el código inicial es `1200000`. Si tienes el antiguo `Mimo-debug.apk` instalado,
guarda los datos que quieras conservar antes de desinstalarlo. Android borra los
datos locales de esa instalación al desinstalarla. Después, instala Mimo 1.2.0.

Las versiones siguientes actualizan esa instalación directamente cuando
conservan el paquete, usan este certificado y tienen un código de versión
superior al instalado.

```text
72E7ED96FDED54610AFCEA92DE3608AB3E2911840E6F23B90B921857755CDF82
```

## Conservar la clave de la serie 1.2

Guarda una copia protegida del keystore y su contraseña. La clave privada se
necesita para todas las actualizaciones futuras. El certificado público o un
APK firmado sirven para comprobar la firma.

En **Settings → Secrets and variables → Actions → Secrets** del repositorio,
configura estos valores con la clave de Mimo 1.2:

- `ANDROID_KEYSTORE_BASE64` con el contenido del keystore codificado en Base64.
- `ANDROID_KEYSTORE_PASSWORD` con la contraseña del almacén.
- `ANDROID_KEY_ALIAS` con el alias `mimo`.
- `ANDROID_KEY_PASSWORD` con la misma contraseña del almacén PKCS#12.

El workflow **Build APK** verifica el certificado, el paquete y la versión
antes de publicar el artefacto ZIP `Mimo-VERSION`. Extrae el APK y ábrelo
para actualizar Mimo. La compilación de validación sin secretos genera una
firma temporal y deja el resultado fuera de los artefactos descargables.

## Versionado y firma local

El código de versión de GitHub Actions aumenta a partir de
`android/version.properties` y `GITHUB_RUN_NUMBER`. Reintentar una ejecución
conserva su versión. Los artefactos salidos de Actions que sigan a Mimo 1.2.0
usan un código mayor que `1200000`.

Para firmar localmente, usa `MIMO_SIGNING_STORE_FILE`,
`MIMO_SIGNING_STORE_PASSWORD`, `MIMO_SIGNING_KEY_ALIAS` y
`MIMO_SIGNING_KEY_PASSWORD` con el keystore de esta serie. Verifica el APK
antes de distribuirlo. Para pruebas locales sin distribuir, puedes usar
`gradle assembleDebug -PallowEphemeralDebugSigning=true`.

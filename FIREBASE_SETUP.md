# Firebase Authentication en Mimo

Activa **Correo electrónico/contraseña** y **Google** en Firebase Console, en
**Authentication → Sign-in method**. En el primer acceso por correo, el usuario
puede elegir **Crear una cuenta**. En accesos posteriores usa **Iniciar sesión**.

## Web

Registra una app web en **Configuración del proyecto → Tus apps**. Copia la
configuración del cliente a `.env.local`:

```dotenv
VITE_FIREBASE_API_KEY=
VITE_FIREBASE_AUTH_DOMAIN=
VITE_FIREBASE_PROJECT_ID=
VITE_FIREBASE_STORAGE_BUCKET=
VITE_FIREBASE_MESSAGING_SENDER_ID=
VITE_FIREBASE_APP_ID=
```

Agrega el dominio donde se sirve Mimo en **Authentication → Settings →
Authorized domains**. Para desarrollo local, agrega también `localhost` si hace
falta. Google se abre en una ventana emergente.

## Android

Registra el paquete `com.kai.app`. Para Google, registra los SHA-1 y SHA-256 del
certificado que firma el APK que vas a distribuir. Puedes consultar los de una
compilación local con `gradle signingReport` desde `android/`.

Agrega los valores de la app Android a `android/local.properties`:

```properties
FIREBASE_API_KEY=
FIREBASE_PROJECT_ID=
FIREBASE_STORAGE_BUCKET=
FIREBASE_MESSAGING_SENDER_ID=
FIREBASE_APP_ID=
GOOGLE_WEB_CLIENT_ID=
```

`FIREBASE_APP_ID` es el identificador de la app **Android** en Firebase.
`GOOGLE_WEB_CLIENT_ID` es el ID de cliente OAuth 2.0 de tipo **Web** del mismo
proyecto, requerido para el acceso con Google en Android.

## GitHub Actions

Configura los mismos nombres en **Settings → Secrets and variables →
Actions → Variables**. Puedes usar proyectos Firebase distintos para web y
Android. Las claves `FIREBASE_API_KEY` y `VITE_FIREBASE_API_KEY` también se
pueden guardar como secretos con esos mismos nombres. Usa la configuración
del cliente de Firebase y deja las credenciales de cuentas de servicio fuera
de las compilaciones.

Si falta la configuración, el cliente muestra que Firebase está pendiente y el
chat queda detrás del inicio de sesión. La clave del proveedor de IA es
independiente de Firebase y se usa para obtener respuestas del chat.

# Configuración de Firebase Auth para Kai

## Pasos para configurar la autenticación

### 1. Crear proyecto en Firebase Console

1. Ve a [Firebase Console](https://console.firebase.google.com/)
2. Haz clic en "Agregar proyecto"
3. Sigue los pasos para crear un nuevo proyecto

### 2. Configurar Authentication

1. En el panel de Firebase, ve a **Authentication** > **Sign-in method**
2. Habilita los siguientes proveedores:
   - **Google** (ya viene habilitado por defecto)
   - **Facebook** (requiere configurar una app en Facebook Developers)
   - **Twitter** (requiere configurar una app en Twitter Developers)

### 3. Obtener credenciales de configuración

1. Ve a **Configuración del proyecto** (ícono de engranaje)
2. En la sección "Tus apps", haz clic en el ícono de web (</>)
3. Registra tu aplicación con un nombre (ej: "Kai Web")
4. Copia el objeto `firebaseConfig` que te proporciona

### 4. Actualizar el archivo `src/firebase.ts`

Reemplaza los valores de ejemplo con tus credenciales reales:

```typescript
const firebaseConfig = {
  apiKey: "AIzaSyXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXX",
  authDomain: "tu-proyecto.firebaseapp.com",
  projectId: "tu-proyecto",
  storageBucket: "tu-proyecto.appspot.com",
  messagingSenderId: "123456789",
  appId: "1:123456789:web:abcdef123456"
};
```

### 5. Configurar dominios autorizados

1. Ve a **Authentication** > **Settings** > **Authorized domains**
2. Agrega tu dominio (ej: `localhost`, `tu-dominio.com`)

### 6. Configurar proveedores OAuth (opcional)

#### Facebook:
1. Ve a [Facebook Developers](https://developers.facebook.com/)
2. Crea una nueva app o usa una existente
3. Agrega el producto "Facebook Login"
4. En **Settings** > **Basic**, copia tu App ID y App Secret
5. En **Facebook Login** > **Settings**, agrega en "Valid OAuth Redirect URIs":
   ```
   https://tu-proyecto.firebaseapp.com/__/auth/handler
   ```
6. En Firebase Console, pega el App ID y App Secret en la configuración de Facebook

#### Twitter/X:
1. Ve a [Twitter Developers](https://developer.twitter.com/)
2. Crea un nuevo proyecto y app
3. En **User authentication settings**, configura:
   - Callback URI: `https://tu-proyecto.firebaseapp.com/__/auth/handler`
   - Website URL: tu sitio web
4. Copia la API Key y API Key Secret
5. En Firebase Console, pega estas credenciales en la configuración de Twitter

## Probar la autenticación

1. Ejecuta el proyecto: `npm run dev`
2. Navega a la pantalla de Login
3. Haz clic en "Continuar con Google" (el más fácil de probar)
4. Debería abrirse una ventana popup de Google para iniciar sesión
5. Después de autenticarte, serás redirigido a la pantalla de bienvenida

## Manejo de errores

El código incluye manejo de errores para:
- Usuario cierra la ventana popup
- Credenciales inválidas
- Problemas de red
- Proveedores no configurados

Los errores se muestran en la interfaz con un mensaje descriptivo.

## Notas importantes

- **Seguridad**: Nunca subas tus credenciales de Firebase a un repositorio público
- **Variables de entorno**: Para producción, considera usar variables de entorno (`.env`)
- **Reglas de seguridad**: Configura las reglas de Firestore/Database según tus necesidades
- **Pruebas locales**: Asegúrate de que `localhost` esté en los dominios autorizados

## Recursos adicionales

- [Documentación de Firebase Authentication](https://firebase.google.com/docs/auth)
- [Firebase Console](https://console.firebase.google.com/)
- [Guía de inicio rápido de Firebase](https://firebase.google.com/docs/web/setup)

## Estado actual (nov 2026)

- El archivo `.env` ya no está en el repositorio (y quedó ignorado en `.gitignore`).
  Para desarrollo local con Firebase, crea tu propio `.env` con las variables
  `VITE_FIREBASE_*`.
- **Sin Firebase configurado la app sigue funcionando**: el login con
  `prueba@kai.app` entra directo (sin contraseña) y la API key de Gemini se
  pega en el login (se guarda en `localStorage`, clave `kai_api_key`).

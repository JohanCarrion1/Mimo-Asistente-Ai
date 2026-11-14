# Actualizaciones de Mimo sin desinstalar

Android solo conserva la instalación y sus datos si el APK nuevo mantiene:

1. El identificador `com.kai.app`.
2. La misma identidad de firma que la app instalada.
3. Un `versionCode` igual o mayor (las compilaciones nuevas de este proyecto lo incrementan).

Cambiar el nombre de versión por sí solo no resuelve un conflicto de firma.
No hay una opción de instalación que permita ignorarlo.

## Lo ocurrido con los APK anteriores

Las compilaciones 42410928172 y 43632994166 informaron que el archivo de clave
no existía en la ruta configurada para la caché y que no se guardó esa caché.
Los artefactos conservados contienen APK, no la clave privada que los firmó.
Un APK permite consultar el certificado público; no recuperar su clave privada.
Por eso no se puede garantizar una actualización de esas instalaciones sin
recuperar una copia de su keystore original. No desinstalar si se quieren
conservar los datos mientras se intenta recuperar esa clave.

## Configurar la identidad permanente

Usar **la clave original**, si se conserva. No generar otra para intentar
actualizar una instalación existente. En Settings → Secrets and variables →
Actions del repositorio, añadir estos secretos:

- `ANDROID_KEYSTORE_BASE64`: contenido del keystore codificado en Base64.
- `ANDROID_KEYSTORE_PASSWORD`: contraseña del almacén.
- `ANDROID_KEY_ALIAS`: alias de la clave privada original.
- `ANDROID_KEY_PASSWORD`: contraseña de esa clave.

Añadir también la variable `ANDROID_SIGNING_CERT_SHA256` con la huella SHA-256
del certificado original (se admiten separadores `:`). Se puede consultar con
`keytool -list -v -keystore /ruta/al/original.keystore -alias ALIAS`, que pide
la contraseña de forma interactiva. Comparar esa huella con el certificado de
la app instalada o con el APK que se utilizó para instalarla.

Mantener una copia privada del keystore y sus contraseñas fuera de Actions.
La caché de Actions no es una copia de seguridad de claves. No subir claves
al repositorio, a los artefactos ni a comentarios.

Si se pierde la clave original, una clave nueva solo inicia otra identidad;
no permite actualizar la app anterior conservando la instalación. La creación
de esa nueva identidad debe ser una decisión explícita al iniciar una serie
nueva de instalaciones.

## Qué verifica el workflow

- Sin configuración permanente, compila con una clave temporal **solo para
  pruebas** y no publica ningún APK instalable.
- Una configuración parcial o una huella incorrecta detienen la compilación.
- Con la configuración completa, utiliza siempre esa clave desde Secrets.
- Antes de publicar, verifica la firma del APK, `com.kai.app`, `versionName`
  y `versionCode`.
- El artefacto `Mimo-VERSION` contiene `Mimo-VERSION.apk` y `version.json`.
  GitHub entrega el artefacto dentro de un ZIP: extraer el APK y abrirlo para
  actualizar. Un ZIP no es un APK.

## Versiones crecientes

La fuente de configuración es `android/version.properties`. La serie comienza
en `1.1.0`. El workflow `Build APK` usa su contador `GITHUB_RUN_NUMBER`:

| Ejecución | Versión visible | Código Android |
| --- | --- | --- |
| 6 | 1.1.0 | 1100006 |
| 7 | 1.1.1 | 1100007 |
| 8 | 1.1.2 | 1100008 |

Las ejecuciones de validación también consumen números; por eso puede haber
saltos entre versiones distribuidas. Reintentar la misma ejecución conserva
la versión y el código. Una actualización con el mismo código y firma está
permitida por Android. No se debe reiniciar el contador ni reutilizar códigos
menores que los ya instalados. Para cambiar de serie se actualiza la versión
base, la secuencia inicial y un código base mayor que todos los distribuidos.

La pantalla «Acerca de Mimo» muestra la versión real del paquete instalado.
No se ha añadido un sistema de descarga/instalación automática dentro de la app.

## Desarrollo local

`gradle assembleDebug` requiere las variables `MIMO_SIGNING_STORE_FILE`,
`MIMO_SIGNING_STORE_PASSWORD`, `MIMO_SIGNING_KEY_ALIAS` y
`MIMO_SIGNING_KEY_PASSWORD`. Para compilar exclusivamente para pruebas aisladas,
se puede usar `gradle assembleDebug -PallowEphemeralDebugSigning=true`;
no distribuir ese APK como actualización.

Las propiedades `-PmimoVersionName=1.1.2` y `-PmimoVersionCode=1100005` permiten
seleccionar una versión explícita en compilaciones locales. Deben mantenerse
la misma identidad y un código que no retroceda.

## Descargar y probar las mejoras ahora

El workflow **Descargar Mimo Pruebas** publica el artefacto
`Mimo-Pruebas-VERSION` en Actions. Extraer el ZIP y abrir su APK.
Usa el paquete `com.kai.app.preview` y aparece como **Mimo Pruebas**:
se instala junto a la app anterior sin desinstalarla ni borrar sus datos.
No importa automáticamente el historial de la instalación anterior.

Esta serie usa una identidad de desarrollo creada exclusivamente en la primera
 ejecución del workflow y conservada en una ruta explícita de la caché de
Actions, junto con su huella. Se guarda antes de compilar. Si desaparece,
las ejecuciones siguientes fallan y no generan una firma distinta. La caché
puede caducar; no equivale a una clave de producción permanente. Antes de
cambiar de rama, workflow o perder esa caché, migrar esa identidad a Secrets.
Su ámbito es la rama que genera el APK; otra rama no debe recrear la identidad.
La clave de desarrollo no se publica dentro del artefacto descargable.

El acceso actual de la integración no permite administrar Secrets (HTTP 403).
El workflow principal de producción sigue requiriendo la clave permanente
configurada por el propietario según las instrucciones anteriores.

## Corrección de inicio en 1.1.2

El nombre visible vuelve a ser **Mimo**. El APK conserva el paquete
`com.kai.app.preview` y la firma de las versiones descargadas 1.1.0/1.1.1;
actualiza esa misma instalación, antes llamada Mimo Pruebas, sin crear otra
ni borrar sus preferencias. El artefacto se llama `Mimo-VERSION`.

La sesión de invitado se guarda explícitamente y se restaura al abrir la app,
aunque Firebase no esté configurado. La navegación arranca en el chat cuando
el inicio ya fue completado. Cerrar la actividad no cierra la sesión. El botón
«Cerrar sesión» sí elimina la sesión local. Las claves de IA y la conversación
activa se conservan al cerrar y reabrir normalmente.

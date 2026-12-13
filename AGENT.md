# Configuración y agente de pantalla de Mimo

Al abrir Mimo, elige un proveedor e ingresa su clave API. Mimo prueba la
conexión antes de abrir el chat. Puedes cambiar el proveedor, el modelo o el
endpoint desde Ajustes. No se necesita una cuenta de Mimo ni Firebase.

Gemini, OpenAI, NVIDIA, Anthropic, Mistral y OpenRouter están disponibles como
opciones. En «Otra API», introduce el modelo y el endpoint HTTPS y selecciona
uno de los formatos compatibles: Chat Completions, GenerateContent o Messages.
El acceso al modelo depende del proveedor. En la web, el endpoint también
debe aceptar solicitudes desde el navegador.

Para el control de otras apps, habilitar «Usar agente de pantalla» y después
el servicio Mimo en Ajustes de accesibilidad de Android. Algunas versiones de
Android requieren autorizar ajustes restringidos para aplicaciones instaladas
por APK; Mimo no elude esa protección.

En Android puedes pedir «Explora Fotos» para recorrer pantallas en modo de
solo lectura, o «Manda a Ana por WhatsApp: llego a las 6» para buscar la
conversación y preparar el mensaje. Cuando hay que enviarlo, Mimo muestra
el paso y pide confirmación. Mimo excluye juegos reconocidos por Android.
El agente puede operar las pantallas que exponen controles de accesibilidad.

Con el agente habilitado, escribir o dictar la petición en lenguaje natural
en Mimo o su burbuja. No hay frases de usuario predefinidas. El modelo recibe
la tarea, el historial, los elementos accesibles de la pantalla y las apps
instaladas para elegir un paso, observar su resultado y continuar. Esto usa
la API configurada y puede consumir saldo. Los campos identificados como
contraseña se omiten. La activación por voz local puede habilitarse explícitamente en Ajustes, según la sección siguiente. El botón de micrófono sigue disponible.

Cada interacción presenta un diálogo de aprobación con la tarea original y
el paso propuesto; «Detener tarea» lo cancela. Se comprueba que la pantalla
no haya cambiado antes de ejecutar. Hay límites de tiempo y pasos. Desactivar
el agente o el servicio también detiene su actuación. No puede operar sin
el permiso de accesibilidad. Pantallas protegidas, controles dibujados sin
nodos accesibles, CAPTCHAs y determinadas apps pueden requerir intervención
manual. No introduce contraseñas, códigos de autenticación ni datos de pago.

La función es una implementación inicial con aprobación por paso, no una
garantía de que el modelo logre cualquier tarea. Las pruebas automáticas
validan configuración, persistencia y rechazo de endpoints inseguros; el
control real necesita validación en un teléfono y una API válida. No se ha
probado contra servicios externos de pago ni contra apps de terceros reales.

## Compatibilidad ampliada

El agente resuelve etiquetas e iconos dentro de filas o tarjetas pulsables,
enfoca campos y comprueba que el texto se haya escrito, busca el contenedor
desplazable de un elemento y admite desplazamientos horizontales y pulsación
larga. Desde Android 11 puede usar la acción Buscar/Enviar/Hecho del teclado
cuando el campo la expone. Espera observaciones estables y permite que el modelo
espere cargas, corrige planes malformados con un número limitado de intentos y
se detiene tras fallos o falta de cambios repetidos. Para informar «terminado»
exige una evidencia literal de la observación actual y vuelve a leerla.

Las pruebas Robolectric ejercitan nodos accesibles de Android con etiquetas
anidadas, contenedores desplazables, escritura, lectura de resultado y nodos
protegidos/obsoletos. Estas pruebas no representan una medida de cobertura de
apps de terceros: no se afirma un porcentaje de apps compatibles ni un 100%
de éxito. La confirmación por paso se conserva.

## Activación por voz y panel temporal

La burbuja permanente queda apagada por defecto también al actualizar desde
versiones antiguas. Se puede habilitar manualmente como opción independiente.
Para invocar el panel con la voz, abrir Ajustes, conceder mostrar sobre otras
apps y activar «Activar al decir Mimo (voz local)». Se solicitan micrófono y,
desde Android 13, notificaciones. Funciona únicamente si Android 12 o posterior
y un motor de reconocimiento local están disponibles; no se sustituye por
un reconocedor de voz en la nube. Puede requerir descargar español desde los
ajustes del motor del teléfono. La pantalla de Ajustes informa del estado.

La escucha utiliza un servicio de micrófono en primer plano y una notificación
con «Detener». El audio se entrega al reconocedor local del sistema; Mimo no
guarda grabaciones para detectar la palabra. El texto de la petición después
de «Mimo» se envía al proveedor de IA al terminar el reconocimiento. La palabra
sola abre el panel y deja 12 segundos para dictar una petición. El panel se
cierra con X y se oculta tras un minuto de inactividad; no deja un icono
flotante salvo que el usuario haya habilitado esa otra opción.

Android y el motor pueden interrumpir la escucha; se detiene tras errores
repetidos, informa de indisponibilidad y se puede reactivar desde la app.
No es un detector de hotword integrado en el hardware ni se ha medido su
precisión en el teléfono del usuario. Durante el dictado manual o una tarea
se pausa para evitar dos reconocedores simultáneos.

### Alternativa de compatibilidad del motor del sistema

Si no hay reconocimiento local, la opción independiente «Permitir motor del
sistema si no hay voz local (puede usar Internet)» permite usar el reconocedor
instalado del teléfono. Está apagada por defecto. Ese proveedor puede procesar
audio por Internet, según sus condiciones; EXTRA_PREFER_OFFLINE es una
preferencia, no una garantía, en este modo. La notificación y el estado distinguen
voz local de motor del sistema. Con un motor local disponible se sigue usando
la API de reconocimiento local. Sin ninguno de los dos motores no se activa
la escucha. La opción de activación se llama ahora «Activar al decir Mimo».

## Confirmaciones y herramientas directas

Los permisos de Android no se vuelven a pedir para cada paso. Abrir apps,
navegar y desplazar no muestran diálogos de aprobación. Los clics y borradores
clasificados como rutinarios continúan automáticamente, salvo que la etiqueta
real del elemento indique una acción sensible o se esté modificando un permiso
del sistema. Las acciones sensibles, de clasificación desconocida o sobre
objetivos sin etiqueta conservan una confirmación breve con la app y el
contenido relevante. No aparecen nombres de paquetes, clases ni códigos de
operaciones en ese cuadro. Esta sección sustituye la política inicial de
aprobar todas las interacciones descrita anteriormente.

La IA puede elegir herramientas directas de hora y linterna sin navegar por
Ajustes ni necesitar accesibilidad. No son frases predeterminadas de usuario:
la interpretación sigue realizándola el modelo. La linterna utiliza la API de
cámara y espera la confirmación del estado; si falta el permiso real de cámara,
se informa en vez de repetir una confirmación interna de Mimo. La clave de IA
se configura y se corrige desde Ajustes, sin volver al inicio de sesión.

## Comprobar API y errores temporales

«Guardar» conserva la configuración; «Probar conexión» la guarda y realiza una
solicitud breve al modelo seleccionado. Solo indica conexión correcta si el
proveedor responde con texto utilizable. La prueba puede consumir cuota.

Los errores HTTP 502/503/504/529 se reintentan hasta dos veces, con espera y
respeto a Retry-After. Si el proveedor pide esperar más de diez segundos, se
informa sin insistir anticipadamente. Los fallos 401/403 y la cuota 429 no se
reintentan automáticamente. Un 503 se muestra como indisponibilidad temporal,
no como clave inválida; no permite concluir si una clave es válida o no.

Los modelos predeterminados retirados se sustituyen por gemini-flash-latest y
openrouter/free. El modelo explícito del usuario no se cambia automáticamente.
Los endpoints base /v1 se completan con la ruta de generación adecuada. Para
proveedores compatibles personalizados se requiere modelo y endpoint.

## Linterna sin dependencia del proveedor

Las peticiones claras e inmediatas de encender/apagar la linterna se enrutan
localmente antes de consultar la IA, sin exigir una frase exacta, clave de API
ni accesibilidad. Se siguen necesitando una cámara con flash y los permisos de
Android para usarla. El control espera el aviso de estado de CameraManager
antes de afirmar que la linterna cambió.

El reconocedor local es deliberadamente acotado: frases negativas, explicativas,
citadas, condicionales o con varias acciones no ejecutan el atajo local y
continúan por la IA. Esto no es comprensión general sin conexión. Los errores
técnicos antiguos de proveedores se presentan con un mensaje legible en el
chat, sin modificar el historial guardado.

## Selección visible y protección del proveedor

El selector oculto se sustituye por botones visibles de proveedor, incluido
NVIDIA. Se muestra el proveedor activo, el modelo y el host/ruta de destino,
sin mostrar la clave. Si un prefijo conocido corresponde a otro proveedor,
Mimo bloquea la solicitud antes de hacer red y ofrece cambiar al proveedor
sugerido con esa clave. La detección del prefijo no valida la clave y no se
prueban claves automáticamente en varios servicios.

«Otra API» permite seleccionar un formato compatible con OpenAI Chat
Completions, Gemini GenerateContent o Anthropic Messages. Esto no implica
compatibilidad automática con protocolos arbitrarios, OAuth propietario ni
APIs que no usen alguno de esos formatos. Los endpoints personalizados se
configuran expresamente. Los perfiles de modelo/endpoint/clave permanecen
separados por proveedor.

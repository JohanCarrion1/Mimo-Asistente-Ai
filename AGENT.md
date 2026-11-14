# Configuración y agente de pantalla de Mimo

En Ajustes, seleccionar proveedor, introducir su API key y guardar. Se pueden
especificar modelo y endpoint HTTPS. Anthropic usa Messages, Gemini usa
GenerateContent y OpenRouter/NVIDIA/OpenAI/Mistral/personalizado usan Chat
Completions compatible con OpenAI. Esto no garantiza soporte para protocolos
arbitrarios. Los modelos predeterminados pueden requerir acceso en la cuenta;
si no están disponibles, introducir un modelo autorizado por el proveedor.

Para el control de otras apps, habilitar «Usar agente de pantalla» y después
el servicio Mimo en Ajustes de accesibilidad de Android. Algunas versiones de
Android requieren autorizar ajustes restringidos para aplicaciones instaladas
por APK; Mimo no elude esa protección.

Con el agente habilitado, escribir o dictar la petición en lenguaje natural
en Mimo o su burbuja. No hay frases de usuario predefinidas. El modelo recibe
la tarea, el historial, los elementos accesibles de la pantalla y las apps
instaladas para elegir un paso, observar su resultado y continuar. Esto usa
la API configurada y puede consumir saldo. Los campos identificados como
contraseña se omiten. No se utiliza escucha permanente ni palabra de activación
en segundo plano: se inicia el micrófono con el botón existente.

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

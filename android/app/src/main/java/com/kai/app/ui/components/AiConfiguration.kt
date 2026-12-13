package com.kai.app.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.kai.app.data.ai.*
import com.kai.app.data.prefs.KaiPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiConfiguration(prefs: KaiPreferences, onConfigured: (() -> Unit)? = null) {
    val initial = remember { prefs.aiProfile() }
    var provider by remember { mutableStateOf(initial.provider) }
    var key by remember { mutableStateOf(initial.key) }
    var model by remember { mutableStateOf(initial.model) }
    var endpoint by remember { mutableStateOf(initial.endpoint) }
    var protocol by remember { mutableStateOf(initial.protocol) }
    var notice by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val service = remember(prefs) { GeminiService(prefs) }
    val info = GeminiService.PROVIDERS.getValue(provider)
    val detected = AiProviderRouting.detect(key)

    fun select(id: String, carryKey: Boolean = false) {
        if (id == provider) return
        val saved = prefs.aiProfile(id)
        provider = id
        if (!carryKey) key = saved.key
        model = saved.model
        endpoint = saved.endpoint
        protocol = saved.protocol
        notice = ""
    }

    fun connect() {
        if (busy) return
        val apiKey = AiEndpoint.key(key)
        if (apiKey.isBlank()) {
            notice = "Ingresa tu clave API para ${info.label}."
            return
        }
        val candidate = AiProfile(provider, apiKey, model.trim(), endpoint.trim(), protocol)
        busy = true
        notice = "Comprobando la conexión con ${info.label}…"
        scope.launch {
            try {
                service.verify(candidate)
                prefs.saveVerifiedAiProfile(candidate)
                notice = "Conexión correcta con ${info.label}."
                onConfigured?.invoke()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notice = AiErrors.describe(e)
            } finally {
                busy = false
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Selecciona el proveedor de tu clave", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            GeminiService.PROVIDERS.forEach { (id, option) ->
                FilterChip(selected = provider == id, enabled = !busy, onClick = { select(id) },
                    label = { Text(if (id == "gemini") "Gemini" else option.label) })
            }
        }
        Text("Proveedor seleccionado: ${info.label}", fontWeight = FontWeight.SemiBold)
        OutlinedTextField(key, { key = it; notice = "" }, enabled = !busy, label = { Text("Clave API") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
        if (detected != null && provider != "custom" && detected != provider) {
            val suggested = GeminiService.PROVIDERS.getValue(detected).label
            Text("Esta clave parece ser de $suggested, no de ${info.label}. No se enviará al proveedor seleccionado.", color = MaterialTheme.colorScheme.error)
            OutlinedButton(enabled = !busy, onClick = { select(detected, carryKey = true) }) { Text("Usar $suggested con esta clave") }
        }
        if (provider == "custom") {
            Text("Formato de la API")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("openai" to "Compatible con OpenAI", "gemini" to "Gemini", "anthropic" to "Anthropic").forEach { (id, label) ->
                    FilterChip(selected = protocol == id, enabled = !busy, onClick = { protocol = id; notice = "" }, label = { Text(label) })
                }
            }
        }
        OutlinedTextField(model, { model = it; notice = "" }, enabled = !busy,
            label = { Text("Modelo") }, placeholder = { Text(info.model.ifBlank { "ID exacto del modelo de tu proveedor" }) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(endpoint, { endpoint = it; notice = "" }, enabled = !busy,
            label = { Text(if (provider == "custom") "Endpoint HTTPS" else "Endpoint HTTPS (opcional)") },
            placeholder = { Text(info.endpoint.ifBlank { "https://tu-proveedor/…" }) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        val target = runCatching { AiEndpoint.normalize(protocol, endpoint.ifBlank { info.endpoint }, model.ifBlank { info.model }) }.getOrDefault("")
        Text("Modelo efectivo: ${model.ifBlank { info.model }.ifBlank { "sin configurar" }}", style = MaterialTheme.typography.bodySmall)
        Text("Destino de la solicitud: ${runCatching { java.net.URI(target).let { it.host.orEmpty() + it.path.orEmpty() } }.getOrDefault("endpoint no válido")}", style = MaterialTheme.typography.bodySmall)
        Text("La clave se usa solo con el proveedor y destino seleccionados. La prueba envía una solicitud breve y puede consumir cuota.", style = MaterialTheme.typography.bodySmall)
        Button(enabled = !busy, onClick = ::connect) {
            Text(if (busy) "Comprobando…" else if (onConfigured == null) "Comprobar y guardar" else "Conectar y continuar")
        }
        if (notice.isNotEmpty()) Text(notice, style = MaterialTheme.typography.bodyMedium)
    }
}

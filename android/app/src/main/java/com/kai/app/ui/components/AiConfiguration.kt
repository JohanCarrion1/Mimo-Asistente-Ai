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
fun AiConfiguration(prefs: KaiPreferences) {
    var provider by remember { mutableStateOf(prefs.aiProvider) }
    var key by remember { mutableStateOf(prefs.geminiApiKey) }
    var model by remember { mutableStateOf(prefs.providerModel) }
    var endpoint by remember { mutableStateOf(prefs.providerEndpoint) }
    var protocol by remember { mutableStateOf(prefs.aiProtocol) }
    var notice by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val info = GeminiService.PROVIDERS.getValue(provider)
    val detected = AiProviderRouting.detect(key)
    fun select(id: String) {
        if (id == provider) return
        val draft = AiEndpoint.key(key)
        val stored = AiEndpoint.key(prefs.geminiApiKey)
        val fresh = draft.isNotBlank() && draft != stored
        val carry = detected == id
        if (detected == null || detected == provider) {
            prefs.geminiApiKey = draft
            prefs.providerModel = model
            prefs.providerEndpoint = endpoint
        } else if (stored == draft) {
            // Remove a recognized foreign key from its wrong profile; never erase a different valid saved key.
            prefs.geminiApiKey = ""
        }
        prefs.aiProvider = id
        provider = id
        val savedTarget = prefs.geminiApiKey
        key = if (carry || (fresh && savedTarget.isBlank())) draft else savedTarget
        if (carry) prefs.geminiApiKey = draft
        model = prefs.providerModel
        endpoint = prefs.providerEndpoint
        protocol = prefs.aiProtocol
        notice = "Proveedor seleccionado: ${GeminiService.PROVIDERS.getValue(id).label}"
    }
    fun save(): Boolean {
        if (key.isBlank()) { notice = "Introduce la clave de ${info.label}"; return false }
        if (provider == "custom" && (model.isBlank() || endpoint.isBlank())) {
            notice = "La API personalizada requiere modelo, endpoint y formato"; return false
        }
        return try {
            val target = AiEndpoint.normalize(protocol, endpoint.ifBlank { info.endpoint }, model.ifBlank { info.model })
            AiProviderRouting.validate(provider, key, target, protocol)
            prefs.aiProtocol = protocol
            prefs.geminiApiKey = AiEndpoint.key(key)
            prefs.providerModel = model
            prefs.providerEndpoint = endpoint.trim()
            key = prefs.geminiApiKey
            true
        } catch (e: ProviderMismatchException) { notice = AiErrors.describe(e); false }
        catch (_: Exception) { notice = "Revisa el endpoint HTTPS y el formato de esta API"; false }
    }
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Selecciona el proveedor de tu clave", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            GeminiService.PROVIDERS.forEach { (id, option) ->
                FilterChip(selected = provider == id, enabled = !busy, onClick = { select(id) },
                    label = { Text(if (id == "gemini") "Gemini" else option.label) })
            }
        }
        Text("Proveedor activo: ${info.label}", fontWeight = FontWeight.SemiBold)
        OutlinedTextField(key, { key = it; notice = "" }, enabled = !busy, label = { Text("API key de ${info.label}") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
        if (detected != null && provider != "custom" && detected != provider) {
            val suggested = GeminiService.PROVIDERS.getValue(detected).label
            Text("Esta clave parece ser de $suggested, no de ${info.label}. No se enviará al proveedor seleccionado.", color = MaterialTheme.colorScheme.error)
            OutlinedButton(enabled = !busy, onClick = { select(detected) }) { Text("Usar $suggested con esta clave") }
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = !busy, onClick = { if (save()) notice = "Guardado para ${info.label}; conexión sin comprobar" }) { Text("Guardar") }
            Button(enabled = !busy, onClick = {
                if (save()) {
                    busy = true
                    notice = "Probando ${info.label}…"
                    scope.launch {
                        try {
                            GeminiService(prefs).askKai("Responde únicamente OK", model = prefs.aiModel,
                                temperature = 0f, systemPrompt = "Comprueba la conexión respondiendo OK.", tokenLimit = 400)
                            notice = "Conexión correcta con ${info.label}. Modelo: ${model.ifBlank { info.model }}"
                        } catch (e: CancellationException) { throw e }
                        catch (e: Exception) { notice = AiErrors.describe(e) }
                        finally { busy = false }
                    }
                }
            }) { Text(if (busy) "Probando…" else "Probar conexión") }
        }
        if (notice.isNotEmpty()) Text(notice, style = MaterialTheme.typography.bodyMedium)
    }
}

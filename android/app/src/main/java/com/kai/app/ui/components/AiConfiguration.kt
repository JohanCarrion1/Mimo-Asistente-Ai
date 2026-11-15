package com.kai.app.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.kai.app.data.ai.*
import com.kai.app.data.prefs.KaiPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun AiConfiguration(prefs: KaiPreferences) {
    var provider by remember { mutableStateOf(prefs.aiProvider) }
    var key by remember { mutableStateOf(prefs.geminiApiKey) }
    var model by remember { mutableStateOf(prefs.providerModel) }
    var endpoint by remember { mutableStateOf(prefs.providerEndpoint) }
    var expanded by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val info = GeminiService.PROVIDERS.getValue(provider)
    fun save(): Boolean {
        if (key.isBlank()) { notice = "Introduce la clave del proveedor seleccionado"; return false }
        if (provider == "custom" && (model.isBlank() || endpoint.isBlank())) {
            notice = "El proveedor personalizado requiere modelo y endpoint"; return false
        }
        return try {
            val normalized = AiEndpoint.normalize(provider, endpoint, model.ifBlank { info.model })
            prefs.geminiApiKey = AiEndpoint.key(key)
            prefs.providerModel = model
            prefs.providerEndpoint = endpoint.trim().trimEnd('/')
            key = prefs.geminiApiKey
            endpoint = prefs.providerEndpoint
            true
        } catch (e: Exception) { notice = "Revisa la configuración: usa un endpoint HTTPS válido, sin credenciales ni fragmentos"; false }
    }
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Proveedor de inteligencia artificial", style = MaterialTheme.typography.titleMedium)
        Box {
            TextButton(enabled = !busy, onClick = { expanded = true }) { Text(info.label) }
            DropdownMenu(expanded, { expanded = false }) {
                GeminiService.PROVIDERS.forEach { (id, option) ->
                    DropdownMenuItem(text = { Text(option.label) }, onClick = {
                        // Preserve a draft before switching profiles; it is not marked as tested.
                        prefs.geminiApiKey = AiEndpoint.key(key)
                        prefs.providerModel = model
                        prefs.providerEndpoint = endpoint
                        prefs.aiProvider = id
                        provider = id
                        key = prefs.geminiApiKey
                        model = prefs.providerModel
                        endpoint = prefs.providerEndpoint
                        notice = ""
                        expanded = false
                    })
                }
            }
        }
        OutlinedTextField(key, { key = it; notice = "" }, enabled = !busy, label = { Text("API key de ${info.label}") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(model, { model = it; notice = "" }, enabled = !busy,
            label = { Text("Modelo") }, placeholder = { Text(info.model.ifBlank { "Identificador exacto del modelo" }) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(endpoint, { endpoint = it; notice = "" }, enabled = !busy,
            label = { Text("Endpoint HTTPS (opcional)") }, placeholder = { Text(info.endpoint) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Text("Modelo efectivo: ${model.ifBlank { info.model }}", style = MaterialTheme.typography.bodySmall)
        Text("La clave debe pertenecer a ${info.label}. Guardar no comprueba el acceso: usa Probar conexión. La prueba envía una solicitud breve y puede consumir cuota.", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = !busy, onClick = { if (save()) notice = "Configuración guardada; conexión sin comprobar" }) { Text("Guardar") }
            Button(enabled = !busy, onClick = {
                if (save()) {
                    busy = true
                    notice = "Comprobando proveedor y modelo…"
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

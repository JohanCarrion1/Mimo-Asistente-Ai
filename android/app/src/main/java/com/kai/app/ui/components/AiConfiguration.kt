package com.kai.app.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.kai.app.data.ai.GeminiService
import com.kai.app.data.prefs.KaiPreferences

@Composable
fun AiConfiguration(prefs: KaiPreferences) {
    var provider by remember { mutableStateOf(prefs.aiProvider) }
    var key by remember { mutableStateOf(prefs.geminiApiKey) }
    var model by remember { mutableStateOf(prefs.providerModel) }
    var endpoint by remember { mutableStateOf(prefs.providerEndpoint) }
    var expanded by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Proveedor de inteligencia artificial", style = MaterialTheme.typography.titleMedium)
        Box {
            TextButton(onClick = { expanded = true }) { Text(GeminiService.PROVIDERS.getValue(provider).label) }
            DropdownMenu(expanded, { expanded = false }) {
                GeminiService.PROVIDERS.forEach { (id, info) ->
                    DropdownMenuItem(text = { Text(info.label) }, onClick = {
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
        OutlinedTextField(key, { key = it }, label = { Text("API key") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(model, { model = it }, label = { Text("Modelo (opcional para usar el predeterminado)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(endpoint, { endpoint = it }, label = { Text("Endpoint HTTPS (opcional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Text("Personalizado admite APIs compatibles con OpenAI. Anthropic y Gemini usan sus propios formatos. Las claves se guardan por proveedor en este dispositivo.", style = MaterialTheme.typography.bodySmall)
        Button(onClick = {
            val uri = runCatching { java.net.URI(endpoint.trim()) }.getOrNull()
            notice = when {
                key.isBlank() -> "Introduce la clave de este proveedor"
                provider == "custom" && (model.isBlank() || endpoint.isBlank()) -> "El proveedor personalizado requiere modelo y endpoint"
                endpoint.isNotBlank() && (uri == null || uri.scheme != "https" || uri.host.isNullOrBlank() || uri.userInfo != null || uri.fragment != null) -> "Usa un endpoint HTTPS válido"
                else -> {
                    prefs.geminiApiKey = key
                    prefs.providerModel = model
                    prefs.providerEndpoint = endpoint
                    "Configuración guardada"
                }
            }
        }) { Text("Guardar configuración") }
        if (notice.isNotEmpty()) Text(notice)
    }
}

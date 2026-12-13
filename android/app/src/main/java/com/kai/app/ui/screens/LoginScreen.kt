package com.kai.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kai.app.R
import com.kai.app.ui.components.GradientButton
import com.kai.app.ui.components.MimoLogo
import com.kai.app.ui.theme.KaiBackground
import com.kai.app.ui.theme.KaiBlue
import com.kai.app.ui.theme.KaiOutline
import com.kai.app.ui.theme.KaiSurface
import com.kai.app.ui.theme.KaiSurfaceVariant
import com.kai.app.ui.theme.KaiTextFaint
import com.kai.app.ui.theme.KaiTextMuted
import com.kai.app.ui.theme.KaiTextSecondary
import com.kai.app.viewmodel.AuthViewModel
import kotlinx.coroutines.launch

private data class ProviderOption(val id: String, val label: String)

private val PROVIDER_OPTIONS = listOf(
    ProviderOption("gemini", "Gemini"),
    ProviderOption("openrouter", "OpenRouter"),
    ProviderOption("mistral", "Mistral"),
)

@Composable
fun LoginScreen(
    viewModel: AuthViewModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val toast by viewModel.toast.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()

    LaunchedEffect(toast) {
        toast?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeToast(it)
        }
    }

    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var apiKey by remember { mutableStateOf(viewModel.geminiApiKey) }
    var aiProvider by rememberSaveable { mutableStateOf(viewModel.aiProvider) }
    var registering by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        containerColor = KaiBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MimoLogo(size = 48.dp, cornerRadius = 14.dp)
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "Mimo",
                    color = Color.White,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(Modifier.height(40.dp))
            Text(
                text = "Inicia sesión en Mimo",
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Elige cómo quieres continuar",
                color = KaiTextSecondary,
                style = MaterialTheme.typography.bodyLarge,
            )

            Spacer(Modifier.height(32.dp))

            if (viewModel.isGoogleConfigured) {
                LoginOptionButton(
                    text = "Continuar con Google",
                    containerColor = Color.White,
                    contentColor = Color.Black,
                    icon = { Image(painterResource(R.drawable.ic_google), contentDescription = null, modifier = Modifier.width(20.dp)) },
                    enabled = !busy,
                    onClick = { scope.launch { viewModel.signInWithGoogle(context, apiKey, aiProvider) } },
                )
                Spacer(Modifier.height(12.dp))
            }

            if (!viewModel.isConfigured) {
                Text(
                    text = "Esta versión aún no está conectada a Firebase.",
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(Modifier.height(28.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = KaiOutline)
                Text(
                    text = "Correo y contraseña",
                    color = KaiTextMuted,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = KaiOutline)
            }

            Spacer(Modifier.height(20.dp))

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                singleLine = true,
                label = { Text("Correo electrónico") },
                enabled = !busy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = RoundedCornerShape(16.dp),
                colors = kaiTextFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                singleLine = true,
                label = { Text("Contraseña") },
                enabled = !busy,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                shape = RoundedCornerShape(16.dp),
                colors = kaiTextFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))

            Text(
                text = "Proveedor de IA",
                color = KaiTextMuted,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                PROVIDER_OPTIONS.forEach { option ->
                    Surface(
                        color = if (aiProvider == option.id) KaiBlue.copy(alpha = 0.25f) else KaiSurface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = !busy) { aiProvider = option.id },
                    ) {
                        Text(
                            text = option.label,
                            color = if (aiProvider == option.id) Color.White else KaiTextMuted,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                enabled = !busy,
                singleLine = true,
                placeholder = { Text("API key de tu proveedor de IA", color = KaiTextMuted) },
                supportingText = {
                    Text(
                        "Opcional para iniciar sesión. Mimo necesita una clave del proveedor para responder en el chat.",
                        color = KaiTextFaint,
                    )
                },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                shape = RoundedCornerShape(16.dp),
                colors = kaiTextFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(20.dp))

            GradientButton(
                text = when {
                    busy -> "Espera un momento…"
                    registering -> "Crear cuenta"
                    else -> "Iniciar sesión"
                },
                enabled = !busy,
                onClick = { viewModel.emailLogin(email, password, registering, apiKey, aiProvider) },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = { registering = !registering }, enabled = !busy) {
                    Text(if (registering) "Ya tengo cuenta" else "Crear una cuenta")
                }
                if (!registering) {
                    TextButton(onClick = { viewModel.resetPassword(email) }, enabled = !busy) {
                        Text("Olvidé mi contraseña")
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            Text(
                text = buildAnnotatedString {
                    append("Al continuar, aceptas los ")
                    withStyle(SpanStyle(color = KaiTextSecondary, textDecoration = TextDecoration.Underline)) {
                        append("Términos de Servicio")
                    }
                    append(" y la ")
                    withStyle(SpanStyle(color = KaiTextSecondary, textDecoration = TextDecoration.Underline)) {
                        append("Política de Privacidad")
                    }
                    append(" de Mimo")
                },
                color = KaiTextFaint,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            )
        }
    }
}

@Composable
private fun kaiTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = KaiSurface,
    unfocusedContainerColor = KaiSurface,
    focusedBorderColor = KaiBlue.copy(alpha = 0.5f),
    unfocusedBorderColor = KaiOutline,
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    cursorColor = KaiBlue,
)

@Composable
private fun LoginOptionButton(
    text: String,
    containerColor: Color,
    contentColor: Color,
    icon: @Composable () -> Unit,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(vertical = 16.dp, horizontal = 20.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon()
            Spacer(Modifier.width(12.dp))
            Text(
                text = text,
                color = contentColor,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

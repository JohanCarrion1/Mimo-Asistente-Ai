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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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

private const val TEST_EMAIL = AuthViewModel.TEST_EMAIL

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

    LaunchedEffect(toast) {
        toast?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeToast()
        }
    }

    var email by rememberSaveable { mutableStateOf(TEST_EMAIL) }
    var password by rememberSaveable { mutableStateOf("") }
    var apiKey by rememberSaveable { mutableStateOf(viewModel.geminiApiKey) }
    var aiProvider by rememberSaveable { mutableStateOf(viewModel.aiProvider) }
    var isAuthenticating by remember { mutableStateOf(false) }

    fun saveApiKey() {
        viewModel.saveGeminiApiKey(apiKey)
        viewModel.saveAiProvider(aiProvider)
    }

    fun authenticate() {
        saveApiKey()
        scope.launch {
            isAuthenticating = true
            viewModel.emailLogin(email, password)
            isAuthenticating = false
        }
    }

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
                    onClick = {
                        saveApiKey()
                        scope.launch { viewModel.signInWithGoogle(context) }
                    },
                )
                Spacer(Modifier.height(12.dp))
            }
            LoginOptionButton(
                text = "Continuar con correo electrónico",
                containerColor = KaiSurfaceVariant,
                contentColor = Color.White,
                icon = { Icon(Icons.Filled.Email, contentDescription = null, tint = Color.White, modifier = Modifier.width(20.dp)) },
                onClick = { authenticate() },
            )

            Spacer(Modifier.height(28.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = KaiOutline)
                Text(
                    text = "O continúa con correo de prueba",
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
                placeholder = { Text(TEST_EMAIL, color = KaiTextMuted) },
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
                placeholder = { Text("Tu contraseña", color = KaiTextMuted) },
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
                            .clickable {
                                viewModel.saveGeminiApiKey(apiKey)
                                viewModel.saveAiProvider(option.id)
                                aiProvider = option.id
                                apiKey = viewModel.geminiApiKey
                            },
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
                singleLine = true,
                placeholder = { Text("API key de tu proveedor de IA", color = KaiTextMuted) },
                supportingText = {
                    Text(
                        "Consigue la clave gratis en aistudio.google.com (Gemini), openrouter.ai/keys (OpenRouter) o console.mistral.ai (Mistral). Se guarda solo en tu teléfono y Mimo la necesita para responder.",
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
                text = "Continuar con correo de prueba",
                enabled = !isAuthenticating,
                onClick = {
                    saveApiKey()
                    if (email.trim() == TEST_EMAIL && password.isBlank()) {
                        viewModel.continueWithTestAccount()
                    } else {
                        authenticate()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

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
    onClick: () -> Unit,
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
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


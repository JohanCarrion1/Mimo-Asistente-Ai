package com.kai.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kai.app.data.prefs.KaiPreferences
import com.kai.app.ui.components.AiConfiguration
import com.kai.app.ui.components.MimoLogo

@Composable
fun AiSetupScreen(prefs: KaiPreferences, onConfigured: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        MimoLogo(size = 48.dp, cornerRadius = 14.dp)
        Text("Ingresa tu clave API", modifier = Modifier.padding(top = 20.dp), style = MaterialTheme.typography.headlineMedium)
        AiConfiguration(prefs, onConfigured)
    }
}

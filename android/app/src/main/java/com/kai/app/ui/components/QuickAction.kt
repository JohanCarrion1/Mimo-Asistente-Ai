package com.kai.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SentimentSatisfied
import androidx.compose.material.icons.filled.Mic
import androidx.compose.ui.graphics.vector.ImageVector

/** Quick actions available in the drawer and as the "side button" action. */
enum class QuickAction(val label: String, val icon: ImageVector) {
    GREETING("Saludo inicial", Icons.Filled.SentimentSatisfied),
    MUSIC("Encender música", Icons.Filled.MusicNote),
    TIME("Hora actual", Icons.Filled.Schedule),
    SCREENSHOT("Tomar captura de pantalla", Icons.Filled.PhotoCamera),
    AIRPLANE("Activar modo avión", Icons.Filled.Flight),
    BATTERY("Nivel de batería", Icons.Filled.BatteryFull),
    ALARM("Configurar alarma", Icons.Filled.Alarm),
    WEB("Buscar en la web", Icons.Filled.Public),
    VOICE("Activar voz", Icons.Filled.Mic),
}
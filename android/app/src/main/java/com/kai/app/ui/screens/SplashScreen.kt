package com.kai.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.kai.app.ui.components.EnterAnimation
import com.kai.app.ui.components.GradientButton
import com.kai.app.ui.components.MimoLogo
import com.kai.app.ui.theme.KaiBackground
import com.kai.app.ui.theme.KaiTextSecondary

@Composable
fun SplashScreen(onStart: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KaiBackground)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        EnterAnimation(delayMillis = 0) {
            Text(
                text = "BIENVENIDO",
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.2.em,
            )
        }

        Column(
            modifier = Modifier.padding(vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            EnterAnimation(delayMillis = 100) {
                MimoLogo(size = 128.dp, cornerRadius = 28.dp)
            }
        }

        EnterAnimation(delayMillis = 300) {
            Text(
                text = "Tu asistente inteligente",
                color = KaiTextSecondary,
                style = MaterialTheme.typography.bodyLarge,
                letterSpacing = 0.05.em,
            )
        }

        EnterAnimation(delayMillis = 500) {
            GradientButton(
                text = "Empezar",
                onClick = onStart,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                modifier = Modifier.padding(top = 40.dp),
            )
        }
    }
}

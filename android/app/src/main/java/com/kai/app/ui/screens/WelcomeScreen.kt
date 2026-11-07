package com.kai.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kai.app.ui.components.GradientButton
import com.kai.app.ui.components.InfoBlock
import com.kai.app.ui.theme.KaiBackground
import com.kai.app.ui.theme.KaiBlue
import com.kai.app.ui.theme.KaiOrange
import com.kai.app.ui.theme.KaiSurface
import com.kai.app.ui.theme.KaiTextFaint
import com.kai.app.ui.theme.KaiTextSecondary

private val languages = listOf(
    "Español (Latinoamérica)",
    "Español (España)",
    "English (US)",
    "English (UK)",
    "Português (Brasil)",
    "Français",
    "Deutsch",
    "Italiano",
)

@Composable
fun WelcomeScreen(onComplete: () -> Unit) {
    var showLangSelector by remember { mutableStateOf(false) }
    var selectedLang by remember { mutableStateOf(languages.first()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KaiBackground),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Surface(
                onClick = { showLangSelector = true },
                color = Color.White.copy(alpha = 0.05f),
                shape = RoundedCornerShape(50),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Public, contentDescription = null, tint = KaiTextSecondary, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Idioma de Mimo: $selectedLang",
                        color = KaiTextSecondary,
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Filled.ExpandMore, contentDescription = null, tint = KaiTextSecondary, modifier = Modifier.size(14.dp))
                }
            }
            DropdownMenu(
                expanded = showLangSelector,
                onDismissRequest = { showLangSelector = false },
                containerColor = KaiSurface,
                modifier = Modifier.width(260.dp),
            ) {
                languages.forEach { lang ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = lang,
                                color = if (lang == selectedLang) KaiBlue else KaiTextSecondary,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        },
                        onClick = {
                            selectedLang = lang
                            showLangSelector = false
                        },
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box {
                Text(
                    text = "Mimo",
                    style = TextStyle(
                        brush = Brush.linearGradient(listOf(Color(0xFFE53935), Color(0xFFF57C00), Color(0xFFFFC400))),
                        fontSize = 72.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 12.dp, y = (-4).dp)
                        .size(12.dp)
                        .background(KaiOrange, CircleShape),
                )
            }

            Spacer(Modifier.height(40.dp))

            InfoBlock(
                icon = Icons.Filled.Search,
                title = "Pregúntale cualquier cosa a Mimo",
                description = "Encuentra información en la web, en aplicaciones y en tu teléfono. Resuelve problemas de forma rápida y sencilla con soluciones personalizadas.",
            )
            Spacer(Modifier.height(24.dp))
            InfoBlock(
                icon = Icons.Filled.ChatBubbleOutline,
                title = "Chatea con naturalidad",
                description = "Habla como lo haces normalmente. Mimo es lo suficientemente inteligente, adaptable y conversacional para entenderte y responder.",
            )
            Spacer(Modifier.height(24.dp))
            InfoBlock(
                icon = Icons.Filled.VerifiedUser,
                title = "Mimo está aquí para ayudarte",
                description = "Mimo siempre está listo. Simplemente presiona el botón o habla para comenzar. Disfruta de una experiencia inteligente y fluida.",
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp)
                .padding(top = 8.dp, bottom = 32.dp),
        ) {
            GradientButton(
                text = "Comenzar",
                onClick = onComplete,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Al continuar, aceptas los términos y condiciones de Mimo",
                color = KaiTextFaint,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

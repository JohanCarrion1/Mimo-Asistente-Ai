package com.kai.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kai.app.ui.components.GradientButton
import com.kai.app.ui.theme.KaiBackground
import com.kai.app.ui.theme.KaiTextTertiary

private data class PermissionInfo(
    val icon: ImageVector,
    val title: String,
    val description: String,
)

private val permissionItems = listOf(
    PermissionInfo(Icons.Filled.Mic, "Micrófono", "Se usa para escuchar comandos de voz"),
    PermissionInfo(Icons.Filled.DateRange, "Calendario", "Se usa para revisar tu agenda y crear eventos"),
    PermissionInfo(Icons.Filled.PhotoCamera, "Cámara", "Se usa para capturar imágenes y videos"),
    PermissionInfo(Icons.Filled.People, "Contactos", "Se usa para hacer llamadas y guardar contactos"),
    PermissionInfo(Icons.Filled.LocationOn, "Ubicación", "Se usa para recomendar lugares cercanos"),
    PermissionInfo(Icons.Filled.Phone, "Teléfono", "Se usa para hacer y responder llamadas"),
    PermissionInfo(Icons.Filled.PhotoLibrary, "Fotos y videos", "Se usa para acceder a imágenes y videos"),
    PermissionInfo(Icons.Filled.MusicNote, "Música y audio", "Se usa para controlar audio y música"),
)

@Composable
fun PermissionsScreen(onComplete: () -> Unit) {
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        // Navigate to chat regardless of the result, mirroring the web app.
        onComplete()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KaiBackground)
            .padding(horizontal = 24.dp, vertical = 24.dp),
    ) {
        Text(
            text = "Mimo usa estos permisos",
            color = Color.White,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
        )

        LazyColumn(modifier = Modifier.weight(1f)) {
            items(permissionItems) { item ->
                PermissionRow(item)
            }
        }

        Spacer(Modifier.padding(top = 12.dp))

        GradientButton(
            text = "Continuar",
            onClick = { launcher.launch(requiredPermissions()) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PermissionRow(item: PermissionInfo) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(item.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Column {
            Text(
                text = item.title,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = item.description,
                color = KaiTextTertiary,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

private fun requiredPermissions(): Array<String> {
    val permissions = mutableListOf(
        Manifest.permission.RECORD_AUDIO,
        Manifest.permission.CAMERA,
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.READ_CALENDAR,
        Manifest.permission.READ_CONTACTS,
        Manifest.permission.READ_PHONE_STATE,
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        permissions += Manifest.permission.READ_MEDIA_IMAGES
        permissions += Manifest.permission.READ_MEDIA_VIDEO
        permissions += Manifest.permission.READ_MEDIA_AUDIO
        permissions += Manifest.permission.POST_NOTIFICATIONS
    } else {
        permissions += Manifest.permission.READ_EXTERNAL_STORAGE
    }
    return permissions.toTypedArray()
}

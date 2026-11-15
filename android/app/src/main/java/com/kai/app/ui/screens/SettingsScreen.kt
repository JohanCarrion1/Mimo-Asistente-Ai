package com.kai.app.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kai.app.data.ai.GeminiService
import com.kai.app.data.prefs.SideButtonAction
import com.kai.app.data.prefs.ThemeMode
import com.kai.app.kaiContainer
import com.kai.app.ui.components.SettingsItem
import com.kai.app.ui.components.SettingsSliderItem
import com.kai.app.ui.components.SettingsToggleItem
import com.kai.app.ui.components.SettingsValueItem
import com.kai.app.ui.overlay.FloatingBubbleService
import com.kai.app.voice.WakeWordService
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kai.app.ui.theme.KaiBackground
import com.kai.app.ui.theme.KaiBlue
import com.kai.app.ui.theme.KaiDivider
import com.kai.app.ui.theme.KaiPurple
import com.kai.app.ui.theme.KaiSurface
import com.kai.app.ui.theme.KaiTextMuted
import com.kai.app.ui.theme.KaiTextSecondary
import com.kai.app.util.NativeActions
import com.kai.app.util.findActivity
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val container = context.kaiContainer
    val prefs = container.prefs
    val themeController = container.themeController
    val tts = container.tts

    var darkTheme by remember { mutableStateOf(themeController.mode.value != ThemeMode.LIGHT) }
    var notificationsEnabled by remember { mutableStateOf(prefs.notificationsEnabled) }
    var hapticsEnabled by remember { mutableStateOf(prefs.hapticsEnabled) }
    var aiTemperature by remember { mutableFloatStateOf(prefs.aiTemperature) }

    // Voice/dispositivo preferences now backed by SharedPreferences.
    var soundResponses by remember { mutableStateOf(prefs.soundResponses) }
    var useWhileLocked by remember { mutableStateOf(prefs.useWhileLocked) }
    var fullVoiceResponses by remember { mutableStateOf(prefs.fullVoiceResponses) }
    var receiveNews by remember { mutableStateOf(prefs.receiveNews) }
    var allowSystemWake by remember { mutableStateOf(prefs.allowSystemWakeRecognition) }
    var wakeEnabled by remember { mutableStateOf(prefs.wakeWordEnabled) }
    val wakeStatus by WakeWordService.status.collectAsStateWithLifecycle()
    fun enableWake() {
        if (!WakeWordService.supported(context, prefs.allowSystemWakeRecognition)) {
            Toast.makeText(context, "No hay un motor compatible. Puedes habilitar la alternativa del sistema, si está instalada, o instalar reconocimiento de voz en tu teléfono", Toast.LENGTH_LONG).show()
            return
        }
        prefs.wakeWordEnabled = true
        wakeEnabled = true
        prefs.bubbleEnabled = false
        FloatingBubbleService.stop(context)
        runCatching { WakeWordService.start(context) }.onFailure {
            prefs.wakeWordEnabled = false
            wakeEnabled = false
            Toast.makeText(context, "Android no permitió iniciar la escucha. Vuelve a intentarlo desde esta pantalla.", Toast.LENGTH_LONG).show()
        }
    }
    val wakePermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.all { it }) enableWake()
        else Toast.makeText(context, "La activación por voz necesita los permisos de micrófono y notificación", Toast.LENGTH_LONG).show()
    }
    var bubbleEnabled by remember { mutableStateOf(prefs.bubbleEnabled) }
    LaunchedEffect(wakeStatus) {
        wakeEnabled = prefs.wakeWordEnabled
        bubbleEnabled = prefs.bubbleEnabled
    }

    var showVoiceRecord by remember { mutableStateOf(false) }
    var showVoiceLanguage by remember { mutableStateOf(false) }
    var showSideButton by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    fun applyLockedFlag() {
        val activity = context.findActivity() ?: return
        val flag = WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
        if (prefs.useWhileLocked) activity.window.addFlags(flag) else activity.window.clearFlags(flag)
    }

    fun toggleBubble(enabled: Boolean) {
        bubbleEnabled = enabled
        prefs.bubbleEnabled = enabled
        if (enabled) {
            if (Settings.canDrawOverlays(context)) {
                FloatingBubbleService.start(context.applicationContext)
            } else {
                toast("Concede el permiso de superposición para mostrar el botón")
                runCatching {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}"),
                        ),
                    )
                }
            }
        } else {
            FloatingBubbleService.stop(context.applicationContext)
        }
    }

    val recordPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) showVoiceRecord = true
        else toast("Se necesita el permiso de micrófono para grabar")
    }

    fun openVoiceRecorder() {
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) showVoiceRecord = true
        else recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    LaunchedEffect(Unit) { applyLockedFlag() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KaiBackground),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 20.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás", tint = Color.White)
            }
            Text(
                text = "Ajustes de Mimo",
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
        ) {
            AccountCard(prefs.lastUser ?: "prueba@kai.app")
            com.kai.app.ui.components.AiConfiguration(prefs)
            var agentEnabled by remember { mutableStateOf(prefs.screenAgentEnabled) }
            SettingsCard {
                Text("Control de pantalla con IA", modifier = Modifier.padding(16.dp))
                Text("Al activarlo, el texto accesible de la pantalla y la lista de apps se enviarán al proveedor configurado para interpretar tus tareas. La navegación normal continúa sin interrupciones; las acciones sensibles o inciertas piden confirmación. Android puede impedir el acceso a pantallas protegidas.", modifier = Modifier.padding(16.dp))
                SettingsToggleItem("Usar agente de pantalla", agentEnabled) {
                    agentEnabled = it
                    prefs.screenAgentEnabled = it
                }
                SettingsItem("Habilitar o desactivar accesibilidad de Mimo", onClick = {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                })
            }

            SettingsCard {
                SettingsToggleItem("Tema oscuro", darkTheme) {
                    darkTheme = it
                    themeController.set(if (it) ThemeMode.DARK else ThemeMode.LIGHT)
                }
            }

            SettingsCard {
                SettingsSliderItem(
                    title = "Temperatura",
                    value = aiTemperature,
                    valueRange = 0f..2f,
                    onValueChange = {
                        aiTemperature = it
                        prefs.aiTemperature = it
                    },
                )
            }

            SettingsCard {
                SettingsToggleItem("Notificaciones de respuestas", notificationsEnabled) {
                    notificationsEnabled = it
                    prefs.notificationsEnabled = it
                }
                HorizontalDivider(color = KaiDivider)
                SettingsToggleItem("Vibración al enviar", hapticsEnabled) {
                    hapticsEnabled = it
                    prefs.hapticsEnabled = it
                }
            }

            SettingsCard {
                SettingsItem("Registro de voz", onClick = { openVoiceRecorder() })
                HorizontalDivider(color = KaiDivider)
                SettingsItem("Idioma y estilo de voz", onClick = { showVoiceLanguage = true })
                HorizontalDivider(color = KaiDivider)
                SettingsToggleItem("Respuesta sonora", soundResponses) {
                    soundResponses = it
                    prefs.soundResponses = it
                    if (it) toast("Mimo ahora habla sus respuestas")
                }
                HorizontalDivider(color = KaiDivider)
                SettingsToggleItem("Usar mientras está bloqueado", useWhileLocked) {
                    useWhileLocked = it
                    prefs.useWhileLocked = it
                    applyLockedFlag()
                }
                HorizontalDivider(color = KaiDivider)
                SettingsToggleItem("Respuestas de voz completas", fullVoiceResponses) {
                    fullVoiceResponses = it
                    prefs.fullVoiceResponses = it
                }
            }

            SettingsCard {
                SettingsToggleItem("Mostrar burbuja permanentemente", bubbleEnabled) { toggleBubble(it) }
                SettingsToggleItem("Activar al decir Mimo", wakeEnabled) { enabled ->
                    if (!enabled) {
                        wakeEnabled = false
                        prefs.wakeWordEnabled = false
                        WakeWordService.stop(context)
                        if (!prefs.bubbleEnabled) FloatingBubbleService.stop(context)
                    } else if (!Settings.canDrawOverlays(context)) {
                        toast("Habilita mostrar sobre otras apps y después activa la voz")
                        context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                    } else {
                        bubbleEnabled = false
                        val permissions = mutableListOf(Manifest.permission.RECORD_AUDIO)
                        if (Build.VERSION.SDK_INT >= 33) permissions.add(Manifest.permission.POST_NOTIFICATIONS)
                        wakePermissionLauncher.launch(permissions.toTypedArray())
                    }
                }
                SettingsToggleItem("Permitir motor del sistema si no hay voz local (puede usar Internet)", allowSystemWake) {
                    allowSystemWake = it
                    prefs.allowSystemWakeRecognition = it
                    if (!it && prefs.wakeWordEnabled && !WakeWordService.localAvailable(context)) {
                        prefs.wakeWordEnabled = false
                        wakeEnabled = false
                        WakeWordService.stop(context)
                    }
                }
                Text("La escucha usa el micrófono y una notificación visible. Prefiere el motor local. Si autorizas la alternativa del sistema, el proveedor del teléfono puede procesar audio en Internet. El panel aparece al decir Mimo, se cierra con X o tras un minuto sin actividad.", modifier = Modifier.padding(16.dp))
                Text(wakeStatus, modifier = Modifier.padding(16.dp))
            }

            SettingsCard {
                SettingsItem("Ajustes del botón lateral", onClick = { showSideButton = true })
                HorizontalDivider(color = KaiDivider)
                SettingsItem("Desvincular dispositivo", onClick = { toast("Este dispositivo sigue vinculado a Mimo") })
            }

            SettingsCard {
                SettingsItem("Ajustes de privacidad", onClick = { toast("Tus datos se guardan solo en este dispositivo") })
                HorizontalDivider(color = KaiDivider)
                SettingsItem("Aviso de privacidad", onClick = { toast("Mimo no comparte tus conversaciones") })
                HorizontalDivider(color = KaiDivider)
                SettingsToggleItem("Recibir novedades y ofertas", receiveNews) {
                    receiveNews = it
                    prefs.receiveNews = it
                }
                HorizontalDivider(color = KaiDivider)
                SettingsItem("Permisos", onClick = { NativeActions.openAppPermissions(context) })
            }

            SettingsCard {
                SettingsItem("Mimo instalado", onClick = { showAbout = true })
                HorizontalDivider(color = KaiDivider)
                SettingsItem("Salir de Mimo", onClick = onSignOut)
                HorizontalDivider(color = KaiDivider)
                SettingsItem("Acerca de Mimo", onClick = { showAbout = true })
                HorizontalDivider(color = KaiDivider)
                SettingsItem("Contáctenos", onClick = { toast("Escríbenos a soporte@mimo.app") })
            }
        }
    }

    if (showVoiceRecord) {
        VoiceRecordDialog(onDismiss = { showVoiceRecord = false })
    }
    if (showVoiceLanguage) {
        VoiceLanguageDialog(
            onDismiss = { showVoiceLanguage = false },
            toast = ::toast,
        )
    }
    if (showSideButton) {
        SideButtonDialog(onDismiss = { showSideButton = false })
    }
    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }
}

@Composable
private fun VoiceRecordDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var recording by remember { mutableStateOf(false) }
    var elapsed by remember { mutableIntStateOf(0) }
    var savedPath by remember { mutableStateOf<String?>(null) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    LaunchedEffect(recording) {
        while (recording) {
            elapsed++
            delay(1000)
        }
    }

    fun startRecording(): File {
        val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir, "Mimo")
        dir.mkdirs()
        val file = File(dir, "grabacion_${System.currentTimeMillis()}.m4a")
        val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        rec.setAudioSource(MediaRecorder.AudioSource.MIC)
        rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        rec.setAudioEncodingBitRate(64000)
        rec.setAudioSamplingRate(44100)
        rec.setOutputFile(file.absolutePath)
        rec.prepare()
        rec.start()
        recorder = rec
        return file
    }

    AlertDialog(
        onDismissRequest = { onDismiss() },
        title = { Text("Registro de voz", color = Color.White) },
        text = {
            Column {
                Text(
                    text = if (recording) "Grabando… $elapsed s" else savedPath?.let {
                        "Guardada: $it"
                    } ?: "Pulsa grabar para empezar",
                    color = KaiTextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (recording) {
                    runCatching { recorder?.stop() }
                    recorder?.release()
                    recorder = null
                    recording = false
                    Toast.makeText(context, "Grabación guardada", Toast.LENGTH_SHORT).show()
                } else {
                    runCatching {
                        savedPath = startRecording().absolutePath
                        recording = true
                        elapsed = 0
                    }.onFailure { Toast.makeText(context, "No se pudo grabar", Toast.LENGTH_SHORT).show() }
                }
            }) {
                Text(if (recording) "Detener" else "Grabar", color = if (recording) KaiBlue else KaiBlue)
            }
        },
        dismissButton = {
            Column {
                TextButton(
                    onClick = {
                        savedPath?.let {
                            runCatching {
                                player?.release()
                                val mp = MediaPlayer().apply {
                                    setDataSource(it)
                                    prepare()
                                    setOnCompletionListener { mp2 -> mp2.release(); player = null }
                                }
                                mp.start()
                                player = mp
                            }
                        }
                    },
                    enabled = savedPath != null,
                ) { Text("Escuchar", color = KaiTextSecondary) }
                TextButton(onClick = { onDismiss() }) { Text("Cerrar", color = KaiTextMuted) }
            }
        },
        containerColor = KaiSurface,
    )
}

@Composable
private fun VoiceLanguageDialog(
    onDismiss: () -> Unit,
    toast: (String) -> Unit,
) {
    val context = LocalContext.current
    val prefs = context.kaiContainer.prefs
    val tts = context.kaiContainer.tts
    val languages by remember {
        mutableStateOf(listOf("system" to "Idioma del sistema") + tts.availableLanguages())
    }
    var selected by remember { mutableStateOf(prefs.ttsLanguage ?: "system") }
    var pitch by remember { mutableFloatStateOf(prefs.ttsPitch) }

    AlertDialog(
        onDismissRequest = { onDismiss() },
        title = { Text("Idioma y estilo de voz", color = Color.White) },
        text = {
            Column {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(languages) { (tag, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selected = tag
                                    prefs.ttsLanguage = tag.takeUnless { it == "system" }
                                    tts.applyPrefs()
                                }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(if (selected == tag) KaiBlue else Color.White.copy(alpha = 0.2f)),
                            )
                            Text(
                                text = label,
                                color = if (selected == tag) Color.White else KaiTextSecondary,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(start = 12.dp),
                            )
                        }
                    }
                }
                HorizontalDivider(color = KaiDivider)
                SettingsSliderItem(
                    title = "Tono de la voz",
                    value = pitch,
                    valueRange = 0.5f..2f,
                    onValueChange = {
                        pitch = it
                        prefs.ttsPitch = it
                        tts.applyPrefs()
                    },
                )
                Text(
                    text = "Se usará el motor de voz instalado en tu dispositivo.",
                    color = KaiTextMuted,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                prefs.ttsLanguage = selected.takeUnless { it == "system" }
                prefs.ttsPitch = pitch
                tts.applyPrefs()
                toast("Voz actualizada")
                onDismiss()
            }) { Text("Listo", color = KaiBlue) }
        },
        containerColor = KaiSurface,
    )
}

@Composable
private fun SideButtonDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val prefs = context.kaiContainer.prefs
    var selected by remember { mutableStateOf(prefs.sideButtonAction) }

    AlertDialog(
        onDismissRequest = { onDismiss() },
        title = { Text("Ajustes del botón lateral", color = Color.White) },
        text = {
            Column {
                Text(
                    text = "Acción al pulsar prolongadamente el nombre de Mimo en la pantalla principal.",
                    color = KaiTextMuted,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                SideButtonAction.entries.forEach { action ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selected = action
                                prefs.sideButtonAction = action
                                onDismiss()
                            }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(if (selected == action) KaiBlue else Color.White.copy(alpha = 0.2f)),
                        )
                        Text(
                            text = action.label,
                            color = if (selected == action) Color.White else KaiTextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onDismiss() }) { Text("Listo", color = KaiBlue) }
        },
        containerColor = KaiSurface,
    )
}

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val version = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: com.kai.app.BuildConfig.VERSION_NAME
    }
    AlertDialog(
        onDismissRequest = { onDismiss() },
        title = { Text("Acerca de Mimo", color = Color.White) },
        text = {
            Text(
                text = "Mimo $version\n\nTu asistente inteligente en Android. Las conversaciones se guardan en tu dispositivo.",
                color = KaiTextSecondary,
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(onClick = { onDismiss() }) { Text("Cerrar", color = KaiBlue) }
        },
        containerColor = KaiSurface,
    )
}

@Composable
private fun AccountCard(email: String) {
    Surface(
        color = KaiSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp),
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(KaiBlue, KaiPurple))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
            }
            Column(modifier = Modifier.padding(start = 16.dp)) {
                Text("Cuenta", color = KaiTextSecondary, style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = email,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        color = KaiSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp),
    ) {
        Column(content = { content() })
    }
}

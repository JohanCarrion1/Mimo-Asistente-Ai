package com.kai.app.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kai.app.data.model.ChatRole
import com.kai.app.data.model.ChatTurn
import com.kai.app.data.prefs.SideButtonAction
import com.kai.app.kaiContainer
import com.kai.app.ui.components.DrawerContent
import com.kai.app.ui.components.QuickAction
import com.kai.app.ui.components.SuggestionChip
import com.kai.app.ui.theme.KaiBackground
import com.kai.app.ui.theme.KaiBlue
import com.kai.app.ui.theme.KaiOrange
import com.kai.app.ui.theme.KaiSurface
import com.kai.app.ui.theme.KaiSurfaceVariant
import com.kai.app.ui.theme.KaiTextMuted
import com.kai.app.util.NativeActions
import com.kai.app.util.findActivity
import com.kai.app.viewmodel.ChatViewModel
import kotlinx.coroutines.launch
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    userEmail: String?,
    onOpenSettings: () -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val container = context.kaiContainer
    val chatViewModel: ChatViewModel = viewModel()
    val messages by chatViewModel.messages.collectAsStateWithLifecycle()
    val isThinking by chatViewModel.isThinking.collectAsStateWithLifecycle()
    val conversations by chatViewModel.conversations.collectAsStateWithLifecycle()

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val chatListState = rememberLazyListState()
    LaunchedEffect(messages, isThinking) {
        val count = messages.size + if (isThinking) 1 else 0
        if (count > 0) chatListState.animateScrollToItem(count - 1)
    }
    var input by rememberSaveable { mutableStateOf("") }
    var listening by remember { mutableStateOf(false) }
    var showAlarmPicker by rememberSaveable { mutableStateOf(false) }
    var showSearchDialog by rememberSaveable { mutableStateOf(false) }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    fun send(text: String) {
        if (text.isBlank() || isThinking) return
        keyboard?.hide()
        focusManager.clearFocus()
        chatViewModel.ask(text.trim())
        input = ""
    }

    // ---- Speech recognition (platform SpeechRecognizer API) ----
    val recognizer = remember {
        SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
    }
    DisposableEffect(Unit) {
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                listening = false
            }

            override fun onError(error: Int) {
                listening = false
                com.kai.app.voice.WakeWordService.resume()
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
                        -> "No te escuché, intenta de nuevo"
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "El micrófono está ocupado"
                    else -> "No pude escuchar. Reintenta."
                }
                toast(msg)
            }

            override fun onResults(results: Bundle?) {
                listening = false
                com.kai.app.voice.WakeWordService.resume()
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                if (text.isNullOrBlank()) toast("No te escuché, intenta de nuevo")
                else input = text
            }

            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose {
            recognizer.destroy()
            com.kai.app.voice.WakeWordService.resume()
        }
    }

    fun startSpeech() {
        if (listening) {
            recognizer.stopListening()
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            toast("Reconocimiento de voz no disponible en este equipo")
            return
        }
        com.kai.app.voice.WakeWordService.pause()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                container.prefs.ttsLanguage ?: java.util.Locale.getDefault().toLanguageTag(),
            )
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        listening = true
        runCatching { recognizer.startListening(intent) }.onFailure {
            listening = false
            com.kai.app.voice.WakeWordService.resume()
            toast("No se pudo iniciar el micrófono")
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted -> if (granted) startSpeech() else toast("Se necesita el permiso de micrófono") }

    fun startVoice() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) startSpeech() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    fun screenshotResult(result: NativeActions.ScreenshotResult): String = when (result) {
        NativeActions.ScreenshotResult.OK -> "Captura guardada en la Galería"
        NativeActions.ScreenshotResult.NEEDS_STORAGE_PERMISSION -> "Se necesita permiso de almacenamiento"
        NativeActions.ScreenshotResult.FAILED -> "No se pudo tomar la captura"
    }

    // ---- Screenshot storage permission (Android < 10) ----
    val storagePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) toast(screenshotResult(NativeActions.takeScreenshot(context)))
        else toast("Concede el permiso de almacenamiento para la captura")
    }

    // ---- Quick actions (drawer + side button) ----
    fun handleQuickAction(action: QuickAction) {
        when (action) {
            QuickAction.GREETING -> chatViewModel.systemReply(NativeActions.greetingText())
            QuickAction.TIME -> chatViewModel.systemReply(NativeActions.currentTimeText())
            QuickAction.BATTERY -> {
                val pct = NativeActions.batteryPct(context)
                chatViewModel.systemReply(if (pct >= 0) "La batería está al $pct%." else "No pude leer la batería.")
            }
            QuickAction.MUSIC -> {
                val started = container.musicPlayer.toggle()
                toast(if (started) "Reproduciendo música (toca de nuevo para detener)" else "Música detenida")
            }
            QuickAction.SCREENSHOT -> {
                val result = NativeActions.takeScreenshot(context)
                if (result == NativeActions.ScreenshotResult.NEEDS_STORAGE_PERMISSION &&
                    Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
                ) {
                    storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                } else {
                    toast(screenshotResult(result))
                }
            }
            QuickAction.AIRPLANE -> toast(NativeActions.toggleAirplaneMode(context))
            QuickAction.ALARM -> showAlarmPicker = true
            QuickAction.WEB -> showSearchDialog = true
            QuickAction.VOICE -> startVoice()
        }
    }

    fun runSideButton() {
        val action = container.prefs.sideButtonAction
        val mapped = when (action) {
            SideButtonAction.GREETING -> QuickAction.GREETING
            SideButtonAction.MUSIC -> QuickAction.MUSIC
            SideButtonAction.VOICE -> QuickAction.VOICE
            SideButtonAction.SCREENSHOT -> QuickAction.SCREENSHOT
            SideButtonAction.AIRPLANE -> QuickAction.AIRPLANE
            SideButtonAction.BATTERY -> QuickAction.BATTERY
            SideButtonAction.TIME -> QuickAction.TIME
        }
        handleQuickAction(mapped)
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = true,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = KaiSurface,
                drawerShape = RectangleShape,
                modifier = Modifier.width(320.dp),
            ) {
                DrawerContent(
                    onClose = { scope.launch { drawerState.close() } },
                    onSettings = {
                        scope.launch { drawerState.close() }
                        onOpenSettings()
                    },
                    onSignOut = onSignOut,
                    userEmail = userEmail,
                    conversations = conversations,
                    onNewConversation = {
                        chatViewModel.newConversation()
                        scope.launch { drawerState.close() }
                    },
                    onSelectConversation = { id ->
                        chatViewModel.selectConversation(id)
                        scope.launch { drawerState.close() }
                    },
                    onQuickAction = { action ->
                        scope.launch { drawerState.close() }
                        handleQuickAction(action)
                    },
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .background(KaiBackground),
        ) {
            ChatHeader(
                onMenu = { scope.launch { drawerState.open() } },
                onMinimize = { context.findActivity()?.moveTaskToBack(true) },
                onLongPressTitle = { runSideButton() },
            )

            if (messages.isNotEmpty() || isThinking) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    state = chatListState,
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(messages) { turn -> ChatBubble(turn) }
                    if (isThinking) {
                        item {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                ThinkingBubble()
                            }
                        }
                    }
                }
            }

            if (messages.isEmpty() && !isThinking) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("¿En qué te ayudo?", color = Color.White, style = MaterialTheme.typography.headlineMedium)
                    Text("Escribe o habla con Mimo", color = KaiTextMuted,
                        modifier = Modifier.padding(top = 8.dp, bottom = 28.dp))
                    SuggestionChip("Organizar mi día") { send("Ayúdame a organizar mi día") }
                    Spacer(Modifier.height(10.dp))
                    SuggestionChip("Explorar una idea") { send("Ayúdame a desarrollar una idea") }
                }
            }

            if (listening) {
                ListeningIndicator()
            }

            InputBar(
                busy = isThinking,
                value = input,
                onValueChange = { input = it },
                onSend = { send(input) },
                onVoice = { startVoice() },
            )
        }
    }

    if (showAlarmPicker) {
        val now = Calendar.getInstance()
        val state = rememberTimePickerState(
            initialHour = now.get(Calendar.HOUR_OF_DAY),
            initialMinute = now.get(Calendar.MINUTE),
        )
        AlertDialog(
            onDismissRequest = { showAlarmPicker = false },
            title = { Text("Configurar alarma", color = Color.White) },
            text = {
                Column {
                    TimePicker(state = state)
                    Text(
                        text = "Se abrirá la app de reloj del dispositivo.",
                        color = KaiTextMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showAlarmPicker = false
                    runCatching {
                        context.startActivity(NativeActions.alarmIntent(state.hour, state.minute))
                    }.onFailure { toast("No hay una app de reloj disponible") }
                }) { Text("Crear alarma", color = KaiBlue) }
            },
            dismissButton = {
                TextButton(onClick = { showAlarmPicker = false }) {
                    Text("Cancelar", color = KaiTextMuted)
                }
            },
            containerColor = KaiSurface,
        )
    }

    if (showSearchDialog) {
        var query by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSearchDialog = false },
            title = { Text("Buscar en la web", color = Color.White) },
            text = {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Qué buscas…", color = KaiTextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showSearchDialog = false
                    val q = query.trim()
                    runCatching {
                        context.startActivity(NativeActions.searchWebIntent(q.ifEmpty { "Mimo" }))
                    }.onFailure { toast("No hay un navegador disponible") }
                }) { Text("Buscar", color = KaiBlue) }
            },
            dismissButton = {
                TextButton(onClick = { showSearchDialog = false }) {
                    Text("Cancelar", color = KaiTextMuted)
                }
            },
            containerColor = KaiSurface,
        )
    }
}

@Composable
private fun ChatHeader(
    onMenu: () -> Unit,
    onMinimize: () -> Unit,
    onLongPressTitle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onMenu) {
            Icon(Icons.Filled.Menu, contentDescription = "Menú", tint = Color.White)
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .pointerInput(Unit) {
                    detectTapGestures(onLongPress = { onLongPressTitle() })
                }
                .clickable { },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(KaiOrange, CircleShape),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Mimo",
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
            )
        }
        IconButton(onClick = onMinimize) {
            Icon(Icons.Filled.Close, contentDescription = "Minimizar Mimo", tint = Color.White)
        }
    }
}

@Composable
private fun ListeningIndicator() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(Color(0xFFEF4444), CircleShape),
        )
        Text(
            text = "Escuchando… habla con Mimo",
            color = KaiTextMuted,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun ChatBubble(turn: ChatTurn) {
    val isUser = turn.role == ChatRole.USER
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            color = if (isUser) KaiBlue else KaiSurfaceVariant,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.widthIn(max = 340.dp),
        ) {
            Text(
                text = if (isUser) turn.text else com.kai.app.data.ai.AiErrors.chatText(turn.text),
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun ThinkingBubble() {
    Surface(
        color = KaiSurfaceVariant,
        shape = RoundedCornerShape(20.dp),
    ) {
        Text(
            text = "Mimo está pensando...",
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun InputBar(
    busy: Boolean,
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    onVoice: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
    ) {
        Surface(
            color = KaiSurfaceVariant,
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = "Escribirle a Mimo",
                            color = KaiTextMuted,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                        cursorBrush = SolidColor(KaiBlue),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { onSend() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                    )
                }

                IconButton(
                    enabled = !busy,
                    onClick = { if (value.isBlank()) onVoice() else onSend() },
                    modifier = Modifier.size(44.dp).background(KaiBlue, CircleShape),
                ) {
                    if (busy) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    else Icon(
                        imageVector = if (value.isBlank()) Icons.Filled.Mic else Icons.Filled.Send,
                        contentDescription = if (value.isBlank()) "Micrófono" else "Enviar",
                        tint = Color.White,
                    )
                }
            }
        }
    }
}

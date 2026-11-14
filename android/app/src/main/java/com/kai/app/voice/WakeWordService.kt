package com.kai.app.voice

import android.Manifest
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.*
import android.speech.*
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.kai.app.MainActivity
import com.kai.app.R
import com.kai.app.kaiContainer
import com.kai.app.ui.overlay.FloatingBubbleService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Explicit opt-in microphone foreground service; audio stays with the device recognizer. */
class WakeWordService : Service(), RecognitionListener {
    companion object {
        private const val ID = 1102
        private const val CHANNEL = "mimo_wake_word"
        private var active: WakeWordService? = null
        private val _status = MutableStateFlow("Desactivado")
        val status = _status.asStateFlow()
        fun localAvailable(context: Context): Boolean = Build.VERSION.SDK_INT >= 31 &&
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)
        fun supported(context: Context, allowSystem: Boolean = false): Boolean = localAvailable(context) ||
            (allowSystem && runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false))
        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, WakeWordService::class.java))
        }
        fun stop(context: Context) { context.stopService(Intent(context, WakeWordService::class.java)) }
        fun pause() { active?.apply { paused = true; handler.removeCallbacks(restart); recognizer?.cancel() } }
        fun resume() { active?.apply { paused = false; handler.removeCallbacks(restart); handler.postDelayed(restart, 700) } }
    }
    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var paused = false
    private var localMode = true
    private var awaitingCommand = false
    private var errors = 0
    private var suppressedSession = false
    private val restart = Runnable { listen() }
    private val expire = Runnable {
        if (awaitingCommand) {
            awaitingCommand = false
            _status.value = "Escuchando «Mimo» (${if (localMode) "local" else "motor del sistema"})"
            if (!kaiContainer.prefs.bubbleEnabled) FloatingBubbleService.stop(this)
        }
    }
    override fun onBind(intent: Intent?) = null
    override fun onCreate() {
        super.onCreate()
        active = this
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Activación por voz de Mimo", NotificationManager.IMPORTANCE_LOW))
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP") { kaiContainer.prefs.wakeWordEnabled = false; stopSelf(); return START_NOT_STICKY }
        if (!kaiContainer.prefs.wakeWordEnabled || !supported(this, kaiContainer.prefs.allowSystemWakeRecognition) ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED ||
            (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)) {
            fail("Activación local no disponible o sin permiso de micrófono")
            return START_NOT_STICKY
        }
        localMode = localAvailable(this)
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, Intent(this, WakeWordService::class.java).setAction("STOP"), PendingIntent.FLAG_IMMUTABLE)
        try {
            startForeground(ID, NotificationCompat.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(if (localMode) "Mimo: activación por voz local" else "Mimo: voz del sistema (puede usar Internet)")
                .setContentText("Micrófono activo. Di «Mimo». Puedes detenerlo aquí.")
                .setContentIntent(open).setOngoing(true).addAction(0, "Detener", stop).build())
            if (recognizer == null) {
                recognizer = (if (localMode && Build.VERSION.SDK_INT >= 31) SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
                    else SpeechRecognizer.createSpeechRecognizer(this)).also { it.setRecognitionListener(this) }
                listen()
            }
        } catch (_: Exception) { fail("No se pudo iniciar el reconocimiento local. Abre Ajustes de Mimo.") }
        return START_NOT_STICKY
    }
    private fun listen() {
        if (paused || !kaiContainer.prefs.wakeWordEnabled) return
        if (kaiContainer.tts.isSpeaking) {
            handler.removeCallbacks(restart); handler.postDelayed(restart, 500)
            return
        }
        suppressedSession = false
        _status.value = if (awaitingCommand) "Dime qué necesitas…" else "Escuchando «Mimo» (${if (localMode) "local" else "motor del sistema"})"
        try {
            recognizer?.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, kaiContainer.prefs.ttsLanguage ?: "es")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            })
        } catch (_: Exception) { fail("El motor de voz local no pudo comenzar a escuchar") }
    }
    private fun process(text: String, final: Boolean) {
        if (kaiContainer.tts.isSpeaking) suppressedSession = true
        if (paused || suppressedSession) return
        val phrase = WakePhrase.parse(text)
        if (!awaitingCommand && !phrase.detected) return
        if (!awaitingCommand) {
            awaitingCommand = true
            _status.value = "Dime qué necesitas…"
            handler.removeCallbacks(expire)
            handler.postDelayed(expire, 12000)
            if (!FloatingBubbleService.show(this, "", false)) {
                fail("Android no permitió abrir el panel de Mimo. Revisa el permiso de mostrar sobre otras apps.")
                return
            }
        }
        val command = if (phrase.detected) phrase.command else text.trim()
        if (final && command.isNotBlank()) {
            awaitingCommand = false
            handler.removeCallbacks(expire)
            FloatingBubbleService.show(this, command, true)
        } else if (command.isNotBlank()) FloatingBubbleService.show(this, command, false)
    }
    override fun onResults(results: Bundle?) {
        errors = 0
        results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { process(it, true) }
        handler.removeCallbacks(restart); handler.postDelayed(restart, 700)
    }
    override fun onPartialResults(results: Bundle?) {
        results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { process(it, false) }
    }
    override fun onError(error: Int) {
        if (paused) return
        if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS || error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED || error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE) {
            fail("El motor de voz necesita permiso de micrófono o un idioma español compatible")
            return
        }
        if (error != SpeechRecognizer.ERROR_NO_MATCH && error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) errors++
        if (errors >= 5) { fail("El reconocimiento local no está disponible de forma estable; vuelve a activarlo desde Ajustes"); return }
        handler.removeCallbacks(restart); handler.postDelayed(restart, if (errors > 0) 2000 else 700)
    }
    private fun fail(reason: String) {
        _status.value = reason
        android.widget.Toast.makeText(this, reason, android.widget.Toast.LENGTH_LONG).show()
        kaiContainer.prefs.wakeWordEnabled = false
        stopSelf()
    }
    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        paused = true
        recognizer?.cancel(); recognizer?.destroy(); recognizer = null
        if (active === this) active = null
        if (kaiContainer.prefs.wakeWordEnabled) _status.value = "Escucha detenida por Android; abre Mimo para reactivarla"
        else if (_status.value.startsWith("Escuchando") || _status.value.startsWith("Dime")) _status.value = "Desactivado"
        super.onDestroy()
    }
    override fun onReadyForSpeech(params: Bundle?) {}
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onEvent(eventType: Int, params: Bundle?) {}
}

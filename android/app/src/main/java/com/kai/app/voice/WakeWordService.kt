package com.kai.app.voice

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.kai.app.MainActivity
import com.kai.app.R
import com.kai.app.kaiContainer
import com.kai.app.ui.overlay.FloatingBubbleService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class WakeWordService : Service() {
    companion object {
        private const val ID = 1102
        private const val CHANNEL = "mimo_wake_word"
        private const val STOP = "com.kai.app.STOP_WAKE"
        private var active: WakeWordService? = null
        private val microphoneHolds = mutableSetOf<Any>()
        private val _status = MutableStateFlow("Desactivado")
        val status = _status.asStateFlow()

        fun localAvailable(context: Context): Boolean = Build.VERSION.SDK_INT >= 31 &&
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)

        fun supported(context: Context, allowSystem: Boolean = false): Boolean =
            localAvailable(context) || (allowSystem && SpeechRecognizer.isRecognitionAvailable(context))

        /** Called from the visible activity so Android can start both foreground services. */
        fun start(context: Context) {
            FloatingBubbleService.start(context)
            ContextCompat.startForegroundService(context, Intent(context, WakeWordService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, WakeWordService::class.java))
        }

        fun pause(owner: Any) {
            if (microphoneHolds.add(owner) && microphoneHolds.size == 1) active?.pauseRecognition()
        }

        fun resume(owner: Any) {
            if (microphoneHolds.remove(owner) && microphoneHolds.isEmpty()) active?.scheduleListen()
        }

        fun cancelCommand() {
            active?.cancelPendingUtterance()
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val commands = WakeCommandSession()
    private var recognizer: SpeechRecognizer? = null
    private var localMode = true
    private var errors = 0
    private var started = false
    private val restart = Runnable { listen() }
    private val expire = Runnable {
        clearCommand()
        FloatingBubbleService.dismissWakePreview()
        if (started) _status.value = idleStatus()
    }

    override fun onBind(intent: Intent?) = null

    override fun onCreate() {
        super.onCreate()
        active = this
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, "Activación por voz de Mimo", NotificationManager.IMPORTANCE_LOW),
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prefs = kaiContainer.prefs
        if (intent?.action == STOP) {
            prefs.wakeWordEnabled = false
            stopSelf()
            return START_NOT_STICKY
        }
        if (!prefs.wakeWordEnabled) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!Settings.canDrawOverlays(this) ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED ||
            (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
        ) {
            fail("Concede micrófono, notificaciones y permiso para mostrar Mimo sobre otras apps.")
            return START_NOT_STICKY
        }
        if (started) return START_NOT_STICKY
        if (!supported(this, prefs.allowSystemWakeRecognition)) {
            fail("No hay un motor de voz compatible. Revisa las opciones en Ajustes de Mimo.")
            return START_NOT_STICKY
        }
        localMode = localAvailable(this)
        try {
            startForeground(ID, notification())
            started = true
            scheduleListen()
        } catch (_: Exception) {
            fail("Android no permitió iniciar la escucha. Vuelve a activar la voz desde Mimo.")
        }
        return START_NOT_STICKY
    }

    private fun notification() = NotificationCompat.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(if (localMode) "Mimo escucha en el dispositivo" else "Mimo escucha con el motor del sistema")
        .setContentText("Di «Mimo, haz esto». Puedes detener la escucha aquí.")
        .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
        .addAction(0, "Detener", PendingIntent.getService(this, 1, Intent(this, WakeWordService::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE))
        .setOngoing(true)
        .build()

    private fun idleStatus(): String = if (localMode) "Escuchando «Mimo» en el dispositivo" else "Escuchando «Mimo» con el motor del sistema"

    private fun scheduleListen(delay: Long = 500) {
        handler.removeCallbacks(restart)
        if (started && microphoneHolds.isEmpty()) handler.postDelayed(restart, delay)
    }

    private fun listen() {
        if (!started || microphoneHolds.isNotEmpty()) return
        if (kaiContainer.tts.isSpeaking) {
            scheduleListen()
            return
        }
        _status.value = if (commands.awaitingCommand) "Dime qué necesitas…" else idleStatus()
        try {
            val session = recognizer ?: createRecognizer().also { recognizer = it }
            session.startListening(speechIntent(kaiContainer.prefs.ttsLanguage, localMode, partial = true))
        } catch (_: Exception) {
            recognitionError(SpeechRecognizer.ERROR_CLIENT)
        }
    }

    private fun createRecognizer(): SpeechRecognizer {
        val session = if (localMode && Build.VERSION.SDK_INT >= 31) SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
        else SpeechRecognizer.createSpeechRecognizer(this)
        session.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                if (session !== recognizer) return
                errors = 0
                accept(results.transcript(), final = true)
                scheduleListen()
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (session === recognizer) accept(partialResults.transcript(), final = false)
            }

            override fun onError(error: Int) {
                if (session === recognizer) recognitionError(error)
            }

            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        return session
    }

    private fun accept(text: String, final: Boolean) {
        if (microphoneHolds.isNotEmpty() || kaiContainer.tts.isSpeaking) return
        when (val update = commands.transcript(text, final)) {
            is WakeCommandSession.Update.Preview -> {
                _status.value = "Dime qué necesitas…"
                show(update.text, submit = false)
            }
            WakeCommandSession.Update.AwaitCommand -> {
                _status.value = "Dime qué necesitas…"
                show("", submit = false)
                handler.removeCallbacks(expire)
                handler.postDelayed(expire, 12_000)
            }
            is WakeCommandSession.Update.Send -> {
                handler.removeCallbacks(expire)
                show(update.text, submit = true)
            }
            WakeCommandSession.Update.Dismiss -> FloatingBubbleService.dismissWakePreview()
            null -> Unit
        }
    }

    private fun show(text: String, submit: Boolean) {
        if (!FloatingBubbleService.showWake(text, submit)) {
            fail("No se pudo abrir el panel. Revisa el permiso para mostrar Mimo sobre otras apps y reactiva la voz.")
        }
    }

    private fun recognitionError(error: Int) {
        if (commands.utteranceFailed() == WakeCommandSession.Update.Dismiss) FloatingBubbleService.dismissWakePreview()
        if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
            fail("Mimo necesita permiso de micrófono para escuchar la palabra de activación.")
            return
        }
        val languageError = error in setOf(SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE)
        if (error != SpeechRecognizer.ERROR_NO_MATCH && error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) errors++
        if (languageError || errors >= 4) {
            if (localMode && kaiContainer.prefs.allowSystemWakeRecognition && SpeechRecognizer.isRecognitionAvailable(this)) {
                destroyRecognizer()
                localMode = false
                errors = 0
                getSystemService(NotificationManager::class.java).notify(ID, notification())
                scheduleListen()
            } else {
                fail("El motor de voz no está disponible. Revisa el idioma o activa la alternativa del sistema.")
            }
            return
        }
        if (errors > 0) destroyRecognizer()
        scheduleListen(if (errors > 0) 1_500 else 500)
    }

    private fun clearCommand() {
        handler.removeCallbacks(expire)
        commands.reset()
    }

    private fun cancelPendingUtterance() {
        clearCommand()
        destroyRecognizer()
        scheduleListen()
    }

    private fun pauseRecognition() {
        clearCommand()
        handler.removeCallbacks(restart)
        destroyRecognizer()
    }

    private fun destroyRecognizer() {
        val session = recognizer
        recognizer = null
        runCatching { session?.destroy() }
    }

    private fun fail(reason: String) {
        _status.value = reason
        Toast.makeText(this, reason, Toast.LENGTH_LONG).show()
        kaiContainer.prefs.wakeWordEnabled = false
        started = false
        stopSelf()
    }

    override fun onDestroy() {
        started = false
        handler.removeCallbacksAndMessages(null)
        destroyRecognizer()
        if (active === this) active = null
        val prefs = kaiContainer.prefs
        FloatingBubbleService.stop(this)
        if (prefs.wakeWordEnabled) _status.value = "Escucha detenida por Android. Abre Mimo para reactivarla."
        else if (_status.value.startsWith("Escuchando") || _status.value.startsWith("Dime")) _status.value = "Desactivado"
        super.onDestroy()
    }
}

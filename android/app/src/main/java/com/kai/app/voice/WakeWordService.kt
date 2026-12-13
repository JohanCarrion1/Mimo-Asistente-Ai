package com.kai.app.voice

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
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
    data class Recovery(val offerSystem: Boolean, val spanishModel: String?)

    companion object {
        private const val ID = 1102
        private const val CHANNEL = "mimo_wake_word"
        private const val STOP = "com.kai.app.STOP_WAKE"
        private const val USE_SYSTEM = "com.kai.app.WAKE_SYSTEM"
        private var active: WakeWordService? = null
        private val microphoneHolds = mutableSetOf<Any>()
        private val _status = MutableStateFlow("Desactivado")
        val status = _status.asStateFlow()
        private val _recovery = MutableStateFlow<Recovery?>(null)
        val recovery = _recovery.asStateFlow()

        fun localAvailable(context: Context): Boolean = Build.VERSION.SDK_INT >= 31 &&
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)

        fun systemAvailable(context: Context): Boolean =
            runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)

        fun supported(context: Context, allowSystem: Boolean = false): Boolean =
            localAvailable(context) || (allowSystem && systemAvailable(context))

        fun explainUnavailable(context: Context) {
            _recovery.value = Recovery(systemAvailable(context), null)
            _status.value = if (systemAvailable(context)) "No hay un motor local. Puedes probar el motor del sistema."
            else "Android no tiene un servicio de reconocimiento de voz habilitado."
        }

        /** Called from the visible activity so Android can start both foreground services. */
        fun start(context: Context, useSystem: Boolean = false) {
            if (active?.started == true && !useSystem) return
            _recovery.value = null
            _status.value = "Preparando la escucha en español…"
            FloatingBubbleService.start(context)
            ContextCompat.startForegroundService(context, Intent(context, WakeWordService::class.java).apply {
                if (useSystem) action = USE_SYSTEM
            })
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, WakeWordService::class.java))
        }

        fun revokeSystemFallback() {
            active?.apply {
                if (!started || localMode) return
                if (localAvailable(this)) configureEngine(local = true)
                else failVoice("La escucha con el motor del sistema se desactivó en Ajustes.")
            }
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
    private var languages = emptyList<String>()
    private var languageIndex = 0
    private val language get() = languages[languageIndex]
    private var systemEngine: ComponentName? = null
    private var downloadableSpanish: String? = null
    private var probing = false
    private val probeTimeout = Runnable { finishProbe() }
    private val startupTimeout = Runnable { recognitionError(SpeechRecognizer.ERROR_CLIENT) }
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
            _status.value = "Desactivado"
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
        val useSystem = prefs.allowSystemWakeRecognition && intent?.action == USE_SYSTEM && systemAvailable(this)
        if (started) {
            if (useSystem && localMode) configureEngine(local = false)
            return START_NOT_STICKY
        }
        if (!supported(this, prefs.allowSystemWakeRecognition)) {
            explainUnavailable(this)
            prefs.wakeWordEnabled = false
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            localMode = !useSystem && localAvailable(this)
            startForeground(ID, notification())
            started = true
            configureEngine(localMode)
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

    private fun idleStatus(): String =
        "Escuchando «Mimo» en español ($language, ${if (localMode) "local" else "motor del sistema"})"

    private fun configureEngine(local: Boolean, component: ComponentName? = null) {
        destroyRecognizer()
        localMode = local
        if (local) checkedLocalLanguages = false
        systemEngine = component
        errors = 0
        val prefs = kaiContainer.prefs
        val lastWorking = if (local) prefs.localWakeLanguage else prefs.systemWakeLanguage
        languages = WakeLanguages.candidates(resources.configuration.locales[0], lastWorking)
        languageIndex = 0
        _status.value = "Preparando la escucha en español…"
        getSystemService(NotificationManager::class.java).notify(ID, notification())
        scheduleListen(0)
    }

    private fun scheduleListen(delay: Long = 350) {
        handler.removeCallbacks(restart)
        if (started && microphoneHolds.isEmpty()) handler.postDelayed(restart, delay)
    }

    private fun listen() {
        if (!started || microphoneHolds.isNotEmpty() || probing) return
        if (kaiContainer.tts.isSpeaking) {
            scheduleListen()
            return
        }
        try {
            val existing = recognizer
            val session = existing ?: createRecognizer().also { recognizer = it }
            if (existing == null && localMode && languageIndex == 0 && Build.VERSION.SDK_INT >= 33 && !checkedLocalLanguages) {
                checkLocalLanguages(session)
                return
            }
            handler.removeCallbacks(startupTimeout)
            handler.postDelayed(startupTimeout, 6_000)
            session.startListening(wakeIntent())
        } catch (_: Exception) {
            recognitionError(SpeechRecognizer.ERROR_CLIENT)
        }
    }

    private var checkedLocalLanguages = false

    @androidx.annotation.RequiresApi(33)
    private fun checkLocalLanguages(session: SpeechRecognizer) {
        checkedLocalLanguages = true
        probing = true
        handler.postDelayed(probeTimeout, 1_500)
        try {
            session.checkRecognitionSupport(wakeIntent(), mainExecutor, object : RecognitionSupportCallback {
                override fun onSupportResult(support: RecognitionSupport) {
                    if (recognizer !== session || !probing) return
                    val installed = WakeLanguages.installedFirst(support.installedOnDeviceLanguages, languages)
                    val downloadable = WakeLanguages.installedFirst(
                        support.pendingOnDeviceLanguages + support.supportedOnDeviceLanguages, languages,
                    )
                    downloadableSpanish = downloadable.firstOrNull()
                    if (installed.isNotEmpty()) languages = installed
                    else if (downloadableSpanish != null) {
                        finishProbe(startListening = false)
                        if (!trySystem()) failVoice("Falta un modelo local de español para la escucha.")
                        return
                    }
                    finishProbe()
                }

                override fun onError(error: Int) {
                    if (recognizer === session) finishProbe()
                }
            })
        } catch (_: Exception) {
            finishProbe()
        }
    }

    private fun finishProbe(startListening: Boolean = true) {
        if (!probing) return
        probing = false
        handler.removeCallbacks(probeTimeout)
        if (startListening) scheduleListen(0)
    }

    private fun wakeIntent() = speechIntent(language, localMode, partial = true)

    private fun createRecognizer(): SpeechRecognizer {
        val session = if (localMode && Build.VERSION.SDK_INT >= 31) SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
        else SpeechRecognizer.createSpeechRecognizer(this, systemEngine)
        session.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                if (session !== recognizer) return
                handler.removeCallbacks(startupTimeout)
                errors = 0
                accept(results.transcript(), final = true)
                scheduleListen()
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (session !== recognizer) return
                handler.removeCallbacks(startupTimeout)
                accept(partialResults.transcript(), final = false)
            }

            override fun onError(error: Int) {
                if (session === recognizer) recognitionError(error)
            }

            override fun onReadyForSpeech(params: Bundle?) {
                if (session !== recognizer || microphoneHolds.isNotEmpty()) return
                handler.removeCallbacks(startupTimeout)
                val prefs = kaiContainer.prefs
                if (localMode) prefs.localWakeLanguage = language else prefs.systemWakeLanguage = language
                if (!commands.awaitingCommand) _status.value = idleStatus()
            }
            override fun onBeginningOfSpeech() {
                if (session === recognizer) handler.removeCallbacks(startupTimeout)
            }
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
        handler.removeCallbacks(startupTimeout)
        if (commands.utteranceFailed() == WakeCommandSession.Update.Dismiss) FloatingBubbleService.dismissWakePreview()
        when (error) {
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                fail("Mimo necesita permiso de micrófono para escuchar la palabra de activación.")
                return
            }
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                errors = 0
                scheduleListen()
                return
            }
            SpeechRecognizer.ERROR_TOO_MANY_REQUESTS -> {
                _status.value = "El motor limitó la escucha. Mimo volverá a intentarlo en unos segundos."
                destroyRecognizer()
                scheduleListen(12_000)
                return
            }
        }
        val languageError = error in setOf(SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE)
        if (localMode && error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE && downloadableSpanish == null) {
            downloadableSpanish = language.takeIf { Build.VERSION.SDK_INT >= 33 }
        }
        errors++
        destroyRecognizer()
        if (!languageError && errors >= 2 && localMode && trySystem()) return
        if (languageError || errors >= 2) {
            if (languageIndex < languages.lastIndex) {
                languageIndex++
                errors = 0
                _status.value = "Probando español ($language)…"
                scheduleListen(200)
                return
            }
            if (trySystem()) return
            failVoice(if (languageError) "El servicio no pudo reconocer español." else "El servicio de voz se interrumpió al iniciar.")
            return
        }
        scheduleListen(600)
    }

    private fun trySystem(): Boolean {
        if (!kaiContainer.prefs.allowSystemWakeRecognition || !systemAvailable(this)) return false
        if (localMode) {
            configureEngine(local = false)
            return true
        }
        if (systemEngine != null) return false
        val defaultComponent = Settings.Secure.getString(contentResolver, "voice_recognition_service")
            ?.let(ComponentName::unflattenFromString)
        val alternative = packageManager.queryIntentServices(Intent(RecognitionService.SERVICE_INTERFACE), 0)
            .map { ComponentName(it.serviceInfo.packageName, it.serviceInfo.name) }
            .firstOrNull { it != defaultComponent } ?: return false
        configureEngine(local = false, component = alternative)
        return true
    }

    private fun failVoice(reason: String) {
        val offerSystem = localMode && systemAvailable(this) && !kaiContainer.prefs.allowSystemWakeRecognition
        _recovery.value = Recovery(offerSystem, downloadableSpanish)
        fail(reason)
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
        handler.removeCallbacks(startupTimeout)
        finishProbe(startListening = false)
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

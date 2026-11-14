package com.kai.app

import android.app.Application
import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.kai.app.data.ai.GeminiService
import com.kai.app.data.auth.AuthRepository
import com.kai.app.data.local.ConversationRepository
import com.kai.app.data.local.KaiDatabase
import com.kai.app.data.prefs.KaiPreferences
import com.kai.app.data.prefs.ThemeController
import com.kai.app.util.MusicPlayer
import com.kai.app.util.NotificationHelper
import com.kai.app.util.TextToSpeechHelper

/**
 * Mirrors src/firebase.ts: Firebase is configured manually from BuildConfig
 * values (sourced from android/local.properties) instead of google-services.json.
 */
class KaiApplication : Application() {

    lateinit var container: KaiContainer
        private set

    override fun onCreate() {
        super.onCreate()
        initializeFirebase()
        container = KaiContainer(this)
    }

    private fun initializeFirebase() {
        if (FirebaseApp.getApps(this).isNotEmpty()) return
        if (BuildConfig.FIREBASE_API_KEY.isBlank() || BuildConfig.FIREBASE_APP_ID.isBlank()) {
            // Sin android/local.properties la app funciona igual: login con el
            // correo de prueba y API de Gemini pegada en el login.
            return
        }
        val options = FirebaseOptions.Builder()
            .setApiKey(BuildConfig.FIREBASE_API_KEY)
            .setApplicationId(BuildConfig.FIREBASE_APP_ID)
            .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
            .setStorageBucket(BuildConfig.FIREBASE_STORAGE_BUCKET)
            .setGcmSenderId(BuildConfig.FIREBASE_MESSAGING_SENDER_ID)
            .build()
        FirebaseApp.initializeApp(this, options)
    }
}

/** Simple service locator replacing the web app's module-level singletons. */
class KaiContainer(application: Application) {
    val screenAgent = com.kai.app.agent.ScreenAgent(application)
    val prefs: KaiPreferences = KaiPreferences(application)
    val themeController: ThemeController = ThemeController(prefs)
    val authRepository: AuthRepository = AuthRepository()
    val geminiService: GeminiService = GeminiService(prefs)
    val notifications: NotificationHelper = NotificationHelper(application)
    val tts: TextToSpeechHelper = TextToSpeechHelper(application, prefs)
    val musicPlayer: MusicPlayer = MusicPlayer(application)
    val conversationRepository: ConversationRepository =
        ConversationRepository(KaiDatabase.get(application).chatDao())
}

val Context.kaiContainer: KaiContainer
    get() = (applicationContext as KaiApplication).container


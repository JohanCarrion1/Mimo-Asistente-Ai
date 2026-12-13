package com.kai.app

import android.app.Application
import android.content.Context
import com.kai.app.data.ai.GeminiService
import com.kai.app.data.local.ConversationRepository
import com.kai.app.data.local.KaiDatabase
import com.kai.app.data.prefs.KaiPreferences
import com.kai.app.data.prefs.ThemeController
import com.kai.app.util.MusicPlayer
import com.kai.app.util.NotificationHelper
import com.kai.app.util.TextToSpeechHelper

class KaiApplication : Application() {

    lateinit var container: KaiContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = KaiContainer(this)
    }
}

/** Simple service locator replacing the web app's module-level singletons. */
class KaiContainer(application: Application) {
    val screenAgent = com.kai.app.agent.ScreenAgent(application)
    val prefs: KaiPreferences = KaiPreferences(application)
    val themeController: ThemeController = ThemeController(prefs)
    val geminiService: GeminiService = GeminiService(prefs)
    val notifications: NotificationHelper = NotificationHelper(application)
    val tts: TextToSpeechHelper = TextToSpeechHelper(application, prefs)
    val musicPlayer: MusicPlayer = MusicPlayer(application)
    val conversationRepository: ConversationRepository =
        ConversationRepository(KaiDatabase.get(application).chatDao())
}

val Context.kaiContainer: KaiContainer
    get() = (applicationContext as KaiApplication).container


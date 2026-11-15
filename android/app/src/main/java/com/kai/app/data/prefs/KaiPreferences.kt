package com.kai.app.data.prefs

import android.content.Context
import androidx.core.content.edit
import com.kai.app.data.ai.GeminiService
import com.kai.app.data.auth.SessionRestoration

/** What the (simulated) side button does when long-pressed on the Kai header. */
enum class SideButtonAction(val label: String) {
    GREETING("Saludo inicial"),
    MUSIC("Encender música"),
    VOICE("Activar voz"),
    SCREENSHOT("Tomar captura"),
    AIRPLANE("Modo avión"),
    BATTERY("Nivel de batería"),
    TIME("Hora actual"),
}

/** Light/dark preference for the whole app. */
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    ;

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: DARK
    }
}

/**
 * Replaces the web app's localStorage/sessionStorage flags:
 *  - `kai_last_user`           -> [lastUser]
 *  - `kai_onboarding_done`     -> [onboardingDone]
 *  - `kai_google_redirect_pending` -> [googleRedirectPending]
 *
 * Also stores the native-only settings: theme, AI configuration, notification
 * and haptic toggles and the active conversation id.
 */
class KaiPreferences(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var lastUser: String?
        get() = prefs.getString(KEY_LAST_USER, null)
        set(value) = prefs.edit { if (value == null) remove(KEY_LAST_USER) else putString(KEY_LAST_USER, value) }

    val isGuestSession: Boolean
        get() = prefs.getBoolean(KEY_GUEST_SESSION, lastUser == SessionRestoration.GUEST_EMAIL)

    fun rememberGuestSession() = prefs.edit(commit = true) {
        putBoolean(KEY_GUEST_SESSION, true)
        putString(KEY_LAST_USER, SessionRestoration.GUEST_EMAIL)
        putBoolean(KEY_ONBOARDING_DONE, true)
        putString(KEY_USER_NAME, "Invitado")
    }

    fun rememberAuthenticatedUser(userId: String) = prefs.edit(commit = true) {
        putBoolean(KEY_GUEST_SESSION, false)
        putString(KEY_LAST_USER, userId)
    }

    var onboardingDone: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_DONE, false)
        set(value) = prefs.edit { putBoolean(KEY_ONBOARDING_DONE, value) }

    var googleRedirectPending: Boolean
        get() = prefs.getBoolean(KEY_GOOGLE_REDIRECT_PENDING, false)
        set(value) = prefs.edit { putBoolean(KEY_GOOGLE_REDIRECT_PENDING, value) }

    var themeMode: ThemeMode
        get() = ThemeMode.fromKey(prefs.getString(KEY_THEME_MODE, null))
        set(value) = prefs.edit { putString(KEY_THEME_MODE, value.name) }

    /** Mirrors the web app's default Gemini model. Falls back when the stored
     * model was retired (e.g. gemini-2.0-flash no longer exists). */
    var aiModel: String
        get() = prefs.getString(KEY_AI_MODEL, null)
            ?.takeIf { it in GeminiService.AVAILABLE_MODELS }
            ?: DEFAULT_MODEL
        set(value) = prefs.edit { putString(KEY_AI_MODEL, value) }

    /** Mirrors the web app's default temperature (0.8). */
    var aiProtocol: String
        get() = if (aiProvider == "custom") prefs.getString("protocol:custom", "openai")
            ?.takeIf { it in setOf("openai", "gemini", "anthropic") } ?: "openai"
            else when (aiProvider) { "gemini" -> "gemini"; "anthropic" -> "anthropic"; else -> "openai" }
        set(value) { if (aiProvider == "custom" && value in setOf("openai", "gemini", "anthropic")) prefs.edit { putString("protocol:custom", value) } }

    var providerModel: String
        get() = prefs.getString("model:$aiProvider", null).orEmpty()
        set(value) = prefs.edit { putString("model:$aiProvider", value.trim()) }

    var providerEndpoint: String
        get() = prefs.getString("endpoint:$aiProvider", null).orEmpty()
        set(value) = prefs.edit { putString("endpoint:$aiProvider", value.trim()) }

    var screenAgentEnabled: Boolean
        get() = prefs.getBoolean("screen_agent_enabled", false)
        set(value) = prefs.edit { putBoolean("screen_agent_enabled", value) }

    var aiTemperature: Float
        get() = prefs.getFloat(KEY_AI_TEMPERATURE, DEFAULT_TEMPERATURE)
        set(value) = prefs.edit { putFloat(KEY_AI_TEMPERATURE, value.coerceIn(0f, 2f)) }

    /** API de Gemini pegada en el login; se guarda solo en este teléfono y
     *  sobrevive al cierre de sesión. */
    var geminiApiKey: String
        get() {
            migrateApiKey()
            return prefs.getString("$KEY_GEMINI_API_KEY:$aiProvider", null)?.trim().orEmpty()
        }
        set(value) {
            migrateApiKey()
            prefs.edit { putString("$KEY_GEMINI_API_KEY:$aiProvider", value.trim()) }
        }

    private fun migrateApiKey() {
        val legacy = prefs.getString(KEY_GEMINI_API_KEY, null) ?: return
        prefs.edit {
            putString("$KEY_GEMINI_API_KEY:$aiProvider", legacy)
            remove(KEY_GEMINI_API_KEY)
        }
    }

    /** Proveedor de IA elegido en el login: "gemini", "openrouter" o "mistral". */
    var aiProvider: String
        get() = prefs.getString(KEY_AI_PROVIDER, null)?.takeIf { it in GeminiService.PROVIDERS }
            ?: GeminiService.DEFAULT_PROVIDER
        set(value) {
            migrateApiKey()
            prefs.edit { putString(KEY_AI_PROVIDER, value) }
        }

    var notificationsEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIFICATIONS, true)
        set(value) = prefs.edit { putBoolean(KEY_NOTIFICATIONS, value) }

    var hapticsEnabled: Boolean
        get() = prefs.getBoolean(KEY_HAPTICS, true)
        set(value) = prefs.edit { putBoolean(KEY_HAPTICS, value) }

    /** Voice settings, native additions to the web app's SettingsScreen. */
    var soundResponses: Boolean
        get() = prefs.getBoolean(KEY_SOUND_RESPONSES, true)
        set(value) = prefs.edit { putBoolean(KEY_SOUND_RESPONSES, value) }

    var useWhileLocked: Boolean
        get() = prefs.getBoolean(KEY_USE_WHILE_LOCKED, true)
        set(value) = prefs.edit { putBoolean(KEY_USE_WHILE_LOCKED, value) }

    var fullVoiceResponses: Boolean
        get() = prefs.getBoolean(KEY_FULL_VOICE_RESPONSES, true)
        set(value) = prefs.edit { putBoolean(KEY_FULL_VOICE_RESPONSES, value) }

    var receiveNews: Boolean
        get() = prefs.getBoolean(KEY_RECEIVE_NEWS, false)
        set(value) = prefs.edit { putBoolean(KEY_RECEIVE_NEWS, value) }

    /** TTS language (BCP-47 tag). null = system language. */
    var ttsLanguage: String?
        get() = prefs.getString(KEY_TTS_LANGUAGE, null)
        set(value) = prefs.edit { if (value == null) remove(KEY_TTS_LANGUAGE) else putString(KEY_TTS_LANGUAGE, value) }

    var ttsPitch: Float
        get() = prefs.getFloat(KEY_TTS_PITCH, 1.0f)
        set(value) = prefs.edit { putFloat(KEY_TTS_PITCH, value.coerceIn(0.5f, 2f)) }

    var sideButtonAction: SideButtonAction
        get() = SideButtonAction.entries.firstOrNull {
            it.name == prefs.getString(KEY_SIDE_BUTTON, null)
        } ?: SideButtonAction.GREETING
        set(value) = prefs.edit { putString(KEY_SIDE_BUTTON, value.name) }

    /** Id of the conversation currently being shown; -1 means "none yet". */
    var lastConversationId: Long
        get() = prefs.getLong(KEY_LAST_CONVERSATION, -1L)
        set(value) = prefs.edit { putLong(KEY_LAST_CONVERSATION, value) }

    /** Floating Bixby-style bubble: enabled flag + normalized anchor position. */
    var bubbleEnabled: Boolean
        get() = prefs.getBoolean("bubble_always_visible_opt_in_v2", false)
        set(value) = prefs.edit { putBoolean("bubble_always_visible_opt_in_v2", value) }

    var allowSystemWakeRecognition: Boolean
        get() = prefs.getBoolean("wake_allow_system_recognizer", false)
        set(value) = prefs.edit { putBoolean("wake_allow_system_recognizer", value) }

    var wakeWordEnabled: Boolean
        get() = prefs.getBoolean("wake_word_enabled", false)
        set(value) = prefs.edit { putBoolean("wake_word_enabled", value) }

    var bubbleX: Float
        get() = prefs.getFloat(KEY_BUBBLE_X, DEFAULT_BUBBLE_X)
        set(value) = prefs.edit { putFloat(KEY_BUBBLE_X, value.coerceIn(0f, 1f)) }

    var bubbleY: Float
        get() = prefs.getFloat(KEY_BUBBLE_Y, DEFAULT_BUBBLE_Y)
        set(value) = prefs.edit { putFloat(KEY_BUBBLE_Y, value.coerceIn(0f, 1f)) }

    /** Set once the user has been asked for the overlay permission. */
    var overlayPermissionPrompted: Boolean
        get() = prefs.getBoolean(KEY_OVERLAY_PERMISSION_PROMPTED, false)
        set(value) = prefs.edit { putBoolean(KEY_OVERLAY_PERMISSION_PROMPTED, value) }

    var userName: String?
        get() = prefs.getString(KEY_USER_NAME, null)
        set(value) = prefs.edit { if (value == null) remove(KEY_USER_NAME) else putString(KEY_USER_NAME, value) }

    fun clearOnboarding() = prefs.edit { remove(KEY_ONBOARDING_DONE) }

    fun clearSession() = prefs.edit(commit = true) {
        putBoolean(KEY_GUEST_SESSION, false)
        remove(KEY_LAST_USER)
        remove(KEY_ONBOARDING_DONE)
        remove(KEY_GOOGLE_REDIRECT_PENDING)
        remove(KEY_LAST_CONVERSATION)
        remove(KEY_USER_NAME)
    }

    companion object {
        private const val PREFS_NAME = "kai_prefs"
        private const val KEY_GUEST_SESSION = "kai_guest_session"
        private const val KEY_LAST_USER = "kai_last_user"
        private const val KEY_ONBOARDING_DONE = "kai_onboarding_done"
        private const val KEY_GOOGLE_REDIRECT_PENDING = "kai_google_redirect_pending"
        private const val KEY_THEME_MODE = "kai_theme_mode"
        private const val KEY_AI_MODEL = "kai_ai_model"
        private const val KEY_AI_TEMPERATURE = "kai_ai_temperature"
        private const val KEY_GEMINI_API_KEY = "kai_gemini_api_key"
        private const val KEY_AI_PROVIDER = "kai_ai_provider"
        private const val KEY_NOTIFICATIONS = "kai_notifications"
        private const val KEY_HAPTICS = "kai_haptics"
        private const val KEY_LAST_CONVERSATION = "kai_last_conversation"
        private const val KEY_USER_NAME = "kai_user_name"
        private const val KEY_SOUND_RESPONSES = "kai_sound_responses"
        private const val KEY_USE_WHILE_LOCKED = "kai_use_while_locked"
        private const val KEY_FULL_VOICE_RESPONSES = "kai_full_voice_responses"
        private const val KEY_RECEIVE_NEWS = "kai_receive_news"
        private const val KEY_TTS_LANGUAGE = "kai_tts_language"
        private const val KEY_TTS_PITCH = "kai_tts_pitch"
        private const val KEY_SIDE_BUTTON = "kai_side_button"
        private const val KEY_BUBBLE_ENABLED = "kai_bubble_enabled"
        private const val KEY_BUBBLE_X = "kai_bubble_x"
        private const val KEY_BUBBLE_Y = "kai_bubble_y"
        private const val KEY_OVERLAY_PERMISSION_PROMPTED = "kai_overlay_permission_prompted"

        const val DEFAULT_MODEL = GeminiService.MODEL
        const val DEFAULT_TEMPERATURE = 0.8f

        const val DEFAULT_BUBBLE_X = 0.85f
        const val DEFAULT_BUBBLE_Y = 0.45f
    }
}


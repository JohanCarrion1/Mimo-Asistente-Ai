package com.kai.app.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.kai.app.kaiContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Destinations the auth state can force the navigation graph to. */
enum class AuthDestination { SPLASH, WELCOME, CHAT }

/**
 * Kotlin port of the session logic that lived in App.tsx:
 *  - reacts to onAuthStateChanged
 *  - remembers `hadUser` to decide between splash / welcome / chat
 *  - mirrors the `kai_last_user` and `kai_onboarding_done` storage flags
 */
class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.kaiContainer.prefs
    private val authRepository = application.kaiContainer.authRepository

    val isGoogleConfigured: Boolean get() = authRepository.isGoogleConfigured

    val geminiApiKey: String get() = prefs.geminiApiKey

    fun saveGeminiApiKey(key: String) {
        prefs.geminiApiKey = key
    }

    val aiProvider: String get() = prefs.aiProvider

    fun saveAiProvider(provider: String) {
        prefs.aiProvider = provider
    }

    private val _userEmail = MutableStateFlow(prefs.lastUser)
    val userEmail = _userEmail.asStateFlow()

    private val _destination = MutableSharedFlow<AuthDestination>(replay = 1, extraBufferCapacity = 1)
    val destination = _destination.asSharedFlow()

    private val _toast = MutableStateFlow<String?>(null)
    val toast = _toast.asStateFlow()

    private var hadUser = false

    init {
        viewModelScope.launch {
            authRepository.authStateFlow().collect { user ->
                if (user != null) {
                    hadUser = true
                    prefs.googleRedirectPending = false
                    val id = user.email ?: user.uid
                    prefs.lastUser = id
                    _userEmail.value = id
                    _destination.emit(
                        if (prefs.onboardingDone) AuthDestination.CHAT else AuthDestination.WELCOME,
                    )
                } else {
                    prefs.lastUser = null
                    _userEmail.value = null
                    // Only bounce to the splash screen when a session ended.
                    if (hadUser) _destination.emit(AuthDestination.SPLASH)
                }
            }
        }
    }

    fun completeOnboarding() {
        prefs.onboardingDone = true
    }

    fun signOut() {
        prefs.clearSession()
        authRepository.signOut()
        _userEmail.value = null
        _destination.tryEmit(AuthDestination.SPLASH)
    }

    suspend fun signInWithGoogle(context: Context) {
        prefs.googleRedirectPending = true
        try {
            authRepository.signInWithGoogle(context)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _toast.value = "No pudimos iniciar sesión con Google. Prueba con el correo electrónico."
        } finally {
            prefs.googleRedirectPending = false
        }
    }

    /** `prueba@kai.app` shortcut: skips Firebase and drops the user straight into the chat. */
    fun continueWithTestAccount() {
        prefs.lastUser = TEST_EMAIL
        prefs.userName = "Invitado"
        prefs.onboardingDone = true
        _userEmail.value = TEST_EMAIL
        _destination.tryEmit(AuthDestination.CHAT)
    }

    suspend fun emailLogin(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _toast.value = "Escribe tu correo y tu contraseña."
            return
        }
        try {
            authRepository.signInOrRegisterWithEmail(email.trim(), password)
        } catch (e: FirebaseAuthUserCollisionException) {
            _toast.value = "Ese correo ya tiene cuenta. Inicia sesión con tu contraseña."
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            _toast.value = "Correo o contraseña incorrectos."
        } catch (e: IllegalStateException) {
            _toast.value = "Firebase no está configurado. Continúa con el correo de prueba."
        } catch (e: Exception) {
            _toast.value = "No pudimos iniciar sesión con correo. Intenta de nuevo."
        }
    }

    fun showToast(message: String = "Mimo conectado") {
        _toast.value = message
    }

    fun consumeToast() {
        _toast.value = null
    }

    companion object {
        const val TEST_EMAIL = "prueba@kai.app"
    }
}


package com.kai.app.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.kai.app.kaiContainer
import com.kai.app.data.auth.AuthDestination
import com.kai.app.data.auth.SessionRestoration
import com.kai.app.data.auth.RestoredSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Restores local guest sessions independently of Firebase authentication.
 * Startup navigation is resolved before rendering the welcome/chat graph.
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

    // Older builds erased the guest email on startup but left onboarding set.
    // Recover only the local guest mode; a saved email never authenticates Firebase.
    init {
        if (!authRepository.isConfigured && prefs.onboardingDone && prefs.lastUser == null) {
            prefs.rememberGuestSession()
        }
    }

    private val initialSession = SessionRestoration.resolve(
        authRepository.currentUser?.let { it.email ?: it.uid }, prefs.isGuestSession, prefs.onboardingDone,
    )
    val initialDestination = initialSession.destination
    private var lastSession = initialSession
    private val _userEmail = MutableStateFlow(initialSession.userId)
    val userEmail = _userEmail.asStateFlow()

    private val _destination = MutableSharedFlow<AuthDestination>(replay = 1, extraBufferCapacity = 1)
    val destination = _destination.asSharedFlow()

    private val _toast = MutableStateFlow<String?>(null)
    val toast = _toast.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.authStateFlow().collect { user ->
                val id = user?.let { it.email ?: it.uid }
                if (id != null) {
                    prefs.googleRedirectPending = false
                    prefs.rememberAuthenticatedUser(id)
                } else if (!prefs.isGuestSession) {
                    prefs.lastUser = null
                }
                publishSession(SessionRestoration.resolve(id, prefs.isGuestSession, prefs.onboardingDone))
            }
        }
    }

    private fun publishSession(session: RestoredSession) {
        _userEmail.value = session.userId
        if (session != lastSession) {
            lastSession = session
            _destination.tryEmit(session.destination)
        }
    }

    fun completeOnboarding() {
        prefs.onboardingDone = true
        lastSession = lastSession.copy(destination = AuthDestination.CHAT)
    }

    fun signOut() {
        prefs.clearSession()
        authRepository.signOut()
        publishSession(RestoredSession(null, AuthDestination.SPLASH))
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
        authRepository.signOut()
        prefs.rememberGuestSession()
        publishSession(SessionRestoration.resolve(null, true, true))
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
        const val TEST_EMAIL = SessionRestoration.GUEST_EMAIL
    }
}


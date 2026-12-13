package com.kai.app.viewmodel

import android.app.Application
import android.content.Context
import android.util.Patterns
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.kai.app.kaiContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class AuthDestination { SPLASH, WELCOME, CHAT }

class AuthViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.kaiContainer.prefs
    private val authRepository = application.kaiContainer.authRepository

    val isConfigured: Boolean get() = authRepository.isConfigured
    val isGoogleConfigured: Boolean get() = authRepository.isGoogleConfigured
    val geminiApiKey: String get() = prefs.geminiApiKey
    val aiProvider: String get() = prefs.aiProvider

    private val _userEmail = MutableStateFlow<String?>(null)
    val userEmail = _userEmail.asStateFlow()
    private val _userId = MutableStateFlow<String?>(null)
    val userId = _userId.asStateFlow()
    private val _destination = MutableSharedFlow<AuthDestination>(replay = 1, extraBufferCapacity = 1)
    val destination = _destination.asSharedFlow()
    private val _toast = MutableStateFlow<String?>(null)
    val toast = _toast.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()

    init {
        viewModelScope.launch {
            var initialState = true
            authRepository.authStateFlow().collect { user ->
                val previousId = _userId.value
                val nextId = user?.uid
                if (initialState || previousId != nextId) {
                    initialState = false
                    if (user == null) {
                        prefs.clearSession()
                        _userId.value = null
                        _userEmail.value = null
                        _destination.emit(AuthDestination.SPLASH)
                    } else {
                        val email = user.email ?: user.uid
                        prefs.lastUser = email
                        _userEmail.value = email
                        _userId.value = user.uid
                        _destination.emit(
                            if (prefs.hasCompletedOnboarding(user.uid)) AuthDestination.CHAT else AuthDestination.WELCOME,
                        )
                    }
                }
            }
        }
    }

    fun completeOnboarding() {
        _userId.value?.let { prefs.completeOnboarding(it) }
    }

    fun signOut() {
        authRepository.signOut()
    }

    suspend fun signInWithGoogle(context: Context, apiKey: String, provider: String) {
        runAuthAction {
            check(isGoogleConfigured)
            authRepository.signInWithGoogle(context)
            saveAiSettings(apiKey, provider)
        }
    }

    fun emailLogin(email: String, password: String, registering: Boolean, apiKey: String, provider: String) {
        if (_busy.value) return
        val address = validatedEmail(email) ?: return
        if (password.isBlank() || (registering && password.length < 6)) {
            _toast.value = if (registering) "Usa una contraseña de al menos 6 caracteres." else "Escribe tu contraseña."
            return
        }

        viewModelScope.launch {
            runAuthAction {
                authRepository.authenticateEmail(address, password, registering)
                saveAiSettings(apiKey, provider)
            }
        }
    }

    fun resetPassword(email: String) {
        if (_busy.value) return
        val address = validatedEmail(email) ?: return
        viewModelScope.launch {
            runAuthAction {
                try {
                    authRepository.sendPasswordReset(address)
                } catch (e: FirebaseAuthInvalidUserException) {
                    if (e.errorCode != "ERROR_USER_NOT_FOUND") throw e
                }
                _toast.value = "Si hay una cuenta con ese correo, recibirás un enlace para recuperar la contraseña."
            }
        }
    }

    private fun validatedEmail(email: String): String? {
        val address = email.trim()
        if (Patterns.EMAIL_ADDRESS.matcher(address).matches()) return address
        _toast.value = "Escribe un correo electrónico válido."
        return null
    }

    private fun saveAiSettings(apiKey: String, provider: String) {
        prefs.geminiApiKey = apiKey
        prefs.aiProvider = provider
    }

    private suspend fun runAuthAction(action: suspend () -> Unit) {
        if (_busy.value) return
        if (!isConfigured) {
            _toast.value = "El inicio de sesión no está configurado en esta versión."
            return
        }
        _busy.value = true
        _toast.value = null
        try {
            action()
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            _toast.value = "Se canceló el inicio de sesión con Google."
        } catch (e: FirebaseNetworkException) {
            _toast.value = "Revisa tu conexión e inténtalo de nuevo."
        } catch (e: FirebaseTooManyRequestsException) {
            _toast.value = "Hubo demasiados intentos. Espera un momento antes de volver a probar."
        } catch (e: FirebaseAuthException) {
            _toast.value = when (e.errorCode) {
                "ERROR_INVALID_EMAIL" -> "Escribe un correo electrónico válido."
                "ERROR_INVALID_CREDENTIAL", "ERROR_INVALID_LOGIN_CREDENTIALS", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND" ->
                    "El correo o la contraseña son incorrectos."
                "ERROR_EMAIL_ALREADY_IN_USE" -> "Ese correo ya tiene cuenta. Elige Iniciar sesión."
                "ERROR_WEAK_PASSWORD" -> "La contraseña no cumple los requisitos de la cuenta."
                "ERROR_USER_DISABLED" -> "Esta cuenta está deshabilitada."
                "ERROR_OPERATION_NOT_ALLOWED" -> "Este método de acceso no está habilitado en Firebase."
                else -> "No pudimos completar la solicitud. Inténtalo de nuevo."
            }
        } catch (e: Exception) {
            _toast.value = "No pudimos completar la solicitud. Inténtalo de nuevo."
        } finally {
            _busy.value = false
        }
    }

    fun consumeToast(message: String) {
        _toast.compareAndSet(message, null)
    }
}

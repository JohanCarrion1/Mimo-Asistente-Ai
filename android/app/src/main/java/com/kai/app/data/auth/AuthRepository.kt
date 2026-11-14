package com.kai.app.data.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.kai.app.BuildConfig
import com.kai.app.util.awaitKai
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.channels.awaitClose
import java.security.MessageDigest
import java.util.UUID

/**
 * Wraps Firebase Auth with the two login methods used by Mimo: Google
 * (Credential Manager) and email/password sign-in-or-register.
 */
class AuthRepository {

    private val auth: FirebaseAuth? = runCatching { FirebaseAuth.getInstance() }.getOrNull()

    val isConfigured: Boolean get() = auth != null

    val currentUser: FirebaseUser?
        get() = auth?.currentUser

    val isGoogleConfigured: Boolean
        get() = auth != null && BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()

    /** Emits the current user (or null) whenever Firebase auth state changes. */
    fun authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
        val firebaseAuth = auth
        if (firebaseAuth == null) {
            trySend(null)
            awaitClose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
            firebaseAuth.addAuthStateListener(listener)
            awaitClose { firebaseAuth.removeAuthStateListener(listener) }
        }
    }

    suspend fun signInWithGoogle(context: Context): FirebaseUser {
        val firebaseAuth = auth ?: error("Firebase no está configurado en este build")
        val webClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID
        check(webClientId.isNotBlank()) {
            "Falta GOOGLE_WEB_CLIENT_ID en android/local.properties"
        }

        val credentialManager = CredentialManager.create(context)
        val rawNonce = UUID.randomUUID().toString()
        val hashedNonce = rawNonce.sha256()

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setNonce(hashedNonce)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val result = credentialManager.getCredential(context, request)
        val credential = result.credential

        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(googleIdToken.idToken, rawNonce)
            return firebaseAuth.signInWithCredential(firebaseCredential).awaitKai().user
                ?: error("Usuario de Google vacío")
        }

        error("Credencial de Google inesperada")
    }

    /**
     * Mirrors LoginScreen.authenticateWithEmail: try to sign in, and if the
     * account does not exist yet, register it in the same step.
     */
    suspend fun signInOrRegisterWithEmail(email: String, password: String): FirebaseUser {
        val firebaseAuth = auth ?: error("Firebase no está configurado en este build")
        return try {
            firebaseAuth.signInWithEmailAndPassword(email, password).awaitKai().user
                ?: error("Usuario vacío")
        } catch (e: FirebaseAuthInvalidUserException) {
            firebaseAuth.createUserWithEmailAndPassword(email, password).awaitKai().user
                ?: error("Usuario vacío")
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            firebaseAuth.createUserWithEmailAndPassword(email, password).awaitKai().user
                ?: error("Usuario vacío")
        }
    }

    fun signOut() {
        auth?.signOut()
    }

    private fun String.sha256(): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}


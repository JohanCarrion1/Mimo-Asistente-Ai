package com.kai.app.data.auth

enum class AuthDestination { SPLASH, WELCOME, CHAT }

data class RestoredSession(val userId: String?, val destination: AuthDestination)

object SessionRestoration {
    const val GUEST_EMAIL = "prueba@kai.app"

    fun resolve(firebaseUserId: String?, guestSession: Boolean, onboardingDone: Boolean): RestoredSession {
        val userId = firebaseUserId ?: if (guestSession) GUEST_EMAIL else null
        return RestoredSession(userId, when {
            userId == null -> AuthDestination.SPLASH
            onboardingDone -> AuthDestination.CHAT
            else -> AuthDestination.WELCOME
        })
    }
}

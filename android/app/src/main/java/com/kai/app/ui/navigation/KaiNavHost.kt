package com.kai.app.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.kai.app.kaiContainer
import com.kai.app.ui.screens.AiSetupScreen
import com.kai.app.ui.screens.ChatScreen
import com.kai.app.ui.screens.PermissionsScreen
import com.kai.app.ui.screens.SettingsScreen
import com.kai.app.ui.screens.WelcomeScreen

@Composable
fun KaiNavHost() {
    val controller = rememberNavController()
    val prefs = LocalContext.current.kaiContainer.prefs
    val start = androidx.compose.runtime.remember {
        when {
            !prefs.hasVerifiedAiProfile -> Routes.AI_SETUP
            prefs.onboardingDone -> Routes.CHAT
            else -> Routes.WELCOME
        }
    }
    fun replaceWith(route: String) {
        controller.navigate(route) { popUpTo(controller.graph.id) }
    }

    NavHost(controller, start, Modifier.fillMaxSize().systemBarsPadding()) {
        composable(Routes.AI_SETUP) {
            AiSetupScreen(prefs) { replaceWith(if (prefs.onboardingDone) Routes.CHAT else Routes.WELCOME) }
        }
        composable(Routes.WELCOME) {
            WelcomeScreen { replaceWith(Routes.PERMISSIONS) }
        }
        composable(Routes.PERMISSIONS) {
            PermissionsScreen {
                prefs.onboardingDone = true
                replaceWith(Routes.CHAT)
            }
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { controller.popBackStack() })
        }
        composable(Routes.CHAT) {
            ChatScreen(onOpenSettings = { controller.navigate(Routes.SETTINGS) { launchSingleTop = true } })
        }
    }
}

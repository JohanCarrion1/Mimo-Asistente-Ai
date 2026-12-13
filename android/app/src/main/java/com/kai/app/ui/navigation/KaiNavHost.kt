package com.kai.app.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.kai.app.ui.screens.ChatScreen
import com.kai.app.ui.screens.LoginScreen
import com.kai.app.ui.screens.PermissionsScreen
import com.kai.app.ui.screens.SettingsScreen
import com.kai.app.ui.screens.SplashScreen
import com.kai.app.ui.screens.WelcomeScreen
import com.kai.app.viewmodel.AuthDestination
import com.kai.app.viewmodel.AuthViewModel

@Composable
fun KaiNavHost() {
    val navController = rememberNavController()
    val authViewModel: AuthViewModel = viewModel()
    val userId by authViewModel.userId.collectAsStateWithLifecycle()
    val userEmail by authViewModel.userEmail.collectAsStateWithLifecycle()

    // Auth state drives navigation the same way App.tsx did: a signed-in user
    // jumps to welcome/chat, and a sign-out returns to the splash screen.
    LaunchedEffect(Unit) {
        authViewModel.destination.collect { destination ->
            val route = when (destination) {
                AuthDestination.SPLASH -> Routes.SPLASH
                AuthDestination.WELCOME -> Routes.WELCOME
                AuthDestination.CHAT -> Routes.CHAT
            }
            navController.navigate(route) {
                popUpTo(navController.graph.id)
                launchSingleTop = true
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH,
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding(),
    ) {
        composable(Routes.SPLASH) {
            SplashScreen(
                onStart = { navController.navigate(Routes.LOGIN) { launchSingleTop = true } },
            )
        }

        composable(Routes.LOGIN) {
            LoginScreen(viewModel = authViewModel)
        }

        composable(Routes.WELCOME) {
            if (userId == null) return@composable
            WelcomeScreen(
                onComplete = {
                    navController.navigate(Routes.PERMISSIONS) { launchSingleTop = true }
                },
            )
        }

        composable(Routes.PERMISSIONS) {
            if (userId == null) return@composable
            PermissionsScreen(
                onComplete = {
                    authViewModel.completeOnboarding()
                    navController.navigate(Routes.CHAT) {
                        popUpTo(navController.graph.id)
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(Routes.SETTINGS) {
            if (userId == null) return@composable
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onSignOut = { authViewModel.signOut() },
            )
        }

        composable(Routes.CHAT) {
            if (userId == null) return@composable
            ChatScreen(
                userEmail = userEmail,
                onOpenSettings = {
                    navController.navigate(Routes.SETTINGS) { launchSingleTop = true }
                },
                onSignOut = { authViewModel.signOut() },
            )
        }
    }
}

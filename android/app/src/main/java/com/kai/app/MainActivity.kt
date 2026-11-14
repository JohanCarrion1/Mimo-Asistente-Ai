package com.kai.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kai.app.ui.navigation.KaiNavHost
import com.kai.app.ui.overlay.FloatingBubbleService
import com.kai.app.ui.theme.KaiBackground
import com.kai.app.ui.theme.KaiTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        // Keep the system splash up until the first frame is ready.
        splashScreen.setKeepOnScreenCondition { false }

        maybeStartBubble()

        setContent {
            val themeMode by application.kaiContainer.themeController.mode.collectAsStateWithLifecycle()
            KaiTheme(themeMode = themeMode) {
                Surface(modifier = Modifier.fillMaxSize(), color = KaiBackground) {
                    KaiNavHost()
                }
            }
        }
    }

    /** Starts the floating bubble; the first time it also asks for the overlay
     * permission by launching the system's overlay settings page. */
    private fun maybeStartBubble() {
        val prefs = application.kaiContainer.prefs
        if (prefs.wakeWordEnabled && com.kai.app.voice.WakeWordService.supported(this, prefs.allowSystemWakeRecognition) &&
            androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            runCatching { com.kai.app.voice.WakeWordService.start(this) }
        }
        if (!prefs.bubbleEnabled) {
            FloatingBubbleService.stop(this)
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            if (!prefs.overlayPermissionPrompted) {
                prefs.overlayPermissionPrompted = true
                runCatching {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName"),
                        ),
                    )
                }
            }
            return
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
        }
        runCatching { FloatingBubbleService.start(applicationContext) }
    }
}


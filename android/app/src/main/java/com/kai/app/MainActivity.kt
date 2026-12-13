package com.kai.app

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
import com.kai.app.ui.theme.KaiBackground
import com.kai.app.ui.theme.KaiTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        // Keep the system splash up until the first frame is ready.
        splashScreen.setKeepOnScreenCondition { false }

        setContent {
            val themeMode by application.kaiContainer.themeController.mode.collectAsStateWithLifecycle()
            KaiTheme(themeMode = themeMode) {
                Surface(modifier = Modifier.fillMaxSize(), color = KaiBackground) {
                    KaiNavHost()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        maybeStartWake()
    }

    private fun maybeStartWake() {
        val prefs = application.kaiContainer.prefs
        if (prefs.wakeWordEnabled && Settings.canDrawOverlays(this) &&
            com.kai.app.voice.WakeWordService.supported(this, prefs.allowSystemWakeRecognition) &&
            androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED &&
            (android.os.Build.VERSION.SDK_INT < 33 || androidx.core.content.ContextCompat.checkSelfPermission(
                this, android.Manifest.permission.POST_NOTIFICATIONS,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED)
        ) {
            runCatching { com.kai.app.voice.WakeWordService.start(this) }
        }
    }
}
